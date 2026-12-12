package com.erikedits.justquests.plugin.command;

import com.erikedits.justquests.plugin.Community;
import com.erikedits.justquests.plugin.JustQuestsPlugin;
import com.erikedits.justquests.plugin.data.PlayerData;
import com.erikedits.justquests.plugin.gui.MainMenu;
import com.erikedits.justquests.plugin.progress.ProgressService;
import com.erikedits.justquests.plugin.progress.QuestStatus;
import com.erikedits.justquests.plugin.quest.Objective;
import com.erikedits.justquests.plugin.quest.Quest;
import com.erikedits.justquests.plugin.quest.Reward;
import com.erikedits.justquests.plugin.team.Parties;
import com.erikedits.justquests.plugin.team.Party;
import com.erikedits.justquests.plugin.text.Lang;
import com.erikedits.justquests.plugin.text.Text;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * /quest (also /quests and /jq): without arguments it opens the quest book; the subcommands are the
 * mod's, plus book, track and bossbar. Player subcommands need justquests.command.&lt;name&gt;
 * (everyone by default), operator ones justquests.admin.&lt;name&gt; (operators by default).
 */
public final class QuestCommand implements TabExecutor {
    public static final List<String> PLAYER = List.of("open", "list", "categories", "stats", "leaderboard", "progress",
        "accept", "abandon", "claim", "submit", "track", "bossbar", "book", "goal", "team", "discord", "autoaccept", "badges");
    public static final List<String> ADMIN = List.of("reload", "fields", "reroll", "mainquests", "difficulty", "generator", "npc", "test", "admin");

    private final JustQuestsPlugin plugin;

    public QuestCommand(JustQuestsPlugin plugin) {
        this.plugin = plugin;
    }

    private static void say(CommandSender s, BaseComponent msg) {
        if (s instanceof Player p) com.erikedits.justquests.plugin.text.Chat.send(p, msg);
        else s.sendMessage(msg.toLegacyText());
    }

    private void say(CommandSender s, String key, Object... args) {
        say(s, Text.tr(Lang.of(s), key, args));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // one at a time with the events (0.6.1: Folia)
        return com.erikedits.justquests.plugin.Tasks.locked(() -> command(sender, label, args));
    }

