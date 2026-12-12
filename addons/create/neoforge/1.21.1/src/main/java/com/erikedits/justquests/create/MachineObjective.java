package com.erikedits.justquests.create;

import com.erikedits.justquests.data.objective.ItemMatcher;
import com.erikedits.justquests.data.objective.QuestObjective;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Optional;

/**
 * Make X of an item (or any item in a tag) with one kind of Create machine. A mixer or press on a basin can make a
 * fluid instead (0.1.2): "fluid" with an id or #tag, the count in millibuckets (1000 = one bucket).
 */
public record MachineObjective(Machine machine, Optional<ItemMatcher> item, Optional<FluidMatcher> fluid, int count,
                               boolean distinct) implements QuestObjective {

    public static MapCodec<MachineObjective> codec(Machine machine) {
        MapCodec<MachineObjective> codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ItemMatcher.CODEC.optionalFieldOf("item").forGetter(MachineObjective::item),
            FluidMatcher.CODEC.optionalFieldOf("fluid").forGetter(MachineObjective::fluid),
            Codec.INT.fieldOf("count").forGetter(MachineObjective::count),
            // every kind of item counts only once
            Codec.BOOL.optionalFieldOf("distinct", false).forGetter(MachineObjective::distinct)
        ).apply(instance, (item, fluid, count, distinct) -> new MachineObjective(machine, item, fluid, count, distinct)));
        return codec.flatXmap(MachineObjective::check, DataResult::success);
    }

    private static DataResult<MachineObjective> check(MachineObjective goal) {
        String type = goal.machine.typeId();
        if (goal.item.isPresent() && goal.fluid.isPresent()) {
            return DataResult.error(() -> type + " takes \"item\" or \"fluid\", not both - make two goals");
        }
        if (goal.item.isEmpty() && goal.fluid.isEmpty()) {
            return DataResult.error(() -> type + " needs \"item\" (or \"fluid\" for mix_item and compact_item)");
        }
        if (goal.fluid.isPresent() && !goal.machine.makesFluids()) {
            return DataResult.error(() -> type + " can't count \"fluid\": only mix_item and compact_item make fluids");
        }
        if (goal.fluid.isPresent() && !goal.fluid.get().known()) {
            JustQuestsCreate.LOG.warn("Unknown fluid {} in a {} goal (is its mod installed?): it never counts",
                goal.fluid.get().text(), type);
        }
        return DataResult.success(goal);
    }

    public boolean matches(Machine by, ItemStack stack) {
        return machine == by && item.isPresent() && item.get().matches(stack);
    }

    public boolean matches(Machine by, FluidStack stack) {
        return machine == by && fluid.isPresent() && fluid.get().matches(stack);
    }

    @Override
    public String typeId() {
        return machine.typeId();
    }

    @Override
    public int requiredCount() {
        return count;
    }

    @Override
    public String displayName() {
        String what = item.isPresent() ? count + "x " + item.get().label() : count + " mB " + fluid.get().text();
        return machine.name().toLowerCase(java.util.Locale.ROOT) + " " + what;
    }

    @Override
    public Component display() {
        if (fluid.isPresent()) return Component.translatable(machine.key() + "_fluid_count", count, fluid.get().name());
        return Component.translatable(machine.key() + "_count", count, item.get().name());
    }

    @Override
    public Component goal() {
        return Component.translatable(machine.key(), fluid.isPresent() ? fluid.get().name() : item.get().name());
    }

    @Override
    public Item icon() {
        if (fluid.isPresent()) return fluid.get().bucket();
        List<Item> items = item.get().items();
        return items.isEmpty() ? null : items.get(0);
    }
}
