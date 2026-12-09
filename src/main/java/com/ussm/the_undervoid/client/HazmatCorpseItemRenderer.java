package com.ussm.the_undervoid.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ussm.the_undervoid.block.custom.HazmatCorpseBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

// les cadavres dans l'inventaire et en main
public class HazmatCorpseItemRenderer extends BlockEntityWithoutLevelRenderer {
    private final HazmatCorpseModel[] models = new HazmatCorpseModel[3];

    public HazmatCorpseItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        if (!(stack.getItem() instanceof BlockItem item) || !(item.getBlock() instanceof HazmatCorpseBlock block)) return;
        int pose = block.pose();
        if (models[pose - 1] == null) {
            models[pose - 1] = new HazmatCorpseModel(Minecraft.getInstance().getEntityModels().bakeLayer(HazmatCorpseModel.LAYERS[pose - 1]));
        }
        poseStack.pushPose();
        poseStack.translate(0.5, 1.5, 0.5);
        poseStack.scale(-1f, -1f, 1f);
        HazmatCorpseRenderer.draw(models[pose - 1], pose, poseStack, buffers, light, overlay);
        poseStack.popPose();
    }
}
