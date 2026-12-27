package com.ussm.the_undervoid.oppression;

import com.ussm.the_undervoid.Config;
import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.attachment.ModAttachments;
import com.ussm.the_undervoid.entity.ModEntities;
import com.ussm.the_undervoid.entity.custom.Hedgehog;
import com.ussm.the_undervoid.entity.custom.GloomBird;
import com.ussm.the_undervoid.entity.custom.BloomButterfly;
import com.ussm.the_undervoid.entity.custom.Listener;
import com.ussm.the_undervoid.network.PressurePayload;
import com.ussm.the_undervoid.oppression.Pressure.Cue;
import com.ussm.the_undervoid.sanity.Sanity;
import com.ussm.the_undervoid.worldgen.biome.ModBiomes;
import com.ussm.the_undervoid.worldgen.dimension.ModDimensions;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@EventBusSubscriber(modid = UnderVoidMod.MODID)
public final class Oppression {
    private static final Set<UUID> TALKING = ConcurrentHashMap.newKeySet();
    private final Pressure pressure = new Pressure(new Random());
    private final HorrorDirector director = new HorrorDirector();
    private Vec3 previous;
    private int noise;
    private int atmosphere;
    private int stormAge;

    public static boolean eligible(ServerPlayer player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator()
                && player.level().dimension().equals(ModDimensions.UNDERVOID_DIM_LEVEL_KEY);
    }

