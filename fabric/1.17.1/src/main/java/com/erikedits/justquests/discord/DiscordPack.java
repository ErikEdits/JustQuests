package com.erikedits.justquests.discord;

import com.erikedits.justquests.JustQuests;
import com.erikedits.justquests.badge.Badges;
import com.erikedits.justquests.data.Badge;
import com.erikedits.justquests.data.PlayerQuestData;
import com.erikedits.justquests.data.QuestManager;
import com.erikedits.justquests.storage.WorldQuestStore;
import com.erikedits.justquests.storage.WorldSettings;
import com.erikedits.justquests.text.Msg;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Badges as roles on the pack's own Discord (0.6.2). A modpack or a server connects to the JustQuests bot
 * on its own Discord with a token from the bot's panel: config/justquests/discord-pack.json
 * ({"token": "jqp_...", "enabled": true}, may be shipped in a modpack) or /quest discord setup &lt;token&gt;.
 * Its players link with a code from that Discord (/justquests link there gives P-XXXXXX, then
 * /quest discord link P-XXXXXX here), and the badges of the pack become roles there.
 * <ul>
 * <li>Apart from {@link DiscordLink} (the JustQuests community Discord): a player can be linked to both.</li>
 * <li>Nothing leaves the game without a token. With one: at the start the pack's namespaces (they bind the
 *     token to this pack), its quest and badge ids; for linked players their Minecraft name, UUID, their
 *     badges of the pack, how many quests they finished and whether the world counts as cheating.</li>
 * <li>The pack's namespaces are those of its datapack quests and badges (not the ones inside mod jars),
 *     the same the bot finds in a published version of the pack. A pack with only custom-quests.json or
 *     the quests folder uses the namespaces of those, else "justquests".</li>
 * <li>Badges made in the panel come with the answer to the start and can be given by quests like any badge
 *     (kept in discord-pack-cache.json for starts without the bot).</li>
 * </ul>
 */
public final class DiscordPack {
    public static final String DEFAULT_API = "https://justquests.erikbestemc-da62f9.workers.dev/api/v1/pack";
    /** A link code of a pack's Discord: P- and six letters or digits (the community Discord's codes have no P-). */
    private static final Pattern CODE = Pattern.compile("(?i)^P-[A-Z2-9]{6}$");
    private static final Pattern TOKEN = Pattern.compile("^jqp_[A-Za-z0-9_-]{20,600}$");
    private static final Pattern NAME = Pattern.compile("^[A-Za-z0-9_.]{1,16}$");
    private static final Pattern LINKISH = Pattern.compile("(?i)(https?:|www\\.|discord\\.gg|discord(app)?\\.com/invite|\\.(gg|com|net|org|io|de|xyz)\\b)");
    private static final Pattern COLOR = Pattern.compile("^#[0-9a-fA-F]{6}$");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    /** The bot takes request bodies up to 16 KB; the start leaves room below that. */
    private static final int MAX_BODY = 16 * 1024, HELLO_BUDGET = 14_000;
    private static final int PER_MINUTE = 20;
    private static final long RESEND = 24L * 3600_000L;

    private enum State { OFF, CONNECTING, ACTIVE, BLOCKED }

    private static MinecraftServer server;
    private static JsonObject info = new JsonObject();
    private static Path configFile, linksFile, requestsFile, cacheFile;
    private static String token = "", api = DEFAULT_API;
    private static State state = State.OFF;
    /** Why the bot refused the pack (its message), while BLOCKED. */
    private static String refused = "";
    private static String packName = "", guildName = "", privacy = "", panel = "";
    private static List<String> namespaces = List.of();
    private static String sentFingerprint = "";
    private static long helloAt, reloadedAt;
    private static int helloFailures;
    /** Who ran /quest discord setup, told how the start went. */
    private static Consumer<Component> setupReply;
    /** uuid -> {token, user, guild, name, since, synced} */
    private static JsonObject links = new JsonObject();
    /** {hash, badges: {id: status}, reasons: {id: reason}} of the last request for the pack's badges */
    private static JsonObject requests = new JsonObject();
    private static final Map<UUID, Long> due = new LinkedHashMap<>();
    private static final Map<UUID, Integer> failures = new HashMap<>();
    private static final Set<UUID> toldCheats = new HashSet<>();
    private static long pauseUntil, minuteStart;
    private static int sentThisMinute;

