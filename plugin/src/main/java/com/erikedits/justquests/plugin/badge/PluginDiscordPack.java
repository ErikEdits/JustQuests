package com.erikedits.justquests.plugin.badge;

import com.erikedits.justquests.plugin.JustQuestsPlugin;
import com.erikedits.justquests.plugin.data.PlayerData;
import com.erikedits.justquests.plugin.text.Lang;
import com.erikedits.justquests.plugin.text.Text;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.md_5.bungee.api.chat.BaseComponent;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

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
import java.util.HexFormat;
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
 * Badges as roles on the server's own Discord (0.6.2), as in the mod (DiscordPack): the server connects to
 * the JustQuests bot on its Discord with a token from the bot's panel (plugins/JustQuests/discord-pack.json
 * or /quest discord setup &lt;token&gt;), its players link with a code of that Discord (P-XXXXXX) and the
 * server's badges become roles there. A player can be linked to the JustQuests Discord as well.
 * <p>The server's namespaces bind the token: those of its datapack quests and badges, else those of
 * custom-quests.json and the quests folder, else "justquests".
 */
public final class PluginDiscordPack {
    public static final String DEFAULT_API = "https://justquests.erikbestemc-da62f9.workers.dev/api/v1/pack";
    private static final Pattern CODE = Pattern.compile("(?i)^P-[A-Z2-9]{6}$");
    private static final Pattern TOKEN = Pattern.compile("^jqp_[A-Za-z0-9_-]{20,600}$");
    private static final Pattern NAME = Pattern.compile("^[A-Za-z0-9_.]{1,16}$");
    private static final Pattern LINKISH = Pattern.compile("(?i)(https?:|www\\.|discord\\.gg|discord(app)?\\.com/invite|\\.(gg|com|net|org|io|de|xyz)\\b)");
    private static final Pattern COLOR = Pattern.compile("^#[0-9a-fA-F]{6}$");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int MAX_BODY = 16 * 1024, HELLO_BUDGET = 14_000, PER_MINUTE = 20;
    private static final long RESEND = 24L * 3600_000L;

    private enum State { OFF, CONNECTING, ACTIVE, BLOCKED }

    private final JustQuestsPlugin plugin;
    private final JsonObject info;
    private final Path configFile, linksFile, requestsFile, cacheFile;
    private String token = "", api = DEFAULT_API;
    private State state = State.OFF;
    private String refused = "", packName = "", guildName = "", privacy = "";
    private List<String> namespaces = List.of();
    private String sentFingerprint = "";
    private long helloAt, reloadedAt;
    private int helloFailures;
    private Consumer<BaseComponent> setupReply;
    private JsonObject links, requests;
    private final Map<UUID, Long> due = new LinkedHashMap<>();
    private final Map<UUID, Integer> failures = new HashMap<>();
    private final Set<UUID> toldCheats = new HashSet<>();
    private long pauseUntil, minuteStart;
    private int sentThisMinute;

    PluginDiscordPack(JustQuestsPlugin plugin, JsonObject serverInfo) {
        this.plugin = plugin;
        info = serverInfo.deepCopy();
        info.addProperty("kind", "plugin");
        Path dir = plugin.getDataFolder().toPath();
        configFile = dir.resolve("discord-pack.json");
        linksFile = dir.resolve("discord-pack-links.json");
        requestsFile = dir.resolve("discord-pack-requests.json");
        cacheFile = dir.resolve("discord-pack-cache.json");
        links = read(linksFile);
        requests = read(requestsFile);
    }

    /** After the start: the token, the panel's badges from last time, and the hello to the bot. */
    void start() {
        readConfig();
        JsonObject cache = read(cacheFile);
        if (configured() && cache.has("badges") && cache.get("badges").isJsonArray()) {
            setPanelBadges(cache.getAsJsonArray("badges"));
            packName = str(cache, "pack_name");
            guildName = str(cache, "guild_name");
        }
        if (configured()) connect();
    }

