package com.erikedits.justquests.compat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Minecraft 1.17 ships Gson 2.8.0: no public deepCopy and no JsonObject.keySet yet. */
public final class Gson8 {
    private Gson8() {}

    @SuppressWarnings("unchecked")
    public static <T extends JsonElement> T copy(T e) {
        return e == null ? null : (T) copyOf(e);
    }

    private static JsonElement copyOf(JsonElement e) {
        if (e.isJsonNull()) return JsonNull.INSTANCE;
        if (e.isJsonPrimitive()) return e;
        if (e.isJsonArray()) {
            JsonArray out = new JsonArray();
            for (JsonElement x : e.getAsJsonArray()) out.add(copyOf(x));
            return out;
        }
        JsonObject out = new JsonObject();
        for (Map.Entry<String, JsonElement> x : e.getAsJsonObject().entrySet()) out.add(x.getKey(), copyOf(x.getValue()));
        return out;
    }

    public static Set<String> keys(JsonObject o) {
        Set<String> out = new LinkedHashSet<>();
        for (Map.Entry<String, JsonElement> e : o.entrySet()) out.add(e.getKey());
        return out;
    }
}
