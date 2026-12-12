package com.erikedits.justquests.create;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * A fluid in a quest goal (0.1.2): a fluid id like "create:chocolate" or a fluid tag like "#c:milk". Its flowing
 * form counts too.
 */
public record FluidMatcher(String text, ResourceLocation id, boolean tag) {

    public static final Codec<FluidMatcher> CODEC = Codec.STRING.comapFlatMap(FluidMatcher::read, FluidMatcher::text);

    private static DataResult<FluidMatcher> read(String text) {
        boolean tag = text.startsWith("#");
        ResourceLocation id = ResourceLocation.tryParse(tag ? text.substring(1) : text);
        if (id == null) return DataResult.error(() -> "Not a fluid id or #tag: " + text);
        return DataResult.success(new FluidMatcher(text, id, tag));
    }

    public boolean matches(FluidStack stack) {
        if (stack.isEmpty()) return false;
        if (tag) return stack.getFluid().is(TagKey.create(Registries.FLUID, id));
        Fluid fluid = fluid();
        return fluid != Fluids.EMPTY && stack.getFluid().isSame(fluid);
    }

    /** The fluid of an id, Fluids.EMPTY for a tag or a fluid that no installed mod adds. */
    public Fluid fluid() {
        return tag ? Fluids.EMPTY : BuiltInRegistries.FLUID.get(id);
    }

    /** Whether the id names a fluid of an installed mod (a tag is taken as it is). */
    public boolean known() {
        return tag || BuiltInRegistries.FLUID.containsKey(id);
    }

    /** The fluid's name in the player's language; a tag shows as "#c:milk". */
    public Component name() {
        Fluid fluid = fluid();
        if (fluid == Fluids.EMPTY) return Component.literal(text);
        return fluid.getFluidType().getDescription();
    }

    /** Its bucket for the quest book's icon, null when it has none. */
    public Item bucket() {
        Fluid fluid = fluid();
        if (fluid == Fluids.EMPTY && tag) {
            for (var holder : BuiltInRegistries.FLUID.getTagOrEmpty(TagKey.create(Registries.FLUID, id))) {
                if (holder.value().getBucket() != Items.AIR) return holder.value().getBucket();
            }
            return null;
        }
        Item bucket = fluid.getBucket();
        return bucket == Items.AIR ? null : bucket;
    }

    /** What the quest progress tells apart, for "distinct": one entry per fluid. */
    public static String kind(FluidStack stack) {
        Fluid fluid = stack.getFluid();
        if (fluid instanceof net.minecraft.world.level.material.FlowingFluid flowing) fluid = flowing.getSource();
        return "fluid:" + BuiltInRegistries.FLUID.getKey(fluid);
    }
}
