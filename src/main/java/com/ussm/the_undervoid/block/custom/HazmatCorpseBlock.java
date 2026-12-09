package com.ussm.the_undervoid.block.custom;

import com.mojang.serialization.MapCodec;
import com.ussm.the_undervoid.block.entity.HazmatCorpseBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

// cadavre en hazmat : bloc de déco, le modèle est dessiné par HazmatCorpseRenderer
public class HazmatCorpseBlock extends BaseEntityBlock {
    public static final MapCodec<HazmatCorpseBlock> CODEC = simpleCodec(properties -> new HazmatCorpseBlock(properties, 1));
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    // une forme par pose : 1 = sur le pic, 2 = assis, 3 = allongé
    private static final VoxelShape[] SHAPES = {
            box(4, 0, 4, 12, 16, 12),
            box(2, 0, 2, 14, 12, 14),
            box(0, 0, 0, 16, 6, 16)
    };

    private final int pose;

    public HazmatCorpseBlock(Properties properties, int pose) {
        super(properties);
        this.pose = pose;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public int pose() {
        return pose;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[pose - 1];
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HazmatCorpseBlockEntity(pos, state);
    }
}
