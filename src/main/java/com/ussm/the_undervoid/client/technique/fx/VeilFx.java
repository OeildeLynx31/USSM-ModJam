package com.ussm.the_undervoid.client.technique.fx;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.attachment.ModAttachments;
import com.ussm.the_undervoid.client.technique.TechniqueFx;
import com.ussm.the_undervoid.particle.ModParticles;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import net.minecraft.client.renderer.PostChain;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.world.entity.decoration.ArmorStand;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

@EventBusSubscriber(modid = UnderVoidMod.MODID, value = Dist.CLIENT)
public class VeilFx implements TechniqueFx {
    private static final ResourceLocation SHADER = ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "shaders/post/veil.json");
    private static final ResourceLocation[] SMOKE_TEXTURES = new ResourceLocation[12];
    private static final RandomSource RANDOM = RandomSource.create();

    static {
        for (int i = 0; i < SMOKE_TEXTURES.length; i++) {
            SMOKE_TEXTURES[i] = ResourceLocation.withDefaultNamespace("textures/particle/big_smoke_" + i + ".png");
        }
    }

    private static class Wisp {
        double x, y, z, xo, yo, zo, vx, vz;
        int age, life;
        float size, spin;
    }

    private static final List<Wisp> WISPS = new ArrayList<>();
    private static final int MAX_WISPS = 10; // a 20 c'etait trop
    private static PostChain chain;
    private static int width;
    private static int height;
    private static boolean shaderBroken;
    private static float fade, lastFade;
    private static int ticks;
    private static double windX, windZ;

    @Override
    public void start(Player player, int stage) {
        Level level = player.level();
        // pour soi on garde la fumée en bas sinon on l'a dans les yeux
        boolean self = player == Minecraft.getInstance().player;
        double h = self ? 0.4 : 1.8;
        for (int i = 0; i < (self ? 8 : 14); i++) {
            double angle = RANDOM.nextDouble() * Mth.TWO_PI;
            double speed = 0.02 + RANDOM.nextDouble() * 0.03;
            level.addParticle(ModParticles.BLACK_SMOKE.get(), player.getX() + Math.cos(angle) * 0.3, player.getY() + RANDOM.nextDouble() * h,
                    player.getZ() + Math.sin(angle) * 0.3, Math.cos(angle) * speed, 0.005 + RANDOM.nextDouble() * 0.015, Math.sin(angle) * speed);
        }
        for (int i = 0; i < 6; i++) {
            level.addParticle(ParticleTypes.LARGE_SMOKE, player.getX() + RANDOM.nextGaussian() * 0.3, player.getY() + RANDOM.nextDouble() * h,
                    player.getZ() + RANDOM.nextGaussian() * 0.3, 0.0, 0.03, 0.0);
        }
    }

    public static boolean veiled(Entity entity) {
        return entity instanceof Player && entity.hasData(ModAttachments.VEIL);
    }
    public static boolean viewing() {
        return fade >= 0.2f;
    }

    // tout ce qui est vivant pas trop loin a un contour
    public static boolean glows(Entity entity) {
        Minecraft mc = Minecraft.getInstance();
        if (!viewing() || mc.player == null || !(entity instanceof LivingEntity living) || entity instanceof ArmorStand) return false;
        if (!living.isAlive() || entity.distanceToSqr(mc.player) > 32 * 32) return false;
        return entity == mc.player || !veiled(entity);
    }

    private static float fade(float pt) {
        return Mth.lerp(pt, lastFade, fade);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            fade = 0f;
            lastFade = 0f;
            WISPS.clear();
            closeChain();
            return;
        }
        if (mc.isPaused()) return;

        lastFade = fade;
        Long end = mc.player.getExistingDataOrNull(ModAttachments.VEIL);
        float target = 0f;
        if (end != null && !mc.player.isSpectator()) {
            // la derniere seconde ca s'eclairci un peu, pour prevenir que ca va finir
            long left = end - mc.level.getGameTime();
            target = left < 20 ? 0.55f + 0.45f * Math.max(0, left) / 20f : 1f;
        }
        if (fade < target) fade = Math.min(target, fade + 0.1f);
        else fade = Math.max(target, fade - 0.07f);
        //UnderVoidMod.LOGGER.info("veil fade {}", fade);
        if (fade <= 0f) {
            WISPS.clear();
            closeChain();
            return;
        }
        if (lastFade <= 0f) {
            float a = RANDOM.nextFloat() * Mth.TWO_PI;
            windX = Mth.cos(a) * 0.03;
            windZ = Mth.sin(a) * 0.03;
        }

        ticks++;
        if (end != null && ticks % 24 == 0) {
            mc.level.playLocalSound(mc.player.getX(), mc.player.getY(), mc.player.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 0.45f, 0.9f, false);
        }

        Iterator<Wisp> it = WISPS.iterator();
        while (it.hasNext()) {
            Wisp w = it.next();
            if (++w.age >= w.life) {
                it.remove();
                continue;
            }
            w.xo = w.x;
            w.yo = w.y;
            w.zo = w.z;
            w.x += w.vx;
            w.y += 0.004;
            w.z += w.vz;
        }
        if (end == null || WISPS.size() >= MAX_WISPS || ticks % 5 != 0) return;

        LocalPlayer player = mc.player;
        double angle = RANDOM.nextDouble() * Mth.TWO_PI;
        double dist = 3 + RANDOM.nextDouble() * 9;
        double x = player.getX() + Math.cos(angle) * dist;
        double z = player.getZ() + Math.sin(angle) * dist;
        double ground = ground(player.level(), x, player.getY(), z);
        if (Double.isNaN(ground)) return;

        Wisp w = new Wisp();
        w.x = w.xo = x;
        w.y = w.yo = ground + 0.2 + RANDOM.nextDouble() * 0.5;
        w.z = w.zo = z;
        w.vx = windX + RANDOM.nextGaussian() * 0.008;
        w.vz = windZ + RANDOM.nextGaussian() * 0.008;
        w.life = 60 + RANDOM.nextInt(50);
        w.size = 1.1f + RANDOM.nextFloat() * 1.5f;
        w.spin = RANDOM.nextFloat() * Mth.TWO_PI;
        WISPS.add(w);
    }

    private static double ground(Level level, double x, double y, double z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dy = 2; dy >= -4; dy--) {
            pos.set(Mth.floor(x), Mth.floor(y) + dy, Mth.floor(z));
            if (level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP) && level.getBlockState(pos.above()).isAir()) {
                return pos.getY() + 1;
            }
        }
        return Double.NaN;
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (fade <= 0f) return;
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            renderWisps(event, pt);
            return;
        }
        // le shader on le fait avant la main et les contours comme ca eux restent nets
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || shaderBroken) return;

        Minecraft minecraft = Minecraft.getInstance();
        RenderTarget target = minecraft.getMainRenderTarget();
        try {
            if (chain == null) {
                chain = new PostChain(minecraft.getTextureManager(), minecraft.getResourceManager(), target, SHADER);
                width = 0;
                height = 0;
            }
            if (width != target.width || height != target.height) {
                width = target.width;
                height = target.height;
                chain.resize(width, height);
            }
            chain.setUniform("Fade", fade(pt));
            chain.setUniform("Clock", (ticks + pt) / 20f);
            RenderSystem.depthMask(false);
            chain.process(event.getPartialTick().getGameTimeDeltaTicks());
        } catch (Exception e) {
            UnderVoidMod.LOGGER.error("le shader du voile marche pas", e);
            shaderBroken = true;
            closeChain();
        } finally {
            RenderSystem.depthMask(true);
            target.bindWrite(true);
        }
    }

    private static void renderWisps(RenderLevelStageEvent event, float pt) {
        if (WISPS.isEmpty()) return;
        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        Vector3f left = camera.getLeftVector();
        Vector3f up = camera.getUpVector();
        Matrix4f pose = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        float f = fade(pt);

        for (Wisp w : WISPS) {
            float life = Mth.clamp((w.age + pt) / w.life, 0f, 1f);
            float alpha = f * 0.6f * Mth.sin(life * Mth.PI);
            if (alpha <= 0.01f) continue;
            float x = (float) (Mth.lerp(pt, w.xo, w.x) - cam.x);
            float y = (float) (Mth.lerp(pt, w.yo, w.y) - cam.y);
            float z = (float) (Mth.lerp(pt, w.zo, w.z) - cam.z);
            float size = w.size * (0.7f + 0.5f * life);
            float cos = Mth.cos(w.spin + life) * size;
            float sin = Mth.sin(w.spin + life) * size;
            float ax = left.x() * cos + up.x() * sin, ay = left.y() * cos + up.y() * sin, az = left.z() * cos + up.z() * sin;
            float bx = up.x() * cos - left.x() * sin, by = up.y() * cos - left.y() * sin, bz = up.z() * cos - left.z() * sin;

            VertexConsumer buffer = buffers.getBuffer(RenderType.entityTranslucentEmissive(SMOKE_TEXTURES[Math.min(11, (int) (life * 12))]));
            vertex(buffer, pose, x - ax - bx, y - ay - by, z - az - bz, 0f, 1f, alpha);
            vertex(buffer, pose, x + ax - bx, y + ay - by, z + az - bz, 1f, 1f, alpha);
            vertex(buffer, pose, x + ax + bx, y + ay + by, z + az + bz, 1f, 0f, alpha);
            vertex(buffer, pose, x - ax + bx, y - ay + by, z - az + bz, 0f, 0f, alpha);
        }
        buffers.endBatch();
    }

    private static void vertex(VertexConsumer buffer, Matrix4f pose, float x, float y, float z, float u, float v, float alpha) {
        buffer.addVertex(pose, x, y, z).setColor(0.02f, 0.02f, 0.03f, alpha).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
    }

    @SubscribeEvent(priority = EventPriority.LOW, receiveCanceled = true)
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        float f = fade((float) event.getPartialTick());
        if(f <= 0f) return;
        // la brume se referme super vite au debut et apres elle bouge presque plus
        float ease = 1f - (1f - f) * (1f - f) * (1f - f);
        event.setNearPlaneDistance(Mth.lerp(ease, event.getNearPlaneDistance(), -2f));
        //event.setFarPlaneDistance(14f);
        event.setFarPlaneDistance(Mth.lerp(ease, event.getFarPlaneDistance(), Math.min(event.getFarPlaneDistance(), 14f)));
        event.setFogShape(FogShape.SPHERE);
        event.setCanceled(true);
    }
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        float f = fade((float) event.getPartialTick());
        if(f <= 0f) return;
        event.setRed(Mth.lerp(f, event.getRed(), 0.27f));
        event.setGreen(Mth.lerp(f, event.getGreen(), 0.28f));
        event.setBlue(Mth.lerp(f, event.getBlue(), 0.32f));
    }

    // pour les autres il disparait carrement, meme l'armure et le katana
    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = event.getEntity();
        if (player != mc.player && mc.player != null && !mc.player.isSpectator() && veiled(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        fade = 0f;
        lastFade = 0f;
        WISPS.clear();
        closeChain();
    }

    private static void closeChain() {
        if (chain != null) {
            chain.close();
            chain = null;
        }
    }
}
