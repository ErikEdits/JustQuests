package com.erikedits.justquests.client;

import com.erikedits.justquests.data.Quest;
import com.erikedits.justquests.data.objective.BlockMatcher;
import com.erikedits.justquests.data.objective.BreedAnimalObjective;
import com.erikedits.justquests.data.objective.CollectItemObjective;
import com.erikedits.justquests.data.objective.ConsumeItemObjective;
import com.erikedits.justquests.data.objective.CraftItemObjective;
import com.erikedits.justquests.data.objective.EnchantItemObjective;
import com.erikedits.justquests.data.objective.EntityMatcher;
import com.erikedits.justquests.data.objective.GainAdvancementObjective;
import com.erikedits.justquests.data.objective.HaveItemObjective;
import com.erikedits.justquests.data.objective.ItemMatcher;
import com.erikedits.justquests.data.objective.KillMobObjective;
import com.erikedits.justquests.data.objective.MineBlockObjective;
import com.erikedits.justquests.data.objective.PlaceBlockObjective;
import com.erikedits.justquests.data.objective.QuestObjective;
import com.erikedits.justquests.data.objective.ReachLevelObjective;
import com.erikedits.justquests.data.objective.ReachLocationObjective;
import com.erikedits.justquests.data.objective.SmeltItemObjective;
import com.erikedits.justquests.data.objective.TameAnimalObjective;
import com.erikedits.justquests.data.objective.UseItemObjective;
import com.erikedits.justquests.data.objective.VisitDimensionObjective;
import com.erikedits.justquests.network.ClientQuestData;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Block;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What the quest book and the HUD show for a quest: its item icon (the quest's "icon" field, else
 * picked from the first objective), short objective labels and the category icons.
 */
public final class QuestIcons {

    private static final Map<ResourceLocation, ItemStack> CACHE = new HashMap<>();
    private static int cacheVersion = -1;

    private QuestIcons() {}

    /** The item drawn for a quest; cached until the quest list changes. */
    public static ItemStack of(ResourceLocation id, Quest quest) {
        // an icon with properties needs the world: one worked out before it is not kept
        if (net.minecraft.client.Minecraft.getInstance().level == null) return compute(quest);
        int v = ClientQuestData.version();
        if (v != cacheVersion) {
            CACHE.clear();
            cacheVersion = v;
        }
        return CACHE.computeIfAbsent(id, k -> compute(quest));
    }

    private static ItemStack compute(Quest quest) {
        if (quest.icon().isPresent()) {
            ItemStack own = ItemIcons.parse(quest.icon().get());
            if (!own.isEmpty()) return own;
        }
        for (QuestObjective o : quest.objectives()) {
            Item item = fromObjective(o);
            if (item != null && item != Items.AIR) return ItemIcons.shown(item);
        }
        return new ItemStack(Items.BOOK);
    }

