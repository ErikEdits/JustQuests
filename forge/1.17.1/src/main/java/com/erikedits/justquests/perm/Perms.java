package com.erikedits.justquests.perm;

import com.erikedits.justquests.JustQuests;
import com.erikedits.justquests.data.Quest;
import com.erikedits.justquests.data.QuestManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.fmllegacy.server.ServerLifecycleHooks;
import net.minecraftforge.server.permission.PermissionAPI;
import net.minecraftforge.server.permission.DefaultPermissionLevel;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Permission nodes for LuckPerms and other permission mods. Player commands have
 * justquests.command.<name> (everyone by default), operator commands justquests.admin.<name>
 * (operators, level 2, by default), and a quest can name its own node in "permission" (operators by
 * default). Without a permission mod the defaults apply.
 * The nodes are registered with Forge's old PermissionAPI, which LuckPerms answers.
 */
public final class Perms {
    /** Subcommands everyone may use unless a permission mod says otherwise. */
    public static final List<String> PLAYER = List.of("list", "categories", "stats", "leaderboard", "progress",
        "accept", "abandon", "claim", "submit", "team", "discord", "autoaccept");
    /** Subcommands for operators (level 2) unless a permission mod says otherwise. */
    public static final List<String> ADMIN = List.of("reload", "check", "reroll", "mainquests", "difficulty", "generator",
        "test", "admin", "discord", "fields");

    private Perms() {}

    /** requires() of a player subcommand: justquests.command.<name>. */
    public static Predicate<CommandSourceStack> command(String name) {
        return src -> check(src, "justquests.command." + name, false);
    }

    /** requires() of an operator subcommand: justquests.admin.<name>. */
    public static Predicate<CommandSourceStack> admin(String name) {
        return src -> check(src, "justquests.admin." + name, true);
    }

    /** Whether the player may see and take the quest; quests without a permission are open to everyone. */
    public static boolean quest(ServerPlayer player, Quest quest) {
        return quest.permission().isEmpty() || check(player, quest.permission().get(), true);
    }

    /** The console and command blocks keep their own level; players ask the permission mod. */
    public static boolean check(CommandSourceStack src, String node, boolean opOnly) {
        if (src.getEntity() instanceof ServerPlayer player) return check(player, node, opOnly);
        return !opOnly || op(src);
    }

    private static boolean op(CommandSourceStack src) {
        return src.hasPermission(2);
    }

    public static boolean op(ServerPlayer player) {
        return player.hasPermissions(2);
    }

    /** The nodes told to the permission handler (Forge's old PermissionAPI, which LuckPerms answers). */
    private static final Set<String> NODES = new HashSet<>();

    private static void register(String name, boolean opOnly) {
        if (NODES.add(name)) {
            PermissionAPI.registerNode(name, opOnly ? DefaultPermissionLevel.OP : DefaultPermissionLevel.ALL, "JustQuests");
        }
    }

    /** The command nodes and the quest permissions known now, the first time a permission is asked. */
    private static void registerKnown() {
        if (!NODES.isEmpty()) return;
        PLAYER.forEach(n -> register("justquests.command." + n, false));
        ADMIN.forEach(n -> register("justquests.admin." + n, true));
        QuestManager.INSTANCE.getQuests().values().forEach(q -> q.permission().ifPresent(p -> register(p, true)));
        customQuestPermissions().forEach(p -> register(p, true));
    }

    /** "permission" values in <world>/justquests/custom-quests.json, read before the custom quests load. */
    private static Set<String> customQuestPermissions() {
        Set<String> out = new TreeSet<>();
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return out;
        Path file = server.getWorldPath(LevelResource.ROOT).resolve("justquests").resolve("custom-quests.json");
        try {
            if (Files.exists(file)) {
                Matcher m = Pattern.compile("\"permission\"\\s*:\\s*\"([^\"]+)\"").matcher(Files.readString(file));
                while (m.find()) out.add(m.group(1));
            }
        } catch (Exception e) {
            JustQuests.LOG.warn("Could not read quest permissions from {}", file, e);
        }
        return out;
    }

    /** The active permission handler (LuckPerms, or Forge's default) decides; a node is registered when first asked. */
    public static boolean check(ServerPlayer player, String node, boolean opOnly) {
        try {
            registerKnown();
            register(node, opOnly);
            return PermissionAPI.hasPermission(player, node);
        } catch (RuntimeException e) {
            return !opOnly || op(player);
        }
    }
}