    private DiscordPack() {}

    // ---- life cycle

    /** Server started: reads the token and the links; with a token the pack says hello to the bot. */
    public static void init(MinecraftServer s, JsonObject serverInfo) {
        server = s;
        info = com.erikedits.justquests.compat.Gson8.copy(serverInfo);
        info.addProperty("kind", "mod");
        Path dir = WorldSettings.configDir().resolve("justquests");
        configFile = dir.resolve("discord-pack.json");
        linksFile = dir.resolve("discord-pack-links.json");
        requestsFile = dir.resolve("discord-pack-requests.json");
        cacheFile = dir.resolve("discord-pack-cache.json");
        links = read(linksFile);
        requests = read(requestsFile);
        due.clear();
        failures.clear();
        toldCheats.clear();
        pauseUntil = 0;
        sentFingerprint = "";
        readConfig();
        // the panel's badges from the last start, so quests can give them before (or without) the bot's answer
        JsonObject cache = read(cacheFile);
        if (configured() && cache.has("badges") && cache.get("badges").isJsonArray()) {
            setPanelBadges(cache.getAsJsonArray("badges"));
            packName = str(cache, "pack_name");
            guildName = str(cache, "guild_name");
        } else {
            Badges.setPanel(Map.of());
        }
        if (configured()) connect();
    }

    public static void stop() {
        server = null;
        due.clear();
        setupReply = null;
        state = State.OFF;
    }

    private static void readConfig() {
        JsonObject c = read(configFile);
        token = str(c, "token").trim();
        String a = str(c, "api").trim();
        api = a.isEmpty() ? DEFAULT_API : (a.endsWith("/") ? a.substring(0, a.length() - 1) : a);
        boolean on = !c.has("enabled") || !c.get("enabled").isJsonPrimitive() || c.get("enabled").getAsBoolean();
        state = on && TOKEN.matcher(token).matches() ? State.CONNECTING : State.OFF;
        if (on && !token.isEmpty() && state == State.OFF) {
            JustQuests.LOG.warn("JustQuests Discord pack: {} holds no valid pack token (jqp_...)", configFile);
        }
    }

    /** Whether this game or server has a pack token (switched on). */
    public static boolean configured() {
        return server != null && state != State.OFF;
    }

    private static void connect() {
        state = State.CONNECTING;
        helloAt = System.currentTimeMillis();
        helloFailures = 0;
    }

    /** Quests or badges were (re)loaded: a changed pack says hello again, else its badges are asked for again. */
    public static void reloaded() {
        if (configured()) reloadedAt = System.currentTimeMillis();
    }

    /** Once a second (from DiscordLink.tick). */
    public static void tick() {
        if (!configured()) return;
        long now = System.currentTimeMillis();
        if (reloadedAt > 0 && now - reloadedAt > 3000) {
            reloadedAt = 0;
            // a refused pack tries again after a reload too (its namespaces may be right now)
            boolean changed = !sha(GSON.toJson(fingerprint())).equals(sentFingerprint);
            if (changed && state != State.CONNECTING) connect();
            else if (state == State.ACTIVE) requestBadges();
        }
        if (state == State.CONNECTING && helloAt > 0 && now >= helloAt) {
            helloAt = 0;
            hello();
        }
        if (state != State.ACTIVE || due.isEmpty() || now < pauseUntil) return;
        if (now - minuteStart > 60_000) {
            minuteStart = now;
            sentThisMinute = 0;
        }
        for (Iterator<Map.Entry<UUID, Long>> it = due.entrySet().iterator(); it.hasNext() && sentThisMinute < PER_MINUTE; ) {
            Map.Entry<UUID, Long> e = it.next();
            if (e.getValue() > now) continue;
            it.remove();
            sentThisMinute++;
            sendBadges(e.getKey());
        }
    }

    /** A player joined: a linked one's badges go again if they weren't sent for a day. */
    public static void joined(ServerPlayer player) {
        JsonObject link = link(player.getUUID());
        if (link == null || !configured()) return;
        long synced = link.has("synced") ? link.get("synced").getAsLong() : 0;
        if (System.currentTimeMillis() - synced > RESEND) schedule(player.getUUID(), 10_000);
    }

