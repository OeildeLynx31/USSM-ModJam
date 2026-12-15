package com.ussm.the_undervoid.block;

import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.block.custom.AshHeartBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import com.ussm.the_undervoid.particle.ModParticles;
import net.minecraft.server.level.ServerLevel;

@EventBusSubscriber(modid = UnderVoidMod.MODID)
public class TempleChestEvents {
    private static final ResourceLocation TEMPLE_LOOT =
            ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "chests/enera_temple");

    @SubscribeEvent
    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        if (!(level.getBlockEntity(pos) instanceof ChestBlockEntity chest)) return;
        // coffre déjà ouvert ne se reverrouille pas
        if (chest.getLootTable() == null || !chest.getLootTable().location().equals(TEMPLE_LOOT)) return;
        if (!heartLitNear(level, pos)) return;

        event.setCanceled(true);
        if (!level.isClientSide && event.getHand() == InteractionHand.MAIN_HAND) {
                level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.0f, 1.0f);
            event.getEntity().displayClientMessage(Component.translatable("message.the_undervoid.temple_chest_locked"), true);
            if (level instanceof ServerLevel server) {
                for (int i = 0; i < 2; i++) {
                    server.sendParticles(ModParticles.BLACK_SIGNAL_SMOKE.get(),
                            pos.getX() + 0.3 + i * 0.4, pos.getY() + 1.0, pos.getZ() + 0.5,
                            0, 0.0, 0.07, 0.0, 1.0);
                }
            }}
    }

    private static boolean heartLitNear(Level level, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-20, -12, -20), pos.offset(20, 12, 20))) {
            BlockState state = level.getBlockState(p);
            if (state.getBlock() instanceof AshHeartBlock && state.getValue(AshHeartBlock.LIT)) return true;
        }
        return false;
    }
}