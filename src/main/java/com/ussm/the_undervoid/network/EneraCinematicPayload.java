package com.ussm.the_undervoid.network;

import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.client.EneraCinematic;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

// heart = le coeur de cendre, pour savoir ou ouvrir la faille
@EventBusSubscriber(modid = UnderVoidMod.MODID)
public record EneraCinematicPayload(int stage, BlockPos heart) implements CustomPacketPayload {
    private static final Type<EneraCinematicPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "enera_cinematic"));
    private static final StreamCodec<RegistryFriendlyByteBuf, EneraCinematicPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, EneraCinematicPayload::stage,
            BlockPos.STREAM_CODEC, EneraCinematicPayload::heart,
            EneraCinematicPayload::new);

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (payload, ctx) -> EneraCinematic.setStage(payload.stage(), payload.heart()));
    }

    @Override
    public Type<EneraCinematicPayload> type() {
        return TYPE;
    }
}
