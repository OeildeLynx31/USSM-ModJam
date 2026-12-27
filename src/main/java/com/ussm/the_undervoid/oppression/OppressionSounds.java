package com.ussm.the_undervoid.oppression;

import com.ussm.the_undervoid.UnderVoidMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class OppressionSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, UnderVoidMod.MODID);
    public static final Supplier<SoundEvent> KNOCKS = sound("knocks");
    public static final Supplier<SoundEvent> RATTLE = sound("rattle");
    public static final Supplier<SoundEvent> HISS = sound("hiss");
    public static final Supplier<SoundEvent> STRIDE = sound("stride");
    public static final Supplier<SoundEvent> BREATH = sound("breath");
    public static final Supplier<SoundEvent> SPLINTER = sound("splinter");
    public static final Supplier<SoundEvent> RUMBLE = sound("rumble");
    public static final Supplier<SoundEvent> BLOOM = sound("bloom");
    public static final Supplier<SoundEvent> WIND = sound("wind");
    public static final Supplier<SoundEvent> GALE = sound("gale");
    public static final Supplier<SoundEvent> RETREAT = sound("retreat");

    public static final Supplier<SoundEvent> PASSAGE = sound("passage");
    public static final Supplier<SoundEvent> FILTER = sound("filter");
    public static final Supplier<SoundEvent> CRY = sound("cry");
    public static final Supplier<SoundEvent> COUGH = sound("cough");
    public static final Supplier<SoundEvent> RADIO = sound("radio");

    private static Supplier<SoundEvent> sound(String id) {
        return SOUNDS.register("oppression/" + id, key -> SoundEvent.createVariableRangeEvent(key));
    }
}
