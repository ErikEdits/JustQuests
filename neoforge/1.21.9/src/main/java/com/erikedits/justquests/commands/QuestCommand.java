package com.erikedits.justquests.commands;

import com.erikedits.justquests.text.Msg;
import com.erikedits.justquests.data.LocalizedText;
import com.erikedits.justquests.data.PlayerQuestData;
import com.erikedits.justquests.data.Quest;
import com.erikedits.justquests.data.QuestManager;
import com.erikedits.justquests.perm.Perms;
import com.erikedits.justquests.data.objective.QuestObjective;
import com.erikedits.justquests.data.reward.QuestReward;
import com.erikedits.justquests.diagnostics.SelfTest;
import com.erikedits.justquests.player.QuestProgress;
import com.erikedits.justquests.storage.WorldQuestStore;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

public class QuestCommand {
    private static final SuggestionProvider<CommandSourceStack> AVAILABLE_QUESTS = (ctx, builder) ->
        SharedSuggestionProvider.suggestResource(QuestManager.INSTANCE.getQuests().entrySet().stream()
            .filter(e -> !(ctx.getSource().getEntity() instanceof ServerPlayer p)
                || Perms.quest(p, e.getValue()))
            .map(Map.Entry::getKey), builder);

    private static final SuggestionProvider<CommandSourceStack> ACTIVE_QUESTS = (ctx, builder) -> {
        ServerPlayer player = ctx.getSource().getPlayer();
        WorldQuestStore store = WorldQuestStore.get();
        if (player != null && store != null) {
            PlayerQuestData data = com.erikedits.justquests.team.TeamQuests.view(player, store.peek(player.getUUID()));
            if (data != null) {
                return SharedSuggestionProvider.suggestResource(data.active.keySet(), builder);
            }
        }
        return builder.buildFuture();
    };

    private static final SuggestionProvider<CommandSourceStack> SUBMITTABLE_QUESTS = (ctx, builder) -> {
        ServerPlayer player = ctx.getSource().getEntity() instanceof ServerPlayer p ? p : null;
        if (player == null) return builder.buildFuture();
        return SharedSuggestionProvider.suggestResource(com.erikedits.justquests.progress.GoalEvents.submittable(player), builder);
    };

    private static final SuggestionProvider<CommandSourceStack> CLAIMABLE_QUESTS = (ctx, builder) -> {
        ServerPlayer player = ctx.getSource().getPlayer();
        WorldQuestStore store = WorldQuestStore.get();
        if (player != null && store != null) {
            PlayerQuestData data = store.peek(player.getUUID());
            if (data != null) {
                return SharedSuggestionProvider.suggestResource(data.pendingClaim.keySet(), builder);
            }
        }
        return builder.buildFuture();
    };

    private static final SuggestionProvider<CommandSourceStack> CATEGORIES = (ctx, builder) -> {
        var cats = QuestManager.INSTANCE.getQuests().values().stream()
            .map(Quest::category).distinct().sorted().toList();
        return SharedSuggestionProvider.suggest(cats, builder);
    };

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    /** Every badge (0.6.0). */
    private static final SuggestionProvider<CommandSourceStack> BADGES = (ctx, builder) ->
        SharedSuggestionProvider.suggestResource(com.erikedits.justquests.badge.Badges.all().keySet(), builder);

