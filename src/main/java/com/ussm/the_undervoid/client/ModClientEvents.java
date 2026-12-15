package com.ussm.the_undervoid.client;

import com.ussm.the_undervoid.UnderVoidMod;
import net.minecraft.resources.ResourceLocation;
import com.ussm.the_undervoid.block.entity.ModBlockEntities;
import com.ussm.the_undervoid.entity.ModEntities;
import com.ussm.the_undervoid.particle.ModParticles;
import com.ussm.the_undervoid.worldgen.dimension.ModDimensions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.BoatModel;
import net.minecraft.client.model.ChestBoatModel;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.commands.Commands;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import com.ussm.the_undervoid.block.ModBlocks;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

//bus = MOD est deprecated maintenant, ca marche sans
@EventBusSubscriber(modid = UnderVoidMod.MODID, value = Dist.CLIENT)
public class ModClientEvents {
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.HEDGEHOG.get(), HedgehogRenderer::new);
        event.registerEntityRenderer(ModEntities.MIMIC.get(), MimicRenderer::new);
        event.registerEntityRenderer(ModEntities.VOID_BOAT.get(), context -> new ModBoatRenderer(context, false));
        event.registerEntityRenderer(ModEntities.VOID_CHEST_BOAT.get(), context -> new ModBoatRenderer(context, true));
        event.registerEntityRenderer(ModEntities.COCKROACH.get(), CockroachRenderer::new);
        event.registerEntityRenderer(ModEntities.GLOOM_BIRD.get(), GloomBirdRenderer::new);
        event.registerEntityRenderer(ModEntities.BLOOM_BUTTERFLY.get(), BloomButterflyRenderer::new);
        event.registerEntityRenderer(ModEntities.FLOATING_LIGHT.get(), FloatingLightRenderer::new);
        event.registerEntityRenderer(ModEntities.CARNIVOROUS_PLANT.get(), CarnivorousPlantRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SANITY_TOTEM.get(), SanityTotemRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.HAZMAT_CORPSE.get(), HazmatCorpseRenderer::new);
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ModBoatRenderer.VOID_BOAT_LAYER, BoatModel::createBodyModel);
        event.registerLayerDefinition(ModBoatRenderer.VOID_CHEST_BOAT_LAYER, ChestBoatModel::createBodyModel);
        event.registerLayerDefinition(CockroachModel.LAYER_LOCATION, CockroachModel::createBodyLayer);
        event.registerLayerDefinition(GloomBirdModel.LAYER_LOCATION, GloomBirdModel::createBodyLayer);
        event.registerLayerDefinition(BloomButterflyModel.LAYER_LOCATION, BloomButterflyModel::createBodyLayer);
        event.registerLayerDefinition(FloatingLightModel.LAYER_LOCATION, FloatingLightModel::createBodyLayer);
        event.registerLayerDefinition(CarnivorousPlantModel.LAYER_LOCATION, CarnivorousPlantModel::createBodyLayer);
        event.registerLayerDefinition(MimicTrueFormModel.LAYER_LOCATION, MimicTrueFormModel::createBodyLayer);
        event.registerLayerDefinition(SanityTotemModel.LAYER_LOCATION, SanityTotemModel::createBodyLayer);
        event.registerLayerDefinition(HazmatCorpseModel.LAYERS[0], HazmatCorpseModel::createBodyLayer1);
        event.registerLayerDefinition(HazmatCorpseModel.LAYERS[1], HazmatCorpseModel::createBodyLayer2);
        event.registerLayerDefinition(HazmatCorpseModel.LAYERS[2], HazmatCorpseModel::createBodyLayer3);
    }

    @SubscribeEvent
    public static void registerItemExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private SanityTotemItemRenderer renderer;

            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new SanityTotemItemRenderer();
                return renderer;
            }
        }, ModBlocks.SANITY_TOTEM.asItem());

        event.registerItem(new IClientItemExtensions() {
            private HazmatCorpseItemRenderer renderer;

            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new HazmatCorpseItemRenderer();
                return renderer;
            }
        }, ModBlocks.HAZMAT_CORPSE_1.asItem(), ModBlocks.HAZMAT_CORPSE_2.asItem(), ModBlocks.HAZMAT_CORPSE_3.asItem());
    }

    @SubscribeEvent
    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(HazmatMaskLayer.MODEL);
    }
    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        // steve et alex
        if (event.getSkin(PlayerSkin.Model.WIDE) instanceof PlayerRenderer wide) {
            wide.addLayer(new HazmatMaskLayer<>(wide));
        }
        if (event.getSkin(PlayerSkin.Model.SLIM) instanceof PlayerRenderer slim) {
            slim.addLayer(new HazmatMaskLayer<>(slim));
        }
    }

    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.FOOD_LEVEL, SanityHudLayer.ID, new SanityHudLayer());
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, HallucinationVignette.ID, new HallucinationVignette());
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, GasMaskOverlay.ID, new GasMaskOverlay());
    }

    @SubscribeEvent
    public static void registerParticleFactories(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.MIASMA.get(), MiasmaParticle.Provider::new);
        event.registerSpriteSet(ModParticles.FALLING_VOID_LEAF.get(), FallingVoidLeafParticle.Provider::new);
        event.registerSpriteSet(ModParticles.BLACK_SMOKE.get(), BlackSmokeParticleProvider::new);
        event.registerSpriteSet(ModParticles.BLACK_SIGNAL_SMOKE.get(), sprites -> new BlackSmokeParticleProvider(sprites, true));

    }

    @SubscribeEvent
    public static void registerCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("blue").executes(ctx -> {
            Minecraft mc = Minecraft.getInstance();
            ModContainer container = ModList.get().getModContainerById(UnderVoidMod.MODID).get();
            mc.tell(() -> mc.setScreen(new ConfigurationScreen(container, null))); // marche pas sans le tell, jsp pourquoi
            return 1;
        }));
    }

    @SubscribeEvent
    public static void registerDimensionEffects(RegisterDimensionSpecialEffectsEvent event) {
        event.register(ModDimensions.UNDERVOID_EFFECTS, new UndervoidEffects());
        event.register(ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "enera_arena"), new EneraArenaEffects());
    }
}
