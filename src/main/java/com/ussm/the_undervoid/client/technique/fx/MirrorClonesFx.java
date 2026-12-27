package com.ussm.the_undervoid.client.technique.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.client.technique.TechniqueFx;
import com.ussm.the_undervoid.particle.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

// les clones c'est juste le joueur redessiné 4 fois a coté de lui, y'a rien cote serveur
@EventBusSubscriber(modid = UnderVoidMod.MODID, value = Dist.CLIENT)
public class MirrorClonesFx implements TechniqueFx {
    private static final int CLONES = 4;
    private static final int SPLIT = 8;
    private static final int VANISH = 6;
    private static final int MAX_AGE = 200;
    private static final float RADIUS = 1.6f;
    private static final RandomSource RANDOM = RandomSource.create();

    private static final Map<Integer, Clones> ACTIVE = new HashMap<>();
    private static Level lastLevel;
    private static boolean rendering;

    @Override
    public void start(Player player, int stage) {
        if (stage == 0) {
            // 5 places en rond et le vrai joueur en prend une au pif, comme ca on sait pas c'est lequel
            float base = player.getYRot() * Mth.DEG_TO_RAD + RANDOM.nextFloat() * 0.6f;
            float[] sin = new float[5];
            float[] cos = new float[5];
            for (int i = 0; i < 5; i++) {
                sin[i] = Mth.sin(base + i * Mth.TWO_PI / 5f);
                cos[i] = Mth.cos(base + i * Mth.TWO_PI / 5f);
            }
            int real = RANDOM.nextInt(5);

            Clones set = new Clones();
            int n = 0;
            for (int i = 0; i < 5; i++) {
                if (i == real) continue;
                set.list[n++] = new Clone((sin[real] - sin[i]) * RADIUS, (cos[i] - cos[real]) * RADIUS);
            }
            ACTIVE.put(player.getId(), set);
            puff(player.level(), player.position(), 10, player == Minecraft.getInstance().player ? 0.5 : 1.8);
        } else if (stage == 1) {
            Clones set = ACTIVE.get(player.getId());
            if (set != null && set.vanish < 0) vanish(player, set);
        }
    }

    public static boolean hasClones(Entity entity) {
        return ACTIVE.containsKey(entity.getId());
    }

    // signe des mains au debut, les clones le font aussi vu que c'est le meme modele
    @Override
    public boolean animate(PlayerModel<?> model, Player player, float age) {
        float w = age < 3f ? age / 3f : Math.min(1f, (12f - age) / 4f);
        if (w <= 0f) return false;
        model.rightArm.xRot = Mth.lerp(w, model.rightArm.xRot, -1.3f);
        model.rightArm.yRot = Mth.lerp(w, model.rightArm.yRot, -0.55f);
        model.leftArm.xRot = Mth.lerp(w, model.leftArm.xRot, -1.3f);
        model.leftArm.yRot = Mth.lerp(w, model.leftArm.yRot, 0.55f);
        return true;
    }

    @Override
    public int animationTicks() {
        return 12;
    }

    private static void vanish(Player player, Clones set) {
        set.vanish = set.age;
        for (Clone c : set.list) {
            if (c.gone < 0) puff(player.level(), player.position().add(c.x, c.y, c.z), 5, 1.8);
        }
    }

