package com.ussm.the_undervoid.client.technique.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.client.technique.TechniqueFx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@EventBusSubscriber(modid = UnderVoidMod.MODID, value = Dist.CLIENT)
public class AscensionFx implements TechniqueFx {
    private static final int SLASH_TICKS = 12;
    private static final int RISE_TICKS = 12;  // la trainée suit le joueur pendant la montée
    private static final int TRAIL_LIFE = 8;
    private static final float RADIUS = 2.1f;
    private static final float FROM = -28f * Mth.DEG_TO_RAD, TO = 82f * Mth.DEG_TO_RAD;
    private static final float TILT = 25f * Mth.DEG_TO_RAD;

    private record Slash(Vec3 center, Vec3 forward, Vec3 up, float start) {
    }

    private static class Trail {
        final int id;
        final float start;
        final List<Vec3> points = new ArrayList<>();
        final List<Float> times = new ArrayList<>();

        Trail(int id, float start) {
            this.id = id;
            this.start = start;
        }
    }

    private static final List<Slash> SLASHES = new ArrayList<>();
    private static final List<Trail> TRAILS = new ArrayList<>();
    private static final Map<Integer, Integer> STARTS = new HashMap<>();
    private static final Map<Integer, Integer> JUMPS = new HashMap<>();
    private static float kick = -1000f, leap = -1000f;

    @Override
    public void start(Player player, int stage) {
        Minecraft mc = Minecraft.getInstance();
        float now = mc.levelRenderer.getTicks();
        boolean self = player == mc.player;
        if (stage == 0) {
            STARTS.put(player.getId(), player.tickCount);
            JUMPS.remove(player.getId());
            float yaw = player.getYRot() * Mth.DEG_TO_RAD;
            Vec3 forward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
            Vec3 right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
            float side = player.getMainArm() == HumanoidArm.RIGHT ? 1f : -1f;
            // l'arc est penché, ca part d'en bas a gauche et ca finit en haut à droite
            Vec3 up = new Vec3(0, Mth.cos(TILT), 0).add(right.scale(side * Mth.sin(TILT)));
            SLASHES.add(new Slash(player.position().add(0, 1.05, 0).add(forward.scale(0.35)), forward, up, now));
            if (self) kick = now;
        } else if (stage == 1) {
            JUMPS.put(player.getId(), player.tickCount);
            TRAILS.add(new Trail(player.getId(), now));
            if (self) leap = now;
            player.level().addParticle(ParticleTypes.GUST, player.getX(), player.getY() + 0.3, player.getZ(), 0, 0, 0);
            for (int i = 0; i < 6; i++) {
                float a = Mth.TWO_PI * i / 6f;
                player.level().addParticle(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.1, player.getZ(), Mth.cos(a) * 0.15, 0.02, Mth.sin(a) * 0.15);
            }
        }
    }

    @Override
    public int animationTicks() {
        return 52;
    }

    @Override
    public boolean animate(PlayerModel<?> model, Player player, float age) {
        boolean right = player.getMainArm() == HumanoidArm.RIGHT;
        float s = right ? 1f : -1f;
        ModelPart arm = right ? model.rightArm : model.leftArm;
        ModelPart other = right ? model.leftArm : model.rightArm;
        ModelPart leg1 = right ? model.rightLeg : model.leftLeg;
        ModelPart leg2 = right ? model.leftLeg : model.rightLeg;
        boolean changed = false;

        // coup montant : la lame part d'en bas devant et finit au dessus de la tete
        float w = Mth.clamp(age / 1.5f, 0f, 1f) * (1f - Mth.clamp((age - 8f) / 5f, 0f, 1f));
        if (w > 0f) {
            float swing = smooth(Mth.clamp((age - 1f) / 2.5f, 0f, 1f));
            set(arm, w, Mth.lerp(swing, 0.2f, -2.9f), s * Mth.lerp(swing, -0.45f, 0.25f), 0f);
            set(other, w, 0.35f, 0f, -s * 0.35f);
            model.body.yRot = Mth.lerp(w, model.body.yRot, s * Mth.lerp(swing, 0.25f, -0.15f));
            set(leg1, w, 0.3f, 0f, s * 0.05f);
            set(leg2, w, -0.35f, 0f, -s * 0.05f);
            model.head.xRot += w * Mth.lerp(swing, 0.15f, -0.35f);
            changed = true;
        }

        // le saut, lame levée et un genou en haut
        Integer start = STARTS.get(player.getId()), jump = JUMPS.get(player.getId());
        if (start != null && jump != null && jump >= start) {
            float since = age - (jump - start);
            float wj = Mth.clamp(since / 2f, 0f, 1f) * (1f - Mth.clamp((since - 12f) / 6f, 0f, 1f));
            if (wj > 0f) {
                set(arm, wj, -2.3f, s * 0.1f, s * 0.1f);
                set(other, wj, 0.7f, 0f, -s * 0.5f);
                model.body.yRot = Mth.lerp(wj, model.body.yRot, 0f);
                set(leg1, wj, -0.9f, 0f, s * 0.05f);
                set(leg2, wj, 0.4f, 0f, -s * 0.05f);
                model.head.xRot += wj * -0.3f;
                changed = true;
            }
        }
        return changed;
    }