    private boolean command(CommandSender sender, String label, String[] args) {
        String sub = args.length == 0 ? "open" : args[0].toLowerCase(Locale.ROOT);
        boolean admin = ADMIN.contains(sub);
        if (!PLAYER.contains(sub) && !admin) {
            help(sender, label);
            return true;
        }
        if (!plugin.allowed(sender, (admin ? "justquests.admin." : "justquests.command.") + sub, admin)) {
            say(sender, "justquests.plugin.no_permission");
            return true;
        }
        String[] rest = java.util.Arrays.copyOfRange(args, Math.min(1, args.length), args.length);
        switch (sub) {
            case "open" -> withPlayer(sender, p -> new MainMenu(plugin, p).open());
            case "list" -> list(sender, rest.length > 0 ? rest[0] : null);
            case "categories" -> categories(sender);
            case "stats" -> withPlayer(sender, p -> stats(p));
            case "leaderboard" -> leaderboard(sender);
            case "progress" -> withPlayer(sender, p -> progress(p));
            case "accept" -> withPlayer(sender, p -> {
                if (rest.length < 1) say(p, "justquests.plugin.usage", "/" + label + " accept <quest|all>");
                else if (rest[0].equalsIgnoreCase("all")) {
                    int n = plugin.progress().acceptAll(p);
                    say(p, n > 0 ? "justquests.accept.all" : "justquests.accept.none", n);
                } else say(p, plugin.progress().accept(p, id(rest[0])).message());
            });
            case "autoaccept" -> withPlayer(sender, p -> {
                PlayerData d = plugin.store().get(p.getUniqueId());
                boolean before = d.autoAccept != null ? d.autoAccept : plugin.settings().autoAccept;
                if (rest.length > 0 && List.of("on", "off").contains(rest[0].toLowerCase(Locale.ROOT))) {
                    d.autoAccept = rest[0].equalsIgnoreCase("on");
                    plugin.store().markDirty(p.getUniqueId());
                }
                boolean on = d.autoAccept != null ? d.autoAccept : plugin.settings().autoAccept;
                say(p, on ? "justquests.autoaccept.on" : "justquests.autoaccept.off");
                // turned on: what is open already is taken now, not only what unlocks from here on (#23)
                if (on && !before) plugin.progress().acceptOpen(p);
            });
            case "abandon" -> withPlayer(sender, p -> {
                if (rest.length < 1) say(p, "justquests.plugin.usage", "/" + label + " abandon <quest>");
                else say(p, plugin.progress().abandon(p, id(rest[0])).message());
            });
            case "claim" -> withPlayer(sender, p -> {
                if (rest.length < 1) claimAll(p);
                else claim(p, id(rest[0]), rest.length > 1 ? parseInt(rest[1]) : 0);
            });
            case "submit" -> withPlayer(sender, p -> submit(p, rest.length > 0 ? id(rest[0]) : null));
            case "track" -> withPlayer(sender, p -> track(p, rest.length > 0 ? id(rest[0]) : null));
            case "bossbar" -> withPlayer(sender, p -> {
                PlayerData d = plugin.store().get(p.getUniqueId());
                d.bossbar = rest.length > 0 ? rest[0].equalsIgnoreCase("on") : !d.bossbar;
                plugin.store().markDirty(p.getUniqueId());
                plugin.tracker().update(p);
                say(p, d.bossbar ? "justquests.plugin.bossbar.on" : "justquests.plugin.bossbar.off");
            });
            case "book" -> withPlayer(sender, p -> say(p, plugin.book().give(p) ? "justquests.plugin.book.given" : "justquests.plugin.book.has"));
            case "goal" -> {
                if (!plugin.generator().goalActive()) say(sender, "justquests.plugin.goal.none");
                else plugin.generator().goalLines(Lang.of(sender), sender instanceof Player p ? p.getUniqueId() : null).forEach(l -> say(sender, l));
            }
            case "team" -> withPlayer(sender, p -> team(p, label, rest));
            case "discord" -> {
                if (rest.length == 0) say(sender, Community.discord(Lang.of(sender)));
                else if (rest[0].equalsIgnoreCase("setup")) discordSetup(sender, label, rest);
                else withPlayer(sender, p -> discord(p, label, rest));
            }
            case "badges" -> withPlayer(sender, p -> badges(p, label, rest));
            case "reroll" -> {
                int n = plugin.generator().reroll();
                if (n < 0) say(sender, "justquests.plugin.reroll.disabled");
                else say(sender, "justquests.reroll.done", n);
            }
            case "difficulty" -> {
                if (rest.length == 0 || !List.of("easy", "normal", "hard").contains(rest[0].toLowerCase(Locale.ROOT))) {
                    say(sender, "justquests.difficulty.show", plugin.settings().difficulty);
                } else {
                    plugin.setDifficulty(rest[0].toLowerCase(Locale.ROOT));
                    say(sender, "justquests.difficulty.set", plugin.settings().difficulty);
                }
            }
            case "generator" -> generator(sender, label, rest);
            case "npc" -> withPlayer(sender, p -> npc(p, label, rest));
            case "reload" -> {
                int n = plugin.reload();
                say(sender, "justquests.plugin.reload.done", n);
            }
            case "fields" -> {
                com.erikedits.justquests.plugin.quest.QuestFields.Result r = plugin.questFields();
                say(sender, r.fields > 0 ? "justquests.fields.done" : "justquests.fields.none", r.fields, r.quests, r.files);
                if (!r.problems.isEmpty()) say(sender, "justquests.fields.problems", r.problems.size());
            }
            case "mainquests" -> mainQuests(sender, rest);
            case "test" -> plugin.selfTest().forEach(line -> say(sender, Text.lit(line)));
            case "admin" -> admin(sender, label, rest);
            default -> help(sender, label);
        }
        return true;
    }

    private void withPlayer(CommandSender sender, java.util.function.Consumer<Player> action) {
        if (sender instanceof Player p) action.accept(p);
        else say(sender, "justquests.plugin.players_only");
    }

    /** "first_steps" -> "justquests:first_steps". */
    private static String id(String s) {
        s = s.toLowerCase(Locale.ROOT);
        return s.contains(":") ? s : "justquests:" + s;
    }

    /** The quests a player sees (not other players' personal quests); all of them for the console. */
    private Collection<Quest> quests(CommandSender sender) {
        return sender instanceof Player p ? plugin.visibleQuests(p) : plugin.quests().all().values();
    }

    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void help(CommandSender s, String label) {
        String lang = Lang.of(s);
        say(s, Text.tr(lang, "justquests.plugin.help.header"));
        for (String sub : PLAYER) {
            if (plugin.allowed(s, "justquests.command." + sub, false)) {
                say(s, Text.lit("§e/" + label + " " + sub + " §7- " + Text.legacy(lang, "justquests.plugin.help." + sub)));
            }
        }
        for (String sub : ADMIN) {
            if (plugin.allowed(s, "justquests.admin." + sub, true)) {
                say(s, Text.lit("§6/" + label + " " + sub + " §7- " + Text.legacy(lang, "justquests.plugin.help." + sub)));
            }
        }
    }

    // --- player subcommands -------------------------------------------------------------------

