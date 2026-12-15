package com.ussm.the_undervoid.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ussm.the_undervoid.UnderVoidMod;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

// les cadavre_1/2/3.bbmodel du modeleur (rotations sur plusieurs axes, impossibles en json)
public class HazmatCorpseModel extends Model {
    public static final ModelLayerLocation[] LAYERS = {
            layer("hazmat_corpse_1"), layer("hazmat_corpse_2"), layer("hazmat_corpse_3")
    };

    private final ModelPart root;

    public HazmatCorpseModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.root = root;
    }

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, name), "main");
    }

    public static LayerDefinition createBodyLayer1() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        root.addOrReplaceChild("p0", CubeListBuilder.create().texOffs(16, 0).addBox(-4F, -3.1104F, -6.5275F, 8F, 8F, 8F), PartPose.offsetAndRotation(0F, 17F, 11F, -1.4835F, 0F, 0F));
        root.addOrReplaceChild("p1", CubeListBuilder.create().texOffs(32, 32).addBox(-4F, -24F, -2F, 8F, 12F, 4F), PartPose.offsetAndRotation(0F, 16F, -17F, -1.4835F, 0F, 0F));
        root.addOrReplaceChild("p2", CubeListBuilder.create().texOffs(0, 38).addBox(-8F, -24F, -2F, 4F, 12F, 4F), PartPose.offsetAndRotation(0F, 31F, 20F, 0.7418F, 0F, 0F));
        root.addOrReplaceChild("p3", CubeListBuilder.create().texOffs(0, 54).addBox(4F, -24F, -2F, 4F, 12F, 4F), PartPose.offsetAndRotation(0F, 35F, 11F, 0.3054F, 0F, 0F));
        root.addOrReplaceChild("p4", CubeListBuilder.create().texOffs(54, 48).addBox(-3.9F, -12F, -2F, 4F, 12F, 4F), PartPose.offsetAndRotation(0F, 23F, -11F, -0.6109F, 0F, 0F));
        root.addOrReplaceChild("p5", CubeListBuilder.create().texOffs(56, 27).addBox(-0.1F, -12F, -2F, 4F, 12F, 4F), PartPose.offsetAndRotation(0F, 23F, -11F, -0.5236F, 0F, 0F));
        root.addOrReplaceChild("p6", CubeListBuilder.create().texOffs(48, 27).addBox(-1F, -4.6407F, -4.362F, 2F, 2F, 2F), PartPose.offsetAndRotation(0F, 15F, 6F, -0.7418F, 0F, 0F));
        root.addOrReplaceChild("p7", CubeListBuilder.create().texOffs(32, 75).addBox(-2F, -5.6407F, -6.362F, 4F, 4F, 2F), PartPose.offsetAndRotation(0F, 15F, 6F, -0.7418F, 0F, 0F));
        root.addOrReplaceChild("p8", CubeListBuilder.create().texOffs(48, 16).addBox(-4.5F, -8.5F, -5F, 9F, 9F, 2F), PartPose.offsetAndRotation(0F, 15F, 6F, -1.4835F, 0F, 0F));
        root.addOrReplaceChild("p9", CubeListBuilder.create().texOffs(0, 70).addBox(-4F, -5.5F, -3F, 0F, 2F, 7F), PartPose.offsetAndRotation(0F, 15F, 6F, -1.4835F, 0F, 0F));
        root.addOrReplaceChild("p10", CubeListBuilder.create().texOffs(70, 16).addBox(4F, -5.5F, -3F, 0F, 2F, 7F), PartPose.offsetAndRotation(0F, 15F, 6F, -1.4835F, 0F, 0F));
        root.addOrReplaceChild("p11", CubeListBuilder.create().texOffs(70, 43).addBox(-2.5F, -6.5F, 2F, 5F, 4F, 3F), PartPose.offsetAndRotation(0F, 15F, 6F, -1.4835F, 0F, 0F));
        root.addOrReplaceChild("p12", CubeListBuilder.create().texOffs(70, 59).addBox(-4F, -5.5F, 4F, 8F, 2F, 0F), PartPose.offsetAndRotation(0F, 15F, 6F, -1.4835F, 0F, 0F));
        root.addOrReplaceChild("p13", CubeListBuilder.create().texOffs(72, 25).addBox(-8F, -1F, -3F, 0F, 2F, 6F), PartPose.offsetAndRotation(0F, 15F, 6F, 0F, 1.4835F, 1.5708F));
        root.addOrReplaceChild("p14", CubeListBuilder.create().texOffs(48, 59).addBox(-8F, -1F, 3F, 2F, 2F, 0F), PartPose.offsetAndRotation(0F, 15F, 6F, 0F, 1.4835F, 1.5708F));
        root.addOrReplaceChild("p15", CubeListBuilder.create().texOffs(16, 16).addBox(-4F, -13.0723F, -5.656F, 8F, 8F, 8F), PartPose.offsetAndRotation(0F, 15F, 1F, 0F, -1.5708F, -1.4835F));
        root.addOrReplaceChild("p16", CubeListBuilder.create().texOffs(56, 43).addBox(-1F, -9.4932F, -2.0268F, 2F, 2F, 2F), PartPose.offsetAndRotation(0F, 15F, 1F, 0F, -1.5708F, -0.7418F));
        root.addOrReplaceChild("p17", CubeListBuilder.create().texOffs(14, 78).addBox(-2F, -10.4932F, -4.0268F, 4F, 4F, 2F), PartPose.offsetAndRotation(0F, 15F, 1F, 0F, -1.5708F, -0.7418F));
        root.addOrReplaceChild("p18", CubeListBuilder.create().texOffs(32, 48).addBox(-4.5F, -13.6553F, -6.5566F, 9F, 9F, 2F), PartPose.offsetAndRotation(0F, 15F, 1F, 0F, -1.5708F, -1.4835F));
        root.addOrReplaceChild("p19", CubeListBuilder.create().texOffs(70, 50).addBox(-4F, -10.6553F, -4.5566F, 0F, 2F, 7F), PartPose.offsetAndRotation(0F, 15F, 1F, 0F, -1.5708F, -1.4835F));
        root.addOrReplaceChild("p20", CubeListBuilder.create().texOffs(72, 0).addBox(4F, -10.6553F, -4.5566F, 0F, 2F, 7F), PartPose.offsetAndRotation(0F, 15F, 1F, 0F, -1.5708F, -1.4835F));
        root.addOrReplaceChild("p21", CubeListBuilder.create().texOffs(72, 9).addBox(-2.5F, -11.6553F, 0.4434F, 5F, 4F, 3F), PartPose.offsetAndRotation(0F, 15F, 1F, 0F, -1.5708F, -1.4835F));
        root.addOrReplaceChild("p22", CubeListBuilder.create().texOffs(70, 61).addBox(-4F, -10.6553F, 2.4434F, 8F, 2F, 0F), PartPose.offsetAndRotation(0F, 15F, 1F, 0F, -1.5708F, -1.4835F));
        root.addOrReplaceChild("p23", CubeListBuilder.create().texOffs(72, 33).addBox(-13.1553F, -1F, -4.5566F, 0F, 2F, 6F), PartPose.offsetAndRotation(0F, 15F, 1F, -1.5708F, 0F, 0.0873F));
        root.addOrReplaceChild("p24", CubeListBuilder.create().texOffs(48, 61).addBox(-13.1553F, -1F, 1.4434F, 2F, 2F, 0F), PartPose.offsetAndRotation(0F, 15F, 1F, -1.5708F, 0F, 0.0873F));
        root.addOrReplaceChild("p25", CubeListBuilder.create().texOffs(32, 59).addBox(-8F, -0.8419F, 2.55F, 4F, 12F, 4F), PartPose.offsetAndRotation(0F, 15F, 1F, 0F, -1.5708F, 0.7418F));
        root.addOrReplaceChild("p26", CubeListBuilder.create().texOffs(16, 62).addBox(4F, -3.826F, 2.1245F, 4F, 12F, 4F), PartPose.offsetAndRotation(-4F, 15F, 1F, 0F, -1.5708F, 1.0036F));
        root.addOrReplaceChild("p27", CubeListBuilder.create().texOffs(48, 64).addBox(-3.9F, -0.2022F, -8.3884F, 4F, 12F, 4F), PartPose.offsetAndRotation(0F, 15F, 1F, 0F, -1.5708F, -0.6109F));
        root.addOrReplaceChild("p28", CubeListBuilder.create().texOffs(64, 64).addBox(-0.1F, -0.8039F, -9.3923F, 4F, 12F, 4F), PartPose.offsetAndRotation(0F, 15F, 1F, 0F, -1.5708F, -0.5236F));
        root.addOrReplaceChild("p29", CubeListBuilder.create().texOffs(48, 0).addBox(-4F, -3.0799F, -3.8303F, 8F, 12F, 4F), PartPose.offsetAndRotation(-3F, 12F, 1F, -1.4835F, -1.5708F, 0F));
        root.addOrReplaceChild("p30", CubeListBuilder.create().texOffs(16, 32).addBox(-2F, -30F, 2F, 8F, 30F, 0F), PartPose.offsetAndRotation(-1F, 24F, -1F, 0F, 0F, 0F));
        root.addOrReplaceChild("p31", CubeListBuilder.create().texOffs(0, 0).addBox(2F, -30F, -2F, 0F, 30F, 8F), PartPose.offsetAndRotation(-1F, 24F, -1F, 0F, 0F, 0F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    public static LayerDefinition createBodyLayer2() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        root.addOrReplaceChild("p0", CubeListBuilder.create().texOffs(0, 0).addBox(-4F, -16.3326F, -3.5627F, 8F, 8F, 8F), PartPose.offsetAndRotation(0F, 18F, 0F, -0.4363F, 0F, 0F));
        root.addOrReplaceChild("p1", CubeListBuilder.create().texOffs(16, 32).addBox(-1F, -10.2648F, 1.807F, 2F, 2F, 2F), PartPose.offsetAndRotation(0F, 18F, 0F, 0.3054F, 0F, 0F));
        root.addOrReplaceChild("p2", CubeListBuilder.create().texOffs(0, 48).addBox(-2F, -11.2648F, -0.193F, 4F, 4F, 2F), PartPose.offsetAndRotation(0F, 18F, 0F, 0.3054F, 0F, 0F));
        root.addOrReplaceChild("p3", CubeListBuilder.create().texOffs(24, 16).addBox(-4.5F, -16.8142F, -4.2514F, 9F, 9F, 2F), PartPose.offsetAndRotation(0F, 18F, 0F, -0.4363F, 0F, 0F));
        root.addOrReplaceChild("p4", CubeListBuilder.create().texOffs(16, 43).addBox(-4F, -13.8142F, -2.2514F, 0F, 2F, 7F), PartPose.offsetAndRotation(0F, 18F, 0F, -0.4363F, 0F, 0F));
        root.addOrReplaceChild("p5", CubeListBuilder.create().texOffs(30, 43).addBox(4F, -13.8142F, -2.2514F, 0F, 2F, 7F), PartPose.offsetAndRotation(0F, 18F, 0F, -0.4363F, 0F, 0F));
        root.addOrReplaceChild("p6", CubeListBuilder.create().texOffs(44, 43).addBox(-2.5F, -14.8142F, 2.7486F, 5F, 4F, 3F), PartPose.offsetAndRotation(0F, 18F, 0F, -0.4363F, 0F, 0F));
        root.addOrReplaceChild("p7", CubeListBuilder.create().texOffs(46, 24).addBox(-4F, -13.8142F, 4.7486F, 8F, 2F, 0F), PartPose.offsetAndRotation(0F, 18F, 0F, -0.4363F, 0F, 0F));
        root.addOrReplaceChild("p8", CubeListBuilder.create().texOffs(46, 16).addBox(-9.4991F, -1F, -2.2514F, 0F, 2F, 6F), PartPose.offsetAndRotation(0F, 18F, 0F, 0F, 0.4363F, 1.5708F));
        root.addOrReplaceChild("p9", CubeListBuilder.create().texOffs(16, 36).addBox(-9.4991F, -1F, 3.7486F, 2F, 2F, 0F), PartPose.offsetAndRotation(0F, 18F, 0F, 0F, 0.4363F, 1.5708F));
        root.addOrReplaceChild("p10", CubeListBuilder.create().texOffs(24, 27).addBox(-8F, -3.8276F, -3.5501F, 4F, 12F, 4F), PartPose.offsetAndRotation(0F, 13F, 5F, 0.0436F, 0F, 0F));
        root.addOrReplaceChild("p11", CubeListBuilder.create().texOffs(0, 32).addBox(4F, -2.1135F, 1.5444F, 4F, 12F, 4F), PartPose.offsetAndRotation(0F, 9F, 2F, -1.0036F, 0F, 0F));
        root.addOrReplaceChild("p12", CubeListBuilder.create().texOffs(32, 0).addBox(-3.9F, -3.1525F, -0.688F, 4F, 12F, 4F), PartPose.offsetAndRotation(0F, 18F, -5F, -1.1345F, 0F, 0F));
        root.addOrReplaceChild("p13", CubeListBuilder.create().texOffs(40, 27).addBox(-0.1F, 0.0263F, -0.8301F, 4F, 12F, 4F), PartPose.offsetAndRotation(0F, 15F, -4F, -1.0472F, 0F, 0F));
        root.addOrReplaceChild("p14", CubeListBuilder.create().texOffs(0, 16).addBox(-4F, -9.274F, -1.8978F, 8F, 12F, 4F), PartPose.offsetAndRotation(0F, 18F, 0F, -0.3927F, 0F, 0F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition createBodyLayer3() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        root.addOrReplaceChild("p0", CubeListBuilder.create().texOffs(0, 0).addBox(-4F, -17.176F, -4.1F, 8F, 8F, 8F), PartPose.offsetAndRotation(0F, 22F, 0F, -1.5272F, 0F, -1.1345F));
        root.addOrReplaceChild("p1", CubeListBuilder.create().texOffs(16, 32).addBox(-1F, -11.2496F, 1.9806F, 2F, 2F, 2F), PartPose.offsetAndRotation(0F, 22F, 0F, -0.7854F, 0F, -1.1345F));
        root.addOrReplaceChild("p2", CubeListBuilder.create().texOffs(0, 48).addBox(-2F, -12.2496F, -0.0194F, 4F, 4F, 2F), PartPose.offsetAndRotation(0F, 22F, 0F, -0.7854F, 0F, -1.1345F));
        root.addOrReplaceChild("p3", CubeListBuilder.create().texOffs(24, 16).addBox(-4.5F, -17.6576F, -4.7887F, 9F, 9F, 2F), PartPose.offsetAndRotation(0F, 22F, 0F, -1.5272F, 0F, -1.1345F));
        root.addOrReplaceChild("p4", CubeListBuilder.create().texOffs(16, 43).addBox(-4F, -14.6576F, -2.7887F, 0F, 2F, 7F), PartPose.offsetAndRotation(0F, 22F, 0F, -1.5272F, 0F, -1.1345F));
        root.addOrReplaceChild("p5", CubeListBuilder.create().texOffs(30, 43).addBox(4F, -14.6576F, -2.7887F, 0F, 2F, 7F), PartPose.offsetAndRotation(0F, 22F, 0F, -1.5272F, 0F, -1.1345F));
        root.addOrReplaceChild("p6", CubeListBuilder.create().texOffs(44, 43).addBox(-2.5F, -15.6576F, 2.2113F, 5F, 4F, 3F), PartPose.offsetAndRotation(0F, 22F, 0F, -1.5272F, 0F, -1.1345F));
        root.addOrReplaceChild("p7", CubeListBuilder.create().texOffs(46, 24).addBox(-4F, -14.6576F, 4.2113F, 8F, 2F, 0F), PartPose.offsetAndRotation(0F, 22F, 0F, -1.5272F, 0F, -1.1345F));
        root.addOrReplaceChild("p8", CubeListBuilder.create().texOffs(46, 16).addBox(-10.3425F, -1F, -2.7887F, 0F, 2F, 6F), PartPose.offsetAndRotation(0F, 22F, 0F, 0F, 1.5272F, 0.4363F));
        root.addOrReplaceChild("p9", CubeListBuilder.create().texOffs(16, 36).addBox(-10.3425F, -1F, 3.2113F, 2F, 2F, 0F), PartPose.offsetAndRotation(0F, 22F, 0F, 0F, 1.5272F, 0.4363F));
        root.addOrReplaceChild("p10", CubeListBuilder.create().texOffs(24, 27).addBox(-8F, -10.2406F, 0.9079F, 4F, 12F, 4F), PartPose.offsetAndRotation(-9F, 22F, -2F, -1.0472F, 1.0036F, 0F));
        root.addOrReplaceChild("p11", CubeListBuilder.create().texOffs(0, 32).addBox(4F, -8.1523F, -6.6735F, 4F, 12F, 4F), PartPose.offsetAndRotation(14F, 15F, 3F, -1.6522F, 0.4196F, 3.0807F));
        root.addOrReplaceChild("p12", CubeListBuilder.create().texOffs(32, 0).addBox(-3.9F, -3.1525F, -0.688F, 4F, 12F, 4F), PartPose.offsetAndRotation(0F, 18F, -5F, -1.1345F, 0F, 0F));
        root.addOrReplaceChild("p13", CubeListBuilder.create().texOffs(40, 27).addBox(-0.1F, 0.0263F, -0.8301F, 4F, 12F, 4F), PartPose.offsetAndRotation(0F, 21F, -1F, -1.6581F, 0F, 0F));
        root.addOrReplaceChild("p14", CubeListBuilder.create().texOffs(0, 16).addBox(-4F, -10.1401F, -2.3978F, 8F, 12F, 4F), PartPose.offsetAndRotation(0F, 22F, 0F, -1.4835F, 0F, 0F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        root.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}
