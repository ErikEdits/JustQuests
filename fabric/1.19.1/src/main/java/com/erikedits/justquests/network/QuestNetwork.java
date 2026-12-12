package com.erikedits.justquests.network;

import com.erikedits.justquests.JustQuests;
import com.erikedits.justquests.data.PlayerQuestData;
import com.erikedits.justquests.data.Quest;
import com.erikedits.justquests.data.QuestManager;
import com.erikedits.justquests.storage.WorldQuestStore;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server -> client quest sync so the quest book works on dedicated servers.
 * The whole quest list + the player's progress are serialized to JSON (reusing
 * the existing codecs) and sent as one payload. Fires on join, on that player's
 * progress change, and on quest reload/reroll. This MC version predates the
 * CustomPayload API, so it uses the raw channel + FriendlyByteBuf form; the
 * client receiver lives in the client initializer.
 */
public final class QuestNetwork {
    public static final ResourceLocation CHANNEL =
        new ResourceLocation(JustQuests.MOD_ID, "quest_sync");
    private static final Gson GSON = new Gson();

    private QuestNetwork() {}

    /** No payload type to register on this version (pre-CustomPayload API). */
    public static void register() {}

    /** Send the full quest list + this player's progress (join and list changes). */
    public static void syncPlayer(ServerPlayer player) {
        send(player, true);
    }

    /**
     * Send only this player's progress, without the quest list. Used for
     * progress, accept and abandon: they fire often but never change the list.
     */
    public static void syncProgress(ServerPlayer player) {
        send(player, false);
    }

    /** Whether this player's game has JustQuests (it gets the syncs, the quest book and the pack sounds). */
    public static boolean hasMod(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, CHANNEL);
    }

    private static void send(ServerPlayer player, boolean full) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeUtf(syncText(player, full), 1048576);
        ServerPlayNetworking.send(player, CHANNEL, buf);
    }

    /** Resend to everyone (e.g. after a quest reload/reroll changes the list). */
    public static void syncAll(MinecraftServer server) {
        if (server == null) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) syncPlayer(p);
    }

    /**
     * The sync text, packed (0.6.0). A quest list too big to send even packed is left out, so the
     * player still gets their progress; SyncText logs why the book stays empty.
     */
    private static String syncText(ServerPlayer player, boolean full) {
        String text = SyncText.pack(buildJson(player, full));
        return full && text.length() > SyncText.MAX ? SyncText.pack(buildJson(player, false)) : text;
    }

    private static String buildJson(ServerPlayer player, boolean full) {
        JsonObject root = new JsonObject();
        if (full) {
            JsonObject quests = new JsonObject();
            QuestManager.INSTANCE.getQuests().forEach((id, quest) -> {
                // quests behind a permission the player lacks stay off their book
                if (!com.erikedits.justquests.perm.Perms.quest(player, quest)) return;
                Quest.CODEC.encodeStart(JsonOps.INSTANCE, quest).result()
                    .ifPresent(j -> quests.add(id.toString(), j));
            });
            root.add("quests", quests);
            // the client knows only the advancements it was shown, so gain_advancement goals get their titles here
            root.add("advancements", com.erikedits.justquests.data.objective.GainAdvancementObjective.titlesJson(
                player.getLevel().getServer(), QuestManager.INSTANCE.getQuests().values()));
            // the badges for the book's badge page (0.6.0)
            root.add("badges", com.erikedits.justquests.badge.Badges.json());
            // the categories' icons, names and order from categories.json (0.7.2, #21)
            root.add("categories", com.erikedits.justquests.data.Categories.json());
        }
        root.add("discord", com.erikedits.justquests.discord.DiscordLink.clientJson(player));
        WorldQuestStore store = WorldQuestStore.get();
        PlayerQuestData data = com.erikedits.justquests.team.TeamQuests.view(player, store != null ? store.peek(player.getUUID()) : null);
        if (data != null) {
            PlayerQuestData.CODEC.encodeStart(JsonOps.INSTANCE, data).result()
                .ifPresent(j -> root.add("progress", j));
        }
        PlayerQuestData own = store != null ? store.peek(player.getUUID()) : null;
        root.addProperty("autoAccept", own != null && own.autoAccept.isPresent() ? own.autoAccept.get()
            : com.erikedits.justquests.storage.WorldSettings.autoAccept());
        // count_earlier (#28): what the statistics already count for quests not taken yet, for the book
        JsonObject earlier = com.erikedits.justquests.progress.QuestProgressService.earlierJson(player, own);
        if (!earlier.entrySet().isEmpty()) root.add("earlier", earlier);
        root.add("claims", com.erikedits.justquests.generator.GenV2.claimsJson(player.getUUID()));
        JsonObject rank = QuestRank.json(player.getUUID());
        if (rank != null) root.add("rank", rank);
        return GSON.toJson(root);
    }
}
