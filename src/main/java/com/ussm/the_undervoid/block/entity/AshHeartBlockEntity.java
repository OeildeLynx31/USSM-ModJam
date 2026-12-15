package com.ussm.the_undervoid.block.entity;

import com.ussm.the_undervoid.block.custom.AshHeartBlock;
import com.ussm.the_undervoid.entity.EneraArena;
import com.ussm.the_undervoid.entity.ModEntities;
import com.ussm.the_undervoid.entity.custom.SmokeBossEntity;
import com.ussm.the_undervoid.item.custom.VoidBallProjectile;
import com.ussm.the_undervoid.particle.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public class AshHeartBlockEntity extends BlockEntity {
    private static final int RITUAL_TICKS = 60;
    private static final Map<Level, Map<BlockPos, SmokeRitual>> CLIENT_RITUALS = new WeakHashMap<>();

    private UUID ritualBall;
    private SmokeRitual ritual;

    public AshHeartBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ASH_HEART.get(), pos, state);
    }

    public boolean startRitual(ServerLevel level, VoidBallProjectile ball) {
        if (ritual != null || !getBlockState().getValue(AshHeartBlock.LIT)
                || level.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }

        List<BlockPos> sources = campfiresAround(level, worldPosition);
        sources.add(worldPosition);
        ritualBall = ball.getUUID();
        ritual = new SmokeRitual(level.getGameTime() + RITUAL_TICKS, List.copyOf(sources), smokeTarget());
        syncRitual(level, worldPosition, getBlockState());
        return true;
    }

    public Vec3 smokeTarget() {
        return Vec3.atBottomCenterOf(worldPosition).add(0, 0.9, 0);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AshHeartBlockEntity heart) {
        if (!(level instanceof ServerLevel server) || heart.ritual == null) return;

        var entity = heart.ritualBall == null ? null : server.getEntity(heart.ritualBall);
        if (server.getGameTime() < heart.ritual.endsAt()) {
            if (entity instanceof VoidBallProjectile ball) {
                Vec3 target = heart.ritual.target();
                ball.setPos(target.x, target.y, target.z);
                ball.setDeltaMovement(Vec3.ZERO);
            }
            return;
        }

        if (entity instanceof VoidBallProjectile ball
                && server.getDifficulty() != Difficulty.PEACEFUL
                && (EneraArena.start(server, pos) || heart.spawnEnera(server, pos, state))) {
            ball.discard();
            for (BlockPos fire : campfiresAround(level, pos)) {
                BlockState fireState = level.getBlockState(fire);
                CampfireBlock.dowse(null, level, fire, fireState);
                level.setBlock(fire, fireState.setValue(CampfireBlock.LIT, false), Block.UPDATE_ALL);
            }
            level.setBlock(pos, state.setValue(AshHeartBlock.LIT, false), Block.UPDATE_ALL);
        }

        heart.ritualBall = null;
        heart.ritual = null;
        heart.syncRitual(server, pos, level.getBlockState(pos));
    }

    private boolean spawnEnera(ServerLevel level, BlockPos pos, BlockState state) {
        SmokeBossEntity boss = ModEntities.SMOKE_BOSS.get().create(level);
        if (boss == null) return false;

        double feetY = pos.getY() + state.getCollisionShape(level, pos).max(Direction.Axis.Y);
        boss.moveTo(pos.getX() + 0.5, feetY, pos.getZ() + 0.5, state.getValue(AshHeartBlock.FACING).toYRot(), 0f);
        return level.noBlockCollision(boss, boss.getBoundingBox()) && level.addFreshEntity(boss);
    }

    private static List<BlockPos> campfiresAround(Level level, BlockPos heart) {
        List<BlockPos> fires = new ArrayList<>();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos neighbor = heart.relative(side);
            if (!level.hasChunkAt(neighbor)) continue;

            for (int dy = -1; dy <= 1; dy++) {
                BlockPos pos = neighbor.above(dy);
                BlockState state = level.getBlockState(pos);
                if (state.is(Blocks.CAMPFIRE) && state.getValue(CampfireBlock.LIT)) {
                    fires.add(pos);
                }
            }
        }
        return fires;
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, AshHeartBlockEntity heart) {
        if (heart.ritual != null && level.getGameTime() < heart.ritual.endsAt()) {
            CLIENT_RITUALS.computeIfAbsent(level, key -> new HashMap<>()).put(pos, heart.ritual);
        } else {
            removeClientRitual(level, pos);
        }

        RandomSource random = level.random;
        if (random.nextFloat() < 0.11f) {
            for (int i = 0; i < random.nextInt(2) + 2; i++) {
                level.addAlwaysVisibleParticle(ModParticles.BLACK_SIGNAL_SMOKE.get(), true,
                        pos.getX() + 0.5 + random.nextDouble() / 3.0 * (random.nextBoolean() ? 1 : -1),
                        pos.getY() + random.nextDouble() + random.nextDouble(),
                        pos.getZ() + 0.5 + random.nextDouble() / 3.0 * (random.nextBoolean() ? 1 : -1),
                        0.0, 0.07, 0.0);
            }
        }
    }

    public static Vec3 findSmokeTarget(Level level, BlockPos origin) {
        Map<BlockPos, SmokeRitual> rituals = CLIENT_RITUALS.get(level);
        if (rituals == null) return null;

        for (var entry : rituals.entrySet()) {
            BlockPos heart = entry.getKey();
            SmokeRitual ritual = entry.getValue();
            if (level.getGameTime() >= ritual.endsAt()
                    || !level.getBlockState(heart).getOptionalValue(AshHeartBlock.LIT).orElse(false)) continue;

            for (BlockPos source : ritual.sources()) {
                int height = origin.getY() - source.getY();
                if (origin.getX() == source.getX() && origin.getZ() == source.getZ() && height >= 0 && height < 2) {
                    return ritual.target();
                }
            }
        }
        return null;
    }

    private static void removeClientRitual(Level level, BlockPos pos) {
        Map<BlockPos, SmokeRitual> rituals = CLIENT_RITUALS.get(level);
        if (rituals != null) {
            rituals.remove(pos);
            if (rituals.isEmpty()) CLIENT_RITUALS.remove(level);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && level.isClientSide()) removeClientRitual(level, worldPosition);
    }

    private void syncRitual(ServerLevel level, BlockPos pos, BlockState state) {
        setChanged();
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (ritual == null) return;

        if (ritualBall != null) tag.putUUID("RitualBall", ritualBall);
        tag.putLong("RitualEndsAt", ritual.endsAt());
        tag.putLongArray("SmokeSources", ritual.sources().stream().mapToLong(BlockPos::asLong).toArray());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ritualBall = tag.hasUUID("RitualBall") ? tag.getUUID("RitualBall") : null;
        ritual = tag.contains("RitualEndsAt") ? new SmokeRitual(tag.getLong("RitualEndsAt"),
                Arrays.stream(tag.getLongArray("SmokeSources")).mapToObj(BlockPos::of).toList(), smokeTarget()) : null;
        if (ritual == null && level != null && level.isClientSide()) removeClientRitual(level, worldPosition);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private record SmokeRitual(long endsAt, List<BlockPos> sources, Vec3 target) {}
}
