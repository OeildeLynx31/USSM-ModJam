package com.ussm.the_undervoid.client.technique.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.client.technique.TechniqueFx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

@EventBusSubscriber(modid = UnderVoidMod.MODID, value = Dist.CLIENT)
public class BladeStormFx implements TechniqueFx {
    private static final List<Arc> ARCS = new ArrayList<>();
    private static final Set<Integer> STOPPED = new HashSet<>();

    private record Arc(int entity, int born, Vec3 look, float roll, float radius, float span, float width, float dist,
                       float tilt, int life, boolean reverse, float bright) {
    }

    @Override
    public void start(Player player, int stage) {
        RandomSource r = player.getRandom();
        if (stage == 0) {
            STOPPED.remove(player.getId());
        } else if (stage == 3) {
            STOPPED.add(player.getId());
        } else if (stage == 1) {
            for (int i = 0; i < 2; i++) {
                addArc(player, r.nextFloat() * Mth.TWO_PI, 1.2f + r.nextFloat() * 0.5f, 2.0f + r.nextFloat() * 0.7f,
                        0.22f + r.nextFloat() * 0.12f, 1.3f + r.nextFloat() * 0.4f, 1.0f + r.nextFloat() * 0.35f, 5, 0.9f);
            }
            if (player == Minecraft.getInstance().player) EarthStrikeFx.shake(0.4f, 3);
        } else if (stage == 2) {
            // la derniere bien a plat et plus grosse
            addArc(player, (r.nextFloat() - 0.5f) * 0.25f, 2.2f, 3.3f, 0.5f, 1.0f, 0.6f, 8, 1.4f);
            if (player == Minecraft.getInstance().player) EarthStrikeFx.shake(1.4f, 6);
        }
    }

    @Override
    public int animationTicks() {
        return 31;
    }

    @Override
    public boolean animate(PlayerModel<?> model, Player player, float age) {
        if (STOPPED.contains(player.getId())) return false;
        float side = player.getMainArm() == HumanoidArm.RIGHT ? 1f : -1f;
        ModelPart arm = side > 0 ? model.rightArm : model.leftArm;
        ModelPart other = side > 0 ? model.leftArm : model.rightArm;
        if (age < 25f) {
            // les bras partent dans tous les sens trop vite
            float w = Mth.clamp(age / 2f, 0f, 1f);
            pose(arm, w, -1.7f + 0.9f * Mth.sin(age * 2.7f), side * (-0.3f + 0.8f * Mth.sin(age * 1.9f + 1f)), side * 0.6f * Mth.cos(age * 3.3f));
            pose(other, w, -1.1f + 0.3f * Mth.sin(age * 2.1f), side * 0.5f, 0f);
            model.body.yRot = side * 0.22f * Mth.sin(age * 1.3f) * w;
        } else {
            // grande coupe de la fin
            float t = Mth.clamp((age - 25f) / 3f, 0f, 1f);
            float w = 1f - Mth.clamp((age - 28f) / 3f, 0f, 1f);
            pose(arm, w, -1.45f, side * Mth.lerp(t, 0.9f, -1.1f), 0f);
            pose(other, w, -0.5f, 0f, side * 0.4f);
            model.body.yRot = side * Mth.lerp(t, 0.35f, -0.45f) * w;
        }
        return true;
    }

    static void pose(ModelPart part, float w, float x, float y, float z) {
        part.xRot = Mth.lerp(w, part.xRot, x);
        part.yRot = Mth.lerp(w, part.yRot, y);
        part.zRot = Mth.lerp(w, part.zRot, z);
    }

    public static void addArc(Player player, float roll, float radius, float span, float width, float dist, float tilt, int life, float bright) {
        if (ARCS.size() > 48) return;
        ARCS.add(new Arc(player.getId(), Minecraft.getInstance().levelRenderer.getTicks(), player.getViewVector(1f), roll, radius, span,
                width, dist, tilt, life, player.getRandom().nextBoolean(), bright));
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || ARCS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { ARCS.clear(); STOPPED.clear(); return; }
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float now = mc.levelRenderer.getTicks() + pt;
        Vec3 cam = event.getCamera().getPosition();
        Matrix4f pose = event.getPoseStack().last().pose();

        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer c = buffers.getBuffer(RenderType.dragonRays());
        Iterator<Arc> it = ARCS.iterator();
        while (it.hasNext()) {
            Arc arc = it.next();
            float age = now - arc.born;
            Entity e = mc.level.getEntity(arc.entity);
            if (age > arc.life || age < -40 || e == null || e.isRemoved()) {
                it.remove();
                continue;
            }
            if (age >= 0) drawArc(c, pose, arc, e.getEyePosition(pt).subtract(cam), age);
        }
        buffers.endBatch(RenderType.dragonRays());
    }

