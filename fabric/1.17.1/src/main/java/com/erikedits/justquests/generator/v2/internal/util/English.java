package com.erikedits.justquests.generator.v2.internal.util;

import java.util.Locale;
import java.util.Set;

/** Tiny English helpers for generated text: plurals, articles, casing. */
public final class English {
    /** Last words that are mass nouns or invariant plurals ("24 raw iron", "8 sheep"). */
    private static final Set<String> INVARIANT = new java.util.HashSet<>(java.util.Arrays.asList("iron", "gold", "copper", "coal", "cobblestone", "dirt", "sand",
        "gravel", "clay", "wheat", "kelp", "bamboo", "cane", "beef", "mutton", "cod", "salmon", "dust",
        "lazuli", "quartz", "netherrack", "stone", "deepslate", "gunpowder", "leather", "string", "wool", "snow", "ice",
        "obsidian", "bread", "rice", "straw", "glass", "terracotta", "basalt", "blackstone", "tuff", "calcite", "andesite",
        "granite", "diorite", "sandstone", "sugar", "dough", "ore", "sheep", "fish", "silverfish", "debris", "scrap",
        "wart", "meal", "cocoa", "pasta", "stew", "soup", "cider", "juice", "milk", "honey", "slime", "moss", "mud",
        "concrete", "powder", "chocolate", "tea", "custard", "salad", "bacon", "ham", "limestone", "asurine",
        "crimsite", "ochrum", "veridium", "scoria", "scorchia", "zinc", "brass", "cabbage", "chicken", "rabbit", "squid",
        "cheesecake", "compost", "soil", "grass", "purpur", "prismarine", "shrub", "cactus", "seagrass", "coral",
        "firewood", "flesh", "ink", "wood", "alloy", "meat", "sulfur", "paper", "flint", "charcoal", "fruit", "cream",
        "scaffolding", "tnt", "lava", "water", "netherite", "ratatouille", "osmium", "tin", "uranium", "venison",
        "liveroot", "ironwood", "meef", "sculk", "nylium", "lichen", "steel"));
    /** Invariant entity plurals ("8 sheep"). */
    private static final Set<String> INVARIANT_ENTITY = Set.of("sheep", "fish", "cod", "salmon", "squid", "silverfish",
        "bison", "deer", "moose", "drowned", "bogged");

    private English() {
    }

    /** Longest host-supplied display name that is used as is; longer names fall back to the id. */
    public static final int MAX_HOST_NAME = 40;
    private static final java.util.regex.Pattern TRANSLATION_KEY =
        java.util.regex.Pattern.compile("[a-z0-9_]+(\\.[a-z0-9_]+){2,}");

    /**
     * Cleans a display name supplied by the host: strips legacy formatting codes, control
     * characters and template braces and collapses whitespace. Returns null when nothing usable is
     * left, when the name is too long, or when it is an untranslated key such as
     * {@code item.examplemod.widget} (the caller then prettifies the id instead).
     *
     * @param raw name as reported by the host, may be null
     * @return cleaned name or null
     */
    public static String cleanHostName(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.replaceAll("\u00a7.?", "")
            .replaceAll("[\\p{Cntrl}{}<>\\[\\]]", " ")
            .replaceAll("\\s+", " ")
            .trim();
        if (s.isEmpty() || s.length() > MAX_HOST_NAME || TRANSLATION_KEY.matcher(s).matches()) {
            return null;
        }
        return s;
    }

    /** Plural of an item/block display name, keeping mass nouns unchanged. Works on the last word. */
    public static String plural(String name) {
        return plural(name, false);
    }

    /**
     * Plural of a display name. Entities ignore the item mass-noun list ("8 chickens" but "8 raw chicken").
     *
     * @param name   display name
     * @param entity true for mobs/animals
     * @return plural form
     */
    public static String plural(String name, boolean entity) {
        if (name == null || name.isEmpty()) {
            return name;
        }
        // 0.6.5: "lily of the valley" -> "lilies of the valley", "block of iron" -> "blocks of iron"
        int of = name.indexOf(" of ");
        if (of < 0) {
            of = name.indexOf(" o' ");
        }
        if (of > 0) {
            return plural(name.substring(0, of), entity) + name.substring(of);
        }
        int sp = name.lastIndexOf(' ');
        String head = sp < 0 ? "" : name.substring(0, sp + 1);
        String last = sp < 0 ? name : name.substring(sp + 1);
        String lower = last.toLowerCase(Locale.ROOT);
        boolean invariant = entity ? INVARIANT_ENTITY.contains(lower) : INVARIANT.contains(lower);
        if (invariant || lower.endsWith("s") && !lower.endsWith("ss") && !lower.endsWith("us")) {
            return name;
        }
        String out;
        if (lower.endsWith("fungus")) {
            out = last.substring(0, last.length() - 2) + "i";
        } else if (lower.endsWith("man")) {
            out = last.substring(0, last.length() - 3) + keepCase(last, "men");
        } else if (lower.endsWith("f") && (lower.endsWith("lf") || lower.endsWith("af") || lower.endsWith("rf"))) {
            out = last.substring(0, last.length() - 1) + "ves";
        } else if (lower.endsWith("fe")) {
            out = last.substring(0, last.length() - 2) + "ves";
        } else if (lower.endsWith("y") && lower.length() > 1 && "aeiou".indexOf(lower.charAt(lower.length() - 2)) < 0) {
            out = last.substring(0, last.length() - 1) + "ies";
        } else if (lower.endsWith("ato")) {
            out = last + "es";
        } else if (lower.endsWith("s") || lower.endsWith("x") || lower.endsWith("z") || lower.endsWith("ch")
            || lower.endsWith("sh")) {
            out = last + "es";
        } else {
            out = last + "s";
        }
        return head + out;
    }

