package com.ussm.the_undervoid.item.custom;

import com.ussm.the_undervoid.Config;
import com.ussm.the_undervoid.attachment.ModAttachments;
import com.ussm.the_undervoid.item.ModToolTiers;
import com.ussm.the_undervoid.util.ModAdvancements;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class KatanaItem extends SwordItem {
    public static final int WINDUP_TICKS = 20;
    // clic rapide = dash normal tout de suite, clic droit maintenu = attaque chargée (la pause + l'anim)
    public static final int CHARGE_START = 5;
    private static final int USE_DURATION = 72000;

    public KatanaItem(Properties pProperties) {
        super(ModToolTiers.KATANA, pProperties.attributes(SwordItem.createAttributes(ModToolTiers.KATANA, 5, -2.2f))); // 8 dmg en jeu, 1.8 de vitesse
    }

    public static boolean isKatana(ItemStack stack) {
        return stack.getItem() instanceof KatanaItem;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand == InteractionHand.OFF_HAND || player.isPassenger()) {
            return InteractionResultHolder.pass(stack);
        }
        if (player.hasData(ModAttachments.KATANA_WINDUP)) {
            return InteractionResultHolder.fail(stack);
        }

        // accroupi = parade
        if (player.isShiftKeyDown()) {
            player.getCooldowns().addCooldown(this, Config.PARRY_COOLDOWN.get());
            if (!level.isClientSide()) {
                player.setData(ModAttachments.KATANA_PARRY, level.getGameTime() + Config.PARRY_TICKS.get());
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8f, 1.8f);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        if (player.getData(ModAttachments.KATANA_UP_DASH) != 0L) {
            return InteractionResultHolder.fail(stack);
        }

        // on sait pas encore si c'est un clic ou un maintien, ca se decide dans onUseTick / releaseUsing
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return USE_DURATION;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    // maintenu assez longtemps : ca devient l'attaque chargée
    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        if (!(entity instanceof Player player) || USE_DURATION - remainingUseDuration != CHARGE_START) return;

        long now = level.getGameTime();
        Windup windup = new Windup(level, player.position(), now + WINDUP_TICKS - CHARGE_START, player.getInventory().selected, true);
        player.removeData(ModAttachments.KATANA_DASH);
        player.setData(ModAttachments.KATANA_WINDUP, windup);
        player.setData(ModAttachments.KATANA_DASH_ANIMATION_START, now - CHARGE_START);
        windup.freeze(player);
        player.stopUsingItem();
    }

    // relaché avant : dash normal, sans attendre
    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (!(entity instanceof Player player) || player.hasData(ModAttachments.KATANA_WINDUP)) return;
        if (USE_DURATION - timeLeft >= CHARGE_START) return;
        // l'anim saute direct au coup (la fin de l'anim de 1.2s)
        player.setData(ModAttachments.KATANA_DASH_ANIMATION_START, level.getGameTime() - WINDUP_TICKS);
        launchDash(player, false);
    }

    public static void tickWindup(Player player) {
        Windup windup = player.getExistingDataOrNull(ModAttachments.KATANA_WINDUP);
        if (windup == null) return;

        if (player.level() != windup.level() || !player.isAlive() || player.isSpectator()
                || player.isPassenger() || player.isSleeping()
                || player.getInventory().selected != windup.slot() || !isKatana(player.getMainHandItem())) {
            player.removeData(ModAttachments.KATANA_WINDUP);
            player.setData(ModAttachments.KATANA_DASH_ANIMATION_START, Long.MIN_VALUE);
            return;
        }
        if (player.level().getGameTime() < windup.launchAt()) {
            windup.freeze(player);
            return;
        }
        player.removeData(ModAttachments.KATANA_WINDUP);
        launchDash(player, windup.charged());
    }

    private static void launchDash(Player player, boolean charged) {
        Level level = player.level();
        ItemStack stack = player.getMainHandItem();
        Vec3 look = player.getLookAngle();
        if (player.onGround() && look.y < 0) { // sinon on fonce dans le sol
            look = Vec3.directionFromRotation(0, player.getYRot());
        }
        boolean dual = isKatana(player.getOffhandItem());

        KatanaDash dash = new KatanaDash(player, look, dual, charged);
        player.setData(ModAttachments.KATANA_DASH, dash);
        if (look.y > 0.1) {
            player.setData(ModAttachments.KATANA_UP_DASH, level.getGameTime() + 1);
        }
        player.resetFallDistance();
        player.getCooldowns().addCooldown(stack.getItem(), dash.getCooldown());

        if (player instanceof ServerPlayer serverPlayer) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1f, 1.2f);
            stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
            if (dual) {
                player.getOffhandItem().hurtAndBreak(1, player, EquipmentSlot.OFFHAND);
                ModAdvancements.award(serverPlayer, ModAdvancements.TWICE_AS_SHARP);
            }
        }
    }

    public record Windup(Level level, Vec3 position, long launchAt, int slot, boolean charged) {
        public void freeze(Player player) {
            if (player.level() != level || player.isPassenger() || !player.isAlive()) return;
            player.setDeltaMovement(Vec3.ZERO);
            if (!player.position().equals(position)) {
                player.setPos(position.x, position.y, position.z);
            }
        }
    }
}