    private static Item fromObjective(QuestObjective o) {
        if (o instanceof CollectItemObjective c) return first(c.item());
        if (o instanceof HaveItemObjective h) return first(h.item());
        if (o instanceof CraftItemObjective c) return first(c.item());
        if (o instanceof SmeltItemObjective s) return first(s.item());
        if (o instanceof ConsumeItemObjective c) return first(c.item());
        if (o instanceof UseItemObjective u) return first(u.item());
        if (o instanceof EnchantItemObjective e) return e.item().map(QuestIcons::first).orElse(Items.ENCHANTED_BOOK);
        if (o instanceof com.erikedits.justquests.data.objective.AnvilItemObjective a) {
            return a.item().map(QuestIcons::first).orElse(a.with().map(QuestIcons::first).orElse(Items.ANVIL));
        }
        if (o instanceof com.erikedits.justquests.data.objective.GrindstoneItemObjective g) {
            return g.item().map(QuestIcons::first).orElse(Items.GRINDSTONE);
        }
        if (o instanceof MineBlockObjective m) return block(m.block());
        if (o instanceof PlaceBlockObjective p) return block(p.block());
        if (o instanceof KillMobObjective k) return egg(k.entity(), Items.IRON_SWORD);
        if (o instanceof TameAnimalObjective t) return egg(t.entity(), Items.LEAD);
        if (o instanceof BreedAnimalObjective b) return egg(b.entity(), Items.WHEAT);
        if (o instanceof ReachLevelObjective) return Items.EXPERIENCE_BOTTLE;
        if (o instanceof ReachLocationObjective) return Items.COMPASS;
        if (o instanceof VisitDimensionObjective v) {
            String dim = v.dimension().toString();
            return dim.equals("minecraft:the_nether") ? Items.NETHERRACK
                : dim.equals("minecraft:the_end") ? Items.END_STONE
                : dim.equals("minecraft:overworld") ? Items.GRASS_BLOCK : Items.ENDER_EYE;
        }
        if (o instanceof GainAdvancementObjective) return Items.KNOWLEDGE_BOOK;
        // 0.6.0
        if (o instanceof com.erikedits.justquests.data.objective.SubmitItemObjective s) return first(s.item());
        if (o instanceof com.erikedits.justquests.data.objective.FishItemObjective f) return f.item().map(QuestIcons::first).orElse(Items.FISHING_ROD);
        if (o instanceof com.erikedits.justquests.data.objective.TradeVillagerObjective t) return t.item().map(QuestIcons::first).orElse(Items.EMERALD);
        if (o instanceof com.erikedits.justquests.data.objective.BrewPotionObjective b) return b.item().map(QuestIcons::first).orElse(Items.BREWING_STAND);
        if (o instanceof com.erikedits.justquests.data.objective.StatObjective st) return statIcon(st.stat().getPath());
        if (o instanceof com.erikedits.justquests.data.objective.InteractEntityObjective i) {
            Item held = i.item().map(QuestIcons::first).orElse(null);
            return held != null ? held : egg(i.entity(), Items.LEAD);
        }
        if (o instanceof com.erikedits.justquests.data.objective.UseBlockObjective u) {
            Item b = block(u.block());
            return b != null ? b : u.item().map(QuestIcons::first).orElse(Items.STICK);
        }
        if (o instanceof com.erikedits.justquests.data.objective.FindStructureObjective) return Items.FILLED_MAP;
        if (o instanceof com.erikedits.justquests.data.objective.FindBiomeObjective) return Items.OAK_SAPLING;
        // Farmer's Delight (#22): its own items when it is installed
        if (o instanceof com.erikedits.justquests.data.objective.CutItemObjective c) {
            return c.item().map(QuestIcons::first).orElse(modItem("farmersdelight:cutting_board", Items.IRON_AXE));
        }
        if (o instanceof com.erikedits.justquests.data.objective.CookItemObjective c) {
            return c.item().map(QuestIcons::first).orElse(modItem("farmersdelight:cooking_pot", Items.BOWL));
        }
        if (o instanceof com.erikedits.justquests.data.objective.RichSoilObjective) return modItem("farmersdelight:rich_soil", Items.DIRT);
        return o.icon();
    }

    /** A picture for a statistic: boots for distances, a clock for times, a bed for sleeping. */
    private static Item statIcon(String stat) {
        if (stat.endsWith("_one_cm")) {
            if (stat.startsWith("swim") || stat.startsWith("walk_on_water") || stat.startsWith("walk_under_water")) return Items.WATER_BUCKET;
            if (stat.startsWith("fly") || stat.startsWith("aviate")) return Items.ELYTRA;
            if (stat.startsWith("boat")) return Items.OAK_BOAT;
            if (stat.startsWith("horse")) return Items.SADDLE;
            if (stat.startsWith("minecart")) return Items.MINECART;
            return Items.LEATHER_BOOTS;
        }
        return switch (stat) {
            case "play_time", "play_one_minute", "total_world_time", "time_since_death", "time_since_rest" -> Items.CLOCK;
            case "sleep_in_bed" -> Items.RED_BED;
            case "jump" -> Items.RABBIT_FOOT;
            case "fish_caught" -> Items.FISHING_ROD;
            case "deaths" -> Items.SKELETON_SKULL;
            case "mob_kills", "player_kills" -> Items.IRON_SWORD;
            case "damage_dealt", "damage_taken" -> Items.SHIELD;
            case "animals_bred" -> Items.WHEAT;
            case "traded_with_villager" -> Items.EMERALD;
            case "raid_win", "raid_trigger" -> Items.CROSSBOW;
            default -> Items.PAPER;
        };
    }

