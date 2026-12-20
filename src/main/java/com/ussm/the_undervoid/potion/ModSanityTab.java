package com.ussm.the_undervoid.potion;

import com.ussm.the_undervoid.UnderVoidMod;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

public class ModSanityTab {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, UnderVoidMod.MODID);

    public static final Supplier<CreativeModeTab> SANITY_POTIONS = TABS.register("sanity_potions",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("creativetab." + UnderVoidMod.MODID + ".sanity_potions"))
                    .withTabsBefore(UnderVoidMod.UNDERVOID_TAB.getId())
                    .withTabsAfter(UnderVoidMod.LORE_TAB.getId())
                    .icon(() -> {
                        ItemStack icon = new ItemStack(Items.POTION);
                        icon.set(DataComponents.POTION_CONTENTS,
                                new PotionContents(Optional.empty(), Optional.of(0x75439B), List.of()));
                        return icon;
                    })
                    .displayItems((parameters, output) -> ModPotions.addNewPotions(output))
                    .build());

    public static void register(IEventBus eventBus) {
        TABS.register(eventBus);
    }
}