    private void list(CommandSender src, String category) {
        String lang = Lang.of(src);
        Player viewer = src instanceof Player p ? p : null;
        PlayerData data = viewer == null ? null : plugin.view(viewer.getUniqueId());
        List<Quest> entries = quests(src).stream()
            .filter(q -> category == null || q.category().equalsIgnoreCase(category))
            .sorted(Comparator.comparing(Quest::category, com.erikedits.justquests.plugin.quest.Categories.ORDER).thenComparingInt(Quest::sort).thenComparing(Quest::id))
            .collect(Collectors.toList());
        if (entries.isEmpty()) {
            say(src, category == null ? Text.tr(lang, "justquests.list.none") : Text.tr(lang, "justquests.list.none_category", category));
            return;
        }
        say(src, category == null ? Text.tr(lang, "justquests.list.header") : Text.tr(lang, "justquests.list.header_category", category));
        String shown = null;
        for (Quest q : entries) {
            if (category == null && !q.category().equals(shown)) {
                shown = q.category();
                say(src, Text.tr(lang, "justquests.list.category", plugin.categoryName(lang, shown)));
            }
            String missing = plugin.progress().missingRequirement(data, q);
            if (data != null && missing != null) {
                say(src, q.needed() < q.requires().size()
                    ? Text.tr(lang, "justquests.list.locked_of", q.id(), q.title().get(lang), q.needed(), q.requires().size())
                    : Text.tr(lang, "justquests.list.locked", q.id(), q.title().get(lang), plugin.progress().title(missing, lang)));
                continue;
            }
            TextComponent line = new TextComponent("");
            line.addExtra(Text.tr(lang, "justquests.list.entry", q.id(), q.title().get(lang)));
            if (q.repeatable()) line.addExtra(Text.tr(lang, "justquests.list.repeatable"));
            if (q.resetOnDeath()) line.addExtra(Text.tr(lang, "justquests.list.reset_on_death"));
            if (q.team()) line.addExtra(Text.tr(lang, "justquests.team.tag"));
            if (viewer != null) {
                BaseComponent tag = plugin.generated().tag(q.id(), viewer.getUniqueId(), lang);
                if (tag != null) line.addExtra(tag);
            }
            if (data != null && data.isClaimable(q.id())) {
                line.addExtra(" ");
                line.addExtra(plugin.progress().claimButton(lang, q.id()));
            } else if (viewer != null && QuestStatus.of(plugin, viewer.getUniqueId(), data, q) == QuestStatus.AVAILABLE) {
                line.addExtra(" ");
                line.addExtra(Text.button(Text.tr(lang, "justquests.plugin.accept_button"), "/quest accept " + q.id(),
                    Text.tr(lang, "justquests.plugin.gui.click_accept")));
            }
            say(src, line);
            String desc = q.description().get(lang);
            if (!desc.isBlank()) say(src, Text.tr(lang, "justquests.list.description", desc));
            BaseComponent goals = Text.tr(lang, "justquests.list.goal");
            boolean first = true;
            for (int i : q.shownOrder()) {
                if (q.orBefore(i)) goals.addExtra(Text.lit(" §7" + Text.legacy(lang, "justquests.goal.or") + " §f"));
                else if (!first) goals.addExtra(Text.lit("§7, §f"));
                goals.addExtra(q.shown(i, lang));
                first = false;
            }
            say(src, goals);
            BaseComponent rewards = Text.tr(lang, "justquests.list.reward");
            for (int i = 0; i < q.rewards().size(); i++) {
                if (i > 0) rewards.addExtra(Text.lit("§7, §a"));
                rewards.addExtra(q.rewards().get(i).display(lang));
            }
            if (!q.rewards().isEmpty()) say(src, rewards);   // no empty "Reward:" line
        }
    }

    private void categories(CommandSender src) {
        String lang = Lang.of(src);
        Map<String, Integer> counts = new TreeMap<>(com.erikedits.justquests.plugin.quest.Categories.ORDER);
        for (Quest q : quests(src)) counts.merge(q.category(), 1, Integer::sum);
        if (counts.isEmpty()) {
            say(src, "justquests.list.none");
            return;
        }
        say(src, "justquests.categories.header");
        counts.forEach((cat, n) -> say(src, Text.tr(lang, "justquests.categories.entry", plugin.categoryName(lang, cat), n, cat)));
    }

    private void stats(Player player) {
        String lang = Lang.of(player);
        PlayerData data = plugin.view(player.getUniqueId());
        Collection<Quest> visible = plugin.visibleQuests(player);
        int total = visible.size();
        int completed = MainMenu.completedOf(data, visible);
        int active = data == null ? 0 : data.active.size();
        int pct = total > 0 ? Math.min(100, completed * 100 / total) : 0;
        say(player, "justquests.stats.header");
        say(player, "justquests.stats.completed", completed, total, pct);
        say(player, "justquests.stats.active", active);
        if (data != null && !data.completed.isEmpty()) {
            Map<String, Integer> byCat = new TreeMap<>(com.erikedits.justquests.plugin.quest.Categories.ORDER);
            for (String id : data.completed.keySet()) {
                Quest q = plugin.quests().get(id);
                if (q != null) byCat.merge(q.category(), 1, Integer::sum);
            }
            if (!byCat.isEmpty()) {
                say(player, "justquests.stats.by_category");
                byCat.forEach((c, n) -> say(player, Text.tr(lang, "justquests.stats.category", plugin.categoryName(lang, c), n)));
            }
            List<Long> times = data.completed.values().stream().filter(t -> t > 0L).sorted().toList();
            if (!times.isEmpty()) {
                SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd");
                say(player, "justquests.stats.dates", fmt.format(new Date(times.get(0))), fmt.format(new Date(times.get(times.size() - 1))));
            }
        }
    }