    /** The player's badges changed: a linked player's are sent soon. */
    public static void badgesChanged(ServerPlayer player) {
        if (link(player.getUUID()) != null && configured()) schedule(player.getUUID(), 5_000);
    }

    private static void schedule(UUID player, long inMillis) {
        due.merge(player, System.currentTimeMillis() + inMillis, Math::min);
    }

    // ---- the start: the pack and its namespaces

    private static void hello() {
        JsonObject fp = fingerprint();
        String hash = sha(GSON.toJson(fp));
        JsonObject body = new JsonObject();
        body.add("fingerprint", fp);
        body.add("server", info);
        post("/hello", body, (status, json) -> {
            if (status == 200) {
                state = State.ACTIVE;
                refused = "";
                helloFailures = 0;
                sentFingerprint = hash;
                namespaces = strings(fp.getAsJsonArray("namespaces"));
                packName = str(json, "pack_name");
                guildName = str(json, "guild_name");
                JsonArray panelBadges = json.has("badges") && json.get("badges").isJsonArray() ? json.getAsJsonArray("badges") : new JsonArray();
                setPanelBadges(panelBadges);
                JsonObject cache = new JsonObject();
                cache.addProperty("pack_name", packName);
                cache.addProperty("guild_name", guildName);
                cache.add("badges", panelBadges);
                save(cacheFile, cache);
                JustQuests.LOG.info("JustQuests Discord pack: connected, pack '{}' on the Discord '{}' (namespaces {})",
                    packName, guildName, String.join(", ", namespaces));
                answerSetup(Msg.tr("justquests.discord.pack.connected", packName, guildName));
                health();
                requestBadges();
                // the linked players who are online now: their badges soon
                if (server != null) {
                    for (ServerPlayer p : server.getPlayerList().getPlayers()) joined(p);
                }
            } else if (status == 403 || status == 400 || status == 401) {
                state = State.BLOCKED;
                refused = str(json, "message").isEmpty() ? "HTTP " + status + " " + str(json, "error") : str(json, "message");
                JustQuests.LOG.warn("JustQuests Discord pack: the bot refused this pack ({}): {}", str(json, "error"), refused);
                answerSetup(Msg.tr("justquests.discord.pack.refused", refused));
            } else {
                // offline, timeout, rate limit: again later, waiting longer each time (at most 30 minutes)
                helloFailures++;
                long wait = status == 429 ? Math.max(60_000L, pauseUntil - System.currentTimeMillis())
                    : Math.min(30L * 60_000L, 30_000L << Math.min(6, helloFailures - 1));
                helloAt = System.currentTimeMillis() + wait;
                if (helloFailures == 1) {
                    JustQuests.LOG.warn("JustQuests Discord pack: the bot can't be reached ({}), trying again", status);
                    answerSetup(Msg.tr("justquests.discord.offline"));
                }
            }
        });
    }

    private static void answerSetup(Component c) {
        Consumer<Component> r = setupReply;
        setupReply = null;
        if (r != null) r.accept(c);
    }

    /** What binds the token to this pack: its namespaces, plus its quest and badge ids as far as they fit. */
    static JsonObject fingerprint() {
        Set<String> ns = new TreeSet<>();
        List<String> quests = new ArrayList<>(), badges = new ArrayList<>();
        for (ResourceLocation id : QuestManager.INSTANCE.datapackIds()) {
            if (inJar("quests", id)) continue;
            ns.add(id.getNamespace());
            quests.add(id.toString());
        }
        for (ResourceLocation id : Badges.datapackIds()) {
            if (inJar("badges", id)) continue;
            ns.add(id.getNamespace());
            badges.add(id.toString());
        }
        ns.remove("minecraft");
        if (ns.isEmpty()) {
            // no datapack of its own: the namespaces of custom-quests.json and the quests folder
            for (ResourceLocation id : QuestManager.INSTANCE.customIds()) ns.add(id.getNamespace());
            for (ResourceLocation id : Badges.customIds()) ns.add(id.getNamespace());
            ns.remove("minecraft");
        }
        if (ns.isEmpty()) ns.add(JustQuests.MOD_ID);
        JsonObject fp = new JsonObject();
        JsonArray n = new JsonArray();
        ns.stream().filter(x -> x.matches("[a-z0-9_.-]{1,64}")).limit(50).forEach(n::add);
        fp.add("namespaces", n);
        int size = GSON.toJson(n).length() + 200;
        JsonArray q = new JsonArray(), b = new JsonArray();
        for (String id : new TreeSet<>(quests)) {
            if (size + id.length() + 4 > HELLO_BUDGET) break;
            q.add(id);
            size += id.length() + 4;
        }
        for (String id : new TreeSet<>(badges)) {
            if (size + id.length() + 4 > HELLO_BUDGET) break;
            b.add(id);
            size += id.length() + 4;
        }
        fp.add("quests", q);
        fp.add("badges", b);
        return fp;
    }

