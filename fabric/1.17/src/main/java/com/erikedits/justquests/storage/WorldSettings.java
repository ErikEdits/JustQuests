package com.erikedits.justquests.storage;

import com.erikedits.justquests.JustQuests;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Per-world settings loaded from {@code <world>/justquests/settings.json}.
 * The single home for server-owner toggles (Q35 groundwork). A template with
 * defaults is written on first run, and {@link #save} persists runtime changes
 * (e.g. {@code /quest mainquests off}, {@code /quest difficulty hard}). Works in
 * singleplayer and on servers (singleplayer uses the integrated server's world path).
 */
public final class WorldSettings {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static boolean discordWelcome = true;
    private static boolean announceCompletions = true;
    private static boolean completionSound = true;
    private static boolean completionToast = true;
    private static boolean claimRewards = true;
    private static boolean autoAccept = true;
    private static boolean mainQuests = true;
    private static boolean generatedQuests = true;
    private static int generatedCount = 5;
    // generator v2 (0.3.0)
    private static String difficulty = "normal";
    private static boolean generatorExclusiveClaims = true;
    private static boolean generatorOneActivePerPlayer = true;
    private static boolean generatorReleaseOnAbandon = true;
    private static int generatorClaimExpiryHours = 0;
    private static int generatorCycleHours = 12;
    private static int generatorCycleAnchorHour = 0;
    private static double generatorModdedShare = 0.35;
    private static List<String> generatorDisabledProfiles = new ArrayList<>();
    private static boolean generatorAdaptiveBalancing = false;
    private static boolean generatorStats = true;
    private static boolean generatorQuestChains = true;   // 0.6.5
    // badges and the JustQuests Discord (0.6.0)
    private static boolean discordLink = true;
    private static String discordApi = com.erikedits.justquests.discord.DiscordLink.DEFAULT_API;
    private static boolean badgeInName = true;

    /** the world's settings.json as read (its own values, kept when config/justquests.json overrides one) */
    private static JsonObject world = new JsonObject();
    /** config/justquests.json: settings for every world of this game or server */
    private static JsonObject global = new JsonObject();

    private WorldSettings() {}

    private static Path globalFile() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("justquests.json");
    }

    private static Path file(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("justquests").resolve("settings.json");
    }

    public static void load(MinecraftServer server) {
        reset(); // defaults first, in case a previous world set them
        world = new JsonObject();
        global = new JsonObject();
        Path file = file(server);
        try {
            if (Files.exists(file)) {
                JsonElement root = new JsonParser().parse(Files.readString(file));
                if (root.isJsonObject()) {
                    JsonObject o = root.getAsJsonObject();
                    world = o;
                    read(o);
                    // options added by a newer version are written into the file, so owners see them
                    if (com.erikedits.justquests.compat.Gson8.keys(toJson()).stream().anyMatch(k -> !o.has(k))) save(server);
                }
            } else {
                Files.createDirectories(file.getParent());
                Files.writeString(file, GSON.toJson(toJson()));
            }
        } catch (Exception e) {
            // kept aside before a command saves the settings over it (0.6.1)
            SafeFiles.keepBroken(file, e.getMessage());
        }
        loadGlobal();
    }

    /**
     * config/justquests.json: settings for every world of this game or server (a modpack can ship
     * it). Each key there wins over the world's settings.json; keys left out are decided per world.
     * A template is written when the file is missing.
     */
    private static void loadGlobal() {
        Path file = globalFile();
        try {
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                JsonObject template = new JsonObject();
                template.addProperty("_help", GLOBAL_HELP);
                template.add(QuestFields.SECTION, QuestFields.template());
                Files.writeString(file, GSON.toJson(template));
                return;
            }
            JsonElement root = new JsonParser().parse(Files.readString(file));
            if (!root.isJsonObject()) return;
            JsonObject known = toJson();
            for (java.util.Map.Entry<String, JsonElement> e : root.getAsJsonObject().entrySet()) {
                if (e.getKey().startsWith("_") || e.getKey().equals(QuestFields.SECTION)) continue;
                if (known.has(e.getKey())) global.add(e.getKey(), e.getValue());
                else JustQuests.LOG.warn("config/justquests.json: unknown setting {}", e.getKey());
            }
            if (global.size() > 0) {
                read(global);
                JustQuests.LOG.info("config/justquests.json sets {} for every world", com.erikedits.justquests.compat.Gson8.keys(global));
            }
        } catch (Exception e) {
            JustQuests.LOG.error("Could not read config/justquests.json", e);
        }
    }

    /** The config folder of this game or server (config/), for files that hold for all its worlds (0.6.0). */
    public static Path configDir() {
        return globalFile().getParent();
    }

    /** Whether config/justquests.json sets this key for every world (commands can't change it then). */
    public static boolean global(String key) {
        return global.has(key);
    }

    /** One settings object (a world's settings.json or config/justquests.json) over the current values. */
    private static void read(JsonObject o) {
        discordWelcome = bool(o, "discordWelcome", discordWelcome);
        announceCompletions = bool(o, "announceCompletions", announceCompletions);
        completionSound = bool(o, "completionSound", completionSound);
        completionToast = bool(o, "completionToast", completionToast);
        claimRewards = bool(o, "claimRewards", claimRewards);
        autoAccept = bool(o, "autoAccept", autoAccept);
        mainQuests = bool(o, "mainQuests", mainQuests);
        generatedQuests = bool(o, "generatedQuests", generatedQuests);
        generatedCount = integer(o, "generatedCount", generatedCount);
        difficulty = string(o, "difficulty", difficulty);
        generatorExclusiveClaims = bool(o, "generatorExclusiveClaims", generatorExclusiveClaims);
        generatorOneActivePerPlayer = bool(o, "generatorOneActivePerPlayer", generatorOneActivePerPlayer);
        generatorReleaseOnAbandon = bool(o, "generatorReleaseOnAbandon", generatorReleaseOnAbandon);
        generatorClaimExpiryHours = integer(o, "generatorClaimExpiryHours", generatorClaimExpiryHours);
        generatorCycleHours = integer(o, "generatorCycleHours", generatorCycleHours);
        generatorCycleAnchorHour = integer(o, "generatorCycleAnchorHour", generatorCycleAnchorHour);
        generatorModdedShare = number(o, "generatorModdedShare", generatorModdedShare);
        if (o.has("generatorDisabledProfiles") && o.get("generatorDisabledProfiles").isJsonArray()) {
            List<String> list = new ArrayList<>();
            for (JsonElement e : o.getAsJsonArray("generatorDisabledProfiles")) if (e.isJsonPrimitive()) list.add(e.getAsString());
            generatorDisabledProfiles = list;
        }
        generatorAdaptiveBalancing = bool(o, "generatorAdaptiveBalancing", generatorAdaptiveBalancing);
        generatorStats = bool(o, "generatorStats", generatorStats);
        generatorQuestChains = bool(o, "generatorQuestChains", generatorQuestChains);
        discordLink = bool(o, "discordLink", discordLink);
        discordApi = string(o, "discordApi", discordApi);
        badgeInName = bool(o, "badgeInName", badgeInName);
    }


    // one setting at a time (0.6.1): a value of the wrong type keeps the current one and says so,
    // instead of leaving every setting after it at its default

    private static boolean bool(JsonObject o, String key, boolean now) {
        JsonElement e = o.get(key);
        if (e == null) return now;
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean()) return e.getAsBoolean();
        return wrong(key, e, "true or false", now);
    }

    private static int integer(JsonObject o, String key, int now) {
        JsonElement e = o.get(key);
        if (e == null) return now;
        try {
            if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) return e.getAsInt();
        } catch (RuntimeException ignored) {
            // not a whole number
        }
        return wrong(key, e, "a whole number", now);
    }

    private static double number(JsonObject o, String key, double now) {
        JsonElement e = o.get(key);
        if (e == null) return now;
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) return e.getAsDouble();
        return wrong(key, e, "a number", now);
    }

    private static String string(JsonObject o, String key, String now) {
        JsonElement e = o.get(key);
        if (e == null) return now;
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) return e.getAsString();
        return wrong(key, e, "a text in quotes", now);
    }

    private static <T> T wrong(String key, JsonElement value, String want, T now) {
        JustQuests.LOG.warn("Setting {} must be {}, not {}: using {}", key, want, value, now);
        return now;
    }

    /** Persist the current settings back to the world file. */
    public static void save(MinecraftServer server) {
        Path file = file(server);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(worldJson()));
        } catch (Exception e) {
            JustQuests.LOG.error("Could not save settings.json", e);
        }
    }

    /** What the world's file keeps: the current values, but the world's own one for each key config/justquests.json sets. */
    private static JsonObject worldJson() {
        JsonObject o = toJson();
        if (global.size() == 0) return o;
        JsonObject defaults = defaults();
        for (String k : com.erikedits.justquests.compat.Gson8.keys(global)) {
            if (o.has(k)) o.add(k, world.has(k) ? world.get(k) : defaults.get(k));
        }
        return o;
    }

    private static JsonObject defaults() {
        JsonObject now = toJson();
        reset();
        JsonObject d = toJson();
        read(now);
        return d;
    }

    private static JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("_help", HELP);
        o.addProperty("discordWelcome", discordWelcome);
        o.addProperty("announceCompletions", announceCompletions);
        o.addProperty("completionSound", completionSound);
        o.addProperty("completionToast", completionToast);
        o.addProperty("claimRewards", claimRewards);
        o.addProperty("autoAccept", autoAccept);
        o.addProperty("mainQuests", mainQuests);
        o.addProperty("generatedQuests", generatedQuests);
        o.addProperty("generatedCount", generatedCount);
        o.addProperty("difficulty", difficulty);
        o.addProperty("generatorExclusiveClaims", generatorExclusiveClaims);
        o.addProperty("generatorOneActivePerPlayer", generatorOneActivePerPlayer);
        o.addProperty("generatorReleaseOnAbandon", generatorReleaseOnAbandon);
        o.addProperty("generatorClaimExpiryHours", generatorClaimExpiryHours);
        o.addProperty("generatorCycleHours", generatorCycleHours);
        o.addProperty("generatorCycleAnchorHour", generatorCycleAnchorHour);
        o.addProperty("generatorModdedShare", generatorModdedShare);
        JsonArray profiles = new JsonArray();
        generatorDisabledProfiles.forEach(profiles::add);
        o.add("generatorDisabledProfiles", profiles);
        o.addProperty("generatorAdaptiveBalancing", generatorAdaptiveBalancing);
        o.addProperty("generatorStats", generatorStats);
        o.addProperty("generatorQuestChains", generatorQuestChains);
        o.addProperty("discordLink", discordLink);
        o.addProperty("discordApi", discordApi);
        o.addProperty("badgeInName", badgeInName);
        return o;
    }

    public static boolean discordWelcome() { return discordWelcome; }

    public static boolean announceCompletions() { return announceCompletions; }

    public static boolean completionSound() { return completionSound; }

    public static boolean completionToast() { return completionToast; }

    public static boolean claimRewards() { return claimRewards; }

    public static boolean autoAccept() { return autoAccept; }

    public static boolean mainQuests() { return mainQuests; }

    public static void setMainQuests(boolean value) {
        mainQuests = value;
        world.addProperty("mainQuests", value);
    }

    public static boolean generatedQuests() { return generatedQuests; }

    public static int generatedCount() { return generatedCount; }

    public static String difficulty() { return difficulty; }

    public static void setDifficulty(String value) {
        difficulty = value;
        world.addProperty("difficulty", value);
    }

    public static boolean generatorExclusiveClaims() { return generatorExclusiveClaims; }

    public static boolean generatorOneActivePerPlayer() { return generatorOneActivePerPlayer; }

    public static boolean generatorReleaseOnAbandon() { return generatorReleaseOnAbandon; }

    public static int generatorClaimExpiryHours() { return generatorClaimExpiryHours; }

    public static int generatorCycleHours() { return generatorCycleHours; }

    public static int generatorCycleAnchorHour() { return generatorCycleAnchorHour; }

    public static double generatorModdedShare() { return generatorModdedShare; }

    public static List<String> generatorDisabledProfiles() { return generatorDisabledProfiles; }

    public static boolean generatorAdaptiveBalancing() { return generatorAdaptiveBalancing; }

    public static boolean generatorStats() { return generatorStats; }

    public static boolean generatorQuestChains() { return generatorQuestChains; }

    public static boolean discordLink() { return discordLink; }

    public static String discordApi() { return discordApi; }

    public static boolean badgeInName() { return badgeInName; }

    public static void reset() {
        discordWelcome = true;
        announceCompletions = true;
        completionSound = true;
        completionToast = true;
        claimRewards = true;
        autoAccept = true;
        mainQuests = true;
        generatedQuests = true;
        generatedCount = 5;
        difficulty = "normal";
        generatorExclusiveClaims = true;
        generatorOneActivePerPlayer = true;
        generatorReleaseOnAbandon = true;
        generatorClaimExpiryHours = 0;
        generatorCycleHours = 12;
        generatorCycleAnchorHour = 0;
        generatorModdedShare = 0.35;
        generatorDisabledProfiles = new ArrayList<>();
        generatorAdaptiveBalancing = false;
        generatorStats = true;
        generatorQuestChains = true;
        discordLink = true;
        discordApi = com.erikedits.justquests.discord.DiscordLink.DEFAULT_API;
        badgeInName = true;
    }

    private static final String HELP =
        "JustQuests per-world settings (singleplayer + server). "
        + "discordWelcome: one-time clickable Discord invite on a player's first join. "
        + "announceCompletions: broadcast to everyone when a player finishes a quest. "
        + "completionSound: play a sound for the player on completion. "
        + "completionToast: show an action-bar toast on completion. "
        + "claimRewards: finished quests wait until the player claims their rewards (Claim button in the quest book, or /quest claim); false pays rewards out the moment a quest is finished. "
        + "autoAccept: a quest is accepted by itself once the quests it requires are done, and on a player's first join every quest that is open from the start is accepted (a quest with \"auto_accept\": false never is); false gives the player an Accept button in the chat instead. Each player can change it for themselves with /quest autoaccept on|off. "
        + "mainQuests: the built-in quests bundled with the mod; set false to hide them from /quest list and the quest book (your own datapack quests, custom and generated quests stay). Toggle in-game with /quest mainquests on|off (OP). "
        + "generatedQuests: auto-generate a rotating set of quests (category 'generated'); set false to disable. "
        + "generatedCount: how many generated quests per cycle (1-20). "
        + "difficulty: easy, normal or hard - scales effort, content tiers, objectives and rewards of generated quests (OP: /quest difficulty). "
        + "generatorExclusiveClaims: a generated quest accepted by one player is locked for everyone else. "
        + "generatorOneActivePerPlayer: each player may hold at most one unfinished generated quest. "
        + "generatorReleaseOnAbandon: an abandoned generated quest becomes available again (false: it disappears). "
        + "generatorClaimExpiryHours: release accepted generated quests after this many hours (0 = never). "
        + "generatorCycleHours / generatorCycleAnchorHour: rotation period and the local hour of the first rotation of the day. "
        + "generatorModdedShare: share (0-1) of generated quests that use content from supported mods. "
        + "generatorDisabledProfiles: mod profiles to ignore, e.g. [\"create\"]. "
        + "generatorAdaptiveBalancing: let the generator tune its time estimates from how long quests really take. "
        + "generatorStats: record anonymous statistics in justquests/generator_v2_stats.json. "
        + "generatorQuestChains: a set of generated quests may hold a chain of 2-3 quests, each unlocked by the one before. "
        + "discordLink: players may link their badges to the JustQuests Discord with /quest discord link <code> (nothing is sent before they do; false turns it off). "
        + "discordApi: the Discord bot's address (an own bot with the same API can be used). "
        + "badgeInName: the sign of a player's badge stands before their name in the chat and the tab list. "
        + "A key set in config/justquests.json applies to every world and wins over this file.";

    private static final String GLOBAL_HELP =
        "JustQuests settings for every world of this game or server. Put any key of a world's "
        + "justquests/settings.json here, for example \"generatedQuests\": false or \"mainQuests\": false - it then "
        + "applies to all worlds and wins over each world's own settings.json. Keys left out are decided per world. "
        + "Modpacks can ship this file. After a change: /quest reload.";
}
