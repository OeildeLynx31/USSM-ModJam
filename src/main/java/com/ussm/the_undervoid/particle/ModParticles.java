package com.ussm.the_undervoid.particle;

import com.ussm.the_undervoid.UnderVoidMod;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLE_TYPES =
            DeferredRegister.create(BuiltInRegistries.PARTICLE_TYPE, UnderVoidMod.MODID);

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> MIASMA =
            PARTICLE_TYPES.register("miasma", () -> new SimpleParticleType(false));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ASH_FLAKE =
            PARTICLE_TYPES.register("ash_flake", () -> new SimpleParticleType(false));

    public static final Supplier<SimpleParticleType> BLACK_SMOKE =
            PARTICLE_TYPES.register("black_smoke", () -> new SimpleParticleType(false));

    public static final Supplier<SimpleParticleType> BLACK_SIGNAL_SMOKE =
            PARTICLE_TYPES.register("black_signal_smoke", () -> new SimpleParticleType(false));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FALLING_VOID_LEAF =
            PARTICLE_TYPES.register("falling_void_leaf", () -> new SimpleParticleType(false));

    public static void register(IEventBus eventBus) {
        PARTICLE_TYPES.register(eventBus);
    }
}