    /** Whether a quest or badge file is part of a mod (JustQuests' own ones, an addon) and not of the pack. */
    private static boolean inJar(String folder, ResourceLocation id) {
        String path = "data/" + id.getNamespace() + "/justquests/" + folder + "/" + id.getPath() + ".json";
        try {
            ClassLoader loader = DiscordPack.class.getClassLoader();
            if (loader != null && loader.getResource(path) != null) return true;
            return DiscordPack.class.getResource("/" + path) != null;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean ownNamespace(ResourceLocation id) {
        return namespaces.contains(id.getNamespace());
    }

    /** The badges made in the panel, as badges of this game. */
    private static void setPanelBadges(JsonArray list) {
        Map<ResourceLocation, Badge> out = new HashMap<>();
        for (JsonElement e : list) {
            if (!e.isJsonObject()) continue;
            JsonObject o = e.getAsJsonObject();
            ResourceLocation id = ResourceLocation.tryParse(str(o, "id"));
            if (id == null || str(o, "name").isEmpty()) continue;
            JsonObject b = new JsonObject();
            b.addProperty("name", str(o, "name"));
            b.addProperty("description", str(o, "description"));
            if (COLOR.matcher(str(o, "color")).matches()) b.addProperty("color", str(o, "color"));
            Badge.CODEC.parse(JsonOps.INSTANCE, b).result().ifPresent(badge -> out.put(id, badge));
        }
        Badges.setPanel(out);
    }

    // ---- commands

    /** Whether a link code is one of a pack's Discord (P-XXXXXX). */
    public static boolean handles(String code) {
        return code != null && CODE.matcher(code.trim()).matches();
    }

    /** /quest discord link P-XXXXXX */
    public static void link(ServerPlayer player, String code, Consumer<Component> reply) {
        if (!configured()) {
            reply.accept(Msg.tr("justquests.discord.pack.none"));
            return;
        }
        if (state == State.BLOCKED) {
            reply.accept(Msg.tr("justquests.discord.pack.blocked", refused));
            return;
        }
        String name = player.getName().getString();
        if (!NAME.matcher(name).matches()) {
            reply.accept(Msg.tr("justquests.discord.failed", "name"));
            return;
        }
        reply.accept(Msg.tr("justquests.discord.pack.sending", guild(), Msg.url(privacy.isEmpty() ? api.replaceAll("/api/v1/pack$", "") + "/privacy" : privacy)));
        JsonObject body = new JsonObject();
        body.addProperty("code", code.trim().toUpperCase(java.util.Locale.ROOT));
        body.addProperty("minecraft_uuid", player.getUUID().toString());
        body.addProperty("minecraft_name", name);
        body.add("server", info);
        UUID id = player.getUUID();
        post("/link/confirm", body, (status, json) -> {
            ServerPlayer p = online(id);
            if (status == 200 && json.has("sync_token")) {
                JsonObject l = new JsonObject();
                l.addProperty("token", json.get("sync_token").getAsString());
                l.addProperty("user", str(json, "discord_user").isEmpty() ? "?" : str(json, "discord_user"));
                l.addProperty("guild", str(json, "guild_name"));
                l.addProperty("name", name);
                l.addProperty("since", System.currentTimeMillis());
                links.add(id.toString(), l);
                save(linksFile, links);
                if (!str(json, "guild_name").isEmpty()) guildName = str(json, "guild_name");
                tell(p, Msg.tr("justquests.discord.pack.linked", str(l, "user"), guild()));
                schedule(id, 0);
            } else if (status == 404) {
                tell(p, Msg.tr("justquests.discord.pack.code_invalid", "/justquests link", guild()));
            } else if (status == 403) {
                blocked(json);
                tell(p, Msg.tr("justquests.discord.pack.blocked", refused));
            } else {
                tell(p, error(status, json));
            }
        });
    }

    /** /quest discord unlink: false if the player has no link to the pack's Discord. */
    public static boolean unlink(ServerPlayer player, Consumer<Component> reply) {
        JsonObject l = link(player.getUUID());
        if (l == null) return false;
        String where = str(l, "guild").isEmpty() ? guild() : str(l, "guild");
        links.remove(player.getUUID().toString());
        save(linksFile, links);
        due.remove(player.getUUID());
        reply.accept(Msg.tr("justquests.discord.pack.unlinked", where));
        if (!configured()) return true;
        JsonObject body = new JsonObject();
        body.addProperty("minecraft_uuid", player.getUUID().toString());
        body.addProperty("sync_token", str(l, "token"));
        UUID id = player.getUUID();
        post("/unlink", body, (status, json) -> {
            if (status != 200 && status != 401) tell(online(id), Msg.tr("justquests.discord.pack.unlink_failed", where, "/justquests unlink"));
        });
        return true;
    }

    /** The player's link to the pack's Discord for /quest discord status; null without a pack token. */
    public static Component status(ServerPlayer player) {
        if (!configured()) return null;
        if (state == State.BLOCKED) return Msg.tr("justquests.discord.pack.blocked", refused);
        JsonObject l = link(player.getUUID());
        if (l == null) return Msg.tr("justquests.discord.pack.not_linked", guild(), "/justquests link");
        return Msg.tr("justquests.discord.pack.status", guild(), str(l, "user"), "/quest discord unlink");
    }

    /** /quest discord setup &lt;token|off&gt; (operators, console): saves the token and connects. */
    public static int setup(String value, Consumer<Component> reply) {
        if (server == null) return 0;
        String v = value.trim();
        JsonObject c = read(configFile);
        if (v.equalsIgnoreCase("off")) {
            c.addProperty("enabled", false);
            writeConfig(c);
            state = State.OFF;
            due.clear();
            Badges.setPanel(Map.of());
            reply.accept(Msg.tr("justquests.discord.pack.setup_off", "/quest discord setup <token>"));
            return 1;
        }
        if (!TOKEN.matcher(v).matches()) {
            reply.accept(Msg.tr("justquests.discord.pack.setup_invalid", Msg.url(api.replaceAll("/api/v1/pack$", "") + "/panel")));
            return 0;
        }
        c.addProperty("token", v);
        c.addProperty("enabled", true);
        writeConfig(c);
        readConfig();
        reply.accept(Msg.tr("justquests.discord.pack.setup_saved", "config/justquests/discord-pack.json"));
        setupReply = reply;
        sentFingerprint = "";
        connect();
        return 1;
    }

    private static void writeConfig(JsonObject c) {
        c.remove("_help");
        JsonObject out = new JsonObject();
        out.addProperty("_help", "JustQuests: the token that connects this pack or server to the JustQuests bot on its own "
            + "Discord (its badges become roles there). Get it in the bot's panel. It may be shipped in a modpack: it only "
            + "works for this pack. \"enabled\": false turns the connection off.");
        c.entrySet().forEach(e -> out.add(e.getKey(), e.getValue()));
        try {
            Files.createDirectories(configFile.getParent());
            com.erikedits.justquests.storage.SafeFiles.write(configFile, GSON.toJson(out));
        } catch (Exception e) {
            JustQuests.LOG.error("Could not write {}", configFile, e);
        }
    }

    /** For /quest badges (operators): the connection and what the Discord said about the pack's badges. */
    public static Map<String, String> requestStatus() {
        Map<String, String> out = new LinkedHashMap<>();
        if (!configured()) return out;
        String s = switch (state) {
            case ACTIVE -> "connected: " + packName + " on " + guildName;
            case BLOCKED -> "refused: " + refused;
            default -> "connecting";
        };
        out.put("Discord pack", s);
        if (requests.has("badges") && requests.get("badges").isJsonObject()) {
            Map<String, Integer> count = new TreeMap<>();
            for (Map.Entry<String, JsonElement> e : requests.getAsJsonObject("badges").entrySet()) {
                count.merge(e.getValue().getAsString(), 1, Integer::sum);
            }
            StringBuilder b = new StringBuilder();
            count.forEach((k, n) -> b.append(b.length() == 0 ? "" : ", ").append(n).append(" ").append(k));
            if (requests.has("reasons") && requests.get("reasons").isJsonObject()) {
                for (Map.Entry<String, JsonElement> e : requests.getAsJsonObject("reasons").entrySet()) {
                    b.append("; ").append(e.getKey()).append(": ").append(e.getValue().getAsString());
                }
            }
            if (b.length() > 0) out.put("Discord pack badges", b.toString());
        }
        return out;
    }

    private static String guild() {
        return guildName.isEmpty() ? (packName.isEmpty() ? "?" : packName) : guildName;
    }

    private static JsonObject link(UUID player) {
        JsonElement l = links.get(player.toString());
        return l != null && l.isJsonObject() && l.getAsJsonObject().has("token") ? l.getAsJsonObject() : null;
    }

    private static ServerPlayer online(UUID id) {
        return server == null ? null : server.getPlayerList().getPlayer(id);
    }

    private static void tell(ServerPlayer p, Component c) {
        if (p != null) p.displayClientMessage(c, false);
    }

    private static void blocked(JsonObject json) {
        state = State.BLOCKED;
        refused = str(json, "message").isEmpty() ? str(json, "error") : str(json, "message");
        JustQuests.LOG.warn("JustQuests Discord pack: the bot refused this pack ({}): {}", str(json, "error"), refused);
    }

    // ---- badges to the bot

    /** Whether the player's world counts as cheating: creative or spectator, or commands in a singleplayer world. */
    private static boolean cheats(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) return true;
        return server != null && !server.isDedicatedServer() && com.erikedits.justquests.perm.Perms.op(player);
    }

    private static void sendBadges(UUID id) {
        JsonObject l = link(id);
        WorldQuestStore store = WorldQuestStore.get();
        ServerPlayer online = online(id);
        if (l == null || store == null) return;
        PlayerQuestData data = store.peek(id);
        JsonArray badges = new JsonArray();
        int done = 0;
        if (data != null) {
            for (ResourceLocation b : data.badges.keySet()) {
                if (ownNamespace(b) && badges.size() < 500) badges.add(b.toString());
            }
            done = data.completed.size();
        }
        JsonObject stats = new JsonObject();
        stats.addProperty("quests_done", done);
        stats.addProperty("streak", 0);
        JsonObject body = new JsonObject();
        body.addProperty("minecraft_uuid", id.toString());
        body.addProperty("sync_token", str(l, "token"));
        body.add("badges", badges);
        body.add("stats", stats);
        body.addProperty("cheats", online != null && cheats(online));
        post("/badges", body, (status, json) -> {
            ServerPlayer p = online(id);
            if (status == 200) {
                failures.remove(id);
                l.addProperty("synced", System.currentTimeMillis());
                save(linksFile, links);
                if (json.has("roles_added") && json.get("roles_added").isJsonArray() && json.getAsJsonArray("roles_added").size() > 0) {
                    tell(p, Msg.tr("justquests.discord.pack.roles", guild(), String.join(", ", strings(json.getAsJsonArray("roles_added")))));
                }
                if (json.has("not_in_guild") && json.get("not_in_guild").getAsBoolean()) {
                    tell(p, Msg.tr("justquests.discord.pack.join", guild()));
                }
                if ("cheats".equals(str(json, "ignored")) && toldCheats.add(id)) {
                    tell(p, Msg.tr("justquests.discord.pack.cheats", guild()));
                }
            } else if (status == 401) {
                links.remove(id.toString());
                save(linksFile, links);
                tell(p, Msg.tr("justquests.discord.pack.token_gone", guild(), "/justquests link"));
            } else if (status == 403) {
                blocked(json);
            } else if (status == 429) {
                schedule(id, 0);
            } else {
                int n = failures.merge(id, 1, Integer::sum);
                if (n <= 6) schedule(id, Math.min(30L * 60_000L, 30_000L << (n - 1)));
            }
        });
    }

    /** The pack's own badges (not the panel's) go to the Discord's admins for approval, 20 per request. */
    private static void requestBadges() {
        if (state != State.ACTIVE) return;
        Map<ResourceLocation, Badge> panelBadges = Badges.panel();
        List<JsonObject> list = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Badge> e : Badges.sorted()) {
            ResourceLocation id = e.getKey();
            if (!ownNamespace(id) || panelBadges.containsKey(id) || inJar("badges", id)) continue;
            Badge b = e.getValue();
            String name = b.name().getDefault().trim();
            if (name.isEmpty() || name.length() > 32 || name.contains("@") || LINKISH.matcher(name).find()) {
                JustQuests.LOG.warn("JustQuests Discord pack: badge {} is not sent to the Discord: its name must be 1-32 "
                    + "characters without @ or links", id);
                continue;
            }
            JsonObject o = new JsonObject();
            o.addProperty("id", id.toString());
            o.addProperty("name", name);
            if (COLOR.matcher(b.color()).matches()) o.addProperty("color", b.color());
            o.addProperty("description", cut(b.description().getDefault()));
            o.addProperty("how", cut(b.how().getDefault()));
            list.add(o);
            if (list.size() == 100) break;
        }
        if (list.isEmpty()) return;
        String hash = sha(GSON.toJson(list));
        JsonObject known = requests.has("badges") && requests.get("badges").isJsonObject() ? requests.getAsJsonObject("badges") : new JsonObject();
        boolean pending = known.entrySet().stream().anyMatch(e -> "pending".equals(e.getValue().getAsString()));
        // asked before with the same badges and all decided: nothing to ask again
        if (hash.equals(str(requests, "hash")) && !pending && known.size() >= list.size()) return;
        JsonObject result = new JsonObject();
        result.addProperty("hash", hash);
        result.add("badges", new JsonObject());
        result.add("reasons", new JsonObject());
        requests = result;
        for (int i = 0; i < list.size(); i += 20) {
            JsonArray chunk = new JsonArray();
            list.subList(i, Math.min(list.size(), i + 20)).forEach(chunk::add);
            JsonObject body = new JsonObject();
            body.add("badges", chunk);
            post("/badges/request", body, (status, json) -> {
                if (status == 202 && json.has("badges") && json.get("badges").isJsonArray()) {
                    for (JsonElement e : json.getAsJsonArray("badges")) {
                        if (!e.isJsonObject()) continue;
                        JsonObject o = e.getAsJsonObject();
                        result.getAsJsonObject("badges").addProperty(str(o, "id"), str(o, "status"));
                        if (!str(o, "reason").isEmpty()) result.getAsJsonObject("reasons").addProperty(str(o, "id"), str(o, "reason"));
                        if ("rejected".equals(str(o, "status"))) {
                            JustQuests.LOG.info("JustQuests Discord pack: the Discord declined badge {}{}", str(o, "id"),
                                str(o, "reason").isEmpty() ? "" : " (" + str(o, "reason") + ")");
                        }
                    }
                } else if (status == 403) {
                    blocked(json);
                } else {
                    result.remove("hash");   // asked again at the next start
                    JustQuests.LOG.warn("JustQuests Discord pack: the badges could not be sent ({} {} {})", status,
                        str(json, "field"), str(json, "message"));
                }
                save(requestsFile, result);
            });
        }
    }

