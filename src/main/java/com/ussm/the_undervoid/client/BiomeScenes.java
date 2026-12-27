package com.ussm.the_undervoid.client;

import com.ussm.the_undervoid.block.ModBlocks;
import com.ussm.the_undervoid.item.custom.HazmatArmorItem;
import com.ussm.the_undervoid.oppression.OppressionSounds;
import com.ussm.the_undervoid.oppression.Pressure.Cue;
import com.ussm.the_undervoid.worldgen.biome.ModBiomes;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.Vec3;

import static com.ussm.the_undervoid.client.OppressionEffects.play;

final class BiomeScenes {
    private Vec3 anchor;
    private final java.util.List<BlockPos> flowers = new java.util.ArrayList<>();
    private int breath, reply;
    private int reverberation;
    private float exertion;
    float condensation, gas, shadow, bloomDecay;
    boolean bloom;

    void start(LocalPlayer p, Cue cue, Vec3 origin, Vec3 forward, int side) {
        anchor = origin.subtract(forward.scale(4)).add(side * 2, 0, 0);
        if (cue == Cue.CAVERN) {
            int height = 2;
            while (height < 16 && p.level().isEmptyBlock(p.blockPosition().above(height))) height++;
            reverberation = 5 + height;
        }
        if (cue == Cue.SHELTER) {
            for (var door : BlockPos.betweenClosed(p.blockPosition().offset(-5,-1,-5), p.blockPosition().offset(5,2,5))) {
                if (p.level().getBlockState(door).getBlock() instanceof DoorBlock) {
                    anchor = Vec3.atCenterOf(door);
                    break;
                }
            }
        }
        if (cue == Cue.ALLY) {
            var friend = p.level().getNearestPlayer(p, 32);
            if (friend != null) anchor = friend.position();
        }
        if (cue.ordinal() >= Cue.REPLY1.ordinal() && cue.ordinal() <= Cue.REPLY5.ordinal()) {
            reply = cue.ordinal() - Cue.REPLY1.ordinal() + 1;
            var hit = p.pick(5, 1, false);
            anchor = hit.getLocation().add(p.getLookAngle().scale(1.7));
        }
    }

    private void bloomFlowers(LocalPlayer p, boolean silent, int age) {
        if (p.tickCount % 32 == 1) {
            flowers.clear();
            var center = p.blockPosition();
            for (var b : BlockPos.betweenClosed(center.offset(-5,-2,-5),center.offset(5,2,5))) {
                if (p.level().getBlockState(b).is(ModBlocks.BLOOM_FLOWER.get())) flowers.add(b.immutable());
                if (flowers.size() >= 18) break;
            }
        }
        if (p.tickCount % 5 != 0) return;
        for (var b : flowers) {
            var point = Vec3.atCenterOf(b);
            var toward = p.getEyePosition().subtract(point);
            if (toward.lengthSqr() > 56 || silent && age > toward.length()*5) continue;
            var glow = point.add(toward.normalize().scale(0.13*bloomDecay));
            p.level().addParticle(ParticleTypes.GLOW, glow.x,glow.y+0.12,glow.z,0,0.008,0);
        }
    }

