package com.erikedits.justquests.plugin.quest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.Bukkit;
import org.bukkit.World;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.logging.Logger;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * All quests the plugin knows, from four places:
 * <ul>
 *   <li>the quests bundled in the jar (the mod's main quests),</li>
 *   <li>quest datapacks in the main world's datapacks folder (data/&lt;ns&gt;/justquests/quests/),</li>
 *   <li>custom quests: plugins/JustQuests/custom-quests.json (the mod's format) and every .json in
 *       plugins/JustQuests/quests/ (sub-folders too, any names): a file that is one quest gets its path
 *       as id, any other file is read like custom-quests.json (0.6.0); they reload by themselves when saved,</li>
 *   <li>generated quests (own namespace).</li>
 * </ul>
 * Custom quests override bundled and datapack quests with the same id. The main-quest switch hides
 * the bundled quests only, as in the mod; datapack quests stay.
 */
public final class QuestRegistry {
    private static final String DATAPACK_DIR = "justquests/quests/";

    private final Logger log;
    private final File jar;
    private final Path dataFolder;
    private final BooleanSupplier mainQuests;

    private Map<String, Quest> bundled = Map.of();
    private Map<String, Quest> datapack = Map.of();
    private Map<String, Quest> custom = Map.of();
    private Map<String, Quest> generated = Map.of();
    private long customStamp = Long.MIN_VALUE;
    /** The categories of the datapacks being read (0.7.2, #21). */
    private Map<String, Categories.Def> packCategories = new HashMap<>();

    public QuestRegistry(Logger log, File jar, Path dataFolder, BooleanSupplier mainQuests) {
        this.log = log;
        this.jar = jar;
        this.dataFolder = dataFolder;
        this.mainQuests = mainQuests;
    }

    public void loadAll() {
        bundled = loadBundled();
        datapack = loadDatapacks();
        reloadCustom();
        log.info("Loaded " + bundled.size() + " bundled, " + datapack.size() + " datapack and " + custom.size() + " custom quest(s)"
            + (Categories.count() > 0 ? ", " + Categories.count() + " category description(s)" : ""));
    }

    public void setGenerated(Map<String, Quest> quests) {
        generated = Map.copyOf(quests);
    }

    /** All visible quests: custom over datapack over bundled (only while main quests are on), plus generated. */
    public Map<String, Quest> all() {
        Map<String, Quest> merged = new HashMap<>();
        if (mainQuests.getAsBoolean()) merged.putAll(bundled);
        merged.putAll(datapack);
        merged.putAll(custom);
        merged.putAll(generated);
        return Collections.unmodifiableMap(merged);
    }

    public Quest get(String id) {
        Quest q = custom.get(id);
        if (q != null) return q;
        q = datapack.get(id);
        if (q != null) return q;
        if (mainQuests.getAsBoolean()) {
            q = bundled.get(id);
            if (q != null) return q;
        }
        return generated.get(id);
    }

    /** Ids of the datapack quests (0.6.2: the server's namespaces for its Discord). */
    public java.util.Set<String> datapackIds() {
        return Collections.unmodifiableSet(datapack.keySet());
    }

    /** Ids of the quests of custom-quests.json and the quests folder. */
    public java.util.Set<String> customIds() {
        return Collections.unmodifiableSet(custom.keySet());
    }

    /** Every quest permission node, for registering them with the server. */
    public java.util.Set<String> permissions() {
        java.util.Set<String> out = new java.util.TreeSet<>();
        for (Map<String, Quest> map : java.util.List.of(bundled, datapack, custom, generated)) {
            for (Quest q : map.values()) {
                if (q.permission() != null) out.add(q.permission());
            }
        }
        return out;
    }

    // --- bundled -----------------------------------------------------------------------------

    private Map<String, Quest> loadBundled() {
        Map<String, Quest> out = new LinkedHashMap<>();
        try (ZipFile zip = new ZipFile(jar)) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry e = entries.nextElement();
                String name = e.getName();
                if (e.isDirectory() || !name.startsWith("quests/") || !name.endsWith(".json")) continue;
                String id = "justquests:" + name.substring("quests/".length(), name.length() - 5);
                try (InputStream in = zip.getInputStream(e)) {
                    add(out, id, in, "bundled " + name);
                }
            }
        } catch (IOException e) {
            log.severe("Could not read the bundled quests: " + e.getMessage());
        }
        return out;
    }

    // --- datapacks ---------------------------------------------------------------------------

    private Map<String, Quest> loadDatapacks() {
        Map<String, Quest> out = new LinkedHashMap<>();
        packCategories = new HashMap<>();
        Categories.setDatapack(packCategories);
        if (Bukkit.getWorlds().isEmpty()) return out;
        World main = Bukkit.getWorlds().get(0);
        File packs = new File(main.getWorldFolder(), "datapacks");
        File[] list = packs.listFiles();
        if (list == null) return out;
        java.util.Arrays.sort(list);
        for (File pack : list) {
            try {
                if (pack.isDirectory()) readPackFolder(pack.toPath(), out);
                else if (pack.getName().endsWith(".zip")) readPackZip(pack, out);
            } catch (IOException e) {
                log.warning("Could not read datapack " + pack.getName() + ": " + e.getMessage());
            }
        }
        Categories.setDatapack(packCategories);
        return out;
    }

    private void readPackFolder(Path pack, Map<String, Quest> out) throws IOException {
        Path data = pack.resolve("data");
        if (!Files.isDirectory(data)) return;
        try (Stream<Path> files = Files.walk(data)) {
            for (Path p : (Iterable<Path>) files::iterator) {
                String rel = data.relativize(p).toString().replace('\\', '/');
                if (categoriesFile(rel) && Files.isRegularFile(p)) {
                    try (InputStream in = Files.newInputStream(p)) {
                        readCategories(pack.getFileName() + "/data/" + rel, in);
                    }
                    continue;
                }
                String id = datapackId(rel);
                if (id == null || !Files.isRegularFile(p) || QuestFields.inBackup(id.substring(id.indexOf(':') + 1))) continue;
                try (InputStream in = Files.newInputStream(p)) {
                    add(out, id, in, pack.getFileName() + "/data/" + rel);
                }
            }
        }
    }

    private void readPackZip(File pack, Map<String, Quest> out) throws IOException {
        try (ZipFile zip = new ZipFile(pack)) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry e = entries.nextElement();
                if (e.isDirectory() || !e.getName().startsWith("data/")) continue;
                if (categoriesFile(e.getName().substring("data/".length()))) {
                    try (InputStream in = zip.getInputStream(e)) {
                        readCategories(pack.getName() + "/" + e.getName(), in);
                    }
                    continue;
                }
                String id = datapackId(e.getName().substring("data/".length()));
                if (id == null || QuestFields.inBackup(id.substring(id.indexOf(':') + 1))) continue;
                try (InputStream in = zip.getInputStream(e)) {
                    add(out, id, in, pack.getName() + "/" + e.getName());
                }
            }
        }
    }

    /** "ns/justquests/categories.json" (0.7.2, #21). */
    private static boolean categoriesFile(String rel) {
        int slash = rel.indexOf('/');
        return slash > 0 && rel.substring(slash + 1).equals("justquests/categories.json");
    }

    private void readCategories(String where, InputStream in) {
        try {
            Categories.read(where, JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)), packCategories, log);
        } catch (RuntimeException e) {
            log.warning(where + " could not be read: " + e.getMessage());
        }
    }

    /** "ns/justquests/quests/path.json" -> "ns:path", else null. */
    private static String datapackId(String rel) {
        int slash = rel.indexOf('/');
        if (slash <= 0 || !rel.endsWith(".json")) return null;
        String rest = rel.substring(slash + 1);
        if (!rest.startsWith(DATAPACK_DIR)) return null;
        return (rel.substring(0, slash) + ":" + rest.substring(DATAPACK_DIR.length(), rest.length() - 5)).toLowerCase(Locale.ROOT);
    }

    // --- custom ------------------------------------------------------------------------------

    private Path customFile() {
        return dataFolder.resolve("custom-quests.json");
    }

    private Path questFolder() {
        return dataFolder.resolve("quests");
    }

    /** Called every few seconds: reloads the custom quests when one of their files changed. */
    public boolean checkCustom() {
        if (stamp() == customStamp) return false;
        reloadCustom();
        return true;
    }

    private long stamp() {
        long s = 0;
        try {
            Path f = customFile();
            if (Files.exists(f)) s = 31 * s + Files.getLastModifiedTime(f).toMillis();
            Path dir = questFolder();
            if (Files.isDirectory(dir)) {
                try (Stream<Path> files = Files.walk(dir)) {
                    for (Path p : (Iterable<Path>) files::iterator) {
                        if (p.toString().endsWith(".json")) s = 31 * s + Files.getLastModifiedTime(p).toMillis() + p.hashCode();
                    }
                }
            }
        } catch (IOException ignored) {
            // try again on the next check
        }
        return s;
    }

    public int reloadCustom() {
        customStamp = stamp();
        Map<String, Quest> out = new LinkedHashMap<>();
        Map<String, Categories.Def> categories = new HashMap<>();
        Path file = customFile();
        if (Files.exists(file)) {
            try {
                JsonElement root = JsonParser.parseString(Files.readString(file));
                if (root.isJsonObject()) {
                    for (Map.Entry<String, JsonElement> e : root.getAsJsonObject().entrySet()) {
                        String key = e.getKey();
                        if (key.startsWith("_") || !e.getValue().isJsonObject()) continue;
                        if (key.equals("categories") && !e.getValue().getAsJsonObject().has("objectives")) {
                            Categories.read("custom-quests.json", e.getValue(), categories, log);   // 0.7.2 (#21)
                            continue;
                        }
                        JsonObject obj = e.getValue().getAsJsonObject();
                        // blank template slots (no objectives) are skipped silently
                        if (!obj.has("objectives") || obj.getAsJsonArray("objectives").isEmpty()) continue;
                        String id = (key.contains(":") ? key : "justquests:" + key).toLowerCase(Locale.ROOT);
                        add(out, id, obj, "custom-quests.json");
                    }
                }
            } catch (Exception e) {
                log.severe("Could not read custom-quests.json: " + e.getMessage());
            }
        }
        Path dir = questFolder();
        if (Files.isDirectory(dir)) {
            try (Stream<Path> files = Files.walk(dir).sorted()) {
                for (Path p : (Iterable<Path>) files::iterator) {
                    if (!Files.isRegularFile(p) || !p.toString().endsWith(".json")) continue;
                    String rel = dir.relativize(p).toString().replace('\\', '/');
                    if (QuestFields.inBackup(rel)) continue;   // 0.6.4: our backup copies are not quests
                    // any file name works: "Meine Quest.json" is justquests:meine_quest (0.6.1)
                    String id = "justquests:" + fileId(rel.substring(0, rel.length() - 5));
                    JsonObject json;
                    try (InputStream in = Files.newInputStream(p)) {
                        json = read(in);
                    } catch (RuntimeException e) {
                        log.warning("quests/" + rel + " skipped: not valid JSON (" + e.getMessage() + ")");
                        continue;
                    }
                    if (json.has("objectives")) {
                        add(out, id, json, "quests/" + rel);   // one quest: its path is its id
                        continue;
                    }
                    // 0.6.0: a file like custom-quests.json, with many quests
                    for (Map.Entry<String, JsonElement> e : json.entrySet()) {
                        String key = e.getKey();
                        if (key.startsWith("_") || key.equals("badges") || key.equals("pack") || !e.getValue().isJsonObject()) continue;
                        if (key.equals("categories") && !e.getValue().getAsJsonObject().has("objectives")) {
                            Categories.read("quests/" + rel, e.getValue(), categories, log);   // 0.7.2 (#21)
                            continue;
                        }
                        JsonObject obj = e.getValue().getAsJsonObject();
                        if (!obj.has("objectives") || obj.getAsJsonArray("objectives").isEmpty()) continue;
                        String qid = (key.contains(":") ? key : "justquests:" + key).toLowerCase(Locale.ROOT);
                        if (out.containsKey(qid)) log.warning("Quest " + qid + " is in more than one file, quests/" + rel + " wins");
                        add(out, qid, obj, "quests/" + rel);
                    }
                }
            } catch (IOException e) {
                log.severe("Could not read the quests folder: " + e.getMessage());
            }
        }
        custom = out;
        Categories.setCustom(categories);
        return out.size();
    }

    /** A file's path as a quest id: lower case, umlauts spelled out, anything else an id can't hold becomes "_". */
    static String fileId(String path) {
        StringBuilder b = new StringBuilder();
        for (char c : path.toLowerCase(Locale.ROOT).toCharArray()) {
            switch (c) {
                case '\u00e4' -> b.append("ae");
                case '\u00f6' -> b.append("oe");
                case '\u00fc' -> b.append("ue");
                case '\u00df' -> b.append("ss");
                default -> b.append((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '/' || c == '.' || c == '_' || c == '-' ? c : '_');
            }
        }
        return b.toString();
    }

    // --- shared ------------------------------------------------------------------------------

    private static JsonObject read(InputStream in) {
        JsonElement e = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        if (!e.isJsonObject()) throw new IllegalArgumentException("not a JSON object");
        return e.getAsJsonObject();
    }

    private void add(Map<String, Quest> into, String id, JsonObject json, String where) {
        try {
            into.put(id, Quest.parse(id, QuestFields.withoutNulls(json).getAsJsonObject()));   // 0.6.4: null = not set
        } catch (RuntimeException e) {
            log.warning("Quest " + id + " (" + where + ") skipped: " + e.getMessage());
        }
    }

    private void add(Map<String, Quest> into, String id, InputStream in, String where) {
        JsonObject json;
        try {
            json = read(in);
        } catch (RuntimeException e) {
            log.warning("Quest " + id + " (" + where + ") skipped: not valid JSON (" + e.getMessage() + ")");
            return;
        }
        add(into, id, json, where);
    }
}