    private static String cut(String s) {
        return s.length() <= 200 ? s : s.substring(0, 199) + "…";
    }

    /** The bot's privacy page, asked once a start. */
    private static void health() {
        get("/health", (status, json) -> {
            if (status != 200) return;
            if (!str(json, "privacy").isEmpty()) privacy = str(json, "privacy");
            if (!str(json, "panel").isEmpty()) panel = str(json, "panel");
        });
    }

    // ---- HTTP

    private interface Answer {
        void accept(int status, JsonObject json);
    }

    private static void post(String path, JsonObject body, Answer answer) {
        byte[] bytes = GSON.toJson(body).getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_BODY) {
            JustQuests.LOG.warn("JustQuests Discord pack: request to {} too big ({} bytes)", path, bytes.length);
            return;
        }
        send(HttpRequest.newBuilder(URI.create(api + path)).POST(HttpRequest.BodyPublishers.ofByteArray(bytes))
            .header("Content-Type", "application/json"), answer);
    }

    private static void get(String path, Answer answer) {
        send(HttpRequest.newBuilder(URI.create(api + path)).GET(), answer);
    }

    private static void send(HttpRequest.Builder request, Answer answer) {
        MinecraftServer s = server;
        if (s == null) return;
        HttpRequest r;
        try {
            r = request.timeout(Duration.ofSeconds(30))
                .header("Authorization", "Pack " + token)
                .header("User-Agent", "JustQuests/" + str(info, "mod_version") + " (" + str(info, "loader") + " " + str(info, "mc_version") + ")")
                .build();
        } catch (IllegalArgumentException e) {
            JustQuests.LOG.warn("JustQuests Discord pack: bad api address in {}: {}", configFile, e.getMessage());
            return;
        }
        DiscordLink.HTTP.sendAsync(r, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).whenComplete((resp, err) -> {
            int status = err != null ? 0 : resp.statusCode();
            JsonObject json = new JsonObject();
            if (resp != null) {
                try {
                    JsonElement j = new JsonParser().parse(resp.body());
                    if (j.isJsonObject()) json = j.getAsJsonObject();
                } catch (Exception ignored) {
                }
                if (status == 429) {
                    long wait = resp.headers().firstValue("Retry-After").map(v -> {
                        try {
                            return Long.parseLong(v.trim()) * 1000L;
                        } catch (NumberFormatException e) {
                            return 60_000L;
                        }
                    }).orElse(json.has("retry_after") ? json.get("retry_after").getAsLong() * 1000L : 60_000L);
                    pauseUntil = Math.max(pauseUntil, System.currentTimeMillis() + wait);
                }
            }
            if (err != null) JustQuests.LOG.debug("JustQuests Discord pack: {} failed: {}", r.uri(), err.toString());
            JsonObject result = json;
            s.execute(() -> answer.accept(status, result));
        });
    }

    private static Component error(int status, JsonObject json) {
        if (status == 429) return Msg.tr("justquests.discord.too_many");
        if (status == 503 || status == 504 || status == 0) return Msg.tr("justquests.discord.offline");
        String code = str(json, "error");
        return Msg.tr("justquests.discord.failed", status + (code.isEmpty() ? "" : " " + code));
    }

    // ---- files

    private static String str(JsonObject o, String key) {
        return o != null && o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : "";
    }

    private static List<String> strings(JsonArray a) {
        List<String> out = new ArrayList<>();
        if (a != null) for (JsonElement e : a) if (e.isJsonPrimitive()) out.add(e.getAsString());
        return out;
    }

    private static String sha(String text) {
        try {
            return hex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            return Integer.toHexString(text.hashCode());
        }
    }

    private static JsonObject read(Path file) {
        try {
            if (file != null && Files.exists(file)) {
                JsonElement j = new JsonParser().parse(Files.readString(file));
                if (j.isJsonObject()) return j.getAsJsonObject();
            }
        } catch (Exception e) {
            com.erikedits.justquests.storage.SafeFiles.keepBroken(file, e.getMessage());
        }
        return new JsonObject();
    }

    private static void save(Path file, JsonObject json) {
        try {
            Files.createDirectories(file.getParent());
            JsonObject out = com.erikedits.justquests.compat.Gson8.copy(json);
            out.addProperty("_help", file.equals(linksFile)
                ? "JustQuests: links of players to the Discord of this pack (their badges of the pack become roles there). "
                    + "A player removes their own with /quest discord unlink. Keep this file private: it holds each link's token."
                : file.equals(cacheFile)
                ? "JustQuests: the pack's name, its Discord and the badges made in the bot's panel, from the last start."
                : "JustQuests: what the pack's Discord said about the pack's badges (asked again when they change).");
            com.erikedits.justquests.storage.SafeFiles.write(file, GSON.toJson(out));
        } catch (Exception e) {
            JustQuests.LOG.error("Could not write {}", file, e);
        }
    }
    /** Lower-case hex of the bytes (Java 16 has no HexFormat). */
    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
        return sb.toString();
    }
}