    private static void drawArc(VertexConsumer c, Matrix4f pose, Arc arc, Vec3 eye, float age) {
        Vec3 f = arc.look;
        Vec3 r = f.cross(new Vec3(0, 1, 0));
        r = r.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : r.normalize();
        Vec3 u = r.cross(f).normalize();
        float cr = Mth.cos(arc.roll), sr = Mth.sin(arc.roll);
        Vec3 s = r.scale(cr).add(u.scale(sr));
        Vec3 n = u.scale(cr).subtract(r.scale(sr));
        Vec3 m = f.scale(Mth.cos(arc.tilt)).add(n.scale(Mth.sin(arc.tilt)));
        Vec3 center = eye.add(f.scale(arc.dist)).subtract(n.scale(arc.radius * 0.55f)).add(0, -0.12, 0);

        float head = Mth.clamp(age / 1.5f, 0f, 1f);
        float fade = 1f - Mth.clamp((age - 1f) / (arc.life - 1f), 0f, 1f);
        fade = fade * fade * arc.bright;
        int seg = 20;
        Vec3 pOut = null, pIn = null, pCore = null, pHalo = null;
        float pA = 0f;
        for (int i = 0; i <= seg; i++) {
            float t = head * i / seg;
            float a = (t - 0.5f) * arc.span * (arc.reverse ? -1f : 1f);
            float w = arc.width * (float) Math.pow(Mth.sin(t * Mth.PI), 0.8);
            Vec3 dir = s.scale(Mth.sin(a)).add(m.scale(Mth.cos(a)));
            Vec3 out = center.add(dir.scale(arc.radius));
            Vec3 in = center.add(dir.scale(arc.radius - w));
            Vec3 core = center.add(dir.scale(arc.radius - w * 0.3f));
            Vec3 halo = center.add(dir.scale(arc.radius + w * 0.25f));
            float alpha = fade * (0.35f + 0.65f * (head > 0 ? t / head : 0f));
            if (pOut != null) {
                quad(c, pose, pIn, 0f, pOut, pA * 0.7f, out, alpha * 0.7f, in, 0f, 0.4f, 0.78f, 1f);
                quad(c, pose, pCore, pA * 0.4f, pOut, pA, out, alpha, core, alpha * 0.4f, 0.92f, 0.97f, 1f);
                quad(c, pose, pOut, pA * 0.5f, pHalo, 0f, halo, 0f, out, alpha * 0.5f, 0.5f, 0.85f, 1f);
            }
            pOut = out;
            pIn = in;
            pCore = core;
            pHalo = halo;
            pA = alpha;
        }
    }

    static void quad(VertexConsumer c, Matrix4f pose, Vec3 a, float aa, Vec3 b, float ba, Vec3 d, float da, Vec3 e, float ea, float r, float g, float bl) {
        tri(c, pose, a, aa, b, ba, d, da, r, g, bl);
        tri(c, pose, a, aa, d, da, e, ea, r, g, bl);
    }

    static void tri(VertexConsumer c, Matrix4f pose, Vec3 a, float aa, Vec3 b, float ba, Vec3 d, float da, float r, float g, float bl) {
        vertex(c, pose, a, aa, r, g, bl);
        vertex(c, pose, b, ba, r, g, bl);
        vertex(c, pose, d, da, r, g, bl);
        // et dans l'autre sens
        vertex(c, pose, a, aa, r, g, bl);
        vertex(c, pose, d, da, r, g, bl);
        vertex(c, pose, b, ba, r, g, bl);
    }

    private static void vertex(VertexConsumer c, Matrix4f pose, Vec3 p, float alpha, float r, float g, float b) {
        c.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, Mth.clamp(alpha, 0f, 1f));
    }
}