    private static void puff(Level level, Vec3 at, int count, double height) {
        for (int i = 0; i < count; i++) {
            double angle = RANDOM.nextDouble() * Mth.TWO_PI;
            double speed = 0.01 + RANDOM.nextDouble() * 0.025;
            level.addParticle(ModParticles.BLACK_SMOKE.get(), at.x + Math.cos(angle) * 0.25, at.y + RANDOM.nextDouble() * height, at.z + Math.sin(angle) * 0.25,
                    Math.cos(angle) * speed, 0.005 + RANDOM.nextDouble() * 0.01, Math.sin(angle) * speed);
        }
        for (int i = 0; i < 2; i++) {
            level.addParticle(ParticleTypes.LARGE_SMOKE, at.x + RANDOM.nextGaussian() * 0.2, at.y + RANDOM.nextDouble() * height, at.z + RANDOM.nextGaussian() * 0.2, 0.0, 0.02, 0.0);
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != lastLevel) {
            ACTIVE.clear();
            lastLevel = mc.level;
        }
        if (mc.level == null || ACTIVE.isEmpty() || mc.isPaused()) return;

        Iterator<Map.Entry<Integer, Clones>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Clones> entry = it.next();
            Clones set = entry.getValue();
            if (!(mc.level.getEntity(entry.getKey()) instanceof Player player) || !player.isAlive()) {
                it.remove();
                continue;
            }
            set.age++;
            if (set.vanish < 0 && set.age > MAX_AGE) vanish(player, set);
            if (set.vanish >= 0 && set.age - set.vanish > VANISH) {
                it.remove();
                continue;
            }
            update(player, set);
        }
    }

    private static void update(Player player, Clones set) {
        Level level = player.level();
        float k = Math.min(1f, set.age / (float) SPLIT);
        k = 1f - (1f - k) * (1f - k);
        double feet = ground(level, player.getX(), player.getY(), player.getZ());

        for (Clone c : set.list) {
            c.xo = c.x;
            c.yo = c.y;
            c.zo = c.z;
            if (c.gone >= 0) continue;

            // si sa place est dans un mur ou au dessus du vide on le rapproche du joueur
            double tx = 0, ty = 0, tz = 0;
            for (int step = 4; step > 0; step--) {
                double x = player.getX() + c.ox * k * step / 4.0;
                double z = player.getZ() + c.oz * k * step / 4.0;
                double dy = 0;
                if (!Double.isNaN(feet)) {
                    double g = ground(level, x, player.getY(), z);
                    if (Double.isNaN(g)) continue;
                    dy = g - feet;
                }
                double y = player.getY() + dy;
                if (level.noCollision(new AABB(x - 0.3, y + 0.05, z - 0.3, x + 0.3, y + 1.75, z + 0.3))) {
                    tx = x - player.getX();
                    ty = dy;
                    tz = z - player.getZ();
                    break;
                }
            }
            float follow = set.age <= SPLIT ? 1f : 0.5f;
            c.x += (tx - c.x) * follow;
            c.y += (ty - c.y) * 0.5;
            c.z += (tz - c.z) * follow;

            double wx = player.getX() + c.x, wy = player.getY() + c.y, wz = player.getZ() + c.z;
            if (set.age <= SPLIT && set.age % 2 == 0) {
                level.addParticle(ParticleTypes.LARGE_SMOKE, wx, wy + 0.2 + RANDOM.nextDouble() * 1.4, wz, 0.0, 0.01, 0.0);
            }
            BlockPos pos = BlockPos.containing(wx, wy + player.getEyeHeight(), wz);
            c.light = LightTexture.pack(level.getBrightness(LightLayer.BLOCK, pos), level.getBrightness(LightLayer.SKY, pos));
        }
    }

    private static double ground(Level level, double x, double y, double z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int bx = Mth.floor(x), by = Mth.floor(y + 0.01), bz = Mth.floor(z);
        for (int dy = 1; dy >= -3; dy--) {
            pos.set(bx, by + dy, bz);
            VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (shape.isEmpty()) continue;
            double top = pos.getY() + shape.max(Direction.Axis.Y);
            if (top <= y + 1.05) return top;
        }
        return Double.NaN;
    }

    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Post event) {
        if (rendering || !(event.getEntity() instanceof AbstractClientPlayer player)) return;
        Clones set = ACTIVE.get(player.getId());
        if (set == null || set.age == 0) return;

        float pt = event.getPartialTick();
        float age = set.age + pt;
        PoseStack pose = event.getPoseStack();
        PlayerRenderer renderer = event.getRenderer();
        Vec3 offset = renderer.getRenderOffset(player, pt);
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        float yaw = Mth.lerp(pt, player.yRotO, player.getYRot());

        rendering = true;
        try {
            for (Clone c : set.list) {
                float s = 1f;
                if (c.gone >= 0) s = 1f - (age - c.gone) / VANISH;
                if (set.vanish >= 0) s = Math.min(s, 1f - (age - set.vanish) / VANISH);
                if (s <= 0.02f) continue;

                pose.pushPose();
                pose.translate(Mth.lerp(pt, c.xo, c.x) - offset.x, Mth.lerp(pt, c.yo, c.y) - offset.y, Mth.lerp(pt, c.zo, c.z) - offset.z);
                if (s < 1f) {
                    pose.translate(0f, 0.9f, 0f);
                    pose.scale(s, s, s);
                    pose.translate(0f, -0.9f, 0f);
                }
                dispatcher.render(player, 0, 0, 0, yaw, pt, pose, event.getMultiBufferSource(), c.light);
                pose.popPose();
            }
            if (age < SPLIT && set.vanish < 0) afterimages(player, renderer, set, pose, event.getMultiBufferSource(), pt, age);
        } finally {
            rendering = false;
        }
    }

    // les images transparentes quand ils sortent de lui, genre naruto
    private static void afterimages(AbstractClientPlayer player, PlayerRenderer renderer, Clones set, PoseStack pose, MultiBufferSource buffers, float pt, float age) {
        PlayerModel<AbstractClientPlayer> model = renderer.getModel();
        RenderType type = RenderType.entityTranslucentEmissive(renderer.getTextureLocation(player));
        float body = Mth.rotLerp(pt, player.yBodyRotO, player.yBodyRot);
        float out = 1f - age / SPLIT;
        float scale = player.getScale();

        for (Clone c : set.list) {
            if (c.gone >= 0) continue;
            for (int i = 1; i <= 2; i++) {
                float f = i / 3f;
                pose.pushPose();
                pose.translate(Mth.lerp(pt, c.xo, c.x) * f, Mth.lerp(pt, c.yo, c.y) * f, Mth.lerp(pt, c.zo, c.z) * f);
                pose.scale(scale, scale, scale);
                pose.mulPose(Axis.YP.rotationDegrees(180f - body));
                pose.scale(-0.9375f, -0.9375f, 0.9375f);
                pose.translate(0f, -1.501f, 0f);
                int color = FastColor.ARGB32.colorFromFloat(out * (0.15f + 0.15f * i), 0.6f, 0.75f, 1f);
                model.renderToBuffer(pose, buffers.getBuffer(type), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
                pose.popPose();
            }
        }
    }

    // taper un clone le fait disparaitre
    // TODO l'envoyer au serveur pour que ca disparaisse chez tout le monde ? la ca le fait que chez toi
    @SubscribeEvent
    public static void onAttack(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.isAttack() || ACTIVE.isEmpty() || mc.player == null || mc.level == null) return;
        Vec3 eye = mc.player.getEyePosition();
        double reach = mc.player.entityInteractionRange();
        Vec3 to = eye.add(mc.player.getViewVector(1f).scale(reach));
        double max = reach;
        if (mc.hitResult != null && mc.hitResult.getType() != HitResult.Type.MISS) {
            max = Math.min(max, mc.hitResult.getLocation().distanceTo(eye));
        }

        for (Map.Entry<Integer, Clones> entry : ACTIVE.entrySet()) {
            Clones set = entry.getValue();
            if (entry.getKey() == mc.player.getId() || set.vanish >= 0) continue;
            if (!(mc.level.getEntity(entry.getKey()) instanceof Player owner) || owner.distanceToSqr(mc.player) > 100) continue;
            for (Clone c : set.list) {
                if (c.gone >= 0) continue;
                Vec3 at = owner.position().add(c.x, c.y, c.z);
                var hit = new AABB(at.x - 0.3, at.y, at.z - 0.3, at.x + 0.3, at.y + 1.8, at.z + 0.3).clip(eye, to);
                if (hit.isPresent() && hit.get().distanceTo(eye) < max) {
                    c.gone = set.age;
                    puff(mc.level, at, 6, 1.8);
                    mc.level.playLocalSound(at.x, at.y, at.z, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.7f, 1.5f, false);
                    return;
                }
            }
        }
    }

    private static class Clone {
        final double ox, oz;
        double x, y, z, xo, yo, zo;
        int light = LightTexture.FULL_BRIGHT;
        int gone = -1;

        Clone(double ox, double oz) {
            this.ox = ox;
            this.oz = oz;
        }
    }

    private static class Clones {
        final Clone[] list = new Clone[CLONES];
        int age;
        int vanish = -1;
    }
}
