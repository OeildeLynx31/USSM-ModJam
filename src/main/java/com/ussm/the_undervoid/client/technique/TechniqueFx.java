package com.ussm.the_undervoid.client.technique;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.player.Player;

public interface TechniqueFx {
    // appelé chez le joueur et chez tout ceux qui le voient
    void start(Player player, int stage);

    // anim en 3e perso, age = ticks depuis le stage 0 (avec le partialTick)
    // que les rotations sinon ca part en vrille, true si on a bougé qq chose
    default boolean animate(PlayerModel<?> model, Player player, float age) {
        return false;
    }

    default int animationTicks() {
        return 0;
    }
}
