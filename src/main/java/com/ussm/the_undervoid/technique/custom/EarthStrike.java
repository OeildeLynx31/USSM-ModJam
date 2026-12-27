package com.ussm.the_undervoid.technique.custom;

import com.ussm.the_undervoid.attachment.ModAttachments;
import com.ussm.the_undervoid.item.custom.KatanaItem;
import com.ussm.the_undervoid.technique.Technique;
import com.ussm.the_undervoid.technique.TechniqueEvents;
import com.ussm.the_undervoid.technique.entity.EarthChunkEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class EarthStrike extends Technique {
    public static final int LAUNCH = 9; // le tick ou on tape le bloc
    private static final double SPEED = 1.7;
    private final Map<UUID, EarthChunkEntity> floating = new HashMap<>();

    public EarthStrike() {
        super("earth_strike", 120, 14);
    }

    @Override
    public void use(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = findGround(player);
        if (pos == null) {
            // Pas de sol, on rend le cooldown
            player.setData(ModAttachments.TECHNIQUES, player.getData(ModAttachments.TECHNIQUES).cooldown(id(), level.getGameTime() + 10));
            player.displayClientMessage(Component.translatable("message.the_undervoid.earth_strike.no_ground"), true);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.PLAYERS, 0.8f, 0.8f);
            TechniqueEvents.stop(player, true);
            return;
        }

        BlockState state = level.getBlockState(pos);
        Map<BlockPos, BlockState> parts = new LinkedHashMap<>();
        for (BlockPos p : cluster(player, pos)) parts.put(p, level.getBlockState(p));
        int i = 0;
        for (BlockPos p : parts.keySet()) {
            // pas de drop, et les particules 1 bloc sur 2 sinon ca fait trop
            if (i++ % 2 == 0) level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, p, Block.getId(parts.get(p)));
            level.removeBlock(p, false);
            level.gameEvent(player, GameEvent.BLOCK_DESTROY, p);
        }
        floating.put(player.getUUID(), EarthChunkEntity.tearOut(player, pos, state, parts));
        level.playSound(null, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1f, 0.5f);
        fx(player, 0);
    }

    @Override
    public void tick(ServerPlayer player, int age) {
        if (age != LAUNCH) return;
        if (!KatanaItem.isKatana(player.getMainHandItem())) {
            TechniqueEvents.stop(player, true);
            return;
        }
        ServerLevel level = player.serverLevel();
        EarthChunkEntity chunk = floating.remove(player.getUUID());
        player.swing(InteractionHand.MAIN_HAND, true);
        fx(player, 1);
        level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1f, 0.8f);
        if (chunk == null || !chunk.isAlive() || !chunk.isRising()) return;

        // on vise la ou le joueur regarde
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 target = level.clip(new ClipContext(eye, eye.add(look.scale(48)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
        Vec3 dir = target.subtract(chunk.getBoundingBox().getCenter());
        if (dir.lengthSqr() < 9 || dir.normalize().dot(look) < 0.5) dir = look;
        // un peu vers le haut sinon il pique dans le sol direct
        dir = dir.normalize().add(0, 0.08, 0);
        chunk.launch(dir, SPEED);
        level.playSound(null, chunk.getX(), chunk.getY(), chunk.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.2f, 0.6f);
        level.playSound(null, chunk.getX(), chunk.getY(), chunk.getZ(), chunk.getBlockState().getSoundType(level, chunk.blockPosition(), chunk).getHitSound(), SoundSource.BLOCKS, 1.5f, 0.6f);
    }

    @Override
    public void stop(ServerPlayer player, boolean interrupted) {
        EarthChunkEntity chunk = floating.remove(player.getUUID());
        if (chunk != null && chunk.isAlive()) chunk.drop();
        if (interrupted && !player.hasDisconnected()) fx(player, 2);
    }

    // devant les pieds, sinon une marche, sinon un bloc plus bas
    private static BlockPos findGround(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        flat = flat.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, player.getYRot()) : flat.normalize();
        int feet = (int) Math.floor(player.getY() + 0.01);
        for (double dist : new double[]{1.5, 2.2, 1.0}) {
            double x = player.getX() + flat.x * dist;
            double z = player.getZ() + flat.z * dist;
            for (int dy : new int[]{-1, 0, -2}) {
                BlockPos pos = BlockPos.containing(x, feet + dy, z);
                if (canTear(player, pos, false)) return pos;
            }
        }
        return null;
    }

    // 3x3 + un peu en dessous, ca fait un caillou pas trop carré
    private static List<BlockPos> cluster(ServerPlayer player, BlockPos center) {
        List<BlockPos> list = new ArrayList<>();
        list.add(center);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos p = center.offset(dx, 0, dz);
                if ((dx != 0 || dz != 0) && canTear(player, p, false)) list.add(p);
            }
        }
        BlockPos below = center.below();
        if (canTear(player, below, true)) {
            list.add(below);
            for (BlockPos p : new BlockPos[]{below.north(), below.south(), below.east(), below.west()}) {
                if (list.contains(p.above()) && player.getRandom().nextFloat() < 0.6f && canTear(player, p, true)) list.add(p);
            }
        }
        return list;
    }

    private static boolean canTear(ServerPlayer player, BlockPos pos, boolean under) {
        ServerLevel level = player.serverLevel();
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.hasBlockEntity() || state.is(BlockTags.WITHER_IMMUNE) || state.is(BlockTags.ICE)) return false;
        if (state.getDestroySpeed(level, pos) < 0 || !state.getFluidState().isEmpty() || !state.isCollisionShapeFullBlock(level, pos)) return false;
        // le dessus doit etre libre, sauf pour ceux d'en dessous evidemment
        if (!under && !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) return false;
        if (player.getBoundingBox().move(0, under ? -1.1 : -0.1, 0).intersects(new AABB(pos))) return false;
        // spawn, mode aventure, claims des autres etc
        if (!level.mayInteract(player, pos) || !player.mayBuild() || player.blockActionRestricted(level, pos, player.gameMode.getGameModeForPlayer())) return false;
        return !NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled();
    }
}
