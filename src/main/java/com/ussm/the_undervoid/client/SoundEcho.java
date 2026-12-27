package com.ussm.the_undervoid.client;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;

final class SoundEcho {
    private record Beat(int tick, SoundEvent sound, float volume, float pitch) {}

    private final Deque<Beat> recent = new ArrayDeque<>();
    private final Deque<Beat> reply = new ArrayDeque<>();

    void remember(LocalPlayer player, SoundInstance sound) {
        if (sound.isRelative() || sound.isLooping()) return;
        if (sound.getSource() != SoundSource.BLOCKS && sound.getSource() != SoundSource.PLAYERS) return;
        if (player.distanceToSqr(sound.getX(), sound.getY(), sound.getZ()) > 36) return;
        String path = sound.getLocation().getPath();
        if (!path.startsWith("block.") || !(path.endsWith(".step") || path.endsWith(".hit") || path.endsWith(".break")
                || path.endsWith(".place") || path.endsWith(".open") || path.endsWith(".close"))) return;
        if (!recent.isEmpty() && player.tickCount - recent.getLast().tick < 3) return;
        if (recent.size() == 12) recent.removeFirst();
        recent.addLast(new Beat(player.tickCount, SoundEvent.createVariableRangeEvent(sound.getLocation()),
                path.endsWith(".step") ? 0.41f : 0.6f, 0.97f));
    }

    void start(int tick) {
        reply.clear();
        while (!recent.isEmpty() && tick - recent.getFirst().tick > 160) recent.removeFirst();
        if (recent.isEmpty()) {
            reply.add(new Beat(5, SoundEvents.STONE_HIT, 0.62f, 0.96f));
            reply.add(new Beat(14, SoundEvents.STONE_HIT, 0.60f, 0.97f));
            reply.add(new Beat(22, SoundEvents.STONE_BREAK, 0.53f, 0.94f));
        } else {
            int last = recent.getLast().tick;
            int first = Math.max(last - 38, recent.getFirst().tick);
            for (Beat beat : recent) {
                if (beat.tick >= first) reply.addLast(new Beat(beat.tick - first + 4, beat.sound, beat.volume, beat.pitch));
            }
        }
        Beat extra = reply.getLast();
        reply.addLast(new Beat(extra.tick + 16, extra.sound, extra.volume, extra.pitch * 0.83f));
    }

    void tick(int age, Vec3 point, Vec3 close) {
        while (!reply.isEmpty() && reply.getFirst().tick <= age) {
            Beat beat = reply.removeFirst();
            OppressionEffects.play(beat.sound, reply.isEmpty() ? close : point, beat.volume, beat.pitch);
        }
    }

    void clear() {
        recent.clear();
        reply.clear();
    }
}
