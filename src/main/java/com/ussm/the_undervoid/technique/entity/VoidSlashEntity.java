package com.ussm.the_undervoid.technique.entity;

import com.ussm.the_undervoid.item.custom.KatanaItem;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;

public class VoidSlashEntity extends Entity implements Reflectable, Cuttable {
    public static final float SPEED = 1.2f;
    public static final int LIFE = 10;
    public static final int FADE = 6;
    private static final float DAMAGE = 15.0f;
    private static final double HALF_WIDTH = 1.8;

    private static final EntityDataAccessor<Vector3f> DIR = SynchedEntityData.defineId(VoidSlashEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> ORIGIN = SynchedEntityData.defineId(VoidSlashEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Boolean> STOPPED = SynchedEntityData.defineId(VoidSlashEntity.class, EntityDataSerializers.BOOLEAN);

    private ServerPlayer owner;
    private ItemStack katana = ItemStack.EMPTY;
    private final Set<Integer> alreadyHit = new HashSet<>();
    private int life;
    private int stoppedTicks;
    private boolean clientWall;

    public VoidSlashEntity(EntityType<? extends VoidSlashEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public void launch(ServerPlayer player, Vec3 pos, Vec3 dir) {
        owner = player;
        katana = player.getMainHandItem().copy();
        setPos(pos);
        setRot((float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG), (float) (-Math.asin(Mth.clamp(dir.y, -1, 1)) * Mth.RAD_TO_DEG));
        entityData.set(DIR, dir.normalize().toVector3f());
        entityData.set(ORIGIN, pos.toVector3f());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DIR, new Vector3f());
        builder.define(ORIGIN, new Vector3f());
        builder.define(STOPPED, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ORIGIN.equals(key)) {
            Vector3f o = entityData.get(ORIGIN);
            setPos(o.x, o.y, o.z);
        } else if (DIR.equals(key)) {
            life = 0;
        }
    }

    public Vec3 dir() {
        return new Vec3(entityData.get(DIR));
    }

    public boolean isStopped() {
        return clientWall || entityData.get(STOPPED);
    }

    public float age(float partialTick) {
        return life + partialTick;
    }
    public float alpha(float partialTick) {
        if (isStopped()) {
            return 1f - Mth.clamp((stoppedTicks + partialTick) / FADE, 0f, 1f);
        }
        return Mth.clamp((LIFE - life - partialTick) / 3f, 0f, 1f);
    }

    public static Vec3 side(Vec3 dir) {
        Vec3 side = dir.cross(new Vec3(0, 1, 0));
        return side.lengthSqr() < 0.0001 ? new Vec3(1, 0, 0) : side.normalize();
    }

    @Override
    public void tick() {
        super.tick();
        if (isStopped()) {
            stoppedTicks++;
            if (!level().isClientSide() && stoppedTicks >= FADE) discard();
            return;
        }

        Vec3 dir = dir();
        if (dir.lengthSqr() < 1e-4) return;
        life++;
        Vec3 from = position();
        Vec3 to = from.add(dir.scale(SPEED));
        BlockHitResult block = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        boolean wall = block.getType() != HitResult.Type.MISS;
        if (wall) to = block.getLocation().subtract(dir.scale(0.15));

        // cote client il s'arrete direct au mur, si on attend le serveur il rentre dedans
        if (level().isClientSide()) {
            setPos(to);
            if (wall) clientWall = true;
            else if (life < LIFE) trail(dir);
            return;
        }

        hurtAlong(from, to, dir);
        setPos(to);
        if (wall) {
            entityData.set(ORIGIN, to.toVector3f());
            entityData.set(STOPPED, true);
            ServerLevel serverLevel = (ServerLevel) level();
            serverLevel.sendParticles(ParticleTypes.END_ROD, to.x, to.y, to.z, 6, 0.3, 0.15, 0.3, 0.04);
            // TODO trouver un vrai son d'impact celui la est un peu nul
            serverLevel.playSound(null, to.x, to.y, to.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.9f, 1.4f);
        } else if (life >= LIFE) {
            discard();
        }
    }

    private void trail(Vec3 dir) {
        Vec3 side = side(dir).scale(life % 2 == 0 ? 1.6 : -1.6);
        Vec3 p = position().add(side).add(dir.scale(-0.9));
        level().addParticle(ParticleTypes.END_ROD, p.x, p.y, p.z, -dir.x * 0.05, 0.01, -dir.z * 0.05);
    }

    private void hurtAlong(Vec3 from, Vec3 to, Vec3 dir) {
        if (owner == null || owner.isRemoved() || owner.level() != level()) return;
        ServerLevel level = (ServerLevel) level();
        Vec3 side = side(dir);
        Vec3 up = side.cross(dir);
        double length = from.distanceTo(to);

        AABB area = new AABB(from, to).inflate(HALF_WIDTH + 0.5);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area, this::canHit)) {
            if (alreadyHit.contains(target.getId())) continue;
            Vec3 center = target.getBoundingBox().getCenter();
            Vec3 rel = center.subtract(from);
            double along = rel.dot(dir);
            double halfW = target.getBbWidth() / 2, halfH = target.getBbHeight() / 2;
            if (along < -0.8 - halfW || along > length + 0.8 + halfW) continue;
            if (Math.abs(rel.dot(side)) > HALF_WIDTH + halfW || Math.abs(rel.dot(up)) > 0.6 + halfH) continue;

            // pas a travers les murs
            Vec3 near = from.add(dir.scale(Mth.clamp(along, 0, length)));
            if (level.clip(new ClipContext(near, center, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) {
                continue;
            }

            alreadyHit.add(target.getId());
            DamageSource source = owner.damageSources().playerAttack(owner);
            float amount = katana.isEmpty() ? DAMAGE : EnchantmentHelper.modifyDamage(level, katana, target, source, DAMAGE);
            if (target.hurt(source, amount)) {
                if (!katana.isEmpty()) EnchantmentHelper.doPostAttackEffectsWithItemSource(level, target, source, katana);
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, center.x, center.y, center.z, 1, 0, 0, 0, 0);
                level.sendParticles(ParticleTypes.ENCHANTED_HIT, center.x, center.y, center.z, 5, 0.25, 0.3, 0.25, 0.15);
                level.playSound(null, center.x, center.y, center.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 0.8f, 1.3f);
            }
        }
    }

    private boolean canHit(LivingEntity e) {
        if (e == owner || !e.isAlive() || e.isSpectator() || !e.isPickable()) return false;
        if (e instanceof Player other) return owner.canHarmPlayer(other);
        if (e instanceof OwnableEntity pet && owner.equals(pet.getOwner())) return false;
        return true;
    }

    // renvoyé par le moulinet d'un autre joueur, du coup il est a lui maintenant
    @Override
    public void reflect(ServerPlayer by, Vec3 direction) {
        if (isRemoved() || isStopped() || direction.lengthSqr() < 1e-6) return;
        owner = by;
        if (KatanaItem.isKatana(by.getMainHandItem())) katana = by.getMainHandItem().copy();
        alreadyHit.clear();
        life = 0;
        entityData.set(DIR, direction.normalize().toVector3f());
        entityData.set(ORIGIN, position().toVector3f());

        ServerLevel level = (ServerLevel) level();
        level.sendParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 5, 0.2, 0.2, 0.2, 0.06);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2f, 1.6f);
    }

    @Override
    public void cut(ServerPlayer by) {
        if (isRemoved() || by == owner) return; // on se coupe pas soi meme
        ServerLevel level = (ServerLevel) level();
        level.sendParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 10, 0.7, 0.15, 0.7, 0.05);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.7f, 1.7f);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.0f, 1.1f);
        discard();
    }

    // rien ici, la position on l'a deja avec ORIGIN et sinon ca saccade
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(2.5);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public boolean displayFireAnimation() {
        return false;
    }

    @Override
    public boolean canChangeDimensions(Level oldLevel, Level newLevel) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
