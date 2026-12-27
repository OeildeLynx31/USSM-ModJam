package com.ussm.the_undervoid.technique.entity;

import net.minecraft.server.level.ServerPlayer;

// un projectile de technique que la tempete de lames peut decouper (cote serveur)
public interface Cuttable {
    void cut(ServerPlayer by);
}
