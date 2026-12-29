# Adding a lair

`lair/DesertLair.java` is the example. A lair needs:

1. **One class**, `<Group>Lair extends LairDesign`, with its `LairPiece` inside:
   - `height(Site)`: the height of the door if the lair fits here. `Site.level(...)` for dry land, `caveFloor(...)` for caves and the Nether, `ground`/`surface` for water. It is asked for many chunks at once (maps search with it), so look at few columns.
   - `pieces(door, ahead, biome)`: usually one piece. One piece may be up to 100 blocks long and is cut at chunk borders by itself. Put the piece with the way in first.
   - In the piece: `build(level, chunk)`, `home()` (where the beast waits, with 5x5x3 free around it), `homeRadius()`, and `entrance()` if the way in isn't in the middle of the near side.
   - **Register the piece type in a constant of the design**, not of the piece (`Lairs.piece("lair_<group>", Piece::new)`). Otherwise the registry is frozen by then.
2. **One line** in `Lairs.register()`.
3. **Data:** `worldgen/structure/lair_<group>.json` and `worldgen/structure_set/lair_<group>.json`. Copy those of the desert and change the group, the `salt` (another number for each) and, for biomes that are rare or rarely level, a smaller `spacing`. The tags exist already. For a lair with walls of plain stone, andesite, granite, diorite or tuff set `"step": "underground_decoration"`: it is then built after the ores, and no coal or dirt gets into its walls.

The beast, its level, the 1 in 20 rare ones, the walls that hold, and remembering a win come by themselves (`LairKeeper`). Override `LairDesign.beasts()` only if one of the group can't fight in there.

## Rules for building
- x runs to the right, z ahead, y 0 is the lowest free block at the door. Underground is negative.
- The piece is built once for each chunk. **Chance only from `chance(x, y, z, bound)`**, never from a random source. Never read blocks with `getBlock` to decide something about another column.
- `ground(x, z)` is the land as it was before the piece; `ELSEWHERE` outside of the chunk. Skip those columns.
- Useful: `mix` (old masonry in patches), `cavern` or `shell` + `hollow` (rock rooms that keep out water and caves), `path`, `foot`, `loot`, `ledge`, `arch`, `stair`.
- `WildPiece` adds more: `noise` for hills, `ball` and `beam` for arches and branches, `pane` for windows, lanterns, candles and skulls. A pane or bar must be told what it touches, or the halves differ at chunk borders.
- A mistake while the land is made (a property that a block doesn't have, for example) stops the chunk for ever, and the game seems to hang. So every look of a lair is built in the tests: one for each biome in which the saved piece differs.
- On dry land, extend `LandPiece` instead: it has land that is moved to fit (`top`, `shape`), winding ways (`Way`), roots and fallen pillars (`limb`), leaves, vines and carved faces (`relief`).
- No walls (the block), fences or panes next to something solid: their shape would depend on which chunk is made first (unless you set every side yourself, as `WildPiece.pane` and `fence` do). Never replace one of the stairs in a ring or beside a corner either: the others change their shape.
- Hard walls or a rock skin around every room underground: caves, water and lava can be right behind it.
- Chest: `Lairs.LOOT`, or a table of your own.
- Caves lairs stay below y 30 and deep ones below y 0, so that they don't cut into the lairs above them.

## Checking
- `sh ./gradlew runGameTest -Ptests=lair` tests every registered lair without a line from you: data, all four directions, halves that match at chunk borders, nothing floats, a way on foot to the beast and to the chest, room for the beast.
- The same run lets every beast of the group fight somebody who stands in its room. Run it once more with `-Pbase`, because the beasts behave differently without the add-on.
- `sh ./gradlew runClientGameTest -Pbeast=lair_<group>` finds two in a normal world and puts pictures on one sheet, `build/pictures/lair_<group>.png`. It also logs how often there is one (`LAIRS`). Add your own views to `VIEWS` in `LairPictures`, and biomes to `BIOMES` if you build differently there.
- In the game: `/locate structure spellbeasts:lair_<group>`.

For other threads: `Lairs.isBeaten(level, start)`, `Lairs.entrance(start)`, `Lairs.at(level, pos)`.
