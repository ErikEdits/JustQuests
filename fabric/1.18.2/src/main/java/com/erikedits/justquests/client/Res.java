package com.erikedits.justquests.client;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Resources read whole, since this Minecraft has no Optional getResource and no getResourceStack yet. */
final class Res {
    private Res() {}

    static boolean exists(ResourceLocation id) {
        return Minecraft.getInstance().getResourceManager().hasResource(id);
    }

    /** The resource of the highest pack, or empty. */
    static Optional<byte[]> read(ResourceLocation id) {
        if (!exists(id)) return Optional.empty();
        try (Resource r = Minecraft.getInstance().getResourceManager().getResource(id); InputStream in = r.getInputStream()) {
            return Optional.of(in.readAllBytes());
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    /** The resource in every pack that has it, from the lowest pack to the highest. */
    static List<byte[]> stack(ResourceLocation id) {
        List<byte[]> out = new ArrayList<>();
        try {
            for (Resource r : Minecraft.getInstance().getResourceManager().getResources(id)) {
                try (r; InputStream in = r.getInputStream()) {
                    out.add(in.readAllBytes());
                } catch (Exception e) {
                    // a pack whose copy cannot be read
                }
            }
        } catch (Exception e) {
            // no pack has it
        }
        return out;
    }

    static InputStream in(byte[] b) {
        return new ByteArrayInputStream(b);
    }

    static Reader reader(byte[] b) {
        return new InputStreamReader(new ByteArrayInputStream(b), StandardCharsets.UTF_8);
    }
}