    private void leaderboard(CommandSender src) {
        List<Map.Entry<UUID, PlayerData>> top = plugin.store().all().entrySet().stream()
            .filter(e -> !e.getValue().completed.isEmpty())
            .sorted((a, b) -> Integer.compare(b.getValue().completed.size(), a.getValue().completed.size()))
            .limit(10).toList();
        if (top.isEmpty()) {
            say(src, "justquests.leaderboard.none");
            return;
        }
        say(src, "justquests.leaderboard.header", top.size());
        int rank = 0;
        for (Map.Entry<UUID, PlayerData> e : top) {
            say(src, "justquests.leaderboard.entry", ++rank, name(e.getKey()), e.getValue().completed.size());
        }
    }

    private static String name(UUID id) {
        OfflinePlayer p = Bukkit.getOfflinePlayer(id);
        return p.getName() != null ? p.getName() : id.toString().substring(0, 8);
    }

    /** /quest submit [quest] (0.6.0): hands in the items submit_item goals still need. */
    private void submit(Player player, String id) {
        List<String> open = plugin.progress().submittable(player);
        if (id != null ? !open.contains(id) : open.isEmpty()) {
            say(player, "justquests.submit.nothing_wanted");
            return;
        }
        int n = plugin.progress().submit(player, id);
        say(player, n > 0 ? "justquests.submit.done" : "justquests.submit.none_held", n);
    }

    private void progress(Player player) {
        String lang = Lang.of(player);
        PlayerData data = plugin.view(player.getUniqueId());
        rewardsReady(player, data, lang);
        if (data == null || data.active.isEmpty()) {
            say(player, "justquests.progress.none");
            return;
        }
        say(player, "justquests.progress.header");
        for (String id : data.active.keySet()) {
            Quest quest = plugin.quests().get(id);
            if (quest == null) continue;
            say(player, Text.tr(lang, "justquests.list.entry", id, quest.title().get(lang)));
            for (int i : quest.shownOrder()) {
                Objective obj = quest.objectives().get(i);
                int have = Math.min(data.progress(id, i), obj.requiredCount());
                TextComponent line = new TextComponent("");
                // an alternative of the objective above it reads "or ..."
                String or = quest.orBefore(i) ? "§7" + Text.legacy(lang, "justquests.goal.or") + " " : "";
                line.addExtra(Text.lit("  " + or + (have >= obj.requiredCount() ? "§a✓" : "§7" + have + "/" + obj.requiredCount()) + " §f"));
                line.addExtra(quest.shown(i, lang));
                // submit_item (0.6.0): a button that hands the items in
                if (have < obj.requiredCount() && obj instanceof Objective.Submit sub && sub.held(player) > 0
                        && com.erikedits.justquests.plugin.progress.ProgressService.needed(quest, data, id, i)) {
                    line.addExtra(" ");
                    line.addExtra(Text.button(Text.tr(lang, "justquests.submit.button"), "/quest submit " + id,
                        Text.tr(lang, "justquests.submit.button_hover")));
                }
                say(player, line);
            }
        }
    }

    private void rewardsReady(Player player, PlayerData data, String lang) {
        if (data == null) return;
        for (String id : data.pendingClaim.keySet()) {
            Quest quest = plugin.quests().get(id);
            if (quest == null) continue;
            TextComponent line = new TextComponent("");
            line.addExtra(Text.tr(lang, "justquests.rewards.ready", quest.title().get(lang)));
            line.addExtra(" ");
            line.addExtra(plugin.progress().claimButton(lang, id));
            say(player, line);
        }
    }

    private void claim(Player player, String id, int pick) {
        ProgressService.Result r = plugin.progress().claimOne(player, id, pick);
        if (r.message() != null) {
            say(player, r.message());
            return;
        }
        Quest quest = plugin.quests().get(id);
        showChoice(player, quest, Reward.Choice.of(quest));
    }

    private void claimAll(Player player) {
        String lang = Lang.of(player);
        PlayerData data = plugin.store().peek(player.getUniqueId());
        int n = 0;
        String last = "";
        List<Quest> choose = new ArrayList<>();
        if (data != null) {
            for (String id : new ArrayList<>(data.pendingClaim.keySet())) {
                Quest quest = plugin.quests().get(id);
                if (quest != null && Reward.Choice.of(quest) != null) {
                    choose.add(quest);
                } else if (plugin.progress().claim(player, data, id, -1) && quest != null) {
                    n++;
                    last = quest.title().get(lang);
                }
            }
            plugin.tracker().update(player);
        }
        if (n > 0) say(player, n == 1 ? Text.tr(lang, "justquests.rewards.claimed", last) : Text.tr(lang, "justquests.rewards.claimed_all", n));
        for (Quest q : choose) showChoice(player, q, Reward.Choice.of(q));
        if (n == 0 && choose.isEmpty()) say(player, "justquests.rewards.none");
    }

    /** "Choose your reward for X:" and one clickable line per option. */
    private void showChoice(Player player, Quest quest, Reward.Choice choice) {
        String lang = Lang.of(player);
        say(player, Text.tr(lang, "justquests.rewards.pick", quest.title().get(lang)));
        for (int i = 0; i < choice.options().size(); i++) {
            say(player, Text.button(Text.tr(lang, "justquests.rewards.option", i + 1, choice.options().get(i).display(lang)),
                "/quest claim " + quest.id() + " " + (i + 1), Text.tr(lang, "justquests.rewards.option_hover")));
        }
    }

