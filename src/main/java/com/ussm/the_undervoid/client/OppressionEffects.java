package com.ussm.the_undervoid.client;

import com.ussm.the_undervoid.Config;
import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.entity.custom.FloatingLight;
import com.ussm.the_undervoid.network.PressurePayload;
import com.ussm.the_undervoid.oppression.Ashfall;
import com.ussm.the_undervoid.oppression.OppressionSounds;
import com.ussm.the_undervoid.oppression.Pressure.Cue;
import com.ussm.the_undervoid.sanity.Sanity;
import com.ussm.the_undervoid.worldgen.dimension.ModDimensions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

@EventBusSubscriber(modid = UnderVoidMod.MODID, value = Dist.CLIENT)
public final class OppressionEffects {
    private static final RandomSource RANDOM = RandomSource.create();
    private static ClientLevel world;
    private static int atmosphere;
    private static int timeout;
    private static int soundCheck;
    private static Cue cue = Cue.NONE;
    private static final java.util.ArrayDeque<Vec3> history = new java.util.ArrayDeque<>();
    private static Vec3 origin;
    private static Vec3 direction;
    private static int age;
    private static int duration;
    private static int side;
    private static int step;
    private static int nextStep;
    private static boolean moved;
    private static int falseBreaks;
    private static float fog;
    private static float warmth;
    private static final SoundEcho ECHO = new SoundEcho();
    private static final AshfallEffects STORM = new AshfallEffects();
    private static ExpeditionMirage mirage;
    private static TorchTrail trail;
    private static ForestStalker stalker;
    private static GloomRuin ruin;
    private static SurfaceTraces traces;

    private static BiomeScenes scene = new BiomeScenes();
    private static int aftermath;
    private static int lastKnock;
    private static boolean hunted;
    private static boolean creativePreview;
    private static Bed wind;
    private static Bed bloom;

    private OppressionEffects() {}

