package com.ussm.the_undervoid.client.technique.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.client.technique.TechniqueFx;
import com.ussm.the_undervoid.technique.custom.PlantedBlade;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = UnderVoidMod.MODID, value = Dist.CLIENT)
public class PlantedBladeFx implements TechniqueFx {
    private static final int RING_LIFE = PlantedBlade.SPREAD + 6;
    private static final int CRACK_LIFE = 30;
    private static final float SHAKE_RANGE = 14f;
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private record Wave(Vec3 center, float start, Vec3[][] cracks) {
    }

    private static final List<Wave> WAVES = new ArrayList<>();
    private static float lockUntil = -1000f, shakeStart = -1000f, shakePower;

    @Override
    public void start(Player player, int stage) {
        Minecraft mc = Minecraft.getInstance();
        float now = mc.levelRenderer.getTicks();
        if (stage == 0) {
            // bloqué le temps de planter
            if (player == mc.player) lockUntil = now + PlantedBlade.IMPACT + 4;
            return;
        }
        if (stage != 1) return;

        Vec3 center = PlantedBlade.ground(player);
        RandomSource rand = player.getRandom();
        WAVES.add(new Wave(center, now, cracks(rand)));

        // poussiere au pied de la lame comme avec la masse
        BlockState state = player.level().getBlockState(BlockPos.containing(center.x, center.y - 0.5, center.z));
        if (!state.isAir()) {
            BlockParticleOption dust = new BlockParticleOption(ParticleTypes.DUST_PILLAR, state);
            for (int i = 0; i < 8; i++) {
                player.level().addParticle(dust, center.x + rand.nextGaussian() * 0.4, center.y + 0.05, center.z + rand.nextGaussian() * 0.4,
                        rand.nextGaussian() * 0.2, 0.3 + rand.nextFloat() * 0.2, rand.nextGaussian() * 0.2);
            }
        }

        // ca tremble pour ceux qui sont pas loin
        if (mc.player != null) {
            double dist = mc.player.position().distanceTo(center);
            if (dist < SHAKE_RANGE) {
                shakeStart = now;
                shakePower = (float) (1 - dist / SHAKE_RANGE) * 1.8f;
            }
        }
    }

    private static Vec3[][] cracks(RandomSource rand) {
        int count = 7;
        Vec3[][] out = new Vec3[count][];
        for (int i = 0; i < count; i++) {
            float a = Mth.TWO_PI * (i + rand.nextFloat() * 0.6f) / count;
            float len = 1.8f + rand.nextFloat() * 1.4f;
            int n = 6;
            out[i] = new Vec3[n];
            for (int j = 0; j < n; j++) {
                float r = 0.2f + len * j / (n - 1f);
                if (j > 0) a += (rand.nextFloat() - 0.5f) * 0.5f;
                out[i][j] = new Vec3(Mth.cos(a) * r, 0, Mth.sin(a) * r);
            }
        }
        return out;
    }

    @Override
    public int animationTicks() {
        return 21;
    }

    @Override
    public boolean animate(PlayerModel<?> model, Player player, float age) {
        float w = Mth.clamp(age / 3f, 0f, 1f) * (1f - Mth.clamp((age - 16f) / 5f, 0f, 1f));
        if (w <= 0f) return false;
        ModelPart katanaArm = model.rightArm, hand = model.leftArm;
        ModelPart backLeg = model.rightLeg, frontLeg = model.leftLeg;
        float s = 1f;
        if (player.getMainArm() == HumanoidArm.LEFT) { // les gauchers
            katanaArm = model.leftArm;
            hand = model.rightArm;
            backLeg = model.leftLeg;
            frontLeg = model.rightLeg;
            s = -1f;
        }

        // bras du katana retourne pour que la lame pointe en bas, l'autre main sur la poignée
        float lift = Mth.clamp((age - 3f) / 4f, 0f, 1f);
        lift = lift * lift * (3f - 2f * lift);
        float slam = Mth.clamp((age - 7f) / (PlantedBlade.IMPACT - 7f), 0f, 1f);
        slam = 1f - (1f - slam) * (1f - slam) * (1f - slam);
        rotate(katanaArm, w, Mth.lerp(slam, -1.0f + 0.15f * lift, -1.65f), s * 0.42f, s * Mth.PI);
        rotate(hand, w, Mth.lerp(slam, -2.1f - 0.15f * lift, -1.55f), s * 0.47f, 0f);
        // une jambe derriere une devant, et on regarde le sol
        rotate(backLeg, w, slam * 0.55f, 0f, s * 0.05f);
        rotate(frontLeg, w, -slam * 0.6f, 0f, -s * 0.05f);
        model.head.xRot += w * Mth.lerp(slam, -0.15f, 0.5f);
        return true;
    }

