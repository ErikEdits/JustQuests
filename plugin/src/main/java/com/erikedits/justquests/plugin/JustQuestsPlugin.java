package com.erikedits.justquests.plugin;

import com.erikedits.justquests.plugin.book.QuestBook;
import com.erikedits.justquests.plugin.book.QuestNpc;
import com.erikedits.justquests.plugin.command.QuestCommand;
import com.erikedits.justquests.plugin.compat.Compat;
import com.erikedits.justquests.plugin.data.PlayerData;
import com.erikedits.justquests.plugin.data.PlayerStore;
import com.erikedits.justquests.plugin.gen.PluginGenerator;
import com.erikedits.justquests.plugin.gui.Menu;
import com.erikedits.justquests.plugin.gui.MenuListener;
import com.erikedits.justquests.plugin.hook.Placeholders;
import com.erikedits.justquests.plugin.progress.GeneratedQuests;
import com.erikedits.justquests.plugin.progress.ProgressService;
import com.erikedits.justquests.plugin.progress.QuestListener;
import com.erikedits.justquests.plugin.quest.Quest;
import com.erikedits.justquests.plugin.quest.QuestRegistry;
import com.erikedits.justquests.plugin.team.Teams;
import com.erikedits.justquests.plugin.text.Items;
import com.erikedits.justquests.plugin.text.Lang;
import com.erikedits.justquests.plugin.text.Text;
import com.erikedits.justquests.plugin.track.Tracker;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * JustQuests as a server plugin: the mod's quests, quest book and rewards for Spigot, Paper and
 * Purpur, played with a plain vanilla client. The quest book is a chest menu, the quest HUD a boss bar.
 */
public final class JustQuestsPlugin extends JavaPlugin implements Listener {
    private final Settings settings = new Settings();
    private QuestRegistry quests;
    private PlayerStore store;
    private Teams teams;
    private ProgressService progress;
    private QuestListener listener;
    private Tracker tracker;
    private QuestBook book;
    private QuestNpc npc;
    private Community community;
    private GeneratedQuests generated = GeneratedQuests.NONE;
    private PluginGenerator generator;
    private com.erikedits.justquests.plugin.badge.PluginBadges badges;
    private com.erikedits.justquests.plugin.badge.PluginDiscord discord;
    private final Set<UUID> hideCompleted = new HashSet<>();

    @Override
    public void onEnable() {
        // the right jar for this kind of server (0.6.1): a jar that cannot run here stops with a clear message
        if (!Platform.check(getLogger(), Compat.FIRST)) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        String version = Bukkit.getBukkitVersion();
        if (!Items.atLeast(version, Compat.FIRST) || Items.atLeast(version, Compat.BEYOND)) {
            getLogger().warning("This JustQuests jar is made for Minecraft " + Compat.RANGE + ", but the server runs "
                + version + ". Please use the JustQuests plugin jar for your version.");
        }
        saveDefaultConfig();
        settings.read(getConfig());
        Lang.load();
        Items.init(getLogger());
        Path data = getDataFolder().toPath();
        Path modWorld = Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0).getWorldFolder().toPath().resolve("justquests");

        writeCustomQuests(data, modWorld);
        // 0.6.4: the fields a quest file doesn't have yet, written in as null once after an update
        com.erikedits.justquests.plugin.quest.PluginQuestFields.start(getLogger(), data, getConfig(), getDescription().getVersion());
        quests = new QuestRegistry(getLogger(), getFile(), data, () -> settings.mainQuests);
        quests.loadAll();
        store = new PlayerStore(data.resolve("players"), getLogger());
        store.load(modWorld == null ? null : modWorld.resolve("progress.json"));
        teams = new Teams(this, data);
        teams.load(modWorld);

        progress = new ProgressService(this);
        listener = new QuestListener(this);
        tracker = new Tracker(this);
        book = new QuestBook(this);
        npc = new QuestNpc(this);
        community = new Community(this, data.resolve("seen-players.json"));
        generator = new PluginGenerator(this, data.resolve("generator"));
        generated = generator;
        generator.start(modWorld);
        // badges and the JustQuests Discord (0.6.0)
        badges = new com.erikedits.justquests.plugin.badge.PluginBadges(this);
        badges.load();
        discord = new com.erikedits.justquests.plugin.badge.PluginDiscord(this);
        registerPermissions();

