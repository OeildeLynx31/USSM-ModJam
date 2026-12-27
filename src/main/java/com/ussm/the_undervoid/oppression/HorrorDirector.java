package com.ussm.the_undervoid.oppression;

import com.ussm.the_undervoid.worldgen.biome.ModBiomes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayDeque;

import static com.ussm.the_undervoid.oppression.Pressure.Cue;

final class HorrorDirector {
    private final ArrayDeque<Cue> recent = new ArrayDeque<>();
    private final ArrayDeque<BlockPos> route = new ArrayDeque<>();
    private int rest, combat, still, sprint, turns, mining, burst, delay, torch, replyWindow, follow;
    private float yaw;
    private boolean away;
    private BlockPos room;

    void mine() {
        burst = Math.min(5, burst + 1);
        delay = 2;
        mining = 70;
    }

    void torch() { torch = 110; }
    void fight() { combat = 12; }

    void pause(int seconds) {
        rest = seconds;
        burst = replyWindow = follow = 0;
    }

    Cue choose(ServerPlayer p, Pressure state, Cue proposed, boolean cave, boolean storm, double moved, float sanity) {
        var random = p.getRandom();
        if (rest > 0) {
            rest--;
            burst = 0;
        }
        if (combat > 0) combat--;
        if (p.hurtTime > 0 || p.tickCount - p.getLastHurtByMobTimestamp() < 60 && p.getLastHurtByMob() != null) fight();
        still = moved < 0.1 ? still + 1 : 0;
        sprint = p.isSprinting() ? 24 : Math.max(0, sprint - 1);
        turns = Math.abs(Mth.wrapDegrees(yaw - p.getYRot())) > 100 ? 30 : Math.max(0, turns - 1);
        yaw = p.getYRot();
        if (mining > 0) mining--;
        if (torch > 0) torch--;
        if (replyWindow > 0) replyWindow--;
        if (delay > 0 && --delay == 0 && !cave) burst = 0;
        var pos = p.blockPosition();
        if (route.isEmpty() || route.getLast().distSqr(pos) > 36) {
            boolean revisit = route.size() > 5 && route.stream().anyMatch(old -> old.distSqr(pos) < 9);
            if (route.size() == 32) route.removeFirst();
            route.addLast(pos);
            if (revisit) away = true;
        }
        if (room != null && (room.distSqr(pos) > 64 || !(p.level().getBlockState(room).getBlock() instanceof DoorBlock))) room = null;
        if (still == 10 && room == null && p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) > pos.getY()+2) {
            for (var door : BlockPos.betweenClosed(pos.offset(-5, -1, -5), pos.offset(5, 2, 5))) {
                var block = p.level().getBlockState(door);
                if (block.getBlock() instanceof DoorBlock && !block.getValue(BlockStateProperties.OPEN)) {
                    room = door.immutable();
                    break;
                }
            }
        }
        if (proposed == Cue.HUSH && (rest > 0 || combat > 0)) return Cue.NONE;
        if (proposed == Cue.WARNING || proposed == Cue.RELIEF || proposed == Cue.HUSH) {
            pause(proposed == Cue.RELIEF ? 18 : 10);
            return proposed;
        }
        if (storm || combat > 0 || cave && state.attention() >= 72) {
            follow = burst = 0;
            return Cue.NONE;
        }
        boolean reply = burst > 0 && delay == 0;
        int count = burst;
        if (reply) burst = 0;
        if (rest > 0 || cave && !state.canDisturb()) return Cue.NONE;
        if (reply && cave && (replyWindow > 0 || random.nextInt(4) == 0)) {
            boolean again = replyWindow > 0;
            replyWindow = again ? 0 : 16;
            return schedule(Cue.values()[Cue.REPLY1.ordinal() + count - 1], 4);
        }
        if (follow > 0) {
            follow = 0;
            return schedule(Cue.EXHALE, 18);
        }
        if (proposed == Cue.NONE) return proposed;
        if (random.nextInt(13) == 0) {
            pause(55 + random.nextInt(70));
            return Cue.NONE;
        }
        var biome = p.level().getBiome(p.blockPosition());
        int level = cave ? state.attention() : state.tension();
        Cue pick = proposed;
        if (proposed == Cue.TRAIL || proposed == Cue.SOUL_TRAIL) return schedule(proposed, 10);
        if (room != null && still >= 10 && random.nextBoolean()) pick = Cue.SHELTER;
        else if (away && random.nextInt(3) == 0) {
            pick = Cue.MEMORY;
            away = false;
        } else if (p.serverLevel().players().stream().anyMatch(q -> q != p && Oppression.eligible(q) && p.distanceToSqr(q) < 900)
                && random.nextInt(6) == 0) pick = random.nextBoolean() ? Cue.ALLY : Cue.DOUBLE;
        else if (random.nextInt(10) < (sanity < 70 ? 7 : 6)) {
            if (cave) pick = biome.is(ModBiomes.BLOOM) ? Cue.CHIME : Cue.CAVERN;
            else if (biome.is(ModBiomes.VOID_FOREST)) {
                pick = level < 42 ? Cue.BRANCH : level < 68 ? Cue.PEEK : random.nextBoolean() ? Cue.STALK : Cue.CIRCLE;
            } else if (biome.is(ModBiomes.MIASMA)) {
                pick = level < 42 ? Cue.FILTER : level < 65 ? Cue.COUGH : Cue.GAS;
            } else pick = level < 42 ? Cue.DISTANT : level < 65 ? Cue.WATCH : Cue.PASSAGE;
        } else if (still >= 8) pick = Cue.EXHALE;
        else if (turns > 0) pick = Cue.DOUBLE;
        else if (sprint > 0) pick = Cue.RUSH;
        else if (mining > 0 || torch > 0) pick = Cue.ECHO;
        if (recent.contains(pick)) pick = recent.contains(proposed) ? Cue.NONE : proposed;
        if (pick == Cue.NONE) return pick;
        if (pick == Cue.BRANCH || pick == Cue.CAVERN) follow = random.nextInt(3) == 0 ? 1 : 0;
        return schedule(pick, pick == Cue.STALK ? 92 : follow > 0 ? 6 : 11);
    }

    private Cue schedule(Cue cue, int seconds) {
        rest = seconds;
        if (recent.size() == 3) recent.removeFirst();
        recent.addLast(cue);
        return cue;
    }
}
