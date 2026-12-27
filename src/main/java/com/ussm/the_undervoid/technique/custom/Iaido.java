package com.ussm.the_undervoid.technique.custom;

import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.item.custom.KatanaItem;
import com.ussm.the_undervoid.technique.Technique;
import com.ussm.the_undervoid.technique.TechniqueEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// iaido : on rengaine, ca fige 1s puis on traverse tout ce qu'il y a devant
// et la coupe tombe un peu apres, genre dans les animes
@EventBusSubscriber(modid = UnderVoidMod.MODID)
public class Iaido extends Technique {
    public static final int DRAW = 20;
    public static final int CUT = 32;
    private static final double DISTANCE = 6.0;
    private static final float DAMAGE = 40.0f;
    private static final float[] PROGRESS = {0f, 0.4f, 0.75f, 1f}; // part vite et freine a la fin

    private static final Map<UUID, Flash> FLASHES = new HashMap<>();
    private static final Map<UUID, Long> NO_FALL = new HashMap<>();

    public Iaido() {
        super("iaido", 400, CUT);
    }

    @Override
    public void use(ServerPlayer player) {
        FLASHES.remove(player.getUUID());
        fx(player, 0);
    }

    @Override
    public void tick(ServerPlayer player, int age) {
        if (age < DRAW) return;
        if (age == DRAW) {
            draw(player);
            return;
        }
        Flash flash = FLASHES.get(player.getUUID());
        if (flash == null) return;

        int step = age - DRAW;
        if (step < PROGRESS.length - 1) {
            push(player, flash, step);
        } else if (step == PROGRESS.length - 1) {
            player.setDeltaMovement(Vec3.ZERO);
            player.hurtMarked = true;
        }
        if (age == CUT) {
            cut(player, flash);
            }
    }

    @Override
    public void stop(ServerPlayer player, boolean interrupted) {
        FLASHES.remove(player.getUUID());
        if (player.onGround()) NO_FALL.remove(player.getUUID());
        if (interrupted) fx(player, 3);
    }

    private void draw(ServerPlayer player) {
        ItemStack katana = player.getMainHandItem();
        if (!KatanaItem.isKatana(katana)) {
            TechniqueEvents.stop(player, true);
            return;
        }
        Vec3 dir = player.getLookAngle();
        // au sol on reste a plat sinon on fonce dans le sol
        if (player.onGround() && dir.y < 0) {
            dir = Vec3.directionFromRotation(0, player.getYRot());
        }

        Flash flash = new Flash();
        flash.start = player.position();
        flash.path = dir.scale(freeDistance(player, dir));
        flash.katana = katana.copy();

        // on note ceux qui sont sur la ligne, les degats c'est a la fin
        Vec3 from = flash.start.add(0, player.getBbHeight() * 0.5, 0);
        Vec3 to = from.add(flash.path);
        for (LivingEntity target : player.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(2.0), e -> canHit(player, e))) {
            AABB box = target.getBoundingBox().inflate(1.0);
            if ((box.contains(from) || box.clip(from, to).isPresent()) && player.hasLineOfSight(target)) {
                flash.targets.add(target);
            }
        }

        FLASHES.put(player.getUUID(), flash);
        NO_FALL.put(player.getUUID(), player.level().getGameTime() + 200);
        katana.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        player.swing(InteractionHand.MAIN_HAND, true);
        push(player, flash, 0);
        fx(player, 1);
    }

    // jusqu'ou on peut aller sans se manger un mur (les marches ca passe)
    private static double freeDistance(ServerPlayer player, Vec3 dir) {
        AABB box = player.getBoundingBox();
        double free = 0;
        for (double d = 0.25; d <= DISTANCE; d += 0.25) {
            Vec3 move = dir.scale(d);
            if (!player.level().noCollision(player, box.move(move))
                    && !player.level().noCollision(player, box.move(move.x, move.y + 0.6, move.z))) {
                break;
            }
            free = d;
        }
        return free;
    }

    private static void push(ServerPlayer player, Flash flash, int step) {
        player.setDeltaMovement(flash.path.scale(PROGRESS[step + 1] - PROGRESS[step]));
        player.hurtMarked = true;
        player.resetFallDistance();
    }

    private void cut(ServerPlayer player, Flash flash) {
        flash.cut = true;
        fx(player, 2);
        ServerLevel level = player.serverLevel();
        DamageSource source = player.damageSources().playerAttack(player);
        for (LivingEntity target : flash.targets) {
            if (!target.isAlive() || target.level() != level || target.distanceToSqr(player) > 32 * 32) continue;

            float amount = EnchantmentHelper.modifyDamage(level, flash.katana, target, source, DAMAGE);
            target.invulnerableTime = 0; // sinon ca passe pas s'il vient de se faire taper
            if (target.hurt(source, amount)) {
                EnchantmentHelper.doPostAttackEffectsWithItemSource(level, target, source, flash.katana);
            }
            Vec3 pos = target.getBoundingBox().getCenter();
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.ENCHANTED_HIT, pos.x, pos.y, pos.z, 8, 0.3, 0.4, 0.3, 0.25);
            level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0f, 0.8f);
        }
    }

    private static boolean canHit(ServerPlayer player, LivingEntity e) {
        if (e == player || !e.isAlive() || e.isSpectator() || !e.isPickable()) return false;
        if (e instanceof Player other) return player.canHarmPlayer(other);
        if (e instanceof OwnableEntity pet && player.equals(pet.getOwner())) return false;
        return true;
    }

    // intouchable pendant le degainé (sauf /kill etc)
    @SubscribeEvent
    public static void flashInvulnerability(EntityInvulnerabilityCheckEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            Flash flash = FLASHES.get(player.getUUID());
            if (flash != null && !flash.cut) event.setInvulnerable(true);
        }
    }

    @SubscribeEvent
    public static void noFallDamage(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Long until = NO_FALL.remove(player.getUUID());
            if (until != null && until >= player.level().getGameTime()) event.setCanceled(true);
        }
    }

    private static class Flash {
        Vec3 start;
        Vec3 path;
        ItemStack katana;
        final List<LivingEntity> targets = new ArrayList<>();
        boolean cut;
    }
}