        PluginManager pm = getServer().getPluginManager();
        // every event under the plugin's one lock (0.6.1: Folia runs regions at the same time)
        Tasks.register(this, listener);
        Tasks.register(this, new MenuListener());
        Tasks.register(this, book);
        Tasks.register(this, npc);
        Tasks.register(this, generator.fireworks());
        Tasks.register(this, this);
        Tasks.register(this, badges);
        if (pm.isPluginEnabled("PlaceholderAPI")) {
            Placeholders.hook(this);
            getLogger().info("PlaceholderAPI found: the %justquests_...% placeholders are ready");
        }
        PluginCommand cmd = getCommand("quest");
        if (cmd != null) {
            QuestCommand executor = new QuestCommand(this);
            cmd.setExecutor(executor);
            cmd.setTabCompleter(executor);
        }

        // once a second each player's goals (on Folia in the region the player stands in)
        Tasks.timer(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) Tasks.on(this, p, () -> listener.tick(p));
        }, 20L, 20L);
        Tasks.timer(this, () -> {
            if (quests.checkCustom()) {
                getLogger().info("Custom quests changed: " + quests.all().size() + " quest(s) now");
                // the badges of custom-quests.json too; new ones of a pack go to the Discord owner (0.6.0)
                badges.readCustom();
                discord.requestBadges();
                tracker.updateAll();
            }
        }, 100L, 100L);
        Tasks.timer(this, () -> {
            store.saveDirty();
            teams.saveDirty();
        }, 1200L, 1200L);
        Tasks.timer(this, generator::tick, 1200L, 1200L);
        Tasks.timer(this, discord::tick, 20L, 20L);
        discord.start();
        for (Player p : Bukkit.getOnlinePlayers()) badges.applyName(p);   // after /reload
        for (Player p : Bukkit.getOnlinePlayers()) tracker.update(p);   // after /reload
    }

    @Override
    public void onDisable() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Menu) p.closeInventory();
        }
        if (tracker != null) tracker.clear();
        if (generator != null) generator.stop();
        if (store != null) store.saveDirty();
        if (teams != null) teams.saveDirty();
    }

    /** custom-quests.json: the mod's file from a world played with the mod, else the template. */
    private void writeCustomQuests(Path data, Path modWorld) {
        try {
            Files.createDirectories(data.resolve("quests"));
            Path file = data.resolve("custom-quests.json");
            if (Files.exists(file)) return;
            Path fromMod = modWorld == null ? null : modWorld.resolve("custom-quests.json");
            if (fromMod != null && Files.exists(fromMod)) {
                Files.copy(fromMod, file);
                getLogger().info("Took over the custom quests of the mod's " + fromMod);
                return;
            }
            try (InputStream in = getResource("custom-quests.json")) {
                if (in != null) Files.copy(in, file);
            }
        } catch (Exception e) {
            getLogger().warning("Could not write custom-quests.json: " + e.getMessage());
        }
    }

    /** Registers the command and quest nodes, so permission plugins list them. */
    private void registerPermissions() {
        PluginManager pm = getServer().getPluginManager();
        for (String sub : QuestCommand.PLAYER) add(pm, "justquests.command." + sub, PermissionDefault.TRUE);
        for (String sub : QuestCommand.ADMIN) add(pm, "justquests.admin." + sub, PermissionDefault.OP);
        // /quest discord setup (0.6.2)
        add(pm, "justquests.admin.discord", PermissionDefault.OP);
        for (String node : quests.permissions()) add(pm, node, PermissionDefault.OP);
    }

    private static void add(PluginManager pm, String node, PermissionDefault def) {
        if (pm.getPermission(node) == null) pm.addPermission(new Permission(node, def));
    }

    /** /quest reload: config.yml and the custom quests again. */
    /** /quest fields (0.6.4): the missing quest fields into the quest files now, then the custom quests again. */
    public com.erikedits.justquests.plugin.quest.QuestFields.Result questFields() {
        com.erikedits.justquests.plugin.quest.QuestFields.Result r = com.erikedits.justquests.plugin.quest.PluginQuestFields.runNow(
            getLogger(), getDataFolder().toPath(), getConfig(), getDescription().getVersion());
        quests.reloadCustom();
        return r;
    }

    public int reload() {
        reloadConfig();
        settings.read(getConfig());
        quests.reloadCustom();
        badges.load();
        discord.requestBadges();
        for (Player p : Bukkit.getOnlinePlayers()) badges.applyName(p);
        generator.reloadConfig();
        registerPermissions();
        tracker.updateAll();
        return quests.all().size();
    }

    public void setMainQuests(boolean on) {
        settings.mainQuests = on;
        getConfig().set("mainQuests", on);
        saveConfig();
        tracker.updateAll();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        community.onJoin(e.getPlayer());
        generator.onJoin(e.getPlayer());
        progress.firstJoin(e.getPlayer());   // auto-accept on a first join (#23)
        badges.check(e.getPlayer());   // badges for what was done before 0.6.0
        badges.applyName(e.getPlayer());
        discord.joined(e.getPlayer());
        tracker.update(e.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        tracker.remove(e.getPlayer());
        hideCompleted.remove(id);
        store.save(id);
    }

    // --- shared helpers -------------------------------------------------------------------------

    /**
     * The permission check: a permission plugin decides when it knows the node; otherwise players
     * may use player commands and operators the rest. The console may do everything.
     */
    public boolean allowed(CommandSender sender, String node, boolean opOnly) {
        if (!(sender instanceof Player p)) return true;
        if (p.isPermissionSet(node) || getServer().getPluginManager().getPermission(node) != null) return p.hasPermission(node);
        return !opOnly || p.isOp();
    }

    /** Whether the player may see and take the quest; quests without a permission are open to all. */
    public boolean canSee(Player player, Quest quest) {
        return generated.visible(quest.id(), player.getUniqueId())
            && (quest.permission() == null || allowed(player, quest.permission(), true));
    }

    public Collection<Quest> visibleQuests(Player player) {
        List<Quest> out = new ArrayList<>();
        for (Quest q : quests.all().values()) {
            if (canSee(player, q)) out.add(q);
        }
        return out;
    }

    /** A category's name: translated for the bundled ones, the id itself for pack-defined ones. */
    public String categoryName(String lang, String category) {
        String named = com.erikedits.justquests.plugin.quest.Categories.name(category, lang);   // 0.7.2: the name a pack gives it
        if (named != null) return named;
        String key = "justquests.category." + category.toLowerCase(Locale.ROOT);
        if (Lang.has(key)) return Text.legacy(lang, key);
        // a pack's own category (also a datapack folder): "mob_drops" -> "Mob drops", as in the mod
        String s = category.replace('_', ' ');
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** {rank, players} by completed quests, or null without any. */
    public int[] rank(UUID player) {
        PlayerData mine = store.peek(player);
        int count = 0, better = 0;
        for (Map.Entry<UUID, PlayerData> e : store.all().entrySet()) {
            if (e.getValue().completed.isEmpty()) continue;
            count++;
            if (mine != null && e.getValue().completed.size() > mine.completed.size()) better++;
        }
        if (mine == null || mine.completed.isEmpty()) return null;
        return new int[]{better + 1, count};
    }

    /**
     * What the player's quest book shows: their own quests plus their team's (team quests active
     * for the team, and the ones it completed). For reading only; changes go to the store or the
     * team. Null when the player has nothing yet.
     */
    public PlayerData view(UUID player) {
        PlayerData own = store.peek(player);
        PlayerData team = teams.peek(teams.of(player));
        if (team == null || (team.active.isEmpty() && team.completed.isEmpty())) return own;
        PlayerData v = new PlayerData();
        if (own != null) {
            v.active.putAll(own.active);
            v.pendingClaim.putAll(own.pendingClaim);
            v.completed.putAll(own.completed);
            v.pinned = own.pinned;
            v.bossbar = own.bossbar;
        }
        team.active.forEach(v.active::putIfAbsent);
        team.completed.forEach((id, at) -> v.completed.merge(id, at, Math::max));
        return v;
    }

    public boolean hidesCompleted(UUID player) {
        return hideCompleted.contains(player);
    }

    public void setHidesCompleted(UUID player, boolean hide) {
        if (hide) hideCompleted.add(player);
        else hideCompleted.remove(player);
    }

    public List<String> selfTest() { return SelfTest.run(this); }

    public Settings settings() { return settings; }

    public com.erikedits.justquests.plugin.badge.PluginBadges badges() { return badges; }

    public com.erikedits.justquests.plugin.badge.PluginDiscord discord() { return discord; }

    /** The plugin's own jar (the bundled quests and badges are read from it). */
    public java.io.File jarFile() { return getFile(); }

    public QuestRegistry quests() { return quests; }

    public PlayerStore store() { return store; }

    public Teams teams() { return teams; }

    public ProgressService progress() { return progress; }

    public Tracker tracker() { return tracker; }

    public QuestBook book() { return book; }

    public QuestNpc npc() { return npc; }

    public GeneratedQuests generated() { return generated; }

    public PluginGenerator generator() { return generator; }

    /** /quest difficulty: saved in config.yml, used from the next board, weekly set and personal day. */
    public void setDifficulty(String value) {
        settings.difficulty = value;
        getConfig().set("generator.difficulty", value);
        saveConfig();
        generator.reloadConfig();
    }
}
