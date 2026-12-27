# Changelog

What changed in each release of Nook Technology for Minecraft 26.3, and from 1.1.0 for 26.4 too (its source on the
branch mc26.4). The betas before 1.0.0 (0.1.0 to 0.10.0) are listed with their files on
[CurseForge](https://www.curseforge.com/minecraft/mc-mods/nook-technology/files).

## 1.8.0

For Minecraft 26.3 and 26.4. Needs Nookworks 1.17.0 or later: on NeoForge 26.3.0.76 or later, or on NeoForge
26.4.0.16-beta or later, 26.4.1 included. JEI, REI and Jade are optional; on 26.4 REI needs NeoForge 26.4.0.28-beta
or later. Server and players need the same version: 1.7 and 1.8 do not connect.

### Changed

- Quenched steel stays in the Brine Cauldron until it is taken out. A hopper or a Long Hopper under the cauldron draws it out, or a right-click takes it. It no longer drops into a container below or onto the rim by itself, and no other ingot goes in until it is out.
- If a chest stands right under your Brine Cauldron, put a hopper between the two, or the line stops at the first ingot (nothing is lost).
- A red-hot ingot that cools before it reaches the brine stays in the cauldron as a plain Steel Ingot, comes out the same way and uses no brine.
- The ingot can be seen in the cauldron, and Hardened Steel and plain steel look different there.

## 1.7.0

For Minecraft 26.3 and 26.4. Needs Nookworks 1.17.0 or later: on NeoForge 26.3.0.76 or later, or on NeoForge
26.4.0.16-beta or later, 26.4.1 included. JEI, REI and Jade are optional; on 26.4 REI needs NeoForge 26.4.0.28-beta
or later. Server and players need the same version: 1.6 and 1.7 do not connect.

### Added

- The Lava Pipe and the Lava Tank, for lava and nothing else. A Lava Tank holds 16,000 mB; up to sixteen stacked are one tank, read whole by a comparator, and a tank keeps what it holds when broken.
- The Arc Furnace melts cobblestone, stone and Slag into lava, 40 mB each. Melting costs more power than a Generator gets back from the lava. A data pack or another mod can add to what it melts (the item data map nooktech:arc_melting).
- With the add-on installed, Nookworks' Generator has a tank for lava, filled by a Lava Pipe or with a Lava Bucket in its Liquids tab. It burns the lava when its fuel slot is empty and no liquid fuel is left.
- The add-on's item tags have names in the eight languages: JEI shows "Steel Ingots" where it showed "#c:ingots/steel", and the Precision Sorter lists a tag by its name.

### Changed

- The Chunk Loader takes no speed gear: every chunk of its 11 x 11 map can be chosen from the start. A gear in one of yours is given back.
- The Woodcutter also cuts the chairs, stools, benches, desks and supports another add-on to Nookworks makes of its own woods.
- Coal Dust, Coke Breeze and Slag Powder are dusts to other mods (c:dusts/coal, c:dusts/coal_coke, c:dusts/slag). A Steel Nugget is a metal nugget - paper and one make a name tag - and Steel Stairs are among the game's stairs.
- Most of the add-on's sounds are new: the machines at work, the furnaces' taps and finished heats, the Baler, the Loading Arm, the ziplines and ropeways, wires and cables, the Wrench.
- The Block Placer, the Solar Trough and the Storage Terminal make no sound of their own any more: a block the Block Placer sets is heard as one set by hand. Salt going into a cauldron of water, to make brine, is silent.

### Fixed

- With Mouse Tweaks, turning the mouse wheel over a sample slot - a Sorting Tunnel's entry, an Auto Crafter's pattern, a Quarry's filter, a Coordinate Transporter's row, the Stock Sensor's item - cleared it, and over a camera photo on a Monitor took the photo off.
- A Coordinate Transporter's row was cleared by a number key, the swap key or the drop key pressed over it.
- A Coordinate Transporter in dropper mode fed only one of its exits when a Long Hopper, a furnace's port or another mod's pipe filled it. It shares between them now.
- On a creative server, a player who is not an operator could make a Hand Truck or a Packed Storage Barrel holding any block out of made-up item data.
- The game ran slowly while a Large Quarry's screen was open, and less so with a Chunk Loader's or the settings screen.
- What glows - the Plasma Bulkhead, the Coordinate Transporter's exits, the Bulkhead Node's lights, iron and slag running from a tap, a hot workpiece on the Powered Smithing Table - and the Woodcutter's blade were darker from some sides than from others.
- Beside a mod whose logs make another wood's planks, the Woodcutter cut every such log into the same wood, and counted every log's planks as the first such recipe's. Each log is cut into its own wood now, by its own recipe, and takes another tree's wood only where it makes as many planks as that tree's logs.
- The Quarry took in the drops of a block it could not remove, and paid for it.
- The Storage Terminal's + with Shift filled a single set where one of a slot's options, past the sixteenth, was the one there was most of.
- A Hand Truck that could not be set down was used up all the same.
- The Power Meter's ten seconds' reading jumped when its chunk was loaded.
- With Nookworks' workTime setting changed, a machine's job cost more or less power as its ticks rounded, and the Tape Deck's power while it plays went up and down with that setting.
- A sleeping Chunk Loader whose block was gone kept a chunk loaded until the server next started.
- A sleeping Chunk Loader woken as its owner came back could keep its chunk loaded while it was over the allowance, and one beside another loader's chunks could stay stopped.
- A comparator at a stack of Large Experience Tanks kept its old signal when a tank was added to the stack, or taken from it, at another level.
- The Motor's screen showed the wrong power figures where a server had changed Nookworks' workTime or energyUse settings.
- JEI and REI showed a pressing whose Sorter Gear cannot be had. With a part switched off, the quest book showed quests that could no longer be done.
- The Reinforced Machine Chassis' page names every machine built on Nookworks' chassis.
- A Machine Bell on the Coordinate Transporter sits on its panel.
- Names in the Spanish, Russian, Portuguese, Chinese and Korean texts are as the game itself writes them.

## 1.6.0

For Minecraft 26.3 and 26.4. Needs Nookworks 1.16.0 or later: on NeoForge 26.3.0.76 or later, or on NeoForge
26.4.0.16-beta or later, 26.4.1 included. JEI, REI and Jade are optional; on 26.4 REI needs NeoForge 26.4.0.28-beta
or later.

### Added

- Roughly Enough Items (REI) is supported as JEI is. With REI installed the machines have their recipe pages and information pages there, a machine's arrow opens its recipes, items can be dragged from the list onto the Auto Crafter's pattern and the sample slots, and the + sets the Auto Crafter's pattern and fills the Storage Terminal's crafting grid.
- The Cutting Unit and the Ore Dressing Unit: fitted in a Quarry, one digs with Silk Touch, the other with Fortune V. Diamond Wire, plated in an Electrolytic Cell, goes into the Cutting Unit.
- A Utility Pole can be raised from the ground: use another pole on its side.

### Changed

- The Quarry takes no enchanted books any more. Its Extra Slots tab has a slot for a speed gear, which makes it faster as it does every other machine, and one for a unit. Both are optional.
- Books in a Quarry of yours are given back. One that was digging with Silk Touch or Fortune stops where it is: fit a unit and press Start.
- The Large Quarry digs with Fortune V instead of III, and has a new recipe: both units, a Velarium Pickaxe and Tempered Velarium around a Quarry and a Chunk Loader.
- The Quarry stops the cave mouths just outside its chunks with cobblestone, in its own chunk too, as the Large Quarry does. Before, a stream in a cave could find a way round the cells it had walled and flood a finished pit.
- Both quarries also stop a cave mouth that holds something a liquid would wash away - a torch, a mushroom, a cobweb - and take the thing in. Before, such a cell was left open.
- The Quarry's list of things to discard now also clears what the Quarry already holds. A Quarry that has finished says how many items it still holds that it could not hand on.
- What a machine makes waits inside it for another mod's pipe, funnel or arm set on it to take it out, and waits on while that has no room: the machine stops once it is full. With nothing set on it, it drops as before.
- Items lying on a Conveyor Belt despawn after five minutes, like any dropped item. They lasted 27 minutes before. Items a Splitter Tunnel has passed on do too: it was ten.
- A running Conveyor Belt's surface moves evenly under what it carries, where it went a step every game tick.
- A machine's Liquids tab opens on what the machine makes (the Tar Still's creosote oil), not on what goes into it.
- The Fishing Machine's screen has the mark under its catches that says they are handed down, as the other machines'.
- A Hand Truck parked a little too far from the block you choose says to bring it closer, where the block just opened.
- A handle used at the lower end of a Zipline says so, where it let go without a word.
- A Wire that cannot be strung lights the blocks in its way, as a Wire Rope does.
- Clearer words: the Industrial Blast Furnace's line while it is not built, a full tank's (turn the Copper Pipe's side with the Wrench while sneaking), the Sinter Machine's third slot (Coke Breeze is optional), and the Quarry's when what stands beside it takes no more.
- JEI: the Conveyor Belt's page is three shorter pages, and the pages that use or make coal tar, creosote oil and benzene are found from their buckets and bottles too.
- Jade: a Storage Cable says whether it reaches a Storage Terminal and how many containers it joins. An empty tank is named by the liquid it takes, where it was a nameless "Empty" bar.

### Fixed

- The Large Quarry digging the frame of a Nether portal left the portal standing, lit, without its frame. It goes out now, as it does with the Quarry.
- A Copper Pipe on a Coke Oven's brick flickered where it met the oven's steelwork.
- A Quarry that had finished dug nothing when it was given the same chunks again.
- A Quarry stopped partway down, a chunk taken off its map and the world reopened, could leave part of a layer standing in the chunks left.
- A Hand Truck pushed right up against a chest would not lift it, or set it down again where it stood.
- The Storage Terminal no longer opens searched by the last word looked up in JEI.
- JEI: where a recipe has two results, the first one's count was hidden behind the second one's frame.

## 1.5.0

For Minecraft 26.3 and 26.4. Needs Nookworks 1.15.0 or later: on NeoForge 26.3.0.76 or later, or on NeoForge
26.4.0.16-beta or later, 26.4.1 included (the 26.4 file a beta). JEI and Jade are optional.

### Added

- The Hand Truck takes the chest off a chest boat or a chest minecart, and puts its chest into a plain one: park it beside, crouch and use the boat or cart with an empty hand, then use the truck.

### Changed

- The Hand Truck carries a block whatever it holds: a chest full of full shulker boxes too.
- Steel Stairs used on Steel Stairs carry the flight on: the upper half a block up and on, the lower half a block down and back, the outer side beside it. Where the stair will go is shown before you place it. Sneak to place them as before.
- A Steel Stair placed a block below and beside a catwalk climbs up to it, and its outline no longer reaches above its block.
- Clicking a Sorting or Splitter Tunnel with a tunnel in hand opens its screen. Crouch to place the tunnel next to it, as before.
- A Conveyor Belt run may be up to 1,024 belts by default (was 64). The server setting is now conveyorBelt.beltsPerRun; a server that had set its own sets it again.
- The Centrifuge's velarium runs (Slag and crushed gravel) take 10 seconds instead of 30: three times as fast, for the same yield and power draw.
- For packs and worlds that switch off parts of Nookworks: the Bulkhead Node goes with Nookworks' wrench part, as only the Wrench takes one up again, and the Precision Sorting Tunnel with its redstone part.

### Fixed

- A Utility Pole's wires, ziplines and ropeways go bright and dark with the room they hang in. When a light beside them was switched, they stayed as they were for up to a second.
- A Quarry or a Large Quarry at the edge of its chunk no longer digs the Energy Cable connected to it.
- A very long belt run laid in rows beside itself could slow a server down.
- The Hand Truck took on and set down blocks and chests in adventure mode.
- Machines no longer fill the chest of a chest boat or chest minecart tied up with Nookworks' Rope: they leave it be, as hoppers do.
- The text boxes of the settings screen take a click on their frame too, not only on their text.

## 1.4.0

For Minecraft 26.3 and 26.4. Needs Nookworks 1.14.0 or later: on NeoForge 26.3.0.76 or later, or on NeoForge
26.4.0.16-beta or later (the 26.4 file a beta). JEI and Jade are optional.

### Added

- Steel Brace: a diagonal of angle steel for the bays between H-beams. Used again on itself it runs on to the next corner, then crosses the bay back.
- A settings screen of its own (Mods > Nook Technology > Config), in the same look as Nookworks' new one: six groups and a search. Switching a part off first shows what else could no longer be made.
- For pack makers: the block tag #nooktech:not_dug. The Quarry, the Large Quarry and the Block Breaker leave what is in it.

### Changed

- A machine named at an anvil keeps its name: over its screen, so that two alike are told apart, and on the item when it is broken. Sorting and Splitter Tunnels and the Stock Sensor too.
- A Drive Wheel, Hand Quern, Noodle Maker, Rice Polisher or Oil Press goes on a Motor with a plain click, without sneaking.
- A Machine Bell anywhere on a Tar Still's tower rings for it.
- Shorter texts throughout: the screens and item hints no longer say what can be seen.
- The redstone button of the Long Hopper's intake and outlet and of the Monitor Controller is in the Settings tab, as on other machines.
- The mouse wheel sets the Stock Sensor's count and the Monitor's threshold.
- Magnetic Tape can be made with any mod's iron dust.
- A clearer icon for the Steel Ladder.
- Nookworks' Wrench no longer turns the door of a finished Coke Oven or Blast Furnace, which undid the furnace. It opens the screen, as anything else in hand does.

### Fixed

- The Coordinate Transporter's sliders did not turn with the mouse wheel, and why a coordinate was refused was hidden behind its screen.
- The screens of the Coordinate Transporter, the Large Quarry and the Powered Loom were cut off at the game's default window size.
- The Powered Smithing Table and the Powered Loom lost their progress whenever the Mob Data Bank's power ran short, and finished nothing on a weak supply. They now wait and go on.
- A Tape Deck playing a disc from the Data Bank stopped for good when the world was loaded again.
- A Power Meter at the edge of the loaded area loaded the chunk beside it.
- The Pumpkin Carver's knife was drawn out of time when it ran very slowly.
- A block of another mod that fails when asked for its drops could stop a server with a quarry.
- The Powered Loom dropped the name of a plain banner.
- Items that had come back to a full Long Hopper intake were lost when the Wrench changed the intake to a pipe or an outlet.
- Pipes, belts and Long Hoppers went on feeding a Ropeway Station or a Blast Furnace that had been taken away, and what they sent was lost.
- A Mob Data Bank could lose its data after a long time unloaded though its power was never cut.
- A Stock Sensor gave its "below" signal while part of its storage was not loaded. It now keeps its signal until all of it is.
- A Power Meter's comparator signal dropped for a second whenever its chunk loaded.
- Holding sneak on a running Gondola could leave the rider behind.
- Clicking a side tab with an item on the cursor could throw the item out of the window.
- Servers: a forged packet could load far chunks, and very heavy items in a filter slot or a Ropeway Station could disconnect players nearby.
- Less work for long rows of belts, belts backed up at a full chest, and large drawn lines of belts and poles.
- Words too long for their buttons in Spanish and Russian, and a number of smaller things.

## 1.3.2.1

A fix for Minecraft 26.4 only; the 26.3 file stays at 1.3.2. Needs Nookworks 1.13.0 or later on NeoForge 26.4.0.16-beta
or later, and Nookworks 1.13.0.1 or later on NeoForge 26.4.0.25-beta. JEI and Jade are optional.

### Fixed

- The game did not start on NeoForge 26.4.0.25-beta. It starts again, and still does on 26.4.0.16-beta to 26.4.0.24-beta.

## 1.3.2

For Minecraft 26.3 and 26.4. Needs Nookworks 1.13.0 or later: on NeoForge 26.3.0.76 or later, or on NeoForge
26.4.0.16-beta or later (the 26.4 file a beta). JEI and Jade are optional.

### Changed

- Nookworks' Wrench, used while sneaking on a Power Meter, sets the face you click: in, then out, as on a battery. The opposite face becomes the other end, and the meter says which it set. Used without sneaking it still turns the meter.
- An unfinished Coke Oven or Blast Furnace shows every brick it still needs at once when you use its door, in the same frames as the building wands, with whatever is in the way in red. Each frame goes as you lay its brick. This replaces the red particles.
- Where a Conveyor Belt carries onto another belt's side, a gearbox now shows that the two are driven together.

### Fixed

- The Energy Cable reaches the machine it joins where that side stands back from its block, as on the Solar Trough: the gap between them is gone.

## 1.3.1

For Minecraft 26.3 and 26.4. Needs Nookworks 1.13.0 or later: on NeoForge 26.3.0.76 or later, or on NeoForge
26.4.0.16-beta or later (the 26.4 file a beta). JEI and Jade are optional.

### Changed

- The Coordinate Transporter is set down facing away from you, and starts with one coordinate: the space just in front of it, whose exit opens at once.
- A coordinate already set can be moved: click its row on the transporter's screen, set the sliders and press Change. Its exit moves with it, and its filter stays.
- The mouse wheel over a number on the transporter's screen moves it by one, as over its slider.
- The transporter's redstone setting and its filters' switch are in the Settings tab, as on other machines; the switch is named Exact, as on Nookworks' Precision Sorter.
- The transporter's screen no longer explains its buttons and sliders in tooltips.

## 1.3.0

For Minecraft 26.3 and 26.4. Needs Nookworks 1.13.0 or later: on NeoForge 26.3.0.76 or later, or on NeoForge
26.4.0.16-beta or later. The 26.4 file is a beta, as NeoForge for 26.4 still is one; NeoForge's newer 26.4 betas no
longer load 1.2.0 for 26.4. JEI and Jade are optional.

### New

- Coordinate Transporter: sends what it is given through walls to up to eight coordinates, as far as 64 blocks each way, set with Nookworks' Wrench on a block's face or on its screen. Five modes: power, liquid, blocks (set in place), dispenser and dropper. An exit opens at each coordinate, which no Wither, dragon or blast breaks; none opens in a powered Warp Anchor's hold or where its owner may not build. Each coordinate can be given the one item it takes, and a switch makes those filters match exactly (the same potion, enchantments, wear and name).
- Bulkhead Node and Plasma Bulkhead: four Bulkhead Nodes at a rectangle's corners, up to 16 blocks apart, raise a wall of plasma between them; eight seal a box. Nothing passes it and no Wither, dragon or blast breaks it, so it can hold a Wither. A node is filled once with 10,000,000 FE, at most 2,000 FE a tick, and needs no power after. A right click or redstone switches a corner; a player shut in lets the wall down by clicking it with both hands empty. Only the Wrench's Recover mode takes a node up, its charge kept.

### Fixed

- The Block Placer no longer duplicates what a placing put in a block (a chest's contents) when a protection mod refuses that placing after it was made.
- The Auto Brewer keeps an empty glass bottle until its tank has water for it; a hopper under it no longer takes the bottle out.
- The upper parts of the Zipline Anchor, Ropeway Station and Large Battery have a block entity, so a structure that sets one logs no warning; a Large Battery's upper half answers claims as its owner's.
- For 26.4: runs on NeoForge 26.4.0.16-beta and later betas, which took away what 1.2.0 used to open machine screens; and a long item name broken over two lines stays the tooltip's title in the creative inventory.

## 1.2.0

For Minecraft 26.3 and 26.4. Needs Nookworks 1.12.0 or later: on NeoForge 26.3.0.76 or later, or on NeoForge
26.4.0.0-beta or later (the 26.4 file a beta). JEI and Jade are optional.

### Changed

- The Large Quarry seals the cave mouths and liquids at its rim with the stone it digs: cobblestone, or stone when it digs with Silk Touch; netherrack in the Nether, end stone in the End, and another mod's dimension's own stone. The small Quarry walls its liquids the same way. A data pack can choose the block for a dimension type (data map nooktech:quarry_seals).
- A "Seal with" button on the Large Quarry's settings tab switches its seal to Fine Glass, for its owner in creative mode.
- For 26.4: Nookworks' Crusher grinds calcite pillars, polished calcite and polished calcite bricks into four Limestone Powder, as it does calcite.

### Fixed

- The Large Quarry no longer fills the air under trees, huge mushrooms, barrels, machines or a roof at its rim. Only natural ground over a cave's mouth is sealed (the tag nooktech:quarry_ground, which a data pack can add to).
- A spawn egg clicked or shift-clicked toward a Mob Data Bank without power no longer blinks out of the inventory and back.
- For 26.4: catwalks, H-beams, conveyor trestles, cables, utility poles and zipline anchors set down in flowing water no longer make a water source of it (in 1.1.0 for 26.4 this made endless water); the Mob Data Bank's book no longer has pages for boats and minecarts; the Storage Terminal's slots are where they are drawn while its crafting tab is open; the add-on's item tooltips stay right of the pointer near the screen's right edge; coal tar and creosote oil pour from Nookworks' Kitchen Tap with their lower sound again; Portuguese (Brazil) follows the game's new name for the jukebox.

## 1.1.0

For Minecraft 26.3, and the first for 26.4. Needs Nookworks 1.12.0 or later: on NeoForge 26.3.0.76 or later, or on
NeoForge 26.4.0.0-beta or later. The 26.4 file is a beta, as NeoForge for 26.4 still is one; it has the same blocks,
items and recipes, and a 26.3 world opens in it. JEI and Jade are optional (they have no builds for 26.4 yet).

### New

- A row of Solar Troughs passes its power along it. A cable or a machine at any one trough of a row (the end one is handy) takes the whole row's power, so a row no longer needs a cable under every trough. Troughs set end to end, north and south, make a row.

## 1.0.1

A fix release. Needs Nookworks 1.11.1 or later on NeoForge 26.3.0.76 or later. JEI and Jade are optional.
1.0.1 connects with 1.0.0, so a server and its players need not update at the same time.

### Fixed

- The game stopped while loading beside another mod with a liquid that has a bucket but no cauldron of its own. It loads now, and that liquid's bucket fills a Liquid Cauldron.
- A Nookworks Energy Cable at the Power Meter's out side was drawn short of the meter, unjoined, though the power went through. It is drawn joined now.

## 1.0.0

The first full release. Needs Nookworks 1.11.1 or later on NeoForge 26.3.0.76 or later. JEI and Jade are optional.
Update the server and every player together: 1.0.0 does not connect with 0.10.0.

### New

- The Lime Kiln: it burns a Limestone Lump into two Quicklime on power. Its gas goes along Nookworks' Ducts to Stirring Tanks, which make Calcite of Quicklime and water only while the gas comes - one kiln keeps one tank going. What no tank takes smokes out of open duct ends, chimneys or the kiln's top.
- The Powered Loom's design screen: a screen of its own, opened from the Design tab. The banner is shown large (or the shield it would make), the patterns in the color they would be laid in, and the sixteen dyes in two rows of eight. The layers are a list you can drag into a new order or hide with the eye, with undo, redo and clear. Save your designs, or copy a banner you carry. Whatever the pointer is on shows on the banner before you click.
- Nookworks' Water Pump gets a screen with a speed gear slot: click it (crouch to use what you hold on it; a Copper Pipe or tank is still set against it). A Velarium gear pumps sixteen buckets a second. Its water can be drawn into a bucket in the Liquids tab.

### Changed

- Ducts join the Lime Kiln and Stirring Tanks through Nookworks 1.11.1's #nookworks:duct_joins tag.
- The Power Meter's statistic counts whole MFE (in FE it was full at 2.1 GFE). A player's old figure is turned into MFE when they join.
- A Gondola's cargo is saved slot by slot.
- A speed gear changed in the middle of a job keeps the job's progress in step with the new speed.
- What a Mob Data Bank lends counts to the bank's owner, enchanting included.
- With the Wire Drawer's part off, Audio Cable is crafted by hand from dried kelp and copper.
- The Monitor's Sound page says so, in grey, when the screen is off.
- A Gondola stalled for 30 seconds stops keeping chunks loaded until the cause is gone and a player is near.
- A Large Quarry holding more than 64 kinds of things that carry data waits, as it does with its output full.
- Big factories cost less: wires, the Large Quarry's handing on and its chunks ahead, the stock readers and the Monitor's falling visualizer were measured and made lighter.

### Fixed

- A wire's cord was shaded inside out: its top was dark and its underside bright.
- The Coke Pusher's ram, the Enchanter's turning leaf and a Hand Truck's tall load no longer vanish while still in view (also with Entity Culling).
- Ropeways: a station's upper part recovered with the Wrench, a station's redstone setting not saved, a Gondola running on with its tower broken, two Gondolas meeting on a wheel, and a Gondola with nothing to do keeping chunks loaded.
- Large Quarries: a wall set into an unloaded quarry's area, cobblestone set without asking a claim, the world border, and a creative recovery that doubled its contents. A ropeway station is broken whole only where every part of it may be broken.
- A packed barrel's contents could be lost.
- Two crashes of the loom's design screen, and two players on one Powered Loom or Monitor.
- Saved designs are never overwritten when part of their file cannot be read.

Back up your world before you update.
