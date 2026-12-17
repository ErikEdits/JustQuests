package com.erikedits.justquests.data;

import com.erikedits.justquests.player.QuestProgress;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * All quest data for a single player. Stored per-world in progress.json
 * (see WorldQuestStore). Forward-compatible fields are reserved now so the
 * format never needs a migration later:
 *  - teamId: optional group id for future team-quest integration (Q14)
 *  - pendingClaim: finished quests whose rewards wait to be claimed (Claim
 *    button in the quest book or /quest claim): quest id -> completion time (Q48)
 *  - completed: quest id -> last completion timestamp (epoch millis), used
 *    for the 6-day no-repeat window and repeatable quests (Q26)
 */
public class PlayerQuestData {
    public Optional<String> teamId = Optional.empty();
    public final Map<ResourceLocation, QuestProgress> active = new HashMap<>();
    public final Map<ResourceLocation, Long> pendingClaim = new HashMap<>();
    public final Map<ResourceLocation, Long> completed = new HashMap<>();
    /** The player's own choice for accepting unlocked quests at once; empty = the world's setting (autoAccept). */
    public Optional<Boolean> autoAccept = Optional.empty();
    /** Badges earned (0.6.0): badge id -> when. */
    public final Map<ResourceLocation, Long> badges = new HashMap<>();
    /** The badge whose sign stands before the name: a badge id, "none" to show none, empty = the newest. */
    public Optional<String> shownBadge = Optional.empty();
    /**
     * count_earlier with reset_on_death (#29): what the statistics counted when the player last died, "goal type
     * kind" -> times. Those quests count only what came after.
     */
    public final Map<String, Integer> deathBase = new HashMap<>();

    public static final Codec<PlayerQuestData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.STRING.optionalFieldOf("teamId").forGetter(d -> d.teamId),
        Codec.unboundedMap(ResourceLocation.CODEC, QuestProgress.CODEC).optionalFieldOf("active", Map.of()).forGetter(d -> d.active),
        Codec.unboundedMap(ResourceLocation.CODEC, Codec.LONG).optionalFieldOf("pendingClaim", Map.of()).forGetter(d -> d.pendingClaim),
        Codec.unboundedMap(ResourceLocation.CODEC, Codec.LONG).optionalFieldOf("completed", Map.of()).forGetter(d -> d.completed),
        Codec.BOOL.optionalFieldOf("autoAccept").forGetter(d -> d.autoAccept),
        Codec.unboundedMap(ResourceLocation.CODEC, Codec.LONG).optionalFieldOf("badges", Map.of()).forGetter(d -> d.badges),
        Codec.STRING.optionalFieldOf("shownBadge").forGetter(d -> d.shownBadge),
        Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("deathBase", Map.of()).forGetter(d -> d.deathBase)
    ).apply(instance, (teamId, active, pendingClaim, completed, autoAccept, badges, shownBadge, deathBase) -> {
        PlayerQuestData d = new PlayerQuestData(teamId, active, pendingClaim, completed);
        d.autoAccept = autoAccept;
        d.badges.putAll(badges);
        d.shownBadge = shownBadge;
        d.deathBase.putAll(deathBase);
        return d;
    }));

    public PlayerQuestData() {}

    public PlayerQuestData(Optional<String> teamId,
                           Map<ResourceLocation, QuestProgress> active,
                           Map<ResourceLocation, Long> pendingClaim,
                           Map<ResourceLocation, Long> completed) {
        this.teamId = teamId;
        this.active.putAll(active);
        this.pendingClaim.putAll(pendingClaim);
        this.completed.putAll(completed);
    }

    public boolean isActive(ResourceLocation id) {
        return active.containsKey(id);
    }

    public boolean isCompleted(ResourceLocation id) {
        return completed.containsKey(id);
    }

    /** A finished quest whose rewards still wait to be claimed. */
    public boolean isClaimable(ResourceLocation id) {
        return pendingClaim.containsKey(id);
    }

    /**
     * Adds the quest to active. Eligibility (already completed / not
     * repeatable / cooldown / prerequisites) is enforced by the caller
     * (QuestCommand.accept), which has the Quest definition; a re-accepted
     * repeatable quest keeps its old completion timestamp until re-completed.
     */
    public void accept(ResourceLocation id) {
        active.putIfAbsent(id, new QuestProgress());
    }

    public void abandon(ResourceLocation id) {
        active.remove(id);
    }

    /** Marks a quest finished: removes it from active and records the timestamp. */
    public void complete(ResourceLocation id) {
        active.remove(id);
        completed.put(id, System.currentTimeMillis());
    }

    public boolean isEmpty() {
        return active.isEmpty() && pendingClaim.isEmpty() && completed.isEmpty() && autoAccept.isEmpty()
            && badges.isEmpty() && shownBadge.isEmpty() && deathBase.isEmpty();
    }
}
