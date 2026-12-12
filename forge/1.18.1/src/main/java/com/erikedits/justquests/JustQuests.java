package com.erikedits.justquests;

import com.erikedits.justquests.commands.QuestCommand;
import com.erikedits.justquests.data.QuestManager;
import com.erikedits.justquests.player.PlayerQuestEvents;
import com.erikedits.justquests.storage.ServerStorageEvents;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.fml.common.Mod;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Forge entry point. Forge 1.20.1 shares NeoForge's event model (it forked at
 * 1.20.1), so the loader glue mirrors the NeoForge build with net.minecraftforge
 * packages; the quest domain code is the shared Mojmap code.
 */
@Mod(JustQuests.MOD_ID)
public class JustQuests {
    public static final String MOD_ID = "justquests";
    // 0.7.1: log4j, not slf4j - Forge before 1.18.2 has no working slf4j for mods, and every line was lost
    public static final Logger LOG = LogManager.getLogger(MOD_ID);

    public JustQuests() {
        MinecraftForge.EVENT_BUS.addListener(this::onReload);
        MinecraftForge.EVENT_BUS.addListener(this::onRegisterCommands);
        MinecraftForge.EVENT_BUS.addListener(com.erikedits.justquests.perm.Perms::onGatherNodes);
        MinecraftForge.EVENT_BUS.register(new PlayerQuestEvents());
        MinecraftForge.EVENT_BUS.register(new ServerStorageEvents());
        com.erikedits.justquests.network.QuestNetwork.register();
        LOG.info("JustQuests loaded (Forge)");
    }

    private void onReload(AddReloadListenerEvent event) {
        event.addListener(QuestManager.INSTANCE);
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        QuestCommand.register(event.getDispatcher());
    }
}
