package com.erikedits.justquests.plugin.quest;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Stream;

/**
 * 0.6.4: {@link QuestFields} for the plugin. When the server starts after a JustQuests update it writes the
 * missing fields (as null) into the quest files once; /quest fields does it any time. The quests folders are
 * plugins/JustQuests/quests and, in each datapack folder of the main world, data/&lt;namespace&gt;/justquests/quests.
 * Settings: questFileFields in config.yml.
 */
public final class PluginQuestFields {
    private PluginQuestFields() {}

    private static QuestFields.Out out(Logger log) {
        return new QuestFields.Out() {
            @Override
            public void info(String message) {
                log.info(message);
            }

            @Override
            public void warn(String message) {
                log.warning(message);
            }
        };
    }

    /** Plugin start (after config.yml, before the quests are read). */
    public static void start(Logger log, Path data, FileConfiguration config, String version) {
        try {
            addSection(data.resolve("config.yml"), log);
            List<QuestFields.Folder> folders = folders(data);
            QuestFields.Out out = out(log);
            QuestFields.cleanup(folders, out);
            Path marker = data.resolve("quest-fields.json");
            if (version.equals(doneFor(marker))) return;
            QuestFields.Settings s = settings(config);
            if (s.enabled()) {
                QuestFields.Result r = QuestFields.run(folders, s, version, PluginQuestFields::problem, out);
                if (r.files > 0 || !r.problems.isEmpty()) {
                    log.info("Quest fields after the update to " + version + ": " + r.summary() + "; the originals are in " + r.backups);
                }
            }
            JsonObject o = new JsonObject();
            o.addProperty("_help", "The JustQuests version that last wrote the missing quest fields into the quest files "
                + "(see questFileFields in config.yml). Delete this file to do it again at the next start.");
            o.addProperty("version", version);
            Files.createDirectories(marker.getParent());
            Files.writeString(marker, new GsonBuilder().setPrettyPrinting().create().toJson(o), StandardCharsets.UTF_8);
        } catch (Exception | StackOverflowError e) {
            log.warning("Quest fields: could not check the quest files (" + e + ")");
        }
    }

    /** /quest fields: now, whatever the version and enabled say. */
    public static QuestFields.Result runNow(Logger log, Path data, FileConfiguration config, String version) {
        return QuestFields.run(folders(data), settings(config), version, PluginQuestFields::problem, out(log));
    }

    private static String doneFor(Path marker) {
        try {
            if (!Files.exists(marker)) return null;
            JsonObject o = com.google.gson.JsonParser.parseString(Files.readString(marker, StandardCharsets.UTF_8)).getAsJsonObject();
            return o.has("version") ? o.get("version").getAsString() : null;
        } catch (Exception e) {
            return null;
        }
    }

    /** plugins/JustQuests/quests and the quests folders of the main world's datapack folders. */
    static List<QuestFields.Folder> folders(Path data) {
        List<QuestFields.Folder> out = new ArrayList<>();
        out.add(new QuestFields.Folder(data.resolve("quests"), false, "plugins/JustQuests/quests"));
        if (Bukkit.getWorlds().isEmpty()) return out;
        Path packs = Bukkit.getWorlds().get(0).getWorldFolder().toPath().resolve("datapacks");
        if (!Files.isDirectory(packs)) return out;
        try (Stream<Path> list = Files.list(packs)) {
            for (Path pack : (Iterable<Path>) list.sorted()::iterator) {
                Path d = pack.resolve("data");
                if (!Files.isDirectory(pack) || !Files.isDirectory(d)) continue;
                try (Stream<Path> spaces = Files.list(d)) {
                    for (Path ns : (Iterable<Path>) spaces.sorted()::iterator) {
                        Path q = ns.resolve("justquests").resolve("quests");
                        if (Files.isDirectory(q)) {
                            out.add(new QuestFields.Folder(q, true, "datapacks/" + pack.getFileName() + "/data/" + ns.getFileName() + "/justquests/quests"));
                        }
                    }
                }
            }
        } catch (IOException e) {
            // the plugin's own folder still counts
        }
        return out;
    }

    /** The plugin reads a quest this way (null fields are left out first). */
    static String problem(String key, JsonObject quest) {
        try {
            Quest.parse("check:" + (key.isEmpty() ? "file" : key.toLowerCase(java.util.Locale.ROOT)), QuestFields.withoutNulls(quest).getAsJsonObject());
            return null;
        } catch (RuntimeException e) {
            return String.valueOf(e.getMessage());
        }
    }

    static QuestFields.Settings settings(FileConfiguration config) {
        ConfigurationSection c = config.getConfigurationSection(QuestFields.SECTION);
        if (c == null) return QuestFields.Settings.DEFAULT;
        return new QuestFields.Settings(c.getBoolean("enabled", true), c.getBoolean("quest", true),
            c.getBoolean("goals", false), c.getBoolean("rewards", false), new HashSet<>(c.getStringList("skip")));
    }

    /** Appends the settings to an older config.yml, so owners find them; the rest of the file stays as it is. */
    private static void addSection(Path file, Logger log) {
        try {
            if (!Files.exists(file)) return;
            String text = Files.readString(file, StandardCharsets.UTF_8);
            if (text.contains(QuestFields.SECTION + ":")) return;
            String nl = text.contains("\r\n") ? "\r\n" : "\n";
            StringBuilder b = new StringBuilder(text);
            if (!text.isEmpty() && !text.endsWith("\n")) b.append(nl);
            for (String line : SECTION_YML.split("\n")) b.append(line).append(nl);
            Files.writeString(file, b.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.warning("Quest fields: could not add questFileFields to config.yml (" + e.getMessage() + ")");
        }
    }

    /** The same block as at the end of the bundled config.yml. */
    static final String SECTION_YML = """

        # After each JustQuests update, fields a quest doesn't have yet are written into the quest files of the
        # quests folders (plugins/JustQuests/quests and the main world's datapack folders, sub-folders too; never
        # jars, zips or generated quests), each as null - null means not set, nothing changes until you fill one in.
        # Everything is copied to backup/ in that quests folder first; the files are checked afterwards and the
        # backup is deleted after 3 days when all is fine. /quest fields does it any time.
        questFileFields:
          # do it once after each update
          enabled: true
          # the fields of the quest itself
          quest: true
          # also the fields of each goal (objective)
          goals: false
          # also the fields of each reward
          rewards: false
          # field names never to write, e.g. [permission, team]
          skip: []""";
}
