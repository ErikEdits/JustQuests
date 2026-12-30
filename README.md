# JustQuests|Development Paused:I will be pausing JustQuests for a while, as I am currently working on another project: a Jellyfin client called Flimmer:https://github.com/ErikEdits/Flimmer this project is written in german.

**A lightweight quest book for NeoForge, Fabric and Forge - and a plugin for Spigot, Paper and Purpur.** No GUI bloat, no heavy
dependencies — datapack-driven quests, an in-game quest book, a rotating board of generated
quests and a handful of commands. A focused, server-friendly alternative to FTB Quests and HQM.

[![Modrinth](https://img.shields.io/badge/Modrinth-JustQuests-00AF5C?logo=modrinth)](https://modrinth.com/mod/justquests)
[![Discord](https://img.shields.io/badge/Discord-community-5865F2?logo=discord&logoColor=white)](https://discord.gg/cMTGE9QCja)
[![License: LGPL-3.0](https://img.shields.io/badge/License-LGPL--3.0-blue.svg)](LICENSE)

Current version: **7.5.1** (beta) — see the [changelog](CHANGELOG.md).

**Documentation:** the [wiki](https://github.com/ErikEdits/JustQuests/wiki) explains every command, quest
field and setting, with examples.

## Features

- **Quest book** — press **J** to browse quests, follow progress bars and accept or abandon with a
  click (on every version). Grouped by category or by status (a click on a group's
  header folds it), a pixel icon for every quest, a search field, an "Accept all" button and a
  stats page. Works in singleplayer and on servers.
- **Quest tracker** — your pinned (or newest) active quests and their goals in a corner of the
  screen; **H** turns it on or off.
- **Popups** — a small notice when a quest is completed or a new quest unlocks; players can turn
  them off in the quest book or click where on the screen they should appear. With a minimap mod
  (JourneyMap, Xaero's Minimap, FTB Chunks, VoxelMap, Map Atlases) the popups and the tracker move
  below the map when they share its corner.
- **Resource packs can restyle everything** — the quest book, its buttons, rows and progress bars,
  category and quest icons, the tracker, the popups, colours, places, the font and a sound for
  every moment. Old packs keep working. See [Resource Packs](https://github.com/ErikEdits/JustQuests/wiki/Resource-Packs),
  the [example pack](docs/example-resourcepack) and the
  [JustQuests Christmas pack](JustQuests-Christmas-pack) (a Christmas look for the book, the tracker and the popups).
- **Badges as Discord roles** — badges show on a page of the quest book and before the player's name. A
  modpack or server can connect to the JustQuests bot on its own Discord, and its badges become roles
  there (see [Badges on your own Discord](#badges-on-your-own-discord)).
- **Ready to play** — 25 built-in quests in English, German, French, Spanish and Japanese.
  Server owners can hide them with `/quest mainquests off`.
- **Generated quests** — a fresh board every 12 hours (00:00 and 12:00 by default), sized to a
  sensible amount of play time and paid with fitting rewards: gather, mine, craft, hunt, enchant,
  throw, brew and more. Supports content from
  **Farmer's Delight, Create, Mekanism, The Twilight Forest, Botania, Applied Energistics 2,
  Immersive Engineering, Biomes O' Plenty, Alex's Mobs, Tinkers' Construct and Ars Nouveau** when
  installed, three
  difficulty levels, and Nether/End quests once players have been there. Now and then the board holds a
  **quest chain** of 2 or 3 quests (*Lumber Saga I, II, III*), each unlocked by the one before, the last paying more.
- **First come, first served** — on servers a generated quest someone accepted is taken; the book
  shows *Taken by Steve* or *Reserved for you*.
- **Write your own quests** — in a datapack, in a per-world `custom-quests.json` or in as many files
  as you like in the `quests/` folder next to it (any names, sub-folders too); they reload by
  themselves while you edit them. 27 objective types (deliveries, fishing, trading, brewing,
  statistics, structures, biomes and more), 8 reward types, item tags and item filters.
- **Farmer's Delight built in** — cutting board, cooking pot, skillet, stove and rich soil goals
  switch on by themselves when Farmer's Delight is installed.
- **Speaks the player's language** — the mod, the built-in quests and the generated quests come
  in English, German, French, Spanish and Japanese; each player reads their own game language.
  Your own quests can use a per-language map too, and item, block and mob names are translated
  by the game.
- **Quest logic** — prerequisites (`requires`, or any N of them with `requires_min`), quests that
  are accepted by themselves once they unlock, repeatable quests with cooldowns, "all" or "any"
  objectives and alternative objectives ("craft it **or** find it"), progress that resets on death,
  objectives that count every kind once ("eat 10 different foods"), categories and sort order.
- **For server owners** — completion broadcast, stats and leaderboard, admin commands, a
  self-test (`/quest test`) and per-world `settings.json`.

## Supported versions

| Loader | Minecraft | Quest book |
|---|---|---|
| NeoForge | 1.20.4, 1.20.6, 1.21 – 1.21.11, 26.1.2, 26.2 | yes |
| Fabric (needs [Fabric API](https://modrinth.com/mod/fabric-api)) | every version from 1.17 to 1.21.11, 26.1 – 26.3 | yes |
| Forge | every version from 1.17.1 to 1.20.1 | yes |
| Spigot / Paper / Purpur (server plugin) | 1.19 – 1.21.11, 26.1 – 26.3 | chest menu |

Minecraft 1.17 needs Java 16 or newer, 1.18 – 1.20.4 Java 17, 1.20.5 – 1.21.11 Java 21 and 26.x Java 25.
Install the mod on the server **and** the clients (both are required). The plugin is
server-only - see [Server plugin](#server-plugin-spigot-paper-purpur).

## Installation

1. Install NeoForge, Fabric (+ Fabric API) or Forge for your Minecraft version.
2. Download the jar for **your loader and exact version** from
   [Modrinth](https://modrinth.com/mod/justquests) or the
   [GitHub releases](https://github.com/ErikEdits/JustQuests/releases) — the file name says which,
   e.g. `JustQuests-fabric-1.21.1-0.5.0.jar` — and put it into `mods/`.
3. Start the game, press **J** (or run `/quest list`).

## Server plugin (Bukkit, Spigot, Paper, Purpur, Leaf, Leaves, Folia)

JustQuests also comes as a server plugin. Players join with a plain vanilla client - nothing to
install on their side. Since 0.6.1 there is one jar for each kind of server and range of versions:
`JustQuests-plugin-<type>-<range>-<version>.jar`.

| Server type | `<type>` |
|---|---|
| Bukkit (CraftBukkit) | `bukkit` (brings the chat components plain Bukkit lacks) |
| Spigot | `spigot` |
| Paper | `paper` |
| Purpur | `purpur` |
| Leaf | `leaf` |
| Leaves | `leaves` |
| Folia | `folia` (runs on Folia's region threads) |

| Server version | `<range>` | Java |
|---|---|---|
| 1.19 – 1.20.6 | `1.19` | 17 or newer |
| 1.21 – 1.21.11 | `1.21` | 21 or newer |
| 26.1 – 26.3 | `26.1` | 25 |

So a Purpur 1.21.11 server takes `JustQuests-plugin-purpur-1.21-<version>.jar`.

1. Put the jar for your server type and version into the `plugins/` folder and start the server.
   The console names the server type; a jar for another type or range says which one to take.
2. New players get a **quest book**; right-click it (or type `/quest`, `/quests` or `/jq`) to open
   the quests. `/quest book` gives a new one.

What is the same as the mod: the 25 built-in quests, the quest format (datapack quests in the
world's `datapacks/` folder work unchanged), the 27 objective types of the game itself (not the Farmer's Delight ones) and the 8 reward types, claiming and
reward choices, prerequisites, repeatable quests, the commands, the permission nodes, and the five
languages - each player reads their own game language, and item, block and mob names are
translated by their game.

What is different without a client mod:

- The **quest book is a chest menu**: the start page has your stats, the quests by status
  (rewards ready, active, available, locked, completed) and by category; a click opens a quest with
  its goals, rewards and the Accept / Abandon / Claim button. A reward choice is picked by clicking
  the option. Shift-click in a list accepts a quest right away.
- The **quest tracker is a boss bar** with the pinned quest (or the first active one) and its
  progress. Pin a quest in its page or with `/quest track <id>`; `/quest bossbar` or the button on
  the start page hides it for you.
- Progress shows above the hotbar ("Mine 16x Stone (12/16)").

**The server generator.** The plugin has the quest generator too, built out for servers:

- **The board** (first come, first served) grows with the server: `baseQuests` plus one quest per
  `perPlayers` players who played in the last 7 days, up to `maxQuests`.
- **Quest chains:** now and then the board holds a chain of 2 or 3 quests, each unlocked by the one before,
  the last paying more; the next part belongs to whoever finished the part before it (`questChains: false`
  turns them off).
- **Personal quests:** every player gets their own quests each day (3 by default), which only they
  see and nobody can take from them. They follow the player's own progress - Nether quests only
  once *they* have been to the Nether.
- **Weekly quests:** harder, longer quests (about one to three hours) for everyone, new each week;
  each player can do each one once. Valuable loot on top (enchanted books on hard).
- **Server goal:** one goal per week that everyone works on together, for example "mine 1,000 copper
  ore", sized by the players of the last 7 days. Every matching action counts by itself; 25, 50, 75
  and 100 % are announced in chat, and everyone who helped gets the same reward (also when they
  were offline at the time). `/quest goal` shows how far it is.
- **Better rewards:** generated quests offer a choice of up to three rewards of about the same value;
  a lucky bonus now and then (a list in `config.yml`); a personal streak pays up to 50 % more for
  days in a row with a personal quest done; a reward multiplier; and money through an economy plugin
  when you set its command (`generator.rewards.money.command`, e.g. `eco give {player} {amount}`).
  Your own quests can pay money too: `{"type": "justquests:money", "amount": 25}` (plugin only).

The quest book's start page has buttons for the personal quests, the weekly quests and the server
goal. Operators have `/quest reroll`, `/quest difficulty` and `/quest generator status|stats|preview|explain|release`.
Everything is set in the `generator:` section of `config.yml`; the state lives in
`plugins/JustQuests/generator/`.

**Announcements.** Everyone online hears about a new board, new weekly quests and a new server goal
(a click on the message opens the quest book), and when the server goal is reached, fireworks go up
around every player - they hurt nobody. Each is a switch in the `announcements:` section.

**Quest givers.** Look at a villager, any mob or an armor stand and type `/quest npc set [name]`
(`&` colour codes work in the name): from then on a right-click on it opens the quest book instead
of trading. It stands still, stays silent, can't be hurt and never despawns. `/quest npc remove`
makes it ordinary again. Citizens NPCs: give them the command `quest` with Citizens' own
`/npc command add`, run as the player.

**PlaceholderAPI.** With [PlaceholderAPI](https://placeholderapi.com/) on the server, scoreboards,
tab lists and chat plugins can show:

| Placeholder | Shows |
|---|---|
| `%justquests_completed%` | quests the player has completed (as on the leaderboard) |
| `%justquests_active%` / `%justquests_claimable%` / `%justquests_available%` | active quests / rewards waiting / quests to take now |
| `%justquests_rank%` | the player's place on the leaderboard |
| `%justquests_tracked%` / `%justquests_tracked_progress%` | the quest in the boss bar and its progress ("12/32") |
| `%justquests_streak%` | days in a row with a personal quest done |
| `%justquests_goal%` / `%justquests_goal_progress%` / `%justquests_goal_percent%` | the server goal, "640/1000", "64" |
| `%justquests_goal_left%` / `%justquests_goal_yours%` | time left ("3d 4h"), the player's part |

Files in `plugins/JustQuests/`:

| File | What it is |
|---|---|
| `config.yml` | the settings (the same names as the mod's `settings.json`), plus the quest book and boss bar options |
| `custom-quests.json` | your own quests in the mod's format; reloads by itself when saved |
| `quests/` | more quest files, any names, sub-folders too: a file that is one quest gets its path as id (`quests/mining/iron.json` becomes `justquests:mining/iron`, the folder is the category), any other file holds many quests like `custom-quests.json` |
| `players/<uuid>.json` | each player's progress |
| `generator/` | the generator's state: board, personal and weekly quests, server goal |

**Moving a world from the mod to a plugin server:** on its first start the plugin takes over the
progress (`<world>/justquests/progress.json`), the custom quests and the generator's board of the
main world, so a world played in singleplayer with the mod keeps its quests on the server.

## Commands

| Command | What it does |
|---|---|
| `/quest list [category]` | All quests, grouped by category (locked ones show what they need) |
| `/quest categories` | Categories and how many quests each has |
| `/quest accept <id>` / `/quest abandon <id>` | Start or drop a quest (tab completion) |
| `/quest accept all` | Start every quest you can take now (not team quests and generated quests) |
| `/quest autoaccept [on\|off]` | Whether quests start by themselves once they unlock (on by default) |
| `/quest progress` | Your active quests and how far along you are |
| `/quest claim [id]` | Take the rewards of a finished quest (without an id: all waiting rewards) |
| `/quest submit [id]` | Hand in the items of delivery goals (`submit_item`); without an id: every quest that can take some. The quest book and `/quest progress` have a "Hand in" link for it |
| `/quest stats` / `/quest leaderboard` | Your stats / the server's top 10 |
| `/quest team [create <name>\|invite <player>\|accept\|leave\|kick <name>]` | Make a team for team quests; without more, shows your team |
| `/quest discord` | The community Discord invite |
| `/quest discord link <code>` / `unlink` / `status` | Link your badges to a Discord (the JustQuests Discord, or with a `P-` code the pack's own Discord) |

Operator commands (permission level 2, or the node from [Permissions](#permissions)):

| Command | What it does |
|---|---|
| `/quest reload` | Reload custom quests and `settings.json` |
| `/quest check [page]` | The problems in the quest files (operators are also told when they join and after a reload that brings new ones) |
| `/quest fields` | Write the fields a quest doesn't have yet into the quest files now, as `null` (see [Quest files after an update](#quest-files-after-an-update)) |
| `/quest mainquests on\|off` | Show or hide the built-in quests |
| `/quest difficulty [easy\|normal\|hard]` | Difficulty of generated quests |
| `/quest reroll` | New set of generated quests now |
| `/quest generator status\|stats\|preview [n]\|explain <id>\|release <id>` | Inspect the generator, preview the next board, free a taken quest |
| `/quest admin view\|reset\|complete <player> [id]` | Manage a player's progress |
| `/quest test` | Self-test, writes `justquests-diagnostics.log` |
| `/quest discord setup <token\|off>` | Connect this pack or server to the JustQuests bot on its own Discord (also from the console) |

## Writing quests

Put a quest file into a datapack at `data/<namespace>/justquests/quests/<id>.json` (then
`/reload`), or add it to `<world>/justquests/custom-quests.json`, which is created on first start
with explained examples and reloads automatically. The examples' keys start with `_`, so they don't
show up as quests: copy one and remove the `_` to use it. A custom quest overrides a datapack quest
with the same id.

**Folders are categories.** Quests can be sorted into sub-folders: a quest in
`data/<namespace>/justquests/quests/mining/iron.json` has the id `<namespace>:mining/iron`, and when
it names no `category`, the folder is its category ("mining"; the quest book shows "Mining", a
resource pack can translate it with the key `justquests.category.mining`). Deeper folders only sort
the files - the first folder is the category. The same works for keys like `"mining/iron"` in
`custom-quests.json` and for sub-folders of the plugin's `quests/` folder.

**Category icons, names and order.** A pack gives its categories an item as icon, a name per
language and a place in the book with `data/<namespace>/justquests/categories.json`, or a
`"categories"` section in `custom-quests.json` and the files of the `quests/` folder:
`{ "technology": { "icon": "minecraft:redstone", "name": { "en_us": "Technology", "de_de": "Technik" }, "sort": 1 } }`.
Every part is optional; lower `sort` comes first. The plugin's menu uses them too.

**More quest files: the `quests/` folder.** Next to `custom-quests.json`, the folder
`<world>/justquests/quests/` (on the plugin `plugins/JustQuests/quests/`) takes as many `.json`
files as you like, with any names and in sub-folders, so a big quest line doesn't have to live in
one file. A file with `objectives` at the top is one quest, and its path is its id
(`quests/mining/iron.json` is `justquests:mining/iron`, with "mining" as category). Any other file
holds many quests, keyed by id, exactly like `custom-quests.json`. Every file reloads by itself when
it changes; when the same id is in two files, the server log says which one wins.

```json
{
  "title": { "en_us": "Sharp Start", "de_de": "Scharfer Start" },
  "description": "Mine some iron, then enchant a sword.",
  "category": "combat",
  "objectives": [
    { "type": "justquests:mine_block", "block": "minecraft:iron_ore", "count": 8 },
    { "type": "justquests:enchant_item", "item": "#minecraft:swords", "count": 1 }
  ],
  "rewards": [
    { "type": "justquests:give_item", "item": "minecraft:diamond", "count": 2 },
    { "type": "justquests:title", "title": "Well done!", "subtitle": "Sharp Start complete" }
  ]
}
```

**Quest fields:** `title` (required), `description`, `category` (default `datapack`), `sort`,
`mode` (`all` or `any`), `requires` (list of quest ids), `requires_min` (only this many of the
`requires` quests must be done, e.g. any 12 of 16; the quest book shows "Needs 12 of 16 quests"),
`repeatable`, `cooldown_hours`,
`icon` (an item id for the quest book; taken from the first objective when left out. It can carry
properties the way `/give` writes them, for items whose look depends on one:
`"minecraft:potion[minecraft:potion_contents={potion:\"minecraft:swiftness\"}]"`; before 1.20.5
as NBT, `"minecraft:potion{Potion:\"minecraft:swiftness\"}"`. An item the creative inventory only
lists as variants is shown as its first variant),
`permission` (a permission node; only players with it see and take the quest, see below),
`team` (`true`: a team quest, see below), `reset_on_death` (`true`: the progress goes back to zero
when the player dies - for a team quest when any member dies; the quest book says so),
`auto_accept` (`false`: never accepted by itself, see below),
`count_earlier` (`true`: what the player did before accepting counts at once, default `false`. It works for
the eat and drink goals, `consume_item`, from Minecraft's "Times Used" statistic: a `distinct` goal counts every
food eaten before, a normal one how many were eaten. A goal with a potion, enchantment or name filter and team
quests start at zero; for food that can be planted, like carrots, planting counts too. The quest book shows
these numbers before the quest is taken; a repeat of a repeatable quest starts at zero; with `reset_on_death`
too, only what came after the player's last death counts),
`objectives`, `rewards`. `title` and `description` can
be a string or a per-language map (`{"en_us": "...", "de_de": "..."}`); players see their own
language with English as fallback.

**Unlocked quests start by themselves.** When a player finishes a quest, every quest that it
unlocks (through `requires`) is accepted for them at once, with a line in the chat. On a player's
first join, and when they turn auto-accept on, every quest that is open already is accepted too, as
"Accept all" would (one line in the chat says how many). A quest with `"auto_accept": false` is
never accepted by itself; the chat offers its Accept button instead. A player who
would rather choose turns it off with `/quest autoaccept off` (or the box on the quest book's start
page); they then get the new quest in the chat with an Accept button. Server owners set the default
with `autoAccept` in `settings.json`. Team quests are never accepted by themselves - the chat
offers the Accept button. `/quest accept all` (or the book's "Accept all") takes every quest that
is available.

**Team quests.** A quest with `"team": true` (category `team` unless it names one) belongs to a
whole team: any member takes it, everyone's actions count towards it, the quest book and tracker
show the shared progress, and when it is done every member gets the rewards for themselves, the
same way as for their own quests (to claim, or at once with `claimRewards` off) - members who were
offline get them when they come back. A player's team is the one made with `/quest team` (create,
invite, accept, leave, kick, info; up to 8 players), else their scoreboard team (`/team`). The
teams live with the world in `justquests/teams.json` and `team-progress.json`.

### Objectives

| Type | Fields | Counts when the player… |
|---|---|---|
| `justquests:collect_item` | `item`, `count` | picks the item up (mining, harvest, mob drops) |
| `justquests:have_item` | `item`, `count` | has that many in the inventory at once, wherever they came from |
| `justquests:craft_item` | `item`, `count` | crafts it (crafting table, inventory, stonecutter, smithing table, loom or cartography table) |
| `justquests:smelt_item` | `item`, `count` | takes it out of a furnace |
| `justquests:consume_item` | `item`, `count` | eats or drinks it |
| `justquests:enchant_item` | `item` (optional), `count`, `via` (optional) | enchants an item at an enchanting table (`via`: `table`, `anvil` or `any`) |
| `justquests:anvil_item` | `item` (optional), `with` (optional), `count` | takes a result out of an anvil (enchant with a book, combine, repair, rename) |
| `justquests:grindstone_item` | `item` (optional), `disenchant` (optional), `count` | takes a result out of a grindstone (`disenchant: true`: only when enchantments came off) |
| `justquests:use_item` | `item`, `count` | uses it and it does something (throw, place, apply, mine…) |
| `justquests:mine_block` | `block`, `count` | breaks the block |
| `justquests:place_block` | `block`, `count` | places the block |
| `justquests:kill_mob` | `entity`, `count` | kills the mob |
| `justquests:tame_animal` | `entity`, `count` | tames the animal |
| `justquests:breed_animal` | `entity`, `count` | breeds the animal |
| `justquests:reach_level` | `level` | reaches the XP level |
| `justquests:reach_location` | `x`, `y`, `z`, `radius` (4), `dimension` (optional) | stands at the spot |
| `justquests:visit_dimension` | `dimension` | enters the dimension (vanilla or modded) |
| `justquests:gain_advancement` | `advancement` | earns the advancement |
| `justquests:submit_item` | `item`, `count` | hands the items in: they are taken from the inventory (quest book link or `/quest submit`) |
| `justquests:fish_item` | `item` (optional), `count` | reels the item in with a fishing rod |
| `justquests:trade_villager` | `item` (optional), `profession` (optional), `count` | trades with a villager (`minecraft:farmer`…) or a wandering trader (`minecraft:wandering_trader`); with `item` the items bought count, without it the trades |
| `justquests:brew_potion` | `potion` (optional), `item` (optional), `count` | takes a brewed potion out of a brewing stand (`minecraft:swiftness` counts the long and strong ones too) |
| `justquests:stat` | `stat`, `count` | raises a statistic of the game's statistics screen, from when the quest was taken (distances in blocks, times in minutes) |
| `justquests:interact_entity` | `entity`, `item` (optional), `count` | right-clicks the mob, with `item` in the hand (milking, shearing, name tags…) |
| `justquests:use_block` | `block`, `item` (optional), `count` | right-clicks the block (a crafting table, a bell, a button…) |
| `justquests:find_structure` | `structure`, `count` (1) | stands in the structure (`minecraft:village_plains` or a tag like `#minecraft:village`) |
| `justquests:find_biome` | `biome`, `count` (1) | stands in the biome (an id or a tag like `#minecraft:is_forest`) |
| `justquests:cut_item` | `item` (optional), `tool` (optional), `count` | cuts the item on a Farmer's Delight cutting board, with `tool` (a knife, an axe…) |
| `justquests:cook_item` | `item` (optional), `via` (optional), `count` | cooks a Farmer's Delight meal; `via`: `cooking_pot`, `skillet`, `stove` or `feast` |
| `justquests:rich_soil` | `count` (1) | lets organic compost they placed turn into rich soil (Farmer's Delight) |

`item` is an id (`minecraft:oak_log`), a tag (`#minecraft:logs`) or an object with filters:

```json
"item": { "id": "minecraft:potion", "potion": "minecraft:swiftness" }
"item": { "id": "#minecraft:swords", "enchantments": { "minecraft:sharpness": 2 }, "name": "Excalibur" }
```

`block` and `entity` take an id or a tag as well (`#minecraft:logs`, `#minecraft:skeletons`).

**Items from machines: `have_item`.** `collect_item` only counts items picked up from the ground, and
machines of other mods (Create, Mekanism and so on) work without a player. `have_item` looks into the
inventory instead, so it does not matter whether the items came from a machine, a chest or a trade. The
most the player has held at once counts: moving items in and out does not add up, and the progress
does not go back when they are used. Items already in the inventory count too.

**Anvil and grindstone.** `anvil_item` checks the result with `item` and the item in the right slot
with `with`. This one needs a book of Sharpness III on a diamond axe:

```json
{ "type": "justquests:anvil_item", "count": 1, "with": "minecraft:enchanted_book",
  "item": { "id": "minecraft:diamond_axe", "enchantments": { "minecraft:sharpness": 3 } } }
```

`enchant_item` with `"via": "anvil"` counts any anvil result with a new or higher enchantment, and
`grindstone_item` with `"disenchant": true` counts taking enchantments off.

**Deliveries: `submit_item`.** The items are only taken when the player hands them in: with the
"Hand in" link in the quest book, the link in `/quest progress`, or `/quest submit [id]`. Only as
many as the goal still needs are taken, and partial deliveries add up. Item filters work, so a
quest can ask for a named or enchanted item.

**Statistics: `stat`.** Any id from the statistics screen's "General" list works:
`minecraft:jump`, `minecraft:walk_one_cm`, `minecraft:play_time`, `minecraft:sleep_in_bed`,
`minecraft:animals_bred` and so on. Distances (`..._one_cm`) count in blocks and times in minutes,
so `{ "stat": "minecraft:walk_one_cm", "count": 500 }` is 500 blocks. Only what happens after the
quest was taken counts.

**Places: `find_structure` and `find_biome`.** Both take an id or a tag and count the moment the
player is there. With a `count` above 1 every structure or biome counts once, so
`{ "biome": "#minecraft:is_overworld", "count": 5 }` means five different biomes.

**Farmer's Delight.** `cut_item`, `cook_item` and `rich_soil` switch on by themselves when Farmer's
Delight (Farmer's Delight Refabricated on Fabric) is installed; without it, quests that use them
still load but never count. Whoever puts the food on a stove or skillet gets the credit when it's
done. What the cutting board and the cooking pot make also counts for `craft_item`.

`fish_item`, `trade_villager`, `brew_potion`, `interact_entity`, `use_block` and the Farmer's
Delight goals can use `"distinct": true` as well.

**What Create's machines really make: the Create addon.** The separate
[JustQuests Create Addon](addons/create/README.md) adds goals such as
`justquests_create:press_item`, which count what comes out of that machine. It is for NeoForge 1.21.1
for now, and needs JustQuests 0.4.6 or newer on the client and the server.

**Writing an addon.** Other mods can add objective types: call `QuestObjective.register(type, codec)`
while the mod loads, and count the objective with `QuestProgressService.advance`. Override `goal()`
and `icon()` for the line and the icon in the quest book.

**Your own goal text: `label`.** Any objective can set `label` (a string or a per-language map); the
quest book, the tracker and the chat show it instead of the generated goal line:

```json
{ "type": "justquests:have_item", "item": "create:iron_sheet", "count": 16,
  "label": { "en_us": "Press Iron Sheets", "de_de": "Eisenbleche pressen" } }
```

**Alternatives: `group`.** Objectives with the same `group` are alternatives - one of them is
enough. Objectives without a group are all needed, so the two can be mixed. This quest needs a
backpack, crafted **or** found, and 10 leather:

```json
"objectives": [
  { "type": "justquests:craft_item", "item": "travelersbackpack:standard", "count": 1, "group": "backpack" },
  { "type": "justquests:collect_item", "item": "#travelersbackpack:backpacks", "count": 1, "group": "backpack" },
  { "type": "justquests:collect_item", "item": "minecraft:leather", "count": 10 }
]
```

The quest book, the tracker and `/quest progress` show "- or -" between the alternatives (they are
listed together, where the group's first one is). `"mode": "any"` still means that any one
objective finishes the whole quest.

**Every kind once.** With `"distinct": true`, an objective with `item`, `block` or `entity` counts
each kind only once, so this one needs 10 different foods (the goal reads "(all different)"):

```json
{ "type": "justquests:consume_item", "item": "#c:foods", "count": 10, "distinct": true }
```

`enchantments` are minimum levels, `name` is an anvil name. The same JSON works on every version.
Filters are checked on the item the event is about, so they are most useful for `consume_item`,
`enchant_item` and `craft_item`; `use_item` counts per item type and ignores them.

### Rewards

| Type | Fields |
|---|---|
| `justquests:give_item` | `item`, `count` (dropped at the player's feet if the inventory is full) |
| `justquests:loot_table` | `loot_table` |
| `justquests:xp` | `amount` |
| `justquests:effect` | `effect`, `seconds` (30), `amplifier` (0) |
| `justquests:message` | `message` (string or per-language map) |
| `justquests:title` | `title`, `subtitle` (optional), `fade_in` (10), `stay` (70), `fade_out` (20) — ticks |
| `justquests:command` | `command`, run for the player; `{player}` is replaced by the name |
| `justquests:choice` | `options`: a list of rewards; the player picks one when claiming (one choice per quest) |

A complete [example datapack](docs/example-datapack) has one quest for every objective and reward
type, plus tags, filters, chains, repeatable and multi-language quests.

### Quest files after an update

The first time a world (or the plugin) starts with a new JustQuests version, every quest in the quest files gets the
fields it doesn't have yet, each as `null`, for example `"count_earlier": null`. `null` means "not set": the quest
works exactly as before until you fill one in, and you see every field you can use without rewriting your files.

- It covers every `.json` in the quests folders, sub-folders too: `<world>/justquests/quests/` (the plugin:
  `plugins/JustQuests/quests/`) and `data/<namespace>/justquests/quests/` of each datapack folder in the world's
  `datapacks/`. Files in jars or zips and quests of the generator are never touched.
- Only the new lines are added; the rest of the file stays as it was. A file that can't be read safely, or one over
  16 MB, is left alone.
- Everything in the quests folder is copied to `backup/<version>_<time>/` in it first. Afterwards each file is read
  again and checked; one that doesn't read like before is put back. A clean backup is deleted after 3 days.
- `/quest fields` does it any time. The section `questFileFields` in `config/justquests.json` (the plugin:
  `config.yml`) turns it off after updates (`"enabled": false`), adds the fields of goals and rewards too
  (`"goals": true`, `"rewards": true`) or leaves fields out (`"skip": ["permission"]`).

## Badges on your own Discord

A modpack or a server can give its players their badges as roles on its own Discord (from 0.6.2):

1. Add the **JustQuests bot** to your Discord from its panel: https://justquests.erikbestemc-da62f9.workers.dev/panel
   (sign in with Discord; you need to be an administrator of the server).
2. In the panel, connect your pack: a name, modpack or server, and if it is a public modpack its Modrinth link.
   You get a token (`jqp_...`), shown once.
3. Put it into `config/justquests/discord-pack.json` - a modpack ships this file:

   ```json
   { "token": "jqp_...", "enabled": true }
   ```

   The plugin reads `plugins/JustQuests/discord-pack.json`. Or type `/quest discord setup <token>` (operators or
   the console); `/quest discord setup off` turns it off again.
4. Players type `/justquests link` on your Discord and the code in the game: `/quest discord link P-XXXXXX`.

**Badges.** The pack's own badges (datapack or `custom-quests.json`) go to the Discord's admins in the panel;
approved ones become roles (no rights, below the member role) for every linked player who has them. Badges made in
the panel come into the game by themselves and can be given by quests like any badge
(`{ "type": "justquests:badge", "badge": "<namespace>:<name>" }`).

**The token** is bound to the pack's namespaces: those of its datapack quests and badges, or without a datapack those
of `custom-quests.json` and the quests folder. It may be in a published modpack - it only works for that pack. With a
Modrinth link the bot also checks the published versions for the token, which shows the pack is really yours. If you
change the namespaces of your pack, reset the binding in the panel.

**What is sent:** nothing without a token. With one: at the start the pack's namespaces and its quest and badge ids;
for players who linked themselves their Minecraft name, UUID, their badges of the pack, how many quests they finished
and whether they play with cheats (creative or spectator mode, commands in singleplayer). The Discord's owner decides
in the panel whether badges from worlds with cheats count. `/quest badges` shows operators whether the bot accepted
the pack and what the Discord said about its badges.

A player can also link to the JustQuests community Discord (a code without `P-`); `/quest discord status` shows both
links and `/quest discord unlink` removes both.

## Settings

Each world has `<world>/justquests/settings.json` (with a `_help` text inside). Change it and run
`/quest reload`.

**Settings for every world:** `config/justquests.json` (next to the other mod configs, created on
first start) takes the same keys. A key set there applies to every world of the game or server and
wins over each world's own `settings.json` - for example a modpack can ship

```json
{ "generatedQuests": false, "mainQuests": false }
```

to give its players only the pack's own quests. Keys left out are decided per world. A command can't
change a key that is set there (`/quest mainquests`, `/quest difficulty` say so).

Each player's own book and tracker options live in `config/justquests-client.json`: `hud`
(tracker on/off), `hudCorner` (`top_left`, `top_right`, `bottom_left`, `bottom_right`), `hudMax`
(quests shown, 1–5), `byStatus`, `hideCompleted`, `popups`, `pauseGame` (the book pauses a singleplayer
game, default on), `pinned` and `folded` (the folded groups; also set by the book's buttons; the corner
button in the title bar moves the tracker).

| Key | Default | Meaning |
|---|---|---|
| `mainQuests` | `true` | Show the 25 built-in quests (quests from your own datapacks always show) |
| `announceCompletions` | `true` | Tell everyone when a player finishes a quest |
| `completionSound` / `completionToast` | `true` | Sound and action-bar message on completion |
| `claimRewards` | `true` | Finished quests wait until the player claims the rewards; `false` pays them out at once |
| `autoAccept` | `true` | A quest is accepted by itself once the quests it requires are done, and on a player's first join every quest that is open already (each player can change it with `/quest autoaccept`) |
| `discordWelcome` | `true` | One-time Discord invite on a player's first join |
| `generatedQuests` / `generatedCount` | `true` / `5` | Generated quests on/off and how many per board (1–20) |
| `difficulty` | `normal` | `easy`, `normal` or `hard` for generated quests |
| `generatorExclusiveClaims` | `true` | An accepted generated quest is locked for everyone else |
| `generatorOneActivePerPlayer` | `true` | At most one unfinished generated quest per player |
| `generatorReleaseOnAbandon` | `true` | An abandoned generated quest becomes available again |
| `generatorClaimExpiryHours` | `0` | Release accepted generated quests after this many hours (0 = never) |
| `generatorCycleHours` / `generatorCycleAnchorHour` | `12` / `0` | Rotation period and the hour of the first rotation |
| `generatorModdedShare` | `0.35` | Share of generated quests that use content from supported mods |
| `generatorDisabledProfiles` | `[]` | Mod profiles to ignore, e.g. `["create"]` |
| `generatorAdaptiveBalancing` | `false` | Tune time estimates from how long quests really take |
| `generatorStats` | `true` | Anonymous statistics in `justquests/generator_v2_stats.json` |
| `generatorQuestChains` | `true` | A board may hold a chain of 2–3 quests, each unlocked by the one before (it takes one place on the board) |

## Permissions

With LuckPerms (or another permission mod) every command has a node:

| Node | Default without a permission mod |
|---|---|
| `justquests.command.<name>` — `list`, `categories`, `stats`, `leaderboard`, `progress`, `accept`, `abandon`, `claim`, `submit`, `team`, `discord` | everyone |
| `justquests.admin.<name>` — `reload`, `reroll`, `mainquests`, `difficulty`, `generator`, `test`, `admin`, `discord` (`/quest discord setup`) | operators (level 2) |
| the `permission` of a quest, e.g. `myserver.vip` | operators (level 2) |

The plugin adds `open`, `track`, `bossbar`, `book` and `goal` to the player nodes; its operator
commands are `reload`, `reroll`, `mainquests`, `difficulty`, `generator`, `npc`, `test` and `admin`.
`justquests.admin.*` gives all operator commands. A quest with a `permission` is hidden from
`/quest list`, the quest book and tab completion for players without the node. NeoForge and Forge
learn the quest nodes at server start, so a node added to a quest while the server runs works
after the next restart (Fabric needs no restart). The Fabric builds bundle
[fabric-permissions-api](https://github.com/lucko/fabric-permissions-api).

## Building from source

Needs JDK 16, JDK 17, JDK 21 and JDK 25 (Gradle picks the right one per Minecraft version; Forge 1.17.1 builds
on 16, 26.x on 25).

```bash
git clone https://github.com/ErikEdits/JustQuests.git
cd JustQuests
./gradlew :neoforge-1_21_1:build      # one version
./gradlew :plugin-1_21:build         # the server plugin for 1.21.x (also plugin-1_19, plugin-26_1)
./gradlew build                       # all 61 mod builds and the 3 plugin jars (slow the first time)
```

Jars end up in `<loader>/<version>/build/libs/` (the plugin in `plugin/<version>/build/libs/`). GitHub
Actions builds everything on every push and
publishes a release with every jar for each `v*` tag.

### Project layout

```
neoforge/<version>/   16 NeoForge builds   ─┐
fabric/<version>/     34 Fabric builds      ├─ one source tree per Minecraft version
forge/<version>/      11 Forge builds      ─┘
plugin/               the Spigot/Paper/Purpur plugin (plain Spigot API): shared code in src/,
                      plugin/<version>/ adds one jar per version range (1.19, 1.21, 26.1)
addons/create/        the JustQuests Create Addon, a build of its own (see its README)
generator-v2/         the quest generator core (Java 17, own tests), copied into every build
                      by scripts/sync_generator_v2.py
docs/                 example datapack, design notes, roadmap (build-todo.md)
```

## Roadmap

What's done and what's next: [docs/build-todo.md](docs/build-todo.md). Ideas and questions from
the community: [docs/.requests/questions.md](docs/.requests/questions.md).

## Community and support

- Discord: https://discord.gg/cMTGE9QCja
- Bugs and suggestions: [issue tracker](https://github.com/ErikEdits/JustQuests/issues)

## License

[GNU LGPL v3](LICENSE). Free to use in any modpack, no permission needed. Modified versions must
stay open source under the same license.
