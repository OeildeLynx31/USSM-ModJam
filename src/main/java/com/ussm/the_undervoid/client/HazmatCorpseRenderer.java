package com.ussm.the_undervoid.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.block.custom.HazmatCorpseBlock;
import com.ussm.the_undervoid.block.entity.HazmatCorpseBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

public class HazmatCorpseRenderer implements BlockEntityRenderer<HazmatCorpseBlockEntity> {
    private static final ResourceLocation[] TEXTURES = new ResourceLocation[3];

    static {
        for (int i = 0; i < 3; i++) {
            TEXTURES[i] = ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "textures/entity/hazmat_corpse_" + (i + 1) + ".png");
        }
    }

    private final HazmatCorpseModel[] models = new HazmatCorpseModel[3];

    public HazmatCorpseRenderer(BlockEntityRendererProvider.Context context) {
        for (int i = 0; i < 3; i++) {
            models[i] = new HazmatCorpseModel(context.bakeLayer(HazmatCorpseModel.LAYERS[i]));
        }
    }

    public static void draw(HazmatCorpseModel model, int pose, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        model.renderToBuffer(poseStack, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURES[pose - 1])), light, overlay, -1);
    }

    @Override
    public void render(HazmatCorpseBlockEntity corpse, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        if (!(corpse.getBlockState().getBlock() instanceof HazmatCorpseBlock block)) return;
        Direction facing = corpse.getBlockState().getValue(HazmatCorpseBlock.FACING);

        poseStack.pushPose();
        poseStack.translate(0.5, 1.5, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        poseStack.scale(-1f, -1f, 1f);
        draw(models[block.pose() - 1], block.pose(), poseStack, buffers, light, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    // le corps dépasse du bloc (bras, jambes, pic), sinon il disparait trop tôt
    @Override
    public AABB getRenderBoundingBox(HazmatCorpseBlockEntity corpse) {
        BlockPos pos = corpse.getBlockPos();
        return new AABB(pos).inflate(2, 0, 2).expandTowards(0, 2, 0);
    }
}
