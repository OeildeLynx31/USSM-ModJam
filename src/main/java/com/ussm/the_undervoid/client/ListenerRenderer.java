package com.ussm.the_undervoid.client;

import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.entity.custom.Listener;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class ListenerRenderer extends MobRenderer<Listener, ListenerRenderer.Model> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "listener"), "main");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            UnderVoidMod.MODID, "textures/entity/listener.png");

    public ListenerRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(LAYER)), 0.44f);
    }

    @Override
    public ResourceLocation getTextureLocation(Listener entity) {
        return TEXTURE;
    }

    public static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var torso = root.addOrReplaceChild("torso", CubeListBuilder.create()
                .texOffs(0, 18).addBox(-3.5f, -13, -2.5f, 7, 7, 5)
                .texOffs(26, 18).addBox(-2, -6, -1.5f, 4, 7, 3)
                .texOffs(42, 18).addBox(-1, -14, 2, 2, 12, 1), PartPose.offset(0, 11, 0));
        var head = torso.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3, -6, -5, 6, 7, 6), PartPose.offset(0, -13, -2));
        head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(24, 0)
                .addBox(-2, 0, -4, 4, 2, 4), PartPose.offset(0, 1, -0.5f));
        for (int side : new int[]{-1, 1}) {
            String name = side == -1 ? "right" : "left";
            head.addOrReplaceChild(name + "ear", CubeListBuilder.create().texOffs(40, 0)
                    .mirror(side < 0).addBox(side < 0 ? -2 : 0, -5, -1, 2, 7, 3),
                    PartPose.offsetAndRotation(side * 3, -2, -1, 0.2f, side * 0.36f, side * 0.35f));
            var arm = torso.addOrReplaceChild(name + "arm", CubeListBuilder.create().texOffs(0, 34)
                    .addBox(-1.5f, -1, -1.5f, 3, 11, 3), PartPose.offset(side * 4.5f, -12, 0));
            arm.addOrReplaceChild("forearm", CubeListBuilder.create().texOffs(12, 34)
                    .addBox(-1, 0, -1, 2, 10, 2)
                    .texOffs(23, 34).addBox(-1.5f, 9, -1.5f, 3, 3, 3)
                    .texOffs(24, 41).addBox(-1.5f, 12, -1, 1, 3, 1)
                    .texOffs(24, 41).addBox(0.5f, 12, -1, 1, 3, 1), PartPose.offset(0, 10, 0));
            var leg = root.addOrReplaceChild(name + "leg", CubeListBuilder.create().texOffs(0, 49)
                    .addBox(-1.5f, 0, -1.5f, 3, 7, 3), PartPose.offset(side * 1.65f, 11, 0));
            leg.addOrReplaceChild("shin", CubeListBuilder.create().texOffs(14, 49)
                    .addBox(-1, 0, -1, 2, 7, 2)
                    .texOffs(24, 49).addBox(-1.5f, 6, -3, 3, 2, 4), PartPose.offset(0, 7, 0));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static final class Model extends HierarchicalModel<Listener> {
        private final ModelPart root;
        private final ModelPart torso;
        private final ModelPart head;

        Model(ModelPart root) {
            this.root = root;
            torso = root.getChild("torso");
            head = torso.getChild("head");
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(Listener entity, float swing, float amount, float age, float yaw, float pitch) {
            float pace = Mth.clamp(amount * 1.7f, 0, 1);
            float breath = Mth.sin(age * 0.095f);
            float stride = Mth.cos(swing * 0.64f) * pace;
            float time = entity.strikeAge(age);
            float raise = Mth.clamp(Math.min(time / 5f, (8 - time) / 3f), 0f, 1f);
            float strike = Mth.clamp(Math.min((time - 5) / 3f, (19 - time) / 11f), 0f, 1f);
            torso.xRot = 0.46f + 0.57f * pace + breath * 0.035f - raise * 0.42f + strike * 0.74f;
            torso.zRot = stride * 0.10f;
            torso.y = 11 + 0.42f * pace * Mth.cos(swing * 1.28f);
            head.xRot = -torso.xRot + 0.16f + Mth.clamp(pitch, -40, 40) * Mth.DEG_TO_RAD;
            head.yRot = Mth.clamp(yaw, -60, 60) * Mth.DEG_TO_RAD;
            head.zRot = entity.chasing() ? -0.09f : 0.38f * Mth.sin(age * 0.045f) + 0.22f;
            head.getChild("jaw").xRot = 0.05f + 0.04f * breath + 0.9f * (raise + strike);
            float twitch = Math.max(0, Mth.sin(age * 0.21f)) * Mth.sin(age * 0.69f);
            float fold = 0.35f - 0.22f * pace + 0.41f * raise;
            head.getChild("leftear").zRot = fold + 0.14f * twitch;
            head.getChild("rightear").zRot = -fold + 0.11f * twitch;
            poseLimbs("left", 1, stride, pace, breath, raise, strike);
            poseLimbs("right", -1, -stride, pace, breath, raise, strike);
        }

        private void poseLimbs(String side, int sign, float stride, float pace, float breath, float raise, float strike) {
            ModelPart arm = torso.getChild(side + "arm");
            arm.xRot = -torso.xRot + 0.38f - stride * 0.62f - 2.8f * raise - 1.65f * strike;
            arm.zRot = -sign * (0.18f + pace * 0.22f + raise * 0.67f);
            arm.getChild("forearm").xRot = -0.81f - pace * 0.50f + 0.065f * breath + 0.59f * strike;
            ModelPart leg = root.getChild(side + "leg");
            leg.xRot = -0.55f + stride * 0.78f;
            leg.getChild("shin").xRot = 1.0f + 0.36f * Math.max(0, -stride);
        }
    }
}
