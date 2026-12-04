package com.erikedits.justquests.generator.v2;

import com.erikedits.justquests.generator.v2.api.Difficulty;
import com.erikedits.justquests.generator.v2.internal.Generation;
import com.erikedits.justquests.generator.v2.internal.catalog.Catalog;
import com.erikedits.justquests.generator.v2.internal.gen.Candidate;
import com.erikedits.justquests.generator.v2.internal.gen.QuestDraft;
import com.erikedits.justquests.generator.v2.internal.gen.TextBuilder;
import com.erikedits.justquests.generator.v2.internal.util.Rng;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * 0.6.5: every catalog target with the English phrase for one and for its smallest count and every hint
 * sentence, as tab-separated lines, so the texts can be read and checked in one go.
 * Run with {@code ./gradlew textAudit}.
 */
public final class TextAudit {
    private TextAudit() {
    }

    public static void main(String[] args) throws IOException {
        Path out = Path.of(args.length > 0 ? args[0] : "build/text-audit.tsv");
        FakeHost host = new FakeHost().withMods("farmersdelight", "create", "mekanism", "twilightforest", "botania",
            "ae2", "immersiveengineering", "biomesoplenty", "alexsmobs", "tconstruct", "ars_nouveau");
        host.content.dimensions.add("twilightforest:twilight_forest");
        Catalog catalog = TestSupport.catalog();
        TextBuilder text = new TextBuilder(catalog.templates);
        Map<String, Candidate> all = new TreeMap<>();
        for (Difficulty d : Difficulty.values()) {
            Generation.Result r = Generation.run(catalog, host, TestSupport.config(d, 1), TestSupport.unlockedProgression(host),
                Map.of(), Set.of(), List.of(), 1, 1L, 1L, 0);
            for (Candidate c : r.pool().candidates()) {
                all.putIfAbsent(c.profile() + " " + c.entry().key() + " " + c.type().shortName() + " " + c.target()
                    + (c.def().potion() != null ? "{" + c.def().potion() + "}" : ""), c);
            }
        }
        StringBuilder sb = new StringBuilder("profile\tentry\ttype\ttarget\ttool\thints\tone\tmany\thint sentences\n");
        for (Candidate c : all.values()) {
            int many = Math.max(2, c.min());
            String one = text.phrase(new QuestDraft.Objective(c, 1, 1), new Rng(1));
            String several = text.phrase(new QuestDraft.Objective(c, many, 1), new Rng(1));
            sb.append(c.profile()).append('\t').append(c.entry().key()).append('\t').append(c.type().shortName()).append('\t')
                .append(c.target()).append('\t').append(c.tool()).append('\t').append(String.join(",", c.hints())).append('\t')
                .append(one).append('\t').append(several).append('\t')
                .append(String.join(" | ", text.hintSentences(c))).append('\n');
        }
        Files.createDirectories(out.getParent());
        Files.writeString(out, sb.toString(), StandardCharsets.UTF_8);
        System.out.println(all.size() + " targets -> " + out);
    }
}
