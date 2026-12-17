package com.erikedits.justquests.plugin.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * One player's quests, in the same JSON shape as an entry of the mod's progress.json
 * (active / pendingClaim / completed), plus the plugin's boss bar settings.
 */
public final class PlayerData {
    public String teamId;
    /** quest id -> objective index -> progress */
    public final Map<String, Map<Integer, Integer>> active = new LinkedHashMap<>();
    /** distinct objectives: quest id -> objective index -> the kinds (item, block, mob ids) counted */
    public final Map<String, Map<Integer, Set<String>>> seen = new LinkedHashMap<>();
    /** finished quests whose rewards wait to be claimed: quest id -> completion time */
    public final Map<String, Long> pendingClaim = new LinkedHashMap<>();
    /** quest id -> last completion time (epoch millis) */
    public final Map<String, Long> completed = new LinkedHashMap<>();
    /** quest shown in the boss bar, or null */
    public String pinned;
    public boolean bossbar = true;
    /** The player's own choice for accepting unlocked quests at once; null = config.yml's autoAccept. */
    public Boolean autoAccept;
    /** Badges earned (0.6.0): badge id -> when, as in the mod's progress.json. */
    public final Map<String, Long> badges = new LinkedHashMap<>();
    /** The badge whose sign stands before the name: an id, "none", or null for the newest. */
    public String shownBadge;
    /**
     * count_earlier with reset_on_death (#29): what the statistics counted when the player last died, "goal type
     * kind" -> times, as in the mod's progress.json. Those quests count only what came after.
     */
    public final Map<String, Integer> deathBase = new LinkedHashMap<>();

    public boolean isActive(String id) {
        return active.containsKey(id);
    }

    public boolean isCompleted(String id) {
        return completed.containsKey(id);
    }

    public boolean isClaimable(String id) {
        return pendingClaim.containsKey(id);
    }

    public int progress(String id, int objective) {
        Map<Integer, Integer> p = active.get(id);
        return p == null ? 0 : p.getOrDefault(objective, 0);
    }

    public void accept(String id) {
        if (active.putIfAbsent(id, new HashMap<>()) == null) seen.remove(id);
    }

    public void abandon(String id) {
        active.remove(id);
        seen.remove(id);
    }

    /** Remembers a kind for a distinct objective; false if it was counted before. */
    public boolean see(String id, int objective, String kind) {
        return seen.computeIfAbsent(id, k -> new HashMap<>()).computeIfAbsent(objective, k -> new HashSet<>()).add(kind);
    }

    /** Marks a quest finished: removes it from active and records the time. */
    public void complete(String id) {
        active.remove(id);
        seen.remove(id);
        completed.put(id, System.currentTimeMillis());
    }

    public boolean isEmpty() {
        return active.isEmpty() && pendingClaim.isEmpty() && completed.isEmpty() && pinned == null && bossbar && autoAccept == null
            && badges.isEmpty() && shownBadge == null && deathBase.isEmpty();
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        if (teamId != null) o.addProperty("teamId", teamId);
        JsonObject act = new JsonObject();
        active.forEach((id, prog) -> {
            JsonObject p = new JsonObject();
            prog.forEach((i, n) -> p.addProperty(String.valueOf(i), n));
            seen.getOrDefault(id, Map.of()).forEach((i, kinds) -> kinds.forEach(kind -> p.addProperty(i + "/" + kind, 1)));
            act.add(id, p);
        });
        o.add("active", act);
        JsonObject pend = new JsonObject();
        pendingClaim.forEach(pend::addProperty);
        o.add("pendingClaim", pend);
        JsonObject done = new JsonObject();
        completed.forEach(done::addProperty);
        o.add("completed", done);
        if (pinned != null) o.addProperty("pinned", pinned);
        if (!bossbar) o.addProperty("bossbar", false);
        if (autoAccept != null) o.addProperty("autoAccept", autoAccept);
        if (!badges.isEmpty()) {
            JsonObject b = new JsonObject();
            badges.forEach(b::addProperty);
            o.add("badges", b);
        }
        if (shownBadge != null) o.addProperty("shownBadge", shownBadge);
        if (!deathBase.isEmpty()) {
            JsonObject b = new JsonObject();
            deathBase.forEach(b::addProperty);
            o.add("deathBase", b);
        }
        return o;
    }

    public static PlayerData fromJson(JsonObject o) {
        PlayerData d = new PlayerData();
        if (o.has("teamId")) d.teamId = o.get("teamId").getAsString();
        if (o.has("active")) {
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("active").entrySet()) {
                Map<Integer, Integer> prog = new HashMap<>();
                if (e.getValue().isJsonObject()) {
                    for (Map.Entry<String, JsonElement> p : e.getValue().getAsJsonObject().entrySet()) {
                        try {
                            // "2/minecraft:apple": a kind objective 2 (distinct) has counted, as in the mod
                            String key = p.getKey();
                            int slash = key.indexOf('/');
                            if (slash > 0) d.see(e.getKey(), Integer.parseInt(key.substring(0, slash)), key.substring(slash + 1));
                            else prog.put(Integer.parseInt(key), p.getValue().getAsInt());
                        } catch (NumberFormatException ignored) {
                            // skip invalid keys
                        }
                    }
                }
                d.active.put(e.getKey(), prog);
            }
        }
        if (o.has("pendingClaim")) {
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("pendingClaim").entrySet()) d.pendingClaim.put(e.getKey(), e.getValue().getAsLong());
        }
        if (o.has("completed")) {
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("completed").entrySet()) d.completed.put(e.getKey(), e.getValue().getAsLong());
        }
        if (o.has("pinned")) d.pinned = o.get("pinned").getAsString();
        if (o.has("bossbar")) d.bossbar = o.get("bossbar").getAsBoolean();
        if (o.has("autoAccept")) d.autoAccept = o.get("autoAccept").getAsBoolean();
        if (o.has("badges")) {
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("badges").entrySet()) d.badges.put(e.getKey(), e.getValue().getAsLong());
        }
        if (o.has("shownBadge")) d.shownBadge = o.get("shownBadge").getAsString();
        if (o.has("deathBase") && o.get("deathBase").isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("deathBase").entrySet()) {
                try {
                    d.deathBase.put(e.getKey(), e.getValue().getAsInt());
                } catch (RuntimeException ignored) {
                    // skip invalid numbers
                }
            }
        }
        return d;
    }
}
