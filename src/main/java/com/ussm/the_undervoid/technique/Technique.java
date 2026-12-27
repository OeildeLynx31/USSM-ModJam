package com.ussm.the_undervoid.technique;

import com.ussm.the_undervoid.network.TechniquePayloads;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

public abstract class Technique {
    private final String id;
    private final int cooldown;  // en ticks
    private final int duration;  // 0 = coup direct, sinon tick() tourne pendant ce temps la

    protected Technique(String id, int cooldown, int duration) {
        this.id = id;
        this.cooldown = cooldown;
        this.duration = duration;
    }

    public String id() {
        return id;
    }

    public int cooldown() {
        return cooldown;
    }

    public int duration() {
        return duration;
    }

    public Component name() {
        return Component.translatable("technique.the_undervoid." + id);
    }

    public Component description() {
        return Component.translatable("technique.the_undervoid." + id + ".desc");
    }

    public abstract void use(ServerPlayer player);

    public void tick(ServerPlayer player, int age) {
    }

    // interrupted = coupée avant la fin (mort, dimension, autre technique...)
    public void stop(ServerPlayer player, boolean interrupted) {
    }

    // Quand on rappuie sur la touche pendant que ca dure, genre l'envol
    public boolean pressAgain(ServerPlayer player, int age) {
        return false;
    }

    protected void fx(ServerPlayer player, int stage) {
        //PacketDistributor.sendToPlayer(player, new TechniquePayloads.Fx(player.getId(), id, stage));
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new TechniquePayloads.Fx(player.getId(), id, stage));
    }

    // tout ce qui est vivant devant le joueur, angle en degrés
    protected static List<LivingEntity> inCone(ServerPlayer player, double range, double angle) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double cos = Math.cos(Math.toRadians(angle));
        AABB box = player.getBoundingBox().inflate(range);
        return player.level().getEntitiesOfClass(LivingEntity.class, box, entity -> {
            if (entity == player || !entity.isAlive() || entity.isSpectator()) return false;

            Vec3 toEntity = entity.getBoundingBox().getCenter().subtract(eye);
            double dist = toEntity.length();
            if (dist > range + entity.getBbWidth() / 2) return false;
            // mob carrément dans notre hitbox = touché quand meme
            return dist < 0.5 || toEntity.normalize().dot(look) >= cos;
        });
    }
}
