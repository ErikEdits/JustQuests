package com.erikedits.justquests.storage;

import com.erikedits.justquests.JustQuests;
import com.erikedits.justquests.data.Quest;
import com.erikedits.justquests.data.QuestManager;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * 0.6.4: {@link QuestFields} for a world. When the server starts after a JustQuests update it writes the
 * missing fields (as null) into the world's quest files once; /quest fields does it any time. The quests
 * folders are the world's justquests/quests and, in each datapack folder of the world's datapacks,
 * data/&lt;namespace&gt;/justquests/quests. Settings: the "questFileFields" section of config/justquests.json.
 */
public final class QuestFieldsHost {
    private QuestFieldsHost() {}

    private static String version = "?";
    private static final QuestFields.Out OUT = new QuestFields.Out() {
        @Override
        public void info(String message) {
            JustQuests.LOG.info(message);
        }

        @Override
        public void warn(String message) {
            JustQuests.LOG.warn(message);
        }
    };

    /** Server start (after the settings, before the custom quests are read). */
    public static void start(MinecraftServer server, String modVersion) {
        version = modVersion == null || modVersion.isBlank() ? "?" : modVersion;
        try {
            addSection();
            List<QuestFields.Folder> folders = folders(server);
            QuestFields.cleanup(folders, OUT);
            Path marker = server.getWorldPath(LevelResource.ROOT).resolve("justquests").resolve("quest-fields.json");
            if (version.equals(doneFor(marker))) return;
            QuestFields.Settings s = settings();
            if (s.enabled()) {
                QuestFields.Result r = QuestFields.run(folders, s, version, QuestFieldsHost::problem, OUT);
                if (r.files > 0 || !r.problems.isEmpty()) {
                    JustQuests.LOG.info("Quest fields after the update to {}: {}; the originals are in {}", version, r.summary(), r.backups);
                }
            }
            JsonObject o = new JsonObject();
            o.addProperty("_help", "The JustQuests version that last wrote the missing quest fields into this world's "
                + "quest files (see questFileFields in config/justquests.json). Delete this file to do it again at the next start.");
            o.addProperty("version", version);
            Files.createDirectories(marker.getParent());
            Files.writeString(marker, new GsonBuilder().setPrettyPrinting().create().toJson(o), StandardCharsets.UTF_8);
        } catch (Exception | StackOverflowError e) {
            JustQuests.LOG.error("Quest fields: could not check the quest files", e);
        }
    }

    /** /quest fields: now, whatever the version and enabled say. */
    public static QuestFields.Result runNow(MinecraftServer server) {
        return QuestFields.run(folders(server), settings(), version, QuestFieldsHost::problem, OUT);
    }

    /** The version that last did it for this world, or null. */
    private static String doneFor(Path marker) {
        try {
            if (!Files.exists(marker)) return null;
            JsonObject o = JsonParser.parseString(Files.readString(marker, StandardCharsets.UTF_8)).getAsJsonObject();
            return o.has("version") ? o.get("version").getAsString() : null;
        } catch (Exception e) {
            return null;
        }
    }

    /** The world's quests folders. */
    static List<QuestFields.Folder> folders(MinecraftServer server) {
        List<QuestFields.Folder> out = new ArrayList<>();
        Path world = server.getWorldPath(LevelResource.ROOT).normalize();
        out.add(new QuestFields.Folder(world.resolve("justquests").resolve("quests"), false, "justquests/quests"));
        Path packs = server.getWorldPath(LevelResource.DATAPACK_DIR).normalize();
        if (!Files.isDirectory(packs)) return out;
        try (Stream<Path> list = Files.list(packs)) {
            for (Path pack : (Iterable<Path>) list.sorted()::iterator) {
                Path data = pack.resolve("data");
                if (!Files.isDirectory(pack) || !Files.isDirectory(data)) continue;
                try (Stream<Path> spaces = Files.list(data)) {
                    for (Path ns : (Iterable<Path>) spaces.sorted()::iterator) {
                        Path q = ns.resolve("justquests").resolve("quests");
                        if (Files.isDirectory(q)) {
                            out.add(new QuestFields.Folder(q, true, "datapacks/" + pack.getFileName() + "/data/" + ns.getFileName() + "/justquests/quests"));
                        }
                    }
                }
            }
        } catch (IOException e) {
            JustQuests.LOG.warn("Quest fields: could not look through the datapacks folder ({})", e.getMessage());
        }
        return out;
    }

    /** How the game reads a quest (the same codec and checks as the quest loaders). */
    static String problem(String key, JsonObject quest) {
        String[] error = {null};
        Optional<Quest> q = Quest.CODEC.parse(JsonOps.INSTANCE, quest).resultOrPartial(e -> error[0] = e);
        if (!q.isPresent()) return "can't be read: " + error[0];
        if (error[0] != null) return "partly broken: " + error[0];
        return QuestManager.problem(q.get(), quest);
    }

    private static Path globalFile() {
        return WorldSettings.configDir().resolve("justquests.json");
    }

    static QuestFields.Settings settings() {
        try {
            Path f = globalFile();
            if (!Files.exists(f)) return QuestFields.Settings.DEFAULT;
            JsonElement root = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8));
            return root.isJsonObject() ? QuestFields.Settings.of(root.getAsJsonObject().get(QuestFields.SECTION)) : QuestFields.Settings.DEFAULT;
        } catch (Exception e) {
            JustQuests.LOG.warn("Quest fields: could not read config/justquests.json ({}), the defaults hold", e.getMessage());
            return QuestFields.Settings.DEFAULT;
        }
    }

    /** Writes the settings section into config/justquests.json when it isn't there, so owners can find it. */
    private static void addSection() {
        try {
            Path f = globalFile();
            if (!Files.exists(f)) return;
            String text = Files.readString(f, StandardCharsets.UTF_8);
            String now = QuestFields.withSection(text, QuestFields.SECTION, QuestFields.template());
            if (now != null) Files.writeString(f, now, StandardCharsets.UTF_8);
        } catch (Exception e) {
            JustQuests.LOG.warn("Quest fields: could not add the questFileFields settings to config/justquests.json ({})", e.getMessage());
        }
    }
}
