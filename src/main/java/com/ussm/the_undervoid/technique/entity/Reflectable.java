package com.ussm.the_undervoid.technique.entity;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

// un projectile de technique que le moulinet peut renvoyer (cote serveur)
public interface Reflectable {
    void reflect(ServerPlayer by, Vec3 direction);
}
