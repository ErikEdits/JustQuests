package com.erikedits.justquests.generator.v2;

import com.erikedits.justquests.generator.v2.api.ClaimResult;
import com.erikedits.justquests.generator.v2.api.Difficulty;
import com.erikedits.justquests.generator.v2.api.GeneratorConfig;
import com.erikedits.justquests.generator.v2.internal.Generation;
import com.erikedits.justquests.generator.v2.internal.gen.Progression;
import com.erikedits.justquests.generator.v2.internal.gen.QuestDraft;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 0.6.5 quest chains: 2-3 quests of one family, each unlocked by the one before, growing in length, the
 * last paying more; a chain somebody started stays on the board through rotations and rerolls, the next
 * part belongs to whoever finished the part before it, and an untouched or finished chain leaves.
 */
class ChainTest {
    private static final UUID P = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final long CYCLE = 12 * 3_600_000L;
    private static final String[] NUMERALS = {" I", " II", " III"};

    @Test
    void chainsAreWellFormed() {
        FakeHost host = new FakeHost();
        Progression p = TestSupport.unlockedProgression(host);
        int sets = 0, withChain = 0;
        List<String> samples = new ArrayList<>();
        for (Difficulty d : Difficulty.values()) {
            for (long seed = 1; seed <= 150; seed++) {
                Generation.Result r = TestSupport.generate(host, TestSupport.config(d, 10), p, seed * 104_729L, 10);
                sets++;
                List<QuestDraft> chain = new ArrayList<>();
                for (QuestDraft q : r.drafts()) {
                    if (q.chainPart > 0) {
                        chain.add(q);
                    }
                }
                if (chain.isEmpty()) {
                    continue;
                }
                withChain++;
                String ctx = d + " seed " + seed + ": " + chain.stream().map(q -> q.title + " | " + q.description).toList();
                int len = chain.get(0).chainLength;
                assertTrue(len >= 2 && len <= 3, ctx);
                assertEquals(len, chain.size(), "one chain per set: " + ctx);
                assertEquals(10 + len - 1, r.drafts().size(), "the chain takes one slot, its later parts come on top: " + ctx);
                String base = chain.get(0).title.substring(0, chain.get(0).title.length() - NUMERALS[0].length());
                for (int i = 0; i < len; i++) {
                    QuestDraft q = chain.get(i);
                    assertEquals(q, r.drafts().get(i), "chain parts come first, in order: " + ctx);
                    assertEquals(i + 1, q.chainPart, ctx);
                    assertEquals(i == 0 ? null : chain.get(i - 1), q.chainPrev, ctx);
                    assertEquals(1, q.objectives.size(), ctx);
                    assertEquals(q.chainFamily, q.objectives.get(0).c().family(), "one family: " + ctx);
                    assertEquals(base + NUMERALS[i], q.title, "numbered titles: " + ctx);
                    assertFalse(q.json.has("requires"), "requires is set with the board ids: " + ctx);
                    boolean last = i == len - 1;
                    assertEquals(!last, q.description.contains("unlock the next part"), ctx);
                    assertTrue(q.titles.get("de_de").endsWith(NUMERALS[i]), "German title " + q.titles + ": " + ctx);
                    if (i > 0) {
                        assertFalse(q.objectives.get(0).c().target().equals(chain.get(i - 1).objectives.get(0).c().target()), ctx);
                    }
                    var cq = q.objectives.get(0).c();
                    for (int j = 0; j < i; j++) {
                        var cp = chain.get(j).objectives.get(0).c();
                        if (cq.profile().equals(cp.profile()) && cq.entry().key().equals(cp.entry().key())) {
                            assertTrue(cq.entry().targets().indexOf(cq.def()) > cp.entry().targets().indexOf(cp.def()),
                                "a later part never goes back in its entry (smooth red sandstone before red sandstone): " + ctx);
                        }
                    }
                }
                QuestDraft first = chain.get(0), lastPart = chain.get(len - 1);
                assertTrue(lastPart.estMinutes > first.estMinutes, "the chain grows: " + ctx);
                assertTrue(lastPart.rewardBonus > 1.0 && first.rewardBonus == 1.0, ctx);
                assertTrue(lastPart.rewardValue > first.rewardValue, "the last part pays more: " + ctx);
                if (samples.size() < 12) {
                    samples.add(ctx);
                }
            }
        }
        assertTrue(withChain > sets * 0.3 && withChain < sets * 0.8, "chains in " + withChain + " of " + sets + " sets");
        System.out.println("chains in " + withChain + "/" + sets + " sets\n" + String.join("\n", samples));
    }

