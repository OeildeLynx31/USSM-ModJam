package com.ussm.the_undervoid.technique.custom;

import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.item.custom.KatanaItem;
import com.ussm.the_undervoid.technique.Technique;
import com.ussm.the_undervoid.technique.TechniqueEvents;
import com.ussm.the_undervoid.technique.Techniques;
import com.ussm.the_undervoid.technique.entity.Reflectable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// le moulinet, genre un ventilo devant le joueur qui renvoit tout
@EventBusSubscriber(modid = UnderVoidMod.MODID)
public class BladeFan extends Technique {
    private static final double RANGE = 3.2;
    private static final double FRONT = 75;
    private final Map<UUID, Long> lastClang = new HashMap<>(); // sinon une rafale ca spam 20 sons d'un coup

    public BladeFan() {
        super("blade_fan", 200, 40);
    }

    @Override
    public void use(ServerPlayer player) {
        BladeStorm.slow(player, -0.6);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 0.5f, 1.6f);
        fx(player, 0);
    }

    @Override
    public void tick(ServerPlayer player, int age) {
        if (!KatanaItem.isKatana(player.getMainHandItem())) {
            TechniqueEvents.stop(player, true);
            return;
        }
        if (age % 3 == 0) {
            player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS,
                    0.3f, 1.6f + player.getRandom().nextFloat() * 0.3f);
        }

        Vec3 eye = player.getEyePosition();
        for (Entity e : player.level().getEntities(player, player.getBoundingBox().inflate(RANGE + 1), e -> canReflect(player, e))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            // il faut qu'il soit devant et qu'il vienne vers nous
            if (to.length() > RANGE || !BladeStorm.inFront(player, e.getBoundingBox().getCenter(), FRONT)) continue;
            if (e.getDeltaMovement().dot(to) >= 0) continue;
            reflect(player, e);
        }
    }

    @Override
    public void stop(ServerPlayer player, boolean interrupted) {
        BladeStorm.slow(player, 0);
        lastClang.remove(player.getUUID());
        if (!player.hasDisconnected()) fx(player, 1);
    }

    private static boolean canReflect(ServerPlayer player, Entity e) {
        if (!e.isAlive() || e.getDeltaMovement().lengthSqr() < 0.01) return false;
        if (e instanceof TraceableEntity t && t.getOwner() == player) return false;
        if (e instanceof Reflectable) return true;
        return BladeStorm.isVanillaProjectile(e) && BladeStorm.isMoving(e);
    }

    private void reflect(ServerPlayer player, Entity e) {
        Vec3 motion = e.getDeltaMovement();
        if (e instanceof Reflectable reflectable) {
            reflectable.reflect(player, motion.scale(-1).normalize());
        } else if (e instanceof ShulkerBullet) {
            // celle la elle revient toute seule sur sa cible donc on la casse
            e.discard();
        } else if (e instanceof Projectile projectile) {
            projectile.deflect((p, by, random) -> {
                p.setDeltaMovement(motion.scale(-1.1)); // un peu plus vite qu'a l'aller
                p.setYRot(p.getYRot() + 180f);
                p.yRotO += 180f;
                p.setXRot(-p.getXRot());
                p.xRotO = -p.xRotO;
                p.hasImpulse = true;
            }, player, player, true);
        }
        clang(player, e.getBoundingBox().getCenter(), true);
    }

    private void clang(ServerPlayer player, Vec3 at, boolean projectile) {
        ServerLevel level = player.serverLevel();
        Vec3 spark = at.lerp(player.getEyePosition(), projectile ? 0.4 : 0.6);
        level.sendParticles(ParticleTypes.CRIT, spark.x, spark.y, spark.z, 5, 0.15, 0.15, 0.15, 0.35);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, spark.x, spark.y, spark.z, 3, 0.1, 0.1, 0.1, 0.2);
        long now = level.getGameTime();
        Long last = lastClang.get(player.getUUID());
        if (last != null && now - last < 3) return;
        lastClang.put(player.getUUID(), now);
        level.playSound(null, spark.x, spark.y, spark.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.35f, 1.9f);
        level.playSound(null, spark.x, spark.y, spark.z, SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.8f, 1.3f);
        fx(player, 2);
    }

    private static BladeFan get() {
        return (BladeFan) Techniques.BLADE_FAN;
    }

    // Projectiles
    @SubscribeEvent
    public static void onImpact(ProjectileImpactEvent event) {
        Projectile projectile = event.getProjectile();
        if (projectile.level().isClientSide() || !(event.getRayTraceResult() instanceof EntityHitResult hit)) return;
        if (!(hit.getEntity() instanceof ServerPlayer player) || !TechniqueEvents.isActive(player, Techniques.BLADE_FAN)) return;
        if (projectile.getOwner() == player || !(projectile instanceof Reflectable || BladeStorm.isVanillaProjectile(projectile))) return;
        if (!BladeStorm.inFront(player, projectile.position().subtract(projectile.getDeltaMovement()), FRONT)) return;
        get().reflect(player, projectile);
        event.setCanceled(true);
    }

    // Les coups de devant tapent dans la lame
    @SubscribeEvent
    public static void onHurt(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !TechniqueEvents.isActive(player, Techniques.BLADE_FAN)) return;
        DamageSource source = event.getSource();
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypeTags.IS_EXPLOSION)) return;
        Entity direct = source.getDirectEntity();
        if (direct == null || direct == player) return;

        if (direct instanceof Projectile projectile) {
            if (!BladeStorm.inFront(player, projectile.position().subtract(projectile.getDeltaMovement()), FRONT)) return;
            event.setCanceled(true);
            if (projectile instanceof Reflectable && projectile.getOwner() != player) get().reflect(player, projectile);
            else get().clang(player, projectile.getBoundingBox().getCenter(), true);
            return;
        }
        if (direct != source.getEntity() || !(direct instanceof LivingEntity attacker)) return;
        Vec3 to = attacker.position().subtract(player.position());
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (to.horizontalDistanceSqr() > 0.01 && flat.lengthSqr() > 1.0E-4
                && new Vec3(to.x, 0, to.z).normalize().dot(flat.normalize()) < Math.cos(Math.toRadians(80))) return;

        event.setCanceled(true);
        attacker.knockback(0.5, player.getX() - attacker.getX(), player.getZ() - attacker.getZ());
        if (attacker instanceof Player) attacker.hurtMarked = true;
        get().clang(player, attacker.getBoundingBox().getCenter(), false);
    }
}
