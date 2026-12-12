package com.erikedits.justquests.data;

import com.erikedits.justquests.JustQuests;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

// Fabric requires reload listeners to carry an id (IdentifiableResourceReloadListener);
// the reload(...) impl is inherited from SimpleJsonResourceReloadListener.
public class QuestManager extends SimpleJsonResourceReloadListener implements IdentifiableResourceReloadListener {
    private static final Gson GSON = new Gson();
    private static final String DIRECTORY = "justquests/quests";
    // Must come after GSON: static initializers run in declaration order,
    // and the constructor passes GSON to super().
    public static final QuestManager INSTANCE = new QuestManager();

    /** Quests from datapacks (reloaded on /reload). */
    private Map<ResourceLocation, Quest> datapackQuests = new HashMap<>();
    /** Quests from the per-world custom file. Override datapack on id clash (Q54). */
    private Map<ResourceLocation, Quest> customQuests = new HashMap<>();
    /** Procedurally generated quests (Phase 6), rotated per world; own id namespace. */
    private Map<ResourceLocation, Quest> generatedQuests = new HashMap<>();

    private QuestManager() {
        super(GSON, DIRECTORY);
    }

    @Override
    public ResourceLocation getFabricId() {
        return ResourceLocation.fromNamespaceAndPath(JustQuests.MOD_ID, "quests");
    }

    /**
     * Why a parsed quest can't be used, or null (0.6.0, for datapack and custom quests alike). A broken
     * objective is dropped by the lenient parse, which would change what the quest asks for; a quest
     * left without objectives would be done the moment it is accepted.
     */
    public static String problem(Quest quest, JsonElement json) {
        if (quest.objectives().isEmpty()) return "has no objectives";
        if (json.isJsonObject() && json.getAsJsonObject().get("objectives") instanceof com.google.gson.JsonArray a
                && a.size() > quest.objectives().size()) {
            return "has a broken objective (" + quest.objectives().size() + " of " + a.size() + " could be read)";
        }
        if (quest.objectives().stream().anyMatch(o -> o.requiredCount() <= 0)) return "has an objective with count <= 0";
        return null;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> map, ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<ResourceLocation, Quest> loaded = new HashMap<>();
        QuestCheck.begin(false);
        map.forEach((id, json) -> {
            if (com.erikedits.justquests.storage.QuestFields.inBackup(id.getPath())) return;   // 0.6.4: our backup copies are not quests
            try {
                QuestCheck.parse("Quest " + id, id.toString(), json)
                    .ifPresent(quest -> {
                        String problem = problem(quest, json);
                        if (problem != null) QuestCheck.warn("Quest " + id + " " + problem + " - skipping");
                        else loaded.put(id, quest.withFolderCategory(id.getPath()));
                    });
            } catch (Exception e) {
                QuestCheck.error("Quest " + id + " could not be loaded (invalid type or data): " + e.getMessage());
            }
        });
        this.datapackQuests = loaded;
        // 0.7.2: a quest file Minecraft could not read as JSON never reaches the map (Minecraft logs why): /quest check names it
        java.util.Set<String> readIds = new java.util.HashSet<>();
        map.keySet().forEach(id -> readIds.add(id.toString()));
        for (String file : com.erikedits.justquests.badge.Badges.jsonFiles(resourceManager, "justquests/quests")) {
            int colon = file.indexOf(':');
            String path = file.substring(colon + 1 + "justquests/quests/".length(), file.length() - ".json".length());
            if (readIds.contains(file.substring(0, colon + 1) + path) || com.erikedits.justquests.storage.QuestFields.inBackup(path)) continue;
            QuestCheck.error("Quest file data/" + file.substring(0, colon) + "/justquests/quests/" + path + ".json is not valid JSON (or empty) and is left out"
                + " - Minecraft's line \"Couldn't parse data file\" in the log says where");
        }
        QuestCheck.datapacksRead();   // 0.7.1: requires and unknown items are checked on the next server tick
        JustQuests.LOG.info("Loaded {} quests", loaded.size());
        // the badges of the same datapacks (0.6.0)
        com.erikedits.justquests.badge.Badges.load(resourceManager);
    }

    /** The quests bundled with the mod (data/justquests/justquests/quests/): the ones mainQuests hides. */
    private static final java.util.Set<String> BUILT_IN = java.util.Set.of(
        "achiever", "animal_friend", "cattle_rancher", "craftsman", "daily_bread", "deep_down",
        "ender_seeker", "first_steps", "fuel_for_the_fire", "green_thumb", "hearty_meal",
        "home_builder", "hot_stuff", "into_the_nether", "iron_harvest", "level_up", "lumberjack",
        "master_miner", "monster_hunter", "prospector", "seasoned_miner", "shine_bright", "slayer",
        "stone_age", "the_smelter");

    private static boolean builtIn(ResourceLocation id) {
        return "justquests".equals(id.getNamespace()) && BUILT_IN.contains(id.getPath());
    }

    /** Ids of the datapack quests, the mod's own included (0.6.2: the pack's namespaces for its Discord). */
    public java.util.Set<ResourceLocation> datapackIds() {
        return Collections.unmodifiableSet(datapackQuests.keySet());
    }

    /** Ids of the quests of custom-quests.json and the quests folder. */
    public java.util.Set<ResourceLocation> customIds() {
        return Collections.unmodifiableSet(customQuests.keySet());
    }

    /** Replaces the custom (world-file) quests. Precedence: custom > datapack. */
    public void setCustomQuests(Map<ResourceLocation, Quest> custom) {
        this.customQuests = custom;
    }

    /** Replaces the generated (rotating) quests. They use their own id namespace. */
    public void setGeneratedQuests(Map<ResourceLocation, Quest> generated) {
        this.generatedQuests = generated;
    }

    /** All quests, custom overriding datapack on a shared id. */
    public Map<ResourceLocation, Quest> getQuests() {
        Map<ResourceLocation, Quest> merged = new HashMap<>();
        boolean main = com.erikedits.justquests.storage.WorldSettings.mainQuests();
        datapackQuests.forEach((id, q) -> { if (main || !builtIn(id)) merged.put(id, q); });
        merged.putAll(customQuests);   // custom overrides datapack on a shared id
        merged.putAll(generatedQuests);
        return Collections.unmodifiableMap(merged);
    }

    public Quest get(ResourceLocation id) {
        Quest custom = customQuests.get(id);
        if (custom != null) return custom;
        if (com.erikedits.justquests.storage.WorldSettings.mainQuests() || !builtIn(id)) {
            Quest datapack = datapackQuests.get(id);
            if (datapack != null) return datapack;
        }
        return generatedQuests.get(id);
    }
}
