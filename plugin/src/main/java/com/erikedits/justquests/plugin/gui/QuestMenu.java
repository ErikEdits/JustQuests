package com.erikedits.justquests.plugin.gui;

import com.erikedits.justquests.plugin.JustQuestsPlugin;
import com.erikedits.justquests.plugin.data.PlayerData;
import com.erikedits.justquests.plugin.progress.ProgressService;
import com.erikedits.justquests.plugin.progress.QuestStatus;
import com.erikedits.justquests.plugin.quest.Objective;
import com.erikedits.justquests.plugin.quest.Quest;
import com.erikedits.justquests.plugin.quest.Reward;
import com.erikedits.justquests.plugin.text.Text;
import net.md_5.bungee.api.chat.BaseComponent;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * One quest: its goals with progress, its rewards (a choice can be picked here) and the button
 * that fits - accept, abandon (click twice), claim, or why it can't be taken.
 */
public final class QuestMenu extends Menu {
    private static final int[] GOAL_SLOTS = {19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
    private static final int[] REWARD_SLOTS = {37, 38, 39, 40, 41, 42, 43};

    private final String id;
    private final Menu back;
    private int pick = -1;
    private boolean confirmAbandon;

    public QuestMenu(JustQuestsPlugin plugin, Player player, String id, Menu back) {
        super(plugin, player);
        this.id = id;
        this.back = back;
    }

    @Override
    protected String title() {
        Quest q = plugin.quests().get(id);
        String t = q == null ? id : q.title().get(lang);
        return t.length() > 32 ? t.substring(0, 31) + "…" : t;
    }

    @Override
    protected void render() {
        frame();
        set(45, item(Material.ARROW, tr("justquests.plugin.gui.back"), List.of()),
            click -> go(back != null ? reopen(back) : new MainMenu(plugin, player)));
        Quest q = plugin.quests().get(id);
        if (q == null || !plugin.canSee(player, q)) {
            set(22, item(Material.BARRIER, tr("justquests.error.unknown_quest", id), List.of()));
            return;
        }
        PlayerData data = plugin.view(player.getUniqueId());
        QuestStatus status = QuestStatus.of(plugin, player.getUniqueId(), data, q);
        set(4, QuestListMenu.questItem(plugin, player, lang, data, q, false));

        if (status == QuestStatus.LOCKED) {
            String missing = plugin.progress().missingRequirement(data, q);
            List<BaseComponent> lore = new ArrayList<>();
            if (missing != null) lore.add(Text.lit("§c" + plugin.progress().lockedLine(lang, data, q, missing)));
            String gen = plugin.generated().bookLine(id, player.getUniqueId(), lang);
            if (gen != null) lore.add(Text.lit("§7" + gen));
            // count_earlier (#28): what the player ate and drank before already counts here too
            if (plugin.progress().earlierShown(data, q)) {
                int[] early = plugin.progress().earlier(player, q);
                lore.add(Text.lit("§7" + legacy("justquests.book.earlier")));
                for (int i : q.shownOrder()) {
                    BaseComponent line = Text.lit("§e" + early[i] + "/" + q.objectives().get(i).requiredCount() + " §f");
                    line.addExtra(q.shown(i, lang));
                    lore.add(line);
                }
            }
            set(49, item(Material.IRON_BARS, Text.lit("§8" + legacy("justquests.book.locked")), lore));
            return;
        }

        boolean active = data != null && data.isActive(id);
        // count_earlier (#28): a quest not taken yet already shows what the player ate and drank before
        int[] early = !active && plugin.progress().earlierShown(data, q) ? plugin.progress().earlier(player, q) : null;
        List<Integer> order = q.shownOrder();
        for (int n = 0; n < order.size() && n < GOAL_SLOTS.length; n++) {
            int i = order.get(n);
            Objective o = q.objectives().get(i);
            int have = active ? Math.min(data.progress(id, i), o.requiredCount()) : early != null ? early[i] : 0;
            boolean done = active && have >= o.requiredCount();
            List<BaseComponent> lore = new ArrayList<>();
            if (active || early != null) {
                lore.add(Text.lit((done ? "§a✓ " : "§e") + have + "/" + o.requiredCount()));
                lore.add(Text.lit(bar(have, o.requiredCount())));
                if (early != null) lore.add(Text.lit("§7" + legacy("justquests.book.earlier")));
            }
            // an alternative of the objective before it reads "or ..."
            BaseComponent name = Text.lit(q.orBefore(i) ? "§7" + legacy("justquests.goal.or") + " " + (done ? "§a" : "§f") : done ? "§a" : "§f");
            name.addExtra(q.shown(i, lang));
            // submit_item (0.6.0): a click on the goal hands the items in
            if (active && !done && o instanceof Objective.Submit sub
                    && com.erikedits.justquests.plugin.progress.ProgressService.needed(q, data, id, i)) {
                int held = sub.held(player);
                lore.add(Text.lit(held > 0 ? "§a" + legacy("justquests.book.submit", Math.min(held, o.requiredCount() - have))
                    : "§7" + legacy("justquests.book.submit_none")));
                if (held > 0) {
                    set(GOAL_SLOTS[n], item(o.icon(), 1, name, lore, done), click -> {
                        int k = plugin.progress().submit(player, id);
                        com.erikedits.justquests.plugin.text.Chat.send(player, tr(k > 0 ? "justquests.submit.done" : "justquests.submit.none_held", k));
                        redraw();
                    });
                    continue;
                }
            }
            set(GOAL_SLOTS[n], item(o.icon(), 1, name, lore, done));
        }

        Reward.Choice choice = Reward.Choice.of(q);
        boolean claimable = status == QuestStatus.CLAIM;
        int slot = 0;
        for (Reward r : q.rewards()) {
            if (r == choice) {
                for (int i = 0; i < choice.options().size() && slot < REWARD_SLOTS.length; i++) {
                    Reward option = choice.options().get(i);
                    boolean picked = pick == i;
                    List<BaseComponent> lore = new ArrayList<>();
                    lore.add(Text.lit("§6" + legacy("justquests.book.choose_one")));
                    if (claimable) lore.add(tr(picked ? "justquests.plugin.gui.picked" : "justquests.plugin.gui.click_pick"));
                    BaseComponent name = Text.lit(picked ? "§a" : "§f");
                    name.addExtra(option.display(lang));
                    final int index = i;
                    if (claimable) {
                        set(REWARD_SLOTS[slot++], item(option.icon(), option.iconCount(), name, lore, picked), click -> {
                            pick = index;
                            redraw();
                        });
                    } else {
                        set(REWARD_SLOTS[slot++], item(option.icon(), option.iconCount(), name, lore, false));
                    }
                }
            } else if (slot < REWARD_SLOTS.length) {
                BaseComponent name = Text.lit("§a");
                name.addExtra(r.display(lang));
                set(REWARD_SLOTS[slot++], item(r.icon(), r.iconCount(), name, List.of(), false));
            }
        }

        switch (status) {
            case AVAILABLE -> set(49, item(Material.EMERALD, 1, Text.lit("§a" + legacy("justquests.book.accept")),
                    List.of(tr("justquests.plugin.gui.click_accept")), true),
                click -> act(plugin.progress().accept(player, id)));
            case ACTIVE -> {
                set(49, item(confirmAbandon ? Material.TNT : Material.RED_DYE, 1,
                        Text.lit("§c" + legacy("justquests.book.abandon")),
                        List.of(tr(confirmAbandon ? "justquests.plugin.gui.confirm_abandon" : "justquests.plugin.gui.click_abandon")), confirmAbandon),
                    click -> {
                        if (!confirmAbandon) {
                            confirmAbandon = true;
                            redraw();
                        } else {
                            confirmAbandon = false;
                            act(plugin.progress().abandon(player, id));
                        }
                    });
                boolean pinned = id.equals(plugin.tracker().shown(data));
                if (plugin.settings().bossbar) {
                    set(53, item(pinned ? Material.LIGHT : Material.GLOWSTONE_DUST, 1,
                            tr(pinned ? "justquests.plugin.gui.pinned" : "justquests.plugin.gui.pin"), List.of(), pinned),
                        click -> {
                            PlayerData d = plugin.store().get(player.getUniqueId());
                            d.pinned = id;
                            d.bossbar = true;
                            plugin.store().markDirty(player.getUniqueId());
                            plugin.tracker().update(player);
                            redraw();
                        });
                }
            }
            case CLAIM -> {
                boolean needsPick = choice != null && pick < 0;
                set(49, item(Material.CHEST, 1, Text.lit("§6" + legacy("justquests.book.claim")),
                        List.of(tr(needsPick ? "justquests.plugin.gui.pick_first" : "justquests.plugin.gui.click_claim")), !needsPick),
                    click -> {
                        if (choice != null && pick < 0) return;
                        act(plugin.progress().claimOne(player, id, choice == null ? 0 : pick + 1));
                    });
            }
            case COMPLETED -> {
                long left = plugin.progress().cooldownLeft(data, q);
                BaseComponent label = left > 0
                    ? Text.lit("§7" + legacy("justquests.book.again_in", ProgressService.duration(lang, left)))
                    : Text.lit("§a" + legacy(q.rewards().isEmpty() ? "justquests.book.status.completed" : "justquests.book.rewards_received"));
                set(49, item(Material.WRITTEN_BOOK, label, List.of()));
            }
            default -> { }
        }
    }

    private void act(ProgressService.Result result) {
        if (result.message() != null) com.erikedits.justquests.plugin.text.Chat.send(player, result.message());
        pick = -1;
        redraw();
    }

    /** "■■■■■□□□□□" for the progress. */
    private static String bar(int have, int need) {
        int filled = need <= 0 ? 10 : (int) Math.round(10.0 * have / need);
        return "§a" + "■".repeat(filled) + "§8" + "■".repeat(10 - filled);
    }

    /** A fresh copy of the previous page, so it shows the new state. */
    private Menu reopen(Menu m) {
        if (m instanceof QuestListMenu list) return list.copy();
        return new MainMenu(plugin, player);
    }
}
