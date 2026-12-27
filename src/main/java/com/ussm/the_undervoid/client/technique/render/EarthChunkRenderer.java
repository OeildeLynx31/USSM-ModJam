package com.ussm.the_undervoid.client.technique.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ussm.the_undervoid.technique.entity.EarthChunkEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

public class EarthChunkRenderer extends EntityRenderer<EarthChunkEntity> {
    private final BlockRenderDispatcher blocks;

    public EarthChunkRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blocks = context.getBlockRenderDispatcher();
        this.shadowRadius = 0.45f;
    }

    @Override
    public void render(EarthChunkEntity entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        // plus c'est gros moins ca tourne vite
        float slow = 1f / Math.max(1f, entity.getSize() * 0.6f);
        float spin = Mth.lerp(partialTicks, entity.spinO, entity.spin) * slow;
        poseStack.pushPose();
        poseStack.translate(0f, entity.getSize() / 2f, 0f);
        poseStack.mulPose(Axis.YP.rotationDegrees(entityYaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(spin));
        poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTicks, entity.rollO, entity.roll) * slow));
        for (EarthChunkEntity.Part part : entity.getBlocks()) {
            BlockState state = part.state();
            if (state.getRenderShape() != RenderShape.MODEL) continue;
            poseStack.pushPose();
            poseStack.translate(part.x(), part.y(), part.z());
            poseStack.scale(0.98f, 0.98f, 0.98f);
            poseStack.translate(-0.5f, -0.5f, -0.5f);
            blocks.renderSingleBlock(state, poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY);
            poseStack.popPose();
        }
        poseStack.popPose();
        shadowRadius = 0.45f * entity.getSize();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(EarthChunkEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
