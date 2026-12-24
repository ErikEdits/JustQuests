package com.erikedits.justquests;

import com.erikedits.justquests.commands.QuestCommand;
import com.erikedits.justquests.community.CommunityHints;
import com.erikedits.justquests.data.QuestManager;
import com.erikedits.justquests.event.FabricQuestHooks;
import com.erikedits.justquests.storage.CustomQuestLoader;
import com.erikedits.justquests.storage.WorldQuestStore;
import com.erikedits.justquests.storage.WorldSettings;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;

/**
 * Fabric entry point. Wires the shared quest domain code to Fabric's loader:
 * reload listener, commands, server lifecycle/tick, and the game events.
 * Events that Fabric API doesn't provide (item pickup, craft, tame, breed,
 * consume, smelt, place, advancement) come in via mixins that call
 * {@link FabricQuestHooks}.
 */
public class JustQuestsFabric implements ModInitializer {
    private static final int SAVE_INTERVAL_TICKS = 600;   // 30 seconds
    private static final int CUSTOM_INTERVAL_TICKS = 60;  // 3 seconds
    private static final int GEN_INTERVAL_TICKS = 6000;   // 5 minutes (rotation check)
    private int saveCounter = 0;
    private int customCounter = 0;
    private int genCounter = 0;

    @Override
    public void onInitialize() {
        // Server -> client quest sync payload (so the quest book works on servers)
        com.erikedits.justquests.network.QuestNetwork.register();

        // Datapack quest reload listener
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(QuestManager.INSTANCE);

        // Commands
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) ->
            QuestCommand.register(dispatcher));

        // Server lifecycle
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            WorldQuestStore.load(server);
            WorldSettings.load(server);      // load settings before readers
            com.erikedits.justquests.storage.QuestFieldsHost.start(server, net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer(JustQuests.MOD_ID).map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?"));   // 0.6.4: missing quest fields, once after an update
            CustomQuestLoader.init(server);
            CommunityHints.init(server);
            JustQuests.LOG.info("JustQuests loaded (Fabric)");
        });
        // generator v2 needs the loaded worlds (seed, overworld, tags) -> SERVER_STARTED, not STARTING
        ServerLifecycleEvents.SERVER_STARTED.register(com.erikedits.justquests.generator.GenV2::start);
        // badges as roles on the JustQuests Discord (0.6.0)
        ServerLifecycleEvents.SERVER_STARTED.register(server -> com.erikedits.justquests.discord.DiscordLink.init(server, "fabric",
            net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer(JustQuests.MOD_ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?")));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            com.erikedits.justquests.discord.DiscordLink.stop();
            WorldQuestStore.unload();
            CustomQuestLoader.clear();
            com.erikedits.justquests.generator.GenV2.stop();
            com.erikedits.justquests.progress.StatObjectives.clear();
            CommunityHints.clear();
            WorldSettings.reset();
        });

        // Per-tick: periodic save, custom-quest reload check, reach polling
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (++saveCounter >= SAVE_INTERVAL_TICKS) {
                saveCounter = 0;
                WorldQuestStore store = WorldQuestStore.get();
                if (store != null) store.saveIfDirty();
            }
            if (++customCounter >= CUSTOM_INTERVAL_TICKS) {
                customCounter = 0;
                CustomQuestLoader.tickCheck();
            }
            if (++genCounter >= GEN_INTERVAL_TICKS) {
                genCounter = 0;
                com.erikedits.justquests.generator.GenV2.tick();
            }
            if (server.getTickCount() % 20 == 0) com.erikedits.justquests.discord.DiscordLink.tick();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                com.erikedits.justquests.progress.StatObjectives.tick(player);   // use_item, enchant_item
                if (player.tickCount % 20 == 0) FabricQuestHooks.onPlayerTickReach(player);
            }
        });

        // Login: one-time Discord welcome (0.1.5)
        // reset_on_death: quests with that option start over once the player has died
        net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            if (!alive) com.erikedits.justquests.progress.QuestProgressService.died(newPlayer);
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            CommunityHints.onLogin(handler.player);
            com.erikedits.justquests.team.TeamQuests.settle(handler.player);   // team rewards from while they were away
            com.erikedits.justquests.network.QuestNetwork.syncPlayer(handler.player);
            com.erikedits.justquests.progress.QuestProgressService.firstJoin(handler.player);   // auto-accept (#23)
            com.erikedits.justquests.data.QuestCheck.forget(handler.player.getUUID());   // #30: each join tells once
            com.erikedits.justquests.commands.QuestCommand.checkNotice(handler.player);   // 0.7.2: problems of the quest files, for operators
            com.erikedits.justquests.badge.Badges.check(handler.player);   // badges for what was done before 0.6.0
            com.erikedits.justquests.discord.DiscordLink.joined(handler.player);
        });

        // kill_mob
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (source.getEntity() instanceof ServerPlayer killer) {
                FabricQuestHooks.onKill(killer, entity.getType());
            }
        });

        // mine_block
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, be) -> {
            if (player instanceof ServerPlayer sp) {
                FabricQuestHooks.onBlockBreak(sp, state.getBlock());
            }
        });

        // visit_dimension
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) ->
            FabricQuestHooks.onDimension(player, destination.dimension().identifier()));

        // interact_entity (0.6.0): a right-click on a mob with the main hand
        net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (player instanceof ServerPlayer sp && hand == net.minecraft.world.InteractionHand.MAIN_HAND && !sp.isSpectator()) {
                com.erikedits.justquests.progress.GoalEvents.interacted(sp, entity, sp.getMainHandItem());
            }
            return net.minecraft.world.InteractionResult.PASS;
        });

        // use_block (0.6.0): a right-click on a block with the main hand
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (player instanceof ServerPlayer sp && hand == net.minecraft.world.InteractionHand.MAIN_HAND && !sp.isSpectator()) {
                com.erikedits.justquests.progress.GoalEvents.usedBlock(sp, hit.getBlockPos(),
                    world.getBlockState(hit.getBlockPos()).getBlock(), sp.getMainHandItem());
            }
            return net.minecraft.world.InteractionResult.PASS;
        });
    }
}
