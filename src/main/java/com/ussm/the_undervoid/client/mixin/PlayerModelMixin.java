package com.ussm.the_undervoid.client.mixin;

import com.ussm.the_undervoid.attachment.ModAttachments;
import com.ussm.the_undervoid.client.model.KatanaDashAnimation;
import com.ussm.the_undervoid.client.model.KatanaDashRig;
import com.ussm.the_undervoid.item.custom.KatanaDash;
import net.minecraft.client.animation.KeyframeAnimations;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

@Mixin(PlayerModel.class)
abstract class PlayerModelMixin {
    @Unique
    private final Map<ModelPart, PartPose> undervoid$previousPose = new IdentityHashMap<>();

    @Unique
    private HierarchicalModel<LivingEntity> undervoid$dashRig;

    @Unique
    private HierarchicalModel<LivingEntity> undervoid$leftDashRig;

    @Unique
    private final Vector3f undervoid$animationVector = new Vector3f();

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
    private void undervoid$restorePose(LivingEntity entity, float limbSwing, float limbSwingAmount,
                                       float ageInTicks, float headYaw, float headPitch, CallbackInfo ci) {
        undervoid$previousPose.forEach(ModelPart::loadPose);
        undervoid$previousPose.clear();
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void undervoid$animateDash(LivingEntity entity, float limbSwing, float limbSwingAmount,
                                       float ageInTicks, float headYaw, float headPitch, CallbackInfo ci) {
        if (!(entity instanceof Player player) || !player.isAlive() || ageInTicks == 0f) return;

        Long started = player.getExistingDataOrNull(ModAttachments.KATANA_DASH_ANIMATION_START);
        if (started == null || started == Long.MIN_VALUE) return;

        float elapsed = player.level().getGameTime() - started + (ageInTicks - player.tickCount);
        float strikeFrame = 0.875F;
        float recovery = Math.max(0f, elapsed - KatanaDash.DASH_TICKS) / 20f;
        if (elapsed < 0 || recovery >= KatanaDashAnimation.DASH.lengthInSeconds() - strikeFrame) return;

        float clipTime = Mth.clamp(elapsed / KatanaDash.DASH_TICKS, 0f, 1f) * strikeFrame + recovery;
        PlayerModel<?> model = (PlayerModel<?>) (Object) this;

        if (undervoid$dashRig == null) {
            undervoid$dashRig = new KatanaDashRig(model, false);
            undervoid$leftDashRig = new KatanaDashRig(model, true);
        }

        for (ModelPart part : List.of(model.body, model.head, model.rightArm, model.leftArm,
                model.rightLeg, model.leftLeg)) {
            undervoid$previousPose.put(part, part.storePose());
        }

        boolean leftHanded = player.getMainArm() == HumanoidArm.LEFT;
        KeyframeAnimations.animate(leftHanded ? undervoid$leftDashRig : undervoid$dashRig,
                KatanaDashAnimation.DASH, (long) (clipTime * 1000), 1f, undervoid$animationVector);

        if (leftHanded) {
            undervoid$previousPose.forEach((part, before) -> {
                part.x = 2 * before.x - part.x;
                part.yRot = 2 * before.yRot - part.yRot;
                part.zRot = 2 * before.zRot - part.zRot;
            });
        }

        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }
}