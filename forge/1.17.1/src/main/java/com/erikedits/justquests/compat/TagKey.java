package com.erikedits.justquests.compat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.SerializationTags;
import net.minecraft.tags.Tag;

import java.util.List;

/**
 * Minecraft before 1.18.2 has no TagKey. This stand-in keeps the tag's id and looks the tag up in
 * the game's tags when it is used, so the matchers read the same as on newer versions.
 */
public record TagKey<T>(ResourceKey<? extends Registry<T>> registry, ResourceLocation location) {

    public static <T> TagKey<T> create(ResourceKey<? extends Registry<T>> registry, ResourceLocation id) {
        return new TagKey<>(registry, id);
    }

    /** "#namespace:path" in JSON, like TagKey.hashedCodec. */
    public static <T> Codec<TagKey<T>> hashedCodec(ResourceKey<? extends Registry<T>> registry) {
        return Codec.STRING.comapFlatMap(s -> {
            if (!s.startsWith("#")) return DataResult.error("Not a tag id: " + s);
            ResourceLocation id = ResourceLocation.tryParse(s.substring(1));
            return id == null ? DataResult.error("Not a tag id: " + s) : DataResult.success(create(registry, id));
        }, t -> "#" + t.location());
    }

    /** The game's tag with this id; an empty tag when there is none (yet). */
    public Tag<T> tag() {
        Tag<T> t = SerializationTags.getInstance().getOrEmpty(registry).getTag(location);
        return t != null ? t : net.minecraft.tags.SetTag.empty();
    }

    public boolean contains(T value) {
        return tag().contains(value);
    }

    public List<T> values() {
        return tag().getValues();
    }
}
