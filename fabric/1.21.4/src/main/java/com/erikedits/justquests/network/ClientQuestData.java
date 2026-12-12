package com.erikedits.justquests.network;

import com.erikedits.justquests.JustQuests;
import com.erikedits.justquests.data.PlayerQuestData;
import com.erikedits.justquests.data.Quest;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Client-side cache of the last {@link QuestSyncPayload}. The quest book reads
 * from here instead of the server-only stores, so it works on dedicated servers
 * (and in singleplayer, where the sync also fires over the loopback connection).
 * Plain data holder — no client-only imports, safe to load anywhere.
 */
public final class ClientQuestData {
    private static Map<ResourceLocation, Quest> quests = Collections.emptyMap();
    private static PlayerQuestData progress = new PlayerQuestData();
    /** Bumped whenever the quest list changes, so an open quest book can rebuild it. */
    private static int version = 0;
    /** Generated quests held under exclusive claims (from GenV2.claimsJson); free ones are absent. */
    private static Map<ResourceLocation, Claim> claims = Collections.emptyMap();
    /** count_earlier (#28): what the statistics already count for quests not taken yet, one number per goal. */
    private static Map<ResourceLocation, int[]> earlier = Collections.emptyMap();
    /** Counts every sync (and clear), so the open book notices progress changes. */
    private static int syncs = 0;
    /** This player's place on the server leaderboard; null in singleplayer. */
    private static Rank rank;
    /** Whether quests are accepted by themselves once they get unlocked (the player's setting on the server). */
    private static boolean autoAccept = true;
    /** Active quests, most recently accepted first (tracked here on the client, for the HUD). */
    private static final List<ResourceLocation> activeOrder = new ArrayList<>();

    /** A claim: the holder's name ("" if unknown), whether it is this player, whether it is done. */
    public record Claim(String by, boolean mine, boolean completed) {}

    /** Leaderboard place: pos of `of` players (ties share the better place). */
    public record Rank(int pos, int of) {}

    private ClientQuestData() {}

    /** The badges of the server, sorted for the badge page (0.6.0; from the full sync). */
    private static Map<ResourceLocation, com.erikedits.justquests.data.Badge> badges = Collections.emptyMap();
    /** The JustQuests Discord link: whether the server allows it, the linked user (null: not linked), the invite. */
    public record Discord(boolean enabled, String user, String invite) {}
    private static Discord discord = new Discord(false, null, "");
    /** 0.7.2 (#21): the categories' icons, names and order from the server's categories.json (full sync). */
    private static JsonObject categories = new JsonObject();

    public static JsonObject categories() {
        return categories;
    }