    private static void rotate(ModelPart part, float amount, float x, float y, float z) {
        part.xRot = Mth.lerp(amount, part.xRot, x);
        part.yRot = Mth.lerp(amount, part.yRot, y);
        part.zRot = Mth.lerp(amount, part.zRot, z);
    }

    @SubscribeEvent
    public static void lockMovement(MovementInputUpdateEvent event) {
        if (Minecraft.getInstance().levelRenderer.getTicks() > lockUntil) return;
        var input = event.getInput();
        input.leftImpulse = 0f;
        input.forwardImpulse = 0f;
        input.up = input.down = input.left = input.right = false;
        input.jumping = false;
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        float t = Minecraft.getInstance().levelRenderer.getTicks() + (float) event.getPartialTick() - shakeStart;
        if (t < 0f || t > 14f) return;
        // valeurs un peu au pif, ca rend bien
        float k = shakePower * (float) Math.exp(-t / 4f);
        event.setYaw(event.getYaw() + k * Mth.sin(t * 2.9f));
        event.setPitch(event.getPitch() + k * Mth.sin(t * 3.7f + 1f));
        event.setRoll(event.getRoll() + k * 0.8f * Mth.sin(t * 2.3f + 2f));
    }

    // les bouts de sol qui sautent quand l'onde passe
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || WAVES.isEmpty()) {
            WAVES.clear();
            return;
        }
        float now = mc.levelRenderer.getTicks();
        for (Wave wave : WAVES) {
            float t = now - wave.start();
            if (t > PlantedBlade.SPREAD) continue;
            float r = PlantedBlade.radius(t);
            Vec3 c = wave.center();
            int n = 2 + (int) r;
            for (int i = 0; i < n; i++) {
                float a = level.random.nextFloat() * Mth.TWO_PI;
                double x = c.x + Mth.cos(a) * r, z = c.z + Mth.sin(a) * r;
                BlockPos pos = BlockPos.containing(x, c.y - 0.5, z);
                BlockState state = level.getBlockState(pos);
                if (state.isAir()) {
                    pos = pos.below();
                    state = level.getBlockState(pos);
                }
                if (state.isAir()) continue;
                double y = pos.getY() + 1.02;
                level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), x, y, z, Mth.cos(a) * 0.3, 0.3, Mth.sin(a) * 0.3);
                if (i % 2 == 0) level.addParticle(new BlockParticleOption(ParticleTypes.DUST_PILLAR, state), x, y, z, 0, 0.35, 0);
            }
        }
        WAVES.removeIf(wave -> now - wave.start() > CRACK_LIFE);
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || WAVES.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        float now = mc.levelRenderer.getTicks() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 cam = event.getCamera().getPosition();
        Matrix4f pose = event.getPoseStack().last().pose();

        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer c = buffers.getBuffer(RenderType.lightning());
        for (Wave wave : WAVES) {
            float t = now - wave.start();
            Vec3 o = wave.center().subtract(cam).add(0, 0.03, 0);
            drawRing(c, pose, o, t);
            drawCracks(c, pose, o, wave.cracks(), t);
            drawFlash(c, pose, o, t);
        }
        buffers.endBatch(RenderType.lightning());
    }

    private static void drawRing(VertexConsumer c, Matrix4f pose, Vec3 o, float t) {
        if (t > RING_LIFE) return;
        float x = Mth.clamp(t / PlantedBlade.SPREAD, 0f, 1f);
        float r = PlantedBlade.radius(t);
        float fade = (1f - 0.5f * x) * (1f - Mth.clamp((t - PlantedBlade.SPREAD) / 6f, 0f, 1f));
        if (fade <= 0f || r < 0.1f) return;
        int seg = 64;
        for (int i = 0; i < seg; i++) {
            float a0 = Mth.TWO_PI * i / seg, a1 = Mth.TWO_PI * (i + 1) / seg;
            GlowRibbons.ring(c, pose, o, a0, a1, Math.max(0f, r - 1.8f), r - 0.1f, 0.3f, 0.6f, 1f, 0f, 0.35f * fade);
            GlowRibbons.ring(c, pose, o, a0, a1, r - 0.1f, r + 0.1f, 0.85f, 0.95f, 1f, 0.9f * fade, 0.9f * fade);
            GlowRibbons.ring(c, pose, o, a0, a1, r + 0.1f, r + 0.7f, 0.35f, 0.7f, 1f, 0.5f * fade, 0f);
            GlowRibbons.wall(c, pose, o, a0, a1, r, 0.7f - 0.3f * x, 0.45f, 0.8f, 1f, 0.45f * fade);
        }
    }

    private static void drawCracks(VertexConsumer c, Matrix4f pose, Vec3 o, Vec3[][] cracks, float t) {
        if (t > CRACK_LIFE) return;
        float grow = Mth.clamp(t / 3f, 0f, 1f);
        float fade = (float) Math.pow(1f - t / CRACK_LIFE, 1.5);
        float hot = Mth.clamp(1f - t / 8f, 0f, 1f); // blanc puis ca devient bleu
        for (Vec3[] crack : cracks) {
            int n = Math.max(2, Math.round(crack.length * grow));
            Vec3[] pts = new Vec3[n];
            float[] w = new float[n], al = new float[n];
            for (int i = 0; i < n; i++) {
                pts[i] = o.add(crack[i]).add(0, 0.01, 0);
                w[i] = 1f - 0.8f * i / (crack.length - 1f);
                al[i] = fade;
            }
            GlowRibbons.strip(c, pose, pts, w, al, UP, 0.3f, 0.3f, 0.55f, 1f, 0.35f);
            GlowRibbons.strip(c, pose, pts, w, al, UP, 0.07f, 0.6f + 0.4f * hot, 0.85f + 0.15f * hot, 1f, 0.9f);
        }
    }

    // le flash quand la lame touche le sol
    private static void drawFlash(VertexConsumer c, Matrix4f pose, Vec3 o, float t) {
        if (t > 8f) return;
        float glow = 1f - t / 8f;
        int seg = 24;
        for (int i = 0; i < seg; i++) {
            float a0 = Mth.TWO_PI * i / seg, a1 = Mth.TWO_PI * (i + 1) / seg;
            GlowRibbons.ring(c, pose, o, a0, a1, 0f, 1.3f, 0.7f, 0.9f, 1f, 0.6f * glow, 0f);
        }
        if (t > 5f) return;
        float k = 1f - t / 5f;
        int n = 6;
        Vec3[] pts = new Vec3[n];
        float[] w = new float[n], al = new float[n];
        for (int i = 0; i < n; i++) {
            float f = (float) i / (n - 1);
            pts[i] = o.add(0, 2.6f * f, 0);
            w[i] = 1f - f * 0.7f;
            al[i] = k * (1f - f);
        }
        GlowRibbons.strip(c, pose, pts, w, al, null, 0.5f * k, 0.4f, 0.7f, 1f, 0.6f);
        GlowRibbons.strip(c, pose, pts, w, al, null, 0.1f, 1f, 1f, 1f, 0.9f);
    }
}