    void tick(LocalPlayer p, int atmosphere, Cue cue, int age, float intensity, boolean silent) {
        var world = p.clientLevel;
        var random = p.getRandom();
        var biome = world.getBiome(p.blockPosition());
        bloom = atmosphere < 0 && biome.is(ModBiomes.BLOOM);
        bloomDecay = bloom ? Mth.clamp((-atmosphere - 6) / 11f, 0, 1) * intensity : 0;
        var here = p.position();
        boolean mask = HazmatArmorItem.isWearingMask(p);
        boolean miasma = biome.is(ModBiomes.MIASMA) && atmosphere > 0;
        exertion = Mth.approach(exertion, p.isSprinting() ? 1 : 0, p.isSprinting() ? 0.024f : 0.006f);
        boolean wave = cue == Cue.GAS;
        gas = Mth.approach(gas, wave ? intensity : 0, 0.035f);
        shadow = cue == Cue.PASSAGE ? intensity * Mth.sin(age * Mth.PI / 180) : 0;
        condensation = mask && miasma ? intensity * (0.12f + exertion * 0.6f + gas * 0.26f)
                * (0.74f + 0.26f * Mth.sin(breath * 0.11f)) : 0;
        if (bloom && intensity > 0) bloomFlowers(p, silent, age);
        if (silent && cue != Cue.CIRCLE && cue != Cue.PASSAGE || intensity <= 0) return;
        if (miasma && --breath <= 0) {
            breath = mask ? (int)(72 - exertion * 20) : 180 + random.nextInt(160);
            play(mask ? OppressionSounds.FILTER.get() : OppressionSounds.COUGH.get(), p.getEyePosition(),
                    mask ? 0.14f + exertion * 0.18f : 0.36f, 1 + exertion * 0.32f);
        }
        if (bloom && p.tickCount % 4 == 0) {
            var pos = p.blockPosition().offset(random.nextInt(11)-5, random.nextInt(5)-2, random.nextInt(11)-5);
            if (world.getBlockState(pos).is(ModBlocks.BLOOM_FLOWER.get()) || random.nextInt(8) == 0 && world.isEmptyBlock(pos)) {
                world.addParticle(random.nextFloat() > bloomDecay ? ParticleTypes.END_ROD : ParticleTypes.ASH,
                        pos.getX()+0.5,pos.getY()+0.7,pos.getZ()+0.5,0,0.008,0);
            }
        }
        if (gas > 0.06f) {
            var cloud = here.add(p.getLookAngle().scale(2.5)).add(3.5 - age % 120 * 0.06, 1, 0);
            world.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, cloud.x, cloud.y + random.nextGaussian(),
                    cloud.z + random.nextGaussian(), -0.07, 0.01, 0.01);
            if (age % 16 == 3) play(SoundEvents.WARDEN_HEARTBEAT, here, 0.34f, 1.26f);
        }
        if (cue == Cue.NONE || anchor == null) return;
        switch (cue) {
            case REPLY1, REPLY2, REPLY3, REPLY4, REPLY5 -> {
                if (age >= 4 && (age-4)%9 == 0 && (age-4)/9 < reply)
                    play(SoundEvents.DEEPSLATE_HIT, anchor, 0.95f, 0.76f + random.nextFloat()*0.13f);
                if (age == 20 + reply*9) play(SoundEvents.STONE_BREAK, anchor.subtract(p.getLookAngle()), 0.63f, 0.7f);
            }
            case BRANCH, CIRCLE -> {
                boolean circle = cue == Cue.CIRCLE;
                if (age % 14 == 1 && age < (circle ? 90 : 42)) {
                    var point = here.add(5*Math.cos(age*0.082), circle ? 0 : 3, 5*Math.sin(age*0.082));
                    play(OppressionSounds.SPLINTER.get(), point, 0.65f, 0.72f + random.nextFloat()*0.5f);
                    for (int n=0;n<6;n++) world.addParticle(ParticleTypes.COMPOSTER,point.x+random.nextGaussian(),point.y+1,point.z,0,0,0);
                }
                if (circle && age >= 96 && age < 122 && age % 4 == 0)
                    play(OppressionSounds.STRIDE.get(), here.subtract(p.getLookAngle().scale((126-age)*0.27)), 0.85f, 1.12f);
            }
            case CHIME -> {
                if (age == 2 || age == 19 || age == 36)
                    play(SoundEvents.AMETHYST_BLOCK_CHIME, anchor, 0.55f, age == 19 ? 1.19f - bloomDecay * 0.21f : 1);
                if (age == 52 && bloomDecay > 0.52f) play(OppressionSounds.CRY.get(), anchor, 0.13f, 1.54f);
            }
            case CAVERN -> {
                if (age == 1 || age == 1+reverberation || age == 4+2*reverberation) play(SoundEvents.DEEPSLATE_BREAK, anchor.add(0,4,0), 0.78f-age*0.012f, 0.68f);
                if (age < 26) world.addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, ModBlocks.DARK_DEEPSLATE.get().defaultBlockState()),
                        here.x+random.nextGaussian(),here.y+3,here.z+random.nextGaussian(),0,0,0);
                if (age == 48) play(OppressionSounds.BREATH.get(), here.add(0,-5,0), 0.64f, 0.72f);
            }
            case DISTANT -> {
                if (age == 1) play(random.nextBoolean() ? OppressionSounds.CRY.get() : SoundEvents.CHAIN_BREAK, anchor.add(0,3,0), 0.43f, 0.75f);
                if (age == 70) play(OppressionSounds.RADIO.get(), anchor, 0.26f, 0.89f);
            }
            case PASSAGE -> {
                if (age == 1) play(OppressionSounds.PASSAGE.get(), here.add(0,6,0), 1.45f, 1);
                if (age == 142) play(OppressionSounds.BREATH.get(), here.add(0,5,0), 0.74f, 0.5f);
                for (int i=0;i<4;i++) world.addParticle(ParticleTypes.ASH,here.x+random.nextGaussian()*4,here.y+2,
                        here.z+random.nextGaussian()*3,0.2,0,0);
            }
            case ALLY -> {
                if (age == 1) play(SoundEvents.PLAYER_HURT, anchor, 0.85f, 1);
                if (age == 18) play(SoundEvents.PLAYER_SMALL_FALL, anchor, 0.65f, 1);
            }
            case FILTER, GAS -> {
                if (age == 1) play(OppressionSounds.FILTER.get(), anchor, 0.55f, 0.81f);
                if (mask && (age == 22 || age == 27)) play(SoundEvents.NOTE_BLOCK_BIT.value(), here, 0.23f, 1.48f);
            }
            case COUGH -> {
                if (age == 3 || age == 51) play(OppressionSounds.COUGH.get(), anchor, 0.78f, age == 3 ? 0.82f : 1.03f);
            }
            case SHELTER -> {
                if (age < 48 && age % 8 == 1) play(SoundEvents.WOOD_STEP, here.add(Math.cos(age*0.12)*3,3,Math.sin(age*0.12)*3),0.66f,0.84f);
                if (age == 67) play(OppressionSounds.KNOCKS.get(), anchor, 0.87f, 1);
                if (age == 115) play(SoundEvents.IRON_TRAPDOOR_OPEN, anchor, 0.48f, 0.75f);
                if (age == 146) play(OppressionSounds.BREATH.get(), anchor, 0.42f, 0.96f);
            }
        }
    }
}