    /** Called on the client when a sync packet arrives. */
    public static void accept(String json) {
        Map<ResourceLocation, Quest> q = new LinkedHashMap<>();
        PlayerQuestData p = new PlayerQuestData();
        Map<ResourceLocation, Claim> c = new LinkedHashMap<>();
        Map<ResourceLocation, int[]> ea = new LinkedHashMap<>();
        boolean hasQuests = false;
        Rank r = null;
        try {
            JsonObject root = JsonParser.parseString(SyncText.unpack(json)).getAsJsonObject();
            if (root.has("quests")) {
                hasQuests = true;
                for (Map.Entry<String, com.google.gson.JsonElement> e : root.getAsJsonObject("quests").entrySet()) {
                    ResourceLocation id = ResourceLocation.parse(e.getKey());
                    try {
                        Quest.CODEC.parse(JsonOps.INSTANCE, e.getValue()).result().ifPresent(quest -> q.put(id, quest));
                    } catch (IllegalStateException ex) {
                        // an objective of an addon that only the server has: only this quest stays off the book
                        JustQuests.LOG.warn("Quest {} left out: {}", id, ex.getMessage());
                    }
                }
                if (root.has("advancements")) {
                    com.erikedits.justquests.data.objective.GainAdvancementObjective.readTitles(root.getAsJsonObject("advancements"));
                }
                Map<ResourceLocation, com.erikedits.justquests.data.Badge> b = new LinkedHashMap<>();
                if (root.has("badges")) {
                    for (Map.Entry<String, com.google.gson.JsonElement> e : root.getAsJsonObject("badges").entrySet()) {
                        com.erikedits.justquests.data.Badge.CODEC.parse(JsonOps.INSTANCE, e.getValue()).result()
                            .ifPresent(badge -> { ResourceLocation id = ResourceLocation.tryParse(e.getKey()); if (id != null) b.put(id, badge); });
                    }
                }
                badges = b;
                categories = root.has("categories") && root.get("categories").isJsonObject() ? root.getAsJsonObject("categories") : new JsonObject();
            }
            if (root.has("autoAccept")) autoAccept = root.get("autoAccept").getAsBoolean();
            if (root.has("progress")) {
                p = PlayerQuestData.CODEC.parse(JsonOps.INSTANCE, root.get("progress")).result().orElseGet(PlayerQuestData::new);
            }
            if (root.has("claims")) {
                for (Map.Entry<String, com.google.gson.JsonElement> e : root.getAsJsonObject("claims").entrySet()) {
                    JsonObject o = e.getValue().getAsJsonObject();
                    c.put(ResourceLocation.parse(e.getKey()), new Claim(o.has("by") ? o.get("by").getAsString() : "",
                        o.has("mine") && o.get("mine").getAsBoolean(),
                        o.has("state") && "completed".equals(o.get("state").getAsString())));
                }
            }
            if (root.has("earlier")) {
                for (Map.Entry<String, com.google.gson.JsonElement> e : root.getAsJsonObject("earlier").entrySet()) {
                    ResourceLocation id = ResourceLocation.tryParse(e.getKey());
                    com.google.gson.JsonArray goals = e.getValue().getAsJsonArray();
                    int[] n = new int[goals.size()];
                    for (int i = 0; i < n.length; i++) n[i] = goals.get(i).getAsInt();
                    if (id != null) ea.put(id, n);
                }
            }
            if (root.has("discord")) {
                JsonObject o = root.getAsJsonObject("discord");
                discord = new Discord(o.has("enabled") && o.get("enabled").getAsBoolean(),
                    o.has("user") ? o.get("user").getAsString() : null, o.has("invite") ? o.get("invite").getAsString() : "");
            }
            if (root.has("rank")) {
                JsonObject o = root.getAsJsonObject("rank");
                r = new Rank(o.get("pos").getAsInt(), o.get("of").getAsInt());
            }
        } catch (Exception ex) {
            JustQuests.LOG.error("Failed to parse quest sync", ex);
        }
        // A progress-only sync carries no "quests": keep the list we already have.
        if (hasQuests) {
            quests = q;
            version++;
        }
        progress = p;
        claims = c;
        earlier = ea;
        rank = r;
        trackActive(p);
        syncs++;
    }

    /** Newly accepted quests go to the front; finished or dropped ones leave the list. */
    private static void trackActive(PlayerQuestData p) {
        activeOrder.removeIf(id -> !p.active.containsKey(id));
        boolean first = activeOrder.isEmpty();
        for (ResourceLocation id : p.active.keySet()) {
            if (activeOrder.contains(id)) continue;
            if (first) activeOrder.add(id);
            else activeOrder.add(0, id);
        }
    }

    /** Forget the last server's data (on disconnect), so the book never shows stale quests. */
    public static void clear() {
        quests = Collections.emptyMap();
        progress = new PlayerQuestData();
        claims = Collections.emptyMap();
        earlier = Collections.emptyMap();
        rank = null;
        badges = Collections.emptyMap();
        discord = new Discord(false, null, "");
        categories = new JsonObject();
        activeOrder.clear();
        version++;
        syncs++;
    }

    /** Increments whenever the quest list changes, so the open book knows to refresh. */
    public static int version() { return version; }

    /** Increments on every sync, so the open book can regroup quests by status. */
    public static int syncCount() { return syncs; }

    /** Whether the server accepts unlocked quests for this player by themselves. */
    public static boolean autoAccept() { return autoAccept; }

    /** Leaderboard place, or null (singleplayer). */
    public static Rank rank() { return rank; }

    /** Active quest ids, most recently accepted first. */
    public static List<ResourceLocation> activeOrder() { return activeOrder; }

    public static Map<ResourceLocation, Quest> getQuests() { return quests; }

    public static Quest get(ResourceLocation id) { return quests.get(id); }

    /** The server's badges, in page order (0.6.0). */
    public static Map<ResourceLocation, com.erikedits.justquests.data.Badge> badges() { return badges; }

    /** The player's link to the JustQuests Discord (0.6.0). */
    public static Discord discord() { return discord; }

    public static PlayerQuestData getData() { return progress; }

    /** The claim on a generated quest, or null if it is free (or claims are not exclusive). */
    public static Claim claim(ResourceLocation id) { return claims.get(id); }

    /** count_earlier (#28): what the statistics already count for this quest not taken yet (null: nothing to show). */
    public static int[] earlier(ResourceLocation id) { return earlier.get(id); }
}
