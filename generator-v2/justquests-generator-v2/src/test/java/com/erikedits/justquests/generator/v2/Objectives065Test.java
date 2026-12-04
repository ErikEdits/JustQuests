package com.erikedits.justquests.generator.v2;

import com.erikedits.justquests.generator.v2.api.Difficulty;
import com.erikedits.justquests.generator.v2.internal.Generation;
import com.erikedits.justquests.generator.v2.internal.gen.Progression;
import com.erikedits.justquests.generator.v2.internal.gen.QuestDraft;
import com.erikedits.justquests.generator.v2.internal.gen.QuestJson;
import com.erikedits.justquests.generator.v2.internal.gen.SchemaCheck;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 0.6.5: statistics, right-clicking mobs and blocks and the anvil are generated on a host that has them, with
 * the fields the mod reads, counts that make sense and texts that read well.
 */
class Objectives065Test {
    private static final List<String> NEW = List.of("stat", "interact_entity", "use_block", "anvil_item");
    private static final Set<String> DISTANCES = Set.of("minecraft:walk_one_cm", "minecraft:sprint_one_cm",
        "minecraft:swim_one_cm", "minecraft:climb_one_cm", "minecraft:boat_one_cm", "minecraft:horse_one_cm",
        "minecraft:aviate_one_cm", "minecraft:jump");

    private static FakeHost host065() {
        FakeHost host = new FakeHost();
        for (String t : List.of("fish_item", "trade_villager", "brew_potion", "submit_item", "find_biome", "find_structure")) {
            host.caps.objectiveTypes.add("justquests:" + t);
        }
        for (String t : NEW) {
            host.caps.objectiveTypes.add("justquests:" + t);
        }
        host.content.kinds060 = true;
        return host;
    }

    @Test
    void newTypesAreGeneratedWithTheirFields() {
        FakeHost host = host065();
        Progression p = TestSupport.unlockedProgression(host);
        Map<String, Integer> seen = new TreeMap<>();
        Map<String, Integer> stats = new TreeMap<>();
        boolean heldItem = false, anvil = false;
        List<String> texts = new ArrayList<>();
        for (Difficulty d : Difficulty.values()) {
            for (long seed = 1; seed <= 150; seed++) {
                Generation.Result r = TestSupport.generate(host, TestSupport.config(d, 20), p, seed * 31L, 20);
                for (QuestDraft q : r.drafts()) {
                    boolean mine = false;
                    for (QuestDraft.Objective o : q.objectives) {
                        seen.merge(o.c().type().shortName(), 1, Integer::sum);
                        mine |= NEW.contains(o.c().type().shortName());
                    }
                    JsonObject json = QuestJson.build(q);
                    List<String> problems = SchemaCheck.check(json, host.caps);
                    assertTrue(problems.isEmpty(), "schema problems " + problems + " in " + json);
                    for (JsonElement e : json.getAsJsonArray("objectives")) {
                        JsonObject o = e.getAsJsonObject();
                        String type = o.get("type").getAsString();
                        if (type.equals("justquests:stat")) {
                            String stat = o.get("stat").getAsString();
                            int count = o.get("count").getAsInt();
                            stats.merge(stat, 1, Integer::sum);
                            if (DISTANCES.contains(stat)) {
                                assertTrue(count >= 20, "a distance or jumps far too short: " + o);
                            }
                        }
                        if (type.equals("justquests:interact_entity") || type.equals("justquests:use_block")) {
                            heldItem |= o.has("item");
                        }
                        anvil |= type.equals("justquests:anvil_item");
                    }
                    if (mine && texts.size() < 60) {
                        texts.add(q.title + " | " + q.description);
                    }
                }
            }
        }
        for (String t : NEW) {
            assertTrue(seen.getOrDefault(t, 0) > 0, t + " never generated: " + seen);
        }
        assertTrue(stats.size() >= 8, "few kinds of statistics: " + stats);
        assertTrue(heldItem, "no interaction with a held item (shears, bucket ...)");
        assertTrue(anvil, "no anvil goal");
        for (String t : texts) {
            assertFalse(t.contains("{") || t.contains(" 1 times") || t.contains("1 slices"), "text: " + t);
        }
        System.out.println("0.6.5 goals seen: " + seen + "\nstatistics: " + stats + "\n" + String.join("\n", texts));
    }

    @Test
    void hostsWithoutThemGetNone() {
        FakeHost host = new FakeHost();
        Progression p = TestSupport.unlockedProgression(host);
        for (long seed = 1; seed <= 40; seed++) {
            Generation.Result r = TestSupport.generate(host, TestSupport.config(Difficulty.NORMAL, 20), p, seed * 17L, 20);
            for (QuestDraft q : r.drafts()) {
                for (QuestDraft.Objective o : q.objectives) {
                    assertFalse(NEW.contains(o.c().type().shortName()), "an old host got " + o.c().type());
                }
            }
        }
    }
}
