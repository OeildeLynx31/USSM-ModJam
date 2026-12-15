package com.ussm.the_undervoid.block.custom;

import com.mojang.serialization.MapCodec;
import com.ussm.the_undervoid.block.entity.HazmatCorpseBlockEntity;
import com.ussm.the_undervoid.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

public class HazmatCorpseBlock extends BaseEntityBlock {
    public static final MapCodec<HazmatCorpseBlock> CODEC = simpleCodec(properties -> new HazmatCorpseBlock(properties, 1));
    private static final BooleanProperty SEARCHED = BooleanProperty.create("searched");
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
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SEARCHED, false));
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
        builder.add(FACING, SEARCHED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (state.getValue(SEARCHED)) {
            player.displayClientMessage(Component.translatable("message.the_undervoid.corpse_searched"), true);
            return InteractionResult.CONSUME;
        }

        ItemStack journal = ModItems.HAZMAT_JOURNAL.get().forCorpse(pose, level.getRandom());
        ItemEntity drop = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, journal);
        drop.setDefaultPickUpDelay();
        if (!level.addFreshEntity(drop)) return InteractionResult.FAIL;

        level.setBlock(pos, state.setValue(SEARCHED, true), Block.UPDATE_CLIENTS);
        level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.8f, 0.8f);
        return InteractionResult.CONSUME;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        if (state.getValue(SEARCHED)) {
            for (ItemStack drop : drops) {
                if (drop.is(asItem())) {
                    drop.update(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY, data -> data.with(SEARCHED, true));
                }
            }
        }
        return drops;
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