    private void track(Player player, String id) {
        String lang = Lang.of(player);
        PlayerData data = plugin.store().get(player.getUniqueId());
        if (id == null) {
            String shown = plugin.tracker().shown(data);
            if (shown != null) say(player, Text.tr(lang, "justquests.plugin.track.ok", plugin.progress().title(shown, lang)));
            else say(player, "justquests.progress.none");
            return;
        }
        PlayerData view = plugin.view(player.getUniqueId());   // team quests can be tracked too
        if (view == null || !view.isActive(id)) {
            say(player, "justquests.plugin.track.not_active");
            return;
        }
        data.pinned = id;
        data.bossbar = true;
        plugin.store().markDirty(player.getUniqueId());
        plugin.tracker().update(player);
        say(player, Text.tr(lang, "justquests.plugin.track.ok", plugin.progress().title(id, lang)));
    }

    /** /quest team [info | create <name> | invite <player> | accept | leave | kick <player>]: teams for team quests. */
    private void team(Player p, String label, String[] rest) {
        Parties parties = plugin.teams().parties();
        String sub = rest.length == 0 ? "info" : rest[0].toLowerCase(Locale.ROOT);
        UUID me = p.getUniqueId();
        Party mine = parties.of(me);
        int max = plugin.settings().teamMaxMembers;
        if (!sub.equals("info") && !plugin.settings().teamParties) {
            say(p, "justquests.team.parties_off");
            return;
        }
        switch (sub) {
            case "info" -> teamInfo(p, mine);
            case "create" -> {
                if (rest.length < 2) say(p, "justquests.plugin.usage", "/" + label + " team create <name>");
                else if (mine != null) say(p, "justquests.team.already");
                else if (!Parties.validName(rest[1])) say(p, "justquests.team.bad_name");
                else if (parties.byName(rest[1]) != null) say(p, "justquests.team.name_taken");
                else {
                    say(p, "justquests.team.created", parties.create(rest[1], me).name());
                    plugin.tracker().update(p);
                }
            }
            case "invite" -> {
                Player target = rest.length < 2 ? null : Bukkit.getPlayerExact(rest[1]);
                if (rest.length < 2) say(p, "justquests.plugin.usage", "/" + label + " team invite <player>");
                else if (mine == null) say(p, "justquests.team.not_in");
                else if (target == null) say(p, "justquests.plugin.unknown_player", rest[1]);
                else if (mine.members().contains(target.getUniqueId())) say(p, "justquests.team.already_member", target.getName());
                else if (mine.members().size() >= max) say(p, "justquests.team.full", max);
                else {
                    parties.invite(mine, target.getUniqueId());
                    say(p, "justquests.team.invited", target.getName());
                    String tl = Lang.of(target);
                    TextComponent msg = new TextComponent("");
                    msg.addExtra(Text.tr(tl, "justquests.team.invite", p.getName(), mine.name()));
                    msg.addExtra(" ");
                    msg.addExtra(Text.button(Text.tr(tl, "justquests.team.accept_button"), "/quest team accept",
                        Text.tr(tl, "justquests.team.accept_hover")));
                    com.erikedits.justquests.plugin.text.Chat.send(target, msg);
                }
            }
            case "accept" -> {
                Party party = mine == null ? parties.takeInvite(me) : null;
                if (mine != null) say(p, "justquests.team.already");
                else if (party == null) say(p, "justquests.team.no_invite");
                else if (party.members().size() >= max) say(p, "justquests.team.full", max);
                else {
                    parties.join(party, me);
                    tellTeam(party, "justquests.team.joined", p.getName(), party.name());
                }
            }
            case "leave" -> {
                if (mine == null) {
                    say(p, "justquests.team.not_in");
                    return;
                }
                tellTeam(mine, "justquests.team.left", p.getName(), mine.name());
                parties.leave(me);
                plugin.tracker().update(p);
            }
            case "kick" -> {
                UUID target = mine == null || rest.length < 2 ? null : memberByName(mine, rest[1]);
                if (rest.length < 2) say(p, "justquests.plugin.usage", "/" + label + " team kick <player>");
                else if (mine == null) say(p, "justquests.team.not_in");
                else if (!mine.leader().equals(me)) say(p, "justquests.team.leader_only");
                else if (target == null || target.equals(me)) say(p, "justquests.team.not_member", rest[1]);
                else {
                    tellTeam(mine, "justquests.team.kicked", name(target), mine.name());
                    parties.leave(target);
                    Player kicked = Bukkit.getPlayer(target);
                    if (kicked != null) plugin.tracker().update(kicked);
                }
            }
            default -> say(p, "justquests.plugin.usage", "/" + label + " team [info|create <name>|invite <player>|accept|leave|kick <player>]");
        }
    }

