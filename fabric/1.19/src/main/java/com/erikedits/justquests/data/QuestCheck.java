package com.erikedits.justquests.data;

import com.erikedits.justquests.JustQuests;
import com.erikedits.justquests.data.objective.ItemMatcher;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 0.7.1: what a quest file asks for that can't work, said in the log with the quest's id. A modpack with 300
 * quests had "requires" naming quests that don't exist, misspelled fields, an icon and items that are no items,
 * a tag without "#" and a group with one goal - all of it was silent, and its quests never unlocked.
 * {@link #parse} reads one quest and checks what the file alone can tell; {@link #report} checks what needs every
 * quest (requires) and the tags (the hints for unknown items), once the datapacks and the custom quests are read.
 */
public final class QuestCheck {
    private QuestCheck() {}

    /** The fields a quest has; keys starting with "_" are notes. */
    private static final List<String> QUEST_FIELDS = List.of("title", "description", "category", "mode", "requires",
        "repeatable", "cooldown_hours", "sort", "objectives", "rewards", "icon", "permission", "team", "requires_min",
        "reset_on_death", "auto_accept", "count_earlier");

    /** The unknown items of the datapack quests and of the custom quests (what -> items), for {@link #report}. */
    private static final Map<String, List<String>> ITEMS = new LinkedHashMap<>(), CUSTOM_ITEMS = new LinkedHashMap<>();
    /** Ids of quests that could not be read, so a quest that requires one is told why it waits. */
    private static final Set<String> FAILED = new HashSet<>(), CUSTOM_FAILED = new HashSet<>();
    private static boolean custom;
    private static volatile boolean pending;

    /** Before the datapack quests (false) or the custom quests (true) are read. */
    public static synchronized void begin(boolean customQuests) {
        custom = customQuests;
        (custom ? CUSTOM_ITEMS : ITEMS).clear();
        (custom ? CUSTOM_FAILED : FAILED).clear();
    }

    /** The datapack quests are read: {@link #report} runs on the next server tick, when the tags are there too. */
    public static void datapacksRead() {
        pending = true;
    }

    public static boolean pending() {
        return pending;
    }

    /**
     * Reads one quest ("what" names it in the log: "Quest x", "Custom quest x (file)"). A part that can't be read
     * is left out and named - the quest is loaded without it - and a quest that can't be read at all is empty.
     */
    public static synchronized Optional<Quest> parse(String what, String id, JsonElement json) {
        List<String> unknown = new ArrayList<>();
        ItemMatcher.FOUND.set(unknown);
        String[] error = {null};
        Optional<Quest> quest;
        try {
            quest = Quest.CODEC.parse(JsonOps.INSTANCE, json).resultOrPartial(e -> error[0] = e);
        } catch (RuntimeException e) {
            // an unknown goal type, an id with a character ids can't have: the quest, never the datapacks
            (custom ? CUSTOM_FAILED : FAILED).add(id);
            JustQuests.LOG.error("{} could not be loaded: {}", what, e.getMessage());
            return Optional.empty();
        } finally {
            ItemMatcher.FOUND.remove();
        }
        if (error[0] != null) {
            // without any of its goals the "rest" would be skipped anyway: one clear line instead of two
            if (!quest.isPresent() || quest.get().objectives().isEmpty() && hasGoals(json)) {
                (custom ? CUSTOM_FAILED : FAILED).add(id);
                JustQuests.LOG.error("{} could not be loaded: {}", what, error[0]);
                return Optional.empty();
            }
            JustQuests.LOG.warn("{}: a part of it could not be read and is left out, the rest is loaded - fix it in the file: {}", what, error[0]);
        }
        if (!unknown.isEmpty()) (custom ? CUSTOM_ITEMS : ITEMS).put(what, unknown);
        if (json.isJsonObject()) fields(what, json.getAsJsonObject());
        quest.ifPresent(q -> {
            if (json.isJsonObject()) requiresIds(what, json.getAsJsonObject(), q);
            icon(what, q);
            groups(what, q);
        });
        return quest;
    }

    private static boolean hasGoals(JsonElement json) {
        if (!json.isJsonObject()) return false;
        JsonElement goals = json.getAsJsonObject().get("objectives");
        return goals != null && goals.isJsonArray() && goals.getAsJsonArray().size() > 0;
    }

    /** A quest id: lower case letters, digits and / . _ - with at most one ":". */
    private static final java.util.regex.Pattern ID = java.util.regex.Pattern.compile("([a-z0-9_.-]+:)?[a-z0-9/._-]+");

    /**
     * requires entries that are no quest id ("justquests;x", a capital letter). Minecraft before 1.20.5 drops the
     * whole requires list for one of them without a word, so the quest is open from the start; newer ones drop
     * only that entry.
     */
    private static void requiresIds(String what, JsonObject json, Quest quest) {
        JsonElement requires = json.get("requires");
        if (requires == null || !requires.isJsonArray()) return;
        List<String> bad = new ArrayList<>();
        for (JsonElement r : requires.getAsJsonArray()) {
            if (r.isJsonPrimitive() && !ID.matcher(r.getAsString()).matches()) bad.add(r.getAsString());
        }
        if (bad.isEmpty()) return;
        String rule = "only a-z, 0-9 and / . _ - with one :";
        if (quest.requires().isEmpty()) {
            JustQuests.LOG.warn("{}: requires {} - not a quest id ({}), so none of its requires are read and the quest is open from the start",
                what, bad, rule);
        } else {
            for (String b : bad) JustQuests.LOG.warn("{}: requires \"{}\" is not a quest id ({}) and is left out", what, b, rule);
        }
    }

    /** Fields the quest, its goals and its rewards don't have: they are ignored, mostly a typo. */
    private static void fields(String what, JsonObject quest) {
        unknownKeys(what, quest, QUEST_FIELDS);
        JsonElement goals = quest.get("objectives");
        if (goals != null && goals.isJsonArray()) {
            int n = 0;
            for (JsonElement g : goals.getAsJsonArray()) {
                n++;
                String type = type(g);
                if (type == null) continue;
                List<String> known = keys(() -> com.erikedits.justquests.data.objective.QuestObjective.codecForType(type));
                if (known.isEmpty()) continue;
                known.add("type");
                known.add("group");
                known.add("label");
                unknownKeys(what + ", goal " + n + " (" + type + ")", g.getAsJsonObject(), known);
            }
        }
        JsonElement rewards = quest.get("rewards");
        if (rewards != null && rewards.isJsonArray()) {
            int n = 0;
            for (JsonElement r : rewards.getAsJsonArray()) {
                n++;
                String type = type(r);
                if (type == null) continue;
                List<String> known = keys(() -> com.erikedits.justquests.data.reward.QuestReward.codecForType(type));
                if (known.isEmpty()) continue;
                known.add("type");
                unknownKeys(what + ", reward " + n + " (" + type + ")", r.getAsJsonObject(), known);
            }
        }
    }

    private static String type(JsonElement e) {
        if (!e.isJsonObject()) return null;
        JsonElement t = e.getAsJsonObject().get("type");
        return t != null && t.isJsonPrimitive() ? t.getAsString() : null;
    }

    /** The field names of a goal's or reward's codec; empty when they can't be told (then nothing is said). */
    private static List<String> keys(java.util.function.Supplier<Object> codec) {
        List<String> out = new ArrayList<>();
        try {
            Object c = codec.get();
            MapCodec<?> map = c instanceof MapCodec<?> m ? m : c instanceof MapCodec.MapCodecCodec<?> mc ? mc.codec() : null;
            if (map != null) map.keys(JsonOps.INSTANCE).forEach(k -> out.add(k.getAsString()));
        } catch (RuntimeException e) {
            out.clear();
        }
        return out;
    }

    private static void unknownKeys(String what, JsonObject obj, Collection<String> known) {
        for (Map.Entry<String, JsonElement> e : obj.entrySet()) {
            String key = e.getKey();
            if (key.startsWith("_") || known.contains(key)) continue;
            String near = nearest(key, known, false);
            JustQuests.LOG.warn("{}: unknown field \"{}\" is ignored{}", what, key, near == null ? "" : " - did you mean \"" + near + "\"?");
        }
    }

    private static void icon(String what, Quest quest) {
        if (!quest.icon().isPresent()) return;
        String icon = quest.icon().get();
        String id = icon.split("[\\[{]", 2)[0].trim();
        if (!id.isEmpty() && !ItemMatcher.known(id)) {
            JustQuests.LOG.warn("{}: icon \"{}\" is not an item (is its mod installed?), so the book can't show it", what, icon);
        }
    }

    /** Goals of one group are alternatives: a group with one goal is needed like any goal, mostly a typo. */
    private static void groups(String what, Quest quest) {
        Map<String, Integer> count = new LinkedHashMap<>();
        for (String g : quest.groups()) if (!g.isEmpty()) count.merge(g, 1, Integer::sum);
        for (Map.Entry<String, Integer> e : count.entrySet()) {
            if (e.getValue() > 1) continue;
            JustQuests.LOG.warn("{}: group \"{}\" has only one goal - the goals of a group are alternatives (one of them is enough),"
                + " so this one is needed like any other goal. Is the group's name misspelled?", what, e.getKey());
        }
    }

    /**
     * What needs every quest and the tags: a "requires" naming a quest that isn't there (the quest never unlocks)
     * and the unknown items with a hint (a tag without "#", a fluid). Runs after the custom quests are read and on
     * the server tick after a datapack reload.
     */
    public static synchronized void report() {
        pending = false;
        Map<String, Quest> visible = new HashMap<>();
        for (var e : QuestManager.INSTANCE.getQuests().entrySet()) visible.put(e.getKey().toString(), e.getValue());
        Set<String> loaded = new HashSet<>();
        for (var id : QuestManager.INSTANCE.datapackIds()) loaded.add(id.toString());
        for (var id : QuestManager.INSTANCE.customIds()) loaded.add(id.toString());
        Set<String> names = new HashSet<>(loaded);
        names.addAll(FAILED);
        names.addAll(CUSTOM_FAILED);
        for (Map.Entry<String, Quest> e : visible.entrySet()) {
            if (!loaded.contains(e.getKey())) continue;   // generated quests check their own chains
            Quest quest = e.getValue();
            List<String> missing = new ArrayList<>();
            for (var r : quest.requires()) {
                String req = r.toString();
                if (visible.containsKey(req)) continue;
                missing.add(req);
                String why;
                if (loaded.contains(req)) why = "is a main quest that \"mainQuests\": false hides";
                else if (FAILED.contains(req) || CUSTOM_FAILED.contains(req)) why = "could not be loaded (see above)";
                else {
                    String near = nearest(req, names, true);
                    why = "does not exist" + (near == null ? "" : " - did you mean " + near + "?");
                }
                JustQuests.LOG.warn("Quest {} requires {}, which {}", e.getKey(), req, why);
            }
            if (!missing.isEmpty() && quest.requires().size() - missing.size() < quest.needed()) {
                JustQuests.LOG.warn("Quest {} can never be unlocked until that is fixed", e.getKey());
            }
        }
        items(ITEMS);
        items(CUSTOM_ITEMS);
    }

    private static void items(Map<String, List<String>> found) {
        for (Map.Entry<String, List<String>> e : found.entrySet()) {
            for (String item : new java.util.LinkedHashSet<>(e.getValue())) {
                String hint = "";
                if (isTag(item)) hint = " - #" + item + " is an item tag: write \"#" + item + "\"";
                else if (ItemMatcher.fluid(item)) hint = " - " + item + " is a fluid, not an item (the JustQuests Create Addon counts fluids from its mixer with \"fluid\")";
                JustQuests.LOG.warn("{}: unknown item {} (is its mod installed?) - goals with it never count{}", e.getKey(), item, hint);
            }
        }
    }

    private static boolean isTag(String id) {
        try {
            return !ItemMatcher.parse("#" + id).items().isEmpty();
        } catch (RuntimeException e) {
            return false;
        }
    }

    /**
     * The closest of the options, or null: a few letters off ("enther" for "enter", a "." for a "/"), or for quest
     * ids the same name in another folder ("exploration/05_diamond_armor" for "beginning/11_diamond_armor").
     */
    static String nearest(String wrong, Collection<String> options, boolean ids) {
        String best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (String o : options) {
            int d = distance(wrong, o);
            if (d < bestDistance) {
                bestDistance = d;
                best = o;
            }
        }
        // ids are long and share a lot: a fifth of them may differ; a field name a few letters ("ammount")
        int allowed = ids ? Math.max(2, wrong.length() / 5) : wrong.length() >= 6 ? 3 : 2;
        if (best != null && bestDistance <= allowed) return best;
        if (!ids) return null;
        String stem = stem(wrong);
        if (stem.length() < 4) return null;
        for (String o : options) if (stem(o).equals(stem)) return o;
        return null;
    }

    /** "justquests:exploration/05_diamond_armor" -> "diamond_armor". */
    private static String stem(String id) {
        String s = id.substring(Math.max(id.lastIndexOf('/'), id.lastIndexOf(':')) + 1);
        int i = 0;
        while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
        return i > 0 && i < s.length() && s.charAt(i) == '_' ? s.substring(i + 1) : s;
    }

    /** Levenshtein distance. */
    private static int distance(String a, String b) {
        int[] prev = new int[b.length() + 1], cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int sub = prev[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1);
                cur[j] = Math.min(sub, Math.min(prev[j] + 1, cur[j - 1] + 1));
            }
            int[] t = prev;
            prev = cur;
            cur = t;
        }
        return prev[b.length()];
    }
}
