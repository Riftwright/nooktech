# Hand-finished textures

The mod's own textures are drawn by the `gen_tec*.py` scripts beside this file. The item icons listed here are the
exception: on 2026-11-21 the author compared every item icon of the two mods with redraws by other AI tools, and chose
these over what the scripts drew - the hammer, and the liquids in a bucket and a bottle with the Mob Bottle's bands;
the ingots, the dusts and every other icon stay the scripts' (「インゴット系は現行のもので問題ないです」). Nookworks took its own
hammers, liquids and Mob Bottle from the same redraws the same day (its `tools/textures/HAND_FINISHED.md`).

The files in `src/main/resources/assets/nooktech/textures/item/` are the master copies. No script writes them:
`gen_tec.py` lists them in `HAND_FINISHED`, and its `save()` and `save_exact()` leave a listed file as it is, so a
routine `python tools/textures/gen_tec.py` draws everything else and passes these by. A new icon to keep goes in that
list as well as here; to have a script draw one again, take it out of both.

| Texture (`item/`) | Item | Drawn by | Drawn before by |
|---|---|---|---|
| `coal_tar_bottle_fill.png`, `creosote_oil_bottle_fill.png`, `benzene_bottle_fill.png` | the three coal-tar liquids in a glass bottle (the model lays the fill under the vanilla bottle) | an AI tool | `gen_tec_steel.py: bottle_fill()` |
| `coal_tar_bucket_fill.png`, `creosote_oil_bucket_fill.png`, `benzene_bucket_fill.png` | the same three in a bucket (the fill over the vanilla bucket) | an AI tool | `gen_tec_steel.py: liquids()`, with Nookworks' `itemkit.bucket_fill()` |
| `reinforced_mob_bottle_bands.png` | Reinforced Mob Bottle: its two steel bands, laid over Nookworks' Mob Bottle | an AI tool | `gen_tec_tools.py: bands()` |
| `heavy_hammer.png` | Heavy Hammer | another AI tool | `gen_tec_tools.py: heavy_hammer()` |
| `coke.png` | Coke | the author | `gen_tec_steel.py: rock()` |
| `coke_breeze.png` | Coke Breeze | the author | `gen_tec_steel.py: heap()` |
| `hand_truck.png` | Hand Truck | the author | `gen_tec_cart.py: item()` |

The author drew Coke and Coke Breeze the same day and had them taken in (told by Nookworks' icon session; the files
came as `ntec_coke_1.png`, the author's second drawing of it, and `ntec_coke_breeze.png`).

What was checked before the eight redraws went in (2026-11-21):

- Each is 16x16 RGBA with every pixel either clear or solid, and its solid pixels are exactly the ones the script's
  drawing had: a fill sits in the bottle and the bucket as before, the bands lie on the Mob Bottle's glass, the
  hammer keeps its outline. Only colours changed.
- None is a vanilla texture or one recoloured: against every 16x16 item and block texture of the game, no pixel of
  the same colour in the same place, and none nearer to being one picture in other colours than the scripts' own
  drawings were.
- Each file was drawn anew from its pixels alone (clear pixels without a colour), so nothing else of the file another
  tool wrote is carried.

What was measured of the author's two (2026-11-21), each 16x16 RGBA, every pixel clear or solid, no pixel the colour
of a vanilla one in the same place:

- Coke Breeze has the outline vanilla's dusts share (249 of the 256 squares as gunpowder, redstone and sugar) and its
  own picture inside it: its light and dark fall as gunpowder's in 71% of neighbouring pairs, where vanilla's sugar
  keeps 89% of gunpowder's and redstone all of them.
- Coke is a shape of its own: 228 of the 256 squares as vanilla coal, which is no longer the item nearest to it
  (the Ender Pearl, at 239, as any roundish lump is), in its own colours (12; one colour standing for one explains
  52% of it against coal). Vanilla's own charcoal is nearer to coal (241 squares). The author's first drawing, taken
  in and replaced the same day, had coal's outline (255 squares) and its light and dark (95% of neighbouring pairs);
  it was put to them against the rule that no vanilla PNG is redistributed, an edited one included, and they drew
  the shape anew to settle it. Settled: not to be raised again.

The author drew the Hand Truck on 2026-11-24, four times over in Nookworks' icon session (the drawn one read as the
letters "dL"; a load on its plate was dropped as confusing; the second drawing lost a lip under the plate, the third
opened the ladder's four gaps, the fourth took the wheel from 7 pixels to 6 and moved it all a pixel left), and had the
fourth taken in: 「まだよくできそうな気がするけど…キリがないし、とりあえずいいか。渡していいよ」. 12x14 inside the sprite,
two clear columns at each side and a row at top and bottom; every pixel clear or solid; no vanilla item's outline
nearer than half its squares.

The functions that drew them are still in the scripts and still run; only their saving is passed by. The guide's icon
sheets (`tools/guide/sheets`) are rendered from the game, so the pages that show one of these are rendered again when
the guide is next built.
