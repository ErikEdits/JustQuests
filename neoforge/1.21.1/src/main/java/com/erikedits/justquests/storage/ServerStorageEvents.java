package com.erikedits.justquests.storage;

import com.erikedits.justquests.community.CommunityHints;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Wires the WorldQuestStore into the server lifecycle:
 *  - load on start
 *  - flush to disk every 30s if dirty (loose save, Q47)
 *  - save + clear on stop
 */
public class ServerStorageEvents {
    private static final int SAVE_INTERVAL_TICKS = 600;   // 30 seconds
    private static final int CUSTOM_INTERVAL_TICKS = 60;  // 3 seconds
    private static final int GEN_INTERVAL_TICKS = 6000;   // 5 minutes (rotation check)
    private int tickCounter = 0;
    private int customCounter = 0;
    private int genCounter = 0;
    private int discordCounter = 0;

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        WorldQuestStore.load(event.getServer());
        WorldSettings.load(event.getServer());   // load settings before readers
        com.erikedits.justquests.storage.QuestFieldsHost.start(event.getServer(), net.neoforged.fml.ModList.get().getModContainerById(com.erikedits.justquests.JustQuests.MOD_ID).map(c -> c.getModInfo().getVersion().toString()).orElse("?"));   // 0.6.4: missing quest fields, once after an update
        CustomQuestLoader.init(event.getServer());
        com.erikedits.justquests.generator.GenV2.start(event.getServer());
        // badges as roles on the JustQuests Discord (0.6.0)
        com.erikedits.justquests.discord.DiscordLink.init(event.getServer(), "neoforge",
            net.neoforged.fml.ModList.get().getModContainerById(com.erikedits.justquests.JustQuests.MOD_ID).map(c -> c.getModInfo().getVersion().toString()).orElse("?"));  // after settings + custom
        CommunityHints.init(event.getServer());
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        com.erikedits.justquests.discord.DiscordLink.stop();
        WorldQuestStore.unload();
        CustomQuestLoader.clear();
        com.erikedits.justquests.generator.GenV2.stop();
        com.erikedits.justquests.progress.StatObjectives.clear();
        CommunityHints.clear();
        WorldSettings.reset();
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        if (++tickCounter >= SAVE_INTERVAL_TICKS) {
            tickCounter = 0;
            WorldQuestStore store = WorldQuestStore.get();
            if (store != null) {
                store.saveIfDirty();
            }
        }
        // auto-reload custom quests if the file changed (Q32)
        if (++customCounter >= CUSTOM_INTERVAL_TICKS) {
            customCounter = 0;
            CustomQuestLoader.tickCheck();
        }
        // rotate generated quests when a 12h real-clock cycle has passed
        if (++genCounter >= GEN_INTERVAL_TICKS) {
            genCounter = 0;
            com.erikedits.justquests.generator.GenV2.tick();
        }
        // badges to the JustQuests Discord, once a second (0.6.0)
        if (++discordCounter >= 20) {
            discordCounter = 0;
            com.erikedits.justquests.discord.DiscordLink.tick();
        }
    }
}
