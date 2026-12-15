package com.ussm.the_undervoid.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

// ne stocke rien, il sert juste à brancher le renderer
public class HazmatCorpseBlockEntity extends BlockEntity {
    public HazmatCorpseBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HAZMAT_CORPSE.get(), pos, state);
    }
}