    public static boolean enabled(ServerLevel level) {
        return Config.LISTENER_ENABLED.get() && level.getDifficulty() != Difficulty.PEACEFUL
                && level.getServer().isSpawningMonsters() && level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING);
    }

    public static boolean sheltered(ServerPlayer player) {
        return eligible(player) && player.level().getBiome(BlockPos.containing(player.getEyePosition())).is(ModBiomes.BLOOM)
                && player.getData(ModAttachments.OPPRESSION).pressure.sheltered();
    }

    public static boolean underground(ServerPlayer player) {
        BlockPos pos = BlockPos.containing(player.getEyePosition());
        ServerLevel level = player.serverLevel();
        return level.getBiome(pos).is(ModBiomes.BLOOM) || (pos.getY() < Sanity.GLOOM_SURFACE_Y
                && pos.getY() < level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) - 2);
    }

    public static void speaking(UUID id) {
        TALKING.add(id);
    }

    private static void noise(Entity entity, int strength) {
        if (entity instanceof ServerPlayer player && eligible(player)) {
            Oppression state = player.getData(ModAttachments.OPPRESSION);
            state.noise = Math.min(9, state.noise + strength);
        }
    }

    @SubscribeEvent
    public static void landed(LivingFallEvent event) {
        if (event.getDistance() >= 2.5f) noise(event.getEntity(), 5);
    }

    @SubscribeEvent
    public static void mined(BlockEvent.BreakEvent event) {
        noise(event.getPlayer(), 4);
        if (event.getPlayer() instanceof ServerPlayer player) {
            ListenerTunnel.markGround(player, event.getPos(), event.getState(), false);
            if (eligible(player)) player.getData(ModAttachments.OPPRESSION).director.mine();
        }
    }

    @SubscribeEvent
    public static void placed(BlockEvent.EntityPlaceEvent event) {
        noise(event.getEntity(), 3);
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var block = event.getPlacedBlock();
        ListenerTunnel.markGround(player, event.getPos(), block, true);
        if (!eligible(player)) return;
        boolean soul = block.is(Blocks.SOUL_TORCH) || block.is(Blocks.SOUL_WALL_TORCH);
        if ((soul || block.is(Blocks.TORCH) || block.is(Blocks.WALL_TORCH)) && underground(player)) {
            player.getData(ModAttachments.OPPRESSION).director.torch();
            player.getData(ModAttachments.OPPRESSION).pressure.markTorch(soul);
        }
    }

    @SubscribeEvent
    public static void opened(PlayerContainerEvent.Open event) {
        noise(event.getEntity(), 4);
    }

    @SubscribeEvent
    public static void attack(AttackEntityEvent event) {
        noise(event.getEntity(), 6);
        if (event.getEntity() instanceof ServerPlayer p && eligible(p)) p.getData(ModAttachments.OPPRESSION).director.fight();
    }

    @SubscribeEvent
    public static void impact(ProjectileImpactEvent event) {
        if (!(event.getProjectile().getOwner() instanceof ServerPlayer player) || !eligible(player)) return;
        Vec3 point = event.getRayTraceResult().getLocation();
        for (Listener listener : player.serverLevel().getEntitiesOfClass(Listener.class,
                event.getProjectile().getBoundingBox().inflate(20))) {
            if (listener.distanceToSqr(point) < 324) listener.distract(point);
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        TALKING.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void changedLevel(PlayerEvent.PlayerChangedDimensionEvent event) {
        event.getEntity().removeData(ModAttachments.OPPRESSION);
        TALKING.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || (player.tickCount + player.getId()) % 20 != 0) return;
        boolean talking = TALKING.remove(player.getUUID());
        if (!eligible(player)) {
            if (player.hasData(ModAttachments.OPPRESSION)) player.removeData(ModAttachments.OPPRESSION);
            return;
        }
        player.getData(ModAttachments.OPPRESSION).update(player, talking);
    }

    private void update(ServerPlayer player, boolean talking) {
        ServerLevel level = player.serverLevel();
        boolean cave = underground(player);
        double moved = previous == null ? 0 : previous.distanceToSqr(player.position());
        previous = player.position();
        boolean quiet = player.isShiftKeyDown();
        if (talking && Config.LISTENER_VOICE.get()) noise += 4;
        if (moved > 0.35 && !quiet) noise += player.isSprinting() || moved > 26 ? 5 : 1;
        noise = Math.min(noise, 9);
        if (noise > 0 && cave && enabled(level)) {
            for (Listener listener : level.getEntitiesOfClass(Listener.class, player.getBoundingBox().inflate(28))) {
                listener.hear(player.position(), noise);
            }
        }
        float sanity = Sanity.get(player);
        Cue cue = pressure.tick(cave, sanity > Config.EUPHORIA_THRESHOLD.get(), sanity <= Sanity.TROUBLED,
                noise, quiet, Config.ATTENTION_RATE.get().floatValue());
        noise = 0;
        if (pressure.ready() && enabled(level)) {
            if (spawn(player)) {
                startHunt(player);
                return;
            }
            pressure.retryLater();
        }
        if (cue == Cue.WARNING) alertAnimals(player);
        int weather = !cave && Config.ASH_STORMS.get() && !level.getBiome(player.blockPosition()).is(ModBiomes.MIASMA)
                ? Ashfall.age(level.getGameTime(), level.getSeed()) : 0;
        boolean changed = (weather > 0) != (stormAge > 0);
        stormAge = weather;
        cue = director.choose(player, pressure, cue, cave, stormAge > 0, moved, sanity);
        if (stormAge > 0) cue = Cue.NONE;
        if (cue == Cue.PASSAGE || cue == Cue.DISTANT) {
            var direction = Vec3.directionFromRotation(0, player.getYRot()+90);
            for (var bird : level.getEntitiesOfClass(GloomBird.class,player.getBoundingBox().inflate(26))) bird.scatter(direction);
        }
        if (cave && (cue == Cue.CHIME || pressure.attention() < 25 && level.random.nextInt(16) == 0)
                && level.getBiome(player.blockPosition()).is(ModBiomes.BLOOM)) {
            for (var butterfly : level.getEntitiesOfClass(BloomButterfly.class,player.getBoundingBox().inflate(5))) {
                butterfly.investigate(player.blockPosition().above(), pressure.attention() >= 40);
            }
        }
        int target = atmosphere(cave);
        if (target != atmosphere || changed || cue != Cue.NONE || player.tickCount % 100 < 20) {
            atmosphere = target;
            send(player, cue, false);
        }
    }

    private int atmosphere(boolean cave) {
        return cave ? -1 - pressure.attention() / 5 : 1 + pressure.tension() / 5;
    }

    private void send(ServerPlayer player, Cue cue, boolean manual) {
        int value = manual ? atmosphere(underground(player)) : atmosphere;
        PacketDistributor.sendToPlayer(player, new PressurePayload(value, cue, stormAge, manual));
    }

    private static void startHunt(ServerPlayer player) {
        alertAnimals(player);
        for (ServerPlayer other : player.serverLevel().players()) {
            if (!eligible(other) || player.distanceToSqr(other) > 32 * 32 || !underground(other)) continue;
            Oppression state = other.getData(ModAttachments.OPPRESSION);
            state.pressure.hunted(Config.HUNT_COOLDOWN.get());
            state.director.pause(Config.HUNT_COOLDOWN.get());
            state.stormAge = 0;
            state.atmosphere = state.atmosphere(true);
            state.send(other, Cue.HUNT, false);
        }
    }

    public static void retreat(Listener listener) {
        for (ServerPlayer player : ((ServerLevel) listener.level()).players()) {
            if (eligible(player) && underground(player) && player.distanceToSqr(listener) < 40 * 40) {
                var state = player.getData(ModAttachments.OPPRESSION);
                state.atmosphere = state.atmosphere(true);
                state.send(player, Cue.AFTER, false);
            }
        }
    }

    private static void alertAnimals(ServerPlayer player) {
        for (BloomButterfly butterfly : player.serverLevel().getEntitiesOfClass(BloomButterfly.class, player.getBoundingBox().inflate(13))) {
            butterfly.fleeFrom(player.position());
        }
        for (Hedgehog hedgehog : player.serverLevel().getEntitiesOfClass(Hedgehog.class, player.getBoundingBox().inflate(18))) {
            hedgehog.hideFromListener();
        }
    }

    private static boolean spawn(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (!level.getEntitiesOfClass(Listener.class, player.getBoundingBox().inflate(48)).isEmpty()) return false;
        Listener listener = ModEntities.LISTENER.get().create(level);
        if (listener == null) return false;
        var tunnels = ListenerTunnel.nearby(player);
        for (var tunnel : tunnels) {
            Vec3 mouth = Vec3.atBottomCenterOf(tunnel.mouth());
            if (player.distanceToSqr(mouth) > 20 * 20 || Math.abs(mouth.y - player.getY()) > 5
                    || !level.isPositionEntityTicking(tunnel.mouth()) || !canStand(player, listener, mouth) || !canReach(player, listener)) continue;
            if (tunnel.spawn(player, listener, false)) return true;
        }

        Vec3 facing = player.getLookAngle();
        boolean dig = EventHooks.canEntityGrief(level, listener);
        Vec3 fallback = null;
        int paths = 0;
        for (int attempt = 0; attempt < 64 && paths < 6; attempt++) {
            double angle = attempt < 4 ? attempt * Math.PI / 2 : level.random.nextDouble() * Math.PI * 2;
            int radius = 9 + level.random.nextInt(9);
            int x = Mth.floor(player.getX() + Math.cos(angle) * radius);
            int z = Mth.floor(player.getZ() + Math.sin(angle) * radius);
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            for (int step = 0; step < 10 && paths < 6; step++) {
                int dy = step % 2 == 0 ? step / 2 : -(step + 1) / 2;
                BlockPos pos = new BlockPos(x, player.getBlockY() + dy, z);
                if (!level.isPositionEntityTicking(pos) || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                        || !level.getFluidState(pos).isEmpty() || !level.getWorldBorder().isWithinBounds(pos)) continue;
                if (level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) <= pos.getY() + 2) continue;
                Vec3 point = Vec3.atBottomCenterOf(pos);
                if (attempt < 20 && point.subtract(player.position()).normalize().dot(facing) > 0.33) continue;
                if (!canStand(player, listener, point)) continue;
                ListenerTunnel candidate = null;
                if (dig && ListenerTunnel.spaced(pos, tunnels) && !level.getChunkAt(pos).hasData(ModAttachments.LISTENER_TUNNEL)) {
                    Direction away = Direction.getNearest(point.x - player.getX(), 0, point.z - player.getZ());
                    for (Direction direction : new Direction[]{away, away.getClockWise(), away.getCounterClockWise()}) {
                        ListenerTunnel tunnel = new ListenerTunnel(pos, direction);
                        if (tunnel.fits(level)) {
                            candidate = tunnel;
                            break;
                        }
                    }
                }
                if (fallback != null && candidate == null) continue;
                paths++;
                if (!canReach(player, listener)) continue;
                if (fallback == null) fallback = point;
                if (!dig) return spawnHere(player, listener, point);
                if (candidate != null && candidate.spawn(player, listener, true)) return true;
                break;
            }
        }
        return fallback != null && spawnHere(player, listener, fallback);
    }

    private static boolean canStand(ServerPlayer player, Listener listener, Vec3 point) {
        ServerLevel level = player.serverLevel();
        if (level.players().stream().anyMatch(p -> !p.isSpectator() && p.distanceToSqr(point) < 64)) return false;
        listener.moveTo(point, player.getYRot(), 0);
        return level.noCollision(listener) && !level.containsAnyLiquid(listener.getBoundingBox());
    }

    private static boolean canReach(ServerPlayer player, Listener listener) {
        listener.setOnGround(true);
        var path = listener.getNavigation().createPath(player.blockPosition(), 1);
        return path != null && path.canReach();
    }

    private static boolean spawnHere(ServerPlayer player, Listener listener, Vec3 point) {
        listener.moveTo(point, player.getYRot(), 0);
        if (!player.serverLevel().addFreshEntity(listener)) return false;
        listener.begin(player.position());
        return true;
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        var root = Commands.literal("oppression").requires(source -> source.hasPermission(2));
        for (String action : new String[]{"status", "warning", "hunt", "reset", "hush", "double", "ash", "steps", "dig", "storm", "camp", "echo", "trail",
                "stalk", "peek", "branch", "circle", "chime", "cavern", "distant", "watch", "passage", "ally", "filter", "cough", "gas", "shelter", "memory", "reply1", "reply2", "reply3", "reply4", "reply5"}) {
            root.then(Commands.literal(action).executes(context -> {
                var source = context.getSource();
                ServerPlayer player = source.getPlayerOrException();
                if (!player.isAlive() || player.isSpectator() || !player.level().dimension().equals(ModDimensions.UNDERVOID_DIM_LEVEL_KEY)) {
                    source.sendFailure(Component.translatable("commands.the_undervoid.oppression.unavailable"));
                    return 0;
                }
                Oppression state = player.getData(ModAttachments.OPPRESSION);
                switch (action) {
                    case "reset" -> {
                        player.removeData(ModAttachments.OPPRESSION);
                        state = player.getData(ModAttachments.OPPRESSION);
                        PacketDistributor.sendToPlayer(player, new PressurePayload(0, Cue.NONE, 0, true));
                    }
                    case "warning" -> {
                        if (eligible(player) && underground(player)) {
                            state.pressure.warn();
                            alertAnimals(player);
                        }
                        state.send(player, Cue.WARNING, true);
                    }
                    case "hunt" -> {
                        if (!eligible(player) || !underground(player) || !enabled(player.serverLevel()) || !spawn(player)) {
                            source.sendFailure(Component.translatable("commands.the_undervoid.oppression.blocked"));
                            return 0;
                        }
                        startHunt(player);
                    }
                    case "hush" -> state.send(player, Cue.HUSH, true);
                    case "double" -> state.send(player, Cue.DOUBLE, true);
                    case "ash" -> state.send(player, Cue.ASH, true);
                    case "dig" -> state.send(player, Cue.MINING, true);
                    case "steps" -> state.send(player, Cue.FOOTSTEPS, true);
                    case "camp" -> state.send(player, Cue.CAMP, true);
                    case "echo" -> state.send(player, Cue.ECHO, true);
                    case "trail" -> state.send(player, Cue.TRAIL, true);
                    case "stalk", "peek", "branch", "circle", "chime", "cavern", "distant", "watch", "passage", "ally", "filter", "cough", "gas", "shelter", "memory", "reply1", "reply2", "reply3", "reply4", "reply5" ->
                            state.send(player, Cue.valueOf(action.toUpperCase(java.util.Locale.ROOT)), true);
                    case "storm" -> state.send(player, Cue.STORM, true);
                }
                Pressure values = state.pressure;
                source.sendSuccess(() -> Component.translatable("commands.the_undervoid.oppression.status",
                        values.tension(), values.attention()), false);
                return 1;
            }));
        }
        event.getDispatcher().register(root);
    }
}
