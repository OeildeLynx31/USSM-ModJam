package com.ussm.the_undervoid.technique.custom;

import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.item.custom.KatanaItem;
import com.ussm.the_undervoid.technique.Technique;
import com.ussm.the_undervoid.technique.TechniqueEvents;
import com.ussm.the_undervoid.technique.Techniques;
import com.ussm.the_undervoid.technique.entity.Cuttable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

@EventBusSubscriber(modid = UnderVoidMod.MODID)
public class BladeStorm extends Technique {
    private static final ResourceLocation SLOW = ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "technique_slow");
    private static final double RANGE = 3.5;
    private static final float HIT_DAMAGE = 3f;
    private static final float FINAL_DAMAGE = 12f;
    private static final int FINAL = 26;
    private static final double CUT_ANGLE = 75; // un peu plus large que les coups

    public BladeStorm() {
        super("blade_storm", 160, 30);
    }

    @Override
    public void use(ServerPlayer player) {
        slow(player, -0.7);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.9f, 0.7f);
        fx(player, 0);
    }

    @Override
    public void tick(ServerPlayer player, int age) {
        if (!KatanaItem.isKatana(player.getMainHandItem())) {
            TechniqueEvents.stop(player, true);
            return;
        }
        cutProjectiles(player);
        if (age < FINAL && age % 2 == 0) slash(player);
        else if (age == FINAL) finalSlash(player);
    }

    @Override
    public void stop(ServerPlayer player, boolean interrupted) {
        slow(player, 0);
        if (interrupted && !player.hasDisconnected()) fx(player, 3);
    }

    private void slash(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        player.swing(InteractionHand.MAIN_HAND, true);
        fx(player, 1);
        level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS,
                0.45f, 1.3f + player.getRandom().nextFloat() * 0.6f);

        boolean touched = false;
        DamageSource source = player.damageSources().playerAttack(player);
        for (LivingEntity target : inCone(player, RANGE, 60)) {
            if (!canHit(player, target) || !player.hasLineOfSight(target)) continue;
            Vec3 motion = target.getDeltaMovement();
            // sinon les coups d'apres comptent pas
            target.invulnerableTime = 0;
            if (!target.hurt(source, HIT_DAMAGE)) continue;
            // pas de recul, il reste coincé dans la tempete
            target.setDeltaMovement(motion.x * 0.2, Math.min(motion.y, 0.1), motion.z * 0.2);
            target.hurtMarked = true;
            Vec3 center = target.getBoundingBox().getCenter();
            level.sendParticles(ParticleTypes.CRIT, center.x, center.y, center.z, 2, 0.25, 0.3, 0.25, 0.15);
            touched = true;
        }
        if (touched) {
            level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS,
                    0.35f, 1.5f + player.getRandom().nextFloat() * 0.4f);
        }
    }

    // Coup final, celui la il repousse
    private void finalSlash(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        player.swing(InteractionHand.MAIN_HAND, true);
        fx(player, 2);
        level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.1f, 0.6f);
        level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.8f, 1.4f);

        ItemStack katana = player.getMainHandItem();
        DamageSource source = player.damageSources().playerAttack(player);
        Vec3 look = player.getLookAngle();
        for (LivingEntity target : inCone(player, RANGE + 0.5, 80)) {
            if (!canHit(player, target) || !player.hasLineOfSight(target)) continue;
            target.invulnerableTime = 0;
            float amount = EnchantmentHelper.modifyDamage(level, katana, target, source, FINAL_DAMAGE);
            if (target.hurt(source, amount)) {
                EnchantmentHelper.doPostAttackEffectsWithItemSource(level, target, source, katana);
                target.knockback(0.9, -look.x, -look.z);
                target.hurtMarked = true;
            }
        }
    }

    private void cutProjectiles(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double cos = Math.cos(Math.toRadians(CUT_ANGLE));
        for (Entity e : player.level().getEntities(player, player.getBoundingBox().inflate(RANGE + 0.5), e -> canCut(player, e))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double dist = to.length();
            if (dist > RANGE + 0.5 || (dist > 0.6 && to.normalize().dot(look) < cos)) continue;
            if (dist > 0.6 && e.getDeltaMovement().dot(to.normalize()) > 0.5) continue;
            cut(player, e);
        }
    }

    private static boolean canCut(ServerPlayer player, Entity e) {
        if (!e.isAlive()) return false;
        if (e instanceof TraceableEntity t && t.getOwner() == player) return false;
        if (e instanceof Cuttable) return true;
        return isVanillaProjectile(e) && isMoving(e) && e.getDeltaMovement().lengthSqr() > 0.25;
    }

    private static void cut(ServerPlayer player, Entity e) {
        ServerLevel level = player.serverLevel();
        Vec3 center = e.getBoundingBox().getCenter();
        if (e instanceof Cuttable cuttable) {
            cuttable.cut(player);
        } else if (e instanceof ThrownTrident trident) {
            // on va pas casser le trident de quelqu'un, il tombe juste par terre
            trident.setDeltaMovement(trident.getDeltaMovement().scale(-0.05).add(0, -0.15, 0));
            trident.hasImpulse = true;
        } else {
            e.discard();
        }
        level.sendParticles(ParticleTypes.CRIT, center.x, center.y, center.z, 6, 0.1, 0.1, 0.1, 0.3);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 0.7f, 1.7f);
    }

    // les fleches trop rapides passent a travers la zone en 1 tick, du coup on les coupe quand elles touchent
    @SubscribeEvent
    public static void onImpact(ProjectileImpactEvent event) {
        Projectile projectile = event.getProjectile();
        if (projectile.level().isClientSide || !(event.getRayTraceResult() instanceof EntityHitResult hit)) return;
        if (!(hit.getEntity() instanceof ServerPlayer player) || !TechniqueEvents.isActive(player, Techniques.BLADE_STORM)) return;
        if (!canCut(player, projectile) || !inFront(player, projectile.position(), CUT_ANGLE)) return;
        cut(player, projectile);
        event.setCanceled(true);
    }

    static void slow(ServerPlayer player, double amount) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        speed.removeModifier(SLOW);
        if (amount != 0) speed.addTransientModifier(new AttributeModifier(SLOW, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    static boolean inFront(ServerPlayer player, Vec3 pos, double angle) {
        Vec3 to = pos.subtract(player.getEyePosition());
        if (to.lengthSqr() < 0.36) return true;
        return to.normalize().dot(player.getLookAngle()) >= Math.cos(Math.toRadians(angle));
    }

    static boolean isVanillaProjectile(Entity e) {
        return e instanceof Projectile && BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace().equals("minecraft");
    }

    static boolean isMoving(Entity e) {
        return e.position().distanceToSqr(e.xo, e.yo, e.zo) > 1.0E-4;
    }

    public static boolean canHit(Player player, LivingEntity e) {
        if (e == player || !e.isAlive() || !e.isPickable() || e.isSpectator()) return false;
        if (e instanceof Player other) return player.canHarmPlayer(other);
        return !(e instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID()));
    }
}
