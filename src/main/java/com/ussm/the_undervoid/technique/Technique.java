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

    // une boite devant le joueur, de la taille de la portée
    protected static AABB front(ServerPlayer player, double range) {
        return player.getBoundingBox().move(player.getLookAngle().scale(range / 2)).inflate(range / 2, 1, range / 2);
    }

    protected static List<LivingEntity> inFront(ServerPlayer player, double range) {
        return player.level().getEntitiesOfClass(LivingEntity.class, front(player, range));
    }

    // devant = du coté ou il regarde
    public static boolean facing(ServerPlayer player, Vec3 pos) {
        return pos.subtract(player.getEyePosition()).dot(player.getLookAngle()) > 0;
    }
}
