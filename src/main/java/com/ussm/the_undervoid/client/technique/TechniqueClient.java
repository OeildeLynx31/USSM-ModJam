package com.ussm.the_undervoid.client.technique;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.attachment.ModAttachments;
import com.ussm.the_undervoid.client.technique.render.EarthChunkRenderer;
import com.ussm.the_undervoid.client.technique.render.VoidSlashRenderer;
import com.ussm.the_undervoid.entity.ModEntities;
import com.ussm.the_undervoid.item.custom.KatanaItem;
import com.ussm.the_undervoid.network.TechniquePayloads;
import com.ussm.the_undervoid.technique.Technique;
import com.ussm.the_undervoid.technique.TechniqueData;
import com.ussm.the_undervoid.technique.Techniques;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

@EventBusSubscriber(modid = UnderVoidMod.MODID, value = Dist.CLIENT)
public class TechniqueClient {
    public static final String CATEGORY = "key.categories.the_undervoid";
    public static final KeyMapping[] SLOT_KEYS = {
            new KeyMapping("key.the_undervoid.technique_1", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, CATEGORY),
            new KeyMapping("key.the_undervoid.technique_2", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, CATEGORY),
            new KeyMapping("key.the_undervoid.technique_3", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, CATEGORY),
            new KeyMapping("key.the_undervoid.technique_4", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY)};
    public static final KeyMapping MENU_KEY = new KeyMapping("key.the_undervoid.technique_menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, CATEGORY);

    private static final ResourceLocation HUD_ID = ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "techniques");
    private static final ResourceLocation HOTBAR = ResourceLocation.withDefaultNamespace("hud/hotbar");
    private static final ResourceLocation HOTBAR_SELECTION = ResourceLocation.withDefaultNamespace("hud/hotbar_selection");
    private static final int SLOT = 22;

    // derniere technique lancée par chaque joueur (id de l'entité), pour les anims
    private record Playing(String id, int startTick) {
    }

    private static final Map<Integer, Playing> PLAYING = new HashMap<>();

    public static ResourceLocation icon(String id) {
        return ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "textures/gui/technique/" + id + ".png");
    }

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        for (KeyMapping key : SLOT_KEYS) event.register(key);
        event.register(MENU_KEY);
    }

    @SubscribeEvent
    public static void onRegisterLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(HUD_ID, TechniqueClient::renderHud);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.EARTH_CHUNK.get(), EarthChunkRenderer::new);
        event.registerEntityRenderer(ModEntities.VOID_SLASH.get(), VoidSlashRenderer::new);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            PLAYING.clear();
            return;
        }
        while (MENU_KEY.consumeClick()) {
            if (mc.screen == null) mc.setScreen(new TechniqueScreen());
        }
        for (int i = 0; i < SLOT_KEYS.length; i++) {
            while (SLOT_KEYS[i].consumeClick()) {
                if (mc.screen == null && KatanaItem.isKatana(mc.player.getMainHandItem())) {
                    PacketDistributor.sendToServer(new TechniquePayloads.Use(i));
                }
            }
        }
        // on vire les vieilles anims de temps en temps
        if (mc.player.tickCount % 100 == 0) {
            int now = mc.player.tickCount;
            PLAYING.values().removeIf(p -> Math.abs(now - p.startTick()) > 2000);
        }
    }

    public static void onFx(int entityId, String id, int stage) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity entity = mc.level.getEntity(entityId);
        TechniqueFx fx = TechniqueFxRegistry.get(id);
        if (!(entity instanceof Player player) || fx == null) return;
        if (stage == 0) {
            PLAYING.put(entityId, new Playing(id, player.tickCount));
            // le nom s'affiche au dessus de la hotbar comme quand on change d'item
            if (player == mc.player) mc.gui.setOverlayMessage(Techniques.get(id).name(), false);
        }
        fx.start(player, stage);
    }

    public static boolean animate(PlayerModel<?> model, Player player, float ageInTicks) {
        Playing playing = PLAYING.get(player.getId());
        if (playing == null) return false;
        TechniqueFx fx = TechniqueFxRegistry.get(playing.id());
        float age = ageInTicks - playing.startTick;
        if (age < 0 || age > fx.animationTicks()) return false;
        return fx.animate(model, player, age);
    }

    private static void renderHud(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui || player.isSpectator()) return;
        TechniqueData data = player.getData(ModAttachments.TECHNIQUES);
        if (data.learned().isEmpty()) return;
        // pas de katana = pas de barre
        if (!KatanaItem.isKatana(player.getMainHandItem())) return;

        long now = player.level().getGameTime();
        int x = g.guiWidth() - SLOT - 2;
        int y0 = g.guiHeight() / 2 - (TechniqueData.SLOTS * SLOT) / 2;
        Playing current = PLAYING.get(player.getId());
        boolean playing = current != null && player.tickCount - current.startTick() < 20;

        RenderSystem.enableBlend();
        g.setColor(1f, 1f, 1f, 1f);
        for (int i = 0; i < TechniqueData.SLOTS; i++) {
            int y = y0 + i * SLOT;
            // un bout de la hotbar vanilla
            g.blitSprite(HOTBAR, 182, 22, 0, 0, x, y, 21, 22);
            g.blitSprite(HOTBAR, 182, 22, 181, 0, x + 21, y, 1, 22);
        }
        for (int i = 0; i < TechniqueData.SLOTS; i++) {
            int y = y0 + i * SLOT;
            String id = data.slot(i);
            Technique technique = Techniques.get(id);
            if (technique == null) continue;
            g.blit(icon(id), x + 3, y + 3, 0, 0, 16, 16, 16, 16);
            long left = data.slotReadyAt(i) - now;
            if (left > 0) {
                // le gris qui descend, comme les ender pearls
                float f = Math.min(1f, (float) left / technique.cooldown());
                int top = y + 3 + Mth.floor(16f * (1f - f));
                g.fill(RenderType.guiOverlay(), x + 3, top, x + 19, y + 19, Integer.MAX_VALUE);
            }
            if (playing && id.equals(current.id())) g.blitSprite(HOTBAR_SELECTION, x - 1, y - 1, 24, 23);
        }
        RenderSystem.disableBlend();

        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        for (int i = 0; i < TechniqueData.SLOTS; i++) {
            String key = SLOT_KEYS[i].getTranslatedKeyMessage().getString();
            if (key.length() > 2) key = key.substring(0, 2);
            int y = y0 + i * SLOT;
            g.drawString(mc.font, key, x + 20 - mc.font.width(key), y + 11, 0xFFFFFF, true);
        }
        g.pose().popPose();
    }
}