    /** The badges the player has, and "none" (0.6.0). */
    private static final SuggestionProvider<CommandSourceStack> OWN_BADGES = (ctx, builder) -> {
        ServerPlayer player = ctx.getSource().getEntity() instanceof ServerPlayer sp ? sp : null;
        WorldQuestStore store = WorldQuestStore.get();
        PlayerQuestData data = player == null || store == null ? null : store.peek(player.getUUID());
        java.util.List<String> ids = new java.util.ArrayList<>();
        ids.add("none");
        com.erikedits.justquests.badge.Badges.earned(data).forEach(id -> ids.add(id.toString()));
        return SharedSuggestionProvider.suggest(ids, builder);
    };

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("quest")
            .then(Commands.literal("list").requires(Perms.command("list")).executes(ctx -> list(ctx, null))
                .then(Commands.argument("category", StringArgumentType.word())
                    .suggests(CATEGORIES)
                    .executes(ctx -> list(ctx, StringArgumentType.getString(ctx, "category")))))
            .then(Commands.literal("categories").requires(Perms.command("categories")).executes(QuestCommand::categories))
            .then(Commands.literal("stats").requires(Perms.command("stats")).executes(QuestCommand::stats))
            .then(Commands.literal("leaderboard").requires(Perms.command("leaderboard")).executes(QuestCommand::leaderboard))
            .then(Commands.literal("progress").requires(Perms.command("progress")).executes(QuestCommand::progress))
            .then(Commands.literal("accept").requires(Perms.command("accept"))
                .then(Commands.literal("all").executes(QuestCommand::acceptAll))
                .then(Commands.argument("id", ResourceLocationArgument.id())
                    .suggests(AVAILABLE_QUESTS)
                    .executes(ctx -> accept(ctx, ResourceLocationArgument.getId(ctx, "id")))))
            .then(Commands.literal("abandon").requires(Perms.command("abandon"))
                .then(Commands.argument("id", ResourceLocationArgument.id())
                    .suggests(ACTIVE_QUESTS)
                    .executes(ctx -> abandon(ctx, ResourceLocationArgument.getId(ctx, "id")))))
            .then(Commands.literal("claim").requires(Perms.command("claim"))
                .executes(QuestCommand::claimAll)
                .then(Commands.argument("id", ResourceLocationArgument.id())
                    .suggests(CLAIMABLE_QUESTS)
                    .executes(ctx -> claim(ctx, ResourceLocationArgument.getId(ctx, "id"), 0))
                    .then(Commands.argument("reward", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1))
                        .executes(ctx -> claim(ctx, ResourceLocationArgument.getId(ctx, "id"),
                            com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "reward"))))))
            // submit_item (0.6.0): hand in items, for one quest or every quest that wants them
            .then(Commands.literal("submit").requires(Perms.command("submit"))
                .executes(ctx -> submit(ctx, null))
                .then(Commands.argument("id", ResourceLocationArgument.id())
                    .suggests(SUBMITTABLE_QUESTS)
                    .executes(ctx -> submit(ctx, ResourceLocationArgument.getId(ctx, "id")))))
            .then(Commands.literal("team").requires(Perms.command("team"))
                .executes(ctx -> team(ctx, "info", null))
                .then(Commands.literal("info").executes(ctx -> team(ctx, "info", null)))
                .then(Commands.literal("create")
                    .then(Commands.argument("name", StringArgumentType.word())
                        .executes(ctx -> team(ctx, "create", StringArgumentType.getString(ctx, "name")))))
                .then(Commands.literal("invite")
                    .then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> team(ctx, "invite", EntityArgument.getPlayer(ctx, "player").getName().getString()))))
                .then(Commands.literal("accept").executes(ctx -> team(ctx, "accept", null)))
                .then(Commands.literal("leave").executes(ctx -> team(ctx, "leave", null)))
                .then(Commands.literal("kick")
                    .then(Commands.argument("name", StringArgumentType.word())
                        .executes(ctx -> team(ctx, "kick", StringArgumentType.getString(ctx, "name"))))))
            .then(Commands.literal("autoaccept").requires(Perms.command("autoaccept"))
                .executes(ctx -> autoAccept(ctx, null))
                .then(Commands.literal("on").executes(ctx -> autoAccept(ctx, true)))
                .then(Commands.literal("off").executes(ctx -> autoAccept(ctx, false))))
            .then(Commands.literal("badges").requires(Perms.command("badges"))
                .executes(QuestCommand::badges)
                .then(Commands.literal("show")
                    .then(Commands.argument("badge", StringArgumentType.greedyString())
                        .suggests(OWN_BADGES)
                        .executes(ctx -> badgeShow(ctx, StringArgumentType.getString(ctx, "badge"))))))
            .then(Commands.literal("discord").requires(Perms.command("discord")).executes(QuestCommand::discord)
                .then(Commands.literal("link")
                    .then(Commands.argument("code", StringArgumentType.greedyString())
                        .executes(ctx -> discordLink(ctx, StringArgumentType.getString(ctx, "code")))))
                .then(Commands.literal("unlink").executes(QuestCommand::discordUnlink))
                .then(Commands.literal("status").executes(QuestCommand::discordStatus))
                // the pack's own Discord (0.6.2): the token from the JustQuests bot's panel, or "off"
                .then(Commands.literal("setup").requires(Perms.admin("discord"))
                    .then(Commands.argument("token", StringArgumentType.greedyString())
                        .executes(ctx -> discordSetup(ctx, StringArgumentType.getString(ctx, "token"))))))
            .then(Commands.literal("reload")
                .requires(Perms.admin("reload"))
                .executes(QuestCommand::reload))
            .then(Commands.literal("fields")
                .requires(Perms.admin("fields"))
                .executes(QuestCommand::fields))
            .then(Commands.literal("check")
                .requires(Perms.admin("check"))
                .executes(ctx -> check(ctx, 1))
                .then(Commands.argument("page", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1))
                    .executes(ctx -> check(ctx, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "page")))))
            .then(Commands.literal("reroll")
                .requires(Perms.admin("reroll"))
                .executes(QuestCommand::reroll))
            .then(Commands.literal("mainquests")
                .requires(Perms.admin("mainquests"))
                .executes(QuestCommand::mainQuestsStatus)
                .then(Commands.literal("on").executes(ctx -> setMainQuests(ctx, true)))
                .then(Commands.literal("off").executes(ctx -> setMainQuests(ctx, false))))
            .then(Commands.literal("difficulty")
                .requires(Perms.admin("difficulty"))
                .executes(QuestCommand::difficultyShow)
                .then(Commands.literal("easy").executes(ctx -> difficultySet(ctx, "easy")))
                .then(Commands.literal("normal").executes(ctx -> difficultySet(ctx, "normal")))
                .then(Commands.literal("hard").executes(ctx -> difficultySet(ctx, "hard"))))
            .then(Commands.literal("generator")
                .requires(Perms.admin("generator"))
                .then(Commands.literal("status").executes(ctx -> generatorLines(ctx, com.erikedits.justquests.generator.GenV2.status())))
                .then(Commands.literal("stats").executes(ctx -> generatorLines(ctx, com.erikedits.justquests.generator.GenV2.statsText())))
                .then(Commands.literal("preview")
                    .executes(ctx -> generatorLines(ctx, com.erikedits.justquests.generator.GenV2.preview(5)))
                    .then(Commands.argument("count", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 20))
                        .executes(ctx -> generatorLines(ctx, com.erikedits.justquests.generator.GenV2.preview(
                            com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "count"))))))
                .then(Commands.literal("explain")
                    .then(Commands.argument("id", ResourceLocationArgument.id())
                        .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(com.erikedits.justquests.generator.GenV2.servedIds(), b))
                        .executes(ctx -> generatorLines(ctx, com.erikedits.justquests.generator.GenV2.explain(ResourceLocationArgument.getId(ctx, "id"))))))
                .then(Commands.literal("release")
                    .then(Commands.argument("id", ResourceLocationArgument.id())
                        .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(com.erikedits.justquests.generator.GenV2.servedIds(), b))
                        .executes(ctx -> generatorLines(ctx, com.erikedits.justquests.generator.GenV2.forceRelease(ResourceLocationArgument.getId(ctx, "id")))))))
            .then(Commands.literal("test")
                .requires(Perms.admin("test"))
                .executes(QuestCommand::test))
            .then(Commands.literal("admin")
                .requires(Perms.admin("admin"))
                .then(Commands.literal("view")
                    .then(Commands.argument("player", EntityArgument.player())
                        .executes(QuestCommand::adminView)))
                .then(Commands.literal("reset")
                    .then(Commands.argument("player", EntityArgument.player())
                        .executes(QuestCommand::adminResetAll)
                        .then(Commands.argument("id", ResourceLocationArgument.id())
                            .suggests(AVAILABLE_QUESTS)
                            .executes(ctx -> adminResetOne(ctx, ResourceLocationArgument.getId(ctx, "id"))))))
                .then(Commands.literal("complete")
                    .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("id", ResourceLocationArgument.id())
                            .suggests(AVAILABLE_QUESTS)
                            .executes(ctx -> adminComplete(ctx, ResourceLocationArgument.getId(ctx, "id"))))))
                .then(Commands.literal("badge")
                    .then(Commands.literal("give")
                        .then(Commands.argument("player", EntityArgument.player())
                            .then(Commands.argument("badge", ResourceLocationArgument.id())
                                .suggests(BADGES)
                                .executes(ctx -> adminBadge(ctx, true, ResourceLocationArgument.getId(ctx, "badge"))))))
                    .then(Commands.literal("take")
                        .then(Commands.argument("player", EntityArgument.player())
                            .then(Commands.argument("badge", ResourceLocationArgument.id())
                                .suggests(BADGES)
                                .executes(ctx -> adminBadge(ctx, false, ResourceLocationArgument.getId(ctx, "badge")))))))));
    }

    /** The client language of the command source, or English for the console. */
    private static String lang(CommandSourceStack src) {
        ServerPlayer player = src.getPlayer();
        return player != null ? player.clientInformation().language() : LocalizedText.DEFAULT_LANG;
    }

    private static int list(CommandContext<CommandSourceStack> ctx, String category) {
        CommandSourceStack src = ctx.getSource();
        String lang = lang(src);
        // the caller's progress, so locked (prerequisite) quests can be teased
        PlayerQuestData self = null;
        ServerPlayer viewer = src.getPlayer();
        if (viewer != null) {
            WorldQuestStore store = WorldQuestStore.get();
            if (store != null) self = com.erikedits.justquests.team.TeamQuests.view(viewer, store.peek(viewer.getUUID()));
        }
        final PlayerQuestData data = self;

        Map<ResourceLocation, Quest> quests = QuestManager.INSTANCE.getQuests();
        // sorted by category, then per-quest sort weight, then id (stable order)
        List<Map.Entry<ResourceLocation, Quest>> entries = quests.entrySet().stream()
            .filter(e -> category == null || e.getValue().category().equalsIgnoreCase(category))
            .filter(e -> viewer == null || Perms.quest(viewer, e.getValue()))
            .sorted(Comparator
                .comparing((Map.Entry<ResourceLocation, Quest> e) -> e.getValue().category(), com.erikedits.justquests.data.Categories.ORDER)
                .thenComparingInt(e -> e.getValue().sort())
                .thenComparing(e -> e.getKey().toString()))
            .toList();

        if (entries.isEmpty()) {
            Component msg = category == null ? Msg.tr("justquests.list.none")
                : Msg.tr("justquests.list.none_category", category);
            src.sendSuccess(() -> msg, false);
            return 0;
        }

        src.sendSuccess(() -> (category == null
            ? Msg.tr("justquests.list.header") : Msg.tr("justquests.list.header_category", category)), false);

        String shownCategory = null;
        for (Map.Entry<ResourceLocation, Quest> entry : entries) {
            ResourceLocation id = entry.getKey();
            Quest quest = entry.getValue();

            // category header (only when listing everything, not when filtered)
            if (category == null && !quest.category().equals(shownCategory)) {
                shownCategory = quest.category();
                final String cat = shownCategory;
                src.sendSuccess(() -> Msg.tr("justquests.list.category", Msg.category(cat)), false);
            }

            // locked teaser: a prerequisite isn't completed yet (Q28); with requires_min, how many
            if (data != null && !quest.unlocked(data::isCompleted) && quest.needed() < quest.requires().size()) {
                src.sendSuccess(() -> Msg.tr("justquests.list.locked_of", id, quest.title().get(lang), quest.needed(), quest.requires().size()), false);
                continue;
            }
            ResourceLocation missing = null;
            if (data != null && !quest.unlocked(data::isCompleted)) {
                for (ResourceLocation req : quest.requires()) {
                    if (!data.isCompleted(req)) { missing = req; break; }
                }
            }
            if (missing != null) {
                Quest reqQuest = QuestManager.INSTANCE.get(missing);
                String reqName = reqQuest != null ? reqQuest.title().get(lang) : missing.toString();
                src.sendSuccess(() -> Msg.tr("justquests.list.locked", id, quest.title().get(lang), reqName), false);
                continue; // teaser only — hide goal and reward
            }

            Component repeatTag = quest.repeatable() ? Msg.tr("justquests.list.repeatable") : Msg.empty();
            Component deathTag = quest.resetOnDeath() ? Msg.tr("justquests.list.reset_on_death") : Msg.empty();
            Component claimTag = viewer == null ? Msg.empty() : com.erikedits.justquests.generator.GenV2.claimTag(id, viewer.getUUID());
            src.sendSuccess(() -> Msg.tr("justquests.list.entry", id, quest.title().get(lang)).append(repeatTag).append(deathTag).append(claimTag).append(rewardTag(data, id)), false);
            String desc = quest.description().get(lang);
            if (!desc.isBlank()) {
                src.sendSuccess(() -> Msg.tr("justquests.list.description", desc), false);
            }

            MutableComponent goals = Msg.tr("justquests.list.goal");
            boolean first = true;
            for (int i : quest.shownOrder()) {
                if (quest.orBefore(i)) goals.append(Msg.lit(" ")).append(Msg.tr("justquests.goal.or").withStyle(net.minecraft.ChatFormatting.GRAY)).append(Msg.lit(" "));
                else if (!first) goals.append(Component.literal("§7, §f"));
                goals.append(quest.shown(i, lang));
                first = false;
            }
            src.sendSuccess(() -> goals, false);

            MutableComponent rewards = Msg.tr("justquests.list.reward");
            List<QuestReward> rs = quest.rewards();
            for (int i = 0; i < rs.size(); i++) {
                if (i > 0) rewards.append(Component.literal("§7, §a"));
                rewards.append(rs.get(i).display());
            }
            if (!rs.isEmpty()) src.sendSuccess(() -> rewards, false);   // no empty "Reward:" line
        }
        return entries.size();
    }

    private static int categories(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        Map<ResourceLocation, Quest> quests = QuestManager.INSTANCE.getQuests();
        if (quests.isEmpty()) {
            src.sendSuccess(() -> Msg.tr("justquests.list.none"), false);
            return 0;
        }
        Map<String, Integer> counts = new TreeMap<>(com.erikedits.justquests.data.Categories.ORDER);
        for (Quest q : quests.values()) {
            counts.merge(q.category(), 1, Integer::sum);
        }
        src.sendSuccess(() -> Msg.tr("justquests.categories.header"), false);
        counts.forEach((cat, n) ->
            src.sendSuccess(() -> Msg.tr("justquests.categories.entry", Msg.category(cat), n, cat), false));
        return counts.size();
    }

    private static int stats(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        CommandSourceStack src = ctx.getSource();
        WorldQuestStore store = WorldQuestStore.get();
        PlayerQuestData data = com.erikedits.justquests.team.TeamQuests.view(player, store == null ? null : store.peek(player.getUUID()));

        int total = QuestManager.INSTANCE.getQuests().size();
        int completed = data == null ? 0 : data.completed.size();
        int active = data == null ? 0 : data.active.size();
        // cap at 100: a player may have completed quests that are no longer loaded
        int pct = total > 0 ? Math.min(100, completed * 100 / total) : 0;

        src.sendSuccess(() -> Msg.tr("justquests.stats.header"), false);
        src.sendSuccess(() -> Msg.tr("justquests.stats.completed", completed, total, pct), false);
        src.sendSuccess(() -> Msg.tr("justquests.stats.active", active), false);

        if (data != null && !data.completed.isEmpty()) {
            Map<String, Integer> byCat = new TreeMap<>(com.erikedits.justquests.data.Categories.ORDER);
            for (ResourceLocation id : data.completed.keySet()) {
                Quest q = QuestManager.INSTANCE.get(id);
                if (q != null) byCat.merge(q.category(), 1, Integer::sum);
            }
            if (!byCat.isEmpty()) {
                src.sendSuccess(() -> Msg.tr("justquests.stats.by_category"), false);
                byCat.forEach((c, n) -> src.sendSuccess(() -> Msg.tr("justquests.stats.category", Msg.category(c), n), false));
            }
            List<Long> times = data.completed.values().stream().filter(t -> t > 0L).sorted().toList();
            if (!times.isEmpty()) {
                java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("yyyy-MM-dd");
                String first = fmt.format(new java.util.Date(times.get(0)));
                String last = fmt.format(new java.util.Date(times.get(times.size() - 1)));
                src.sendSuccess(() -> Msg.tr("justquests.stats.dates", first, last), false);
            }
        }
        return 1;
    }

    private static int leaderboard(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        WorldQuestStore store = WorldQuestStore.get();
        if (store == null) {
            src.sendSuccess(() -> Msg.tr("justquests.leaderboard.no_data"), false);
            return 0;
        }
        MinecraftServer server = src.getServer();
        List<Map.Entry<UUID, PlayerQuestData>> top = store.allPlayers().entrySet().stream()
            .filter(e -> !e.getValue().completed.isEmpty())
            .sorted((a, b) -> Integer.compare(b.getValue().completed.size(), a.getValue().completed.size()))
            .limit(10)
            .toList();
        if (top.isEmpty()) {
            src.sendSuccess(() -> Msg.tr("justquests.leaderboard.none"), false);
            return 0;
        }
        src.sendSuccess(() -> Msg.tr("justquests.leaderboard.header", top.size()), false);
        int rank = 0;
        for (Map.Entry<UUID, PlayerQuestData> e : top) {
            final int r = ++rank;
            final String name = nameFor(server, e.getKey());
            final int n = e.getValue().completed.size();
            src.sendSuccess(() -> Msg.tr("justquests.leaderboard.entry", r, name, n), false);
        }
        return top.size();
    }

    /** Resolves an online player's name, else a short UUID (cross-version safe). */
    private static String nameFor(MinecraftServer server, UUID id) {
        if (server != null) {
            ServerPlayer online = server.getPlayerList().getPlayer(id);
            if (online != null) return online.getName().getString();
        }
        return id.toString().substring(0, 8);
    }

    private static int progress(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String lang = player.clientInformation().language();
        WorldQuestStore store = WorldQuestStore.get();
        PlayerQuestData data = com.erikedits.justquests.team.TeamQuests.view(player, store == null ? null : store.peek(player.getUUID()));
        rewardsReady(ctx.getSource(), data, lang);

        if (data == null || data.active.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Msg.tr("justquests.progress.none"), false);
            return 0;
        }

        ctx.getSource().sendSuccess(() -> Msg.tr("justquests.progress.header"), false);

        for (Map.Entry<ResourceLocation, QuestProgress> entry : data.active.entrySet()) {
            Quest quest = QuestManager.INSTANCE.get(entry.getKey());
            if (quest == null) continue;

            ctx.getSource().sendSuccess(() ->
                Msg.tr("justquests.list.entry", entry.getKey(), quest.title().get(lang)), false);

            QuestProgress prog = entry.getValue();
            for (int i : quest.shownOrder()) {
                QuestObjective obj = quest.objectives().get(i);
                int current = Math.min(prog.get(i), obj.requiredCount());
                int needed = obj.requiredCount();
                String bar = current >= needed ? "§a✓" : "§7" + current + "/" + needed;
                final int idx = i;
                // an alternative of the objective above it reads "or ..."
                MutableComponent or = quest.orBefore(i) ? Msg.tr("justquests.goal.or").withStyle(net.minecraft.ChatFormatting.GRAY).append(Msg.lit(" ")) : Msg.empty();
                MutableComponent line = Component.literal("  ").append(or).append(Msg.lit(bar + " §f")).append(quest.shown(idx, lang));
                // submit_item (0.6.0): a button that hands the items in, for players without the mod too
                if (current < needed && obj instanceof com.erikedits.justquests.data.objective.SubmitItemObjective sub && sub.held(player) > 0
                        && com.erikedits.justquests.progress.GoalEvents.needed(quest, prog, idx)) {
                    line.append(Msg.lit(" ")).append(Msg.button(Msg.tr("justquests.submit.button"), "/quest submit " + entry.getKey(),
                        Msg.tr("justquests.submit.button_hover")));
                }
                ctx.getSource().sendSuccess(() -> line, false);
            }
        }
        return data.active.size();
    }

    private static int accept(CommandContext<CommandSourceStack> ctx, ResourceLocation id) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();

        Quest quest = QuestManager.INSTANCE.get(id);
        if (quest == null) {
            ctx.getSource().sendFailure(Msg.tr("justquests.error.unknown_quest", id));
            return 0;
        }
        if (!Perms.quest(player, quest)) {
            ctx.getSource().sendFailure(Msg.tr("justquests.accept.no_permission"));
            return 0;
        }
        if (quest.team()) return teamReply(ctx, com.erikedits.justquests.team.TeamQuests.accept(player, id, quest));

        WorldQuestStore store = WorldQuestStore.get();
        if (store == null) {
            ctx.getSource().sendFailure(Msg.tr("justquests.error.storage"));
            return 0;
        }
        PlayerQuestData data = store.get(player.getUUID());
        String lang = player.clientInformation().language();

        if (data.isActive(id)) {
            ctx.getSource().sendFailure(Msg.tr("justquests.accept.already_active"));
            return 0;
        }
        if (data.isClaimable(id)) {
            ctx.getSource().sendFailure(Msg.tr("justquests.accept.claim_first", id));
            return 0;
        }

        // prerequisites must be completed first (Q28): all of them, or requires_min of them
        if (!quest.unlocked(data::isCompleted)) {
            if (quest.needed() < quest.requires().size()) {
                ctx.getSource().sendFailure(Msg.tr("justquests.accept.locked_of", quest.needed(), quest.requires().size(),
                    quest.requiredDone(data::isCompleted)));
                return 0;
            }
            for (ResourceLocation req : quest.requires()) {
                if (!data.isCompleted(req)) {
                    Quest reqQuest = QuestManager.INSTANCE.get(req);
                    String reqName = reqQuest != null ? reqQuest.title().get(lang) : req.toString();
                    ctx.getSource().sendFailure(Msg.tr("justquests.accept.locked", reqName));
                    return 0;
                }
            }
        }

        // already completed: only re-acceptable if repeatable and off cooldown (Q26)
        if (data.isCompleted(id)) {
            if (!quest.repeatable()) {
                ctx.getSource().sendFailure(Msg.tr("justquests.accept.done"));
                return 0;
            }
            long cooldownMs = quest.cooldownHours().orElse(0) * 3600_000L;
            if (cooldownMs > 0) {
                long remaining = cooldownMs - (System.currentTimeMillis() - data.completed.getOrDefault(id, 0L));
                if (remaining > 0) {
                    ctx.getSource().sendFailure(Msg.tr("justquests.accept.cooldown", formatDuration(remaining)));
                    return 0;
                }
            }
        }

        Component denied = com.erikedits.justquests.generator.GenV2.claim(id, player.getUUID());
        if (denied != null) {
            ctx.getSource().sendFailure(denied);
            return 0;
        }
        data.accept(id);
        com.erikedits.justquests.progress.QuestProgressService.countEarlier(player, id);
        store.markDirty();
        com.erikedits.justquests.network.QuestNetwork.syncProgress(player);
        ctx.getSource().sendSuccess(() ->
            Msg.tr("justquests.accept.ok", quest.title().get(lang)), false);
        return 1;
    }

    /**
     * /quest accept all: every quest the player may take now, except team quests (they are taken for
     * the whole team) and generated ones (they are claimed one at a time).
     */
    private static int acceptAll(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        WorldQuestStore store = WorldQuestStore.get();
        if (store == null) {
            ctx.getSource().sendFailure(Msg.tr("justquests.error.storage"));
            return 0;
        }
        PlayerQuestData data = store.get(player.getUUID());
        var gen = com.erikedits.justquests.generator.GenV2.get();
        int count = 0;
        for (Map.Entry<ResourceLocation, Quest> e : QuestManager.INSTANCE.getQuests().entrySet()) {
            if (e.getValue().team() || (gen != null && gen.isGenerated(e.getKey().toString()))) continue;
            if (!com.erikedits.justquests.progress.QuestProgressService.available(player, data, e.getKey(), e.getValue())) continue;
            data.accept(e.getKey());
            com.erikedits.justquests.progress.QuestProgressService.countEarlier(player, e.getKey());
            count++;
        }
        if (count == 0) {
            ctx.getSource().sendFailure(Msg.tr("justquests.accept.none"));
            return 0;
        }
        store.markDirty();
        com.erikedits.justquests.network.QuestNetwork.syncProgress(player);
        int n = count;
        ctx.getSource().sendSuccess(() -> Msg.tr("justquests.accept.all", n), false);
        return count;
    }

    /** /quest autoaccept [on|off]: whether quests are accepted by themselves once they get unlocked (null: show it). */
    private static int autoAccept(CommandContext<CommandSourceStack> ctx, Boolean on) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        WorldQuestStore store = WorldQuestStore.get();
        if (store == null) {
            ctx.getSource().sendFailure(Msg.tr("justquests.error.storage"));
            return 0;
        }
        PlayerQuestData data = store.get(player.getUUID());
        boolean before = data.autoAccept.orElse(com.erikedits.justquests.storage.WorldSettings.autoAccept());
        if (on != null) {
            data.autoAccept = java.util.Optional.of(on);
            store.markDirty();
            com.erikedits.justquests.network.QuestNetwork.syncProgress(player);
        }
        boolean now = data.autoAccept.orElse(com.erikedits.justquests.storage.WorldSettings.autoAccept());
        ctx.getSource().sendSuccess(() -> Msg.tr(now ? "justquests.autoaccept.on" : "justquests.autoaccept.off"), false);
        // turned on: what is open already is taken now, not only what unlocks from here on (#23)
        if (now && !before) com.erikedits.justquests.progress.QuestProgressService.acceptOpen(player);
        return 1;
    }

    /** Human-readable remaining time, e.g. "2h 5m" or "3m". */
    private static Component formatDuration(long ms) {
        long totalMin = ms / 60000L;
        long h = totalMin / 60;
        long m = totalMin % 60;
        return h > 0 ? Msg.tr("justquests.time.hours_minutes", h, m) : Msg.tr("justquests.time.minutes", Math.max(1, m));
    }

    private static int abandon(CommandContext<CommandSourceStack> ctx, ResourceLocation id) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();

        WorldQuestStore store = WorldQuestStore.get();
        PlayerQuestData data = store == null ? null : store.peek(player.getUUID());
        if (data == null || !data.isActive(id)) {
            com.erikedits.justquests.team.TeamQuests.Result team = com.erikedits.justquests.team.TeamQuests.abandon(player, id);
            if (team != null) return teamReply(ctx, team);
            ctx.getSource().sendFailure(Msg.tr("justquests.abandon.not_active"));
            return 0;
        }

        data.abandon(id);
        store.markDirty();
        com.erikedits.justquests.generator.GenV2.abandoned(id, player.getUUID());
        com.erikedits.justquests.network.QuestNetwork.syncProgress(player);
        Quest quest = QuestManager.INSTANCE.get(id);
        String title = quest != null ? quest.title().get(player.clientInformation().language()) : id.toString();
        ctx.getSource().sendSuccess(() ->
            Msg.tr("justquests.abandon.ok", title), false);
        return 1;
    }

    private static void genSay(CommandSourceStack src, String msg) {
        src.sendSuccess(() -> Component.literal(msg), false);
    }

    /** /quest claim <id> [n]: n picks the reward of a quest with a choice (1 = first option). */
    private static int claim(CommandContext<CommandSourceStack> ctx, ResourceLocation id, int pick) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        com.erikedits.justquests.team.TeamQuests.settle(player);   // team rewards from while they were away
        WorldQuestStore store = WorldQuestStore.get();
        PlayerQuestData data = store == null ? null : store.peek(player.getUUID());
        Quest quest = QuestManager.INSTANCE.get(id);
        if (data == null || quest == null || !data.isClaimable(id)) {
            ctx.getSource().sendFailure(Msg.tr("justquests.rewards.nothing"));
            return 0;
        }
        String lang = lang(ctx.getSource());
        com.erikedits.justquests.data.reward.ChoiceReward choice = com.erikedits.justquests.data.reward.ChoiceReward.of(quest);
        if (choice != null && (pick < 1 || pick > choice.options().size())) {
            showChoice(ctx.getSource(), id, quest.title().get(lang), choice);
            return 0;
        }
        com.erikedits.justquests.progress.QuestProgressService.claim(player, data, id, pick - 1);
        store.markDirty();
        com.erikedits.justquests.network.QuestNetwork.syncProgress(player);
        say(ctx.getSource(), Msg.tr("justquests.rewards.claimed", quest.title().get(lang)));
        return 1;
    }

    /** /quest submit [id] (0.6.0): hands in the items submit_item goals still need. */
    private static int submit(CommandContext<CommandSourceStack> ctx, ResourceLocation id) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        java.util.List<ResourceLocation> open = com.erikedits.justquests.progress.GoalEvents.submittable(player);
        if (id != null ? !open.contains(id) : open.isEmpty()) {
            ctx.getSource().sendFailure(Msg.tr("justquests.submit.nothing_wanted"));
            return 0;
        }
        int n = com.erikedits.justquests.progress.GoalEvents.submit(player, id);
        if (n <= 0) {
            ctx.getSource().sendFailure(Msg.tr("justquests.submit.none_held"));
            return 0;
        }
        say(ctx.getSource(), Msg.tr("justquests.submit.done", n));
        return n;
    }

    /** /quest claim without an id: every waiting reward at once; quests with a choice ask for the pick. */
    private static int claimAll(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        com.erikedits.justquests.team.TeamQuests.settle(player);   // team rewards from while they were away
        WorldQuestStore store = WorldQuestStore.get();
        PlayerQuestData data = store == null ? null : store.peek(player.getUUID());
        String lang = lang(ctx.getSource());
        int n = 0;
        String last = "";
        java.util.List<ResourceLocation> choose = new java.util.ArrayList<>();
        if (data != null && !data.pendingClaim.isEmpty()) {
            for (ResourceLocation id : new java.util.ArrayList<>(data.pendingClaim.keySet())) {
                Quest quest = QuestManager.INSTANCE.get(id);
                if (quest != null && com.erikedits.justquests.data.reward.ChoiceReward.of(quest) != null) {
                    choose.add(id);
                } else if (com.erikedits.justquests.progress.QuestProgressService.claim(player, data, id)) {
                    n++;
                    last = quest.title().get(lang);
                }
            }
            store.markDirty();
            com.erikedits.justquests.network.QuestNetwork.syncProgress(player);
        }
        if (n > 0) {
            say(ctx.getSource(), n == 1 ? Msg.tr("justquests.rewards.claimed", last) : Msg.tr("justquests.rewards.claimed_all", n));
        }
        for (ResourceLocation id : choose) {
            Quest quest = QuestManager.INSTANCE.get(id);
            showChoice(ctx.getSource(), id, quest.title().get(lang), com.erikedits.justquests.data.reward.ChoiceReward.of(quest));
        }
        if (n == 0 && choose.isEmpty()) {
            ctx.getSource().sendFailure(Msg.tr("justquests.rewards.none"));
            return 0;
        }
        return n;
    }

    /** "Choose your reward for X:" and one clickable line per option. */
    private static void showChoice(CommandSourceStack src, ResourceLocation id, String title,
                                   com.erikedits.justquests.data.reward.ChoiceReward choice) {
        say(src, Msg.tr("justquests.rewards.pick", title));
        for (int i = 0; i < choice.options().size(); i++) {
            say(src, Msg.button(Msg.tr("justquests.rewards.option", i + 1, choice.options().get(i).display()),
                "/quest claim " + id + " " + (i + 1), Msg.tr("justquests.rewards.option_hover")));
        }
    }

    /** "Rewards ready: <quest> [Claim rewards]" for every finished quest whose rewards wait. */
    private static void rewardsReady(CommandSourceStack src, PlayerQuestData data, String lang) {
        if (data == null) return;
        for (ResourceLocation id : data.pendingClaim.keySet()) {
            Quest quest = QuestManager.INSTANCE.get(id);
            if (quest == null) continue;
            say(src, Msg.tr("justquests.rewards.ready", quest.title().get(lang)).append(Msg.lit(" "))
                .append(com.erikedits.justquests.progress.QuestProgressService.claimButton(id)));
        }
    }

    /** A clickable " [Claim rewards]" behind quests in /quest list whose rewards wait. */
    private static Component rewardTag(PlayerQuestData data, ResourceLocation id) {
        return data != null && data.isClaimable(id)
            ? Msg.lit(" ").append(com.erikedits.justquests.progress.QuestProgressService.claimButton(id)) : Msg.empty();
    }

    // ---- 0.7.2: the problems of the quest files, in the game ----

    private static final int CHECK_PAGE = 8;

    /** /quest check [page]: what the checks of the quest files found since they were last read, 8 to a page. */
    private static int check(CommandContext<CommandSourceStack> ctx, int page) {
        java.util.List<String> all = com.erikedits.justquests.data.QuestCheck.problems();
        CommandSourceStack src = ctx.getSource();
        if (all.isEmpty()) {
            say(src, Msg.tr("justquests.check.none"));
            return 0;
        }
        int pages = (all.size() + CHECK_PAGE - 1) / CHECK_PAGE;
        int p = Math.max(1, Math.min(page, pages));
        say(src, Msg.tr("justquests.check.header", all.size(), p, pages));
        for (String line : all.subList((p - 1) * CHECK_PAGE, Math.min(all.size(), p * CHECK_PAGE))) say(src, Msg.lit("\u00a77- " + line));
        if (p < pages) say(src, Msg.button(Msg.tr("justquests.check.next"), "/quest check " + (p + 1), Msg.tr("justquests.check.next_hover")));
        return all.size();
    }

    /** An operator joins, or a reload brought new problems: one line with a button that lists them. */
    public static void checkNotice(net.minecraft.server.level.ServerPlayer player) {
        int n = com.erikedits.justquests.data.QuestCheck.problems().size();
        if (n == 0 || !Perms.check(player, "justquests.admin.check", true)) return;
        if (!com.erikedits.justquests.data.QuestCheck.tellOnce(player.getUUID())) return;   // #30: once per join and change
        player.sendSystemMessage(Msg.tr("justquests.check.notice", n).append(Msg.lit(" "))
            .append(Msg.button(Msg.tr("justquests.check.show"), "/quest check", Msg.tr("justquests.check.show_hover"))));
    }

    private static void say(CommandSourceStack src, Component msg) {
        src.sendSuccess(() -> msg, false);
    }

    private static void genFail(CommandSourceStack src, String msg) {
        src.sendFailure(Component.literal(msg));
    }

    private static int difficultyShow(CommandContext<CommandSourceStack> ctx) {
        say(ctx.getSource(), Msg.tr("justquests.difficulty.show", com.erikedits.justquests.storage.WorldSettings.difficulty()));
        return 1;
    }

    private static int difficultySet(CommandContext<CommandSourceStack> ctx, String value) {
        if (com.erikedits.justquests.storage.WorldSettings.global("difficulty")) {
            ctx.getSource().sendFailure(Msg.tr("justquests.settings.global", "difficulty"));
            return 0;
        }
        com.erikedits.justquests.storage.WorldSettings.setDifficulty(value);
        net.minecraft.server.MinecraftServer server = ctx.getSource().getServer();
        if (server != null) com.erikedits.justquests.storage.WorldSettings.save(server);
        com.erikedits.justquests.generator.GenV2.reloadConfig();
        say(ctx.getSource(), Msg.tr("justquests.difficulty.set", value));
        return 1;
    }

    private static int generatorLines(CommandContext<CommandSourceStack> ctx, String text) {
        for (String line : text.split("\n")) genSay(ctx.getSource(), line.startsWith("§") ? line : "§7" + line);
        return 1;
    }

    private static int mainQuestsStatus(CommandContext<CommandSourceStack> ctx) {
        boolean on = com.erikedits.justquests.storage.WorldSettings.mainQuests();
        ctx.getSource().sendSuccess(() -> Msg.tr("justquests.mainquests.status", Msg.tr(on ? "justquests.on" : "justquests.off")), false);
        return 1;
    }

    private static int setMainQuests(CommandContext<CommandSourceStack> ctx, boolean enabled) {
        if (com.erikedits.justquests.storage.WorldSettings.global("mainQuests")) {
            ctx.getSource().sendFailure(Msg.tr("justquests.settings.global", "mainQuests"));
            return 0;
        }
        com.erikedits.justquests.storage.WorldSettings.setMainQuests(enabled);
        net.minecraft.server.MinecraftServer server = ctx.getSource().getServer();
        if (server != null) {
            com.erikedits.justquests.storage.WorldSettings.save(server);
            com.erikedits.justquests.network.QuestNetwork.syncAll(server);
        }
        ctx.getSource().sendSuccess(() -> (enabled ? Msg.tr("justquests.mainquests.enabled") : Msg.tr("justquests.mainquests.disabled")), false);
        return 1;
    }

    /** /quest fields (0.6.4): writes the missing quest fields (as null) into the world's quest files now. */
    private static int fields(CommandContext<CommandSourceStack> ctx) {
        com.erikedits.justquests.storage.QuestFields.Result r = com.erikedits.justquests.storage.QuestFieldsHost.runNow(ctx.getSource().getServer());
        com.erikedits.justquests.storage.CustomQuestLoader.load();
        ctx.getSource().sendSuccess(() -> Msg.tr(r.fields > 0 ? "justquests.fields.done" : "justquests.fields.none", r.fields, r.quests, r.files), false);
        if (!r.problems.isEmpty()) ctx.getSource().sendSuccess(() -> Msg.tr("justquests.fields.problems", r.problems.size()), false);
        return 1;
    }

    private static int reload(CommandContext<CommandSourceStack> ctx) {
        com.erikedits.justquests.storage.WorldSettings.load(ctx.getSource().getServer());
        com.erikedits.justquests.generator.GenV2.reloadConfig();
        com.erikedits.justquests.storage.CustomQuestLoader.load();
        com.erikedits.justquests.network.QuestNetwork.syncAll(ctx.getSource().getServer());
        int count = QuestManager.INSTANCE.getQuests().size();
        ctx.getSource().sendSuccess(() -> Msg.tr("justquests.reload.done", count), false);
        return 1;
    }

    private static int reroll(CommandContext<CommandSourceStack> ctx) {
        int n = com.erikedits.justquests.generator.GenV2.reroll();
        if (n < 0) {
            ctx.getSource().sendSuccess(() -> Msg.tr("justquests.reroll.disabled"), false);
        } else {
            final int count = n;
            ctx.getSource().sendSuccess(() -> Msg.tr("justquests.reroll.done", count), false);
        }
        return 1;
    }

    private static int test(CommandContext<CommandSourceStack> ctx) {
        String summary = SelfTest.run(ctx.getSource());
        ctx.getSource().sendSuccess(() -> Component.literal(summary), false);
        return 1;
    }

    /** /quest team: teams for team quests. */
    private static int team(CommandContext<CommandSourceStack> ctx, String sub, String arg) throws CommandSyntaxException {
        return teamReply(ctx, com.erikedits.justquests.team.TeamQuests.command(ctx.getSource().getPlayerOrException(), sub, arg));
    }

    /** A team result's lines: as feedback when it worked, as an error otherwise. */
    private static int teamReply(CommandContext<CommandSourceStack> ctx, com.erikedits.justquests.team.TeamQuests.Result result) {
        for (Component line : result.lines()) {
            if (result.ok()) ctx.getSource().sendSuccess(() -> line, false);
            else ctx.getSource().sendFailure(line);
        }
        return result.ok() ? 1 : 0;
    }

    // --- badges and the JustQuests Discord (0.6.0) -----------------------

    private static int badges(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer player = src.getPlayerOrException();
        String lang = lang(src);
        WorldQuestStore store = WorldQuestStore.get();
        PlayerQuestData data = store == null ? null : store.peek(player.getUUID());
        var all = com.erikedits.justquests.badge.Badges.sorted();
        var earned = com.erikedits.justquests.badge.Badges.earned(data);
        src.sendSuccess(() -> Msg.tr("justquests.badges.title", earned.size(), all.size()).withStyle(ChatFormatting.GOLD), false);
        if (earned.isEmpty()) src.sendSuccess(() -> Msg.tr("justquests.badges.none").withStyle(ChatFormatting.GRAY), false);
        for (ResourceLocation id : earned) {
            com.erikedits.justquests.data.Badge b = com.erikedits.justquests.badge.Badges.get(id);
            src.sendSuccess(() -> Msg.lit(" " + b.sign() + " ").withStyle(st -> st.withColor(b.rgb()))
                .append(Msg.lit(b.name().get(lang)).withStyle(ChatFormatting.WHITE))
                .append(Msg.lit(b.description().isBlank() ? "" : " - " + b.description().get(lang)).withStyle(ChatFormatting.GRAY)), false);
        }
        for (var e : all) {
            com.erikedits.justquests.data.Badge b = e.getValue();
            if (earned.contains(e.getKey()) || b.secret()) continue;
            String how = !b.how().isBlank() ? b.how().get(lang) : b.description().get(lang);
            src.sendSuccess(() -> Msg.tr("justquests.badges.open", b.name().get(lang), how).withStyle(ChatFormatting.DARK_GRAY), false);
        }
        ResourceLocation shown = com.erikedits.justquests.badge.Badges.shown(data);
        if (shown != null) {
            String name = com.erikedits.justquests.badge.Badges.get(shown).name().get(lang);
            src.sendSuccess(() -> Msg.tr("justquests.badges.shown", name, "/quest badges show <badge|none>").withStyle(ChatFormatting.GRAY), false);
        }
        Component discord = com.erikedits.justquests.discord.DiscordLink.status(player);
        src.sendSuccess(() -> discord, false);
        if (Perms.admin("badges").test(src)) {
            com.erikedits.justquests.discord.DiscordLink.requestStatus().forEach((ns, status) ->
                src.sendSuccess(() -> Msg.tr("justquests.badges.request", ns, status).withStyle(ChatFormatting.DARK_AQUA), false));
        }
        return earned.size();
    }

    private static int badgeShow(CommandContext<CommandSourceStack> ctx, String which) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer player = src.getPlayerOrException();
        WorldQuestStore store = WorldQuestStore.get();
        if (store == null) return 0;
        PlayerQuestData data = store.get(player.getUUID());
        String w = which.trim();
        if (w.equals("none")) {
            data.shownBadge = java.util.Optional.of("none");
            src.sendSuccess(() -> Msg.tr("justquests.badges.show_none"), false);
        } else {
            ResourceLocation id = ResourceLocation.tryParse(w.contains(":") ? w : "justquests:" + w);
            if (id == null || !data.badges.containsKey(id) || com.erikedits.justquests.badge.Badges.get(id) == null) {
                src.sendFailure(Msg.tr("justquests.badges.not_earned", w));
                return 0;
            }
            data.shownBadge = java.util.Optional.of(id.toString());
            String name = com.erikedits.justquests.badge.Badges.get(id).name().get(lang(src));
            src.sendSuccess(() -> Msg.tr("justquests.badges.show_set", name), false);
        }
        store.markDirty();
        com.erikedits.justquests.badge.NameSign.refresh(player);
        com.erikedits.justquests.network.QuestNetwork.syncProgress(player);
        return 1;
    }

    private static int adminBadge(CommandContext<CommandSourceStack> ctx, boolean give, ResourceLocation badge) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        com.erikedits.justquests.data.Badge b = com.erikedits.justquests.badge.Badges.get(badge);
        if (b == null) {
            src.sendFailure(Msg.tr("justquests.badges.unknown", badge.toString()));
            return 0;
        }
        String name = b.name().get(lang(src));
        String who = target.getName().getString();
        boolean done = give ? com.erikedits.justquests.badge.Badges.give(target, badge) : com.erikedits.justquests.badge.Badges.take(target, badge);
        if (!done) {
            src.sendFailure(Msg.tr(give ? "justquests.badges.has_already" : "justquests.badges.has_not", who, name));
            return 0;
        }
        src.sendSuccess(() -> Msg.tr(give ? "justquests.badges.given" : "justquests.badges.taken", name, who), true);
        return 1;
    }

    private static int discordLink(CommandContext<CommandSourceStack> ctx, String code) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        com.erikedits.justquests.discord.DiscordLink.link(src.getPlayerOrException(), code, c -> src.sendSuccess(() -> c, false));
        return 1;
    }

    private static int discordUnlink(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        com.erikedits.justquests.discord.DiscordLink.unlink(src.getPlayerOrException(), c -> src.sendSuccess(() -> c, false));
        return 1;
    }

    private static int discordStatus(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        Component status = com.erikedits.justquests.discord.DiscordLink.status(src.getPlayerOrException());
        src.sendSuccess(() -> status, false);
        return 1;
    }

    private static int discordSetup(CommandContext<CommandSourceStack> ctx, String token) {
        CommandSourceStack src = ctx.getSource();
        // the token is not repeated (chat, log)
        return com.erikedits.justquests.discord.DiscordPack.setup(token, c -> src.sendSuccess(() -> c, false));
    }

    private static int discord(CommandContext<CommandSourceStack> ctx) {
        ctx.getSource().sendSuccess(
            com.erikedits.justquests.community.CommunityHints::discordMessage, false);
        return 1;
    }

    // --- admin (OP, permission level 2) ---------------------------------

    private static int adminView(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        CommandSourceStack src = ctx.getSource();
        WorldQuestStore store = WorldQuestStore.get();
        PlayerQuestData data = store == null ? null : store.peek(target.getUUID());
        String name = target.getName().getString();
        if (data == null || (data.active.isEmpty() && data.completed.isEmpty())) {
            src.sendSuccess(() -> Msg.tr("justquests.admin.view_none", name), false);
            return 0;
        }
        src.sendSuccess(() -> Msg.tr("justquests.admin.view_header", name, data.active.size(), data.completed.size()), false);
        data.active.keySet().forEach(id -> src.sendSuccess(() -> Msg.tr("justquests.admin.view_active", id), false));
        data.completed.keySet().forEach(id -> src.sendSuccess(() -> Msg.tr("justquests.admin.view_done", id), false));
        return 1;
    }

    private static int adminResetAll(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        String name = target.getName().getString();
        WorldQuestStore store = WorldQuestStore.get();
        if (store != null && store.has(target.getUUID())) {
            PlayerQuestData data = store.get(target.getUUID());
            com.erikedits.justquests.generator.GenV2.releaseAllFor(target.getUUID());
            data.active.clear();
            data.completed.clear();
            data.pendingClaim.clear();
            store.markDirty();
        }
        com.erikedits.justquests.network.QuestNetwork.syncProgress(target);
        ctx.getSource().sendSuccess(() -> Msg.tr("justquests.admin.reset_all", name), true);
        return 1;
    }

    private static int adminResetOne(CommandContext<CommandSourceStack> ctx, ResourceLocation id) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        String name = target.getName().getString();
        WorldQuestStore store = WorldQuestStore.get();
        if (store != null) {
            PlayerQuestData data = store.peek(target.getUUID());
            if (data != null) {
                if (data.isActive(id)) com.erikedits.justquests.generator.GenV2.abandoned(id, target.getUUID());
                data.active.remove(id);
                data.completed.remove(id);
                if (data.pendingClaim.remove(id) != null) com.erikedits.justquests.generator.GenV2.rewardsClaimed(id, target.getUUID());
                store.markDirty();
            }
        }
        com.erikedits.justquests.network.QuestNetwork.syncProgress(target);
        ctx.getSource().sendSuccess(() -> Msg.tr("justquests.admin.reset_one", id, name), true);
        return 1;
    }

    private static int adminComplete(CommandContext<CommandSourceStack> ctx, ResourceLocation id) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        CommandSourceStack src = ctx.getSource();
        Quest quest = QuestManager.INSTANCE.get(id);
        if (quest == null) {
            src.sendFailure(Msg.tr("justquests.error.unknown_quest", id));
            return 0;
        }
        WorldQuestStore store = WorldQuestStore.get();
        if (store == null) {
            src.sendFailure(Msg.tr("justquests.error.storage"));
            return 0;
        }
        PlayerQuestData data = store.get(target.getUUID());
        com.erikedits.justquests.progress.QuestProgressService.finish(target, data, id, quest);
        store.markDirty();
        com.erikedits.justquests.progress.QuestProgressService.unlocks(target);
        String name = target.getName().getString();
        com.erikedits.justquests.network.QuestNetwork.syncProgress(target);
        src.sendSuccess(() -> Msg.tr("justquests.admin.complete", id, name), true);
        return 1;
    }
}
