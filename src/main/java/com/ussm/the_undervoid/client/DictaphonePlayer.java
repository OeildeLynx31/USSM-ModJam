package com.ussm.the_undervoid.client;

import com.ussm.the_undervoid.UnderVoidMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import java.util.List;

@EventBusSubscriber(modid = UnderVoidMod.MODID, value = Dist.CLIENT)
public final class DictaphonePlayer {
    private static SoundInstance playing;

    private DictaphonePlayer() {}

    public static void use(String track, boolean transcript) {
        Minecraft minecraft = Minecraft.getInstance();
        if (transcript) {
            String key = "dictaphone.the_undervoid." + track;
            minecraft.setScreen(new BookViewScreen(new BookViewScreen.BookAccess(List.of(
                    Component.translatable(key + ".1"), Component.translatable(key + ".2")))));
            return;
        }

        String language = minecraft.options.languageCode.equals("fr_fr") ? "fr" : "en";
        ResourceLocation sound = ResourceLocation.fromNamespaceAndPath(UnderVoidMod.MODID, "dictaphone/" + language + "/" + track);
        var manager = minecraft.getSoundManager();
        if (playing != null && manager.isActive(playing)) {
            manager.stop(playing);
            if (playing.getLocation().equals(sound)) {
                playing = null;
                return;
            }
        }
        playing = new SimpleSoundInstance(sound, SoundSource.RECORDS, 1f, 1f, RandomSource.create(),
                false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        manager.play(playing);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        if (playing != null) {
            Minecraft.getInstance().getSoundManager().stop(playing);
            playing = null;
        }
    }
}
