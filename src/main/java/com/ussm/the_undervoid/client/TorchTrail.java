package com.ussm.the_undervoid.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;

final class TorchTrail {
    private final List<MirageBlock> torches = new ArrayList<>(3);

    static TorchTrail find(LocalPlayer player, Vec3 forward, int side, boolean soul) {
        var world = player.clientLevel;
        var block = (soul ? Blocks.SOUL_TORCH : Blocks.TORCH).defaultBlockState();
        TorchTrail trail = new TorchTrail();
        for (float angle : new float[]{0.28f, -0.28f, 0.06f, 0.51f, -0.51f}) {
            trail.torches.clear();
            int y = player.getBlockY();
            for (int step = 0; step < 3; step++) {
                Vec3 offset = forward.yRot(side * (angle + 0.045f * step)).scale(5.5 + 3.5 * step);
                BlockPos base = BlockPos.containing(player.position().add(offset)).atY(y);
                for (int dy : new int[]{0, -1, 1, -2, 2}) {
                    BlockPos pos = base.above(dy);
                    if (!MirageBlock.clear(world, pos)) continue;
                    if (world.clip(new ClipContext(player.getEyePosition(), Vec3.atCenterOf(pos),
                            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) continue;
                    trail.torches.add(new MirageBlock(pos, block, 15));
                    y = pos.getY();
                    break;
                }
            }
            if (trail.torches.size() >= 2) return trail;
        }
        return null;
    }

    boolean tick(LocalPlayer player, int age) {
        var world = player.clientLevel;
        for (var it = torches.iterator(); it.hasNext();) {
            MirageBlock torch = it.next();
            Vec3 flame = Vec3.atCenterOf(torch.pos()).add(0, 0.2, 0);
            double distance = player.distanceToSqr(flame);
            if (distance > 900 || !MirageBlock.clear(world, torch.pos())) {
                it.remove();
            } else if (distance < 9 || age >= 172 - torches.size() * 9) {
                OppressionEffects.play(SoundEvents.CANDLE_EXTINGUISH, flame, 0.48f, 0.87f);
                world.addParticle(ParticleTypes.LARGE_SMOKE, flame.x, flame.y, flame.z, 0, 0.025, 0);
                it.remove();
            } else if (age % 4 == 0) {
                world.addParticle(torch.state().is(Blocks.SOUL_TORCH) ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME,
                        flame.x, flame.y, flame.z, 0, 0, 0);
            }
        }
        return !torches.isEmpty();
    }

    void render(RenderLevelStageEvent event) {
        for (MirageBlock torch : torches) torch.render(event);
        Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
    }
}
