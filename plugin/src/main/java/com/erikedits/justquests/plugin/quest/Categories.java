package com.erikedits.justquests.plugin.quest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.bukkit.Material;
import org.bukkit.Registry;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * 0.7.2 (#21): what a pack says about its categories, as in the mod - an item as the icon, a name in several
 * languages and the place in the menus. A map of category ids, in a datapack as data/&lt;namespace&gt;/justquests/categories.json,
 * in custom-quests.json and the files of the quests folder as their "categories" section:
 * <pre>{ "technology": { "icon": "minecraft:redstone", "name": {"en_us": "Technology", "de_de": "Technik"}, "sort": 1 } }</pre>
 * Every part is optional; the custom files win over the datapacks, part by part.
 */
public final class Categories {
    private Categories() {}

    private static final List<String> FIELDS = List.of("icon", "name", "sort");

    /** One category; a part a pack does not set is null. */
    public record Def(Material icon, LocalizedText name, Integer sort) {
        Def over(Def under) {
            return new Def(icon != null ? icon : under.icon, name != null ? name : under.name, sort != null ? sort : under.sort);
        }
    }

    private static volatile Map<String, Def> datapack = Map.of(), custom = Map.of();

    /** Lower "sort" first, then by id; categories without a sort count as 0. */
    public static final Comparator<String> ORDER = Comparator.comparingInt(Categories::sort).thenComparing(String.CASE_INSENSITIVE_ORDER);

    static void setDatapack(Map<String, Def> map) {
        datapack = Map.copyOf(map);
    }

    static void setCustom(Map<String, Def> map) {
        custom = Map.copyOf(map);
    }

    /** Reads one categories map into "into" (a later one wins); problems go to the log. */
    static void read(String where, JsonElement json, Map<String, Def> into, Logger log) {
        if (!json.isJsonObject()) {
            log.warning(where + ": the categories must be an object of category ids, like {\"technology\": {\"icon\": \"minecraft:redstone\"}}");
            return;
        }
        for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
            String id = e.getKey();
            if (id.startsWith("_")) continue;
            String what = "Category " + id + " (" + where + ")";
            if (!e.getValue().isJsonObject()) {
                log.warning(what + ": must be an object like {\"icon\": \"minecraft:redstone\"}");
                continue;
            }
            JsonObject o = e.getValue().getAsJsonObject();
            for (String key : o.keySet()) {
                if (!key.startsWith("_") && !FIELDS.contains(key)) log.warning(what + ": unknown field \"" + key + "\" is ignored (icon, name, sort)");
            }
            Material icon = null;
            if (o.has("icon") && o.get("icon").isJsonPrimitive()) {
                String text = o.get("icon").getAsString().trim();
                int cut = text.indexOf('[');
                if (cut < 0) cut = text.indexOf('{');
                icon = Registry.MATERIAL.get(Matchers.key(cut >= 0 ? text.substring(0, cut) : text));
                if (icon == null || !icon.isItem()) {
                    log.warning(what + ": icon \"" + text + "\" is not an item (is its mod installed?)");
                    icon = null;
                }
            }
            LocalizedText name = null;
            if (o.has("name") && (o.get("name").isJsonPrimitive() || o.get("name").isJsonObject())) name = LocalizedText.parse(o.get("name"));
            Integer sort = null;
            if (o.has("sort")) {
                if (o.get("sort").isJsonPrimitive() && o.get("sort").getAsJsonPrimitive().isNumber()) sort = o.get("sort").getAsInt();
                else log.warning(what + ": sort must be a number (lower comes first)");
            }
            Def def = new Def(icon, name, sort);
            Def before = into.get(id);
            into.put(id, before == null ? def : def.over(before));
        }
    }

    /** What the packs say about the category, or null. */
    public static Def get(String category) {
        Def c = custom.get(category), d = datapack.get(category);
        if (c == null) return d;
        return d == null ? c : c.over(d);
    }

    /** The category's item, or null (then its first quest's). */
    public static Material icon(String category) {
        Def d = get(category);
        return d == null ? null : d.icon();
    }

    public static int sort(String category) {
        Def d = get(category);
        return d == null || d.sort() == null ? 0 : d.sort();
    }

    /** The name a pack gives the category in this language, or null. */
    public static String name(String category, String lang) {
        Def d = get(category);
        if (d == null || d.name() == null) return null;
        String text = d.name().get(lang);
        return text == null || text.isBlank() ? null : text;
    }

    /** How many categories the packs describe, for the log. */
    static int count() {
        Map<String, Def> all = new HashMap<>(datapack);
        all.putAll(custom);
        return all.size();
    }
}
