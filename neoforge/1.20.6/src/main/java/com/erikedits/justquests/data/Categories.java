package com.erikedits.justquests.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * 0.7.2 (#21): what a pack says about its categories - an item as the icon (no resource pack needed), a name in
 * several languages and the place in the quest book. A map of category ids, in a datapack as
 * data/&lt;namespace&gt;/justquests/categories.json, in custom-quests.json and the files of the quests folder as
 * their "categories" section:
 * <pre>{ "technology": { "icon": "minecraft:redstone", "name": {"en_us": "Technology", "de_de": "Technik"}, "sort": 1 } }</pre>
 * Every part is optional. The custom files win over the datapacks, a later datapack namespace over an earlier one,
 * part by part. A resource pack's own picture (icons/categories/&lt;id&gt;.png) still wins over the item.
 */
public final class Categories {
    private Categories() {}

    /** One category; a part a pack does not set is null. */
    public static final class Def {
        public final String icon;
        public final JsonElement name;
        public final Integer sort;
        /** The file it comes from, for the log. */
        public final String where;

        Def(String icon, JsonElement name, Integer sort, String where) {
            this.icon = icon;
            this.name = name;
            this.sort = sort;
            this.where = where;
        }

        /** This one, with the parts it lacks taken from the one under it. */
        Def over(Def under) {
            return new Def(icon != null ? icon : under.icon, name != null ? name : under.name, sort != null ? sort : under.sort, where);
        }
    }

    private static Map<String, Def> datapack = new HashMap<>(), custom = new HashMap<>();
    /** Both, merged (made again when either changes). */
    private static volatile Map<String, Def> merged = new TreeMap<>();

    /** Lower "sort" first, then by id; a category without a sort counts as 0. */
    public static final Comparator<String> ORDER = Comparator.comparingInt(Categories::sort).thenComparing(String.CASE_INSENSITIVE_ORDER);
    /** The maps being read (a reload builds new ones, the book keeps the old ones until they are done). */
    private static Map<String, Def> readingDatapack = new HashMap<>(), readingCustom = new HashMap<>();

    public static synchronized void beginDatapack() {
        readingDatapack = new HashMap<>();
    }

    /** One data/&lt;namespace&gt;/justquests/categories.json; "where" names it in the log. */
    public static void readDatapack(String where, JsonElement json) {
        Map<String, Def> into;
        synchronized (Categories.class) {
            into = readingDatapack;
        }
        read(where, json, into);
    }

    public static synchronized void endDatapack() {
        datapack = readingDatapack;
        merge();
    }

    public static synchronized void beginCustom() {
        readingCustom = new HashMap<>();
    }

    /** The "categories" section of custom-quests.json or of a file of the quests folder. */
    public static void readCustom(String where, JsonElement json) {
        Map<String, Def> into;
        synchronized (Categories.class) {
            into = readingCustom;
        }
        read(where, json, into);
    }

    public static synchronized void endCustom() {
        custom = readingCustom;
        merge();
    }

    private static void read(String where, JsonElement json, Map<String, Def> into) {
        if (!json.isJsonObject()) {
            QuestCheck.warn(where + ": the categories must be an object of category ids, like {\"technology\": {\"icon\": \"minecraft:redstone\"}}");
            return;
        }
        for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
            String id = e.getKey();
            if (id.startsWith("_")) continue;   // notes
            String what = "Category " + id + " (" + where + ")";
            if (!e.getValue().isJsonObject()) {
                QuestCheck.warn(what + ": must be an object like {\"icon\": \"minecraft:redstone\"}");
                continue;
            }
            JsonObject o = e.getValue().getAsJsonObject();
            QuestCheck.category(what, o);
            JsonElement i = o.get("icon"), n = o.get("name"), s = o.get("sort");
            String icon = i != null && i.isJsonPrimitive() && !i.getAsString().trim().isEmpty() ? i.getAsString().trim() : null;
            JsonElement name = n != null && (n.isJsonPrimitive() || n.isJsonObject()) ? n : null;
            Integer sort = s != null && s.isJsonPrimitive() && s.getAsJsonPrimitive().isNumber() ? s.getAsInt() : null;
            Def def = new Def(icon, name, sort, where);
            Def before = into.get(id);
            into.put(id, before == null ? def : def.over(before));
        }
    }

    private static void merge() {
        Map<String, Def> out = new TreeMap<>(datapack);
        for (Map.Entry<String, Def> e : custom.entrySet()) {
            Def under = out.get(e.getKey());
            out.put(e.getKey(), under == null ? e.getValue() : e.getValue().over(under));
        }
        merged = java.util.Collections.unmodifiableMap(out);
    }

    /** Every category a pack says something about, by id; the custom files over the datapacks. */
    public static Map<String, Def> all() {
        return merged;
    }

    /** The category's "sort", else 0. */
    public static int sort(String category) {
        Def d = merged.get(category);
        return d == null || d.sort == null ? 0 : d.sort;
    }

    /** The name a pack gives the category in this language (null: its default), or null. */
    public static String name(String category, String lang) {
        Def d = all().get(category);
        if (d == null || d.name == null) return null;
        String text = LocalizedText.CODEC.parse(JsonOps.INSTANCE, d.name).result()
            .map(t -> t.get(lang == null ? LocalizedText.DEFAULT_LANG : lang)).orElse("");
        return text.trim().isEmpty() ? null : text;
    }

    /** For the quest book: { id: { "icon", "name", "sort" } }, only the parts a pack sets. */
    public static JsonObject json() {
        JsonObject out = new JsonObject();
        for (Map.Entry<String, Def> e : all().entrySet()) {
            Def d = e.getValue();
            JsonObject o = new JsonObject();
            if (d.icon != null) o.addProperty("icon", d.icon);
            if (d.name != null) o.add("name", d.name);
            if (d.sort != null) o.addProperty("sort", d.sort);
            out.add(e.getKey(), o);
        }
        return out;
    }
}
