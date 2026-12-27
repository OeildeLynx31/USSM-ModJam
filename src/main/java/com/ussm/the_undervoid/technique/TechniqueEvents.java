package com.ussm.the_undervoid.technique;

import com.ussm.the_undervoid.UnderVoidMod;
import com.ussm.the_undervoid.attachment.ModAttachments;
import com.ussm.the_undervoid.item.ModItems;
import com.ussm.the_undervoid.item.custom.KatanaItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.ussm.the_undervoid.entity.custom.SmokeBossEntity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@EventBusSubscriber(modid = UnderVoidMod.MODID)
public class TechniqueEvents {
    // technique en cours, seulement celles qui durent (pas sauvegardé)
    public record Active(String id, long start) {
    }

    public static void use(ServerPlayer player, int slot) {
        if (!player.isAlive() || player.isSpectator() || !KatanaItem.isKatana(player.getMainHandItem())) {
            return;
        }
        TechniqueData data = player.getData(ModAttachments.TECHNIQUES);
        String id = data.slot(slot);
        Technique technique = Techniques.get(id);
        if (technique == null || !data.knows(id)) {
            return;
        }
        //UnderVoidMod.LOGGER.info("{} -> {}", player.getName().getString(), id);

        long now = player.level().getGameTime();
        Active active = player.getExistingDataOrNull(ModAttachments.ACTIVE_TECHNIQUE);
        if (active != null && active.id().equals(id) && now - active.start() <= technique.duration()) {
            technique.pressAgain(player, (int) (now - active.start()));
            return;
        }
        if (data.slotReadyAt(slot) > now) return;
        if (player.hasData(ModAttachments.KATANA_WINDUP)) return; // pas pendant la charge du dash

        // Une seule à la fois
        if (active != null) stop(player, true);
        player.setData(ModAttachments.TECHNIQUES, data.cooldown(id, now + technique.cooldown()));
        if (technique.duration() > 0) {
            player.setData(ModAttachments.ACTIVE_TECHNIQUE, new Active(id, now));
        }
        technique.use(player);
    }

    public static void equip(ServerPlayer player, int slot, String id) {
        if (slot < 0 || slot >= TechniqueData.SLOTS) return;
        TechniqueData data = player.getData(ModAttachments.TECHNIQUES);
        if (!id.isEmpty() && (!data.knows(id) || Techniques.get(id) == null)) return;
        player.setData(ModAttachments.TECHNIQUES, data.equip(slot, id));
    }

    public static boolean isActive(ServerPlayer player, Technique technique) {
        Active active = player.getExistingDataOrNull(ModAttachments.ACTIVE_TECHNIQUE);
        return active != null && active.id().equals(technique.id());
    }

    public static void stop(ServerPlayer player, boolean interrupted) {
        Active active = player.getExistingDataOrNull(ModAttachments.ACTIVE_TECHNIQUE);
        if (active == null) return;

        player.removeData(ModAttachments.ACTIVE_TECHNIQUE);
        Techniques.get(active.id()).stop(player, interrupted);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Active active = player.getExistingDataOrNull(ModAttachments.ACTIVE_TECHNIQUE);
        if (active == null) return;

        Technique technique = Techniques.get(active.id());
        int age = (int) (player.level().getGameTime() - active.start());
        if (age > technique.duration()) {
            stop(player, false);
        } else if (age > 0) {
            technique.tick(player, age);
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) stop(player, true);
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) stop(player, true);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) stop(player, true);
    }

    // enera drop toujours un parchemin, de preference une technique que le joueur la pas encore
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onBossDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof SmokeBossEntity boss)) return;

        TechniqueData known = TechniqueData.EMPTY;
        if (event.getSource().getEntity() instanceof ServerPlayer killer) {
            known = killer.getData(ModAttachments.TECHNIQUES);
        }
        List<String> pool = new ArrayList<>();
        for (Technique technique : Techniques.all()) {
            if (!known.knows(technique.id())) pool.add(technique.id());
        }
        // il les a deja toutes tant pis
        if (pool.isEmpty()) {
            for (Technique technique : Techniques.all()) pool.add(technique.id());
        }
        String id = pool.get(boss.getRandom().nextInt(pool.size()));
        ItemStack scroll = ModItems.TECHNIQUE_SCROLLS.get(id).get().getDefaultInstance();
        event.getDrops().add(new ItemEntity(boss.level(), boss.getX(), boss.getY() + 1, boss.getZ(), scroll));
    }

    // Coffres
    // TODO peut etre les trial chambers aussi
    private static final Set<String> CHESTS = Set.of("simple_dungeon", "ancient_city", "woodland_mansion", "stronghold_library",
            "jungle_temple", "desert_pyramid", "bastion_treasure", "end_city_treasure", "abandoned_mineshaft");

    @SubscribeEvent
    public static void onLootLoad(LootTableLoadEvent event) {
        ResourceLocation name = event.getName();
        if (!name.getNamespace().equals("minecraft") || !name.getPath().startsWith("chests/")) return;
        if (!CHESTS.contains(name.getPath().substring(7))) return;

        LootPool.Builder pool = LootPool.lootPool().setRolls(ConstantValue.exactly(1));
        for (var scroll : ModItems.TECHNIQUE_SCROLLS.values()) {
            pool.add(LootItem.lootTableItem((Item) scroll.get()).setWeight(1));
        }
        // du vide sinon y'en a dans tout les coffres
        pool.add(EmptyLootItem.emptyItem().setWeight(ModItems.TECHNIQUE_SCROLLS.size() * 6));
        event.getTable().addPool(pool.build());
    }
}
