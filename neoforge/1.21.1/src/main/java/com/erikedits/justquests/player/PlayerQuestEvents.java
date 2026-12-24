package com.erikedits.justquests.player;

import com.erikedits.justquests.JustQuests;
import com.erikedits.justquests.data.PlayerQuestData;
import com.erikedits.justquests.data.objective.BreedAnimalObjective;
import com.erikedits.justquests.data.objective.CollectItemObjective;
import com.erikedits.justquests.data.objective.ConsumeItemObjective;
import com.erikedits.justquests.data.objective.CraftItemObjective;
import com.erikedits.justquests.data.objective.GainAdvancementObjective;
import com.erikedits.justquests.data.objective.KillMobObjective;
import com.erikedits.justquests.data.objective.MineBlockObjective;
import com.erikedits.justquests.data.objective.PlaceBlockObjective;
import com.erikedits.justquests.data.objective.ReachLevelObjective;
import com.erikedits.justquests.data.objective.ReachLocationObjective;
import com.erikedits.justquests.data.objective.SmeltItemObjective;
import com.erikedits.justquests.data.objective.TameAnimalObjective;
import com.erikedits.justquests.data.objective.VisitDimensionObjective;
import com.erikedits.justquests.progress.QuestProgressService;
import com.erikedits.justquests.registry.ModAttachments;
import com.erikedits.justquests.storage.WorldQuestStore;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.AnimalTameEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public class PlayerQuestEvents {
    /**
     * One-time migration from the v0.1 per-player NBT attachment into the
     * new per-world progress file. Runs on login; skips players who already
     * have an entry in the store, so it never re-imports or overwrites.
     */
    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        // One-time, clickable Discord welcome (0.1.5). Independent of the
        // migration below, which may early-return.
        com.erikedits.justquests.community.CommunityHints.onLogin(player);
        com.erikedits.justquests.team.TeamQuests.settle(player);   // team rewards from while they were away
        // send the quest list + this player's progress so the client GUI works on servers
        com.erikedits.justquests.network.QuestNetwork.syncPlayer(player);
        migrate(player);
        // last, so that migrated data counts as a record: auto-accept on a first join (#23)
        com.erikedits.justquests.progress.QuestProgressService.firstJoin(player);
        com.erikedits.justquests.data.QuestCheck.forget(player.getUUID());   // #30: each join tells once
        com.erikedits.justquests.commands.QuestCommand.checkNotice(player);   // 0.7.2: problems of the quest files, for operators
        com.erikedits.justquests.badge.Badges.check(player);   // badges for what was done before 0.6.0
        com.erikedits.justquests.discord.DiscordLink.joined(player);
    }

    /** The v0.1 quest data of a player the store does not know yet, moved into the store. */
    private static void migrate(ServerPlayer player) {
        WorldQuestStore store = WorldQuestStore.get();
        if (store == null || store.has(player.getUUID())) return;

        PlayerQuests old = player.getData(ModAttachments.PLAYER_QUESTS);
        if (old.active().isEmpty() && old.completed().isEmpty()) return;

        PlayerQuestData data = store.get(player.getUUID());
        old.active().forEach(data.active::put);
        old.completed().forEach(id -> data.completed.put(id, 0L));
        store.markDirty();
        // Clear the old attachment so the migrated data doesn't linger in
        // playerdata and can't be imported a second time.
        player.removeData(ModAttachments.PLAYER_QUESTS);
        JustQuests.LOG.info("Migrated v0.1 quest data for {}", player.getGameProfile().getName());
    }

    /** collect_item: advance objectives that match the picked-up item. */
    @SubscribeEvent
    public void onItemPickup(ItemEntityPickupEvent.Post event) {
        Player player = event.getPlayer();
        if (!(player instanceof ServerPlayer serverPlayer)) return;

        ItemStack picked = event.getOriginalStack();
        if (picked.isEmpty()) return;
        // the original stack is the whole one; a full inventory may have taken only part of it (0.6.1)
        int taken = picked.getCount() - event.getCurrentStack().getCount();
        if (taken <= 0) return;

        QuestProgressService.advance(serverPlayer, QuestProgressService.kind(picked), obj ->
            (obj instanceof CollectItemObjective c && c.matches(picked)) ? taken : 0);
    }

    /** kill_mob: advance objectives that match the killed entity type. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onMobKill(LivingDeathEvent event) {
        if (event.isCanceled()) return; // death prevented (totem, other mods)
        // reset_on_death: quests with that option start over when the player dies
        if (event.getEntity() instanceof ServerPlayer dead) QuestProgressService.died(dead);
        if (event.getSource().getEntity() instanceof ServerPlayer killer) {
            EntityType<?> type = event.getEntity().getType();
            QuestProgressService.advance(killer, QuestProgressService.kind(type), obj ->
                (obj instanceof KillMobObjective k && k.matches(type)) ? 1 : 0);
        }
    }

    /** place_block */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.isCanceled()) return; // placement blocked (protection/claims)
        if (event.getEntity() instanceof ServerPlayer player) {
            Block block = event.getPlacedBlock().getBlock();
            // Farmer's Delight: organic compost is watched until it turns into rich soil
            com.erikedits.justquests.progress.FarmersDelight.placed(player, event.getPos(), block);
            QuestProgressService.advance(player, QuestProgressService.kind(block), obj ->
                (obj instanceof PlaceBlockObjective p && p.matches(block)) ? 1 : 0);
        }
    }

    /** craft_item (also catches items that never fire a pickup event) */
    @SubscribeEvent
    public void onCraft(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ItemStack crafted = event.getCrafting();
            if (crafted.isEmpty()) return;
            QuestProgressService.advance(player, QuestProgressService.kind(crafted), obj ->
                (obj instanceof CraftItemObjective c && c.matches(crafted)) ? crafted.getCount() : 0);
        }
    }

    /** anvil_item and enchant_item "via": "anvil" (0.5.2, #25): the inputs still lie in the anvil */
    @SubscribeEvent
    public void onAnvil(net.neoforged.neoforge.event.entity.player.AnvilRepairEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            com.erikedits.justquests.progress.Workstations.anvil(player, event.getLeft(), event.getRight(), event.getOutput());
        }
    }

    /** grindstone_item (0.5.2, #25): the event doesn't say who took the result; the open menu does */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onGrindstone(net.neoforged.neoforge.event.GrindstoneEvent.OnTakeItem event) {
        ServerPlayer player = com.erikedits.justquests.progress.Workstations.grindstoneUser(
            net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer(), event.getTopItem(), event.getBottomItem());
        if (player != null) {
            com.erikedits.justquests.progress.Workstations.grindstone(player, event.getTopItem(), event.getBottomItem(), ItemStack.EMPTY);
        }
    }

    /** tame_animal */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onTame(AnimalTameEvent event) {
        if (event.isCanceled()) return; // taming prevented
        if (event.getTamer() instanceof ServerPlayer player) {
            EntityType<?> type = event.getAnimal().getType();
            QuestProgressService.advance(player, QuestProgressService.kind(type), obj ->
                (obj instanceof TameAnimalObjective t && t.matches(type)) ? 1 : 0);
        }
    }

    /** gain_advancement */
    @SubscribeEvent
    public void onAdvancement(AdvancementEvent.AdvancementEarnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ResourceLocation id = event.getAdvancement().id();
            QuestProgressService.advance(player, obj ->
                (obj instanceof GainAdvancementObjective g && g.matches(id)) ? 1 : 0);
        }
    }

    /** visit_dimension */
    @SubscribeEvent
    public void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ResourceLocation to = event.getTo().location();
            QuestProgressService.advance(player, obj ->
                (obj instanceof VisitDimensionObjective v && v.matches(to)) ? 1 : 0);
        }
    }

    /** mine_block: counts the block-break itself (distinct from collect_item). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled()) return; // break blocked (protection/claims)
        if (event.getPlayer() instanceof ServerPlayer player) {
            Block block = event.getState().getBlock();
            QuestProgressService.advance(player, QuestProgressService.kind(block), obj ->
                (obj instanceof MineBlockObjective m && m.matches(block)) ? 1 : 0);
        }
    }

    /** breed_animal: matched on the species of the breeding parent. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBreed(BabyEntitySpawnEvent event) {
        if (event.isCanceled()) return; // breeding prevented
        if (event.getCausedByPlayer() instanceof ServerPlayer player && event.getParentA() != null) {
            EntityType<?> type = event.getParentA().getType();
            QuestProgressService.advance(player, QuestProgressService.kind(type), obj ->
                (obj instanceof BreedAnimalObjective b && b.matches(type)) ? 1 : 0);
        }
    }

    /** consume_item: eating/drinking (finish using) a matching item. */
    @SubscribeEvent
    public void onConsume(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ItemStack item = event.getItem();
            if (item.isEmpty()) return;
            QuestProgressService.advance(player, QuestProgressService.kind(item), obj ->
                (obj instanceof ConsumeItemObjective c && c.matches(item)) ? 1 : 0);
            QuestProgressService.ate(player, item);   // count_earlier (#28): the book's numbers
        }
    }

    /** smelt_item: taking a matching result out of a furnace. */
    @SubscribeEvent
    public void onSmelt(PlayerEvent.ItemSmeltedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ItemStack smelted = event.getSmelting();
            if (smelted.isEmpty()) return;
            QuestProgressService.advance(player, QuestProgressService.kind(smelted), obj ->
                (obj instanceof SmeltItemObjective s && s.matches(smelted)) ? smelted.getCount() : 0);
        }
    }

    /** reach_location + reach_level: checked once a second per player. */
    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer sp) com.erikedits.justquests.progress.StatObjectives.tick(sp);   // use_item, enchant_item (every tick)
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0) {
            QuestProgressService.advance(player, obj -> {
                if (obj instanceof ReachLocationObjective r && r.isAt(player)) return 1;
                if (obj instanceof ReachLevelObjective l && l.reached(player)) return 1;
            // an advancement the player already has counts too, also one earned before the quest was taken
            if (obj instanceof GainAdvancementObjective g && g.earnedBy(player)) return 1;
                return 0;
            });
        }
    }

    /** The sign of the player's badge before their name in the chat and other messages (0.6.0). */
    @SubscribeEvent
    public void onNameFormat(PlayerEvent.NameFormat event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            net.minecraft.network.chat.MutableComponent sign = com.erikedits.justquests.badge.Badges.nameSign(player.getUUID());
            if (sign != null) event.setDisplayname(sign.append(event.getDisplayname()));
        }
    }

    /** The sign of the player's badge before their name in the tab list (0.6.0). */
    @SubscribeEvent
    public void onTabListName(PlayerEvent.TabListNameFormat event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            event.setDisplayName(com.erikedits.justquests.badge.NameSign.tabName(player, event.getDisplayName()));
        }
    }

    /** fish_item (0.6.0): what a fishing rod pulled in. */
    @SubscribeEvent
    public void onFished(net.neoforged.neoforge.event.entity.player.ItemFishedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            com.erikedits.justquests.progress.GoalEvents.fished(player, event.getDrops());
        }
    }

    /** trade_villager (0.6.0): a trade with a villager or the wandering trader. */
    @SubscribeEvent
    public void onTrade(net.neoforged.neoforge.event.entity.player.TradeWithVillagerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            com.erikedits.justquests.progress.GoalEvents.traded(player, event.getAbstractVillager(), event.getMerchantOffer().getResult());
        }
    }

    /** brew_potion (0.6.0): a potion taken out of a brewing stand. */
    @SubscribeEvent
    public void onBrewed(net.neoforged.neoforge.event.brewing.PlayerBrewedPotionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            com.erikedits.justquests.progress.GoalEvents.brewed(player, event.getStack());
        }
    }

    /** interact_entity (0.6.0): a right-click on a mob with the main hand. */
    @SubscribeEvent
    public void onInteractEntity(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND
                && !player.isSpectator()) {
            com.erikedits.justquests.progress.GoalEvents.interacted(player, event.getTarget(), player.getMainHandItem());
        }
    }

    /** use_block (0.6.0): a right-click on a block with the main hand. */
    @SubscribeEvent
    public void onUseBlock(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND
                && !player.isSpectator()) {
            com.erikedits.justquests.progress.GoalEvents.usedBlock(player, event.getPos(),
                player.level().getBlockState(event.getPos()).getBlock(), player.getMainHandItem());
        }
    }
}
