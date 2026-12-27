package com.ussm.the_undervoid.oppression;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.ussm.the_undervoid.attachment.ModAttachments;
import com.ussm.the_undervoid.block.ModBlocks;
import com.ussm.the_undervoid.entity.custom.Listener;
import com.ussm.the_undervoid.worldgen.dimension.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;

import java.util.ArrayList;
import java.util.List;

public record ListenerTunnel(BlockPos mouth, Direction inward, boolean extended) {
    public static final Codec<ListenerTunnel> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("mouth").forGetter(ListenerTunnel::mouth),
            Direction.CODEC.fieldOf("inward").forGetter(ListenerTunnel::inward),
            Codec.BOOL.optionalFieldOf("extended", false).forGetter(ListenerTunnel::extended)
    ).apply(instance, ListenerTunnel::new));

    public ListenerTunnel(BlockPos mouth, Direction inward) {
        this(mouth, inward, true);
    }

    private int length() {
        return extended ? 10 : 7;
    }

    private int depth() {
        return extended ? 6 : 4;
    }

    private static boolean ground(BlockState state) {
        return state.is(ModBlocks.DARK_DEEPSLATE.get()) || state.is(ModBlocks.VOID_STONE.get())
                || state.is(ModBlocks.DIRTY_VOID_STONE.get()) || state.is(ModBlocks.DARK_DIRT.get())
                || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.STONE);
    }

    static void markGround(ServerPlayer player, BlockPos pos, BlockState state, boolean placed) {
        if (!player.level().dimension().equals(ModDimensions.UNDERVOID_DIM_LEVEL_KEY) || !ground(state)) return;
        var chunk = player.serverLevel().getChunkAt(pos);
        if (!placed && !chunk.hasData(ModAttachments.PLACED_GROUND)) return;
        var positions = chunk.getData(ModAttachments.PLACED_GROUND);
        if (placed) positions.add(pos.immutable());
        else positions.remove(pos);
        chunk.setUnsaved(true);
    }

    static List<ListenerTunnel> nearby(ServerPlayer player) {
        var chunks = player.serverLevel().getChunkSource();
        var center = player.chunkPosition();
        List<ListenerTunnel> tunnels = new ArrayList<>();
        for (int x = center.x - 2; x <= center.x + 2; x++) {
            for (int z = center.z - 2; z <= center.z + 2; z++) {
                var chunk = chunks.getChunkNow(x, z);
                if (chunk != null && chunk.hasData(ModAttachments.LISTENER_TUNNEL)) {
                    tunnels.add(chunk.getData(ModAttachments.LISTENER_TUNNEL));
                }
            }
        }
        return tunnels;
    }

    static boolean spaced(BlockPos pos, List<ListenerTunnel> nearby) {
        for (ListenerTunnel tunnel : nearby) {
            if (tunnel.mouth.distSqr(pos) < 18 * 18) return false;
        }
        return true;
    }

    private static boolean natural(ServerLevel level, BlockPos pos) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk != null && ground(chunk.getBlockState(pos))
                && (!chunk.hasData(ModAttachments.PLACED_GROUND) || !chunk.getData(ModAttachments.PLACED_GROUND).contains(pos));
    }

    private static boolean clear(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.isAir() || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.MOSS_CARPET);
    }

    BlockPos start() {
        return floor(length());
    }

    private BlockPos floor(int i) {
        return mouth.relative(inward, i).below(Math.min(i, depth()));
    }

    private int height(int i) {
        return i <= depth() ? 3 : 2;
    }

    private List<BlockPos> passage() {
        List<BlockPos> cells = new ArrayList<>();
        for (int i = length(); i >= 1; i--) {
            BlockPos floor = floor(i);
            int height = height(i);
            for (int y = 0; y < height && floor.getY() + y < mouth.getY(); y++) cells.add(floor.above(y));
        }
        return cells;
    }

    private boolean safe(ServerLevel level, boolean digging) {
        if (!inward.getAxis().isHorizontal() || start().getY() <= level.getMinBuildHeight()) return false;
        if (digging && (level.getChunkAt(mouth).hasData(ModAttachments.LISTENER_TUNNEL) || !natural(level, mouth.below()))) return false;
        for (int i = 1; i <= length(); i++) {
            BlockPos top = mouth.relative(inward, i);
            BlockPos feet = floor(i);
            if (!level.isPositionEntityTicking(feet) || !level.getWorldBorder().isWithinBounds(feet)
                    || !level.hasChunkAt(feet) || !natural(level, feet.below())) return false;
            if (i <= 3 && !clear(level, top)) return false;
            if (i == 1 && !clear(level, top.above())) return false;
            if (digging) {
                for (BlockPos roof = feet.above(height(i)); roof.getY() < top.getY(); roof = roof.above()) {
                    if (!natural(level, roof)) return false;
                }
            }
            for (ServerPlayer other : level.players()) {
                if (!other.isSpectator() && other.distanceToSqr(Vec3.atCenterOf(feet)) < 36) return false;
            }
        }
        return true;
    }

    boolean fits(ServerLevel level) {
        if (!safe(level, true)) return false;
        Direction side = inward.getClockWise();
        for (BlockPos cell : passage()) {
            if (!natural(level, cell) || !natural(level, cell.relative(side)) || !natural(level, cell.relative(side.getOpposite()))) return false;
        }
        return natural(level, start().relative(inward)) && natural(level, start().above().relative(inward));
    }

    public final class Excavation {
        private final List<BlockPos> cells;
        private int index = 2;
        private int column = length() - 1;
        private int nextBreak = 10;
        private BlockPos cracking;

        public void clearCracks(ServerLevel level, Listener listener) {
            if (cracking != null) level.destroyBlockProgress(listener.getId(), cracking, -1);
            cracking = null;
        }

        private Excavation(List<BlockPos> cells) {
            this.cells = cells;
        }

        public boolean complete() {
            return index == cells.size();
        }

        public boolean advance(ServerLevel level, Listener listener) {
            BlockPos pos = cells.get(index);
            if (listener.tickCount < nextBreak) {
                if (pos.getY() == mouth.getY() - 1 && natural(level, pos)) {
                    cracking = pos;
                    level.destroyBlockProgress(listener.getId(), pos, Math.max(0, 10 - (nextBreak - listener.tickCount) * 2));
                    if (listener.tickCount == nextBreak - 3) {
                        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(pos)),
                                pos.getX()+0.5, pos.getY()+1.05, pos.getZ()+0.5, 12, 0.3, 0.1, 0.3, 0.08);
                    }
                }
                return true;
            }
            clearCracks(level, listener);
            if (!level.isPositionEntityTicking(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.hasChunkAt(mouth) || level.getChunkAt(mouth).hasData(ModAttachments.LISTENER_TUNNEL)) return false;
            BlockPos feet = floor(column);
            if (listener.distanceToSqr(Vec3.atBottomCenterOf(feet)) > 5) {
                if (listener.tickCount - nextBreak > 40) return false;
                if (listener.getNavigation().isDone()) walkTo(listener, floor(column + 1));
                return true;
            }
            var state = level.getBlockState(pos);
            if (!state.isAir()) {
                if (!natural(level, pos) || !natural(level, feet.below()) || !CommonHooks.canEntityDestroy(level, pos, listener)) return false;
                for (Direction side : Direction.values()) {
                    BlockPos adjacent = pos.relative(side);
                    if (!level.hasChunkAt(adjacent) || !level.getFluidState(adjacent).isEmpty()) return false;
                }
                var sound = state.getSoundType(level, pos, listener);
                if (!level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS)) return false;
                level.broadcastEntityEvent(listener, EntityEvent.START_ATTACKING);
                level.playSound(null, pos, sound.getBreakSound(), SoundSource.HOSTILE, 2.25f, 0.76f + listener.getRandom().nextFloat() * 0.23f);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5,
                        pos.getY() + 0.5, pos.getZ() + 0.5, 14, 0.27, 0.27, 0.27, 0.09);
            }
            index++;
            nextBreak = listener.tickCount + 4 + listener.getRandom().nextInt(3);
            if (complete()) {
                var chunk = level.getChunkAt(mouth);
                chunk.setData(ModAttachments.LISTENER_TUNNEL, ListenerTunnel.this);
                chunk.setUnsaved(true);
            } else if (cells.get(index).equals(floor(column - 1))) {
                walkTo(listener, feet);
                column--;
            }
            return true;
        }

        private void walkTo(Listener listener, BlockPos pos) {
            listener.getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 1.05);
        }
    }

    boolean spawn(ServerPlayer player, Listener listener, boolean digging) {
        ServerLevel level = player.serverLevel();
        var cells = passage();
        if (digging) {
            if (!fits(level)) return false;
            for (BlockPos cell : cells) {
                if (!CommonHooks.canEntityDestroy(level, cell, listener)) return false;
            }
        } else {
            if (!safe(level, false)) return false;
            for (BlockPos cell : cells) {
                if (!level.isEmptyBlock(cell)) return false;
            }
        }
        List<BlockState> removed = new ArrayList<>();
        boolean spawned = false;
        try {
            if (digging) {
                for (BlockPos cell : cells.subList(0, 2)) {
                    var state = level.getBlockState(cell);
                    if (!natural(level, cell) || !level.setBlock(cell, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS)) return false;
                    removed.add(state);
                }
            }
            listener.moveTo(Vec3.atBottomCenterOf(start()), inward.getOpposite().toYRot(), 0);
            listener.setOnGround(true);
            if (!level.noCollision(listener) || level.containsAnyLiquid(listener.getBoundingBox())) return false;
            if (!digging) {
                var path = listener.getNavigation().createPath(mouth, 0);
                if (path == null || !path.canReach()) return false;
            }
            if (!level.addFreshEntity(listener)) return false;
            spawned = true;
            listener.emerge(player.position(), this, digging ? new Excavation(cells) : null);
            return true;
        } finally {
            if (!spawned) {
                for (int i = removed.size() - 1; i >= 0; i--) {
                    level.setBlock(cells.get(i), removed.get(i), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                }
            }
        }
    }
}
