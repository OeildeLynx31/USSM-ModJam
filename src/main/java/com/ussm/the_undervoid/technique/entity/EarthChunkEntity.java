package com.ussm.the_undervoid.technique.entity;

import com.ussm.the_undervoid.entity.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.event.EventHooks;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class EarthChunkEntity extends Projectile implements Cuttable, Reflectable {
    private static final EntityDataAccessor<BlockState> BLOCK = SynchedEntityData.defineId(EarthChunkEntity.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(EarthChunkEntity.class, EntityDataSerializers.INT);
    // x y z + id du bloc a la suite (en demi blocs)
    private static final EntityDataAccessor<CompoundTag> PARTS = SynchedEntityData.defineId(EarthChunkEntity.class, EntityDataSerializers.COMPOUND_TAG);
    public static final int RISING = 0, FLYING = 1, FALLING = 2;
    private static final double RISE = 2.3;

    public record Part(float x, float y, float z, BlockState state) {
    }

    private List<Part> parts = List.of();
    private float size = 0.98f;
    private float weight = 1f;

    private double baseY;
    private double riseTo;
    private int life;
    private int airTicks;
    private double lerpX, lerpY, lerpZ;
    private int lerpSteps;
    public float spin, spinO, roll, rollO;
    private static final float SPLASH_DAMAGE = 6f;

    public EarthChunkEntity(EntityType<? extends EarthChunkEntity> type, Level level) {
        super(type, level);
    }

    public static EarthChunkEntity tearOut(ServerPlayer player, BlockPos pos, BlockState state, Map<BlockPos, BlockState> blocks) {
        EarthChunkEntity chunk = new EarthChunkEntity(ModEntities.EARTH_CHUNK.get(), player.level());
        chunk.setOwner(player);
        chunk.entityData.set(BLOCK, state);

        double cx = 0, cy = 0, cz = 0;
        int maxY = Integer.MIN_VALUE;
        for (BlockPos p : blocks.keySet()) {
            cx += p.getX() + 0.5;
            cy += p.getY() + 0.5;
            cz += p.getZ() + 0.5;
            maxY = Math.max(maxY, p.getY());
        }
        int n = Math.max(1, blocks.size());
        cx /= n;
        cy /= n;
        cz /= n;
        int[] data = new int[blocks.size() * 4];
        int i = 0;
        for (var entry : blocks.entrySet()) {
            BlockPos p = entry.getKey();
            data[i++] = (int) Math.round((p.getX() + 0.5 - cx) * 2);
            data[i++] = (int) Math.round((p.getY() + 0.5 - cy) * 2);
            data[i++] = (int) Math.round((p.getZ() + 0.5 - cz) * 2);
            data[i++] = Block.getId(entry.getValue());
        }
        CompoundTag tag = new CompoundTag();
        tag.putIntArray("p", data);
        float w = 0f;
        for (BlockState b : blocks.values()) w += blockWeight(b, player.level());
        chunk.weight = Math.max(0.35f, w);
        //UnderVoidMod.LOGGER.info("earth chunk {} blocs, poids {}", blocks.size(), chunk.weight);
        chunk.entityData.set(PARTS, tag);
        chunk.readParts();

        chunk.baseY = cy - chunk.size / 2;
        chunk.riseTo = maxY + 1 + 0.7; // au dessus du trou sinon il touche le sol en partant
        chunk.noPhysics = true;
        Vec3 look = player.getLookAngle();
        chunk.moveTo(cx, chunk.baseY, cz, (float) (Mth.atan2(look.x, look.z) * Mth.RAD_TO_DEG), 0f);
        player.level().addFreshEntity(chunk);
        return chunk;
    }

    private void readParts() {
        int[] data = entityData.get(PARTS).getIntArray("p");
        List<Part> list = new ArrayList<>();
        float extent = 0.5f;
        for (int i = 0; i + 3 < data.length; i += 4) {
            float x = data[i] / 2f, y = data[i + 1] / 2f, z = data[i + 2] / 2f;
            list.add(new Part(x, y, z, Block.stateById(data[i + 3])));
            extent = Math.max(extent, Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) + 0.5f);
        }
        parts = list.isEmpty() ? List.of(new Part(0, 0, 0, getBlockState())) : List.copyOf(list);
        size = Math.min(3.5f, extent * 2 - 0.02f);
        refreshDimensions();
    }

    public List<Part> getBlocks() {
        return parts;
    }

    public float getSize() {
        return size;
    }
    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.scalable(size, size);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (PARTS.equals(key)) readParts();
    }

    private static float blockWeight(BlockState state, Level level) {
        float hardness = state.getDestroySpeed(level, BlockPos.ZERO);
        return Mth.clamp(hardness / 1.5f, 0.35f, 3f);
    }

    // en gros plus c'est lourd plus ca fait mal
    // TODO a equilibrer, en obsi ca os presque
    private float damage() {
        return Math.min(40f, 6f + 2.2f * weight);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(BLOCK, Blocks.DIRT.defaultBlockState());
        builder.define(STATE, RISING);
        builder.define(PARTS, new CompoundTag());
    }

    public BlockState getBlockState() {
        return entityData.get(BLOCK);
    }

    public int getState() {
        return entityData.get(STATE);
    }

    public boolean isRising() {
        return getState() == RISING;
    }

    public void launch(Vec3 dir, double speed) {
        // si il touche encore un bloc on le remonte un peu, sinon il pete direct
        for (int i = 0; i < 12 && !level().noCollision(this, getBoundingBox().deflate(0.05)); i++) {
            setPos(getX(), getY() + 0.25, getZ());
        }
        entityData.set(STATE, FLYING);
        noPhysics = false;
        airTicks = 0;
        setDeltaMovement(dir.normalize().scale(speed));
        hasImpulse = true;
    }

    // Le joueur a pas eu le temps de taper, sa retombe
    public void drop() {
        if (!isRising()) return;
        entityData.set(STATE, FALLING);
        noPhysics = false;
        setDeltaMovement(0, 0.05, 0);
        hasImpulse = true;
    }

    @Override
    public void cut(ServerPlayer by) {
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1f, 0.7f);
        shatter();
    }

    @Override
    public void reflect(ServerPlayer by, Vec3 direction) {
        double speed = Math.max(1.2, getDeltaMovement().length()) * 1.1;
        setOwner(by);
        launch(direction, speed);
    }

    @Override
    public void tick() {
        super.tick();
        life++;
        if(level().isClientSide()) {
            clientTick();
            return;
        }

        int state = getState();
        if (state == RISING) {
            // monte vite puis flotte un peu
            double up = life >= 5 ? 1.0 : 1.0 - Math.pow(1.0 - life / 5.0, 3);
            double bob = life > 5 ? 0.05 * Math.sin((life - 5) * 0.5) : 0;
            setPos(getX(), baseY + up * Math.max(RISE, riseTo - baseY) + bob, getZ());
            if (life > 40) drop();
            return;
        }

        Vec3 motion = getDeltaMovement();
        if (state == FLYING) {
            LivingEntity target = findTarget(motion);
            if (target != null) {
                if (!EventHooks.onProjectileImpact(this, new EntityHitResult(target))) {
                    hit(target);
                    return;
                }
                if (isRemoved()) return;
                motion = getDeltaMovement();
            }
        }

        move(MoverType.SELF, motion);
        if (horizontalCollision || verticalCollision) {
            shatter();
            return;
        }
        setDeltaMovement(physics(motion));
        if (state == FLYING) setYRot((float) (Mth.atan2(motion.x, motion.z) * Mth.RAD_TO_DEG));
        if (++airTicks > (state == FLYING ? 60 : 200)) shatter();
    }

    private Vec3 physics(Vec3 motion) {
        return getState() == FLYING ? motion.scale(0.99).add(0, -0.012, 0) : motion.scale(0.98).add(0, -0.06, 0);
    }
    private void clientTick() {
        int state = getState();
        spinO = spin;
        rollO = roll;
        spin += state == RISING ? (life < 6 ? 14f : 4f) : state == FLYING ? 32f : 9f;
        if (state != FLYING) roll += life < 6 ? 6f : 2f;

        if(state == RISING) {
            if(lerpSteps > 0) {
                setPos(getX() + (lerpX - getX()) / lerpSteps, getY() + (lerpY - getY()) / lerpSteps, getZ() + (lerpZ - getZ()) / lerpSteps);
                lerpSteps--;
            }
        } else {
            // le client fait le vol lui meme sinon ca saccade grave
            lerpSteps = 0;
            Vec3 motion = getDeltaMovement();
            move(MoverType.SELF, motion);
            setDeltaMovement(physics(motion));
            if (state == FLYING) setYRot((float) (Mth.atan2(motion.x, motion.z) * Mth.RAD_TO_DEG));
        }

        if (state == FLYING && random.nextInt(2) == 0) {
            Part p = parts.get(random.nextInt(parts.size()));
            level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, p.state()),
                    getX() + p.x() + (random.nextDouble() - 0.5) * 0.6, getY() + size / 2 + p.y() + (random.nextDouble() - 0.5) * 0.6, getZ() + p.z() + (random.nextDouble() - 0.5) * 0.6, 0, 0, 0);
        }
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        if (!isRising() && position().distanceToSqr(x, y, z) < 4.0) return;
        lerpX = x; lerpY = y; lerpZ = z;
        lerpSteps = isRising() ? 2 : 0;
        if (lerpSteps == 0) setPos(x, y, z);
        if (isRising()) setYRot(yRot);
    }

    private LivingEntity findTarget(Vec3 motion) {
        AABB box = getBoundingBox().expandTowards(motion).inflate(0.2);
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (LivingEntity entity : level().getEntitiesOfClass(LivingEntity.class, box, this::canHurt)) {
            double dist = entity.distanceToSqr(this);
            if (dist < bestDist) {
                bestDist = dist;
                best = entity;
            }
        }
        return best;
    }

    private boolean canHurt(LivingEntity e) {
        Entity owner = getOwner();
        if (e == owner || !e.isAlive() || e.isSpectator() || !e.isPickable()) return false;
        if (owner instanceof Player player) {
            if (e instanceof Player other && !player.canHarmPlayer(other)) return false;
            if (e instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID())) return false;
        }
        return true;
    }

    private void hit(LivingEntity target) {
        Entity owner = getOwner();
        DamageSource source = damageSources().thrown(this, owner);
        Vec3 dir = getDeltaMovement().normalize();
        if (target.hurt(source, damage())) {
            target.knockback(Math.min(3.0, 1.0 + 0.1 * weight), -dir.x, -dir.z);
            target.hurtMarked = true;
        }
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1.2 + 0.1 * parts.size()), e -> e != target && canHurt(e))) {
            e.hurt(source, Math.min(14f, SPLASH_DAMAGE * 0.5f + 0.5f * weight));
        }
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.2f, 0.6f);
        shatter();
    }

    private void shatter() {
        if (level() instanceof ServerLevel level) {
            BlockState state = getBlockState();
            Vec3 center = getBoundingBox().getCenter();
            int count = Math.max(3, 80 / Math.max(1, parts.size()));
            for (Part p : parts) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, p.state()), center.x + p.x(), center.y + p.y(), center.z + p.z(), count, 0.3, 0.3, 0.3, 0.15);
            }
            level.sendParticles(ParticleTypes.POOF, center.x, center.y, center.z, 3 + parts.size() / 3, 0.4 * size, 0.4 * size, 0.4 * size, 0.02);
            SoundType sound = state.getSoundType(level, blockPosition(), this);
            level.playSound(null, center.x, center.y, center.z, sound.getBreakSound(), SoundSource.BLOCKS, 1.4f, sound.getPitch() * 0.7f);
        }
        discard();
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected MovementEmission getMovementEmission() {
        return MovementEmission.NONE;
    }
}
