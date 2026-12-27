package com.ussm.the_undervoid.client;

import com.mojang.math.Axis;
import com.ussm.the_undervoid.block.ModBlocks;
import com.ussm.the_undervoid.oppression.Pressure.Cue;
import com.ussm.the_undervoid.worldgen.biome.ModBiomes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;

final class SurfaceTraces {
    private final List<Vec3> steps = new ArrayList<>();
    private Direction face;
    private BlockPos bark;
    private float yaw;

    void start(LocalPlayer p, Cue cue) {
        yaw = p.getYRot();
        if (cue != Cue.BRANCH && cue != Cue.PEEK && cue != Cue.STALK) return;
        var center = BlockPos.containing(p.position().add(Vec3.directionFromRotation(0,yaw).scale(4)));
        for (var pos : BlockPos.betweenClosed(center.offset(-4,0,-4),center.offset(4,2,4))) {
            var state = p.level().getBlockState(pos);
            if (!state.is(ModBlocks.VOID_LOG.get()) && !state.is(BlockTags.LOGS)) continue;
            var delta = p.position().subtract(Vec3.atCenterOf(pos));
            face = Direction.getNearest(delta.x,0,delta.z);
            if (!p.level().isEmptyBlock(pos.relative(face)) || delta.lengthSqr() < 5) continue;
            bark = pos.immutable();
            break;
        }
    }

    void step(LocalPlayer p, int index, int side) {
        if (!p.level().getBiome(p.blockPosition()).is(ModBiomes.GLOOM)) return;
        var front = Vec3.directionFromRotation(0,yaw);
        var point = p.position().add(front.scale(1.7 + index * 0.6))
                .add(front.z * (1.76 + index % 2 * 0.24) * side,0,-front.x * (1.76 + index % 2 * 0.24) * side);
        for (int dy : new int[]{0,-1,1}) {
            var feet = BlockPos.containing(point).above(dy);
            if (!MirageBlock.clear(p.clientLevel,feet)) continue;
            steps.add(new Vec3(point.x,feet.getY()+0.004,point.z));
            break;
        }
    }

    void rustle(LocalPlayer p) {
        if (bark == null) return;
        for (int y=1;y<=5;y++) {
            var pos = bark.relative(face).above(y);
            var leaves = p.level().getBlockState(pos);
            if (!leaves.is(BlockTags.LEAVES) && !leaves.is(ModBlocks.VOID_LEAVES.get())) continue;
            for (int i=0;i<7;i++) p.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK,leaves),
                    pos.getX()+p.getRandom().nextDouble(),pos.getY(),pos.getZ()+p.getRandom().nextDouble(),0,-0.05,0);
            break;
        }
    }

    void render(RenderLevelStageEvent event) {
        if (bark == null && steps.isEmpty()) return;
        var stack = event.getPoseStack();
        var camera = event.getCamera().getPosition();
        for (var step : steps) {
            var point = step.subtract(camera);
            stack.pushPose();
            stack.translate(point.x,point.y,point.z);
            stack.mulPose(Axis.YP.rotationDegrees(-yaw));
            mark(event,0,0,0.07,0.15f,0.005f,0.18f);
            mark(event,0,0,-0.09,0.13f,0.005f,0.09f);
            stack.popPose();
        }
        if (bark != null) {
            var point = Vec3.atCenterOf(bark).subtract(camera);
            stack.pushPose();
            stack.translate(point.x,point.y,point.z);
            stack.mulPose(Axis.YP.rotationDegrees(-face.toYRot()));
            stack.mulPose(Axis.ZP.rotationDegrees(-25));
            for (int i=-1;i<=1;i++) mark(event,i*0.095,0,0.503,0.024f,0.51f-i*i*0.1f,0.007f);
            stack.popPose();
        }
        Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
    }

    private void mark(RenderLevelStageEvent event, double x, double y, double z, float w, float h, float d) {
        var mc = Minecraft.getInstance();
        var stack = event.getPoseStack();
        stack.pushPose();
        stack.translate(x-w/2,y-h/2,z-d/2);
        stack.scale(w,h,d);
        mc.getBlockRenderer().renderSingleBlock(Blocks.BLACKSTONE.defaultBlockState(),stack,
                mc.renderBuffers().bufferSource(),0,OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
}