    private static void set(ModelPart part, float w, float x, float y, float z) {
        part.xRot = Mth.lerp(w, part.xRot, x);
        part.yRot = Mth.lerp(w, part.yRot, y);
        part.zRot = Mth.lerp(w, part.zRot, z);
    }

    private static float smooth(float x) {
        return x * x * (3f - 2f * x);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            SLASHES.clear(); TRAILS.clear(); STARTS.clear(); JUMPS.clear();
            return;
        }
        float now = mc.levelRenderer.getTicks();
        SLASHES.removeIf(slash -> now - slash.start() > SLASH_TICKS);
        for (Trail trail : TRAILS) {
            if (now - trail.start > RISE_TICKS) continue;
            Entity e = mc.level.getEntity(trail.id);
            if (e == null) continue;
            trail.points.add(e.position().add(0, 0.9, 0));
            trail.times.add(now);
        }
        TRAILS.removeIf(trail -> now - trail.start > RISE_TICKS + TRAIL_LIFE);
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || (SLASHES.isEmpty() && TRAILS.isEmpty())) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float now = mc.levelRenderer.getTicks() + pt;
        Vec3 cam = event.getCamera().getPosition();
        Matrix4f pose = event.getPoseStack().last().pose();

        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer c = buffers.getBuffer(RenderType.lightning());
        for (Slash slash : SLASHES) drawSlash(c, pose, cam, slash, now - slash.start());
        for (Trail trail : TRAILS) {
            // en 1ere personne on la voit juste sous la camera, moche
            if (trail.id == mc.player.getId() && mc.options.getCameraType().isFirstPerson()) continue;
            drawTrail(c, pose, cam, trail, now, pt);
        }
        buffers.endBatch(RenderType.lightning());
    }

    private static void drawSlash(VertexConsumer c, Matrix4f pose, Vec3 cam, Slash slash, float t) {
        // la tete part tres vite et la queue suit
        float head = 1f - (1f - Mth.clamp(t / 3f, 0f, 1f)) * (1f - Mth.clamp(t / 3f, 0f, 1f));
        float tail = 0.8f * smooth(Mth.clamp((t - 1.5f) / 6f, 0f, 1f));
        float fade = 1f - Mth.clamp((t - 4f) / (SLASH_TICKS - 4f), 0f, 1f);
        if (head - tail < 0.02f || fade <= 0f) return;

        int n = 22;
        Vec3[] pts = new Vec3[n + 1];
        float[] w = new float[n + 1], al = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float k = (float) i / n;
            float a = Mth.lerp(tail + (head - tail) * k, FROM, TO);
            pts[i] = slash.center().add(slash.forward().scale(Mth.cos(a) * RADIUS)).add(slash.up().scale(Mth.sin(a) * RADIUS)).subtract(cam);
            w[i] = (float) Math.pow(Math.max(0f, Mth.sin(k * Mth.PI)), 0.7);
            al[i] = fade * (0.3f + 0.7f * k);
        }
        // 3 couches sinon ca glow pas assez
        GlowRibbons.strip(c, pose, pts, w, al, null, 0.55f, 0.3f, 0.6f, 1f, 0.5f);
        GlowRibbons.strip(c, pose, pts, w, al, null, 0.22f, 0.55f, 0.85f, 1f, 0.8f);
        GlowRibbons.strip(c, pose, pts, w, al, null, 0.07f, 1f, 1f, 1f, 1f);
    }

    private static void drawTrail(VertexConsumer c, Matrix4f pose, Vec3 cam, Trail trail, float now, float pt) {
        List<Vec3> list = new ArrayList<>(trail.points);
        List<Float> times = new ArrayList<>(trail.times);
        Entity e = Minecraft.getInstance().level.getEntity(trail.id);
        if (e != null && now - trail.start < RISE_TICKS) {
            list.add(e.getPosition(pt).add(0, 0.9, 0));
            times.add(now);
        }
        int n = list.size();
        if (n < 2) return;

        Vec3[] pts = new Vec3[n];
        float[] w = new float[n], al = new float[n];
        for (int i = 0; i < n; i++) {
            pts[i] = list.get(i).subtract(cam);
            w[i] = 0.3f + 0.7f * i / (n - 1f);
            al[i] = Mth.clamp(1f - (now - times.get(i)) / TRAIL_LIFE, 0f, 1f);
        }
        GlowRibbons.strip(c, pose, pts, w, al, null, 0.45f, 0.35f, 0.65f, 1f, 0.45f);
        GlowRibbons.strip(c, pose, pts, w, al, null, 0.1f, 0.9f, 0.97f, 1f, 0.9f);
    }

    // petit coup de camera vers le haut
    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        float t = Minecraft.getInstance().levelRenderer.getTicks() + (float) event.getPartialTick() - kick;
        if (t > 6f) return;
        event.setPitch(event.getPitch() - 2.2f * Mth.sin(t / 6f * Mth.PI));
    }

    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent event) {
        Minecraft mc = Minecraft.getInstance();
        float t = mc.levelRenderer.getTicks() - leap;
        if (event.getPlayer() != mc.player || t > 12f) return;
        float zoom = Mth.lerp(mc.options.fovEffectScale().get().floatValue(), 1f, 1f + 0.14f * (1f - t / 12f));
        event.setNewFovModifier(event.getNewFovModifier() * zoom);
    }
}
