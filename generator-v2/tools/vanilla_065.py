"""0.6.5 catalog entries: the goal types the generator gained (statistics, right-clicking mobs and blocks, the
anvil) and content of Minecraft 1.20.5 - 1.21.6 (breezes, trial keys, armadillos, the crafter, the pale garden,
the spring drop, happy ghasts). Every id is checked against the running game, so an older version leaves
out what it does not have; "since" says so up front."""
from catalog_dsl import T, E

NE = "minecraft:the_nether"
EN = "minecraft:the_end"

V065 = [
    # ------------------------------------------------------------ statistics (stat): moving around
    E("exercise", "exercise", 0, [
        T("stat", "minecraft:jump", 0.012, 25, 400, name="Jump", plural="Jumps", hints=["jump"],
          hint="Every jump counts, anywhere."),
        T("stat", "minecraft:walk_one_cm", 0.004, 100, 3000, name="Walking", plural="Walking", hints=["walk"]),
        T("stat", "minecraft:sprint_one_cm", 0.0032, 100, 3000, name="Sprinting", plural="Sprinting", hints=["sprint"]),
        T("stat", "minecraft:swim_one_cm", 0.007, 50, 1000, name="Swimming", plural="Swimming", hints=["swim"],
          hint="Swim in any water."),
        T("stat", "minecraft:climb_one_cm", 0.008, 20, 300, name="Climbing", plural="Climbing", hints=["climb"],
          hint="Ladders, vines and scaffolding count."),
    ], notes="Distances are counted in blocks."),
    E("journeys", "journeys", 0, [
        T("stat", "minecraft:boat_one_cm", 0.0025, 100, 3000, name="Boat Travel", plural="Boat Travel", hints=["boat", "river"],
          hint="Craft a boat from five planks."),
        T("stat", "minecraft:horse_one_cm", 0.0022, 100, 2000, tier=2, name="Horse Riding", plural="Horse Riding",
          hints=["ride", "plains"], hint="Tame a horse and saddle it."),
    ]),
    E("elytra_flight", "journeys", 4, [
        T("stat", "minecraft:aviate_one_cm", 0.0008, 500, 5000, name="Elytra Flight", plural="Elytra Flight",
          hints=["fly"], hint="Elytra come from End cities.", minDifficulty="hard"),
    ], requires=["end"]),
    E("home_life", "home_life", 0, [
        T("stat", "minecraft:sleep_in_bed", 10.0, 1, 3, name="Night's Sleep", plural="Nights' Sleep", hints=["sleep"],
          hint="Lie down in a bed at night."),
        T("stat", "minecraft:play_noteblock", 0.05, 20, 100, tier=1, name="Note Block Tune", plural="Note Block Tunes",
          hints=["noteblock"], hint="Make a note block from planks and redstone."),
        T("stat", "minecraft:eat_cake_slice", 1.2, 3, 7, tier=1, name="Cake Slice", plural="Cake Slices", hints=["cake"],
          hint="A cake needs milk, sugar, an egg and wheat."),
    ]),
    # ------------------------------------------------------------ villages: bells and villagers
    E("village_life", "villagers", 0, [
        T("stat", "minecraft:bell_ring", 0.6, 3, 10, name="Bell Ring", plural="Bell Rings", hints=["bell"]),
        T("interact_entity", "minecraft:villager", 0.4, 3, 12, name="Villager", plural="Villagers", hints=["talk"],
          hint="Right-click a villager to talk."),
    ], hints=["village"]),
    # ------------------------------------------------------------ right-clicking animals (interact_entity)
    E("animal_care", "livestock", 0, [
        T("interact_entity", "minecraft:sheep", 0.5, 3, 12, tier=1, item="minecraft:shears", name="Sheep", plural="Sheep",
          hints=["shear", "plains"], hint="Sheep regrow wool by eating grass."),
        T("interact_entity", "minecraft:cow", 0.6, 2, 8, tier=1, item="minecraft:bucket", name="Cow", plural="Cows",
          hints=["milk", "plains"], hint="Use an empty bucket on a cow."),
        T("interact_entity", "minecraft:goat", 1.2, 1, 4, tier=1, item="minecraft:bucket", name="Goat", plural="Goats",
          hints=["milk", "mountains"], hint="Use an empty bucket on a goat."),
        T("interact_entity", "minecraft:mooshroom", 2.0, 1, 4, tier=2, item="minecraft:bowl", name="Mooshroom",
          plural="Mooshrooms", hints=["stew", "mushroom_fields", "rare"], hint="Use a bowl on a mooshroom.",
          minDifficulty="normal"),
    ]),
    E("armadillos_care", "wild_animals", 1, [
        T("interact_entity", "minecraft:armadillo", 0.9, 2, 8, item="minecraft:brush", name="Armadillo",
          plural="Armadillos", hints=["brush", "savanna"], hint="Brush armadillos for scutes."),
        T("collect_item", "minecraft:armadillo_scute", 1.5, 2, 8, name="Armadillo Scute", hints=["savanna"],
          hint="Brush armadillos for scutes."),
        T("craft_item", "minecraft:wolf_armor", 9.0, 1, 2, tier=2, name="Wolf Armor", plural="Wolf Armor",
          hint="Six armadillo scutes."),
    ], since="1.20.5"),
    # ------------------------------------------------------------ right-clicking blocks (use_block)
    E("garden_compost", "crops", 0, [
        T("use_block", "minecraft:composter", 0.1, 8, 48, name="Composter", plural="Composters", hints=["compost"],
          hint="Seeds, leaves and crops all fill it."),
    ]),
    E("honey_harvest", "bees", 1, [
        T("use_block", "minecraft:beehive", 2.5, 1, 4, alt=["minecraft:bee_nest"], item="minecraft:glass_bottle",
          name="Beehive", plural="Beehives", hints=["honey", "bees"], hint="Use a glass bottle on a full hive."),
    ]),
    # ------------------------------------------------------------ the anvil (anvil_item)
    E("anvil_work", "iron_works", 2, [
        T("anvil_item", "minecraft:iron_pickaxe", 4.0, 1, 3, name="Iron Pickaxe", plural="Iron Pickaxes", hints=["repair"],
          hint="Combine it with iron ingots or a second one."),
        T("anvil_item", "minecraft:name_tag", 6.0, 1, 2, tier=3, name="Name Tag", plural="Name Tags", hints=["rename"],
          hint="Name tags come from fishing, chests and librarians.", minDifficulty="normal"),
    ], tool="stone"),
    # ------------------------------------------------------------ 1.21: trial chambers and the crafter
    E("trial_loot", "trial", 3, [
        T("collect_item", "minecraft:breeze_rod", 2.5, 2, 8, name="Breeze Rod", hints=["trial_chambers"],
          hint="Breezes drop breeze rods."),
        T("craft_item", "minecraft:wind_charge", 0.7, 4, 16, name="Wind Charge",
          hint="One breeze rod makes four wind charges."),
        T("collect_item", "minecraft:trial_key", 4.0, 1, 3, name="Trial Key", hints=["trial_chambers"],
          hint="Trial spawners drop trial keys."),
    ], since="1.21"),
    E("automation", "workstations", 1, [
        T("craft_item", "minecraft:crafter", 2.5, 1, 4, name="Crafter",
          hint="Iron ingots, a crafting table, redstone and a dropper."),
    ], tool="stone", since="1.21"),
    # ------------------------------------------------------------ 1.21.2 - 1.21.4: bundles and the pale garden
    E("bundles", "leather_armor", 0, [
        T("craft_item", "minecraft:bundle", 1.5, 1, 4, name="Bundle", hint="String and leather."),
    ], since="1.21.2"),
    E("pale_garden", "plants", 1, [
        T("mine_block", "minecraft:pale_moss_block", 0.15, 16, 64, name="Pale Moss Block", hints=["pale_garden"]),
        T("collect_item", "minecraft:resin_clump", 3.0, 2, 8, tier=2, name="Resin Clump", hints=["pale_garden"],
          hint="A creaking heart grows resin when its creaking is hit."),
    ], since="1.21.4"),
    # ------------------------------------------------------------ 1.21.5: the spring drop
    E("spring_plants", "flowers", 0, [
        T("collect_item", "minecraft:firefly_bush", 0.7, 2, 8, name="Firefly Bush", plural="Firefly Bushes", hints=["swamp"]),
        T("collect_item", "minecraft:leaf_litter", 0.1, 8, 32, name="Leaf Litter", plural="Leaf Litter",
          hint="It covers the ground in forests."),
        T("collect_item", "minecraft:cactus_flower", 0.6, 2, 12, name="Cactus Flower", hints=["desert"],
          hint="Cactus flowers grow on top of cacti."),
    ], since="1.21.5"),
    # ------------------------------------------------------------ 1.21.6: happy ghasts
    E("happy_ghasts", "nether_travel", 1, [
        T("craft_item", "minecraft:white_harness", 2.5, 1, 2, name="White Harness", plural="White Harnesses",
          hint="Leather, glass and wool."),
    ], since="1.21.6"),
    E("dried_ghasts", "nether_travel", 3, [
        T("collect_item", "minecraft:dried_ghast", 8.0, 1, 2, name="Dried Ghast", hints=["soul_sand_valley"],
          minDifficulty="normal"),
    ], dim=NE, requires=["nether"], since="1.21.6"),
]

