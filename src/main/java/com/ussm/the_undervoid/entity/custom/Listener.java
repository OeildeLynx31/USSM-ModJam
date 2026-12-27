package com.ussm.the_undervoid.entity.custom;

import com.ussm.the_undervoid.oppression.ListenerTunnel;
import com.ussm.the_undervoid.oppression.Oppression;
import com.ussm.the_undervoid.oppression.OppressionSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.block.AzaleaBlock;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;

public final class Listener extends Monster {
    private enum Phase { EMERGING, HUNTING, RETURNING, DESCENDING, HIDING }

    private static final EntityDataAccessor<Boolean> CHASING =
            SynchedEntityData.defineId(Listener.class, EntityDataSerializers.BOOLEAN);
    private Vec3 sound;
    private ListenerTunnel tunnel;
    private Phase phase = Phase.HUNTING;
    private BlockPos origin;
    private int blockedTicks;
    private int unseenTicks;
    private ListenerTunnel.Excavation excavation;
    private int exitTicks;
    private int listening;
    private boolean avoidShrubs;
    private double loudness;
    private int memory;
    private int distraction;
    private int recovery;
    private int lifetime = 1500;
    private int idle;
    private int repath;
    private int strike;
    private int hits;
    private int swingStart = -100;

    public Listener(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 8;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 36)
                .add(Attributes.ATTACK_DAMAGE, 6)
                .add(Attributes.MOVEMENT_SPEED, 0.30)
                .add(Attributes.FOLLOW_RANGE, 32)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.35);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level) {
            @Override
            protected PathFinder createPathFinder(int maxVisitedNodes) {
                nodeEvaluator = new ListenerNodes();
                nodeEvaluator.setCanPassDoors(true);
                return new PathFinder(nodeEvaluator, maxVisitedNodes);
            }
        };
    }

    private static final class ListenerNodes extends WalkNodeEvaluator {
        private boolean canClear;

        @Override
        public void prepare(PathNavigationRegion level, Mob mob) {
            super.prepare(level, mob);
            canClear = mob instanceof Listener listener && !listener.avoidShrubs && EventHooks.canEntityGrief(mob.level(), mob);
        }

        @Override
        public PathType getPathType(PathfindingContext context, int x, int y, int z) {
            if (canClear) return super.getPathType(context, x, y, z);
            BlockPos pos = new BlockPos(x, y, z);
            if (context.getBlockState(pos).getBlock() instanceof AzaleaBlock) return PathType.BLOCKED;
            PathType type = super.getPathType(context, x, y, z);
            if (type == PathType.OPEN && context.getBlockState(pos.below()).getBlock() instanceof AzaleaBlock) {
                return checkNeighbourBlocks(context, x, y, z, PathType.WALKABLE);
            }
            return type;
        }
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CHASING, false);
    }

    public boolean chasing() {
        return entityData.get(CHASING);
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event == EntityEvent.START_ATTACKING) swingStart = tickCount;
        else if (event == EntityEvent.STOP_ATTACKING) swingStart = -100;
        else super.handleEntityEvent(event);
    }

    public float strikeAge(float age) {
        return age - swingStart;
    }

    public void begin(Vec3 source) {
        origin = blockPosition();
        sound = source;
        memory = 170;
        if (tunnel == null) playSound(OppressionSounds.KNOCKS.get(), 1.15f, 0.91f);
        else level().playSound(null, tunnel.mouth(), OppressionSounds.KNOCKS.get(), SoundSource.HOSTILE, 1.3f, 0.91f);
    }

    public void emerge(Vec3 source, ListenerTunnel tunnel, ListenerTunnel.Excavation excavation) {
        this.tunnel = tunnel;
        phase = Phase.EMERGING;
        this.excavation = excavation;
        begin(source);
    }

    @Override
    public float maxUpStep() {
        return phase == Phase.EMERGING ? 1f : super.maxUpStep();
    }

    private boolean emerging(ServerLevel level) {
        Vec3 exit = Vec3.atBottomCenterOf(tunnel.mouth());
        if (excavation != null) {
            getLookControl().setLookAt(exit.x, exit.y, exit.z, 30, 25);
            if (!excavation.advance(level, this)) {
                startReturn();
                return true;
            }
            entityData.set(CHASING, !navigation.isDone());
            if (!excavation.complete()) return true;
            excavation = null;
            navigation.stop();
        }
        if (distanceToSqr(exit) < 0.65 || listening > 0) {
            navigation.stop();
            entityData.set(CHASING, false);
            if (sound != null) getLookControl().setLookAt(sound.x, sound.y + 1.5, sound.z, 12, 12);
            if (++listening == 1) playSound(OppressionSounds.RATTLE.get(), 0.65f, 0.75f);
            if (listening < 36) return true;
        }
        if (listening >= 36 || ++exitTicks > 125) {
            phase = Phase.HUNTING;
            navigation.stop();
            repath = 0;
            return false;
        }
        if (tickCount > 22) {
            entityData.set(CHASING, true);
            getLookControl().setLookAt(exit.x, exit.y + 1, exit.z, 30, 25);
            if (navigation.isDone() && tickCount % 4 == 0) navigation.moveTo(exit.x, exit.y, exit.z, 0, 1.19);
            clearShrub(level);
            if (tickCount % 9 == 0) playSound(OppressionSounds.STRIDE.get(), 0.72f, 0.84f);
        }
        return true;
    }

    private void clearShrub(ServerLevel level) {
        var path = navigation.getPath();
        if (avoidShrubs || path == null || path.isDone()) return;
        BlockPos pos = path.getNextNodePos();
        if (!(level.getBlockState(pos).getBlock() instanceof AzaleaBlock)
                || distanceToSqr(Vec3.atBottomCenterOf(pos)) > 2.25) return;
        if (CommonHooks.canEntityDestroy(level, pos, this) && level.destroyBlock(pos, false, this)) {
            level.broadcastEntityEvent(this, EntityEvent.START_ATTACKING);
        } else {
            avoidShrubs = true;
            navigation.stop();
            repath = 0;
        }
    }

    public void hear(Vec3 source, int strength) {
        if (returning()) return;
        double distance = distanceToSqr(source);
        double radius = Math.min(28, 8 + strength * 3);
        if (distance > radius * radius || distraction > 0 || recovery > 0) return;
        double score = strength / (1 + Math.sqrt(distance));
        if (score < loudness) return;
        if (memory <= 0 && tickCount > 50) playSound(OppressionSounds.RATTLE.get(), 0.85f, 1f);
        sound = source;
        memory = 95;
        loudness = score;
    }

    public void distract(Vec3 source) {
        if (returning() || distraction > 0 || recovery > 0) return;
        sound = source;
        distraction = 68;
        memory = 80;
        repath = 0;
        if (strike > 0) level().broadcastEntityEvent(this, EntityEvent.STOP_ATTACKING);
        strike = 0;
        navigation.stop();
        playSound(OppressionSounds.RATTLE.get(), 0.85f, 1.24f);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!super.hurt(source, amount)) return false;
        if (!returning() && source.getDirectEntity() instanceof ServerPlayer player && Oppression.eligible(player)) {
            distraction = 0;
            loudness = 0;
            hear(player.position(), 9);
        }
        return true;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return OppressionSounds.HISS.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return OppressionSounds.RATTLE.get();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        if (!Oppression.enabled(level)) {
            discard();
            return;
        }
        if (origin == null) origin = blockPosition();
        if (!returning() && (--lifetime <= 0 || idle > 320 || (tickCount % 20 == 0
                && level.players().stream().noneMatch(p -> Oppression.eligible(p) && distanceToSqr(p) < 1600)))) {
            startReturn();
        }
        if (returning()) {
            returnHome(level);
            return;
        }
        if (tickCount % 20 == 0) {
            for (Hedgehog hedgehog : level.getEntitiesOfClass(Hedgehog.class, getBoundingBox().inflate(13))) {
                hedgehog.hideFromListener();
            }
            for (BloomButterfly butterfly : level.getEntitiesOfClass(BloomButterfly.class, getBoundingBox().inflate(9))) {
                butterfly.fleeFrom(position());
            }
        }
        if (phase == Phase.EMERGING && emerging(level)) return;
        if (recovery > 0) recovery--;
        if (distraction > 0) distraction--;
        if (memory > 0) memory--;
        loudness *= 0.93;
        if (tickCount % 6 == 0 && distraction == 0) {
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(16),
                    item -> item.onGround() && item.tickCount < 40 && item.getOwner() instanceof ServerPlayer player && Oppression.eligible(player))) {
                distract(item.position());
                break;
            }
        }
        if (strike > 0 && --strike == 0) {
            for (ServerPlayer player : level.players()) {
                if (inReach(player)) {
                    if (doHurtTarget(player)) hits++;
                    break;
                }
            }
            recovery = 34;
            if (hits >= 2) lifetime = Math.min(lifetime, 12);
        }
        if (recovery == 0 && tickCount > 55 && distraction == 0 && strike == 0) {
            for (ServerPlayer player : level.players()) {
                if (inReach(player)) {
                    strike = 8;
                    getLookControl().setLookAt(player, 60f, 35f);
                    level.broadcastEntityEvent(this, EntityEvent.START_ATTACKING);
                    playSound(OppressionSounds.HISS.get(), 0.95f, 1.03f);
                    break;
                }
            }
        }

        boolean moving = memory > 0 && sound != null && recovery == 0 && tickCount > 48
                && strike == 0 && distanceToSqr(sound) > 0.85;
        entityData.set(CHASING, moving);
        if (sound != null) getLookControl().setLookAt(sound.x, sound.y + 1, sound.z, 24, 20);
        if (!moving) {
            navigation.stop();
            if (memory == 0) idle++;
            return;
        }

        idle = 0;
        if (--repath <= 0) {
            navigation.moveTo(sound.x, sound.y, sound.z, tickCount < 115 ? 0.82 : 1.26);
            repath = 12;
        }
        clearShrub(level);
        if (!navigation.isDone() && tickCount % 9 == 0) {
            playSound(OppressionSounds.STRIDE.get(), 0.70f, 0.78f + random.nextFloat() * 0.22f);
        }
    }

    private boolean inReach(ServerPlayer player) {
        return distanceToSqr(player) <= 3.6 && Oppression.eligible(player) && hasLineOfSight(player)
                && (distanceToSqr(player) < 1.1 || (memory > 0 && sound != null && player.distanceToSqr(sound) < 4));
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return distanceToClosestPlayer > 128 * 128;
    }

    private boolean returning() {
        return phase == Phase.RETURNING || phase == Phase.DESCENDING || phase == Phase.HIDING;
    }

    private void startReturn() {
        if (phase == Phase.HUNTING) Oppression.retreat(this);
        if (excavation != null) excavation.clearCracks((ServerLevel) level(), this);
        phase = phase == Phase.EMERGING ? Phase.DESCENDING : Phase.RETURNING;
        navigation.stop();
        repath = 0;
        sound = null;
        if (strike > 0) level().broadcastEntityEvent(this, EntityEvent.STOP_ATTACKING);
        strike = 0;
    }

    private void returnHome(ServerLevel level) {
        blockedTicks = navigation.isDone() ? blockedTicks + 1 : 0;
        if (phase == Phase.RETURNING && tunnel != null && closeTo(tunnel.mouth())) {
            phase = Phase.DESCENDING;
            navigation.stop();
            repath = 0;
        }

        boolean home = closeTo(origin);
        if (home && tunnel == null) phase = Phase.HIDING;
        if (home || phase == Phase.HIDING || blockedTicks > 500) {
            boolean seen = level.players().stream().anyMatch(p -> p.isAlive() && !p.isSpectator()
                    && (distanceToSqr(p) < 9 || p.hasLineOfSight(this)));
            unseenTicks = seen ? 0 : unseenTicks + 1;
            if (unseenTicks >= 15) {
                discard();
                return;
            }
        } else {
            unseenTicks = 0;
        }

        boolean sealed = phase == Phase.DESCENDING && tunnel != null && getY() >= tunnel.mouth().getY()
                && !level.isEmptyBlock(tunnel.mouth().relative(tunnel.inward()).below());
        if (sealed || home && tunnel != null) {
            navigation.stop();
            entityData.set(CHASING, false);
            return;
        }

        if (--repath <= 0 && navigation.isDone()) {
            repath = 16;
            if (phase == Phase.HIDING) {
                var player = level.getNearestPlayer(this, 48);
                if (player != null) {
                    Vec3 cover = LandRandomPos.getPosAway(this, 12, 4, player.position());
                    if (cover != null) navigation.moveTo(cover.x, cover.y, cover.z, 1.15);
                }
            } else {
                BlockPos goal = phase == Phase.RETURNING && tunnel != null ? tunnel.mouth() : origin;
                if (level.hasChunkAt(goal)) {
                    var path = navigation.createPath(goal, 0);
                    if (path != null && (phase != Phase.DESCENDING || path.canReach())) {
                        navigation.moveTo(path, 1.18);
                    }
                }
            }
        }
        clearShrub(level);
        entityData.set(CHASING, !navigation.isDone());
        if (!navigation.isDone() && tickCount % 9 == 0) playSound(OppressionSounds.STRIDE.get(), 0.65f, 0.85f);
    }

    private boolean closeTo(BlockPos pos) {
        return distanceToSqr(Vec3.atBottomCenterOf(pos)) < 0.65;
    }
}
