# Changelog

What changed in each release of Nook Technology for Minecraft 26.3, and from 1.1.0 for 26.4 too (its source on the
branch mc26.4). The betas before 1.0.0 (0.1.0 to 0.10.0) are listed with their files on
[CurseForge](https://www.curseforge.com/minecraft/mc-mods/nook-technology/files).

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