    @Test
    void smallSetsAndStandAloneSetsHaveNoChain() {
        FakeHost host = new FakeHost();
        Progression p = TestSupport.unlockedProgression(host);
        for (long seed = 1; seed <= 100; seed++) {
            for (QuestDraft q : TestSupport.generate(host, TestSupport.config(Difficulty.NORMAL, 3), p, seed, 3).drafts()) {
                assertEquals(0, q.chainPart, "a set of 3 has no chain");
            }
            GeneratorConfig off = TestSupport.config(Difficulty.NORMAL, 10).toBuilder().questChains(false).build();
            for (QuestDraft q : TestSupport.generate(host, off, p, seed, 10).drafts()) {
                assertEquals(0, q.chainPart, "the owner switched quest chains off");
            }
        }
        QuestGeneratorV2 g = new QuestGeneratorV2(host, cfg(true));
        g.start(Map.of());
        for (long seed = 1; seed <= 20; seed++) {
            var set = g.generateSet(new com.erikedits.justquests.generator.v2.api.SetRequest(seed, 10, Difficulty.NORMAL,
                1.0, 1.0, false, true, null, java.util.Set.of(), java.util.Set.of()));
            for (var q : set) {
                assertFalse(q.json().has("requires"), "a stand-alone set has no chain");
            }
        }
    }

    /** A board with a chain: the first world seed (from 1) whose first set has one. */
    private static QuestGeneratorV2 boardWithChain(FakeHost host, GeneratorConfig cfg) {
        for (long s = 1; s < 200; s++) {
            host.world.seed = s;
            QuestGeneratorV2 g = new QuestGeneratorV2(host, cfg);
            g.start(Map.of());
            if (chain(g).size() >= 2) {
                return g;
            }
            g.stop();
            host.store.files.clear();
        }
        throw new AssertionError("no chain in 200 boards");
    }

