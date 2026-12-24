# Changelog

All notable changes to JustQuests are documented here.
Format based on [Keep a Changelog](https://keepachangelog.com/).

## [7.5.1] - 2026-12-24 (beta)

### Fixed
- **An operator who joined was told twice about the problems in the quest files** (#30): once when joining and
  again a few seconds later, by the regular look at the quest files. Now the notice comes once per join, and
  again only when the problems change (a saved quest file or a `/reload` that brings new ones, or problems that
  were fixed and come back). The log was right already: it names each problem once.

### Tested
- In the game, with a real client on 12 versions (Fabric 1.17, 1.18.2, 1.19.4, 1.21.11, 26.3, Forge 1.17.1, 1.19.2,
  1.20.1, NeoForge 1.20.4, 1.21.1, 1.21.4, 26.2): quest files with a group of one goal and a quest that can never
  be unlocked, then the operator leaves the world and joins it again. Before the fix NeoForge 1.21.1 showed the line
  twice; now once on every version, a new problem while playing brings exactly one more, and problems that were
  fixed and come back are told again. The log names each problem once.

## [7.5.0] - 2026-12-17

### Changed
- **The version numbers lose their leading 0: after 0.7.4 comes 7.5.0.** The 0 in front never changed and never
  would have. From now on the first number is the line (7, like 0.7 before), the second a new update and the third
  a quick fix. 7.5.0 is higher than every 0.x version, so the Modrinth App, CurseForge and other launchers offer it
  as a normal update.
- For addon makers: a dependency on JustQuests with only a lowest version (`>=0.7.1`, `[0.7.1,)`) keeps working.
  One with an upper limit below 7 (such as `<0.8`) has to be widened. The JustQuests Create Addon needs nothing.

No code changes since 0.7.4.

## [0.7.4] - 2026-12-17

The release of 0.7.0 to 0.7.3 (two alphas, two betas). Before it, the everyday goals (collect, mine, place, craft,
smelt, enchant, kill, tame, breed, eat, reach a place ...) were played by a real client on the 28 builds that no
test of the 0.7 line had played yet (Fabric 1.20.4 to 26.2, NeoForge 1.21 to 26.1.2), all passed: every one of
the 61 builds has now been played in the game since 0.7.0. No code changes since 0.7.3.
Everything new since 0.6.6, in short (the details are in the entries below):

### Added
- **Fabric and Forge on every Minecraft version from 1.17** (0.7.0): 18 new builds, 61 in all. The quest book, the
  tracker and the popups now also on 1.17 to 1.19.4, which had only the commands so far.
- **`/quest check`** (0.7.2): the mistakes in the quest files, in the game, for operators. They are told when they
  join and when a `/reload` or a saved quest file brings new ones. Permission `justquests.admin.check`.
- **The log points at mistakes in quest files** (0.7.1): `requires` naming no quest (with "did you mean ...?"),
  fields JustQuests doesn't know, an `icon` that is no item, an item tag without `#`, a `group` with one goal, and
  more. `/quest check` shows the same list.
- **Category icons, names and order** (0.7.2, #21): `categories.json` in a datapack, or a `"categories"` section in
  the custom quest files, gives a category an item as icon, a name per language and a place in the order, in the
  quest book, the chat lists and the plugin's menu.
- **`consume_item` without `item`** (0.7.1): anything eaten or drunk counts, with `"distinct": true` that many
  different foods and drinks. Also on the server plugin.
- **For addons: `count_earlier` for their own goals** (0.7.1, `QuestObjective.countsEarlier()` and
  `earlier(player)`).

### Fixed
- **On 1.21.2 and newer one broken quest file could stop the server from starting** (0.7.1). Now only that quest is
  left out and the log says why.
- **After `/reload` the quest book kept the old datapack quests** until the player joined again (0.7.2).
- **`reset_on_death` did not reset a `count_earlier` quest that was not taken yet** (0.7.3, #29). Such a quest now
  counts only what came after the player's last death.
- Forge 1.17.1, 1.18 and 1.18.1 wrote nothing to the log (0.7.1).
- A quest that could only be read in part was logged as failed although it was loaded (0.7.1).

## [0.7.3] - 2026-12-17 (beta)

### Fixed
- **`reset_on_death` did not reset a `count_earlier` quest that was not taken yet** (#29). Such a quest counts what
  the game's statistics already know (meals eaten, for example), and those numbers stay after a death. Now a death
  is remembered: a quest with both `count_earlier` and `reset_on_death` counts only what came after the player's last
  death, in the quest book, when it is taken, and in the server plugin's menu. A quest without `reset_on_death` still
  counts everything. The numbers of the death are kept in `progress.json` (`deathBase`), on the plugin in the
  player's file.

### Tested
- The steps of #29 played by a real client on 12 builds from Fabric 1.17 to 26.3, on all three loaders: a locked
  quest shows 3/6 apples eaten before, 0/6 after dying, 1/6 after one more; taken, it starts at 1/6, while the same
  quest without `reset_on_death` counts all 4. Dying with the quest taken still sets it back to zero, and given up and
  taken again it counts nothing from before the death. `progress.json` keeps the numbers and the mod reads them back.
- The server plugin on Paper 1.21.11: the same steps in the quest menu and with `/quest progress`, and the player's
  file keeps the numbers.

## [0.7.2] - 2026-12-12 (beta)

The first beta of the 0.7 line: the everyday goals were played on every Minecraft version, and two wishes of pack
makers are in.

### Added
- **`/quest check`**: the problems in the quest files, in the game. Everything the log says about quest files since
  they were last read (a file that is no JSON, an unknown field, a `requires` naming no quest, an unknown item, ...),
  8 to a page. Operators are told in the chat when they join and when a `/reload` or a saved quest file brings new
  problems, with a button that lists them. Permission `justquests.admin.check` (operators by default).
- **Category icons, names and order from a pack** (#21): `data/<namespace>/justquests/categories.json` in a
  datapack, or a `"categories"` section in `custom-quests.json` and the files of the quests folder:
  ```json
  { "technology": { "icon": "minecraft:redstone", "name": { "en_us": "Technology", "de_de": "Technik" }, "sort": 1 } }
  ```
  - `icon`: an item shown for the category in the quest book (the headers and the statistics page), no resource
    pack needed. A resource pack's own picture (`icons/categories/<id>.png`) still comes first.
  - `name`: one text, or one per language (the player's language, else `en_us`).
  - `sort`: lower comes first in the book and the chat lists; categories without one count as 0.
  - Every part is optional. The custom files win over the datapacks, part by part. On the server plugin the menus
    use the icon, the name and the order too.
  - `/quest check` names a category that no quest uses (with "did you mean ...?"), an icon that is no item and a
    `sort` that is no number.

### Fixed
- **After `/reload` the quest book kept the old datapack quests** until the player joined again (on every loader and
  version). The players online now get the new list right after the reload.

### Tested
- The everyday goals (collect, have, level, advancement, mine, place, craft, smelt, enchant, use, kill, tame, breed,
  eat anything, eat an item, location, dimension) played by a real client on 32 builds: every Forge build, Fabric
  1.17 to 1.20.5, Fabric 1.21.11 and 26.3, NeoForge 1.20.4, 1.20.6, 1.21.1 and 26.2.
- `/quest check`, the notice to operators and `categories.json` (datapack and custom file, names in two languages,
  icons, order in the book) on 12 builds from Fabric 1.17 to 26.3, on all three loaders.
- The server plugin on Paper 1.21.11: eating anything, "different foods", and the categories in the menu.

## [0.7.1] - 2026-12-12 (alpha)

Found with a modpack of 300 quests (thanks to its author): mistakes in quest files that JustQuests took silently,
and one that could stop a server.

### Fixed
- **On Minecraft 1.21.2 and newer one broken quest file could stop the server from starting** ("Failed to load
  datapacks, can't proceed with server load"): a goal type that no installed mod adds (a typo such as
  `justquests:raft_item`, or a goal of an addon that is missing) or a capital letter in an item id. Now only that
  quest is left out and the log says why, as on the older versions.
- A quest that could only be read in part was logged as "Failed to parse quest" although it was loaded without the
  broken part. The log now says that it is loaded and what was left out.
- **Forge 1.17.1, 1.18 and 1.18.1: JustQuests wrote nothing to the log**, not even its errors (the logging library
  it used doesn't work for mods there). It logs like on every other version now.

### Added
- **The log points at mistakes in quest files**, with the quest's name, after every load and `/reload`:
  - `requires` naming a quest that does not exist, with "did you mean ...?" for a typo or a quest of the same
    name in another folder; a main quest that `"mainQuests": false` hides; a quest that could not be loaded. When
    the quest can never be unlocked that way, the log says so.
  - a `requires` entry that is no quest id (`"justquests;quest"`, a capital letter). Minecraft before 1.20.5 then
    drops the whole `requires` list without a word, so the quest is open from the start; the log says so now.
  - fields that JustQuests does not know (such as `icons` or `ammount`), with the field that was probably meant
  - an `icon` that is not an item
  - unknown items in goals now name the quest, and the log tells when the id is an item tag without `#`
    (`"minecraft:logs"` instead of `"#minecraft:logs"`) or a fluid instead of an item
  - a `group` with only one goal (the goals of a group are alternatives, so a typo in a group name made a goal
    required)
- **`consume_item` without `item`**: anything eaten or drunk counts; with `"distinct": true` that many different
  foods and drinks ("eat 10 different foods"). It works with `count_earlier` too, and on the server plugin.
- **For addons: `count_earlier` for their own goals.** A goal can say what the player did before taking the quest
  (`QuestObjective.countsEarlier()` and `earlier(player)`); a quest with `count_earlier` then counts it and its
  book shows it, as for the eat and drink goals.
- JustQuests Create Addon 0.1.2: `mix_item` and `compact_item` can count fluids (see its own changelog).

## [0.7.0] - 2026-12-12 (alpha)

### Added
- **Minecraft 1.17 to 1.20.5 on Fabric and Forge, every version:** Fabric 1.17, 1.17.1, 1.18, 1.18.1, 1.19,
  1.19.1, 1.19.3, 1.20, 1.20.2, 1.20.3 and 1.20.5, Forge 1.17.1, 1.18, 1.18.1, 1.19, 1.19.1, 1.19.3 and 1.20
  (18 new builds).
- **The quest book, the tracker and the popups on 1.17 to 1.19.4** (Fabric and Forge), which were command-only so
  far.

### Changed
- The quest generator only uses what the JSON library of Minecraft 1.17 offers; the generated quests are the same
  as before (all sample boards are unchanged).

### Notes on the oldest versions
- Minecraft before 1.18.2 has no biome tags: a `find_biome` goal with a tag (`#minecraft:is_forest`) never counts
  there, a single biome does. Structures are known only by their kind (`minecraft:village`,
  `minecraft:bastion_remnant`): `minecraft:village_plains` or `#minecraft:village` count for any village, and a tag
  that is not named after one kind never counts.
- Forge 1.17.1, 1.18, 1.18.1, 1.19 and 1.19.1 have no grindstone event: a `grindstone_item` goal counts when the
  result is taken out (seen once per tick).
- Forge 1.17.1 and 1.18 have Forge's old permission system: LuckPerms gets each node the first time it is asked.
- On 1.17 to 1.19.4 the book's font (`justquests:book`) is a copy of that version's default font, since fonts can
  only point at another font from 1.20 on: a resource pack that changes the game's default font changes the book
  there only if it also brings `assets/justquests/font/book.json`.

## [0.6.6] - 2026-12-07

The release of 0.6.4 (alpha) and 0.6.5 (beta) - nothing was reported against them. The quest chains were tried
in the game once more on Fabric 1.21.11 and 26.3, NeoForge 1.21.1 and 26.2 and Forge 1.20.1: the next part stays
locked until the part before is done, then the chat says it is unlocked with an Accept button, and it is never
taken by auto-accept. No code changes since 0.6.5. Everything new since 0.6.3, in short (the details are in the
two entries below):

### Added
- **Quest chains on the generated board** (0.6.5): now and then 2 or 3 quests of one theme, such as *Lumber Saga
  I*, *II* and *III*, each unlocked by the one before; the parts get longer, the last one pays half as much again.
  A chain takes one place on the board, its later parts come on top. `generatorQuestChains` (the plugin:
  `generator.questChains`) turns them off.
- **New kinds of generated goals** (0.6.5): statistics (jump, walk, sprint, swim, boat, elytra, sleep, note
  blocks, cake, bells), right-clicking mobs (shear, milk, brush, talk to villagers) and blocks (composter,
  beehive) and the anvil; quests for newer content (trial chambers, the crafter, bundles, wolf armor, the pale
  garden, the spring drop, happy ghasts) where the game has it.
- **Quest files get the new fields by themselves** (0.6.4): after an update every quest in the quest files gets
  the fields it doesn't have yet as `null`, with a backup, a check of every changed file and `/quest fields` for
  operators; settings in `questFileFields`.

### Changed
- **Generated quests read better** (0.6.5), in all 5 languages: better grammar, hints only where they fit, recipes
  as "Recipe: ...", short lead-ins, fewer awkward titles.

### Fixed
- Pack Discord: in singleplayer the badges are sent while the game is paused (0.6.4).
- The plugin reads `null` in a quest file as "not set" (0.6.4).

## [0.6.5] - 2026-12-04 (beta)

The beta of 0.6.4: the quest fields were reviewed once more, and the generator writes better quests, knows more
kinds of goals and makes quest chains.

### Added
- **Quest chains on the generated board.** Now and then the board holds a chain of 2 or 3 quests of one theme,
  such as *Lumber Saga I*, *II* and *III*: each part is unlocked by the one before, the parts get longer, and the
  last one pays half as much again. The steps go forward where they can (gather, then smelt, then craft, then
  use) and never back (red sandstone comes before smooth red sandstone, not after it); the next step of the same
  thing, such as iron ore and then iron ingots, is picked more often. The chain takes one place on the board - its later parts are locked follow-ups on top, so players still
  see as many open quests as before.
  - A chain somebody started stays on the board through up to 3 new boards and through `/quest reroll`, so it can
    be finished; a chain nobody touched leaves with its board, and so does a finished one.
  - With first come, first served (`generatorExclusiveClaims`) the next part belongs to the player who finished the
    part before it.
  - The next part is never taken by auto-accept: the chat says it is unlocked with an Accept button, and taking it
    goes through the board like any generated quest.
  - `generatorQuestChains` (default `true`; the plugin: `generator.questChains` in `config.yml`) turns them off.
- **New kinds of generated goals** (on every version, mod and plugin): statistics (jump, walk, sprint, swim,
  climb, go by boat, ride a horse, glide with elytra - distances in blocks -, sleep in a bed, play note blocks,
  eat cake, ring bells), right-clicking mobs (shear sheep, milk cows and goats, get stew from mooshrooms, brush
  armadillos, talk to villagers), using blocks (fill a composter, bottle honey) and the anvil (repair, rename).
- Generated quests for newer content where the game has it: trial chambers (breeze rods, wind charges, trial
  keys), the crafter, bundles, armadillo scutes and wolf armor, the pale garden (pale moss, resin), the spring
  drop (firefly bushes, leaf litter, cactus flowers) and happy ghasts (dried ghasts, harnesses).

### Changed
- **Generated quests read better**, in all 5 languages: "a pair of iron boots", "3 bowls of mushroom stew", "a
  slice of cake", "once" and "twice", one thing named in the singular ("Cull the Witch"); a hint only where it
  fits (which pickaxe only for goals that need one, "at night" only for drops, no place named twice); what a
  crafted thing is made of as "Recipe: ..."; short lead-ins for quests with one goal ("Supplies are running low:
  ..."); a few awkward titles are gone.

### Fixed
- Quest fields (0.6.4), found in a second review: only changed files are kept in memory while writing; a quest
  file saved by someone else while JustQuests worked on it is left alone; an empty `backup` folder that was there
  before stays; only files ending in `.json` (as the quest loaders read them) are touched.

## [0.6.4] - 2026-12-02 (alpha)

### Added
- **Quest files get the new fields by themselves.** The first time a world (or the plugin) starts with a new
  JustQuests version, every quest in the quest files gets the fields it doesn't have yet, each as `null`
  (`"count_earlier": null`). `null` means "not set", so nothing changes until you fill one in - quest makers see
  every field they can use without rewriting their files after an update.
  - Which files: every `.json` in the quests folders, sub-folders too: `<world>/justquests/quests/` (the plugin:
    `plugins/JustQuests/quests/`) and the quests folder of each datapack folder in the world's `datapacks/`
    (`data/<namespace>/justquests/quests/`). Never files in jars or zips, never quests of the generator.
  - Only text is added after the last field of each quest; order, spacing, line endings and comments stay as they
    were. A file that can't be read safely is left alone (the log says which), and so is a file over 16 MB.
    Tested with 20 000 quests in 5 000 files at once (one of them with 15 000 quests): about 10 seconds at the
    first start after the update; a normal pack takes a blink.
  - Before it writes, everything in that quests folder is copied to `backup/<version>_<time>/` inside it. Then each
    changed file is read again and must read exactly like before (apart from the nulls), and every quest in it must
    still load - or the file is put back. When everything is fine, the backup is deleted after 3 days; otherwise it
    stays. The quest loaders never read these backup folders.
  - `/quest fields` (operators) does it any time, for example for new files.
  - Settings in `config/justquests.json` (the plugin: `config.yml`), section `questFileFields`, added there
    automatically: `enabled` (after updates), `quest` (the quest's own fields, on), `goals` and `rewards` (also the
    fields of each goal and reward, off) and `skip` (field names never to write).

### Fixed
- **Pack Discord:** in singleplayer the badges went to the Discord only after the quest book was closed, because a
  paused game doesn't tick. They are sent while the game is paused now.
- The plugin reads `null` in a quest file as "not set" too (the mod already did).

## [0.6.3] - 2026-12-02

The tested version of 0.6.2: the pause in singleplayer (#27) and `count_earlier` (#28) were tried in the game on
Fabric 1.21.11 and 26.3 and NeoForge 1.20.6, 1.21.1 and 26.2, the plugin on Paper 1.21.11.

### Changed
- **`count_earlier` shows in the quest book before the quest is taken** (#28): a quest that is still locked or not
  accepted yet shows what the player already ate and drank, with the line "Already counts what you ate and drank
  before." The numbers follow along while the player eats. The plugin's quest menu shows them too.

### Fixed
- A repeatable quest with `count_earlier` was done again the moment it was accepted again, because the statistic
  still held everything from before. Only the first time counts what came before now; a repeat starts at zero.

## [0.6.2] - 2026-12-01 (beta)

### Added
- **The quest book pauses the game in singleplayer** (#27), like the advancements screen. Turn it off with the
  new **Pause the game in singleplayer** box on the book's start page, or with `pauseGame` in
  `config/justquests-client.json` (a modpack can ship that file). A world opened to LAN and a server never pause.
  On a small page with a long translation, the "Ready to accept" line steps aside so it never runs into the
  Accept all button.
- **`count_earlier` for quests** (#28): with `"count_earlier": true` a quest counts what the player did before
  accepting it, so foods eaten before a quest unlocked count at once. Works for the eat and drink goals
  (`consume_item`), from Minecraft's "Times Used" statistic: a `distinct` goal ("eat 10 different foods") counts
  every food already eaten, a normal one how many were eaten. Left out it is `false`, as before. A goal with a
  potion, enchantment or name filter starts at zero (the statistic can't tell those apart), and so do team
  quests. For food that can also be planted (carrots, potatoes, berries) the statistic counts planting as well.
  Mod and plugin.
- **Badges as roles on your own Discord** (mod and plugin): a modpack or a server connects to the new
  **JustQuests bot** on its own Discord. Add the bot and get a token in the bot's panel, then put it into
  `config/justquests/discord-pack.json` (`{"token": "jqp_...", "enabled": true}`; a modpack ships that file, the
  plugin reads `plugins/JustQuests/discord-pack.json`) or type `/quest discord setup <token>` (operators and the
  console; `/quest discord setup off` turns it off).
  - Players link with the code of `/justquests link` on that Discord: `/quest discord link P-XXXXXX`. A player can
    be linked to the JustQuests Discord as well; `/quest discord status` shows both and `/quest discord unlink`
    removes both.
  - The pack's own badges go to the Discord's admins for approval and then become roles there. Badges made in the
    bot's panel come to the game by themselves and can be given by quests like any badge.
  - The token is bound to the pack's namespaces (those of its datapack quests and badges; without a datapack those
    of `custom-quests.json` and the quests folder). It may be in a published modpack: it only works for that pack.
  - Nothing is sent without a token. With one: at the start the pack's namespaces and its quest and badge ids; for
    linked players their name, UUID, their badges of the pack, how many quests they finished and whether they play
    with cheats (creative or spectator mode, commands in singleplayer) - the Discord's owner decides whether those
    count.
  - `/quest badges` shows operators whether the bot accepted the pack and what the Discord said about its badges.
  - New permission node `justquests.admin.discord` (operators) for `/quest discord setup`.

### Docs
- The **JustQuests Christmas pack** (a resource pack with a Christmas look for the quest book, the tracker and the
  popups) is linked from the README and the wiki.

## [0.6.1] - 2026-11-20

### Changed
- **The server plugin comes as one jar per server type:** `JustQuests-plugin-<type>-<range>-<version>.jar`
  for Bukkit, Spigot, Paper, Purpur, Leaf, Leaves and Folia, each for 1.19 - 1.20.6, 1.21 - 1.21.11 and 26.x.
  - **Folia** is supported now: the plugin uses Folia's region and entity schedulers there, and its events,
    commands, timers and placeholders take one lock, so the quest data is never changed by two region
    threads at once. Rewards, fireworks and next-tick checks run in the region of the player or block.
  - On plain Bukkit (CraftBukkit) the plugin did not start at all: the BungeeCord chat components it uses come
    with Spigot and Paper only. The Bukkit jar brings them along and sends its messages, buttons included, as
    the game's own `tellraw`.
  - Each jar knows its type. On another kind of server the log says which jar to take; a Spigot or Paper jar
    on plain Bukkit stops with that message instead of an error.
- **Abandon asks first:** in the quest book, the first click turns the button into a red "Really?", a
  second click within three seconds abandons the quest. One click by mistake costs nothing now (handed-in
  items of a delivery quest were gone with it). The plugin's quest menu already asked twice.
- The badges Daily Grinder and Team Player are not shown in the mod until it has daily quests and community
  goals; nobody could earn them yet. The plugin has both and gives them.

### Fixed
- **Progress is never lost to a broken file:** a `progress.json` that could not be read (a typo made by hand,
  a cut-off file) started empty and was overwritten at the next save. Now such a file is kept as
  `progress.corrupt-<time>.json` first, and the same goes for the team files, `settings.json`, the Discord
  links and every data file of the plugin (which even deleted an unreadable player file). All of them are
  written through a temp file, so a crash in the middle never breaks them.
- `settings.json`: a value of the wrong type no longer sets every setting after it back to its default.
- `submit_item`: items were taken for a goal that no longer needed them - the alternative of a group that
  was already done, or a goal of a quest the goal before it had just finished, which lost the items. Worn
  armor is never handed in.
- `brew_potion` counted any potion put into a brewing stand and taken out again, water bottles too. Only
  what the stand really brewed counts now.
- `stat`: an unknown statistic (`minecraft:jumps`) makes the quest invalid with a line in the log instead of
  never counting. Plugin: 23 statistics never counted, `minecraft:play_time` among them, because Bukkit
  names them differently.
- A quest file in the `quests` folder may have any name now, spaces and umlauts too (`Meine Quest.json` is
  `justquests:meine_quest`).
- NeoForge 1.20.6 and newer: picking up part of a stack (with a full inventory) counted the whole stack for
  `collect_item`, and the rest again later.
- Farmer's Delight before 1.3: meals taken out of the cooking pot window and food cooked on the stove never
  counted.
- Plugin: the badges Daily Grinder (a week of daily quests in a row) and Team Player (helping a server goal)
  were listed but never given. A death another plugin cancelled no longer counts.
- An item id of a mod that is not installed is named once in the log (its goals can never count).

## [0.6.0] - 2026-11-15 (beta)

### Fixed
- **A custom quest with a broken objective** (a count written as text, for example) was kept without
  that objective. Left with none, it was done the moment it was accepted, rewards included. Now such
  a quest is skipped with a line in the log that says why, in `custom-quests.json` and datapacks alike.
- **Big quest lists on servers:** the quest list went to each player as one text of at most 1 MiB, so
  a pack with very many or long quests could not be sent. It is packed now (about a tenth of the
  size); a list too big even packed leaves the book empty with a clear log line instead of failing.
- **NeoForge and Forge:** JustQuests no longer has to be on both sides. A player who has it can join
  a server without it, and a player without it can join a server with it and use `/quest` in the chat
  (no quest book, tracker or popups for them), as on Fabric.
- After `/quest admin reset`, every quest the player had finished came back as a "new quest" popup.
- Popups still waiting when a player left a world or server showed up in the next one, and on
  NeoForge and Forge the quests of the next world could come up as "new quest" popups.
- NeoForge and Forge: the sound for accepting or abandoning a quest in the book plays at once, not
  only after the book is closed (as on Fabric).
- The tracker could cover most of the screen with many tracked quests on a small window. It now
  takes at most 45% of the screen's height: quests that don't fit are counted in a "+N more quests"
  line, and a single quest that is still too tall shows fewer goals. Resource packs can change the
  share with `max_height` in `tracker/settings.json`.
- Resource packs:
  - An animated tiled background, tracker frame or stretched background (`.png.mcmeta`) now plays.
    Frames have the size the `.mcmeta` gives (`width`, `height`), else they are square, as in
    Minecraft. A stretched background no longer shows the wrong frame count after the window changes.
  - The tracker box is wide enough for a fixed-width progress bar, and the tracker keeps its own
    `track.png`/`fill.png` when the book has step pictures.
  - `offset[0]` now moves a popup in the `top_center` or `bottom_center` corner sideways.
- The mod's `pack.mcmeta` claimed one old format, so some versions called the mod's resources
  incompatible in the log. It now names the formats each version takes.
- A very long quest title takes at most three lines on the quest page (with "..."), so the goals
  stay in sight.
- **Quest icons with properties** (#26): when the game can't read an icon's properties, the book now
  shows the creative-inventory variant whose values they name (for example Automobility's crop
  harvester), instead of the first variant, and the log says once why they could not be read. An icon
  worked out before the world was there is no longer kept.

### Added
- **Badges.** Players earn badges and keep them:
  - **Built in:** First Steps (first quest), Quest Rookie (10 quests), Adventurer (50), Quest Master (100),
    Legend (500) and Chapter Hero (every quest of a category with at least 3 quests). Each has its own medal
    picture and a name in all five languages. Players who did those quests before get them when they join.
    Daily Grinder and Team Player come with daily quests and community goals.
  - **Your own badges:** a datapack defines them in `data/<namespace>/justquests/badges/<id>.json`, a world
    in the `"badges"` section of `custom-quests.json`. They are given by the new reward
    `{ "type": "justquests:badge", "badge": "<id>" }`.
  - **In the quest book:** a new page (medal button in the title bar) shows every badge, how to earn it and
    when it was earned. A click puts its sign before your name.
  - **Before the name:** the sign of the newest (or chosen) badge stands before the player's name in the
    chat and in the tab list. Every player sees it, also without the mod. It can be turned off with
    `"badgeInName": false`; in the plugin, chat plugins can place it with `%justquests_badge%`.
  - **Commands:** `/quest badges`, `/quest badges show <badge|none>`, `/quest admin badge give|take <player> <badge>`.
- **Badges as roles on the JustQuests Discord** (opt-in): `/quest discord link <code>` with the code of
  `/justquests link` on the Discord. Each badge then becomes a role there (no rights). Nothing is sent
  before a player links, and then only their Minecraft name, UUID and badges; the mod holds no token or
  secret. A link holds for every world of a game or server (singleplayer too). `/quest discord unlink`
  removes it again. Server owners can turn it off with `"discordLink": false`. Badges of a quest pack
  (with `"discord": true` and a `justquests/pack.json`) are sent to the Discord owner once for approval,
  also when they are added while the game runs (`/quest reload` or a changed `custom-quests.json`).
- **Nine new objective types** (mod and plugin):
  - `submit_item`: hand items in; they leave the inventory. The quest page has a "Hand in" link under
    the goal, `/quest progress` a `[Hand in]` button (also for players without the mod), and the plugin's
    quest menu takes a click on the goal. `/quest submit [quest]` does the same. Part of the items can be
    handed in now and the rest later.
  - `fish_item`: catch things with a fishing rod; `item` (optional) checks the catch.
  - `trade_villager`: trade with a villager or the wandering trader. `item` (what you get; then the items
    count) and `profession` (`minecraft:librarian`, `minecraft:wandering_trader`, ...) are optional.
  - `brew_potion`: take potions out of a brewing stand. `potion` (`minecraft:swiftness` also counts its
    long and strong forms) and `item` (a splash potion, for example) are optional.
  - `stat`: raise a statistic of the statistics screen (`minecraft:jump`, `minecraft:walk_one_cm`,
    `minecraft:play_time`, `minecraft:sleep_in_bed`, ...). Only what happens after taking the quest
    counts; distances count in blocks and times in minutes.
  - `interact_entity`: right-click a mob (shear a sheep, milk a cow), optionally holding an `item`.
  - `use_block`: right-click a block (ring a bell, open a chest), optionally holding an `item`.
  - `find_structure` and `find_biome`: stand in a structure or biome, by id or `#tag`
    (`#minecraft:village`, `#minecraft:is_forest`). A structure counts within its area and at most 4
    blocks from one of its parts (a village's road, a roof). With a `count` above 1 each must be a
    different one: three villages, ten biomes.
- **Farmer's Delight built in** (#22): with Farmer's Delight installed (NeoForge, Forge, or Farmer's
  Delight Refabricated on Fabric), three more objective types count; without it they simply never do.
  - `cut_item`: cut items on a cutting board; `item` (what is cut) and `tool` (a knife, an axe, shears)
    are optional. What the board makes also counts for `craft_item`.
  - `cook_item`: cook meals; `item` and `via` are optional. `via` is `cooking_pot` (taken out of the pot's
    window or served into a bowl), `skillet` (placed or in the hand), `stove` or `feast` (a serving taken
    from a feast). Cooking pot meals also count for `craft_item`. The player who put the food on a stove
    or skillet gets the credit when it is done.
  - `rich_soil`: organic compost the player put down turns into rich soil.
- **Quest generator:**
  - It now also makes fishing, trading, brewing, delivery (hand in), biome and structure quests. With
    Farmer's Delight it adds cutting board and cooking quests. Titles and texts come in all five
    languages.
  - **Finer progress:** besides the Nether and the End, the generator looks at what the players have
    reached (a quarter of those online). Iron gives the iron-level content its full weight and diamonds
    the diamond-level content, also on a young world. Trading, enchanting and brewing quests stay rare
    until someone has traded, enchanted or brewed. The plugin's generator does the same.
- **More quest files:** besides `custom-quests.json`, every `.json` in `<world>/justquests/quests/` is read,
  in sub-folders too and with any name, so big quest lists can be split up. A file written like
  `custom-quests.json` can hold many quests (and `badges`/`pack`); a file that is a single quest gets its
  path as id (`quests/mining/iron.json` is `justquests:mining/iron`). They reload by themselves when
  saved. The plugin reads `plugins/JustQuests/quests/` the same way (single-quest files kept working).
- Resource packs can set the colours that were fixed: `search_text`, `search_hint`, `radio`,
  `radio_border`, `radio_dot`, `scrollbar_track`, `scrollbar_thumb` and `separator` in
  `quest_book/settings.json`.
- The self-test checks that a big quest sync is packed.
- The [example datapack](docs/example-datapack) has an example quest for every new objective type.

## [0.5.3] - 2026-11-14

### Fixed
- **Blank quest icons** (#26): items that only get their picture from a property, such as
  Automobility's front attachments and automobiles, showed an empty icon. Now:
  - `icon` can carry properties the way `/give` writes them, so a quest shows exactly the variant
    it means: `"icon": "automobility:front_attachment[automobility:automobile_part=\"...\"]"`.
    On versions before 1.20.5 the properties are NBT, as in `/give` there.
  - An item the creative inventory lists only as variants, never plain, is shown as its first
    variant. Such icons now have a picture without any change to the quests.
  - The plugin shows the plain item for an icon with properties.

### Changed
- **Goal lines read naturally with every filter** (#25), in the mod and the plugin:
  - Anvil: "Combine Diamond Sword with Enchanted Book (Sharpness I)": the enchantments the result
    needs come last, behind the item that brings them, and are not said twice when `with` asks for
    the same ones.
  - Renaming at an anvil: "Rename Diamond Sword to "Excalibur"".
  - `enchant_item`: "Enchant Diamond Pickaxe with Efficiency II" (at an anvil: "... at an anvil").
  - A name filter reads "Diamond Sword named "Excalibur"".
  - Potions use the game's own names: "Potion of Swiftness II", "Splash Potion of Healing" instead
    of "Potion (strong swiftness)".

## [0.5.2] - 2026-11-13

### Added
- **Anvil and grindstone goals** (requested on GitHub, #25). Mod and plugin, on every version:
  - `justquests:anvil_item` counts results taken out of an anvil: enchanting with a book, combining
    two items, repairing or renaming. `item` checks what comes out (with an item filter also its
    enchantments), `with` what lay in the right slot, so "combine a diamond axe with an enchanted
    book" is `"item": "minecraft:diamond_axe", "with": "minecraft:enchanted_book"`. Both are optional.
  - `justquests:grindstone_item` counts results taken out of a grindstone. `item` checks what comes
    out; `"disenchant": true` counts only when enchantments came off.
  - `enchant_item` can set `"via"`: `"table"` (the default, as before), `"anvil"` (a result taken
    out of an anvil with a new or higher enchantment than the item put in) or `"any"`.
- `craft_item` now also counts the **smithing table** (a netherite upgrade, a trim), the **loom** and
  the **cartography table**, as it already counted the stonecutter.
- The quest book shows the new goals in words, such as "Combine Diamond Axe with Enchanted Book" or
  "Disenchant Diamond Sword", in all five languages.

## [0.5.1] - 2026-11-11

### Fixed
- **Auto-accept on the first join** (#23): quests that are open from the start were never accepted
  by themselves, only quests unlocked by finishing another one. Now, on a player's first join and
  when they turn auto-accept on, every open quest is accepted, as "Accept all" would (team and
  generated quests stay out). One line in the chat says how many. Mod and plugin.
- **Popups and the tracker behind a minimap** (#24): with JourneyMap, Xaero's Minimap, FTB Chunks,
  VoxelMap or Map Atlases, the popups and the tracker now move below the map when they share its
  corner (top right for JourneyMap, FTB Chunks and VoxelMap, top left for Xaero's and Map Atlases),
  instead of being drawn under it.

### Added
- The quest field `"auto_accept": false` keeps a quest out of auto-accept: it is never accepted by
  itself, also not when the quest before it is done. The chat offers its Accept button. Mod and
  plugin.
- **Place the popups anywhere:** a new button in the quest book's title bar. Click it, then click
  on the screen where the popups should appear; a right click goes back to the automatic place, Esc
  back to the book. The place is kept per screen edge, so it holds when the window or the GUI scale
  changes. Resource packs can restyle the button (`buttons/popup_normal.png`, `popup_hover.png`)
  and move it (`buttons.popup` in `quest_book/settings.json`; by default left of the stats button).

## [0.5.0] - 2026-11-09 (beta)

### Added
- **Resource packs can restyle JustQuests** (requested on GitHub, #21). On every version with the
  quest book (1.20.1 to 26.3), a pack in `assets/justquests/` can change:
  - the quest book (`textures/gui/quest_book/book.png`), its quest rows, group headers, the line
    between rows and the progress bar, which can also be a picture per step (`state_1.png` to
    `state_100.png`);
  - every button and its states (`buttons/`), the small symbols (`icons/glyphs/`), an icon for any
    category (`icons/categories/<id>.png`) and a picture for any quest (`icons/quests/<namespace>/<path>.png`);
  - the tracker, with a picture that stretches like a frame and an optional progress bar per goal;
  - places, colours, text shadows and the background behind the book, in one `settings.json` per
    folder;
  - the font of the book, the tracker and the popups (`font/book.json`);
  - a sound for every moment: `justquests:quest.complete`, `quest.accept`, `quest.abandon`,
    `quest.unlock`, `reward.claim`, `goal.progress`, `goal.complete`, `book.open`, `book.close`,
    `book.page`, `book.click` and `popup.show`. The ones without a sound so far are empty, so a pack
    can add one.
  Pictures may be HD (a whole multiple of their size) and animated with a `.png.mcmeta`. Packs with
  the old picture names (`window.png`, `button_claim_normal.png` …) keep working.
- **Popups** for a completed quest ("Quest completed!", or how to claim the reward) and for a newly
  unlocked quest. Players can turn them off with a new box on the quest book's overview page.
- An **example resource pack** in `docs/example-resourcepack` that uses every feature.

### Changed
- Clicks in the quest book now play the normal button click (`justquests:book.click`).
- Players with JustQuests hear the completion sound as `justquests:quest.complete`. By default it is
  the same challenge sound as before; players without the mod still hear the vanilla sound.

## [0.4.8] - 2026-11-09

### Added
- **Required quests are links:** a locked quest's page lists every quest it still needs, one per
  line. A click opens that quest. If needed, the book clears the search, opens the folded group and
  turns to the right page. (Requested on GitHub, #20.)

### Fixed
- With a resource pack that draws a boss's name as a picture, such as Enhanced Boss Bars, the goal
  "Kill 1 Ender Dragon" showed the whole boss bar. The quest book and the tracker now show the name
  without the picture, in the player's language. (#19)

## [0.4.7] - 2026-11-08

### Fixed
- The combat category icon sat too high and a little to the left. It is now centered like the other
  icons. (#17)
- A goal to visit a modded dimension showed its id, such as "Visit stellaris:moon". It now shows a
  name made from the id, "Visit Moon". A resource pack can set a better name with the key
  `justquests.dimension.<namespace>.<path>`, for example `justquests.dimension.stellaris.moon`
  (Minecraft 1.19.4 and newer). Mod and plugin. (#18)

## [0.4.6] - 2026-11-01

### Added
- **Ready for addons:** other mods can add objective types with `QuestObjective.register`. The first
  one is the **JustQuests Create Addon**, with goals that count what Create's machines really make,
  such as "Press Iron Sheet". It is a separate download, so JustQuests itself stays small and still
  doesn't need Create. (Requested on GitHub, #15.)

### Changed
- A client without an addon the server has no longer sees an empty quest book: only the quests that
  use the addon's objectives stay off it.

## [0.4.5] - 2026-10-31

### Added
- **`have_item`:** a new objective that counts what the player has in the inventory, wherever it came
  from - a machine of another mod (Create, Mekanism and so on), a chest or a trade. The most the
  player has held at once counts, and the progress does not go back. Mod and plugin. (Requested on
  GitHub, #15.)
- **`label` on objectives:** any objective can bring its own goal text, as a string or a per-language
  map, for example "Press Iron Sheets". The quest book, the tracker and the chat show it instead of
  the generated goal line. Mod and plugin. (Requested on GitHub, #15.)

### Fixed
- Abandoning a quest showed its id in the chat ("Abandoned quest: justquests:mining/iron") instead of
  its title. (Reported on GitHub, #14.)

## [0.4.4] - 2026-10-29

### Added
- **Alternative objectives: `group`.** Objectives with the same `"group"` are alternatives, and one
  of them is enough: "craft a Standard Backpack **or** find any backpack". Objectives without a
  group are all still needed, so both can be mixed in one quest. The quest book, the tracker,
  `/quest list` and `/quest progress` show "- or -" between them. Mod and plugin. (Requested on
  GitHub, #10.)
- **Unlocked quests start by themselves.** When a finished quest unlocks others, they are accepted
  at once, with a line in the chat. Players who would rather choose turn it off with
  `/quest autoaccept off` or the box on the quest book's start page; they get the new quest in the
  chat with an Accept button instead. Server owners set the default with `autoAccept`. Team quests
  only get the button. Mod and plugin. (Requested on GitHub, #12.)
- **Accept all:** `/quest accept all` and an "Accept all" button on the quest book's start page
  take every quest that is available (not team quests and generated quests). Mod and plugin. (#12)
- **Fold groups in the quest book:** a click on a category's (or status group's) header folds it,
  so the next category is right there; an arrow shows which groups are folded, and the book
  remembers them. A search still finds quests in folded groups. (Requested on GitHub, #11.)
- A second click on the selected quest goes back to the book's start page.

### Changed
- The scroll bar of a long quest page is easier to see: a dark track with a light thumb that
  shows where the page is. A click on the track jumps there. (Requested on GitHub, #6.)

### Fixed
- `gain_advancement` goals showed the advancement's id ("Earn advancement mypack:story/let_me_go")
  instead of its title. They show the title now ("Earn advancement Please Let me go!"), also on
  servers, and the id made readable for an advancement without a title. Mod and plugin. (Reported
  on GitHub, #13.)
- The example datapack (`docs/example-datapack`) was shown as incompatible on Minecraft 26.x: its
  `pack.mcmeta` now names the newer `min_format`/`max_format` fields as well. It has a new
  example, `ex_group`.

## [0.4.3] - 2026-10-28

### Fixed
- Quest book on Minecraft 1.21.6 and newer (Fabric 1.21.6 - 26.3, NeoForge 1.21.6 - 26.2): the
  game crashed as soon as the book opened ("Can only blur once per frame") while the menu
  background blur was on, which is the default. Since 1.21.6 Minecraft draws the blurred
  background itself, and the book drew it a second time. Setting "Menu Background Blur" to 0 was
  the workaround. (Reported on Discord.)
- Quest book on the same versions: the window, buttons and rows were drawn as black boxes
  reaching to the top-left corner of the screen instead of the book's textures.
- Quest book on Minecraft 26.3 (Fabric): clicks did nothing. 26.3 reads the mouse through SDL,
  where the left button is 1 instead of 0.

## [0.4.2] - 2026-10-25

### Added
- **Soft requirements: `requires_min`.** Next to `requires`, a quest can say how many of those
  quests must be done first: `"requires": [16 quests], "requires_min": 12` unlocks as soon as any
  12 of them are done. The quest book shows "Needs 12 of 16 quests (5 done)". (Requested on GitHub.)
- **`reset_on_death`:** a quest with `"reset_on_death": true` loses its progress when the player
  dies (a team quest: when any member dies). The quest book and `/quest list` say so, and the
  player gets a message when it happens. (Requested on GitHub.)
- **Every kind once: `"distinct": true`** on an objective counts each kind of item, block or mob
  only once - `consume_item` with `"item": "#c:foods"`, `"count": 10` and `"distinct": true`
  needs 10 different foods. The goal reads "(all different)". (Requested on GitHub.)

### Changed
- A quest without rewards is simply done when it is finished: no Claim button and no "Rewards
  received" for nothing to claim. Mod and plugin.
- The examples in a new `custom-quests.json` are only an explanation now: their keys start with
  `_`, so they no longer show up as quests. Copy one and remove the `_` to use it. Files that
  already exist stay as they are. (Reported on GitHub.)

### Fixed
- Fabric: `collect_item` didn't count items picked up from the ground when the whole stack went
  into the inventory (only a part taken by a nearly full inventory counted). NeoForge, Forge and
  the plugin were not affected.
- The `loot_table` reward gave nothing on every version (the loot was rolled without the player,
  which the game refuses; the server log showed "Loot-table reward failed"). Mod only; the plugin
  was not affected.
- `gain_advancement` counts an advancement the player already had before taking the quest. Before,
  such a quest could never be finished. Mod and plugin.
- Quest book: quests added to or changed in `custom-quests.json` while the world runs show up in
  the book at once (the file reloaded by itself, but the book only got the new list after a
  rejoin or `/quest reload`).
- Quest book: a quest page with a long description or many objectives scrolls with the mouse
  wheel instead of cutting the rest off. (Reported on GitHub.)
- Quest book: long objective names (advancements, tags) wrap onto the next line instead of being
  cut off with "...". Reward lines and choice options wrap too. (Reported on GitHub.)
- A quest without rewards no longer shows an empty "Rewards" heading in the quest book or an empty
  "Reward:" line in `/quest list`. (Reported on GitHub.)

## [0.4.1] - 2026-10-23

### Added
- **Settings for every world: `config/justquests.json`.** Any key of a world's `settings.json`
  set there applies to every world of the game or server and wins over the world's own file, so a
  modpack can ship, for example, `"generatedQuests": false`. Commands can't change a key set there
  and say so. The file is created with an explanation on first start. (Requested on GitHub.)
- **Folders are categories:** a quest in a sub-folder of a datapack's `justquests/quests/` (also
  the plugin's `quests/` folder, or a key like `"mining/iron"` in `custom-quests.json`) that names
  no `category` gets the folder as its category - `quests/mining/iron.json` is in "mining". Deeper
  folders only sort the files. (Requested on GitHub.)

### Changed
- `mainQuests: false` (and `/quest mainquests off`) now hides only the 25 built-in quests; quests
  from your own datapacks stay. Before, it hid every datapack quest. Mod and plugin.
- A category without a translation reads in chat as it does in the quest book: "mob_drops" shows as
  "Mob drops".

## [0.4.0] - 2026-10-12

### Added
- **Team quests:** a quest with `"team": true` belongs to a whole team - any member takes it,
  everyone's actions count, the quest book and tracker show the shared progress, and when it is
  done every member gets the rewards like for their own quests (members who were offline when
  they come back). A team is made with
  `/quest team create <name>` (then `invite`, `accept`, `leave`, `kick`, `info`; up to 8 players),
  or a player's scoreboard team (`/team`) counts. Mod and plugin alike; a world moving to the
  plugin brings its teams along.
- **Server plugin for Spigot, Paper and Purpur** (1.19 – 1.21.11 and 26.1 – 26.3, on the plain
  Spigot API; one jar each for 1.19 – 1.20.6, 1.21 – 1.21.11 and 26.1 – 26.3): players join with a
  vanilla client. The quest book is a chest menu (opened with the
  quest book item new players get, or `/quest`, `/quests`, `/jq`), the quest tracker a boss bar.
  It reads the same quests as the mod (built-in, datapacks, `custom-quests.json`, one file per
  quest in `plugins/JustQuests/quests/`), has all objective and reward types, claiming, reward
  choices, the commands and permission nodes, and the five languages; item, block and mob names
  are translated by each player's game. A world played with the mod keeps its progress, custom
  quests and generated board when it moves to a plugin server.
- **The server generator** (plugin): the board of generated quests grows with the players of the
  last 7 days; every player gets personal daily quests; harder weekly quests for everyone; a
  weekly server goal everyone works on together, with the same reward for every helper; and
  better rewards: a choice of three, a lucky bonus, a streak bonus for personal quests, loot on
  weekly quests and goals, a reward multiplier, and money through an economy plugin's command.
- **Plugin extras:** announcements for a new board, new weekly quests and a new server goal, with
  harmless fireworks when the goal is reached; quest givers (`/quest npc set [name]`: the mob, villager
  or armor stand you look at opens the quest book); and PlaceholderAPI placeholders
  (`%justquests_completed%`, `%justquests_tracked%`, `%justquests_goal_percent%` and more).
- **Minecraft 26.1 – 26.3:** Fabric builds for 26.1, 26.1.1, 26.1.2, 26.2 and 26.3, and NeoForge
  builds for 26.1.2 and 26.2 (NeoForge 26.3 follows once it leaves beta). JustQuests now has 43
  builds. Minecraft 26.x needs Java 25.
- **Claim button:** a finished quest now waits with its rewards until you claim them, with the
  Claim button in the quest book, the `[Claim rewards]` button in chat, or `/quest claim <id>`
  (`/quest claim` alone takes every waiting reward). The quest book shows these quests on top
  under "Rewards ready", the HUD reminds you of them, and `/quest progress` and `/quest list`
  mark them too. On Minecraft 1.18–1.19 (no quest book) the chat button and the command do it.
  Server owners who prefer the old way set `"claimRewards": false` in `settings.json`; then
  rewards arrive the moment a quest is finished, as before. A finished generated quest stays until
  its rewards are claimed, also when the generator puts up a new set in the meantime.
- **Choice rewards** (`justquests:choice`): a quest can offer several rewards of which the player
  picks one when claiming: in the quest book by clicking an option, in chat with the `[1]` `[2]`
  buttons, or with `/quest claim <id> <number>`. Quests with a choice always wait to be claimed.
  The example datapack has `ex_choice`.
- **HUD position button** in the quest book's title bar: each click moves the tracker to the next
  corner (clockwise). While you point at the button, the book shows the tracker in its corner.
- **Permissions (LuckPerms & co.):** every command has a node, `justquests.command.<name>` for the
  player commands (everyone by default) and `justquests.admin.<name>` for the operator commands
  (operators by default). Quests can name a `permission`; players without it don't see the quest.
  NeoForge and Forge use their permission API, the Fabric builds bundle fabric-permissions-api.
- **Six more mods for the quest generator:** Applied Energistics 2, Immersive Engineering, Biomes O'
  Plenty, Alex's Mobs, Tinkers' Construct and Ars Nouveau. Botania, Mekanism and the Twilight Forest
  got more quests (more flowers and gear, metal blocks and steel machines, more wood, beetles and
  meef). Every new target was checked against the mods' released jars.
- `settings.json` gets new options added by itself, so owners see them without deleting the file.
- **Generated quests in five languages:** quests from the generator now have their title,
  description and reward message in English, German, French, Spanish and Japanese, and each player
  reads their own game language. Item, block and mob names use the official translations of
  Minecraft and of the supported mods. The built-in quests got Japanese as well.

### Changed
- **Every text is translatable:** the quest book, the HUD, goal and reward names, and all chat
  messages of the commands now come from language files (`assets/justquests/lang/`), with
  English, German, French, Spanish and Japanese included. Each player sees their own game
  language, also on Minecraft 1.18–1.20.1. On 1.19.4 and newer, players without the mod see the
  English text.
- The German, French and Spanish texts of the built-in quests have proper accents and use the
  game's own names (for example the "Acquire Hardware" advancement).
- Loot rewards read "Loot: simple dungeon" instead of the full loot table id; tag goals read
  "any logs"; dimension goals name the vanilla dimensions ("Visit the Nether").
- The Discord welcome no longer talks about voting on the v0.2 GUI.

### Fixed
- **NeoForge 1.20.4:** the mod did not load at all. Its jar only had the newer
  `neoforge.mods.toml`, which NeoForge 20.4 does not read, and it needed Java 21. It now has
  `mods.toml` and runs on Java 17 like Minecraft 1.20.4.
- `/quest generator status` named the wrong Minecraft version on 1.21.11 and 26.x.

## [0.3.5] - 2026-10-04

### Added
- **Minecraft 1.21.11** for NeoForge and Fabric. JustQuests now has 36 builds.
- **Search in the quest book:** with 15 or more quests a search field appears next to the list
  buttons. It looks at titles, categories and goals, so "diam" finds every quest with diamonds.
- **Pin quests to the HUD:** active quests get a pin button next to "Abandon". With pins the
  tracker shows only the pinned quests, without pins the newest ones as before. Finished or
  abandoned quests are unpinned by themselves.
- **Mouse wheel** over the quest list turns the pages.

### Changed
- What a button does now shows next to the "Quests" title while the mouse is on it.

### Fixed
- The "Abandon" button had an x drawn under its label.

## [0.3.4] - 2026-10-04

### Added
- **Quest tracker (HUD):** your active quests and their goals in a small panel in the top-left
  corner, newest first, up to three. Toggle it with **H** (rebindable in Controls) or the new
  button in the quest book. Hidden with F1, F3 and while a menu is open.
- **Sorted quest book:** the list is grouped under headers, either by category ("Combat 1/3")
  or by status (Active, Available, Locked, Completed). A button switches between the two, another
  hides completed quests. Page number between the arrows.
- **Pixel icons:** every quest shows an item icon, in the list and next to its title. It is taken
  from the first goal (the item or block, a spawn egg for mobs, a compass for places and so on),
  or set with the new optional quest field `"icon": "minecraft:diamond_sword"`. Categories and
  states got their own pixel icons in the style of the book.
- **Stats page:** a button in the title bar shows your progress in the book: completed and
  active quests, every category with its count, your first and last completion and, on servers,
  your place on the leaderboard.

### Changed
- Locked quests are now marked in the book: if a quest needs another one first it shows a lock,
  "Needs: <quest>" and a disabled button. Repeatable quests on cooldown show a clock and when
  they are available again.
- The quest book window is 32 pixels wider so titles fit next to the icons.
- Goal lines read "5/8 Mine Iron Ore" instead of "5/8 Mine 8x Iron Ore"; tags read "any logs".
- Book and HUD options are saved in `config/justquests-client.json`.
- A completed quest shows its goals as done and "Rewards received" (rewards are still paid out
  the moment a quest completes; a claim button is planned for 0.4.0). It used to show 0/x.

## [0.3.3] - 2026-10-04

### Added
- **Tags for block and mob goals:** `mine_block`, `place_block`, `kill_mob`, `tame_animal` and
  `breed_animal` accept a tag as well as an id, e.g. `"block": "#minecraft:logs"` or
  `"entity": "#minecraft:skeletons"`.
- **The stonecutter counts as crafting:** `craft_item` now also counts items taken out of a
  stonecutter.
- **More variety in generated quests:**
  - enchanting: "Enchant 3 books", "Enchant an iron sword"
  - using items: throw snowballs, eggs or ender pearls, use bone meal, launch fireworks
  - brewing (Hard, after the Nether): drink a Potion of Swiftness, Night Vision, Fire Resistance,
    Strength or Water Breathing
  - any kind counts: "Mine 32 logs" (any log), "Defeat 10 skeletons" (strays, wither skeletons
    and bogged too)
  - stonecutter crafts: stone brick stairs, chiseled stone bricks, cut copper, and with Create the
    cut granite, diorite, andesite, tuff, limestone and asurine

## [0.3.2] - 2026-10-04

### Added
- **New goal `enchant_item`:** enchant items at an enchanting table, optionally a specific item
  (`"item": "#minecraft:swords"`). An anvil does not count.
- **New goal `use_item`:** use an item a number of times: throw snowballs or ender pearls, apply
  bone meal, look through a spyglass, light a fire, place blocks, mine with a tool. Only uses
  that actually do something count, so spamming right-click does nothing.
- **Item filters:** item goals can ask for more than the item. Write `item` as an object with
  `enchantments` (minimum levels), `potion` or `name` (an anvil name), for example
  `{"id": "minecraft:potion", "potion": "minecraft:swiftness"}`. The same quest file works on
  every Minecraft version.
- **New reward `title`:** a big on-screen title with an optional subtitle and timing
  (`fade_in`, `stay`, `fade_out`), translatable like the other quest texts.
- Example quests for all of it in the example datapack.

### Changed
- The two new goals count Minecraft's own statistics ("Items Enchanted", "Times Used"), so
  they behave the same on NeoForge, Fabric and Forge.
- Removed the old (v1) quest generator code, unused since 0.3.0. Worlds keep their old
  generated-quest file, which the new generator still reads once.

## [0.3.1] - 2026-10-03

### Added
- **See who took a generated quest.** In the quest book, a generated quest another player already
  accepted is greyed out with a lock and says *Taken by Steve* (or *Completed by Steve*); its
  button shows *Taken* instead of *Accept*. Your own one says *Reserved for you*. The book updates
  for everyone the moment someone accepts, abandons or finishes a quest.
- `/quest list` marks generated quests with `[yours]`, `[taken by Steve]` or `[completed by Steve]`,
  and trying to accept a taken quest now names the player who has it.

### Fixed
- **Quest book text on 1.21.6 - 1.21.10.** Minecraft 1.21.6 stopped drawing text without an
  opacity value, which made the titles, descriptions and buttons in the quest book invisible.
- The admin commands `/quest admin reset` and `/quest admin complete` now refresh the player's open
  quest book right away.

## [0.3.0] - 2026-09-27

Generated quests 2.0 — the quest generator was rebuilt from scratch.

### Added
- **Smarter quests.** Every generated quest is checked to be doable on your game version and mod
  set, sized to a sensible amount of play time, and paid with a reward that matches the effort. No
  more "collect 40 apples" or "collect iron ore" (which drops raw iron).
- **More variety.** Ten kinds of objectives — collect, mine, craft, smelt, hunt, breed, tame, eat,
  place and travel — plus themed multi-step quests like *Blacksmith's Order*, *Harvest Festival* or
  *Nether Expedition*. Each description tells you where to look and what tool you need.
- **First come, first served.** A generated quest someone accepted is taken; everyone can hold one
  generated quest at a time. (Both rules can be switched off in `settings.json`.)
- **Difficulty for the whole world:** `easy`, `normal` or `hard` (OP: `/quest difficulty`). Hard
  means longer expeditions, deeper tiers and better rewards.
- **Grows with your world.** Nether and End quests appear once players have been there, and quests
  in the Twilight Forest once players have found a portal.
- **Mod support:** with **Farmer's Delight**, **Create**, **Mekanism**, **The Twilight Forest** or
  **Botania** installed, the board also offers quests for their crops, meals, ores, machines, mobs
  and flowers. Every installed mod gets its turn on the board.
- **Right for your version:** content that your Minecraft version only has behind an experimental
  toggle (for example cherry wood on 1.19.4) never shows up.
- **For admins:** `/quest generator status | explain <id> | preview [n] | stats | release <id>`, new
  `settings.json` keys (`difficulty`, `generatorExclusiveClaims`, `generatorOneActivePerPlayer`,
  `generatorReleaseOnAbandon`, `generatorClaimExpiryHours`, `generatorCycleHours`,
  `generatorCycleAnchorHour`, `generatorModdedShare`, `generatorDisabledProfiles`,
  `generatorAdaptiveBalancing`, `generatorStats`) and optional world overrides in
  `justquests/generator_v2/`.

### Fixed
- **Accepted generated quests are safe.** A quest you accepted stays until you finish or abandon it,
  even when the board rotates or the server restarts (the old generator dropped it on rotation).

### Changed
- Rotation now happens at fixed local times (00:00 and 12:00 by default) instead of 12 hours after
  the last refresh. Existing worlds are migrated automatically; quests you had active from the old
  generator are kept.

[0.3.0]: https://github.com/ErikEdits/JustQuests/releases/tag/v0.3.0

## [0.2.5] - 2026-09-27

Stability update — mainly a Fabric fix, plus lighter multiplayer sync.

### Fixed
- **Fabric: item-pickup mixin targeted a method that doesn't exist** — the
  `collect_item` mixin injected into `Player.take(...)`, but `Player` never
  declares `take()` on any supported version (it is only inherited from
  `LivingEntity`). With the mixin config requiring every injection to find its
  target, this could fail when the class loads. The earlier issue #1 fix only
  made the target unambiguous; it didn't fix this. The mixin now targets
  `LivingEntity.take(...)` (and still only counts server players picking up
  items), on all 17 Fabric versions.
- **Fabric 1.18.2–1.20.4: mixin compatibility level** — these versions run on
  Java 17 but the mixin config asked for `JAVA_21`; it now uses `JAVA_17`.
- **Quest book showed the previous server's quests** — the client cache is now
  cleared on disconnect, so switching servers/worlds never shows stale data.

### Changed
- **Lighter multiplayer sync** — picking up, mining, crafting etc. used to resend
  the *whole* quest list to the player on every bit of progress. Progress,
  accept and abandon now send only the player's progress; the full list is sent
  on join and when the list itself changes (reload, reroll, rotation,
  `/quest mainquests`).

[0.2.5]: https://github.com/ErikEdits/JustQuests/releases/tag/v0.2.5

## [0.2.4] - 2026-09-25

Server owners can now turn the built-in quests off (a community request).

### Added
- **Disable the built-in "main" quests** — a new per-world setting `mainQuests`
  (default `true`) in `settings.json`. When off, the quests bundled with the mod
  are hidden from `/quest list` and the quest book; your `custom-quests.json`
  quests and the generated quests stay. Toggle it in-game with
  **`/quest mainquests on|off`** (OP), which saves to `settings.json` and updates
  everyone live; `/quest mainquests` shows the current state.
- **`/quest reload` re-reads `settings.json`** too, so hand-edited settings apply
  without a restart.

### Fixed
- **Open quest book now refreshes live** — the book cached its quest list when
  opened, so a `/quest reload`, reroll, generator rotation or `mainquests` toggle
  didn't show until you reopened it. It now rebuilds the list when a new sync
  arrives.

[0.2.4]: https://github.com/ErikEdits/JustQuests/releases/tag/v0.2.4

## [0.2.3] - 2026-08-03

Multiplayer sync — the quest book now works on dedicated servers, not just in
singleplayer.

### Fixed
- **Quest book empty on servers** — the book read quest data directly from the
  server-only stores, which only worked through the integrated (singleplayer)
  server. On a dedicated server the client had no data, so the book showed
  "No quests (singleplayer only for now)."

### Added
- **Server → client quest sync** — the full quest list plus the player's own
  progress are serialized (reusing the existing codecs) and sent to the client
  on join, whenever that player's progress changes, and on quest reload/reroll
  and generator rotation. The quest book reads this synced copy, so it works on
  dedicated servers and still in singleplayer (the sync also fires over the
  loopback connection). Rolled out to every GUI version (28 builds:
  NeoForge 1.20.4–1.21.10, Forge 1.20.1, Fabric 1.20.1–1.21.10). The 1.18/1.19
  builds stay command-only.
- **Upload script sets the Modrinth environment** — the local uploader now
  patches the project to Client + Server "required" (both sides) on upload, so
  the environment no longer has to be set by hand.

[0.2.3]: https://github.com/ErikEdits/JustQuests/releases/tag/v0.2.3

## [0.2.2] - 2026-08-03

Crash fix, the quest generator on every version, and a textured GUI.

### Fixed
- **Fabric startup crash** (issue #1): the `PlayerTakeMixin` (collect_item
  pickup) targeted `take` by name only, which is ambiguous on `Player`
  (several `take` overloads) — the mixin refmap ended up without an entry, so
  Fabric couldn't find the target at runtime and the game crashed on launch.
  Now the injection uses the full descriptor
  `take(Lnet/minecraft/world/entity/Entity;I)V`, so it resolves and remaps
  correctly on every Fabric version.

### Added
- **Procedural quest generator on all versions** — a rotating set of
  auto-generated quests (category `generated`), 12h real-clock rotation,
  6-day no-repeat, per-world toggle (`generatedQuests`/`generatedCount` in
  `settings.json`), and `/quest reroll` (OP). Now present on all 34 builds.
- **Textured quest book** — the quest book (key **J**) now renders from the
  JustQuests v2-full texture set instead of vanilla buttons (NeoForge 1.21.1
  first; rolling out to the other GUI versions).

[0.2.2]: https://github.com/ErikEdits/JustQuests/releases/tag/v0.2.2

## [0.2.1] - 2026-07-02

Older-version reach: JustQuests now runs on two 1.20.x versions.

### Added
- **Minecraft 1.20.4 and 1.20.6** (NeoForge). JustQuests now ships for
  **1.20.4, 1.20.6 and 1.21–1.21.10** (13 versions). Same features and the
  interim quest-book GUI (key **J**) as on 1.21.

### Notes
- **1.20.1, 1.19.x and 1.18.x are not supported** — NeoForge only exists from
  1.20.2 upward. Those versions would require a separate Forge (or Fabric)
  port, which isn't planned right now.
- **1.20.2, 1.20.3 and 1.20.5 are not included** — their NeoForge artifacts
  can't be consumed by the current build toolchain (1.20.2 predates the
  required metadata; 1.20.3 and 1.20.5 only have beta builds without it).
- 1.20.4 was backported to the older pre-1.20.5 APIs (DataFixerUpper,
  tick/pickup events, potion-effect registry, loot tables). It builds on
  **Java 17**; 1.20.6 and all 1.21.x build on Java 21.

[0.2.1]: https://github.com/ErikEdits/JustQuests/releases/tag/v0.2.1

## [0.2.0] - 2026-06-21

The GUI update — plus a big reach expansion.

### Added
- **In-game quest book (GUI).** Press **J** to open a quest book: browse
  quests (paged), see a quest's description, objectives with live progress,
  and rewards, and **accept/abandon** with a click. Vanilla-grey styling.
  - This is an **interim** GUI for singleplayer (it reads quest data
    directly). The final design will be chosen by a community Discord poll,
    and multiplayer sync lands with it.
- **Five more Minecraft versions:** 1.21.6, 1.21.7, 1.21.8, 1.21.9, 1.21.10
  (NeoForge) — JustQuests now ships for **1.21 through 1.21.10** (11
  versions).

### Changed
- Build toolchain bumped (ModDevGradle 2.0.78 → 2.0.141) to support the
  newer Minecraft versions.

### Notes
- 1.21.11 is not included yet: its upstream NeoForge package is currently
  broken (produces an empty jar). It'll be added once that's fixed.
- The GUI keybind is unbound-safe and rebindable under Controls → "Open
  Quests".

[0.2.0]: https://github.com/ErikEdits/JustQuests/releases/tag/v0.2.0

## [0.1.12] - 2026-06-21

Content & language pack. Still command-only; the GUI comes in v0.2.

### Added
- **7 new bundled quests** (now 25 total), covering the previously
  unshowcased objective types: `home_builder` (place_block), `craftsman`
  (craft_item), `animal_friend` (tame_animal), `into_the_nether`
  (visit_dimension), `level_up` (reach_level), `prospector` (mine_block +
  a `loot_table` reward), `achiever` (gain_advancement). New categories:
  building, crafting, exploration, challenges.
- **Two more languages.** Every bundled quest now ships in **English,
  German, French and Spanish** (was English + German).
- **Example datapack** in the repo
  (`docs/example-datapack/`) — a ready-to-use datapack with one quest per
  objective & reward type, plus item tags, `mode: any`, a prerequisite
  chain, a repeatable quest and a multi-language quest, with a README.

[0.1.12]: https://github.com/ErikEdits/JustQuests/releases/tag/v0.1.12

## [0.1.11] - 2026-06-21

Bug-fix & maintenance pass. Still command-only; the GUI comes in v0.2.

### Fixed
- **Cancelled actions no longer advance quests.** `place_block`,
  `mine_block`, `kill_mob`, `tame_animal` and `breed_animal` now ignore
  events that get cancelled by claim/protection mods, anti-cheat, totems,
  etc. (they run at lowest priority and skip cancelled events), so quests
  only count actions that actually happened.
- **`/quest stats` could show over 100%** when a player had completed
  quests that are no longer loaded — the completion percentage is now
  capped at 100%.
- **Hardened quest completion** against a quest disappearing mid-tick (e.g.
  a custom-quest reload): it's skipped instead of risking a crash.

### Removed
- The in-game **update notice** added in 0.1.10. Modrinth uploads are one
  version per jar (so players can pick any exact version), which the update
  checker can't compare — it would never fire correctly. Update via the
  Modrinth app as usual.

[0.1.11]: https://github.com/ErikEdits/JustQuests/releases/tag/v0.1.11

## [0.1.10] - 2026-06-20

Stats & feedback. Still command-only; the GUI comes in v0.2.

### Added
- **`/quest stats`** — your personal stats: completed/total (+%), active,
  a per-category breakdown, and your first/last completion date.
- **`/quest leaderboard`** — the server's top 10 players by quests
  completed (names resolved even for offline players).
- **Completion feedback** — a sound and an action-bar toast ("✓ <quest>")
  when you finish a quest. Both toggle in the per-world settings file
  (`completionSound`, `completionToast`).
- **Update notice** — OPs and the singleplayer host get a chat message when
  a newer version is on Modrinth (via NeoForge's built-in version checker
  reading Modrinth's update feed). Toggle: `updateNotice`. Public feed only,
  no tokens or data sent.

### Notes
- Planned for the future server/plugin edition: optional automatic updates
  on server start/restart (default on), with an OP on/off notice.

[0.1.10]: https://github.com/ErikEdits/JustQuests/releases/tag/v0.1.10

## [0.1.9] - 2026-06-20

Server & admin tools. Still command-only; the GUI comes in v0.2.

### Added
- **Admin commands** (OP, permission level 2):
  - `/quest admin view <player>` — see a player's active and completed
    quests.
  - `/quest admin reset <player>` — clear all of a player's progress.
  - `/quest admin reset <player> <id>` — reset a single quest.
  - `/quest admin complete <player> <id>` — force-complete a quest and
    grant its rewards.
- **Completion broadcast.** When a player finishes a quest, a message is
  announced to everyone on the server. On by default; turn it off with
  `"announceCompletions": false` in the per-world settings file.
- **Per-world settings** are now centralized in
  `<world>/justquests/settings.json` (`discordWelcome`,
  `announceCompletions`), written with defaults on first run.

### Notes
- Difficulty levels and per-quest permission nodes are still planned for a
  later 0.1.x release.

[0.1.9]: https://github.com/ErikEdits/JustQuests/releases/tag/v0.1.9

## [0.1.8] - 2026-06-20

Categories & organization. The quest list is now sorted and filterable.
Still command-only; the GUI comes in v0.2.

### Added
- **`/quest list <category>`** — filter the list to one category (with tab
  completion for the categories that exist).
- **`/quest categories`** — list all categories with how many quests each
  has.
- **Sorted quest list.** Quests are now grouped by category (with a header
  per category) and ordered by an optional per-quest `sort` weight, then by
  id — a stable, predictable order instead of a random one.
- **`sort` field** on quests (integer, default 0) to control the order
  within a category.

### Changed
- All 18 bundled quests now have proper categories (gathering, farming,
  combat, survival, daily) and a sort order forming a sensible progression.

[0.1.8]: https://github.com/ErikEdits/JustQuests/releases/tag/v0.1.8

## [0.1.7] - 2026-06-20

Rewards & quest logic. Quests can now chain, repeat, and hand out XP,
effects and messages. Still command-only; the GUI comes in v0.2.

### Added
- **Quest prerequisites / chains.** A quest can list `requires` (quest ids
  that must be completed first). Locked quests show a teaser in
  `/quest list` and can't be accepted until their requirements are met.
- **Repeatable quests.** Set `repeatable: true` to let a quest be taken
  again after completion, with an optional `cooldown_hours` wait between
  runs (e.g. daily quests).
- **Three new reward types:**
  - `xp` — give experience points.
  - `effect` — apply a potion effect (`seconds`, `amplifier`).
  - `message` — send the player a message (supports the per-language map).
- Bundled examples: `seasoned_miner` (requires `master_miner`, gives XP +
  Haste) and `daily_bread` (repeatable, 24h cooldown).
- `/quest test` parses a sample of every new reward type.

### Notes
- This release also ships for **Minecraft 1.21 and 1.21.2** in addition to
  1.21.1 (NeoForge). Pick the jar for your version.

[0.1.7]: https://github.com/ErikEdits/JustQuests/releases/tag/v0.1.7

## [0.1.6] - 2026-06-19

More objective types. Still command-only; the GUI comes in v0.2.

### Added
- **Four new objective types:**
  - `mine_block` — break blocks of a type (counts the break itself, unlike
    `collect_item` which counts pickups).
  - `breed_animal` — breed animals of a type.
  - `consume_item` — eat or drink an item (or any item in a tag).
  - `smelt_item` — take a smelted result out of a furnace (id or tag).
- Bundled example quests for each: `master_miner`, `cattle_rancher`,
  `hearty_meal`, `the_smelter` (English + German).
- `/quest test` now also parses a sample of every new objective type.

### Notes
- `enchant_item` and per-objective component/NBT matching are still
  planned — they need a mixin / a richer matcher and will land in a later
  0.1.x release.

[0.1.6]: https://github.com/ErikEdits/JustQuests/releases/tag/v0.1.6

## [0.1.5] - 2026-06-19

Community update. The in-game GUI (v0.2) will be designed from community
polls, so this release helps players find the Discord. Still command-only.

### Added
- **One-time Discord welcome.** The first time a player joins a world,
  they get a single, clickable invite to the community Discord (vote on
  the upcoming GUI, get support, see sneak peeks). It never repeats —
  seen players are remembered in `<world>/justquests/seen-players.json`.
- **`/quest discord`** — shows the clickable invite anytime.
- **Per-world settings file** `<world>/justquests/settings.json`. Set
  `"discordWelcome": false` to turn the welcome off (the file is created
  with defaults on first run).
- `/quest test` gained a community-hint check.

### Notes
- The Discord invite is a public link; no tokens or webhooks are bundled.

[0.1.5]: https://github.com/ErikEdits/JustQuests/releases/tag/v0.1.5

## [0.1.4] - 2026-06-19

Localization update (Phase 7). Quests can speak the player's language —
still command-only; the GUI comes in v0.2.

### Added
- **Multi-language quest text.** A quest's `title` and `description` can
  now be either a plain string (as before) or a per-language map, e.g.
  `"title": { "en_us": "Mining Trip", "de_de": "Bergbau-Ausflug" }`.
  Each player sees their own client language, falling back to English,
  then to any provided language. Existing string-only quests keep working.
- **Free content translation.** Item, mob and block names shown in the
  goal/reward lines are sent as translatable text, so they appear in each
  player's own language automatically — no translation files needed.
- All 12 bundled quests now ship with English **and** German text.
- The custom-quest template documents the per-language map form and
  includes a localized example quest.
- `/quest test` gained a localization check (map resolution + English
  fallback).

### Notes
- The mod's own connective words (e.g. "Collect", "Reward", command
  feedback) remain English for now (Q22); the data-driven text and the
  vanilla content names are what localize.

[0.1.4]: https://github.com/ErikEdits/JustQuests/releases/tag/v0.1.4

## [0.1.3] - 2026-06-19

Custom quests update (Phase 4). Server owners and players can now write
their own quests per world — still command-only; the GUI comes in v0.2.

### Added
- **Per-world custom quests.** A `<world>/justquests/custom-quests.json`
  file lets you add quests without a datapack. Each key is the quest id
  (a bare name becomes `justquests:<name>`, or use a full
  `namespace:path`); keys starting with `_` are ignored.
- **Fill-in-the-blanks template** is written automatically on first run,
  with an explained example and blank slots. Slots with no objectives are
  skipped silently, so you can leave blanks.
- **Automatic live reload** — the file is watched and reloaded within a
  few seconds of saving it; `/quest reload` also reloads it on demand and
  now reports the total quest count.
- **Source precedence:** a custom quest overrides a datapack quest that
  shares the same id.

[0.1.3]: https://github.com/ErikEdits/JustQuests/releases/tag/v0.1.3

## [0.1.2] - 2026-06-19

Content update (Phase 2). Many new objective and reward types — still
command-only; the GUI comes in v0.2.

### Added
- **New objective types:** `kill_mob`, `place_block`, `craft_item`,
  `tame_animal`, `gain_advancement`, `visit_dimension`, `reach_level`,
  `reach_location` (alongside `collect_item`). `visit_dimension` matches
  modded dimensions by id.
- **Item tags:** `collect_item` / `craft_item` accept a single id **or** a
  tag (`#minecraft:logs`).
- **Quest mode** `all | any` — finish a quest when *all* objectives are
  done, or *any* one of them.
- **Quest categories** (`category` field, shown in `/quest list`).
- **New reward types:** `command` (runs a command as the player, `{player}`
  substitution — enables economy/effects with no dependency) and
  `loot_table` (random items from a loot table).
- **Expanded `/quest test`:** now also round-trips every loaded quest and
  parses a sample of every objective + reward type, and reports the
  objective/reward types in use.
- Bundled example quests: `slayer` (kill 10 zombies) and `lumberjack`
  (collect 32 of any log via tag).

### Changed
- Objective tracking refactored into a loader-agnostic core so any event
  can advance objectives (item pickup, mob kill, block place, craft, tame,
  advancement, dimension change; reach_level/location are polled).

### Fixed
- **Item tag parsing.** The first tag implementation used a codec that
  needed RegistryOps, which broke parsing of a plain single item id under
  the datapack's JsonOps (only 1 of the bundled quests loaded). Replaced
  with a runtime matcher (`ItemStack.is`) so a single id, a list, and a
  `#tag` all parse correctly. Verified all bundled quests load.
- Unknown/typo'd reward types are now logged and skipped per quest
  (same hardening as objectives) instead of being able to abort loading.

### Notes
- `enchant_item` is not yet included (no clean cross-version event;
  planned via poll/mixin). Cross-loader strategy: see
  [docs/cross-loader-events.md](docs/cross-loader-events.md).

[0.1.2]: https://github.com/ErikEdits/JustQuests/releases/tag/v0.1.2

## [0.1.1] - 2026-06-18

Robustness + diagnostics update. Still command-only (GUI comes in v0.2).

### Changed
- **Storage moved to a per-world JSON file**
  (`<world>/justquests/progress.json`) — the single source of truth and
  the future bridge to the planned plugin edition. Replaces the v0.1
  per-player NBT attachment; existing v0.1 progress is **migrated
  automatically** on first login.
- Saves are now **atomic** (temp file + move), so a crash mid-write can
  never corrupt or lose player progress. Saving is throttled (loose).

### Added
- `/quest test` (OP) — runs a self-test battery (quest loading, quest
  validity, codec round-trip, storage writability, store status) and
  writes a full report including the Minecraft environment (version,
  loaded mods, memory, OS, worlds, player data) to
  `justquests-diagnostics.log` in the game folder.

### Fixed
- A single broken quest (unknown objective/reward type, no objectives, or
  a non-positive count) no longer aborts loading of all quests — it is
  logged and skipped.
- Large item rewards are split into proper max-size stacks instead of one
  oversized stack.
- No more empty `{}` entries written for players without quests; saves
  only happen when progress actually changes; null-safety hardening.

[0.1.1]: https://github.com/ErikEdits/JustQuests/releases/tag/v0.1.1

## [0.1.0] - 2026-06-12

First public release. A lightweight, datapack-driven quest book for
NeoForge 1.21.1 — command-only, no GUI yet.

### Added
- Datapack-driven quests loaded from
  `data/<namespace>/justquests/quests/<id>.json`
- `collect_item` objective type (counts items picked up from the ground)
- `give_item` reward type (drops at the player's feet if the inventory
  is full)
- Per-player progress stored via a NeoForge data attachment, persists
  across logout and survives death
- Commands: `/quest list` (shows each quest's description, goal and
  reward), `/quest progress`, `/quest accept <id>`,
  `/quest abandon <id>`, `/quest reload`
- Quest ids use tab completion (`accept` suggests all quests, `abandon`
  suggests your active ones)
- 10 bundled starter quests (first_steps → ender_seeker)
- Mod icon

### Notes
- Objectives track items **picked up from the ground** (mining, crops,
  mob drops). Crafted items go straight to the inventory and do not
  count — design quests around gathering.
- NeoForge 1.21.1 only. More loaders and MC versions are planned.

[0.1.0]: https://github.com/ErikEdits/JustQuests/releases/tag/v0.1.0
