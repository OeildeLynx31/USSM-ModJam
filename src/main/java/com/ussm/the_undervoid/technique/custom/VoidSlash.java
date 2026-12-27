package com.ussm.the_undervoid.technique.custom;

import com.ussm.the_undervoid.entity.ModEntities;
import com.ussm.the_undervoid.item.custom.KatanaItem;
import com.ussm.the_undervoid.technique.Technique;
import com.ussm.the_undervoid.technique.entity.VoidSlashEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class VoidSlash extends Technique {
    private static final int RELEASE_TICK = 2;

    public VoidSlash() {
        super("void_slash", 100, RELEASE_TICK);
    }

    @Override
    public void use(ServerPlayer player) {
        fx(player, 0);
        player.swing(InteractionHand.MAIN_HAND, true);
    }

    // le slash part au milieu du coup
    @Override
    public void tick(ServerPlayer player, int age) {
        if (age != RELEASE_TICK || !KatanaItem.isKatana(player.getMainHandItem())) {
            return;
        }
        ServerLevel level = player.serverLevel();
        Vec3 look = player.getLookAngle();
        Vec3 eye = player.getEyePosition();
        Vec3 pos = eye.add(0.0, -0.3, 0.0).add(look);

        // collé a un mur = il part du mur et s'eclate direct dessus
        BlockHitResult hit = level.clip(new ClipContext(eye, pos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.MISS) {
            pos = hit.getLocation().subtract(look.scale(0.1));
        }

        VoidSlashEntity slash = new VoidSlashEntity(ModEntities.VOID_SLASH.get(), level);
        slash.launch(player, pos, look);
        level.addFreshEntity(slash);
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0f, 1.3f);
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5f, 1.2f);
    }
}
