package com.ussm.the_undervoid.client.technique.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.ussm.the_undervoid.technique.entity.VoidSlashEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class VoidSlashRenderer extends EntityRenderer<VoidSlashEntity> {
    // en gros pareil que les eclairs, ca brille et on le voit des 2 cotés
    public static final RenderType GLOW = RenderType.create("the_undervoid_technique_glow", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS, 1536, false, false,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_LIGHTNING_SHADER)
                    .setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setOutputState(RenderStateShard.WEATHER_TARGET)
                    .createCompositeState(false));

    private static final int SEG = 18;
    private static final float RADIUS = 1.9f;
    private static final float SPAN = 1.2f;
    private static final float THICK = 0.45f;

    private static final float[] WHITE = {0.9f, 0.96f, 1f};
    private static final float[] LIGHT = {0.55f, 0.8f, 1f};
    private static final float[] BLUE = {0.3f, 0.55f, 1f};

    public VoidSlashRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(VoidSlashEntity entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        float alpha = entity.alpha(partialTicks);
        Vec3 forward = entity.dir();
        if (alpha <= 0.01f || forward.lengthSqr() < 1e-4) return;
        forward = forward.normalize();
        Vec3 side = VoidSlashEntity.side(forward);
        Vec3 up = side.cross(forward);
        float age = entity.age(partialTicks);
        float size = 0.55f + 0.45f * Mth.clamp(age / 2f, 0f, 1f);
        alpha *= 0.9f + 0.1f * Mth.sin(age * 2.7f);

        Matrix4f pose = poseStack.last().pose();
        VertexConsumer consumer = buffer.getBuffer(GLOW);
        crescent(consumer, pose, forward, side, up, 0f, size, alpha);
        if (!entity.isStopped()) {
            // 2 echos derriere pour faire genre ca va trop vite
            float echo = alpha * Mth.clamp((age - 0.5f) / 1.5f, 0f, 1f);
            crescent(consumer, pose, forward, side, up, -0.55f, size * 0.93f, echo * 0.3f);
            crescent(consumer, pose, forward, side, up, -1.1f, size * 0.86f, echo * 0.12f);
        }
    }

    private static void crescent(VertexConsumer c, Matrix4f pose, Vec3 f, Vec3 s, Vec3 u, float back, float size, float a) {
        float r = RADIUS * size;
        Vec3 center = f.scale(back - r * 0.55f);
        Vec3[] out = new Vec3[SEG + 1], in = new Vec3[SEG + 1], n = new Vec3[SEG + 1];
        float[] w = new float[SEG + 1], tip = new float[SEG + 1];
        for (int i = 0; i <= SEG; i++) {
            float ang = -SPAN + 2f * SPAN * i / SEG;
            w[i] = Mth.cos(ang / SPAN * Mth.HALF_PI);
            tip[i] = Mth.sqrt(w[i]);
            n[i] = f.scale(Mth.cos(ang)).add(s.scale(Mth.sin(ang)));
            out[i] = center.add(n[i].scale(r));
            in[i] = center.add(n[i].scale(r - THICK * size * w[i]));
        }

        for (int i = 0; i < SEG; i++) {
            int j = i + 1;
            band(c, pose, in[i], out[i], out[j], in[j], BLUE, 0.2f * a * w[i], 0.2f * a * w[j], WHITE, 0.85f * a * tip[i], 0.85f * a * tip[j]);
            band(c, pose, out[i], out[i].add(n[i].scale(0.35f * size * w[i])), out[j].add(n[j].scale(0.35f * size * w[j])), out[j],
                    LIGHT, 0.45f * a * tip[i], 0.45f * a * tip[j], LIGHT, 0f, 0f);
            band(c, pose, in[i], in[i].subtract(n[i].scale(0.7f * size * w[i])), in[j].subtract(n[j].scale(0.7f * size * w[j])), in[j],
                    BLUE, 0.22f * a * w[i], 0.22f * a * w[j], BLUE, 0f, 0f);
            // le bord en vertical aussi, sinon de profil on voit juste un trait
            for (int k = -1; k <= 1; k += 2) {
                Vec3 ci = u.scale(k * 0.12f * size * tip[i]), cj = u.scale(k * 0.12f * size * tip[j]);
                band(c, pose, out[i], out[i].add(ci), out[j].add(cj), out[j], WHITE, 0.95f * a * tip[i], 0.95f * a * tip[j], WHITE, 0f, 0f);
                Vec3 hi = u.scale(k * 0.4f * size * tip[i]), hj = u.scale(k * 0.4f * size * tip[j]);
                band(c, pose, out[i], out[i].add(hi), out[j].add(hj), out[j], LIGHT, 0.3f * a * tip[i], 0.3f * a * tip[j], LIGHT, 0f, 0f);
            }
        }
    }

    public static void band(VertexConsumer c, Matrix4f pose, Vec3 a0, Vec3 b0, Vec3 b1, Vec3 a1,
                            float[] ca, float alphaA0, float alphaA1, float[] cb, float alphaB0, float alphaB1) {
        vertex(c, pose, a0, ca, alphaA0);
        vertex(c, pose, b0, cb, alphaB0);
        vertex(c, pose, b1, cb, alphaB1);
        vertex(c, pose, a1, ca, alphaA1);
    }

    private static void vertex(VertexConsumer c, Matrix4f pose, Vec3 p, float[] col, float alpha) {
        c.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(col[0], col[1], col[2], Math.max(0f, alpha));
    }

    @Override
    public ResourceLocation getTextureLocation(VoidSlashEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
