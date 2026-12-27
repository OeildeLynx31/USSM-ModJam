package com.ussm.the_undervoid.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

record MirageBlock(BlockPos pos, BlockState state, int light) {
    static boolean clear(ClientLevel world, BlockPos pos) {
        return world.hasChunkAt(pos) && world.isEmptyBlock(pos) && world.isEmptyBlock(pos.above())
                && world.getBlockState(pos.below()).isFaceSturdy(world, pos.below(), Direction.UP);
    }

    void render(RenderLevelStageEvent event) {
        var mc = Minecraft.getInstance();
        Vec3 camera = event.getCamera().getPosition();
        var pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
        int packed = LevelRenderer.getLightColor(mc.level, pos);
        mc.getBlockRenderer().renderSingleBlock(state, pose, mc.renderBuffers().bufferSource(),
                LightTexture.pack(Math.max(light, LightTexture.block(packed)), LightTexture.sky(packed)), OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
