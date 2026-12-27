package com.ussm.the_undervoid.technique.custom;

import com.ussm.the_undervoid.technique.Technique;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class PlantedBlade extends Technique {
    public static final int IMPACT = 10; // le temps de lever la lame et de la planter
    public static final int SPREAD = 8;
    public static final float RADIUS = 6.0f;
    private static final float DAMAGE = 9.0f;

    private static final Map<UUID, Wave> WAVES = new HashMap<>();

    public PlantedBlade() {
        super("planted_blade", 240, IMPACT + SPREAD + 2);
    }

    public static float radius(float t) {
        float x = Mth.clamp(t / SPREAD, 0f, 1f);
        return RADIUS * (1f - (1f - x) * (1f - x));
    }

    // Le sol sous le joueur, au cas où il est encore un peu en l'air
    public static Vec3 ground(Player player) {
        Vec3 from = player.position().add(0, 0.2, 0);
        BlockHitResult hit = player.level().clip(new ClipContext(from, from.add(0, -4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS ? player.position() : hit.getLocation();
    }

    @Override
    public void use(ServerPlayer player) {
        Vec3 motion = player.getDeltaMovement();
        player.setDeltaMovement(0, Math.min(motion.y, 0), 0);
        player.hurtMarked = true;
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.6f, 0.6f);
        fx(player, 0);
    }

    @Override
    public void tick(ServerPlayer player, int age) {
        ServerLevel level = player.serverLevel();
        if (age == IMPACT) {
            Vec3 center = ground(player);
            WAVES.put(player.getUUID(), new Wave(center, new HashSet<>()));
            level.playSound(null, center.x, center.y, center.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.2f, 0.65f);
            level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.5f, 0.55f);
            level.playSound(null, center.x, center.y, center.z, SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 1f, 0.6f);
            player.swing(InteractionHand.MAIN_HAND, true);
            fx(player, 1);
        }
        Wave wave = WAVES.get(player.getUUID());
        if (wave == null || age < IMPACT) {
            return;
        }

        // L'onde avance : on touche ce qu'elle vient de passer
        float r = radius(age - IMPACT + 1);
        Vec3 c = wave.center();
        AABB box = new AABB(c.x - r - 1, c.y - 1.5, c.z - r - 1, c.x + r + 1, c.y + 2.5, c.z + r + 1);
        ItemStack katana = player.getMainHandItem();
        DamageSource source = player.damageSources().playerAttack(player);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, box, e -> canHit(player, e) && !wave.hit().contains(e.getId()))) {
            double dx = entity.getX() - c.x, dz = entity.getZ() - c.z;
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist > r + entity.getBbWidth() / 2) continue;
            wave.hit().add(entity.getId());

            float amount = EnchantmentHelper.modifyDamage(level, katana, entity, source, DAMAGE);
            if (entity.hurt(source, amount)) EnchantmentHelper.doPostAttackEffectsWithItemSource(level, entity, source, katana);
            if (!entity.isAlive()) continue;
            entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), player);

            // Pousse vers l'extérieur, moins fort au bord
            Vec3 dir = dist < 0.1 ? Vec3.directionFromRotation(0, player.getYRot()) : new Vec3(dx / dist, 0, dz / dist);
            double resist = Math.max(0.2, 1 - entity.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            double push = (1.1 - 0.5 * dist / RADIUS) * resist;
            entity.setDeltaMovement(dir.x * push, 0.35 * resist, dir.z * push);
            entity.hasImpulse = true;
            entity.hurtMarked = true;
        }
        if (age >= IMPACT + SPREAD) WAVES.remove(player.getUUID());
    }

    @Override
    public void stop(ServerPlayer player, boolean interrupted) {
        WAVES.remove(player.getUUID());
    }

    private static boolean canHit(ServerPlayer player, LivingEntity e) {
        if (e == player || !e.isAlive() || !e.isPickable() || e instanceof ArmorStand) return false;
        if (e instanceof Player other) return !other.isCreative() && !other.isSpectator() && player.canHarmPlayer(other);
        return !(e instanceof OwnableEntity pet && player.equals(pet.getOwner()));
    }

    private record Wave(Vec3 center, Set<Integer> hit) {}
}
