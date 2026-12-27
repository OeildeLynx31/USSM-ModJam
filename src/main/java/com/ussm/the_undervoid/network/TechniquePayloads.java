package com.ussm.the_undervoid.network;

import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.client.technique.TechniqueClient;
import com.ussm.the_undervoid.technique.TechniqueEvents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = UnderVoidMod.MODID)
public class TechniquePayloads {
    public record Use(int slot) implements CustomPacketPayload {
        static final Type<Use> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "technique_use"));
        static final StreamCodec<RegistryFriendlyByteBuf, Use> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Use::slot, Use::new);

        @Override
        public Type<Use> type() {
            return TYPE;
        }
    }

    // id vide = on vide la case
    public record Equip(int slot, String id) implements CustomPacketPayload {
        static final Type<Equip> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "technique_equip"));
        static final StreamCodec<RegistryFriendlyByteBuf, Equip> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Equip::slot, ByteBufCodecs.STRING_UTF8, Equip::id, Equip::new);

        @Override
        public Type<Equip> type() {
            return TYPE;
        }
    }

    public record Fx(int entityId, String id, int stage) implements CustomPacketPayload {
        static final Type<Fx> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "technique_fx"));
        static final StreamCodec<RegistryFriendlyByteBuf, Fx> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Fx::entityId, ByteBufCodecs.STRING_UTF8, Fx::id, ByteBufCodecs.VAR_INT, Fx::stage, Fx::new);

        @Override
        public Type<Fx> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(Use.TYPE, Use.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                TechniqueEvents.use(player, payload.slot());
            }
        });
        registrar.playToServer(Equip.TYPE, Equip.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) TechniqueEvents.equip(player, payload.slot(), payload.id());
        });
        registrar.playToClient(Fx.TYPE, Fx.CODEC, (payload, context) ->
                TechniqueClient.onFx(payload.entityId(), payload.id(), payload.stage()));
    }
}
