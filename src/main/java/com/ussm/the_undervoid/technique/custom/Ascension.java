package com.ussm.the_undervoid.technique.custom;

import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.technique.Technique;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.minecraft.tags.DamageTypeTags;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// envol : on envoie les mobs en l'air et si on re appuie on saute les rejoindre
@EventBusSubscriber(modid = UnderVoidMod.MODID)
public class Ascension extends Technique {
    private static final double RANGE = 4.5;
    private static final float DAMAGE = 12.0f;
    private static final double LAUNCH = 1.25;   // vitesse du lancer
    private static final int LAST_PRESS = 32;    // apres ils retombent, trop tard
    private static final int HANG = 16;
    private static final int SAFE_TICKS = 12;

    private static final Map<UUID, Launch> LAUNCHES = new HashMap<>();
    private static final Map<UUID, Long> LEAPS = new HashMap<>(); // gametime du saut pour la chute

    private static class Launch {
        final List<LivingEntity> targets = new ArrayList<>();
        int leapAge = -1;
    }

    public Ascension() {
        super("ascension", 200, 50);
    }

    @Override
    public void use(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        ItemStack katana = player.getMainHandItem();
        DamageSource source = player.damageSources().playerAttack(player);
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z).normalize();

        Launch launch = new Launch();
        for (LivingEntity target : inFront(player, RANGE)) {
            if (!canHit(player, target) || !player.hasLineOfSight(target)) continue;
            // sinon tranchant, aura de feu etc marchent pas
            float amount = EnchantmentHelper.modifyDamage(level, katana, target, source, DAMAGE);
            if (target.hurt(source, amount)) EnchantmentHelper.doPostAttackEffectsWithItemSource(level, target, source, katana);
            if (!target.isAlive()) continue;

            // a faire apres le hurt sinon le knockback de base ecrase tous
            double resist = Math.max(0.25, 1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            target.setDeltaMovement(flat.x * 0.12, LAUNCH * resist, flat.z * 0.12);
            target.hasImpulse = true;
            target.hurtMarked = true;
            launch.targets.add(target);
            level.sendParticles(ParticleTypes.GUST, target.getX(), target.getY() + 0.3, target.getZ(), 1, 0, 0, 0, 0);
        }

        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0f, 1.25f);
        if (!launch.targets.isEmpty()) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WIND_CHARGE_BURST, SoundSource.PLAYERS, 0.8f, 1.1f);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 0.8f, 0.9f);
        }
        LAUNCHES.put(player.getUUID(), launch);
        player.swing(InteractionHand.MAIN_HAND, true);
        fx(player, 0);
    }

    @Override
    public boolean pressAgain(ServerPlayer player, int age) {
        Launch launch = LAUNCHES.get(player.getUUID());
        if (launch == null || launch.leapAge >= 0 || age > LAST_PRESS) return false;
        LivingEntity top = null;
        for (LivingEntity target : launch.targets) {
            if (!target.isAlive()) continue;
            if (top == null || target.getY() > top.getY()) top = target;
        }

        Vec3 motion;
        if (top == null) {
            // personne : on saute quand meme, un peu vers l'avant
            Vec3 look = player.getLookAngle();
            Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
            motion = new Vec3(flat.x * 0.45, 1.15, flat.z * 0.45);
        } else {
            // on saute avec la meme force que les mobs, comme ca on arrive a peu pres a leur hauteur
            Vec3 to = new Vec3(top.getX() - player.getX(), 0, top.getZ() - player.getZ());
            double speed = Math.min(1.2, Math.max(0, to.length() - 1) * 0.13);
            to = to.normalize();
            motion = new Vec3(to.x * speed, LAUNCH, to.z * speed);
        }

        player.setDeltaMovement(motion);
        player.hurtMarked = true;
        player.resetFallDistance();
        launch.leapAge = age;
        LEAPS.put(player.getUUID(), player.level().getGameTime());

        ServerLevel level = player.serverLevel();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 0.9f, 1.1f);
        if (top != null) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.5f, 1.6f);
        }
        fx(player, 1);
        return true;
    }

    @Override
    public void tick(ServerPlayer player, int age) {
        Launch launch = LAUNCHES.get(player.getUUID());
        if (launch == null) return;
        launch.targets.removeIf(target -> !target.isAlive());
        if (launch.leapAge < 0 || age - launch.leapAge > HANG) return;

        // on les bloque en l'air le temps qu'on arrive
        for (LivingEntity target : launch.targets) {
            Vec3 motion = target.getDeltaMovement();
            if (motion.y >= 0 || target.onGround()) continue;
            target.setDeltaMovement(motion.x * 0.5, 0, motion.z * 0.5);
            if (target instanceof Player) target.hurtMarked = true;
        }
    }

    @Override
    public void stop(ServerPlayer player, boolean interrupted) {
        LAUNCHES.remove(player.getUUID());
    }
    private static boolean canHit(ServerPlayer player, LivingEntity e) {
        if (e == player || !e.isAlive() || !e.isPickable() || e instanceof ArmorStand) return false;
        if (e instanceof Player other) return !other.isCreative() && !other.isSpectator() && player.canHarmPlayer(other);
        return !(e instanceof OwnableEntity pet && player.equals(pet.getOwner()));
    }

    // pas de degats de chute apres le saut
    @SubscribeEvent
    public static void noFallDamage(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Long leap = LEAPS.remove(player.getUUID());
        if (leap != null && player.level().getGameTime() - leap < 300) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void leapInvulnerability(EntityInvulnerabilityCheckEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Long leap = LEAPS.get(player.getUUID());
        if (leap != null && player.level().getGameTime() - leap <= SAFE_TICKS
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setInvulnerable(true);
        }
    }
}