# English templates for the new types and their wording variants (other_data.py adds them)
TITLES = {
    "stat": ["{Name} Practice", "{Name} Challenge"],
    "interact_entity": ["{Name} Care", "Tend the {Names}", "{Name} Visit"],
    "use_block": ["{Name} Duty", "{Name} Work"],
    "anvil_item": ["Anvil Work", "{Name} Repair", "Smith's Touch"],
}
PHRASES = {
    "stat": ["Do {count} {names}"],
    "interact_entity": ["Interact with {count} {names}"],
    "use_block": ["Use {a_name} {count} times"],
    "anvil_item": ["Repair or improve {count} {names} on an anvil"],
}
LEADS = {
    "stat": ["Here's a challenge: {list}", "Try this today: {list}"],
    "interact_entity": ["Lend a hand: {list}"],
    "use_block": ["Put it to work: {list}"],
    "anvil_item": ["The anvil is waiting: {list}"],
}
VARIANTS = {
    "jump": {"phrases": ["Jump {count} times"], "titles": ["Hop to It", "Jump Around", "Spring Training"]},
    "walk": {"phrases": ["Walk {count} blocks"], "titles": ["Long Walk", "On Foot", "Walking Tour"]},
    "sprint": {"phrases": ["Sprint {count} blocks"], "titles": ["Sprint Training", "Full Speed", "Dash Practice"]},
    "swim": {"phrases": ["Swim {count} blocks"], "titles": ["Swim Practice", "Long Swim", "Into the Water"]},
    "boat": {"phrases": ["Travel {count} blocks by boat"], "titles": ["Boat Trip", "Row Your Boat", "River Cruise"]},
    "ride": {"phrases": ["Ride {count} blocks on a horse"], "titles": ["Horse Ride", "Saddle Up", "Pony Express"]},
    "climb": {"phrases": ["Climb {count} blocks"], "titles": ["Climbing Practice", "Up the Ladder", "Vine Climber"]},
    "fly": {"phrases": ["Fly {count} blocks with an elytra"], "titles": ["Take Flight", "Elytra Flight", "Sky Glider"]},
    "sleep": {"phrases": ["Sleep in a bed {count} times"], "titles": ["Good Night", "Sweet Dreams", "Rest Up"]},
    "bell": {"phrases": ["Ring a bell {count} times"], "titles": ["Ring the Bell", "Bell Ringer", "Village Alarm"]},
    "noteblock": {"phrases": ["Play a note block {count} times"], "titles": ["Make Some Music", "Note Block Tune", "Little Concert"]},
    "cake": {"phrases": ["Eat {count} slices of cake"], "titles": ["Cake Time", "Piece of Cake", "Party Cake"]},
    "shear": {"phrases": ["Shear {count} {names}"], "titles": ["Shearing Day", "Wool Harvest", "Sheep Shearer"]},
    "milk": {"phrases": ["Milk {count} {names}"], "titles": ["Milking Time", "Fresh Milk", "Dairy Duty"]},
    "brush": {"phrases": ["Brush {count} {names}"], "titles": ["Gentle Brushing", "Scute Collector", "Armadillo Care"]},
    "talk": {"phrases": ["Talk to {count} {names}"], "titles": ["Village Chat", "Meet the Neighbors", "Friendly Visit"]},
    "stew": {"phrases": ["Get mushroom stew from {count} {names}"], "titles": ["Mooshroom Lunch", "Stew on Hooves"]},
    "compost": {"phrases": ["Fill a composter {count} times"], "titles": ["Compost Duty", "Garden Compost", "Feed the Composter"]},
    "honey": {"phrases": ["Bottle honey from a hive {count} times"], "titles": ["Honey Harvest", "Sweet Honey", "Beekeeper's Day"]},
    "rename": {"phrases": ["Name {count} {names} on an anvil"], "titles": ["Name Day", "Give It a Name", "Name Tag Smith"]},
    "repair": {"phrases": ["Repair or improve {count} {names} on an anvil"], "titles": ["Anvil Work", "Pickaxe Repair", "Smith's Touch"]},
}
FAMILY_NAMES = {"exercise": "Exercise", "journeys": "Journey", "home_life": "Home"}
TYPE_WEIGHTS = {"stat": 0.7, "interact_entity": 0.6, "use_block": 0.4, "anvil_item": 0.3}
