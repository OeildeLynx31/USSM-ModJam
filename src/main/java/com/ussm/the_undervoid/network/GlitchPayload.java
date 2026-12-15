package com.ussm.the_undervoid.network;

import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.client.ScreenGlitch;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = UnderVoidMod.MODID)
public record GlitchPayload() implements CustomPacketPayload {
    public static final GlitchPayload INSTANCE = new GlitchPayload();
    private static final Type<GlitchPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "screen_glitch"));
    private static final StreamCodec<RegistryFriendlyByteBuf, GlitchPayload> CODEC = StreamCodec.unit(INSTANCE);

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (payload, context) -> ScreenGlitch.queue());
    }

    @Override
    public Type<GlitchPayload> type() {
        return TYPE;
    }
}
