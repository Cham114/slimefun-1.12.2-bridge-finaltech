# FinalTECH-Changed — FinalTECH 3.1 Port for Paper 1.12.2

[简体中文](README.md) | [English](README.en.md)

FinalTECH-Changed is an independent Java 8 port of FinalTECH 3.1 for Paper/Spigot 1.12.2. The plugin name is **FinalTECH-Changed** and the main class is `io.taraxacum.finaltech.FinalTechChanged`. Based on static data and decompiled output from the original JAR, this repository rebuilds 33 selected entries: one multiblock structure, the gearwheel, three fluid cards, one flint-and-steel card, two dust types, two dust factories, three generator tiers, four storage units, and 16 quick machines (including the crucible). The Reasonable Crafting Table includes 25 recipes. This is not a full-equivalent port; see [Scope and limitations](#scope-and-limitations) for missing systems.

## What works

- **Gearwheel**: crafted in a vanilla or enhanced crafting table, four at a time.
- **Reasonable Crafting Table**: a three-block structure built from polished andesite, chiseled stone bricks, and a dispenser. It is not a placeable machine. It provides 25 recipes, consumes batches based on the least available material and stack limits, and drops the result at the outlet.
- **Dust factories and dust**: dirt-type and stone-type machines, plus ordered dust and unordered dust.
- **Generators**: basic, advanced, and carbonado tiers that charge nearby core rechargeable blocks.
- **Storage units**: normal, divided, random output, and random access variants for core cargo transport.
- **Quick machines**: quick vanilla crafting table, enhanced crafting table, grind stone, armor forge, ore crusher, compressor, smeltery, pressure chamber, magic workbench, ore washer, composter, gold pan, juicer, ancient altar, heated pressure chamber, and crucible.
- **Cards**: water, lava, milk, and flint-and-steel cards that substitute for the corresponding bucket materials or plain flint and steel.

## Requirements

- Paper or Spigot 1.12.2
- Java 8
- A Slimefun 1.12.2 Bridge core from the same release family
- No external CS-CoreLib and no original FinalTECH runtime

## Installation

1. Put the core JAR and `FinalTECH-Bridge.1.jar` into the server's `plugins/` directory.
2. Restart the server. The plugin appears as **FinalTECH-Changed** and its items are available through the Slimefun guide.

## Building from source

The build machine needs JDK 8 and Python 3.

```bash
# Clone the core into slimefun-work
git clone https://github.com/Cham114/slimefun-1.12.2-bridge.git slimefun-work
cd slimefun-work
# Clone this repository into the core's addons/FinalTECH
git clone <this-repository-url> addons/FinalTECH
cd core
python build.py --addons --test
```

The output is `core/dist/FinalTECH-Bridge.1.jar`, with the core JAR generated alongside it. `build.py` compiles every addon present under `addons/`; if this addon is the only one present, it builds the core plus this addon. The build compiles `src/main/java` and copies `src/main/resources`; `tools/` is not packaged into the JAR.

## Usage and test checklist

1. **Gearwheel**: in a vanilla or enhanced crafting table, fill the three rows from top to bottom with polished granite, polished diorite, and polished andesite to receive four gearwheels. The 1.12 port uses legacy stone data values 2/4/6.
2. **Reasonable Crafting Table**: place polished andesite, chiseled stone bricks, and a dispenser vertically, bottom to top (1.12 has no polished deepslate, so polished andesite is used as the base). Leave the block in front of the dispenser's outlet empty. Load the dispenser in the 3×3 pattern from the guide, then right-click the middle stone bricks with an empty main hand. The machine consumes the largest affordable batch within material and stack limits and drops the output at the outlet. Check the structure, protection permissions, and research unlock; nothing is consumed while the outlet is blocked.
3. **Quick machines**: for example, craft a quick grind stone with fences top-center, a dispenser in the middle, and a gearwheel on each side. Right-click to open the menu, put input on the left, click the center star to process, and take the result on the right. Test full output, insufficient materials, breaking the machine, and restarting. The enhanced crafting table, armor forge, magic workbench, ancient altar, and heated pressure chamber follow their recipe positions; other ordinary processing matches by material and amount.
4. **Dust factories**: surround dirt or cobblestone with eight core Portable Dustbins to craft the dirt-type or stone-type factory. Both automatically destroy entire stacks inserted into them. Click the star for progress; outputs are placed separately. The dirt type produces ordered dust when the accumulated total is exactly 1024 items across exactly 16 types; otherwise it produces unordered dust. For the stone type, once all 18 slots are filled, the result is ordered dust when all items are identical and the 18 stack amounts are pairwise distinct (for example, 1–18 cobblestone, one stack per slot); otherwise the unordered-dust probability is (number of distinct amounts)/18, with no output in the remaining cases. A mixed test can use cobblestone in slots 1–17 and 18 dirt in the last slot. Settlement stops while the output is full.
5. **Generators**: place three solar panels across the top, a middle row of gearwheel, ordered dust, gearwheel, and a gearwheel at bottom-center to craft the basic generator; upgrade to advanced and carbonado tiers. Their cubic radii are 2/2/3, supplying 1/4/16 J per machine per round to core rechargeable blocks in loaded chunks. Stacking the same generator tier in the left slot multiplies output, with a 4 J cap for the basic tier. Neighboring chunks are never force-loaded.
6. **Storage units**: four glass blocks in the corners and four chests on the edges craft a storage unit; gearwheels or ordered dust upgrade it to divided, random output, or random access. Use core cargo transport to check slot order. The machines save contents through the core BlockMenu, and breaking one uses the core block handler to recover the menu contents.
7. **Flint-and-steel card and crucible**: place plain flint and steel in the center of an enhanced crafting table to craft a flint-and-steel card. For the crucible, put three blocks of hardened clay in each side column, a gearwheel top-center, leave the center empty, and put flint and steel or its card bottom-center. Cards are consumed in batches and cannot be used to craft more cards. Test plain paper, doubled ingredients, and a blocked outlet as well.

## Repository structure

| Path | Purpose |
| --- | --- |
| `README.md` / `README.en.md` | Chinese and English documentation |
| `PORT.md` | Port provenance, rules, and known differences |
| `src/main/java/io/taraxacum/finaltech/` | Plugin source, main class `FinalTechChanged` |
| `src/main/resources/` | Runtime resources such as `plugin.yml` and `recipes.tsv` |
| `tools/` | Offline decompilation snapshots and catalog helper scripts; not packaged |

## Scope and limitations

This is not a full port. The following systems are not implemented: matrix, logic, ether, equivalent exchange, and serialization systems; storage cards; the remote cargo network; tools and weapons; other power generation and capacitors; accelerators; advanced industry; trophies; commands; the vanilla research tree; online updates; the translation framework; complex configuration; and old save import.

Known implementation differences:

- The port uses 1.12.2 materials and data values. The modern blast furnace icon is replaced by a furnace, random color placeholders in the language files use fixed colors, and messages are rewritten for the port. Multiblock structures use Bukkit listeners rather than the modern multiblock registry.
- The quick vanilla crafting table opens the vanilla UI directly. Other quick machines use legacy core machines, Gadgets, or available recipes selected by RecipeType, not the full modern recipe set or UI. The crucible uses the legacy core crucible rather than the modern electric crucible.
- In the quick gold pan, gravel uses the fallback weights 40/20/35/5 from the legacy RecipeUtil; soul sand uses compatibility rules of 50% quartz, 30% gold nugget, and 20% nether wart. Quick machines currently process once per click; special NBT, bucket returns, and dynamic outputs are not guaranteed to match. Fluid cards match plain bucket materials only.
- Dust factories keep the core logic but use separate input and output slots. Dirt-type item categories use Slimefun IDs or vanilla material plus data value and ignore other NBT. Progress is stored in BlockStorage, and breaking the machine does not refund absorbed progress. The original machine spacing/sleep behavior and adjustable difficulty are not ported.
- Generators use the legacy ChargableBlock API, without storage-card multipliers or the original async queue. Storage has 43 slots; divided mode only separates cargo directions and does not move items across sections automatically. Other storage methods are not implemented.

These statements come from source review and static checks, not from in-game testing. Priority checks include legacy menu click interception, cargo transport, recipe visibility, protection areas, autosave and restart recovery, and the non-standard crafting behavior of the legacy core machines. See [PORT.md](PORT.md) for the full record.

## Core repository

Slimefun 1.12.2 Bridge core: [Cham114/slimefun-1.12.2-bridge](https://github.com/Cham114/slimefun-1.12.2-bridge)