    public static void receive(PressurePayload payload) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (payload.atmosphere() == 0) {
            clear();
            return;
        }
        if (!active(player) || (player.isCreative() && !payload.manual())) return;
        if (world != player.clientLevel || creativePreview != player.isCreative()) clear();
        creativePreview = player.isCreative();
        world = player.clientLevel;
        int previous = atmosphere;
        atmosphere = payload.atmosphere();
        if (payload.manual() || (previous < 0) != (atmosphere < 0)) {
            end();
            STORM.clear();
        }
        boolean previewStorm = payload.cue() == Cue.STORM;
        STORM.sync(payload.stormAge(), previewStorm);
        timeout = creativePreview ? (previewStorm ? Ashfall.DURATION + 5 : 240) : 140;
        if (previewStorm || (STORM.active() && !payload.manual() && atmosphere > 0)) {
            end();
            return;
        }
        if (atmosphere > 0) {
            hunted = false;
            lastKnock = aftermath = 0;
        }
        if (payload.cue() == Cue.AFTER) {
            hunted = false;
            aftermath = 175;
            lastKnock = RANDOM.nextBoolean() ? 1200 : 0;
            return;
        }
        if (payload.cue() == Cue.HUNT) {
            hunted = true;
            lastKnock = aftermath = 0;
        }
        if (payload.cue() == Cue.NONE) return;
        if (payload.cue() == Cue.HUSH && cue == Cue.STALK) return;
        if (payload.cue() == Cue.HUSH || payload.cue() == Cue.HUNT || payload.cue() == Cue.WARNING || payload.cue() == Cue.RELIEF) end();
        if (cue != Cue.NONE || intensity() == 0) return;
        cue = payload.cue();
        side = RANDOM.nextBoolean() ? 1 : -1;
        age = step = nextStep = 0;
        moved = false;
        direction = Vec3.directionFromRotation(0, player.getYRot());
        origin = player.position();
        scene.start(player, cue, origin, direction, side);
        if (cue == Cue.FOOTSTEPS || cue == Cue.BRANCH || cue == Cue.STALK || cue == Cue.PEEK) {
            traces = new SurfaceTraces();
            traces.start(player, cue);
        }
        if (cue == Cue.DISTANT && (payload.manual() || RANDOM.nextInt(3) == 0)) ruin = GloomRuin.find(player,direction,side);
        if (creativePreview && cue == Cue.STALK) timeout = 1820;
        if (cue == Cue.STALK || cue == Cue.PEEK) stalker = new ForestStalker(player, cue == Cue.PEEK);
        if (cue == Cue.MEMORY) {
            mirage = ExpeditionMirage.memory(player, java.util.List.copyOf(history));
            if (mirage == null) cue = Cue.ECHO;
        }
        if (cue == Cue.DOUBLE || cue == Cue.CAMP || cue == Cue.WATCH) {
            mirage = ExpeditionMirage.find(player, direction, side, cue == Cue.CAMP);
            if (mirage == null) cue = Cue.ECHO;
            else if (cue == Cue.WATCH) mirage.watch();
        }
        if (cue == Cue.TRAIL || cue == Cue.SOUL_TRAIL) {
            trail = TorchTrail.find(player, direction, side, cue == Cue.SOUL_TRAIL);
            if (trail == null) cue = Cue.ECHO;
        }
        if (cue == Cue.ECHO) ECHO.start(player.tickCount);
        falseBreaks = cue == Cue.MINING && (payload.manual() || RANDOM.nextBoolean()) ? 3 + RANDOM.nextInt(4) : 0;
        duration = switch (cue) {
            case CAMP, TRAIL, SOUL_TRAIL -> 176;
            case STALK -> RANDOM.nextIntBetweenInclusive(600, 1800);
            case PASSAGE, SHELTER, CIRCLE -> 180;
            case GAS -> 152;
            case PEEK, DISTANT, REPLY1, REPLY2, REPLY3, REPLY4, REPLY5 -> 98;
            case ECHO -> 84;
            case ASH -> 195;
            case WARNING, HUSH -> 145;
            case HUNT -> 180;
            case FOOTSTEPS, RUSH -> 93;
            case DOUBLE, MEMORY -> 76;
            case WATCH -> 142;
            default -> 62;
        };
    }

    private static boolean active(LocalPlayer player) {
        return player != null && player.isAlive() && !player.isSpectator()
                && player.level().dimension().equals(ModDimensions.UNDERVOID_DIM_LEVEL_KEY);
    }

    private static void end() {
        mirage = null;
        trail = null;
        stalker = null;
        ruin = null;
        traces = null;
        cue = Cue.NONE;
        age = 0;
    }

    private static void clear() {
        end();
        if (wind != null) wind.finish();
        if (bloom != null) bloom.finish();
        wind = bloom = null;
        ECHO.clear();
        history.clear();
        STORM.clear();
        creativePreview = false;
        fog = warmth = 0;
        soundCheck = timeout = atmosphere = aftermath = 0;
        scene = new BiomeScenes();
        hunted = false;
        lastKnock = 0;
        world = null;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }

    private static float intensity() {
        return Config.HALLUCINATION_INTENSITY.get().floatValue();
    }

    private static boolean hush() {
        return cue == Cue.CIRCLE && age < 152 || cue == Cue.PASSAGE && age > 70 && age < 156 || (STORM.still() && intensity() > 0) || (cue == Cue.HUSH || cue == Cue.WARNING || cue == Cue.HUNT) && age < duration - 24;
    }

    public static boolean suppressHallucinations() {
        return cue != Cue.NONE || (STORM.active() && intensity() > 0) || (atmosphere < 0 && atmosphere > -6 && intensity() > 0);
    }

    public static boolean dimLights() {
        return hush();
    }

    public static float fogFactor() {
        return (1f - fog) * (1f - scene.gas * 0.6f);
    }

    public static float stormStrength() {
        return STORM.strength();
    }

    static float condensation() { return scene.condensation; }

    static float shadow() { return scene.shadow; }

    @SubscribeEvent
    public static void shake(net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles event) {
        if (world == null || scene.shadow <= 0) return;
        event.setRoll(event.getRoll() + 0.29f * scene.shadow * Mth.sin(age * 1.24f));
    }

    public static float warmth() {
        return warmth * (1 - scene.bloomDecay);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (world == null) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (!active(player) || world != player.clientLevel || player.isCreative() != creativePreview) {
            clear();
            return;
        }
        if (mc.isPaused()) return;
        if (player.tickCount % 3 == 0) {
            if (history.size() >= 400) history.removeFirst();
            history.addLast(player.position());
        }
        if (--timeout <= 0) {
            clear();
            return;
        }

        float intensity = intensity();
        if (intensity == 0) end();
        STORM.tick(player, intensity);
        if (aftermath > 0) aftermath--;
        if (lastKnock > 0 && --lastKnock == 0 && cue == Cue.NONE)
            play(SoundEvents.DEEPSLATE_BREAK, player.position().add(0,-5,0), 0.56f, 0.69f);
        if (hunted && player.tickCount % 40 == 0 && cue != Cue.HUNT
                && world.getEntitiesOfClass(com.ussm.the_undervoid.entity.custom.Listener.class, player.getBoundingBox().inflate(48)).isEmpty()) {
            hunted = false;
            aftermath = 175;
        }
        scene.tick(player, atmosphere, cue, cue == Cue.NONE ? 0 : age + 1, intensity, hush());
        if (traces != null && age % 42 == 4) traces.rustle(player);
        if (ruin != null && !ruin.tick(player,age+1)) ruin = null;
        if (stalker != null && !stalker.tick(player, age + 1)) end();
        float wave = Mth.sin(player.tickCount * 0.024f) * 0.5f + 0.5f;
        float mist = atmosphere > 0 ? wave * atmosphere * 0.009f : 0f;
        if (STORM.still()) mist = 0;
        if (cue == Cue.PASSAGE && age > 84 && age < 124) mist = 0;
        if (cue == Cue.ASH || (hush() && !STORM.still() && cue != Cue.PASSAGE)) mist += 0.19f;
        float density = Math.min(0.52f, mist * intensity + STORM.strength() * 0.39f);
        fog = Mth.approach(fog, density, STORM.active() ? 0.014f : 0.006f);
        float comfort = atmosphere < 0 ? Mth.clamp((Sanity.get(player) - 70f) / 30f, 0f, 1f) : 0f;
        warmth = Mth.approach(warmth, comfort * intensity, 0.012f);

        if (--soundCheck <= 0 && intensity > 0) {
            soundCheck = 40;
            wind = ensure(wind, false);
            bloom = ensure(bloom, true);
        }
        if (cue == Cue.NONE) return;
        if (player.hurtTime > 0 && cue != Cue.HUNT && cue != Cue.WARNING) {
            end();
            return;
        }
        if (++age >= duration) {
            end();
            return;
        }
        Vec3 source = origin.subtract(direction.scale(4)).add(side * direction.z * 2, 1, -side * direction.x * 2);
        switch (cue) {
            case FOOTSTEPS, RUSH -> footsteps(player);
            case CRACK -> {
                if (age == 2) play(OppressionSounds.SPLINTER.get(), source, 0.8f, 0.96f);
                if (age == 30) play(SoundEvents.GRASS_STEP, source.add(1, 0, 0), 0.6f, 0.69f);
            }
            case EXHALE -> {
                if (age == 3) play(OppressionSounds.BREATH.get(), player.getEyePosition().subtract(direction.scale(1.3)), 0.57f, 1f);
            }
            case MINING -> {
                if (falseBreaks == 0) {
                    if (age == 1 || age == 11 || age == 19 || age == 40)
                        play(age == 40 ? SoundEvents.STONE_BREAK : SoundEvents.STONE_HIT, source.add(0, -4, 0), 0.62f, 0.76f);
                } else if (age >= nextStep && step < falseBreaks) {
                    Vec3 rock = source.subtract(direction.scale(3 - step)).add(0, -6 + 0.55 * step, 0);
                    play(step < 4 ? SoundEvents.DEEPSLATE_BREAK : SoundEvents.GRAVEL_BREAK,
                            rock, 0.86f, 0.76f + RANDOM.nextFloat() * 0.23f);
                    step++;
                    nextStep = age + 5 + RANDOM.nextInt(4);
                }
            }
            case CHEST -> {
                if (age == 4) play(SoundEvents.CHEST_OPEN, source, 0.55f, 0.85f);
                if (age == 43) play(SoundEvents.CHEST_CLOSE, source, 0.55f, 0.92f);
            }
            case DOUBLE, CAMP, MEMORY, WATCH -> {
                if (!mirage.tick(player, age)) end();
            }
            case TRAIL, SOUL_TRAIL -> {
                if (!trail.tick(player, age)) end();
            }
            case ECHO -> ECHO.tick(age, source.subtract(direction.scale(1.7)), player.position().subtract(direction.scale(1.65)));
            case RELIEF -> {
                if (age == 1) play(OppressionSounds.RETREAT.get(), source, 0.76f, 0.98f);
            }
            case ASH -> {
                if (age == 1) play(OppressionSounds.RUMBLE.get(), source, 0.78f, 0.93f);
                for (int i = 0; i < 7 * intensity; i++) {
                    Vec3 pos = player.position().add(RANDOM.nextDouble() * 14 - 7, RANDOM.nextDouble() * 5, RANDOM.nextDouble() * 14 - 7);
                    world.addParticle(ParticleTypes.ASH, pos.x, pos.y, pos.z, 0, 0, 0);
                }
            }
            case HUSH, WARNING -> {
                if (age == 69) play(OppressionSounds.KNOCKS.get(), source, 0.63f, 1f);
                if (cue == Cue.WARNING && age == 114) play(OppressionSounds.KNOCKS.get(), origin.add(0, -2, 0), 0.39f, 0.81f);
            }
        }
    }

    private static void footsteps(LocalPlayer player) {
        if (age < nextStep) return;
        boolean rush = cue == Cue.RUSH;
        boolean walking = player.walkDist != player.walkDistO;
        if (!rush && moved && !walking && step >= 2) {
            play(OppressionSounds.STRIDE.get(), player.position().subtract(direction.scale(2.2)), 0.54f, 0.95f);
            end();
            return;
        }
        if (player.getLookAngle().dot(direction) < 0.25 || step >= 7) {
            end();
            return;
        }
        moved |= walking;
        double offset = rush ? (step - 3) * side * 1.65 : side * (step % 2 == 0 ? 0.2 : 0.6);
        Vec3 pos = player.position().subtract(direction.scale(rush ? 4 : 5 - 0.46 * step))
                .add(direction.z * offset, 0, -direction.x * offset);
        play(OppressionSounds.STRIDE.get(), pos, rush ? 0.76f : 0.46f, 0.92f + RANDOM.nextFloat() * 0.18f);
        if (traces != null) traces.step(player,step,side);
        step++;
        nextStep = age + (rush ? 4 : walking ? 7 : 12);
    }

    static void play(SoundEvent sound, Vec3 point, float volume, float pitch) {
        world.playLocalSound(point.x, point.y, point.z, sound, SoundSource.AMBIENT, volume * intensity(), pitch, false);
    }

    @SubscribeEvent
    public static void name(RenderNameTagEvent event) {
        if (stalker != null && stalker.owns(event.getEntity()) || STORM.watchers.contains(event.getEntity()) || (mirage != null && mirage.isCopy(event.getEntity()))) {
            event.setCanRender(TriState.FALSE);
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        STORM.watchers.render(event);
        if (stalker != null) stalker.render(event);
        if (ruin != null) ruin.render(event);
        if (traces != null) traces.render(event);
        if (mirage != null) mirage.render(event);
        if (trail != null) trail.render(event);
    }

    @SubscribeEvent
    public static void light(RenderLivingEvent.Pre<?, ?> event) {
        if (hush() && event.getEntity() instanceof FloatingLight) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void quiet(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        if (sound == null || world == null) return;
        if (!hush()) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null && intensity() > 0) ECHO.remember(player, sound);
            return;
        }
        if (sound.getLocation().getNamespace().equals(UnderVoidMod.MODID)) return;
        if (scene.bloomDecay > 0.62f && sound.getLocation().equals(SoundEvents.WATER_AMBIENT.getLocation())) {
            event.setSound(null);
            return;
        }
        if (sound.getSource() == SoundSource.AMBIENT || sound.getSource() == SoundSource.WEATHER
                || sound.getSource() == SoundSource.NEUTRAL || (sound.getSource() == SoundSource.PLAYERS && sound.getLocation().getPath().endsWith(".step"))) {
            event.setSound(null);
        }
    }

    @SubscribeEvent
    public static void music(SelectMusicEvent event) {
        if (atmosphere < 0 && intensity() > 0) event.setMusic(null);
    }

    private static Bed ensure(Bed sound, boolean cave) {
        var manager = Minecraft.getInstance().getSoundManager();
        if ((sound == null || !manager.isActive(sound)) && (atmosphere < 0) == cave) {
            sound = new Bed(cave);
            manager.play(sound);
        }
        return sound;
    }

    private static final class Bed extends AbstractTickableSoundInstance {
        private final boolean cave;

        Bed(boolean cave) {
            super(cave ? OppressionSounds.BLOOM.get() : OppressionSounds.WIND.get(),
                    cave ? SoundSource.MUSIC : SoundSource.AMBIENT, RandomSource.create());
            this.cave = cave;
            relative = true;
            attenuation = SoundInstance.Attenuation.NONE;
            looping = true;
            volume = 0.002f;
        }

        @Override
        public void tick() {
            boolean audible = (atmosphere < 0) == cave && !hush();
            float target = cave ? (0.75f - Math.abs(atmosphere) * 0.022f) : (0.38f + atmosphere * 0.013f);
            if (cave && scene.bloom) {
                pitch = 1 - scene.bloomDecay * (0.18f + 0.033f * Mth.sin(world.getGameTime() * 0.048f));
                target *= 1 - scene.bloomDecay * 0.7f;
            } else pitch = 1;
            if (cave && hunted) target = 0;
            if (cave && aftermath > 0) target *= Math.max(0, 1 - aftermath / 100f);
            volume = Mth.approach(volume, audible ? intensity() * target : 0f, hush() ? 0.055f : 0.009f);
            if (volume <= 0 && !audible && (atmosphere < 0) != cave) stop();
        }

        void finish() {
            stop();
        }
    }
}