    private void teamInfo(Player p, Party mine) {
        String lang = Lang.of(p);
        if (mine == null) {
            org.bukkit.scoreboard.Team sb = plugin.settings().teamScoreboard ? plugin.teams().scoreboardTeam(p.getUniqueId()) : null;
            say(p, sb != null ? Text.tr(lang, "justquests.team.scoreboard", sb.getName()) : Text.tr(lang, "justquests.team.not_in"));
            return;
        }
        say(p, "justquests.team.info_header", mine.name(), mine.members().size());
        for (UUID m : mine.members()) {
            say(p, Text.tr(lang, "justquests.team.info_member", name(m),
                m.equals(mine.leader()) ? Text.tr(lang, "justquests.team.info_leader") : "",
                Bukkit.getPlayer(m) != null ? Text.tr(lang, "justquests.team.info_online") : ""));
        }
    }

    /** A line for everyone of the team who is online, each in their own language. */
    private void tellTeam(Party party, String key, Object... args) {
        for (UUID m : party.members()) {
            Player online = Bukkit.getPlayer(m);
            if (online != null) say(online, key, args);
        }
    }

    private static UUID memberByName(Party party, String name) {
        for (UUID m : party.members()) {
            if (name.equalsIgnoreCase(name(m))) return m;
        }
        return null;
    }

    // --- operator subcommands -----------------------------------------------------------------

    private void generator(CommandSender src, String label, String[] rest) {
        String sub = rest.length == 0 ? "status" : rest[0].toLowerCase(Locale.ROOT);
        String text = switch (sub) {
            case "status" -> plugin.generator().status();
            case "stats" -> plugin.generator().stats();
            case "preview" -> plugin.generator().preview(rest.length > 1 ? Math.max(1, Math.min(20, parseInt(rest[1]))) : 5);
            case "explain" -> rest.length > 1 ? plugin.generator().explain(id(rest[1])) : null;
            case "release" -> rest.length > 1 ? plugin.generator().release(id(rest[1])) : null;
            default -> null;
        };
        if (text == null) {
            say(src, "justquests.plugin.usage", "/" + label + " generator status|stats|preview [n]|explain <id>|release <id>");
            return;
        }
        for (String line : text.split("\n")) say(src, Text.lit(line.startsWith("§") ? line : "§7" + line));
    }

    /** /quest npc set [name] | remove: the mob the operator looks at opens the quest book. */
    private void npc(Player p, String label, String[] rest) {
        String sub = rest.length == 0 ? "" : rest[0].toLowerCase(Locale.ROOT);
        if (!sub.equals("set") && !sub.equals("remove")) {
            say(p, "justquests.plugin.usage", "/" + label + " npc set [name] | remove");
            return;
        }
        Entity target = plugin.npc().target(p);
        if (target == null) {
            say(p, "justquests.plugin.npc.none");
            return;
        }
        BaseComponent what = Text.entity(target.getType());
        if (sub.equals("set")) {
            plugin.npc().set(target, rest.length > 1 ? String.join(" ", java.util.Arrays.copyOfRange(rest, 1, rest.length)) : null);
            say(p, "justquests.plugin.npc.set", what);
        } else if (!plugin.npc().is(target)) {
            say(p, "justquests.plugin.npc.not");
        } else {
            plugin.npc().remove(target);
            say(p, "justquests.plugin.npc.removed", what);
        }
    }

    private void mainQuests(CommandSender src, String[] rest) {
        String lang = Lang.of(src);
        if (rest.length == 0) {
            say(src, Text.tr(lang, "justquests.mainquests.status", Text.tr(lang, plugin.settings().mainQuests ? "justquests.on" : "justquests.off")));
            return;
        }
        boolean on = rest[0].equalsIgnoreCase("on");
        plugin.setMainQuests(on);
        say(src, on ? "justquests.mainquests.enabled" : "justquests.mainquests.disabled");
    }

    // --- badges and the JustQuests Discord (0.6.0) --------------------------------------------

    private void badges(Player p, String label, String[] rest) {
        String lang = Lang.of(p);
        var badges = plugin.badges();
        PlayerData data = plugin.store().peek(p.getUniqueId());
        if (rest.length >= 2 && rest[0].equalsIgnoreCase("show")) {
            String which = rest[1].equalsIgnoreCase("none") ? "none" : id(rest[1]);
            if (!badges.show(p, which)) {
                say(p, "justquests.badges.not_earned", rest[1]);
                return;
            }
            if (which.equals("none")) say(p, "justquests.badges.show_none");
            else say(p, "justquests.badges.show_set", badges.badge(which).name().get(lang));
            return;
        }
        var all = badges.sorted();
        var earned = badges.earned(data);
        say(p, Text.lit("§6" + Text.legacy(lang, "justquests.badges.title", earned.size(), all.size())));
        if (earned.isEmpty()) say(p, Text.lit("§7" + Text.legacy(lang, "justquests.badges.none")));
        for (String id : earned) {
            var b = badges.badge(id);
            say(p, Text.lit(" " + b.chatColor() + b.sign() + " §f" + b.name().get(lang)
                + (b.description().isBlank() ? "" : " §7- " + b.description().get(lang))));
        }
        for (var b : all) {
            if (earned.contains(b.id()) || b.secret()) continue;
            say(p, Text.lit("§8" + Text.legacy(lang, "justquests.badges.open", b.name().get(lang),
                b.how().isBlank() ? b.description().get(lang) : b.how().get(lang))));
        }
        var shown = badges.shown(data);
        if (shown != null) say(p, Text.lit("§7" + Text.legacy(lang, "justquests.badges.shown", shown.name().get(lang), "/" + label + " badges show <badge|none>")));
        say(p, plugin.discord().status(p));
        if (plugin.allowed(p, "justquests.admin.admin", true)) {
            plugin.discord().requestStatus().forEach((ns, status) -> say(p, Text.lit("§3" + Text.legacy(lang, "justquests.badges.request", ns, status))));
        }
    }

