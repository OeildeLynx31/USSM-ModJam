package com.ussm.the_undervoid.network;

import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.client.OppressionEffects;
import com.ussm.the_undervoid.oppression.Pressure.Cue;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = UnderVoidMod.MODID)
public record PressurePayload(int atmosphere, Cue cue, int stormAge, boolean manual) implements CustomPacketPayload {
    private static final Type<PressurePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "pressure"));
    private static final StreamCodec<RegistryFriendlyByteBuf, PressurePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PressurePayload::atmosphere,
            ByteBufCodecs.VAR_INT.map(i -> Cue.values()[i], Cue::ordinal), PressurePayload::cue,
            ByteBufCodecs.VAR_INT, PressurePayload::stormAge,
            ByteBufCodecs.BOOL, PressurePayload::manual,
            PressurePayload::new);

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("4").playToClient(TYPE, CODEC, (payload, context) -> OppressionEffects.receive(payload));
    }

    @Override
    public Type<PressurePayload> type() {
        return TYPE;
    }
}
