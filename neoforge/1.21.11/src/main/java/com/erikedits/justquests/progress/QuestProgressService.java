package com.erikedits.justquests.progress;

import com.erikedits.justquests.text.Msg;
import com.erikedits.justquests.data.PlayerQuestData;
import com.erikedits.justquests.data.Quest;
import com.erikedits.justquests.data.QuestManager;
import com.erikedits.justquests.data.QuestMode;
import com.erikedits.justquests.data.objective.QuestObjective;
import com.erikedits.justquests.data.reward.ChoiceReward;
import com.erikedits.justquests.data.reward.QuestReward;
import com.erikedits.justquests.player.QuestProgress;
import com.erikedits.justquests.storage.WorldQuestStore;
import com.erikedits.justquests.storage.WorldSettings;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Central place that advances quest progress from any game event. Each
 * event handler (item pickup, mob kill, …) calls {@link #advance} with a
 * small test that says how much a given objective should advance for that
 * event. This keeps the increment + completion + reward logic in one spot,
 * so adding new objective types only means a new handler + a new test.
 */
public final class QuestProgressService {
    /** The completion sound of players with JustQuests (by default the vanilla challenge sound). */
    private static final net.minecraft.sounds.SoundEvent QUEST_COMPLETE = net.minecraft.sounds.SoundEvent.createVariableRangeEvent(
        Identifier.tryBuild("justquests", "quest.complete"));


    private QuestProgressService() {}

    /** Returns how much the event contributes to this objective (0 = none). */
    @FunctionalInterface
    public interface ObjectiveTest {
        int amount(QuestObjective objective);
    }

    public static void advance(ServerPlayer player, ObjectiveTest test) {
        advance(player, null, test);
    }

    /**
     * As {@link #advance(ServerPlayer, ObjectiveTest)}, for an event about one kind of thing (the
     * id of an item, block or mob): a distinct objective counts every kind only once.
     */
    public static void advance(ServerPlayer player, String kind, ObjectiveTest test) {
        com.erikedits.justquests.team.TeamQuests.advance(player, kind, test);
        WorldQuestStore store = WorldQuestStore.get();
        if (store == null) return;

        // peek: don't create an entry for players with no quests
        PlayerQuestData data = store.peek(player.getUUID());
        if (data == null || data.active.isEmpty()) return;

        boolean changed = false;
        List<Identifier> completing = new ArrayList<>();

        for (Map.Entry<Identifier, QuestProgress> entry : data.active.entrySet()) {
            Quest quest = QuestManager.INSTANCE.get(entry.getKey());
            if (quest == null) continue;

            QuestProgress progress = entry.getValue();

            for (int i = 0; i < quest.objectives().size(); i++) {
                QuestObjective obj = quest.objectives().get(i);
                int add = counted(obj, progress, i, kind, test.amount(obj));
                if (add > 0) {
                    int remaining = obj.requiredCount() - progress.get(i);
                    int real = Math.min(add, remaining);
                    if (real > 0) {
                        progress.increment(i, real);
                        changed = true;
                    }
                }
            }

            if (quest.done(i -> progress.get(i) >= quest.objectives().get(i).requiredCount())) {
                completing.add(entry.getKey());
            }
        }

        for (Identifier questId : completing) {
            Quest quest = QuestManager.INSTANCE.get(questId);
            if (quest == null) continue; // quest vanished mid-tick (e.g. custom reload)
            boolean claim = finish(player, data, questId, quest);
            String questTitle = quest.title().get(player.clientInformation().language());
            player.sendSystemMessage(completeChat(questTitle, questId, claim));
            // completion sound + action-bar toast (Q12), each toggleable
            if (WorldSettings.completionSound()) {
                // playNotifySound is gone in 1.21.11: send the sound to this player only; with JustQuests in
                // the player's game it is justquests:quest.complete, which a resource pack can change
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                    net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(com.erikedits.justquests.network.QuestNetwork.hasMod(player) ? QUEST_COMPLETE
                        : SoundEvents.UI_TOAST_CHALLENGE_COMPLETE),
                    SoundSource.MASTER, player.getX(), player.getY(), player.getZ(), 1.0f, 1.0f, player.getRandom().nextLong()));
            }
            if (WorldSettings.completionToast()) {
                player.displayClientMessage(Msg.tr("justquests.complete.toast", questTitle), true);
            }
            // optional server-wide announcement (Q53), default on
            if (WorldSettings.announceCompletions()) {
                MinecraftServer server = player.level().getServer();
                if (server != null) {
                    server.getPlayerList().broadcastSystemMessage(Msg.tr("justquests.complete.broadcast", player.getName().getString(), quest.title().getDefault()), false);
                }
            }
            changed = true;
        }
        unlocks(player);

        if (changed) {
            store.markDirty();
            com.erikedits.justquests.network.QuestNetwork.syncProgress(player);
        }
    }

    /** Players whose newly accepted quests count_earlier may have finished: looked at on their next tick. */
    private static final java.util.Set<java.util.UUID> RECHECK = new java.util.HashSet<>();

    /**
     * count_earlier (#28): a quest that asks for it counts what the player did before it was accepted, as far as
     * Minecraft's statistics know it - the eat and drink goals (consume_item, "Times Used"). A goal with a potion,
     * enchantment or name filter can't be told from the statistics and starts at zero, as do team quests.
     */
    public static void countEarlier(ServerPlayer player, Identifier id) {
        Quest quest = QuestManager.INSTANCE.get(id);
        WorldQuestStore store = WorldQuestStore.get();
        if (quest == null || !quest.countEarlier() || quest.team() || store == null) return;
        PlayerQuestData data = store.peek(player.getUUID());
        QuestProgress progress = data == null ? null : data.active.get(id);
        // a repeat starts at zero: else the statistics would finish it again at once
        if (progress == null || data.isCompleted(id)) return;
        for (int i = 0; i < quest.objectives().size(); i++) {
            QuestObjective goal = quest.objectives().get(i);
            Map<String, Integer> used = earlierUses(player, quest, goal);
            if (used == null) continue;
            int earlier = 0;
            for (Map.Entry<String, Integer> e : used.entrySet()) {
                if (e.getValue() == null || e.getValue() <= 0) continue;
                if (!goal.distinct()) earlier += e.getValue();
                else if (progress.see(i, e.getKey())) earlier++;
            }
            int real = Math.min(earlier, goal.requiredCount() - progress.get(i));
            if (real > 0) progress.increment(i, real);
        }
        RECHECK.add(player.getUUID());
    }

    /**
     * What count_earlier counts for a goal: kind -> times, null when the goal can't tell. The eat and drink goals
     * read the statistics ("Times Used"); a goal of an addon can tell it itself (0.7.1, {@link QuestObjective#earlier}).
     */
    private static Map<String, Integer> statUses(ServerPlayer player, QuestObjective goal) {
        if (goal instanceof com.erikedits.justquests.data.objective.ConsumeItemObjective c) {
            if (c.item() instanceof com.erikedits.justquests.data.objective.ItemMatcher.Filtered) return null;
            Map<String, Integer> out = new java.util.HashMap<>();
            for (net.minecraft.world.item.Item item : c.item().items()) {
                int used = player.getStats().getValue(net.minecraft.stats.Stats.ITEM_USED.get(item));
                if (used > 0) out.merge(kind(new net.minecraft.world.item.ItemStack(item)), used, Integer::sum);
            }
            return out;
        }
        return goal.countsEarlier() ? goal.earlier(player) : null;
    }

    /**
     * What count_earlier counts for a goal of the quest. A quest with reset_on_death (#29) counts only what came
     * after the player's last death: what the statistics had counted then is taken away.
     */
    private static Map<String, Integer> earlierUses(ServerPlayer player, Quest quest, QuestObjective goal) {
        Map<String, Integer> used = statUses(player, goal);
        if (used == null || used.isEmpty() || !quest.resetOnDeath()) return used;
        WorldQuestStore store = WorldQuestStore.get();
        PlayerQuestData data = store == null ? null : store.peek(player.getUUID());
        if (data == null || data.deathBase.isEmpty()) return used;
        Map<String, Integer> out = new java.util.HashMap<>();
        for (Map.Entry<String, Integer> e : used.entrySet()) {
            if (e.getValue() == null) continue;
            int left = e.getValue() - data.deathBase.getOrDefault(baseKey(goal, e.getKey()), 0);
            if (left > 0) out.put(e.getKey(), left);
        }
        return out;
    }

    /** A statistic's key in deathBase: the goal's type and the kind, like "justquests:consume_item minecraft:apple". */
    private static String baseKey(QuestObjective goal, String kind) {
        return goal.typeId() + " " + kind;
    }

    /**
     * reset_on_death with count_earlier (#29): remembers what the statistics count when the player dies, for the
     * goals of those quests, so that they start over even when they are not taken yet. True when it changed.
     */
    private static boolean rememberDeath(ServerPlayer player, WorldQuestStore store) {
        PlayerQuestData data = null;
        boolean changed = false;
        for (Quest quest : QuestManager.INSTANCE.getQuests().values()) {
            if (!quest.countEarlier() || !quest.resetOnDeath() || quest.team()) continue;
            for (QuestObjective goal : quest.objectives()) {
                Map<String, Integer> used = statUses(player, goal);
                if (used == null) continue;
                for (Map.Entry<String, Integer> e : used.entrySet()) {
                    if (e.getValue() == null || e.getValue() <= 0) continue;
                    if (data == null) data = store.get(player.getUUID());
                    Integer old = data.deathBase.put(baseKey(goal, e.getKey()), e.getValue());
                    if (!e.getValue().equals(old)) changed = true;
                }
            }
        }
        return changed;
    }

    /** Whether count_earlier can count the goal: an eat or drink goal without a filter, or an addon's that says so. */
    private static boolean earlierKnown(QuestObjective goal) {
        if (goal instanceof com.erikedits.justquests.data.objective.ConsumeItemObjective c) {
            return !(c.item() instanceof com.erikedits.justquests.data.objective.ItemMatcher.Filtered);
        }
        return goal.countsEarlier();
    }


    /** Finishes what count_earlier completed (from the player's tick, once the accepting is done). */
    public static void recheck(ServerPlayer player) {
        if (!RECHECK.isEmpty() && RECHECK.remove(player.getUUID())) advance(player, obj -> 0);
        if (!RESYNC.isEmpty() && RESYNC.remove(player.getUUID())) com.erikedits.justquests.network.QuestNetwork.syncProgress(player);
    }

    /** Players who just ate or drank what a quest not taken yet counts (count_earlier): their book is updated next tick. */
    private static final java.util.Set<java.util.UUID> RESYNC = new java.util.HashSet<>();

    /**
     * count_earlier (#28) in the book: whether the quest shows what the statistics already count before it is
     * taken. A quest of the player's own (not a team quest) that is not active or waiting to be claimed and was
     * never done (a repeat starts at zero), with a goal the statistics can count.
     */
    public static boolean earlierShown(PlayerQuestData data, Identifier id, Quest quest) {
        if (!quest.countEarlier() || quest.team()) return false;
        if (data != null && (data.isActive(id) || data.isClaimable(id) || data.isCompleted(id))) return false;
        for (QuestObjective o : quest.objectives()) {
            if (earlierKnown(o)) return true;
        }
        return false;
    }

    /** What the statistics already count for each goal of the quest (0 where they can't tell). */
    public static int[] earlier(ServerPlayer player, Quest quest) {
        int[] out = new int[quest.objectives().size()];
        for (int i = 0; i < out.length; i++) {
            QuestObjective goal = quest.objectives().get(i);
            Map<String, Integer> used = earlierUses(player, quest, goal);
            if (used == null) continue;
            long n = 0;
            for (Integer times : used.values()) {
                if (times != null && times > 0) n += goal.distinct() ? 1 : times;
            }
            out[i] = (int) Math.min(n, goal.requiredCount());
        }
        return out;
    }

    /** The book's count_earlier numbers: quest id -> one number per goal, for every quest that shows them. */
    public static com.google.gson.JsonObject earlierJson(ServerPlayer player, PlayerQuestData data) {
        com.google.gson.JsonObject out = new com.google.gson.JsonObject();
        for (Map.Entry<Identifier, Quest> e : QuestManager.INSTANCE.getQuests().entrySet()) {
            if (!earlierShown(data, e.getKey(), e.getValue()) || !com.erikedits.justquests.perm.Perms.quest(player, e.getValue())) continue;
            com.google.gson.JsonArray goals = new com.google.gson.JsonArray();
            for (int n : earlier(player, e.getValue())) goals.add(n);
            out.add(e.getKey().toString(), goals);
        }
        return out;
    }

    /**
     * After eating or drinking: when a quest not taken yet counts it (count_earlier), the book gets the new
     * number - on the next tick, once Minecraft's statistic has counted it.
     */
    public static void ate(ServerPlayer player, net.minecraft.world.item.ItemStack item) {
        WorldQuestStore store = WorldQuestStore.get();
        PlayerQuestData data = store == null ? null : store.peek(player.getUUID());
        for (Map.Entry<Identifier, Quest> e : QuestManager.INSTANCE.getQuests().entrySet()) {
            if (!earlierShown(data, e.getKey(), e.getValue())) continue;
            for (QuestObjective o : e.getValue().objectives()) {
                // 0.7.1: an addon's goal may count more than meals, so its book numbers are sent after any of them
                boolean counts = o instanceof com.erikedits.justquests.data.objective.ConsumeItemObjective c ? c.matches(item) : true;
                if (counts && earlierKnown(o)) {
                    RESYNC.add(player.getUUID());
                    return;
                }
            }
        }
    }

    /** Quests each player finished for the first time, until {@link #unlocks} looks at what they unlock. */
    private static final Map<java.util.UUID, List<Identifier>> FRESH = new java.util.HashMap<>();

    /**
     * The quests that the player's newly finished quests unlocked: with auto-accept on (the default)
     * they are accepted at once, else the player gets an Accept button for each. Team quests only get
     * the button. Called after the "completed" messages, so the chat reads in order.
     */
    public static void unlocks(ServerPlayer player) {
        List<Identifier> fresh = FRESH.remove(player.getUUID());
        WorldQuestStore store = WorldQuestStore.get();
        if (fresh == null || store == null) return;
        PlayerQuestData data = store.get(player.getUUID());
        String lang = player.clientInformation().language();
        boolean auto = data.autoAccept.orElse(WorldSettings.autoAccept());
        boolean accepted = false;
        for (Map.Entry<Identifier, Quest> e : QuestManager.INSTANCE.getQuests().entrySet()) {
            Identifier id = e.getKey();
            Quest quest = e.getValue();
            if (quest.requires().stream().noneMatch(fresh::contains) || !available(player, data, id, quest)) continue;
            if (quest.team() && com.erikedits.justquests.team.TeamQuests.activeIds(player).contains(id)) continue;
            String title = quest.title().get(lang);
            if (auto && !quest.team() && quest.autoAccept()) {
                data.accept(id);
                countEarlier(player, id);
                accepted = true;
                player.sendSystemMessage(Msg.tr("justquests.unlocked.accepted", title).append(Msg.lit(" "))
                    .append(Msg.button(Msg.tr("justquests.unlocked.auto_off"), "/quest autoaccept off", Msg.tr("justquests.unlocked.auto_off_hover"))));
            } else {
                player.sendSystemMessage(Msg.tr("justquests.unlocked", title).append(Msg.lit(" "))
                    .append(Msg.button(Msg.tr("justquests.unlocked.accept"), "/quest accept " + id, Msg.tr("justquests.unlocked.accept_hover"))));
            }
        }
        if (accepted) {
            store.markDirty();
            com.erikedits.justquests.network.QuestNetwork.syncProgress(player);
        }
    }

    /**
     * A player's first time in this world (no quest record yet): with auto-accept on, every quest that
     * is open from the start is taken at once, as "Accept all" would (#23). Called last on login, so
     * older data (a migration) counts as a record.
     */
    public static void firstJoin(ServerPlayer player) {
        WorldQuestStore store = WorldQuestStore.get();
        if (store == null) return;
        PlayerQuestData own = store.peek(player.getUUID());
        if (own != null && !own.isEmpty()) return;
        if (!(own != null && own.autoAccept.isPresent() ? own.autoAccept.get() : WorldSettings.autoAccept())) return;
        acceptOpen(player);
    }

    /**
     * Takes every quest the player may take now that auto-accept may take: not a team quest, not a
     * generated one and not marked "auto_accept": false. One chat line says how many. Used on the first
     * join and when the player turns auto-accept on; returns how many were taken.
     */
    public static int acceptOpen(ServerPlayer player) {
        WorldQuestStore store = WorldQuestStore.get();
        if (store == null) return 0;
        PlayerQuestData data = store.get(player.getUUID());
        var gen = com.erikedits.justquests.generator.GenV2.get();
        int count = 0;
        for (Map.Entry<Identifier, Quest> e : QuestManager.INSTANCE.getQuests().entrySet()) {
            Quest quest = e.getValue();
            if (quest.team() || !quest.autoAccept() || (gen != null && gen.isGenerated(e.getKey().toString()))) continue;
            if (!available(player, data, e.getKey(), quest)) continue;
            data.accept(e.getKey());
            countEarlier(player, e.getKey());
            count++;
        }
        if (count > 0) {
            store.markDirty();
            player.sendSystemMessage(Msg.tr("justquests.autoaccept.accepted", count).append(Msg.lit(" "))
                .append(Msg.button(Msg.tr("justquests.unlocked.auto_off"), "/quest autoaccept off", Msg.tr("justquests.unlocked.auto_off_hover"))));
            com.erikedits.justquests.network.QuestNetwork.syncProgress(player);
        }
        return count;
    }

    /**
     * Whether the player may take the quest now - what the quest book shows as available: allowed,
     * not active or waiting to be claimed, unlocked, and never done or repeatable and off cooldown.
     */
    public static boolean available(ServerPlayer player, PlayerQuestData data, Identifier id, Quest quest) {
        if (!com.erikedits.justquests.perm.Perms.quest(player, quest) || data.isActive(id) || data.isClaimable(id)) return false;
        if (!quest.unlocked(data::isCompleted)) return false;
        Long done = data.completed.get(id);
        return done == null || quest.repeatable() && System.currentTimeMillis() - done >= quest.cooldownHours().orElse(0) * 3_600_000L;
    }

    /**
     * What an event adds to an objective: the test's amount, or for a distinct objective 1 for a
     * kind it has not counted yet (remembered from then on) and 0 for one it has.
     */
    public static int counted(QuestObjective obj, QuestProgress progress, int index, String kind, int amount) {
        // have_item: the amount is what the player holds right now, and the progress only goes up
        if (obj instanceof com.erikedits.justquests.data.objective.HaveItemObjective) return Math.max(0, amount - progress.get(index));
        if (amount <= 0 || !obj.distinct()) return amount;
        if (kind == null || progress.get(index) >= obj.requiredCount()) return 0;
        return progress.see(index, kind) ? 1 : 0;
    }

    /** The kind a distinct objective counts once: the id of the item, block or mob. */
    public static String kind(net.minecraft.world.item.ItemStack stack) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    public static String kind(net.minecraft.world.level.block.Block block) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    public static String kind(net.minecraft.world.entity.EntityType<?> type) {
        return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
    }

    /** reset_on_death: the player died, so their quests (and team quests) with that option start over. */
    public static void died(ServerPlayer player) {
        com.erikedits.justquests.team.TeamQuests.died(player);
        WorldQuestStore store = WorldQuestStore.get();
        if (store == null) return;
        // count_earlier quests with reset_on_death (#29) start over too while they are not taken yet
        boolean changed = rememberDeath(player, store);
        PlayerQuestData data = store.peek(player.getUUID());
        if (data == null) return;
        for (Map.Entry<Identifier, QuestProgress> entry : data.active.entrySet()) {
            Quest quest = QuestManager.INSTANCE.get(entry.getKey());
            if (quest == null || !quest.resetOnDeath() || !entry.getValue().hasProgress()) continue;
            entry.getValue().reset();
            player.sendSystemMessage(Msg.tr("justquests.reset.death", quest.title().get(player.clientInformation().language())));
            changed = true;
        }
        if (changed) {
            store.markDirty();
            com.erikedits.justquests.network.QuestNetwork.syncProgress(player);
        }
    }

    /**
     * Marks a quest finished for the player. With claimRewards on (the default) its rewards wait in
     * pendingClaim for the quest book's Claim button or /quest claim; otherwise they are granted now.
     * Quests with a choice reward always wait, since the player has to pick.
     *
     * @return true when the rewards wait to be claimed
     */
    public static boolean finish(ServerPlayer player, PlayerQuestData data, Identifier id, Quest quest) {
        // what it unlocks is taken or offered by unlocks(), after the caller's messages
        if (!data.isCompleted(id)) FRESH.computeIfAbsent(player.getUUID(), k -> new ArrayList<>()).add(id);
        data.complete(id);
        // a quest without rewards has nothing to claim: it is simply done
        boolean waits = !quest.rewards().isEmpty() && (WorldSettings.claimRewards() || ChoiceReward.of(quest) != null);
        com.erikedits.justquests.generator.GenV2.completed(id, player.getUUID(), waits);
        // badges for so many quests or a whole chapter (0.6.0)
        com.erikedits.justquests.badge.Badges.check(player);
        if (waits) {
            data.pendingClaim.put(id, System.currentTimeMillis());
            return true;
        }
        grant(player, quest, -1);
        return false;
    }

    /** Pays out a finished quest's waiting rewards; false if none wait (or the quest was removed since). */
    public static boolean claim(ServerPlayer player, PlayerQuestData data, Identifier id) {
        return claim(player, data, id, -1);
    }

    /** As {@link #claim(ServerPlayer, PlayerQuestData, Identifier)}, with the picked option (0-based) of a choice. */
    public static boolean claim(ServerPlayer player, PlayerQuestData data, Identifier id, int pick) {
        if (data.pendingClaim.remove(id) == null) return false;
        Quest quest = QuestManager.INSTANCE.get(id);
        if (quest != null) grant(player, quest, pick);
        com.erikedits.justquests.generator.GenV2.rewardsClaimed(id, player.getUUID());
        return quest != null;
    }

    private static void grant(ServerPlayer player, Quest quest, int pick) {
        ChoiceReward choice = ChoiceReward.of(quest);
        for (QuestReward reward : quest.rewards()) {
            if (reward == choice) choice.grant(player, pick);
            else reward.grant(player);
        }
    }

    /** A clickable [Claim rewards] that runs /quest claim for the quest. */
    public static net.minecraft.network.chat.MutableComponent claimButton(Identifier id) {
        return Msg.button(Msg.tr("justquests.rewards.button"), "/quest claim " + id, Msg.tr("justquests.rewards.button_hover"));
    }

    /** "Quest completed: X", followed by the claim button while the rewards wait. */
    private static net.minecraft.network.chat.MutableComponent completeChat(String title, Identifier id, boolean claim) {
        net.minecraft.network.chat.MutableComponent m = Msg.tr("justquests.complete.chat", title);
        return claim ? m.append(Msg.lit(" ")).append(claimButton(id)) : m;
    }
}
