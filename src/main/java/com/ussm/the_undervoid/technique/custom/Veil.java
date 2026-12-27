package com.ussm.the_undervoid.technique.custom;

import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.attachment.ModAttachments;
import com.ussm.the_undervoid.entity.custom.SmokeBossEntity;
import com.ussm.the_undervoid.technique.Technique;
import com.ussm.the_undervoid.technique.TechniqueEvents;
import com.ussm.the_undervoid.technique.Techniques;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.minecraft.world.damagesource.DamageTypes;

// le voile : t'es invisible et plus rapide, et ton premier coup fait moitié moins mal (ca te fait sortir du voile)
@EventBusSubscriber(modid = UnderVoidMod.MODID)
public class Veil extends Technique {
    private static final ResourceLocation SPEED_ID = ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "veil_speed");

    public Veil() {
        super("veil", 400, 120);
    }

    @Override
    public void use(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        player.setData(ModAttachments.VEIL, level.getGameTime() + duration());
        player.setInvisible(true);
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        speed.removeModifier(SPEED_ID);
        speed.addTransientModifier(new AttributeModifier(SPEED_ID, 0.4, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

        // les mobs qui le suivaient le perdent, sauf les boss faut pas abuser
        for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(24.0))) {
            if (mob.getTarget() == player && !isBoss(mob)) {
                mob.setTarget(null);
            }
        }

        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.8f, 0.6f);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, SoundSource.PLAYERS, 0.7f, 1.4f);
        fx(player, 0);
    }

    @Override
    public void tick(ServerPlayer player, int age) {
        // des qu'une potion change le jeu le remet visible, c'est chiant
        if (!player.isInvisible()) player.setInvisible(true);
    }

    @Override
    public boolean pressAgain(ServerPlayer player, int age) {
        if (age < 10) {
            return false;
        }
        TechniqueEvents.stop(player, true);
        return true;
    }

    @Override
    public void stop(ServerPlayer player, boolean interrupted) {
        player.removeData(ModAttachments.VEIL);
        player.setInvisible(player.hasEffect(MobEffects.INVISIBILITY));
        player.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(SPEED_ID);
        if (player.isAlive()) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.6f, 1.3f);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.8f, 0.7f);
        }
        fx(player, 1);
    }

    @SubscribeEvent
    public static void onHit(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || !player.hasData(ModAttachments.VEIL)) return;
        if (event.getEntity() == player || event.getSource().is(DamageTypes.THORNS)) return;

        event.setAmount(event.getAmount() * 0.5f);
        if (TechniqueEvents.isActive(player, Techniques.VEIL)) TechniqueEvents.stop(player, true);
        else Techniques.VEIL.stop(player, true);
    }

    // les mobs le captent de bcp moins loin
    @SubscribeEvent
    public static void onVisibility(LivingEvent.LivingVisibilityEvent event) {
        if (event.getEntity() instanceof Player player && player.hasData(ModAttachments.VEIL) && !isBoss(event.getLookingEntity())) {
            event.modifyVisibility(0.3);
        }
    }

    private static boolean isBoss(Entity entity) {
        return entity instanceof SmokeBossEntity || entity != null && entity.getType().is(Tags.EntityTypes.BOSSES);
    }
}
