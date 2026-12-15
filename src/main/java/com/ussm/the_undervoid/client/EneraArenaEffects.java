package com.ussm.the_undervoid.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.ussm.the_undervoid.UnderVoidMod;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

// le ciel de l'arene d'enera, le bas en violet pour faire le reflet
public class EneraArenaEffects extends DimensionSpecialEffects {
    public static final ResourceLocation SKY = ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "textures/environment/enera_sky.png");
    private static final int STACKS = 16;
    private static final int SLICES = 32;
    // etoiles a part sinon elles sont toutes floues dans la texture
    private static final int STAR_COUNT = 1800;
    private static final float[] STAR_QUADS = new float[STAR_COUNT * 12];
    private static final float[] STAR_INFO = new float[STAR_COUNT * 4]; // phase, vitesse, couleur, en bas

    static {
        java.util.Random r = new java.util.Random(4242);
        for (int i = 0; i < STAR_COUNT; i++) {
            float y = r.nextFloat() * 2f - 1f;
            float a = r.nextFloat() * Mth.TWO_PI;
            float h = Mth.sqrt(1f - y * y);
            Vec3 dir = new Vec3(h * Mth.cos(a), y, h * Mth.sin(a));
            Vec3 t1 = dir.cross(Math.abs(y) > 0.9f ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
            Vec3 t2 = dir.cross(t1);
            float size = 0.12f + (float) Math.pow(r.nextFloat(), 5) * 0.42f;
            Vec3 c = dir.scale(90);
            Vec3[] corners = {c.add(t1.scale(-size)).add(t2.scale(-size)), c.add(t1.scale(size)).add(t2.scale(-size)),
                    c.add(t1.scale(size)).add(t2.scale(size)), c.add(t1.scale(-size)).add(t2.scale(size))};
            for (int k = 0; k < 4; k++) {
                STAR_QUADS[i * 12 + k * 3] = (float) corners[k].x;
                STAR_QUADS[i * 12 + k * 3 + 1] = (float) corners[k].y;
                STAR_QUADS[i * 12 + k * 3 + 2] = (float) corners[k].z;
            }
            STAR_INFO[i * 4] = r.nextFloat() * Mth.TWO_PI;
            STAR_INFO[i * 4 + 1] = 0.03f + r.nextFloat() * 0.12f;
            STAR_INFO[i * 4 + 2] = r.nextFloat() < 0.25f ? 1f : 0f;
            STAR_INFO[i * 4 + 3] = y < 0 ? 1f : 0f;
        }
    }

    public EneraArenaEffects() {
        super(Float.NaN, false, SkyType.NONE, false, false);
    }

    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 fogColor, float brightness) {
        return fogColor;
    }

    @Override
    public boolean isFoggyAt(int x, int y) {
        return false;
    }

    @Nullable
    @Override
    public float[] getSunriseColor(float timeOfDay, float partialTicks) {
        return null;
    }

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelViewMatrix, Camera camera,
                             Matrix4f projectionMatrix, boolean isFoggy, Runnable setupFog) {
        float time = ticks + partialTick;
        Matrix4f pose = new Matrix4f(modelViewMatrix);
        pose.rotateY(skyRotation(time)); // ca tourne tout doucement

        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, SKY);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        float radius = 100f;
        for (int i = 0; i < STACKS; i++) {
            float v0 = (float) i / STACKS, v1 = (float) (i + 1) / STACKS;
            float p0 = Mth.HALF_PI - v0 * Mth.PI, p1 = Mth.HALF_PI - v1 * Mth.PI;
            for (int j = 0; j < SLICES; j++) {
                float u0 = (float) j / SLICES, u1 = (float) (j + 1) / SLICES;
                float a0 = u0 * Mth.TWO_PI, a1 = u1 * Mth.TWO_PI;
                vertex(buffer, pose, radius, p0, a0, u0, v0);
                vertex(buffer, pose, radius, p1, a0, u0, v1);
                vertex(buffer, pose, radius, p1, a1, u1, v1);
                vertex(buffer, pose, radius, p0, a1, u1, v0);
            }
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());

        // les etoiles en additif, qui scintilent
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA, com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder stars = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < STAR_COUNT; i++) {
            float alpha = 0.55f + 0.45f * Mth.sin(time * STAR_INFO[i * 4 + 1] + STAR_INFO[i * 4]);
            float cr = 0.92f, cg = 0.95f, cb = 1f;
            if (STAR_INFO[i * 4 + 2] > 0) { cr = 0.6f; cg = 0.92f; cb = 1f; }
            if (STAR_INFO[i * 4 + 3] > 0) { cr = 0.75f; cg = 0.85f; cb = 1f; alpha *= 0.5f; } // en bas c'est le reflet
            for (int k = 0; k < 4; k++) {
                stars.addVertex(pose, STAR_QUADS[i * 12 + k * 3], STAR_QUADS[i * 12 + k * 3 + 1], STAR_QUADS[i * 12 + k * 3 + 2])
                        .setColor(cr, cg, cb, alpha);
            }
        }
        BufferUploader.drawWithShader(stars.buildOrThrow());
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        return true;
    }

    // le sol miroir s'en sert aussi
    public static float skyRotation(float time) {
        return time * 0.0004f;
    }

    private static void vertex(BufferBuilder buffer, Matrix4f pose, float r, float pitch, float yaw, float u, float v) {
        float c = Mth.cos(pitch);
        buffer.addVertex(pose, r * c * Mth.cos(yaw), r * Mth.sin(pitch), r * c * Mth.sin(yaw)).setUv(u, v);
    }

    @Override
    public boolean renderClouds(ClientLevel level, int ticks, float partialTick, com.mojang.blaze3d.vertex.PoseStack poseStack,
                                double camX, double camY, double camZ, Matrix4f modelViewMatrix, Matrix4f projectionMatrix) {
        return true;
    }
}