    /** The served chain parts in order (first part = the quest without "requires" that one requires). */
    private static List<String> chain(QuestGeneratorV2 g) {
        Map<String, JsonObject> served = g.servedQuests();
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, JsonObject> e : served.entrySet()) {
            if (e.getValue().has("requires") && out.isEmpty()) {
                String prev = e.getValue().getAsJsonArray("requires").get(0).getAsString();
                while (served.containsKey(prev) && served.get(prev).has("requires")) {
                    prev = served.get(prev).getAsJsonArray("requires").get(0).getAsString();
                }
                out.add(prev);
            }
        }
        if (out.isEmpty()) {
            return out;
        }
        boolean grew = true;
        while (grew) {
            grew = false;
            for (Map.Entry<String, JsonObject> e : served.entrySet()) {
                JsonObject q = e.getValue();
                if (q.has("requires") && q.getAsJsonArray("requires").get(0).getAsString().equals(out.get(out.size() - 1))) {
                    out.add(e.getKey());
                    grew = true;
                }
            }
        }
        return out;
    }

    private static GeneratorConfig cfg(boolean exclusive) {
        return GeneratorConfig.builder().difficulty(Difficulty.NORMAL).questsPerCycle(10)
            .exclusiveClaims(exclusive).zone(java.time.ZoneId.of("UTC")).build().sanitized(null);
    }

    @Test
    void partsAreLinkedOnTheBoard() {
        FakeHost host = new FakeHost();
        QuestGeneratorV2 g = boardWithChain(host, cfg(true));
        List<String> c = chain(g);
        Map<String, JsonObject> served = g.servedQuests();
        assertFalse(served.get(c.get(0)).has("requires"));
        assertFalse(served.get(c.get(0)).has("auto_accept"));
        for (int i = 1; i < c.size(); i++) {
            JsonObject q = served.get(c.get(i));
            assertEquals(c.get(i - 1), q.getAsJsonArray("requires").get(0).getAsString());
            assertFalse(q.get("auto_accept").getAsBoolean(), "a chain part is taken by the player");
        }
        for (JsonObject q : served.values()) {
            assertTrue(StrictQuestCheck.check(q, host.caps).isEmpty(), q + " " + StrictQuestCheck.check(q, host.caps));
        }
    }

    @Test
    void startedChainStaysAndBelongsToItsPlayer() {
        FakeHost host = new FakeHost();
        GeneratorConfig cfg = cfg(true);
        QuestGeneratorV2 g = boardWithChain(host, cfg);
        List<String> c = chain(g);
        assertEquals(ClaimResult.OK, g.tryClaim(c.get(0), P));
        g.onComplete(c.get(0), P);
        // the part after it is P's now
        assertEquals(ClaimResult.CLAIMED_BY_OTHER, g.tryClaim(c.get(1), OTHER));
        // a restart and two rotations later the whole chain is still there
        g.save();
        g.stop();
        g = new QuestGeneratorV2(host, cfg);
        g.start(Map.of());
        for (int i = 0; i < 2; i++) {
            host.now += CYCLE;
            g.tick();
            for (String part : c) {
                assertTrue(g.servedQuests().containsKey(part), "rotation " + i + " dropped " + part);
            }
        }
        assertEquals(ClaimResult.CLAIMED_BY_OTHER, g.tryClaim(c.get(1), OTHER));
        assertEquals(ClaimResult.OK, g.tryClaim(c.get(1), P), "a kept part is still P's to take");
        g.onComplete(c.get(1), P);
        for (int i = 2; i < c.size(); i++) {
            assertEquals(ClaimResult.OK, g.tryClaim(c.get(i), P));
            g.onComplete(c.get(i), P);
        }
        // finished: the next rotation takes the chain away
        host.now += CYCLE;
        g.tick();
        for (String part : c) {
            assertFalse(g.servedQuests().containsKey(part), "a finished chain leaves: " + part);
        }
    }

    @Test
    void untouchedChainLeavesAtRotationAndStartedOneExpires() {
        FakeHost host = new FakeHost();
        QuestGeneratorV2 g = boardWithChain(host, cfg(true));
        List<String> c = chain(g);
        host.now += CYCLE;
        g.tick();
        for (String part : c) {
            assertFalse(g.servedQuests().containsKey(part), "nobody started it: " + part);
        }
        host.store.files.clear();
        g = boardWithChain(host, cfg(true));
        c = chain(g);
        assertEquals(ClaimResult.OK, g.tryClaim(c.get(0), P));
        g.onComplete(c.get(0), P);
        int kept = 0;
        for (int i = 0; i < 8 && g.servedQuests().containsKey(c.get(1)); i++) {
            host.now += CYCLE;
            g.tick();
            kept++;
        }
        assertFalse(g.servedQuests().containsKey(c.get(1)), "a chain left half done does not stay forever");
        assertEquals(4, kept, "kept through 3 rotations, gone at the 4th");
    }

    @Test
    void restartWithoutTheHoldersDropsTheWholeChain() {
        FakeHost host = new FakeHost();
        GeneratorConfig cfg = cfg(false);
        QuestGeneratorV2 g = boardWithChain(host, cfg);
        List<String> c = chain(g);
        assertEquals(ClaimResult.OK, g.tryClaim(c.get(0), P));
        assertEquals(ClaimResult.OK, g.tryClaim(c.get(1), OTHER));
        host.now += CYCLE;
        g.tick();
        for (String part : c) {
            assertTrue(g.isRetained(part), "held, so kept: " + part);
        }
        g.save();
        g.stop();
        // the players dropped the quests while the server was off: nobody holds a part any more
        QuestGeneratorV2 g2 = new QuestGeneratorV2(host, cfg);
        g2.start(Map.of());
        for (String part : c) {
            assertFalse(g2.servedQuests().containsKey(part), "a chain nobody is on leaves whole: " + part);
        }
    }

    @Test
    void rerollKeepsAStartedChainWhole() {
        FakeHost host = new FakeHost();
        QuestGeneratorV2 g = boardWithChain(host, cfg(false));
        List<String> c = chain(g);
        assertEquals(ClaimResult.OK, g.tryClaim(c.get(0), P));
        g.onComplete(c.get(0), P);
        g.reroll();
        for (String part : c) {
            assertTrue(g.servedQuests().containsKey(part), "reroll dropped " + part);
        }
        // shared claims: OTHER may still do the whole chain, P takes the next part
        assertEquals(ClaimResult.OK, g.tryClaim(c.get(0), OTHER));
        assertEquals(ClaimResult.OK, g.tryClaim(c.get(1), P));
        assertNotNull(g.claim(c.get(1)));
    }
}
