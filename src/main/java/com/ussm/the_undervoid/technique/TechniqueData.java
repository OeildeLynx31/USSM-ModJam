package com.ussm.the_undervoid.technique;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public record TechniqueData(List<String> learned, List<String> slots, Map<String, Long> readyAt, List<Long> slotReady) {
    public static final int SLOTS = 4;
    public static final TechniqueData EMPTY = new TechniqueData(List.of(), List.of("", "", "", ""), Map.of(), List.of(0L, 0L, 0L, 0L));

    public static final Codec<TechniqueData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.listOf().fieldOf("learned").forGetter(TechniqueData::learned),
            Codec.STRING.listOf().fieldOf("slots").forGetter(TechniqueData::slots),
            Codec.unboundedMap(Codec.STRING, Codec.LONG).fieldOf("ready_at").forGetter(TechniqueData::readyAt),
            // optional pour nos vieux mondes de test
            Codec.LONG.listOf().optionalFieldOf("slot_ready", List.of(0L, 0L, 0L, 0L)).forGetter(TechniqueData::slotReady)
    ).apply(instance, TechniqueData::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, TechniqueData> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

    public boolean knows(String id) {
        return learned.contains(id);
    }

    public String slot(int slot) {
        return slot >= 0 && slot < slots.size() ? slots.get(slot) : "";
    }

    public long readyAt(String id) {
        return readyAt.getOrDefault(id, 0L);
    }

    public long slotReadyAt(int slot) {
        long own = slot < slotReady.size() ? slotReady.get(slot) : 0L;
        return Math.max(own, readyAt(slot(slot)));
    }

    public TechniqueData learn(String id) {
        if (knows(id)) return this;
        List<String> newLearned = new ArrayList<>(learned);
        newLearned.add(id);
        TechniqueData data = new TechniqueData(List.copyOf(newLearned), slots, readyAt, slotReady);
        // si y'a une case vide on la met direct dedans
        for (int i = 0; i < SLOTS; i++) {
            if (data.slot(i).isEmpty() && !slots.contains(id)) {
                return data.equip(i, id);
            }
        }
        return data;
    }

    public TechniqueData equip(int slot, String id) {
        List<String> newSlots = new ArrayList<>(slots);
        while (newSlots.size() < SLOTS) newSlots.add("");
        // pas deux fois la meme technique dans la barre
        for (int i = 0; i < newSlots.size(); i++) {
            if (!id.isEmpty() && newSlots.get(i).equals(id)) newSlots.set(i, "");
        }
        newSlots.set(slot, id);
        return new TechniqueData(learned, List.copyOf(newSlots), readyAt, slotReady);
    }

    // le cooldown va sur la technique ET sur la case ou elle etait
    public TechniqueData cooldown(String id, long until) {
        Map<String, Long> ready = new HashMap<>(readyAt);
        ready.put(id, until);
        List<Long> slotsReady = new ArrayList<>(slotReady);
        while (slotsReady.size() < SLOTS) slotsReady.add(0L);
        for (int i = 0; i < SLOTS; i++) {
            if (slot(i).equals(id)) slotsReady.set(i, until);
        }
        return new TechniqueData(learned, slots, Map.copyOf(ready), List.copyOf(slotsReady));
    }
}
