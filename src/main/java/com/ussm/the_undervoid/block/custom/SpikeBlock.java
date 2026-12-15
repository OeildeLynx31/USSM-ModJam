package com.ussm.the_undervoid.block.custom;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

// pic de déco, le modèle fait 30 pixels de haut mais la collision reste à 1 bloc
public class SpikeBlock extends Block {
    public static final MapCodec<SpikeBlock> CODEC = simpleCodec(SpikeBlock::new);
    private static final VoxelShape SHAPE = box(4, 0, 4, 12, 16, 12);

    public SpikeBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
