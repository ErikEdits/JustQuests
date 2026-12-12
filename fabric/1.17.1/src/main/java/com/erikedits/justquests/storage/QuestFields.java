package com.erikedits.justquests.storage;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * 0.6.4: writes the fields a quest doesn't have yet into its quest file, each as null ("count_earlier": null),
 * so quest makers see every field they can fill in. null means "not set": the quest reads exactly as before.
 * It runs once after each update (and with /quest fields), only on loose .json files in quests folders (never
 * in jars or zips) and never on generated quests.
 * <p>
 * Before it writes, everything in that quests folder is copied to quests/backup/&lt;version&gt;_&lt;time&gt;/.
 * Afterwards every changed file is read again: it must read exactly like the original (apart from the new
 * nulls) and every quest in it must still load, or the file is put back. A backup whose check came out clean
 * is deleted after 3 days. Only the text is added to: the rest of a file (order, spacing, line endings,
 * comments) stays as it was. The same file is in the mod and in the plugin.
 */
public final class QuestFields {
    private QuestFields() {}

    /** The section in config/justquests.json (mod) or config.yml (plugin). */
    public static final String SECTION = "questFileFields";
    /** The folder in each quests folder that holds the backups. */
    public static final String BACKUP = "backup";
    /**
     * What a backup folder holds about itself (JSON); only folders with it are ours. Not .json, or the game would
     * try to read it as a quest of a datapack.
     */
    public static final String INFO = "backup-info.txt";
    private static final long KEEP_MS = 3L * 24 * 60 * 60 * 1000;
    /** Bigger files are left as they are (about 18 000 quests in one file). */
    private static final long MAX_BYTES = 16L * 1024 * 1024;
    /** Deeper nested JSON is left as it is (a quest file is about 6 levels deep). */
    private static final int MAX_DEPTH = 128;
    /** backup/&lt;version&gt;_&lt;yyyy-MM-dd_HH-mm-ss&gt;: lower case, so a datapack's backup copies stay valid ids. */
    private static final Pattern RUN = Pattern.compile("[a-z0-9._-]*_\\d{4}-\\d{2}-\\d{2}_\\d{2}-\\d{2}-\\d{2}(-\\d+)?");
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    // ---- the fields

    /** The fields of a quest, all optional, in the order the quest format lists them. */
    public static final List<String> QUEST = List.of("description", "category", "mode", "requires", "repeatable",
        "cooldown_hours", "sort", "icon", "permission", "team", "requires_min", "reset_on_death", "auto_accept",
        "count_earlier");
    /** Fields every goal may have. */
    public static final List<String> GOAL = List.of("group", "label");
    /** The optional fields of each goal type (its required ones are there already, or it doesn't load). */
    public static final Map<String, List<String>> GOALS = new LinkedHashMap<>();
    /** The optional fields of each reward type. */
    public static final Map<String, List<String>> REWARDS = new LinkedHashMap<>();

    static {
        goal(List.of("distinct"), "collect_item", "craft_item", "smelt_item", "use_item",
            "kill_mob", "mine_block", "place_block", "tame_animal", "breed_animal");
        goal(List.of("item", "distinct"), "consume_item", "fish_item", "interact_entity", "use_block");
        goal(List.of("item", "with", "distinct"), "anvil_item");
        goal(List.of("item", "disenchant", "distinct"), "grindstone_item");
        goal(List.of("item", "distinct", "via"), "enchant_item");
        goal(List.of("potion", "item", "distinct"), "brew_potion");
        goal(List.of("item", "profession", "distinct"), "trade_villager");
        goal(List.of("item", "via", "distinct"), "cook_item");
        goal(List.of("item", "tool", "distinct"), "cut_item");
        goal(List.of("count"), "find_biome", "find_structure", "rich_soil");
        goal(List.of("dimension", "radius"), "reach_location");
        goal(List.of(), "gain_advancement", "have_item", "reach_level", "stat", "submit_item", "visit_dimension");
        REWARDS.put("justquests:effect", List.of("seconds", "amplifier"));
        REWARDS.put("justquests:title", List.of("subtitle", "fade_in", "stay", "fade_out"));
    }

    private static void goal(List<String> fields, String... types) {
        for (String t : types) GOALS.put("justquests:" + t, fields);
    }

    // ---- settings

