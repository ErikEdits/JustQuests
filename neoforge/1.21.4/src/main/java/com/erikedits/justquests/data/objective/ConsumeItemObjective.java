package com.erikedits.justquests.data.objective;

import com.erikedits.justquests.text.Msg;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Eat or drink (finish using) X of an item, any item in a tag, or anything (no item, 0.7.1). */
public record ConsumeItemObjective(ItemMatcher item, int count, boolean distinct) implements QuestObjective {
    public static final String TYPE_ID = "justquests:consume_item";

    public static final MapCodec<ConsumeItemObjective> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        // 0.7.1: without an item anything eaten or drunk counts
        ItemMatcher.CODEC.optionalFieldOf("item", ItemMatcher.ANY_FOOD).forGetter(ConsumeItemObjective::item),
        Codec.INT.fieldOf("count").forGetter(ConsumeItemObjective::count),
        // every kind of item, block or mob counts only once
        Codec.BOOL.optionalFieldOf("distinct", false).forGetter(ConsumeItemObjective::distinct)
    ).apply(instance, ConsumeItemObjective::new));

    @Override
    public String typeId() {
        return TYPE_ID;
    }

    public boolean matches(ItemStack stack) {
        return item.matches(stack);
    }

    @Override
    public int requiredCount() {
        return count;
    }

    @Override
    public String displayName() {
        return "Consume " + count + "x " + item.label();
    }

    @Override
    public Component display() {
        return Msg.tr("justquests.goal.consume_count", count, item.name());
    }
}
