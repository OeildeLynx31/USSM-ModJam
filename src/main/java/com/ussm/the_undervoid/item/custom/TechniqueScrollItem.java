package com.ussm.the_undervoid.item.custom;

import com.ussm.the_undervoid.attachment.ModAttachments;
import com.ussm.the_undervoid.technique.Technique;
import com.ussm.the_undervoid.technique.TechniqueData;
import com.ussm.the_undervoid.technique.Techniques;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class TechniqueScrollItem extends Item {
    private final String techniqueId;

    public TechniqueScrollItem(String techniqueId, Properties properties) {
        super(properties);
        this.techniqueId = techniqueId;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Technique technique = Techniques.get(techniqueId);
        TechniqueData data = player.getData(ModAttachments.TECHNIQUES);
        // déjà apprise, on garde le parchemin
        if (data.knows(techniqueId)) {
            if (!level.isClientSide()) {
                player.displayClientMessage(Component.translatable("message.the_undervoid.technique_known", technique.name()), true);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (!level.isClientSide()) {
            player.setData(ModAttachments.TECHNIQUES, data.learn(techniqueId));
            player.displayClientMessage(Component.translatable("message.the_undervoid.technique_learned", technique.name())
                        .withStyle(ChatFormatting.AQUA), false);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 0.8f);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.4f);
            if (!player.getAbilities().instabuild) stack.shrink(1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Techniques.get(techniqueId).description().copy().withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.the_undervoid.technique_scroll").withStyle(ChatFormatting.DARK_AQUA));
    }
}
