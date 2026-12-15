package com.ussm.the_undervoid.block.entity;

import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.block.ModBlocks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, UnderVoidMod.MODID);

    public static final Supplier<BlockEntityType<SanityTotemBlockEntity>> SANITY_TOTEM =
            BLOCK_ENTITIES.register("sanity_totem", () ->
                    BlockEntityType.Builder.of(SanityTotemBlockEntity::new, ModBlocks.SANITY_TOTEM.get()).build(null));
    public static final Supplier<BlockEntityType<AshHeartBlockEntity>> ASH_HEART =
            BLOCK_ENTITIES.register("ash_heart", () ->
                    BlockEntityType.Builder.of(AshHeartBlockEntity::new, ModBlocks.ASH_HEART.get()).build(null));
    public static final Supplier<BlockEntityType<HazmatCorpseBlockEntity>> HAZMAT_CORPSE =
            BLOCK_ENTITIES.register("hazmat_corpse", () ->
                    BlockEntityType.Builder.of(HazmatCorpseBlockEntity::new,
                            ModBlocks.HAZMAT_CORPSE_1.get(), ModBlocks.HAZMAT_CORPSE_2.get(), ModBlocks.HAZMAT_CORPSE_3.get()).build(null));

    public static void register(IEventBus eventBus) {
        BLOCK_ENTITIES.register(eventBus);
    }
}
