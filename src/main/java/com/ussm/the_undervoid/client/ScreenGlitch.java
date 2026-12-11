package com.ussm.the_undervoid.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.ussm.the_undervoid.UnderVoidMod;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;

import java.io.IOException;

@EventBusSubscriber(modid = UnderVoidMod.MODID, value = Dist.CLIENT)
public final class ScreenGlitch {
    private static final ResourceLocation EFFECT = ResourceLocation.fromNamespaceAndPath(
            UnderVoidMod.MODID, "shaders/post/screen_glitch.json");
    private static final Component MESSAGE = Component.translatable("effect.the_undervoid.screen_glitch");
    private static final long DURATION_MS = 1800;
    private static final SoundEvent SOUND = SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "glitch"));
    private static boolean pending;
    private static long startedAt;
    private static Process desktop;
    private static long desktopDeadline;
    private static PostChain chain;
    private static int width;
    private static int height;
    private static final long SOUND_DELAY_MS = 600;
    private static long soundAt;

    private ScreenGlitch() {
    }

    public static void queue() {
        if (desktop == null && chain == null) {
            pending = true;
        }
    }

    @SubscribeEvent
    public static void onRenderFrame(RenderFrameEvent.Post event) {
        if (soundAt != 0 && Util.getMillis() >= soundAt) {
            soundAt = 0;
            if (Minecraft.getInstance().level != null) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SOUND, 1.0f));
            }
        }
        if (!pending && desktop == null && chain == null) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null
                || minecraft.screen instanceof ReceivingLevelScreen || minecraft.getOverlay() != null) {
            closeDesktop();
            closeChain();
            return;
        }

        long now = Util.getMillis();
        if (pending) {
            pending = false;
            soundAt = now + SOUND_DELAY_MS;
            if (!Minecraft.ON_OSX && minecraft.isWindowActive() && !minecraft.getWindow().isFullscreen()) {
                  try {
                    desktop = DesktopGlitch.start(MESSAGE.getString(), DURATION_MS);
                    desktopDeadline = now + 12000;
                    return;
                } catch (IOException | RuntimeException exception) {
                    UnderVoidMod.LOGGER.debug("Unable to start the desktop glitch", exception);
                }
            }
            startedAt = now;
        }

        if (desktop != null) {
            if (!minecraft.isWindowActive() || minecraft.getWindow().isFullscreen()) {
                closeDesktop();
                return;
            }
            if (desktop.isAlive()) {
                if (now < desktopDeadline) {
                    return;
                }
                closeDesktop();
            } else {
                int exitCode = desktop.exitValue();
                desktop = null;
                if (exitCode == 0) {
                    return;
                }
                UnderVoidMod.LOGGER.debug("Desktop glitch exited with code {}", exitCode);
            }
            startedAt = now;
        }

        float progress = (now - startedAt) / (float) DURATION_MS;
        if (progress >= 1.0F) {
            closeChain();
            return;
        }

        RenderTarget target = minecraft.getMainRenderTarget();
        try {
            if (chain == null) {
                chain = new PostChain(minecraft.getTextureManager(), minecraft.getResourceManager(), target, EFFECT);
                width = 0;
                height = 0;
            }
            if (width != target.width || height != target.height) {
                width = target.width;
                height = target.height;
                chain.resize(width, height);
            }
            chain.setUniform("GlitchProgress", progress);
            chain.process(0.0F);
        } catch (IOException | RuntimeException exception) {
            UnderVoidMod.LOGGER.error("Could not render the Undervoid screen glitch", exception);
            closeChain();
        } finally {
            target.bindWrite(true);
        }

        int alpha = Math.max(4, Math.round(255 * Math.min(1.0F, (1.0F - progress) * 3)));
        GuiGraphics gui = new GuiGraphics(minecraft, minecraft.renderBuffers().bufferSource());
        gui.pose().translate(0.0F, 0.0F, 10000.0F - ClientHooks.getGuiFarPlane());
        gui.drawCenteredString(minecraft.font, MESSAGE, gui.guiWidth() / 2, gui.guiHeight() / 2, alpha << 24 | 0xFFFFFF);
        gui.flush();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        pending = false;
        closeDesktop();
        closeChain();
    }

    private static void closeDesktop() {
        if (desktop != null) {
            desktop.destroy();
            desktop = null;
        }
    }

    private static void closeChain() {
        if (chain != null) {
            chain.close();
            chain = null;
        }
    }
}