    private void readConfig() {
        JsonObject c = read(configFile);
        token = str(c, "token").trim();
        String a = str(c, "api").trim();
        api = a.isEmpty() ? DEFAULT_API : (a.endsWith("/") ? a.substring(0, a.length() - 1) : a);
        boolean on = !c.has("enabled") || !c.get("enabled").isJsonPrimitive() || c.get("enabled").getAsBoolean();
        state = on && TOKEN.matcher(token).matches() ? State.CONNECTING : State.OFF;
        if (on && !token.isEmpty() && state == State.OFF) {
            plugin.getLogger().warning("JustQuests Discord pack: " + configFile + " holds no valid pack token (jqp_...)");
        }
    }

    boolean configured() {
        return state != State.OFF;
    }

    private void connect() {
        state = State.CONNECTING;
        helloAt = System.currentTimeMillis();
        helloFailures = 0;
    }

    /** Quests or badges were (re)loaded. */
    void reloaded() {
        if (configured()) reloadedAt = System.currentTimeMillis();
    }

    /** Once a second (main thread / global region). */
    void tick() {
        if (!configured()) return;
        long now = System.currentTimeMillis();
        if (reloadedAt > 0 && now - reloadedAt > 3000) {
            reloadedAt = 0;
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

    void joined(Player player) {
        JsonObject l = link(player.getUniqueId());
        if (l == null || !configured()) return;
        long synced = l.has("synced") ? l.get("synced").getAsLong() : 0;
        if (System.currentTimeMillis() - synced > RESEND) schedule(player.getUniqueId(), 10_000);
    }

    void badgesChanged(Player player) {
        if (link(player.getUniqueId()) != null && configured()) schedule(player.getUniqueId(), 5_000);
    }

    private void schedule(UUID id, long in) {
        due.merge(id, System.currentTimeMillis() + in, Math::min);
    }

    // ---- the start

    private void hello() {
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
                JsonArray panel = json.has("badges") && json.get("badges").isJsonArray() ? json.getAsJsonArray("badges") : new JsonArray();
                setPanelBadges(panel);
                JsonObject cache = new JsonObject();
                cache.addProperty("pack_name", packName);
                cache.addProperty("guild_name", guildName);
                cache.add("badges", panel);
                save(cacheFile, cache);
                plugin.getLogger().info("JustQuests Discord pack: connected, '" + packName + "' on the Discord '" + guildName
                    + "' (namespaces " + String.join(", ", namespaces) + ")");
                answerSetup(lang -> Text.tr(lang, "justquests.discord.pack.connected", packName, guildName));
                health();
                requestBadges();
                for (Player p : Bukkit.getOnlinePlayers()) joined(p);
            } else if (status == 403 || status == 400 || status == 401) {
                blocked(json);
                answerSetup(lang -> Text.tr(lang, "justquests.discord.pack.refused", refused));
            } else {
                helloFailures++;
                long wait = status == 429 ? Math.max(60_000L, pauseUntil - System.currentTimeMillis())
                    : Math.min(30L * 60_000L, 30_000L << Math.min(6, helloFailures - 1));
                helloAt = System.currentTimeMillis() + wait;
                if (helloFailures == 1) {
                    plugin.getLogger().warning("JustQuests Discord pack: the bot can't be reached (" + status + "), trying again");
                    answerSetup(lang -> Text.tr(lang, "justquests.discord.offline"));
                }
            }
        });
    }

    private void answerSetup(java.util.function.Function<String, BaseComponent> message) {
        Consumer<BaseComponent> r = setupReply;
        setupReply = null;
        if (r != null) r.accept(message.apply(setupLang));
    }

    private String setupLang = Lang.DEFAULT;

    /** What binds the token to this server: its namespaces, plus its quest and badge ids as far as they fit. */
    JsonObject fingerprint() {
        Set<String> ns = new TreeSet<>();
        List<String> quests = new ArrayList<>(), badges = new ArrayList<>();
        for (String id : plugin.quests().datapackIds()) {
            ns.add(namespace(id));
            quests.add(id);
        }
        for (String id : plugin.badges().datapackIds()) {
            ns.add(namespace(id));
            badges.add(id);
        }
        ns.remove("minecraft");
        if (ns.isEmpty()) {
            for (String id : plugin.quests().customIds()) ns.add(namespace(id));
            for (String id : plugin.badges().customIds()) ns.add(namespace(id));
            ns.remove("minecraft");
        }
        if (ns.isEmpty()) ns.add("justquests");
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

    private static String namespace(String id) {
        int c = id.indexOf(':');
        return c > 0 ? id.substring(0, c) : "minecraft";
    }

    private void setPanelBadges(JsonArray list) {
        Map<String, PluginBadges.Badge> out = new HashMap<>();
        for (JsonElement e : list) {
            if (!e.isJsonObject()) continue;
            JsonObject o = e.getAsJsonObject();
            String id = str(o, "id").toLowerCase(java.util.Locale.ROOT);
            if (!id.contains(":") || str(o, "name").isEmpty()) continue;
            JsonObject b = new JsonObject();
            b.addProperty("name", str(o, "name"));
            b.addProperty("description", str(o, "description"));
            if (COLOR.matcher(str(o, "color")).matches()) b.addProperty("color", str(o, "color"));
            try {
                out.put(id, PluginBadges.Badge.parse(id, b));
            } catch (Exception ex) {
                plugin.getLogger().warning("JustQuests Discord pack: badge " + id + " of the panel invalid: " + ex.getMessage());
            }
        }
        plugin.badges().setPanel(out);
    }

    // ---- commands

    static boolean handles(String code) {
        return code != null && CODE.matcher(code.trim()).matches();
    }

    void link(Player player, String code) {
        String lang = Lang.of(player);
        if (!configured()) {
            say(player, Text.tr(lang, "justquests.discord.pack.none"));
            return;
        }
        if (state == State.BLOCKED) {
            say(player, Text.tr(lang, "justquests.discord.pack.blocked", refused));
            return;
        }
        String name = player.getName();
        if (!NAME.matcher(name).matches()) {
            say(player, Text.tr(lang, "justquests.discord.failed", "name"));
            return;
        }
        String privacyUrl = privacy.isEmpty() ? api.replaceAll("/api/v1/pack$", "") + "/privacy" : privacy;
        say(player, Text.tr(lang, "justquests.discord.pack.sending", guild(), url(privacyUrl)));
        UUID id = player.getUniqueId();
        JsonObject body = new JsonObject();
        body.addProperty("code", code.trim().toUpperCase(java.util.Locale.ROOT));
        body.addProperty("minecraft_uuid", id.toString());
        body.addProperty("minecraft_name", name);
        body.add("server", info);
        post("/link/confirm", body, (status, json) -> {
            Player p = Bukkit.getPlayer(id);
            String pl = p == null ? Lang.DEFAULT : Lang.of(p);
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
                tell(p, Text.tr(pl, "justquests.discord.pack.linked", str(l, "user"), guild()));
                schedule(id, 0);
            } else if (status == 404) {
                tell(p, Text.tr(pl, "justquests.discord.pack.code_invalid", "/justquests link", guild()));
            } else if (status == 403) {
                blocked(json);
                tell(p, Text.tr(pl, "justquests.discord.pack.blocked", refused));
            } else {
                tell(p, error(pl, status, json));
            }
        });
    }

    /** false if the player has no link to the server's Discord. */
    boolean unlink(Player player) {
        JsonObject l = link(player.getUniqueId());
        if (l == null) return false;
        String where = str(l, "guild").isEmpty() ? guild() : str(l, "guild");
        links.remove(player.getUniqueId().toString());
        save(linksFile, links);
        due.remove(player.getUniqueId());
        say(player, Text.tr(Lang.of(player), "justquests.discord.pack.unlinked", where));
        if (!configured()) return true;
        JsonObject body = new JsonObject();
        body.addProperty("minecraft_uuid", player.getUniqueId().toString());
        body.addProperty("sync_token", str(l, "token"));
        UUID id = player.getUniqueId();
        post("/unlink", body, (status, json) -> {
            Player p = Bukkit.getPlayer(id);
            if (status != 200 && status != 401 && p != null) tell(p, Text.tr(Lang.of(p), "justquests.discord.pack.unlink_failed", where, "/justquests unlink"));
        });
        return true;
    }

    /** The player's link to the server's Discord; null without a pack token. */
    BaseComponent status(Player player) {
        if (!configured()) return null;
        String lang = Lang.of(player);
        if (state == State.BLOCKED) return Text.tr(lang, "justquests.discord.pack.blocked", refused);
        JsonObject l = link(player.getUniqueId());
        if (l == null) return Text.tr(lang, "justquests.discord.pack.not_linked", guild(), "/justquests link");
        return Text.tr(lang, "justquests.discord.pack.status", guild(), str(l, "user"), "/quest discord unlink");
    }

    /** /quest discord setup &lt;token|off&gt; (operators, console). */
    void setup(CommandSender sender, String value, Consumer<BaseComponent> reply) {
        String lang = Lang.of(sender);
        String v = value.trim();
        JsonObject c = read(configFile);
        if (v.equalsIgnoreCase("off")) {
            c.addProperty("enabled", false);
            writeConfig(c);
            state = State.OFF;
            due.clear();
            plugin.badges().setPanel(Map.of());
            reply.accept(Text.tr(lang, "justquests.discord.pack.setup_off", "/quest discord setup <token>"));
            return;
        }
        if (!TOKEN.matcher(v).matches()) {
            reply.accept(Text.tr(lang, "justquests.discord.pack.setup_invalid", url(api.replaceAll("/api/v1/pack$", "") + "/panel")));
            return;
        }
        c.addProperty("token", v);
        c.addProperty("enabled", true);
        writeConfig(c);
        readConfig();
        reply.accept(Text.tr(lang, "justquests.discord.pack.setup_saved", "plugins/JustQuests/discord-pack.json"));
        setupReply = reply;
        setupLang = lang;
        sentFingerprint = "";
        connect();
    }

    private void writeConfig(JsonObject c) {
        c.remove("_help");
        JsonObject out = new JsonObject();
        out.addProperty("_help", "JustQuests: the token that connects this server to the JustQuests bot on its own Discord "
            + "(its badges become roles there). Get it in the bot's panel. \"enabled\": false turns the connection off.");
        c.entrySet().forEach(e -> out.add(e.getKey(), e.getValue()));
        try {
            Files.createDirectories(configFile.getParent());
            com.erikedits.justquests.plugin.data.SafeFiles.write(configFile, GSON.toJson(out));
        } catch (Exception e) {
            plugin.getLogger().warning("Could not write " + configFile + ": " + e.getMessage());
        }
    }

    Map<String, String> requestStatus() {
        Map<String, String> out = new LinkedHashMap<>();
        if (!configured()) return out;
        out.put("Discord pack", switch (state) {
            case ACTIVE -> "connected: " + packName + " on " + guildName;
            case BLOCKED -> "refused: " + refused;
            default -> "connecting";
        });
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

    private String guild() {
        return guildName.isEmpty() ? (packName.isEmpty() ? "?" : packName) : guildName;
    }

    private JsonObject link(UUID player) {
        JsonElement l = links.get(player.toString());
        return l != null && l.isJsonObject() && l.getAsJsonObject().has("token") ? l.getAsJsonObject() : null;
    }

    private static BaseComponent url(String url) {
        return Text.link(Text.lit("§9§n" + url), url, Text.lit(url));
    }

    private static void say(Player p, BaseComponent c) {
        com.erikedits.justquests.plugin.text.Chat.send(p, c);
    }

    private static void tell(Player p, BaseComponent c) {
        if (p != null) say(p, c);
    }

    private void blocked(JsonObject json) {
        state = State.BLOCKED;
        refused = str(json, "message").isEmpty() ? str(json, "error") : str(json, "message");
        plugin.getLogger().warning("JustQuests Discord pack: the bot refused this server (" + str(json, "error") + "): " + refused);
    }

    // ---- badges to the bot

    private static boolean cheats(Player player) {
        return player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR;
    }

    private void sendBadges(UUID id) {
        JsonObject l = link(id);
        if (l == null) return;
        PlayerData data = plugin.store().peek(id);
        Player online = Bukkit.getPlayer(id);
        JsonArray list = new JsonArray();
        int done = 0;
        if (data != null) {
            for (String b : data.badges.keySet()) {
                if (namespaces.contains(namespace(b)) && list.size() < 500) list.add(b);
            }
            done = data.completed.size();
        }
        JsonObject stats = new JsonObject();
        stats.addProperty("quests_done", done);
        stats.addProperty("streak", plugin.generator() == null ? 0 : plugin.generator().streak(id));
        JsonObject body = new JsonObject();
        body.addProperty("minecraft_uuid", id.toString());
        body.addProperty("sync_token", str(l, "token"));
        body.add("badges", list);
        body.add("stats", stats);
        body.addProperty("cheats", online != null && cheats(online));
        post("/badges", body, (status, json) -> {
            Player p = Bukkit.getPlayer(id);
            String pl = p == null ? Lang.DEFAULT : Lang.of(p);
            if (status == 200) {
                failures.remove(id);
                l.addProperty("synced", System.currentTimeMillis());
                save(linksFile, links);
                if (json.has("roles_added") && json.get("roles_added").isJsonArray() && json.getAsJsonArray("roles_added").size() > 0) {
                    tell(p, Text.tr(pl, "justquests.discord.pack.roles", guild(), String.join(", ", strings(json.getAsJsonArray("roles_added")))));
                }
                if (json.has("not_in_guild") && json.get("not_in_guild").getAsBoolean()) {
                    tell(p, Text.tr(pl, "justquests.discord.pack.join", guild()));
                }
                if ("cheats".equals(str(json, "ignored")) && toldCheats.add(id)) {
                    tell(p, Text.tr(pl, "justquests.discord.pack.cheats", guild()));
                }
            } else if (status == 401) {
                links.remove(id.toString());
                save(linksFile, links);
                tell(p, Text.tr(pl, "justquests.discord.pack.token_gone", guild(), "/justquests link"));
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

    /** The server's own badges (not the panel's) go to the Discord's admins for approval, 20 per request. */
    private void requestBadges() {
        if (state != State.ACTIVE) return;
        Map<String, PluginBadges.Badge> panel = plugin.badges().panel();
        Set<String> bundled = plugin.badges().bundledIds();
        List<JsonObject> list = new ArrayList<>();
        for (PluginBadges.Badge b : plugin.badges().sorted()) {
            if (!namespaces.contains(namespace(b.id())) || panel.containsKey(b.id()) || bundled.contains(b.id())) continue;
            String name = b.name().getDefault().trim();
            if (name.isEmpty() || name.length() > 32 || name.contains("@") || LINKISH.matcher(name).find()) {
                plugin.getLogger().warning("JustQuests Discord pack: badge " + b.id() + " is not sent to the Discord: its name "
                    + "must be 1-32 characters without @ or links");
                continue;
            }
            JsonObject o = new JsonObject();
            o.addProperty("id", b.id());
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
                            plugin.getLogger().info("JustQuests Discord pack: the Discord declined badge " + str(o, "id")
                                + (str(o, "reason").isEmpty() ? "" : " (" + str(o, "reason") + ")"));
                        }
                    }
                } else if (status == 403) {
                    blocked(json);
                } else {
                    result.remove("hash");
                    plugin.getLogger().warning("JustQuests Discord pack: the badges could not be sent (" + status + " "
                        + str(json, "field") + " " + str(json, "message") + ")");
                }
                save(requestsFile, result);
            });
        }
    }

    private static String cut(String s) {
        return s.length() <= 200 ? s : s.substring(0, 199) + "…";
    }

    private void health() {
        get("/health", (status, json) -> {
            if (status == 200 && !str(json, "privacy").isEmpty()) privacy = str(json, "privacy");
        });
    }

    // ---- HTTP

    private interface Answer {
        void accept(int status, JsonObject json);
    }

    private void post(String path, JsonObject body, Answer answer) {
        byte[] bytes = GSON.toJson(body).getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_BODY) {
            plugin.getLogger().warning("JustQuests Discord pack: request to " + path + " too big (" + bytes.length + " bytes)");
            return;
        }
        send(HttpRequest.newBuilder(URI.create(api + path)).POST(HttpRequest.BodyPublishers.ofByteArray(bytes))
            .header("Content-Type", "application/json"), answer);
    }

    private void get(String path, Answer answer) {
        send(HttpRequest.newBuilder(URI.create(api + path)).GET(), answer);
    }

    private void send(HttpRequest.Builder request, Answer answer) {
        HttpRequest r;
        try {
            r = request.timeout(Duration.ofSeconds(30))
                .header("Authorization", "Pack " + token)
                .header("User-Agent", "JustQuests/" + str(info, "mod_version") + " (plugin " + str(info, "mc_version") + ")").build();
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("JustQuests Discord pack: bad api address in " + configFile + ": " + e.getMessage());
            return;
        }
        PluginDiscord.HTTP.sendAsync(r, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).whenComplete((resp, err) -> {
            int status = err != null ? 0 : resp.statusCode();
            JsonObject json = new JsonObject();
            if (resp != null) {
                try {
                    JsonElement j = JsonParser.parseString(resp.body());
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
            JsonObject result = json;
            if (plugin.isEnabled()) com.erikedits.justquests.plugin.Tasks.global(plugin, () -> answer.accept(status, result));
        });
    }

    private static BaseComponent error(String lang, int status, JsonObject json) {
        if (status == 429) return Text.tr(lang, "justquests.discord.too_many");
        if (status == 503 || status == 504 || status == 0) return Text.tr(lang, "justquests.discord.offline");
        String code = str(json, "error");
        return Text.tr(lang, "justquests.discord.failed", status + (code.isEmpty() ? "" : " " + code));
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
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            return Integer.toHexString(text.hashCode());
        }
    }

    private JsonObject read(Path file) {
        try {
            if (Files.exists(file)) {
                JsonElement j = JsonParser.parseString(Files.readString(file));
                if (j.isJsonObject()) return j.getAsJsonObject();
            }
        } catch (Exception e) {
            com.erikedits.justquests.plugin.data.SafeFiles.keepBroken(file, e.getMessage(), plugin.getLogger());
        }
        return new JsonObject();
    }

    private void save(Path file, JsonObject json) {
        try {
            Files.createDirectories(file.getParent());
            JsonObject out = json.deepCopy();
            out.addProperty("_help", file.equals(linksFile)
                ? "JustQuests: links of players to the Discord of this server (their badges become roles there). "
                    + "A player removes their own with /quest discord unlink. Keep this file private: it holds each link's token."
                : file.equals(cacheFile)
                ? "JustQuests: the server's pack name, its Discord and the badges made in the bot's panel, from the last start."
                : "JustQuests: what the server's Discord said about its badges (asked again when they change).");
            com.erikedits.justquests.plugin.data.SafeFiles.write(file, GSON.toJson(out));
        } catch (Exception e) {
            plugin.getLogger().warning("Could not write " + file + ": " + e.getMessage());
        }
    }
}
