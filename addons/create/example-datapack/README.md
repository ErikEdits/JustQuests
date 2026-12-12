# Example datapack for the JustQuests Create Addon

One quest for every objective the addon adds. Copy this folder into a world's `datapacks` folder, then
run `/reload`. The quests show up in the quest book under "Create".

`ex_mix_fluid` shows a goal that counts a fluid instead of an item (addon 0.1.2): `"fluid"` takes a fluid
id or `#tag`, and the count is in millibuckets (1000 = one bucket). Only `mix_item` and `compact_item`
can count fluids.
