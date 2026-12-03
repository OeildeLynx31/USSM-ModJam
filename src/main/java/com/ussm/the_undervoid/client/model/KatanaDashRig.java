package com.ussm.the_undervoid.client.model;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;
import java.util.Map;

public final class KatanaDashRig extends HierarchicalModel<LivingEntity> {
    private final ModelPart root;

    public KatanaDashRig(PlayerModel<?> model, boolean mirrored) {
        root = new ModelPart(List.of(), Map.of(
                "Waist", model.body,
                "Head", model.head,
                "Right Arm", mirrored ? model.leftArm : model.rightArm,
                "Left Arm", mirrored ? model.rightArm : model.leftArm,
                "Right Leg", mirrored ? model.leftLeg : model.rightLeg,
                "Left Leg", mirrored ? model.rightLeg : model.leftLeg));
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(LivingEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float headYaw, float headPitch) {
    }
}