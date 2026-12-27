package com.ussm.the_undervoid.client;

import com.ussm.the_undervoid.oppression.Ashfall;
import com.ussm.the_undervoid.oppression.OppressionSounds;
import com.ussm.the_undervoid.particle.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

final class AshfallEffects {
    final AshWatchers watchers = new AshWatchers();
    private int age;
    private boolean preview;
    private float strength;
    private Gale gale;

    void sync(int serverAge, boolean manual) {
        if (manual) {
            age = 1;
            preview = true;
        } else if (!preview && (serverAge == 0 || age == 0 || Math.abs(serverAge - age) > 10)) {
            age = serverAge;
        }
    }

    boolean active() {
        return age > 0;
    }

    boolean still() {
        return Ashfall.still(age);
    }

    float strength() {
        return strength;
    }

    void clear() {
        age = 0;
        preview = false;
        strength = 0;
        watchers.clear();
        if (gale != null) gale.finish();
        gale = null;
    }

    void tick(LocalPlayer player, float intensity) {
        strength = Mth.approach(strength, Ashfall.strength(age) * intensity, 0.026f);
        watchers.tick(player, intensity > 0 ? age : 0);
        if (!active()) return;
        if (intensity > 0) {
            var sounds = Minecraft.getInstance().getSoundManager();
            if ((age == 1 || age % 40 == 0) && (gale == null || !sounds.isActive(gale))) {
                gale = new Gale();
                sounds.play(gale);
            }
            Vec3 upwind = player.position().add(-5, 2, -2);
            if (age == 25 || age == 571) OppressionEffects.play(OppressionSounds.RUMBLE.get(), upwind, 0.85f, 0.83f);
            if (age == 485) OppressionEffects.play(OppressionSounds.KNOCKS.get(), player.position().add(0, -3, 0), 0.66f, 0.91f);
            if (age == 312 || age == 753) OppressionEffects.play(OppressionSounds.SPLINTER.get(), upwind, 0.92f, 0.79f);
            if (strength > 0.01f) scatter(player);
        }
        if (++age > Ashfall.DURATION) {
            age = 0;
            preview = false;
        }
    }

    private void scatter(LocalPlayer player) {
        var world = player.clientLevel;
        var random = world.random;
        double gust = 0.12 + strength * 0.13 + 0.056 * Mth.sin(age * 0.071f);
        double cross = 0.048 + 0.038 * Mth.sin(age * 0.021f);
        int count = (int) (strength * 12 + random.nextFloat());
        Vec3 center = player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(2.9));
        for (int i = 0; i < count; i++) {
            double x = center.x - 11.5 + random.nextDouble() * 14;
            double y = center.y + random.nextDouble() * 6;
            double z = center.z - 7.5 + random.nextDouble() * 13;
            BlockPos pos = BlockPos.containing(x, y, z);
            if (!world.isEmptyBlock(pos)) continue;
            world.addParticle(ModParticles.ASH_FLAKE.get(), x, y, z, gust * (0.8 + random.nextDouble() * 0.4),
                    -0.02 - random.nextDouble() * 0.043, cross);
        }
    }

    private final class Gale extends AbstractTickableSoundInstance {
        Gale() {
            super(OppressionSounds.GALE.get(), SoundSource.WEATHER, RandomSource.create());
            relative = true;
            attenuation = SoundInstance.Attenuation.NONE;
            looping = true;
            volume = 0.002f;
        }

        @Override
        public void tick() {
            volume = Mth.approach(volume, strength * 0.83f, 0.04f);
            pitch = 0.87f + strength * 0.16f;
            if (volume == 0 && !active()) stop();
        }

        void finish() {
            stop();
        }
    }
}