    private static String keepCase(String word, String suffix) {
        return word.isEmpty() || Character.isLowerCase(word.charAt(word.length() - 1)) ? suffix : suffix.toUpperCase(Locale.ROOT);
    }

    /** Mass nouns that take no "a": one of them is "1 gunpowder", not "a gunpowder" (0.6.5). */
    private static final Set<String> NO_ARTICLE;

    static {
        Set<String> s = new java.util.HashSet<>(INVARIANT);
        s.removeAll(Set.of("porkchop", "cod", "salmon", "sheep", "fish", "silverfish", "chicken", "rabbit", "squid",
            "cabbage", "cheesecake", "salad", "cactus", "shrub", "coral", "steak", "ham", "stew", "soup", "cider", "juice",
            "tea", "custard"));
        NO_ARTICLE = Set.copyOf(s);
    }

    /** Last words of things that come in pairs ("a pair of diamond boots"). */
    private static final Set<String> PAIRS = Set.of("boots", "leggings", "shears");
    /** Last words of food served in a bowl ("3 bowls of mushroom stew"). */
    private static final Set<String> BOWLS = Set.of("stew", "soup");

    /**
     * An amount of a thing in a sentence (0.6.5): "a wolf", "16 wolves", "a pair of diamond boots", "3 bowls of
     * rabbit stew", "one gunpowder" (a mass noun takes no "a").
     *
     * @param singular the name in a sentence (lower case), one of them
     * @param plural   the plural in a sentence
     * @param count    how many
     * @return the words for the amount and the thing
     */
    public static String counted(String singular, String plural, int count) {
        String last = lastWord(singular);
        if (PAIRS.contains(last)) {
            return count == 1 ? "a pair of " + singular : count + " pairs of " + singular;
        }
        if (BOWLS.contains(last)) {
            return count == 1 ? "a bowl of " + singular : count + " bowls of " + singular;
        }
        if (count == 1) {
            // "one netherite scrap", "one emerald ore": a mass noun takes no "a"
            return NO_ARTICLE.contains(last) ? "one " + singular : withArticle(singular);
        }
        return count + " " + plural;
    }

    private static String lastWord(String s) {
        if (s == null) {
            return "";
        }
        String t = s.trim();
        int of = t.indexOf(" of ");
        if (of > 0) {
            t = t.substring(0, of);
        }
        int sp = t.lastIndexOf(' ');
        return (sp < 0 ? t : t.substring(sp + 1)).toLowerCase(Locale.ROOT);
    }

    /** "a wolf" / "an ocelot". */
    public static String withArticle(String noun) {
        if (noun == null || noun.isEmpty()) {
            return noun;
        }
        char c = Character.toLowerCase(noun.charAt(0));
        return ("aeiou".indexOf(c) >= 0 ? "an " : "a ") + noun;
    }

    /** Lower-cases a display name for use mid-sentence, keeping proper nouns (Nether, End, Overworld). */
    public static String inSentence(String name) {
        if (name == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (String w : name.split(" ")) {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            if (w.equals("Nether") || w.equals("End") || w.equals("Overworld") || w.equals("TNT") || w.startsWith("O'")
                || w.length() > 1 && Character.isUpperCase(w.charAt(1))) {
                sb.append(w);
            } else {
                sb.append(w.toLowerCase(Locale.ROOT));
            }
        }
        return sb.toString();
    }

    /** Upper-cases the first character. */
    public static String capitalize(String s) {
        return s == null || s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }

    /** Title Case for every word. */
    public static String titleCase(String s) {
        if (s == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (String w : s.split(" ")) {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(capitalize(w));
        }
        return sb.toString();
    }
}