    private void discord(Player p, String label, String[] rest) {
        switch (rest[0].toLowerCase(Locale.ROOT)) {
            case "link" -> {
                if (rest.length < 2) say(p, "justquests.plugin.usage", "/" + label + " discord link <code>");
                else plugin.discord().link(p, String.join(" ", java.util.Arrays.copyOfRange(rest, 1, rest.length)));
            }
            case "unlink" -> plugin.discord().unlink(p);
            case "status" -> say(p, plugin.discord().status(p));
            default -> say(p, "justquests.plugin.usage", "/" + label + " discord [link <code>|unlink|status]");
        }
    }

    /** /quest discord setup &lt;token|off&gt;: the server's own Discord (0.6.2), for operators and the console. */
    private void discordSetup(CommandSender sender, String label, String[] rest) {
        if (!plugin.allowed(sender, "justquests.admin.discord", true)) {
            say(sender, "justquests.plugin.no_permission");
            return;
        }
        if (rest.length < 2) {
            say(sender, "justquests.plugin.usage", "/" + label + " discord setup <token|off>");
            return;
        }
        plugin.discord().setup(sender, rest[1], c -> say(sender, c));
    }

    /** /quest admin badge give|take <player> <badge> */
    private void adminBadge(CommandSender src, String label, String[] rest) {
        if (rest.length < 4 || !List.of("give", "take").contains(rest[1].toLowerCase(Locale.ROOT))) {
            say(src, "justquests.plugin.usage", "/" + label + " admin badge give|take <player> <badge>");
            return;
        }
        Player target = Bukkit.getPlayerExact(rest[2]);
        if (target == null) {
            say(src, "justquests.plugin.unknown_player", rest[2]);
            return;
        }
        String id = id(rest[3]);
        var b = plugin.badges().badge(id);
        if (b == null) {
            say(src, "justquests.badges.unknown", id);
            return;
        }
        boolean give = rest[1].equalsIgnoreCase("give");
        String name = b.name().get(Lang.of(src));
        boolean done = give ? plugin.badges().give(target, id) : plugin.badges().take(target, id);
        if (!done) say(src, give ? "justquests.badges.has_already" : "justquests.badges.has_not", target.getName(), name);
        else say(src, give ? "justquests.badges.given" : "justquests.badges.taken", name, target.getName());
    }

    private void admin(CommandSender src, String label, String[] rest) {
        if (rest.length >= 1 && rest[0].equalsIgnoreCase("badge")) {
            adminBadge(src, label, rest);
            return;
        }
        if (rest.length < 2) {
            say(src, "justquests.plugin.usage", "/" + label + " admin view|reset|complete <player> [quest]");
            return;
        }
        Player target = Bukkit.getPlayerExact(rest[1]);
        if (target == null) {
            say(src, "justquests.plugin.unknown_player", rest[1]);
            return;
        }
        String name = target.getName();
        UUID uuid = target.getUniqueId();
        switch (rest[0].toLowerCase(Locale.ROOT)) {
            case "view" -> {
                PlayerData data = plugin.store().peek(uuid);
                if (data == null || (data.active.isEmpty() && data.completed.isEmpty())) {
                    say(src, "justquests.admin.view_none", name);
                    return;
                }
                say(src, "justquests.admin.view_header", name, data.active.size(), data.completed.size());
                data.active.keySet().forEach(id -> say(src, "justquests.admin.view_active", id));
                data.completed.keySet().forEach(id -> say(src, "justquests.admin.view_done", id));
            }
            case "reset" -> {
                PlayerData data = plugin.store().peek(uuid);
                if (rest.length > 2) {
                    String id = id(rest[2]);
                    if (data != null) {
                        if (data.isActive(id)) plugin.generated().abandoned(id, uuid);
                        data.active.remove(id);
                        data.completed.remove(id);
                        if (data.pendingClaim.remove(id) != null) plugin.generated().rewardsClaimed(id, uuid);
                        if (id.equals(data.pinned)) data.pinned = null;
                        plugin.store().markDirty(uuid);
                    }
                    say(src, "justquests.admin.reset_one", id, name);
                } else {
                    if (data != null) {
                        plugin.generated().releaseAll(uuid);
                        data.active.clear();
                        data.completed.clear();
                        data.pendingClaim.clear();
                        data.pinned = null;
                        plugin.store().markDirty(uuid);
                    }
                    say(src, "justquests.admin.reset_all", name);
                }
                plugin.tracker().update(target);
            }
            case "complete" -> {
                if (rest.length < 3) {
                    say(src, "justquests.plugin.usage", "/" + label + " admin complete <player> <quest>");
                    return;
                }
                String id = id(rest[2]);
                Quest quest = plugin.quests().get(id);
                if (quest == null) {
                    say(src, "justquests.error.unknown_quest", id);
                    return;
                }
                plugin.progress().finish(target, plugin.store().get(uuid), id, quest);
                plugin.store().markDirty(uuid);
                plugin.progress().unlocks(target);
                plugin.tracker().update(target);
                say(src, "justquests.admin.complete", id, name);
            }
            default -> say(src, "justquests.plugin.usage", "/" + label + " admin view|reset|complete <player> [quest]");
        }
    }

