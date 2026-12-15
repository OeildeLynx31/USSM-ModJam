package com.ussm.the_undervoid.item.custom;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundOpenBookPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.Level;

import java.util.List;

public class HazmatJournalItem extends Item {
    private record Volume(int number, int pose, String id, String author) {
        Component title() {
            return Component.translatable("journal.the_undervoid." + id + ".title");
        }

        WrittenBookContent content() {
            return journal(author, id);
        }
    }

    private static final List<Volume> VOLUMES = List.of(
            new Volume(1, 1, "malo", "Malo"),
            new Volume(2, 2, "ines", "Inès"),
            new Volume(3, 3, "noe", "Noé"),
            new Volume(4, 2, "alma", "Alma"),
            new Volume(5, 3, "sami", "Sami"),
            new Volume(6, 1, "lise", "Lise"),
            new Volume(7, 2, "elio", "Élio"),
            new Volume(8, 3, "june", "June"),
            new Volume(9, 1, "abel", "Abel"),
            new Volume(10, 2, "rose", "Rose"));

    public HazmatJournalItem(Properties properties) {
        super(properties.stacksTo(1)
                .component(DataComponents.WRITTEN_BOOK_CONTENT, VOLUMES.getFirst().content())
                .component(DataComponents.ITEM_NAME, VOLUMES.getFirst().title()));
    }

    private static WrittenBookContent journal(String author, String id) {
        String key = "journal.the_undervoid." + id + ".";
        List<Filterable<Component>> pages = List.of(
                Filterable.passThrough(Component.literal(author + "\n\n").withStyle(ChatFormatting.DARK_RED)
                        .append(Component.translatable(key + 1).withStyle(ChatFormatting.BLACK))),
                Filterable.passThrough(Component.translatable(key + 2)),
                Filterable.passThrough(Component.translatable(key + 3)));
        return new WrittenBookContent(Filterable.passThrough(author), author, 0, pages, true);
    }

    private ItemStack createVolume(Volume volume) {
        ItemStack stack = new ItemStack(this);
        if (volume.number() != 1) {
            stack.set(DataComponents.WRITTEN_BOOK_CONTENT, volume.content());
            stack.set(DataComponents.ITEM_NAME, volume.title());
            stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(volume.number()));
        }
        return stack;
    }

    public void addToTab(CreativeModeTab.Output output) {
        for (Volume volume : VOLUMES) {
            output.accept(createVolume(volume));
        }
    }

    public ItemStack forCorpse(int pose, RandomSource random) {
        List<Volume> choices = VOLUMES.stream().filter(volume -> volume.pose() == pose).toList();
        return createVolume(choices.get(random.nextInt(choices.size())));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        WrittenBookContent journal = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (journal != null) {
            lines.add(Component.translatable("book.byAuthor", journal.author()).withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.connection.send(new ClientboundOpenBookPacket(hand));
            player.awardStat(Stats.ITEM_USED.get(this));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
