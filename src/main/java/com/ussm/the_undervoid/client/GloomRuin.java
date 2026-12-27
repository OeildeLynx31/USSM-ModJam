package com.ussm.the_undervoid.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;

final class GloomRuin {
    private final List<MirageBlock> blocks = new ArrayList<>();
    private final BlockPos base;
    private final Vec3 beam;

    private GloomRuin(BlockPos pos, Direction across) {
        base = pos;
        beam = Vec3.atLowerCornerOf(across.getNormal());
        for (int x = -2; x <= 2; x++) {
            for (int y = 0; y <= 4; y++) {
                if (y == 4 && x < 0 || y > 0 && y < 3 && Math.abs(x) < 2) continue;
                var block = (x+y)%3 == 0 ? Blocks.CRACKED_DEEPSLATE_BRICKS : Blocks.DEEPSLATE_BRICKS;
                blocks.add(new MirageBlock(pos.relative(across,x).above(y),block.defaultBlockState(),0));
            }
        }
        blocks.add(new MirageBlock(pos.above(),Blocks.LANTERN.defaultBlockState(),14));
        blocks.add(new MirageBlock(pos.above(5).relative(across),Blocks.IRON_BARS.defaultBlockState(),0));
    }

    static GloomRuin find(LocalPlayer p, Vec3 forward, int side) {
        int distance = Mth.clamp((int)(UndervoidFog.fogEnd()*0.84),8,19);
        var center = BlockPos.containing(p.position().add(forward.yRot(0.27f*side).scale(distance)));
        for (int y : new int[]{0,1,-1,2,-2,-3}) {
            var pos = center.above(y);
            if (!MirageBlock.clear(p.clientLevel,pos)) continue;
            var ruin = new GloomRuin(pos,p.getDirection().getClockWise());
            if (ruin.blocks.stream().allMatch(b -> p.level().isEmptyBlock(b.pos()))) return ruin;
        }
        return null;
    }

    boolean tick(LocalPlayer p, int age) {
        if (p.distanceToSqr(Vec3.atCenterOf(base)) < 49 || blocks.stream().anyMatch(b -> !p.level().isEmptyBlock(b.pos()))) return false;
        if (age > 20 && age < 61) {
            Vec3 from = Vec3.atCenterOf(base.above());
            var target = p.getEyePosition().add(beam.scale((age-40)*0.43));
            for (int i=1;i<=7;i++) {
                var point = from.lerp(target,i/10.0);
                p.level().addParticle(ParticleTypes.GLOW,point.x,point.y,point.z,0,0,0);
            }
        }
        return true;
    }

    void render(RenderLevelStageEvent event) {
        for (var b : blocks) b.render(event);
        Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
    }
}
