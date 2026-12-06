package com.ussm.the_undervoid.network;

import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.worldgen.dimension.ModDimensions;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Collection;

@EventBusSubscriber(modid = UnderVoidMod.MODID)
public final class GlitchEvents {
    private GlitchEvents() {
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getTo().equals(ModDimensions.UNDERVOID_DIM_LEVEL_KEY)) {
            showGlitch(player);
        }
    }

    @SubscribeEvent
    public static void registerCommand(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("glitch")
                .requires(source -> source.hasPermission(2))
                .then(Commands.argument("players", EntityArgument.players())
                        .executes(context -> {
                            Collection<ServerPlayer> players = EntityArgument.getPlayers(context, "players");
                            players.forEach(GlitchEvents::showGlitch);
                            context.getSource().sendSuccess(() -> Component.translatableWithFallback(
                                    "commands.the_undervoid.glitch.success", "Glitch sent to %s player(s).", players.size()), false);
                            return players.size();
                        })));
    }

    private static void showGlitch(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, GlitchPayload.INSTANCE);
    }
}