    // --- tab completion -----------------------------------------------------------------------

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return com.erikedits.justquests.plugin.Tasks.locked(() -> complete(sender, alias, args));
    }

    private List<String> complete(CommandSender sender, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : PLAYER) if (plugin.allowed(sender, "justquests.command." + s, false)) out.add(s);
            for (String s : ADMIN) if (plugin.allowed(sender, "justquests.admin." + s, true)) out.add(s);
        } else {
            String sub = args[0].toLowerCase(Locale.ROOT);
            Player p = sender instanceof Player pl ? pl : null;
            PlayerData data = p == null ? null : plugin.view(p.getUniqueId());
            if (args.length == 2) {
                switch (sub) {
                    case "accept" -> {
                        out.add("all");
                        for (Quest q : quests(sender)) {
                            if (p == null || QuestStatus.of(plugin, p.getUniqueId(), data, q) == QuestStatus.AVAILABLE) out.add(q.id());
                        }
                    }
                    case "abandon", "track" -> { if (data != null) out.addAll(data.active.keySet()); }
                    case "claim" -> { if (data != null) out.addAll(data.pendingClaim.keySet()); }
                    case "submit" -> { if (p != null) out.addAll(plugin.progress().submittable(p)); }
                    case "list" -> quests(sender).stream().map(Quest::category).distinct().sorted().forEach(out::add);
                    case "mainquests", "bossbar", "autoaccept" -> out.addAll(List.of("on", "off"));
                    case "difficulty" -> out.addAll(List.of("easy", "normal", "hard"));
                    case "generator" -> out.addAll(List.of("status", "stats", "preview", "explain", "release"));
                    case "npc" -> out.addAll(List.of("set", "remove"));
                    case "team" -> out.addAll(List.of("info", "create", "invite", "accept", "leave", "kick"));
                    case "admin" -> { if (plugin.allowed(sender, "justquests.admin.admin", true)) out.addAll(List.of("view", "reset", "complete", "badge")); }
                    case "badges" -> out.add("show");
                    case "discord" -> {
                        out.addAll(List.of("link", "unlink", "status"));
                        if (plugin.allowed(sender, "justquests.admin.discord", true)) out.add("setup");
                    }
                    default -> { }
                }
            } else if (sub.equals("generator") && args.length == 3 && List.of("explain", "release").contains(args[1].toLowerCase(Locale.ROOT))) {
                out.addAll(plugin.generator().boardIds());
            } else if (sub.equals("team") && args.length == 3 && args[1].equalsIgnoreCase("invite")) {
                for (Player online : Bukkit.getOnlinePlayers()) out.add(online.getName());
            } else if (sub.equals("team") && args.length == 3 && args[1].equalsIgnoreCase("kick") && p != null) {
                Party party = plugin.teams().parties().of(p.getUniqueId());
                if (party != null) party.members().forEach(m -> out.add(name(m)));
            } else if (sub.equals("badges") && args.length == 3 && args[1].equalsIgnoreCase("show")) {
                out.add("none");
                if (p != null) out.addAll(plugin.badges().earned(plugin.store().peek(p.getUniqueId())));
            } else if (sub.equals("admin") && args.length == 3 && args[1].equalsIgnoreCase("badge")) {
                out.addAll(List.of("give", "take"));
            } else if (sub.equals("admin") && args.length == 4 && args[1].equalsIgnoreCase("badge")) {
                for (Player online : Bukkit.getOnlinePlayers()) out.add(online.getName());
            } else if (sub.equals("admin") && args.length == 5 && args[1].equalsIgnoreCase("badge")) {
                out.addAll(plugin.badges().all().keySet());
            } else if (sub.equals("admin") && args.length == 3) {
                for (Player online : Bukkit.getOnlinePlayers()) out.add(online.getName());
            } else if (sub.equals("admin") && args.length == 4) {
                out.addAll(plugin.quests().all().keySet());
            }
        }
        String last = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        List<String> filtered = new ArrayList<>();
        for (String s : out) {
            if (s.toLowerCase(Locale.ROOT).startsWith(last) || s.toLowerCase(Locale.ROOT).startsWith("justquests:" + last)) filtered.add(s);
        }
        filtered.sort(null);
        return filtered;
    }
}
