package com.ussm.the_undervoid.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

final class AshFlakeParticle extends TextureSheetParticle {
    private final float tumble;

    private AshFlakeParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z);
        pickSprite(sprites);
        lifetime = 33 + random.nextInt(21);
        quadSize = 0.045f + random.nextFloat() * 0.082f;
        friction = 0.998f;
        gravity = 0.022f;
        setParticleSpeed(dx, dy, dz);
        tumble = (random.nextFloat() - 0.5f) * 0.55f;
        float value = random.nextFloat() < 0.3f ? 0.22f : 0.72f + random.nextFloat() * 0.25f;
        setColor(value, value * 0.92f, value * 0.93f);
        alpha = 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (onGround) lifetime = Math.min(lifetime, age + 5);
        oRoll = roll;
        roll += tumble;
        yd += 0.006 * Mth.sin(age * 0.22f + tumble * 12);
        alpha = 0.83f * Math.clamp(Math.min(age / 7f, (lifetime - age) / 10f), 0f, 1f);
    }

    @Override
    protected int getLightColor(float partialTick) {
        int light = super.getLightColor(partialTick);
        return LightTexture.pack(Math.max(LightTexture.block(light), 8), LightTexture.sky(light));
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel world, double x, double y, double z, double dx, double dy, double dz) {
            return new AshFlakeParticle(world, x, y, z, dx, dy, dz, sprites);
        }
    }
}
