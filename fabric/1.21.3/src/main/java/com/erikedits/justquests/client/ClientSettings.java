package com.erikedits.justquests.client;

import com.erikedits.justquests.JustQuests;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Client options for the quest book and the HUD tracker, kept in
 * config/justquests-client.json. Local to this game install; never sent to a server.
 */
public final class ClientSettings {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static boolean loaded;

    /** HUD tracker visible. */
    public static boolean hud = true;
    /** HUD corner: top_left, top_right, bottom_left or bottom_right. */
    public static String hudCorner = "top_left";
    /** Most quests the HUD lists (1-5). */
    public static int hudMax = 3;
    /** Quest book groups by status instead of by category. */
    public static boolean byStatus = false;
    /** Quest book hides completed quests. */
    public static boolean hideCompleted = false;
    /** Popups for completed and newly unlocked quests (0.5.0). */
    public static boolean popups = true;
    /** The quest book pauses a singleplayer game, like the advancements screen (#27). */
    public static boolean pauseGame = true;
    /**
     * Where the player put the popups (0.5.1, #24): the screen edges they keep to, as "top_right",
     * "bottom_center" ..., and the distance from those edges in GUI pixels (from the middle for
     * "center"). Empty: automatic (below a minimap, else the resource pack's corner).
     */
    public static String popupAnchor = "";
    public static int popupX, popupY;
    /** Quests pinned to the HUD, as ids; QuestHud drops finished or abandoned ones. */
    public static final List<String> pinned = new ArrayList<>();
    private static final int MAX_PINS = 20;
    /** Quest book groups folded shut: "category:<name>" or "status:<STATUS>". */
    public static final List<String> folded = new ArrayList<>();

    private ClientSettings() {}

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("justquests-client.json");
    }

    /** Read the file once; writes the defaults if it does not exist yet. */
    public static void load() {
        if (loaded) return;
        loaded = true;
        Path f = file();
        if (!Files.exists(f)) {
            save();
            return;
        }
        try {
            JsonObject o = GSON.fromJson(Files.readString(f), JsonObject.class);
            if (o == null) return;
            if (o.has("hud")) hud = o.get("hud").getAsBoolean();
            if (o.has("hudCorner")) hudCorner = o.get("hudCorner").getAsString();
            if (o.has("hudMax")) hudMax = Math.max(1, Math.min(5, o.get("hudMax").getAsInt()));
            if (o.has("byStatus")) byStatus = o.get("byStatus").getAsBoolean();
            if (o.has("hideCompleted")) hideCompleted = o.get("hideCompleted").getAsBoolean();
            if (o.has("popups")) popups = o.get("popups").getAsBoolean();
            if (o.has("pauseGame")) pauseGame = o.get("pauseGame").getAsBoolean();
            if (o.has("popupAnchor")) popupAnchor = o.get("popupAnchor").getAsString();
            if (o.has("popupX")) popupX = o.get("popupX").getAsInt();
            if (o.has("popupY")) popupY = o.get("popupY").getAsInt();
            if (o.has("pinned")) {
                for (JsonElement e : o.getAsJsonArray("pinned")) pinned.add(e.getAsString());
            }
            if (o.has("folded")) {
                for (JsonElement e : o.getAsJsonArray("folded")) folded.add(e.getAsString());
            }
        } catch (Exception e) {
            JustQuests.LOG.warn("Could not read justquests-client.json, using defaults", e);
        }
    }

    public static boolean isPinned(ResourceLocation id) {
        return pinned.contains(id.toString());
    }

    public static void togglePin(ResourceLocation id) {
        String s = id.toString();
        if (!pinned.remove(s)) {
            pinned.add(s);
            while (pinned.size() > MAX_PINS) pinned.remove(0);
        }
        save();
    }

    /** Folds a quest book group shut, or opens it again. */
    public static void toggleFold(String group) {
        if (!folded.remove(group)) folded.add(group);
        save();
    }

    public static void save() {
        JsonObject o = new JsonObject();
        o.addProperty("_help", "JustQuests client options. hud: show the quest tracker (toggle key H). "
            + "hudCorner: top_left, top_right, bottom_left or bottom_right. hudMax: quests shown (1-5). "
            + "byStatus / hideCompleted: quest book list options (also set by its buttons). "
            + "popups: notices for completed and new quests (also a box in the book). "
            + "pauseGame: the quest book pauses a singleplayer game (also a box in the book). "
            + "popupAnchor, popupX, popupY: where the popups are (set with the popup button in the book; empty: automatic). "
            + "pinned: quests pinned to the HUD (set with the pin button in the book). "
            + "folded: quest book groups folded shut (click a group's header in the book).");
        o.addProperty("hud", hud);
        o.addProperty("hudCorner", hudCorner);
        o.addProperty("hudMax", hudMax);
        o.addProperty("byStatus", byStatus);
        o.addProperty("hideCompleted", hideCompleted);
        o.addProperty("popups", popups);
        o.addProperty("pauseGame", pauseGame);
        o.addProperty("popupAnchor", popupAnchor);
        o.addProperty("popupX", popupX);
        o.addProperty("popupY", popupY);
        JsonArray pins = new JsonArray();
        pinned.forEach(pins::add);
        o.add("pinned", pins);
        JsonArray folds = new JsonArray();
        folded.forEach(folds::add);
        o.add("folded", folds);
        try {
            Path f = file();
            Files.createDirectories(f.getParent());
            Files.writeString(f, GSON.toJson(o));
        } catch (Exception e) {
            JustQuests.LOG.warn("Could not write justquests-client.json", e);
        }
    }
}
