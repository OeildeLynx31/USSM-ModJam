package com.ussm.the_undervoid.client.mixin;

import com.ussm.the_undervoid.client.technique.TechniqueClient;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
public abstract class PlayerModelTechniqueMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void undervoid$animateTechnique(LivingEntity entity, float limbSwing, float limbSwingAmount,
                                            float ageInTicks, float headYaw, float headPitch, CallbackInfo ci) {
        if (!(entity instanceof Player player) || !player.isAlive()) return;
        PlayerModel<?> model = (PlayerModel<?>) (Object) this;
        if (TechniqueClient.animate(model, player, ageInTicks)) {
            // la 2e couche du skin doit suivre sinon elle reste plantée la
            model.hat.copyFrom(model.head);
            model.jacket.copyFrom(model.body);
            model.rightSleeve.copyFrom(model.rightArm);
            model.leftSleeve.copyFrom(model.leftArm);
            model.rightPants.copyFrom(model.rightLeg);
            model.leftPants.copyFrom(model.leftLeg);
        }
    }
}
