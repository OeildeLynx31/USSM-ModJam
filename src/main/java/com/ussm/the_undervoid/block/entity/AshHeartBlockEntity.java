package com.ussm.the_undervoid.block.entity;

import com.ussm.the_undervoid.particle.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

// sert juste à faire la fumée à chaque tick comme le feu de camp
public class AshHeartBlockEntity extends BlockEntity {
    public AshHeartBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ASH_HEART.get(), pos, state);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, AshHeartBlockEntity heart) {
        RandomSource random = level.random;
        if (random.nextFloat() < 0.11f) {
            for (int i = 0; i < random.nextInt(2) + 2; i++) {
                level.addAlwaysVisibleParticle(ModParticles.BLACK_SIGNAL_SMOKE.get(), true,
                        pos.getX() + 0.5 + random.nextDouble() / 3.0 * (random.nextBoolean() ? 1 : -1),
                        pos.getY() + random.nextDouble() + random.nextDouble(),
                        pos.getZ() + 0.5 + random.nextDouble() / 3.0 * (random.nextBoolean() ? 1 : -1),
                        0.0, 0.07, 0.0);
            }
        }
    }
}