    /**
     * What to write. enabled: once after each update (the command works either way); quest, goals, rewards:
     * which fields; skip: field names never to write.
     */
    public record Settings(boolean enabled, boolean quest, boolean goals, boolean rewards, Set<String> skip) {
        public static final Settings DEFAULT = new Settings(true, true, false, false, Set.of());

        /** From the section of config/justquests.json; missing keys keep their default. */
        public static Settings of(JsonElement section) {
            if (section == null || !section.isJsonObject()) return DEFAULT;
            JsonObject o = section.getAsJsonObject();
            Set<String> skip = new HashSet<>();
            if (o.get("skip") instanceof JsonArray a) {
                for (JsonElement e : a) if (e.isJsonPrimitive()) skip.add(e.getAsString());
            }
            return new Settings(bool(o, "enabled", true), bool(o, "quest", true), bool(o, "goals", false),
                bool(o, "rewards", false), skip);
        }

        private static boolean bool(JsonObject o, String key, boolean def) {
            JsonElement e = o.get(key);
            return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean() ? e.getAsBoolean() : def;
        }
    }

    /** The section as written into config/justquests.json when it is missing there. */
    public static JsonObject template() {
        JsonObject o = new JsonObject();
        o.addProperty("_help", HELP);
        o.addProperty("enabled", true);
        o.addProperty("quest", true);
        o.addProperty("goals", false);
        o.addProperty("rewards", false);
        o.add("skip", new JsonArray());
        return o;
    }

    public static final String HELP = "After each JustQuests update, fields a quest doesn't have yet are written into the "
        + "quest files of the quests folders (sub-folders and datapack folders too, never jars or zips, never "
        + "generated quests), each as null - null means not set, so nothing changes until you fill one in. "
        + "Everything is copied to backup/ in that quests folder first; the files are checked afterwards and the "
        + "backup is deleted after 3 days when all is fine. enabled: do it after updates (/quest fields does it "
        + "any time). quest: the fields of the quest itself. goals: also the fields of each goal (objective). "
        + "rewards: also the fields of each reward. skip: field names never to write, e.g. [\"permission\"].";

    // ---- running

    /** Messages for the log. */
    public interface Out {
        void info(String message);

        void warn(String message);
    }

    /** How the game reads one quest: null when it loads, else why not. */
    public interface Check {
        String problem(String key, JsonObject quest);
    }

    /**
     * One quests folder. datapack: a folder of a datapack (data/&lt;ns&gt;/justquests/quests), where each file is
     * one quest; else JustQuests' own quests folder, where a file may also hold many quests.
     */
    public record Folder(Path dir, boolean datapack, String name) {}

    /** What a run did. */
    public static final class Result {
        public int files;
        public int quests;
        public int fields;
        public final List<String> problems = new ArrayList<>();
        public final List<String> backups = new ArrayList<>();

        public String summary() {
            return fields + " field(s) added to " + quests + " quest(s) in " + files + " file(s)"
                + (problems.isEmpty() ? "" : ", " + problems.size() + " file(s) left as they were");
        }
    }

    /** Writes the missing fields into every quests folder; folders that don't exist are left out. */
    public static Result run(List<Folder> folders, Settings settings, String version, Check check, Out out) {
        Result result = new Result();
        for (Folder f : folders) {
            try {
                runFolder(f, settings, version, check, out, result);
            } catch (Exception | StackOverflowError e) {
                result.problems.add(f.name() + ": " + e);
                out.warn("Quest fields: " + f.name() + " was not changed (" + e + ")");
            }
        }
        return result;
    }