    /** An item of another mod by id, else the fallback. */
    private static Item modItem(String id, Item fallback) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? fallback : Registry.ITEM.getOptional(rl).orElse(fallback);
    }

    private static Item first(ItemMatcher m) {
        List<Item> items = m.items();
        return items.isEmpty() ? null : items.get(0);
    }

    private static Item block(BlockMatcher m) {
        if (m instanceof BlockMatcher.Single s) return s.block().asItem();
        for (Block b : Registry.BLOCK) {
            if (m.matches(b) && b.asItem() != Items.AIR) return b.asItem();
        }
        return null;
    }

    private static Item egg(EntityMatcher m, Item fallback) {
        if (m instanceof EntityMatcher.Single s) {
            SpawnEggItem egg = SpawnEggItem.byId(s.type());
            return egg != null ? egg : fallback;
        }
        for (EntityType<?> t : Registry.ENTITY_TYPE) {
            if (m.matches(t)) {
                SpawnEggItem egg = SpawnEggItem.byId(t);
                if (egg != null) return egg;
            }
        }
        return fallback;
    }

    /** The goal line of objective i: the quest's own text for it, else {@link #label(QuestObjective)}. */
    public static Component label(Quest quest, int i) {
        String own = quest.label(i, net.minecraft.client.Minecraft.getInstance().options.languageCode);
        return own != null ? new net.minecraft.network.chat.TextComponent(own) : label(quest.objectives().get(i));
    }

    /** "Mine Iron Ore": the objective without its count (the book and the HUD show "5/8" in front). */
    public static Component label(QuestObjective o) {
        Component goal = PlainNames.of(goal(o));
        return o.distinct() ? new net.minecraft.network.chat.TranslatableComponent("justquests.goal.distinct", goal) : goal;
    }

    private static Component goal(QuestObjective o) {
        if (o instanceof CollectItemObjective c) return verb("collect", c.item().name());
        if (o instanceof HaveItemObjective h) return verb("have", h.item().name());
        if (o instanceof CraftItemObjective c) return verb("craft", c.item().name());
        if (o instanceof SmeltItemObjective s) return verb("smelt", s.item().name());
        if (o instanceof ConsumeItemObjective c) return verb("consume", c.item().name());
        if (o instanceof UseItemObjective u) return verb("use", u.item().name());
        if (o instanceof EnchantItemObjective e) return e.goal();
        if (o instanceof MineBlockObjective m) return verb("mine", m.block().name());
        if (o instanceof PlaceBlockObjective p) return verb("place", p.block().name());
        if (o instanceof KillMobObjective k) return verb("kill", k.entity().name());
        if (o instanceof TameAnimalObjective t) return verb("tame", t.entity().name());
        if (o instanceof BreedAnimalObjective b) return verb("breed", b.entity().name());
        return o.goal();
    }

    /** "Mine %s" with the target's name (a tag's name already reads "any logs"). */
    private static Component verb(String goal, Component name) {
        return new net.minecraft.network.chat.TranslatableComponent("justquests.goal." + goal, name);
    }

    /**
     * Texture name of a category's pixel icon: icons/categories/<id>.png from a pack, else the mod's
     * own for the built-in categories, else "custom" ({@link Theme#tex} looks them up in that order).
     */
    public static String categoryIcon(String category) {
        return "cat_" + category.toLowerCase(java.util.Locale.ROOT);
    }

    /** The translated name of a bundled category, else the id made readable ("my_pack" -> "My pack"). */
    public static String categoryName(String category) {
        com.google.gson.JsonObject def = categoryDef(category);   // 0.7.2: the name a pack gives it, in this language
        if (def != null && def.has("name")) {
            String named = com.erikedits.justquests.data.LocalizedText.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, def.get("name")).result()
                .map(t -> t.get(net.minecraft.client.Minecraft.getInstance().options.languageCode)).orElse("");
            if (!named.trim().isEmpty()) return named;
        }
        String key = "justquests.category." + category.toLowerCase(java.util.Locale.ROOT);
        if (I18n.exists(key)) return I18n.get(key);
        if (category.isEmpty()) return category;
        String s = category.replace('_', ' ');
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    // ---- 0.7.2 (#21): what the server's categories.json says about a category ----

    private static final java.util.Map<String, net.minecraft.world.item.ItemStack> CATEGORY_ITEMS = new java.util.HashMap<>();
    private static com.google.gson.JsonObject itemsOf;

    private static com.google.gson.JsonObject categoryDef(String category) {
        com.google.gson.JsonElement def = com.erikedits.justquests.network.ClientQuestData.categories().get(category);
        return def != null && def.isJsonObject() ? def.getAsJsonObject() : null;
    }

    /** The category's item from categories.json, or EMPTY (then its picture is shown). */
    public static net.minecraft.world.item.ItemStack categoryItem(String category) {
        com.google.gson.JsonObject def = categoryDef(category);
        if (def == null || !def.has("icon")) return net.minecraft.world.item.ItemStack.EMPTY;
        if (itemsOf != com.erikedits.justquests.network.ClientQuestData.categories()) {
            CATEGORY_ITEMS.clear();   // another server or a reload: the items are read again
            itemsOf = com.erikedits.justquests.network.ClientQuestData.categories();
        }
        return CATEGORY_ITEMS.computeIfAbsent(def.get("icon").getAsString(), ItemIcons::parse);
    }

    /** Where the category goes in the book: its "sort" (lower first), else 0; the same sort goes by id. */
    public static int categorySort(String category) {
        com.google.gson.JsonObject def = categoryDef(category);
        try {
            return def != null && def.has("sort") ? def.get("sort").getAsInt() : 0;
        } catch (RuntimeException e) {
            return 0;
        }
    }
}
