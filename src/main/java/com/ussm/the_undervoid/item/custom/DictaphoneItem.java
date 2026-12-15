package com.ussm.the_undervoid.item.custom;

import com.ussm.the_undervoid.client.DictaphonePlayer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.Level;

import java.util.List;

public class DictaphoneItem extends Item {
    private static final List<String> TRACKS = List.of(
            "lise_1", "lise_2", "alma_1", "alma_2", "june_1", "june_2");

    public DictaphoneItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    private ItemStack recording(String id) {
        ItemStack stack = new ItemStack(this);
        int index = TRACKS.indexOf(id);
        if (index > 0) stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(index + 1));
        return stack;
    }

    private String track(ItemStack stack) {
        CustomModelData model = stack.get(DataComponents.CUSTOM_MODEL_DATA);
        int index = model == null ? 0 : model.value() - 1;
        return TRACKS.get(index >= 0 && index < TRACKS.size() ? index : 0);
    }

    public void addToTab(CreativeModeTab.Output output) {
        for (String id : TRACKS) output.accept(recording(id));
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(getDescriptionId(), Component.translatable("dictaphone.the_undervoid." + track(stack)));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.the_undervoid.dictaphone").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.the_undervoid.transcript").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            DictaphonePlayer.use(track(stack), player.isShiftKeyDown());
        } else {
            player.awardStat(Stats.ITEM_USED.get(this));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
