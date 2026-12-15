package com.ussm.the_undervoid.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.attachment.ModAttachments;
import com.ussm.the_undervoid.entity.custom.SmokeBossEntity;
import com.ussm.the_undervoid.network.EneraCinematicPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

// le rituel du coeur de cendre ouvre une faille et tp les joueurs proches dans l'arene d'enera, retour au temple a la fin
@EventBusSubscriber(modid = UnderVoidMod.MODID)
public class EneraArena {
    public static final ResourceKey<Level> ARENA = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "enera_arena"));

    public static final int RIFT = 1, IN_ARENA = 2, FIGHT = 3, OUTRO = 4, RETURN = 5;
    public static final int RIFT_TICKS = 180;   // 9 s
    public static final int SPAWN_TICKS = 150;  // anim d'apparition = 149 ticks
    public static final int OUTRO_TICKS = 100;  // le temps de le voir mourir
    public static final int FADE_TICKS = 20;
    public static final int GRAB_TICK = 107;  // quand il chope le joueur (le client l'utilise aussi)
    public static final double PULL_DISTANCE = 5.0; // depuis la faille

    private static final double JOIN_RADIUS = 20.0;
    public static final int RADIUS = 24;
    public static final int FLOOR_Y = 80;
    public static final int SLOT_SPACING = 1024;
    public static final int FLOOR_START = 15; // ticks apres l'arrivée

    private static final List<Fight> FIGHTS = new ArrayList<>();

    // ou renvoyer le joueur, en attachment pour que ca reste apres une deco/mort
    public record ArenaReturn(ResourceKey<Level> dimension, Vec3 pos, float yaw, float pitch) {
        public static final Codec<ArenaReturn> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(ArenaReturn::dimension),
                Vec3.CODEC.fieldOf("pos").forGetter(ArenaReturn::pos),
                Codec.FLOAT.fieldOf("yaw").forGetter(ArenaReturn::yaw),
                Codec.FLOAT.fieldOf("pitch").forGetter(ArenaReturn::pitch)
        ).apply(i, ArenaReturn::new));
    }

    private static class Fight {
        final ServerLevel origin;
        final BlockPos heart;
        final int slot;
        final Set<UUID> players = new HashSet<>();
        SmokeBossEntity boss;
        int stage = RIFT;
        int ticks;

        Fight(ServerLevel origin, BlockPos heart, int slot) {
            this.origin = origin;
            this.heart = heart;
            this.slot = slot;
        }

        BlockPos center() {
            return new BlockPos(slot * SLOT_SPACING, FLOOR_Y, 0);
        }
    }

    // false = personne a coté, du coup enera spawn sur le coeur comme avant
    public static boolean start(ServerLevel level, BlockPos heart) {
        MinecraftServer server = level.getServer();
        if (server.getLevel(ARENA) == null) return false;

        Vec3 center = Vec3.atCenterOf(heart);
        List<ServerPlayer> party = level.getPlayers(p -> p.isAlive() && !p.isSpectator()
                && p.distanceToSqr(center) < JOIN_RADIUS * JOIN_RADIUS && fightOf(p) == null);
        if (party.isEmpty()) return false;

        Fight fight = new Fight(level, heart.immutable(), freeSlot());
        for (ServerPlayer player : party) {
            fight.players.add(player.getUUID());
            player.setData(ModAttachments.ARENA_RETURN,
                    new ArenaReturn(level.dimension(), player.position(), player.getYRot(), player.getXRot()));
            send(player, RIFT, heart);
        }
        FIGHTS.add(fight);

        level.playSound(null, heart, SoundEvents.PORTAL_TRIGGER, SoundSource.HOSTILE, 1.5f, 0.6f);
        level.playSound(null, heart, SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2.0f, 0.5f);
        return true;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (FIGHTS.isEmpty()) return;

        Iterator<Fight> iterator = FIGHTS.iterator();
        while (iterator.hasNext()) {
            Fight fight = iterator.next();
            if (!tick(event.getServer(), fight)) {
                cleanup(event.getServer(), fight);
                iterator.remove();
            }
        }
    }

    // false = c'est fini
    private static boolean tick(MinecraftServer server, Fight fight) {
        ServerLevel arena = server.getLevel(ARENA);
        if (arena == null) return false;
        fight.ticks++;
        //UnderVoidMod.LOGGER.info("arene {} etape {} tick {}", fight.slot, fight.stage, fight.ticks);

        List<ServerPlayer> players = new ArrayList<>();
        for (UUID id : List.copyOf(fight.players)) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            Level expected = fight.stage == RIFT ? fight.origin : arena;
            if (player == null || !player.isAlive() || player.level() != expected) {
                fight.players.remove(id);
                // parti autrement (tp, portail...), on lui rend l'ecran
                if (player != null && player.isAlive()) {
                    player.removeData(ModAttachments.ARENA_RETURN);
                    send(player, RETURN, fight.heart);
                }
            } else {
                players.add(player);
            }
        }
        if (players.isEmpty()) return false;

        switch (fight.stage) {
            case RIFT -> {
                Vec3 rift = riftPos(fight.heart);
                // etincelles blanches (pas de violet)
                if (fight.ticks > 10 && fight.ticks % 3 == 0) {
                    fight.origin.sendParticles(ParticleTypes.END_ROD, rift.x, rift.y, rift.z, 1, 0.7, 2.0, 0.7, 0.03);
                }
                if (fight.ticks == 30) {
                    fight.origin.playSound(null, fight.heart, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 2.0f, 0.7f);
                }
                if (fight.ticks == GRAB_TICK) {
                    for (ServerPlayer player : players) {
                        player.playNotifySound(SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1.5f, 0.6f);
                        player.playNotifySound(SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 1.0f, 0.5f);
                    }
                }
                if (fight.ticks >= GRAB_TICK) {
                    // telekinesie : il tire le joueur vers lui en le soulevant
                    for (ServerPlayer player : players) {
                        Vec3 away = new Vec3(player.getX() - rift.x, 0, player.getZ() - rift.z);
                        away = away.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : away.normalize();
                        Vec3 target = rift.add(away.scale(PULL_DISTANCE)).add(0, -2.0, 0);
                        Vec3 motion = target.subtract(player.position()).scale(0.15);
                        if (motion.length() > 0.35) motion = motion.normalize().scale(0.35);
                        player.setDeltaMovement(motion);
                        player.hurtMarked = true;
                        player.resetFallDistance();
                    }
                }
                if (fight.ticks == 120) {
                    fight.origin.playSound(null, fight.heart, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 2.0f, 0.6f);
                }
                if (fight.ticks == 150) {
                    fight.origin.playSound(null, fight.heart, SoundEvents.PORTAL_TRAVEL, SoundSource.HOSTILE, 0.4f, 0.7f);
                }
                if (fight.ticks >= RIFT_TICKS) {
                    enterArena(arena, fight, players);
                }
            }
            case IN_ARENA -> {
                // le sol pousse, un anneau par tick
                int ring = fight.ticks - FLOOR_START;
                if (ring >= 0 && ring <= RADIUS) buildRing(arena, fight.center(), ring, true);
                if (ring == 0) arena.playSound(null, fight.center().above(), SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 0.6f, 1.2f);
                if (fight.boss != null && fight.ticks > 20 && fight.ticks < SPAWN_TICKS - 10 && fight.ticks % 4 == 0) {
                    Vec3 b = fight.boss.position().add(0, 1.2, 0);
                    arena.sendParticles(ParticleTypes.END_ROD, b.x, b.y, b.z, 1, 1.0, 1.2, 1.0, 0.02);
                }
                // personne bouge pendant l'apparition
                for (int i = 0; i < players.size(); i++) {
                    Vec3 spot = playerSpot(fight, i, players.size());
                    ServerPlayer player = players.get(i);
                    if (player.position().distanceToSqr(spot) > 2.0 * 2.0) {
                        player.teleportTo(arena, spot.x, spot.y, spot.z, 180f, 0f);
                    }
                }
                if (fight.ticks >= SPAWN_TICKS) {
                    if (fight.boss != null) fight.boss.setNoGravity(false); // il descend sur le sol
                    setStage(fight, FIGHT, players);
                }
            }
            case FIGHT -> {
                if (fight.boss == null || fight.boss.isRemoved() && !fight.boss.isDeadOrDying()) return false;
                // si il sort du disque (dash, tp) on le remet au milieu sinon il tombe dans le vide
                BlockPos c = fight.center();
                double dx = fight.boss.getX() - (c.getX() + 0.5), dz = fight.boss.getZ() - (c.getZ() + 0.5);
                if (fight.boss.isAlive() && (fight.boss.getY() < FLOOR_Y - 1 || dx * dx + dz * dz > (RADIUS - 1) * (RADIUS - 1))) {
                    arena.sendParticles(ParticleTypes.LARGE_SMOKE, fight.boss.getX(), fight.boss.getY() + 1, fight.boss.getZ(), 20, 0.4, 0.8, 0.4, 0.02);
                    fight.boss.teleportTo(c.getX() + 0.5, FLOOR_Y + 1, c.getZ() + 0.5);
                    fight.boss.setDeltaMovement(Vec3.ZERO);
                    fight.boss.resetFallDistance();
                    arena.sendParticles(ParticleTypes.LARGE_SMOKE, c.getX() + 0.5, FLOOR_Y + 2, c.getZ() + 0.5, 20, 0.4, 0.8, 0.4, 0.02);
                }
                if (fight.boss.isDeadOrDying()) {
                    setStage(fight, OUTRO, players);
                }
            }
            case OUTRO -> {
                if (fight.ticks == OUTRO_TICKS - FADE_TICKS) {
                    for (ServerPlayer player : players) send(player, OUTRO, fight.heart);
                }
                if (fight.ticks >= OUTRO_TICKS) {
                    for (ServerPlayer player : players) {
                        sendHome(player);
                        send(player, RETURN, fight.heart);
                    }
                    return false;
                }
            }
            default -> {}
        }
        return true;
    }

    private static void enterArena(ServerLevel arena, Fight fight, List<ServerPlayer> players) {
        BlockPos center = fight.center();
        forceChunks(arena, center, true);
        clearBiome(arena, center);

        for (int i = 0; i < players.size(); i++) {
            ServerPlayer player = players.get(i);
            Vec3 spot = playerSpot(fight, i, players.size());
            // une barriere sous les pieds en attendant le sol
            arena.setBlock(BlockPos.containing(spot).below(), Blocks.BARRIER.defaultBlockState(), Block.UPDATE_CLIENTS);
            player.stopRiding();
            player.setCamera(player);
            player.teleportTo(arena, spot.x, spot.y, spot.z, 180f, 0f);
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
        }

        SmokeBossEntity boss = ModEntities.SMOKE_BOSS.get().create(arena);
        if (boss != null) {
            boss.moveTo(center.getX() + 0.5, FLOOR_Y + 4, center.getZ() - 12 + 0.5, 0f, 0f);
            boss.setYHeadRot(0f);
            boss.setNoGravity(true);
            fight.boss = boss; // avant addFreshEntity sinon onJoin le vire
            arena.addFreshEntity(boss);
        }
        setStage(fight, IN_ARENA, players);
    }

    private static void setStage(Fight fight, int stage, List<ServerPlayer> players) {
        fight.stage = stage;
        fight.ticks = 0;
        for (ServerPlayer player : players) send(player, stage, fight.heart);
    }

    private static void cleanup(MinecraftServer server, Fight fight) {
        ServerLevel arena = server.getLevel(ARENA);
        String boss = fight.boss == null ? "aucun" : fight.boss.isDeadOrDying() ? "mort" : fight.boss.isRemoved() ? "disparu (" + fight.boss.getRemovalReason() + ")" : "vivant";
        UnderVoidMod.LOGGER.info("arene d'enera finie : etape {}, boss {}, joueurs {}", fight.stage, boss, fight.players.size());
        if (fight.boss != null && fight.boss.isAlive()) fight.boss.discard();
        // si ca s'est mal fini ceux qui restent rentrent au temple
        for (UUID id : fight.players) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                if (player.level() == arena) sendHome(player);
                else player.removeData(ModAttachments.ARENA_RETURN);
                send(player, RETURN, fight.heart);
            }
        }
        if (arena != null && fight.stage != RIFT) {
            for (int r = 0; r <= RADIUS; r++) buildRing(arena, fight.center(), r, false);
            forceChunks(arena, fight.center(), false);
        }
    }

    // sol en barieres, le client dessine le miroir par dessus
    private static void buildRing(ServerLevel arena, BlockPos c, int ring, boolean build) {
        BlockState floor = Blocks.BARRIER.defaultBlockState();
        BlockState edge = floor;
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -ring - 1; dx <= ring + 1; dx++) {
            for (int dz = -ring - 1; dz <= ring + 1; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > ring + 0.5 || (ring > 0 && d <= ring - 0.5)) continue;
                BlockState state = !build ? air : ring >= RADIUS ? edge : floor;
                arena.setBlock(pos.set(c.getX() + dx, FLOOR_Y, c.getZ() + dz), state, Block.UPDATE_CLIENTS);
            }
        }
    }

    // les vieux mondes ont l'arene avec le biome du miasme (particules violettes), on remet the_void
    private static void clearBiome(ServerLevel arena, BlockPos c) {
        Holder<Biome> theVoid = arena.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.THE_VOID);
        List<ChunkAccess> chunks = new ArrayList<>();
        int r = (RADIUS >> 4) + 1;
        for (int cx = -r; cx <= r; cx++) {
            for (int cz = -r; cz <= r; cz++) {
                ChunkAccess chunk = arena.getChunk((c.getX() >> 4) + cx, (c.getZ() >> 4) + cz);
                if (chunk.getNoiseBiome(0, FLOOR_Y >> 2, 0).is(Biomes.THE_VOID)) continue;
                chunk.fillBiomesFromNoise((x, y, z, sampler) -> theVoid, arena.getChunkSource().randomState().sampler());
                chunk.setUnsaved(true);
                chunks.add(chunk);
            }
        }
        if (!chunks.isEmpty()) arena.getChunkSource().chunkMap.resendBiomesForChunks(chunks);
    }

    private static void forceChunks(ServerLevel arena, BlockPos c, boolean force) {
        int r = (RADIUS >> 4) + 1;
        for (int cx = -r; cx <= r; cx++) {
            for (int cz = -r; cz <= r; cz++) {
                arena.setChunkForced((c.getX() >> 4) + cx, (c.getZ() >> 4) + cz, force);
            }
        }
    }

    private static Vec3 playerSpot(Fight fight, int index, int count) {
        BlockPos c = fight.center();
        double x = c.getX() + 0.5 + (index - (count - 1) / 2.0) * 2.0;
        return new Vec3(x, FLOOR_Y + 1, c.getZ() + 3.5);
    }

    public static Vec3 riftPos(BlockPos heart) {
        return Vec3.atBottomCenterOf(heart).add(0, 3.5, 0);
    }
    private static int freeSlot() {
        int slot = 0;
        while (true) {
            int s = slot;
            if (FIGHTS.stream().noneMatch(f -> f.slot == s)) return slot;
            slot++;
        }
    }

    private static Fight fightOf(ServerPlayer player) {
        for (Fight fight : FIGHTS) {
            if (fight.players.contains(player.getUUID())) return fight;
        }
        return null;
    }

    private static void send(ServerPlayer player, int stage, BlockPos heart) {
        PacketDistributor.sendToPlayer(player, new EneraCinematicPayload(stage, heart));
    }

    private static void sendHome(ServerPlayer player) {
        ArenaReturn back = player.getExistingDataOrNull(ModAttachments.ARENA_RETURN);
        player.removeData(ModAttachments.ARENA_RETURN);
        ServerLevel level = back == null ? null : player.server.getLevel(back.dimension());
        if (level == null) {
            // plus de point de retour, on le renvoie a son spawn comme une mort
            var respawn = player.findRespawnPositionAndUseSpawnBlock(false, net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING);
            player.changeDimension(respawn);
            return;
        }
        player.stopRiding();
        player.teleportTo(level, back.pos().x, back.pos().y, back.pos().z, back.yaw(), back.pitch());
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
    }

    private static ArenaReturn returnOf(ServerPlayer player) {
        return player.level().dimension().equals(ARENA) ? player.getExistingDataOrNull(ModAttachments.ARENA_RETURN) : null;
    }

    // les cas chelous (mort, deco, restart...)
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Fight fight = fightOf(player);
        if (fight != null) fight.players.remove(player.getUUID());
        // mort pendant la faille : juste enlever l'ecran noir
        if (fight != null && !player.level().dimension().equals(ARENA)) {
            player.removeData(ModAttachments.ARENA_RETURN);
            send(player, RETURN, fight.heart);
        }
    }

    // les drops vont au temple sinon ils finissent dans le vide
    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || !level.dimension().equals(ARENA)) return;
        ServerLevel targetLevel;
        Vec3 target;
        if (event.getEntity() instanceof ServerPlayer player) {
            ArenaReturn back = returnOf(player);
            if (back == null || (targetLevel = level.getServer().getLevel(back.dimension())) == null) return;
            target = back.pos();
        } else if (event.getEntity() instanceof SmokeBossEntity boss) {
            Fight fight = FIGHTS.stream().filter(f -> f.boss == boss).findFirst().orElse(null);
            if (fight == null) return;
            targetLevel = fight.origin;
            target = Vec3.atCenterOf(fight.heart).add(0, 1, 0);
        } else {
            return;
        }
        targetLevel.getChunkAt(BlockPos.containing(target));
        for (ItemEntity drop : event.getDrops()) {
            ItemEntity copy = new ItemEntity(targetLevel, target.x, target.y, target.z, drop.getItem().copy());
            copy.setDefaultPickUpDelay();
            targetLevel.addFreshEntity(copy);
        }
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onExperience(LivingExperienceDropEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || !level.dimension().equals(ARENA)) return;
        if (event.getEntity() instanceof ServerPlayer player && returnOf(player) instanceof ArenaReturn back) {
            ServerLevel targetLevel = level.getServer().getLevel(back.dimension());
            if (targetLevel == null) return;
            ExperienceOrb.award(targetLevel, back.pos(), event.getDroppedExperience());
            event.setDroppedExperience(0);
        } else if (event.getEntity() instanceof SmokeBossEntity boss) {
            for (Fight fight : FIGHTS) {
                if (fight.boss == boss) {
                    ExperienceOrb.award(fight.origin, Vec3.atCenterOf(fight.heart).add(0, 1, 0), event.getDroppedExperience());
                    event.setDroppedExperience(0);
                }
            }
        }
    }

    // mort dans l'arene = retour au temple
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.getExistingDataOrNull(ModAttachments.ARENA_RETURN) != null) {
            sendHome(player);
            send(player, RETURN, player.blockPosition());
        }
    }

    // reco apres le combat ou apres un restart, l'arene existe plus
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.level().dimension().equals(ARENA)) {
            if (fightOf(player) == null) sendHome(player);
        } else if (fightOf(player) == null) {
            player.removeData(ModAttachments.ARENA_RETURN);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        for (Fight fight : FIGHTS) fight.players.remove(event.getEntity().getUUID());
    }

    // pas de degats pendant la cinematique
    @SubscribeEvent
    public static void onInvulnerability(EntityInvulnerabilityCheckEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        Fight fight = fightOf(player);
        if (fight != null && fight.stage != FIGHT) event.setInvulnerable(true);
    }

    // un enera qui reste d'avant un restart
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof SmokeBossEntity boss)) return;
        if (!event.getLevel().dimension().equals(ARENA)) return;
        if (FIGHTS.stream().noneMatch(f -> f.boss == boss)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onPotentialSpawns(LevelEvent.PotentialSpawns event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension().equals(ARENA)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        FIGHTS.clear();
    }
}
