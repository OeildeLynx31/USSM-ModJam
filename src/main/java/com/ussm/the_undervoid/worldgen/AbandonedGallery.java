package com.ussm.the_undervoid.worldgen;

import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.block.ModBlocks;
import com.ussm.the_undervoid.worldgen.dimension.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AbandonedGallery extends Feature<NoneFeatureConfiguration> {
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, UnderVoidMod.MODID);

    static {
        FEATURES.register("abandoned_gallery", AbandonedGallery::new);
    }

    public AbandonedGallery() {
        super(NoneFeatureConfiguration.CODEC);
    }

    private static boolean rock(WorldGenLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.is(ModBlocks.DARK_DEEPSLATE.get()) || state.is(ModBlocks.DARK_DIRT.get())
                || state.is(ModBlocks.VOID_STONE.get()) || state.is(ModBlocks.DIRTY_VOID_STONE.get())
                || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.STONE);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        if (!level.getLevel().dimension().equals(ModDimensions.UNDERVOID_DIM_LEVEL_KEY)) return false;
        var random = context.random();
        int x = context.origin().getX() & ~15;
        int z = context.origin().getZ() & ~15;
        int top = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x+8, z+8);
        for (int attempt = 0; attempt < 8; attempt++) {
            var dir = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            var base = new BlockPos(x+5+random.nextInt(6),0,z+5+random.nextInt(6)).relative(dir,-4);
            for (int y = Math.min(98, top-6); y > level.getMinBuildHeight()+8; y--) {
                var lip = base.atY(y);
                if (!level.isEmptyBlock(lip) || !level.isEmptyBlock(lip.above()) || !rock(level,lip.below())) continue;
                if (carve(level,lip,dir)) return true;
            }
        }
        return false;
    }

    static boolean carve(WorldGenLevel level, BlockPos lip, Direction dir) {
        var side = dir.getClockWise();
        for (int i=1;i<=8;i++) {
            var feet = lip.relative(dir,i).below(Math.min(i,4));
            if (i <= 3 && !level.isEmptyBlock(lip.relative(dir,i))) return false;
            for (int dy=-1; dy <= (i<=4 ? 3 : 2) && feet.getY()+dy < lip.getY(); dy++) {
                var cell = feet.above(dy);
                if (!rock(level,cell) || !rock(level,cell.relative(side)) || !rock(level,cell.relative(side,-1))) return false;
            }
        }
        for (int i=1;i<=7;i++) {
            var feet = lip.relative(dir,i).below(Math.min(i,4));
            for (int dy=0; dy < (i<=4 ? 3 : 2) && feet.getY()+dy < lip.getY(); dy++) {
                level.setBlock(feet.above(dy), Blocks.CAVE_AIR.defaultBlockState(), 2);
            }
        }
        level.setBlock(lip.relative(dir,5).below(4), Blocks.CANDLE.defaultBlockState(), 2);
        return true;
    }
}