    private static void runFolder(Folder f, Settings s, String version, Check check, Out out, Result result) throws IOException {
        if (!Files.isDirectory(f.dir())) return;
        List<Path> files = jsonFiles(f.dir());
        // only the files that change are kept in memory; the others are copied into the backup from the disk
        Map<Path, byte[]> original = new LinkedHashMap<>();
        Map<Path, Plan> plans = new LinkedHashMap<>();
        List<Path> others = new ArrayList<>();
        for (Path p : files) {
            String rel = rel(f.dir(), p);
            byte[] bytes;
            try {
                long size = Files.size(p);
                if (size > MAX_BYTES) {
                    others.add(p);
                    out.info("Quest fields: left " + f.name() + "/" + rel + " as it is (" + size / (1024 * 1024)
                        + " MB, more than the " + MAX_BYTES / (1024 * 1024) + " MB it reads)");
                    continue;
                }
                bytes = Files.readAllBytes(p);
            } catch (IOException e) {
                others.add(p);
                out.warn("Quest fields: could not read " + f.name() + "/" + rel + " (" + e.getMessage() + ")");
                continue;
            }
            try {
                Plan plan = plan(bytes, f.datapack(), s);
                if (plan != null) {
                    plans.put(p, plan);
                    original.put(p, bytes);
                } else {
                    others.add(p);
                }
            } catch (RuntimeException | StackOverflowError e) {
                others.add(p);
                out.info("Quest fields: left " + f.name() + "/" + rel + " as it is (" + e.getMessage() + ")");
            }
        }
        if (plans.isEmpty()) return;

        // 1. the backup: everything in the folder, checked to be complete
        Path run = newRun(f.dir(), version);
        for (Map.Entry<Path, byte[]> e : original.entrySet()) {
            Path to = run.resolve(rel(f.dir(), e.getKey()));
            Files.createDirectories(to.getParent());
            Files.write(to, e.getValue());
            if (!Arrays.equals(Files.readAllBytes(to), e.getValue())) throw new IOException("the backup of " + rel(f.dir(), e.getKey()) + " is not complete");
        }
        for (Path p : others) {
            Path to = run.resolve(rel(f.dir(), p));
            Files.createDirectories(to.getParent());
            try {
                Files.copy(p, to, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                // a file that can't even be read stays as it is; it is not changed either
                out.warn("Quest fields: could not copy " + f.name() + "/" + rel(f.dir(), p) + " into the backup (" + e.getMessage() + ")");
                continue;
            }
            if (Files.size(to) != Files.size(p)) throw new IOException("the backup of " + rel(f.dir(), p) + " is not complete");
        }
        List<String> changed = new ArrayList<>();
        for (Path p : plans.keySet()) changed.add(rel(f.dir(), p));
        writeInfo(run, version, false, false, changed, List.of());

        // 2. write; 3. read each file again and check it, or put it back
        List<String> restored = new ArrayList<>();
        for (Map.Entry<Path, Plan> e : plans.entrySet()) {
            Path p = e.getKey();
            String rel = rel(f.dir(), p);
            String why;
            try {
                // saved by someone (an editor) since it was read: left as it is now, nothing is put back over it
                if (!Arrays.equals(Files.readAllBytes(p), original.get(p))) {
                    String now = rel + ": it changed while JustQuests was working on it, so it was left as it is";
                    restored.add(now);
                    result.problems.add(f.name() + "/" + now);
                    out.warn("Quest fields: " + f.name() + "/" + now);
                    continue;
                }
                writeAtomic(p, e.getValue().bytes);
                why = verify(Files.readAllBytes(p), original.get(p), e.getValue(), f.datapack(), check);
            } catch (Exception | StackOverflowError ex) {
                why = "could not write or check it: " + ex.getMessage();
            }
            if (why == null) {
                result.files++;
                result.quests += e.getValue().quests;
                result.fields += e.getValue().fields;
            } else {
                try {
                    writeAtomic(p, original.get(p));
                } catch (IOException ex) {
                    why += "; putting it back failed too, the original is in " + BACKUP + "/" + run.getFileName();
                }
                restored.add(rel + ": " + why);
                result.problems.add(f.name() + "/" + rel + ": " + why);
                out.warn("Quest fields: " + f.name() + "/" + rel + " was put back as it was (" + why + ")");
            }
        }
        writeInfo(run, version, true, restored.isEmpty(), changed, restored);
        result.backups.add(f.name() + "/" + BACKUP + "/" + run.getFileName());
    }

    /** The .json files of a quests folder, sub-folders too, without our backups. */
    private static List<Path> jsonFiles(Path dir) throws IOException {
        List<Path> out = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(dir)) {
            // ".json" exactly as the quest loaders read it (a "Quest.JSON" is no quest file to them)
            walk.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".json"))
                .filter(p -> !inBackup(rel(dir, p)))
                .sorted()
                .forEach(out::add);
        }
        return out;
    }

    /**
     * Whether a path in a quests folder (sub-folders with "/") is in one of our backups: backup/&lt;version&gt;_&lt;time&gt;/...
     * The quest loaders skip these, so the copies are never read as quests. A folder named backup that is
     * not ours is read as before.
     */
    public static boolean inBackup(String rel) {
        String r = rel.replace('\\', '/');
        if (!r.startsWith(BACKUP + "/")) return false;
        int next = r.indexOf('/', BACKUP.length() + 1);
        return next > 0 && RUN.matcher(r.substring(BACKUP.length() + 1, next)).matches();
    }

    private static String rel(Path dir, Path p) {
        return dir.relativize(p).toString().replace('\\', '/');
    }

    private static Path newRun(Path dir, String version) throws IOException {
        String v = version == null ? "" : version.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
        String name = v + "_" + LocalDateTime.now().format(STAMP);
        Path base = dir.resolve(BACKUP);
        Path run = base.resolve(name);
        for (int n = 2; Files.exists(run); n++) run = base.resolve(name + "-" + n);
        Files.createDirectories(run);
        return run;
    }

    private static void writeInfo(Path run, String version, boolean checked, boolean ok, List<String> changed, List<String> restored) throws IOException {
        JsonObject o = new JsonObject();
        o.addProperty("_help", "Made by JustQuests before it wrote the missing quest fields (as null) into the files "
            + "of this quests folder. It holds every file as it was. When checked and ok are true, JustQuests deletes "
            + "this folder 3 days after created; otherwise it stays until you delete it.");
        o.addProperty("version", version);
        o.addProperty("created", System.currentTimeMillis());
        o.addProperty("checked", checked);
        o.addProperty("ok", ok);
        JsonArray c = new JsonArray();
        changed.forEach(c::add);
        o.add("changed", c);
        JsonArray r = new JsonArray();
        restored.forEach(r::add);
        o.add("put_back", r);
        Path info = run.resolve(INFO);
        if (Files.exists(info)) {
            // keep the first time stamp
            try {
                JsonObject old = new JsonParser().parse(Files.readString(info)).getAsJsonObject();
                if (old.has("created")) o.add("created", old.get("created"));
            } catch (Exception ignored) {
                // written new below
            }
        }
        Files.writeString(info, new com.google.gson.GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o));
    }

    private static void writeAtomic(Path p, byte[] bytes) throws IOException {
        Path tmp = p.resolveSibling(p.getFileName() + ".jq-tmp");
        Files.write(tmp, bytes);
        try {
            Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /**
     * Deletes our backups whose check came out clean once they are 3 days old, and then backup/ itself when
     * it is empty. Anything else in backup/ is never touched.
     */
    public static int cleanup(List<Folder> folders, Out out) {
        int deleted = 0;
        long now = System.currentTimeMillis();
        for (Folder f : folders) {
            Path base = f.dir().resolve(BACKUP);
            if (!Files.isDirectory(base)) continue;
            List<Path> runs = new ArrayList<>();
            try (Stream<Path> list = Files.list(base)) {
                list.filter(Files::isDirectory).filter(p -> RUN.matcher(p.getFileName().toString()).matches()).forEach(runs::add);
            } catch (IOException e) {
                continue;
            }
            int here = 0;
            for (Path run : runs) {
                try {
                    Path info = run.resolve(INFO);
                    if (!Files.isRegularFile(info)) continue;
                    JsonObject o = new JsonParser().parse(Files.readString(info)).getAsJsonObject();
                    boolean clean = o.has("checked") && o.get("checked").getAsBoolean() && o.has("ok") && o.get("ok").getAsBoolean();
                    long created = o.has("created") ? o.get("created").getAsLong() : now;
                    if (!clean || now - created < KEEP_MS) continue;
                    deleteTree(run);
                    deleted++;
                    here++;
                    out.info("Quest fields: deleted the 3 days old backup " + f.name() + "/" + BACKUP + "/" + run.getFileName());
                } catch (Exception e) {
                    out.warn("Quest fields: could not delete the old backup " + run + " (" + e.getMessage() + ")");
                }
            }
            // backup/ goes only when this emptied it: an empty folder of the owner's own stays
            if (here == 0) continue;
            try (Stream<Path> left = Files.list(base)) {
                if (left.findAny().isEmpty()) Files.delete(base);
            } catch (IOException ignored) {
                // stays
            }
        }
        return deleted;
    }

    private static void deleteTree(Path dir) throws IOException {
        List<Path> all = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.forEach(all::add);
        }
        all.sort(Comparator.reverseOrder());
        for (Path p : all) Files.delete(p);
    }

    // ---- one file

    /** The new content of a file and what it adds. */
    record Plan(byte[] bytes, int quests, int fields) {}

    private static final byte[] BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    /** What a file becomes, or null when it has nothing to add (or isn't a quest file). */
    static Plan plan(byte[] bytes, boolean datapack, Settings s) {
        boolean bom = bytes.length >= 3 && bytes[0] == BOM[0] && bytes[1] == BOM[1] && bytes[2] == BOM[2];
        String text = utf8(bom ? Arrays.copyOfRange(bytes, 3, bytes.length) : bytes);
        // our own reader first: it gives up on deep nesting before Gson could run out of stack
        Node root = new Scan(text).document();
        JsonElement parsed;
        try {
            parsed = new JsonParser().parse(text);
        } catch (RuntimeException e) {
            throw new IllegalStateException("not valid JSON");
        }
        if (!parsed.isJsonObject()) return null;
        List<Node> quests = quests(root, datapack);
        if (quests.isEmpty()) return null;
        String nl = text.contains("\r\n") ? "\r\n" : "\n";
        List<Insert> inserts = new ArrayList<>();
        int touched = 0;
        int fields = 0;
        for (Node q : quests) {
            int before = inserts.size();
            if (s.quest()) fields += add(text, q, QUEST, s, nl, inserts);
            if (s.goals()) {
                for (Node g : items(q, "objectives")) {
                    List<String> want = new ArrayList<>(GOALS.getOrDefault(type(g), List.of()));
                    want.addAll(GOAL);
                    fields += add(text, g, want, s, nl, inserts);
                }
            }
            if (s.rewards()) {
                for (Node r : items(q, "rewards")) {
                    fields += add(text, r, REWARDS.getOrDefault(type(r), List.of()), s, nl, inserts);
                    // the options of a choice are rewards too
                    if ("justquests:choice".equals(type(r))) {
                        for (Node o : items(r, "options")) fields += add(text, o, REWARDS.getOrDefault(type(o), List.of()), s, nl, inserts);
                    }
                }
            }
            if (inserts.size() > before) touched++;
        }
        if (inserts.isEmpty()) return null;
        // one pass through the text, so a file with thousands of quests takes no longer than reading it
        inserts.sort((a, b) -> Integer.compare(a.at, b.at));
        int extra = 0;
        for (Insert i : inserts) extra += i.text.length();
        StringBuilder out = new StringBuilder(text.length() + extra);
        int from = 0;
        for (Insert i : inserts) {
            out.append(text, from, i.at).append(i.text);
            from = i.at;
        }
        out.append(text, from, text.length());
        byte[] body = out.toString().getBytes(StandardCharsets.UTF_8);
        if (bom) {
            byte[] withBom = new byte[body.length + 3];
            System.arraycopy(BOM, 0, withBom, 0, 3);
            System.arraycopy(body, 0, withBom, 3, body.length);
            body = withBom;
        }
        return new Plan(body, touched, fields);
    }

    /** The quests of a file: the file itself when it is one quest, else (not in a datapack) its quest entries. */
    private static List<Node> quests(Node root, boolean datapack) {
        List<Node> out = new ArrayList<>();
        if (root.kind != 'o') return out;
        if (root.get("objectives") != null) {
            if (!generated(root)) out.add(root);
            return out;
        }
        if (datapack) return out;
        // a file like custom-quests.json: quest ids as keys; _help, badges and pack are not quests
        for (int i = 0; i < root.keys.size(); i++) {
            String key = root.keys.get(i);
            Node v = root.values.get(i);
            if (key.startsWith("_") || key.equals("badges") || key.equals("pack") || v.kind != 'o') continue;
            if (v.get("objectives") != null && !generated(v)) out.add(v);
        }
        return out;
    }

    /** Quests of the generator are never written to. */
    private static boolean generated(Node quest) {
        Node c = quest.get("category");
        return c != null && "generated".equals(c.string);
    }

    private static List<Node> items(Node obj, String key) {
        Node a = obj.get(key);
        if (a == null || a.kind != 'a') return List.of();
        List<Node> out = new ArrayList<>();
        for (Node n : a.items) if (n.kind == 'o') out.add(n);
        return out;
    }

    private static String type(Node obj) {
        Node t = obj.get("type");
        if (t == null || t.string == null) return "";
        String s = t.string.toLowerCase(Locale.ROOT);
        return s.contains(":") ? s : "justquests:" + s;
    }

    private record Insert(int at, String text) {}

    /** Plans the missing fields of one object: after its last value, in its own layout. */
    private static int add(String text, Node obj, List<String> fields, Settings s, String nl, List<Insert> out) {
        if (obj.keys.isEmpty()) return 0;
        List<String> missing = new ArrayList<>();
        for (String f : fields) {
            if (!s.skip().contains(f) && !obj.keys.contains(f) && !missing.contains(f)) missing.add(f);
        }
        if (missing.isEmpty()) return 0;
        String indent = indent(text, obj);
        StringBuilder b = new StringBuilder();
        for (String f : missing) {
            if (indent != null) b.append(',').append(nl).append(indent);
            else b.append(", ");
            b.append('"').append(f).append("\": null");
        }
        out.add(new Insert(obj.values.get(obj.values.size() - 1).end, b.toString()));
        return missing.size();
    }

    /**
     * How a new member of a (non-empty) object is laid out: an object over several lines gets it on its own
     * line, indented like the line of its last key (the indent is returned); a one-line object gets it on
     * the same line (null).
     */
    private static String indent(String text, Node obj) {
        int keyAt = obj.keyStarts.get(obj.keyStarts.size() - 1);
        // only within the object: a file on one line must not be searched back to its start for every quest
        int lineStart = -1;
        for (int i = keyAt - 1; i > obj.start; i--) {
            if (text.charAt(i) == '\n') {
                lineStart = i + 1;
                break;
            }
        }
        if (lineStart < 0) return null;
        int end = lineStart;
        while (end < keyAt && (text.charAt(end) == ' ' || text.charAt(end) == '\t')) end++;
        return text.substring(lineStart, end);
    }

    /**
     * A settings file (config/justquests.json) with one more top-level member, laid out like the file; null
     * when the key is there already or the file can't be read safely. Nothing else in the file changes.
     */
    public static String withSection(String text, String key, JsonElement value) {
        boolean bom = text.startsWith("\uFEFF");
        String t = bom ? text.substring(1) : text;
        JsonObject parsed;
        Node root;
        try {
            JsonElement p = new JsonParser().parse(t);
            if (!p.isJsonObject() || p.getAsJsonObject().has(key)) return null;
            parsed = p.getAsJsonObject();
            root = new Scan(t).document();
        } catch (RuntimeException e) {
            return null;
        }
        if (root.kind != 'o') return null;
        String nl = t.contains("\r\n") ? "\r\n" : "\n";
        String pretty = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(value);
        String out;
        if (root.keys.isEmpty()) {
            out = t.substring(0, root.start + 1) + nl + "  \"" + key + "\": " + pretty.replace("\n", nl + "  ") + nl + t.substring(root.end - 1);
        } else {
            String indent = indent(t, root);
            int at = root.values.get(root.values.size() - 1).end;
            String member = indent != null
                ? "," + nl + indent + "\"" + key + "\": " + pretty.replace("\n", nl + indent)
                : ", \"" + key + "\": " + new GsonBuilder().disableHtmlEscaping().create().toJson(value);
            out = t.substring(0, at) + member + t.substring(at);
        }
        try {
            JsonObject want = com.erikedits.justquests.compat.Gson8.copy(parsed);
            want.add(key, value);
            if (!new JsonParser().parse(out).equals(want)) return null;
        } catch (RuntimeException e) {
            return null;
        }
        return bom ? "\uFEFF" + out : out;
    }

    /** Why the written file is not right, or null. */
    private static String verify(byte[] now, byte[] was, Plan plan, boolean datapack, Check check) {
        if (!Arrays.equals(now, plan.bytes)) return "it reads back different from what was written";
        JsonElement a;
        JsonElement b;
        try {
            a = new JsonParser().parse(utf8(stripBom(was)));
            b = new JsonParser().parse(utf8(stripBom(now)));
        } catch (RuntimeException e) {
            return "it is no longer valid JSON";
        }
        if (!withoutNulls(a).equals(withoutNulls(b))) return "it reads differently";
        if (nulls(b) - nulls(a) != plan.fields) return "not every field came out as null";
        Map<String, JsonObject> qa = questJson(a, datapack);
        Map<String, JsonObject> qb = questJson(b, datapack);
        if (!qa.keySet().equals(qb.keySet())) return "its quests changed";
        if (check != null) {
            for (Map.Entry<String, JsonObject> e : qa.entrySet()) {
                String pa = check.problem(e.getKey(), e.getValue());
                String pb = check.problem(e.getKey(), qb.get(e.getKey()));
                if (pa == null && pb != null) return "quest " + e.getKey() + " would no longer load: " + pb;
            }
        }
        return null;
    }

    private static Map<String, JsonObject> questJson(JsonElement root, boolean datapack) {
        Map<String, JsonObject> out = new LinkedHashMap<>();
        if (!root.isJsonObject()) return out;
        JsonObject o = root.getAsJsonObject();
        if (o.has("objectives")) {
            out.put("", o);
            return out;
        }
        if (datapack) return out;
        for (Map.Entry<String, JsonElement> e : o.entrySet()) {
            String k = e.getKey();
            if (k.startsWith("_") || k.equals("badges") || k.equals("pack") || !e.getValue().isJsonObject()) continue;
            if (e.getValue().getAsJsonObject().has("objectives")) out.put(k, e.getValue().getAsJsonObject());
        }
        return out;
    }

    /** A copy without the members that are null: null means "not set", for the mod and the plugin alike. */
    public static JsonElement withoutNulls(JsonElement e) {
        if (e == null) return null;
        if (e.isJsonObject()) {
            JsonObject o = new JsonObject();
            for (Map.Entry<String, JsonElement> m : e.getAsJsonObject().entrySet()) {
                if (!m.getValue().isJsonNull()) o.add(m.getKey(), withoutNulls(m.getValue()));
            }
            return o;
        }
        if (e.isJsonArray()) {
            JsonArray a = new JsonArray();
            for (JsonElement x : e.getAsJsonArray()) a.add(withoutNulls(x));
            return a;
        }
        return e;
    }

    private static int nulls(JsonElement e) {
        int n = 0;
        if (e.isJsonObject()) {
            for (Map.Entry<String, JsonElement> m : e.getAsJsonObject().entrySet()) n += m.getValue().isJsonNull() ? 1 : nulls(m.getValue());
        } else if (e.isJsonArray()) {
            for (JsonElement x : e.getAsJsonArray()) n += nulls(x);
        }
        return n;
    }

    private static byte[] stripBom(byte[] b) {
        return b.length >= 3 && b[0] == BOM[0] && b[1] == BOM[1] && b[2] == BOM[2] ? Arrays.copyOfRange(b, 3, b.length) : b;
    }

    private static String utf8(byte[] b) {
        try {
            return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(b)).toString();
        } catch (CharacterCodingException e) {
            throw new IllegalStateException("not UTF-8 text");
        }
    }

    // ---- a small JSON reader that keeps where everything is in the text

    /** An object ('o'), array ('a') or single value ('v') and where it is. */
    static final class Node {
        final char kind;
        final int start;
        int end;
        final List<String> keys = new ArrayList<>();
        final List<Integer> keyStarts = new ArrayList<>();
        final List<Node> values = new ArrayList<>();
        final List<Node> items = new ArrayList<>();
        /** The text of a string value. */
        String string;

        Node(char kind, int start) {
            this.kind = kind;
            this.start = start;
        }

        Node get(String key) {
            // the last one, as Gson reads a key that is there twice
            for (int i = keys.size() - 1; i >= 0; i--) if (keys.get(i).equals(key)) return values.get(i);
            return null;
        }
    }

    /**
     * Reads JSON the way Gson's lenient reader does (comments, single quotes, bare words) but gives up on
     * anything unusual - such a file is left alone.
     */
    static final class Scan {
        private final String t;
        private int i;
        private int depth;

        Scan(String t) {
            this.t = t;
        }

        Node document() {
            Node n = value();
            skip();
            if (i < t.length()) throw fail("more after the end");
            return n;
        }

        private Node value() {
            skip();
            char c = peek();
            if (c == '{' || c == '[') {
                if (++depth > MAX_DEPTH) throw fail("nested deeper than " + MAX_DEPTH + " levels");
                Node n = c == '{' ? object() : array();
                depth--;
                return n;
            }
            int s = i;
            Node n = new Node('v', s);
            if (c == '"' || c == '\'') {
                n.string = string();
            } else {
                word();
                if (i == s) throw fail("unexpected '" + c + "'");
            }
            n.end = i;
            return n;
        }

        private Node object() {
            Node n = new Node('o', i);
            i++;
            skip();
            if (peek() == '}') {
                i++;
                n.end = i;
                return n;
            }
            while (true) {
                skip();
                int ks = i;
                char c = peek();
                String key;
                if (c == '"' || c == '\'') {
                    key = string();
                } else {
                    word();
                    key = t.substring(ks, i);
                    if (key.isEmpty()) throw fail("a name expected");
                }
                skip();
                if (peek() != ':') throw fail("':' expected");
                i++;
                Node v = value();
                n.keys.add(key);
                n.keyStarts.add(ks);
                n.values.add(v);
                skip();
                char d = peek();
                if (d == ',') {
                    i++;
                    skip();
                    if (peek() == '}') throw fail("a comma before '}'");
                    continue;
                }
                if (d == '}') {
                    i++;
                    n.end = i;
                    return n;
                }
                throw fail("',' or '}' expected");
            }
        }

        private Node array() {
            Node n = new Node('a', i);
            i++;
            skip();
            if (peek() == ']') {
                i++;
                n.end = i;
                return n;
            }
            while (true) {
                n.items.add(value());
                skip();
                char d = peek();
                if (d == ',') {
                    i++;
                    skip();
                    if (peek() == ']') throw fail("a comma before ']'");
                    continue;
                }
                if (d == ']') {
                    i++;
                    n.end = i;
                    return n;
                }
                throw fail("',' or ']' expected");
            }
        }

        private String string() {
            char q = t.charAt(i++);
            StringBuilder b = new StringBuilder();
            while (i < t.length()) {
                char c = t.charAt(i++);
                if (c == q) return b.toString();
                if (c == '\n') throw fail("a line break in a string");
                if (c != '\\') {
                    b.append(c);
                    continue;
                }
                if (i >= t.length()) break;
                char e = t.charAt(i++);
                switch (e) {
                    case 'n' -> b.append('\n');
                    case 't' -> b.append('\t');
                    case 'r' -> b.append('\r');
                    case 'b' -> b.append('\b');
                    case 'f' -> b.append('\f');
                    case 'u' -> {
                        if (i + 4 > t.length()) throw fail("a broken \\u");
                        b.append((char) Integer.parseInt(t.substring(i, i + 4), 16));
                        i += 4;
                    }
                    default -> b.append(e);
                }
            }
            throw fail("a string that never ends");
        }

        private void word() {
            while (i < t.length()) {
                char c = t.charAt(i);
                if (Character.isWhitespace(c) || ",:{}[]\"'/\\#;=".indexOf(c) >= 0) return;
                i++;
            }
        }

        private void skip() {
            while (i < t.length()) {
                char c = t.charAt(i);
                if (Character.isWhitespace(c)) {
                    i++;
                } else if (c == '#') {
                    while (i < t.length() && t.charAt(i) != '\n') i++;
                } else if (c == '/' && i + 1 < t.length() && t.charAt(i + 1) == '/') {
                    while (i < t.length() && t.charAt(i) != '\n') i++;
                } else if (c == '/' && i + 1 < t.length() && t.charAt(i + 1) == '*') {
                    int close = t.indexOf("*/", i + 2);
                    if (close < 0) throw fail("a comment that never ends");
                    i = close + 2;
                } else {
                    return;
                }
            }
        }

        private char peek() {
            if (i >= t.length()) throw fail("the file ends too early");
            return t.charAt(i);
        }

        private IllegalStateException fail(String why) {
            return new IllegalStateException("can't be read safely: " + why);
        }
    }

    /** For tests: the planned text of a file, or null. */
    static String preview(String text, boolean datapack, Settings s) {
        Plan p = plan(text.getBytes(StandardCharsets.UTF_8), datapack, s);
        return p == null ? null : new String(p.bytes, StandardCharsets.UTF_8);
    }
}
