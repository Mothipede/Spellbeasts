# Adding a lair

`lair/DesertLair.java` is the example. A lair needs:

1. **One class**, `<Group>Lair extends LairDesign`, with its `LairPiece` inside:
   - `height(Site)`: the height of the door if the lair fits here. `Site.level(...)` for dry land, `caveFloor(...)` for caves and the Nether, `ground`/`surface` for water. It is asked for many chunks at once (maps search with it), so look at few columns.
   - `pieces(door, ahead, biome)`: usually one piece. One piece may be up to 100 blocks long and is cut at chunk borders by itself. Put the piece with the way in first.
   - In the piece: `build(level, chunk)`, and a `Layout` with the size of its box, the way in, where the beast waits (with 5x5x3 free around it) and how far it goes from there.
   - **Register the piece type in a constant of the design**, not of the piece (`Lairs.piece("lair_<group>", Piece::new)`). Otherwise the registry is frozen by then.
2. **One line** in `Lairs.register()`.
3. **Data:** `worldgen/structure/lair_<group>.json` and `worldgen/structure_set/lair_<group>.json`. Copy those of the desert and change the group, the `salt` (another number for each) and, for biomes that are rare or rarely level, a smaller `spacing`. The tags exist already. For a lair with walls of plain stone, andesite, granite, diorite or tuff set `"step": "underground_decoration"`: it is then built after the ores, and no coal or dirt gets into its walls.

The room in which one fights is an `Arena` (see below), and the piece returns it from `arena()`.

The beast, its level, the 1 in 20 rare ones, the walls that hold, and remembering a win come by themselves (`LairKeeper`). Override `LairDesign.beasts()` only if one of the group can't fight in there.

## Rules for building
- x runs to the right, z ahead, y 0 is the lowest free block at the door. Underground is negative.
- The piece is built once for each chunk. **Chance only from `chance(x, y, z, bound)`**, never from a random source. Never read blocks with `getBlock` to decide something about another column.
- `ground(x, z)` is the land as it was before the piece; `ELSEWHERE` outside of the chunk. Skip those columns.
- Useful: `mix` (old masonry in patches), `cavern` or `shell` + `hollow` (rock rooms that keep out water and caves), `path`, `foot`, `loot`, `ledge`, `arch`, `stair`.
- On dry land, extend `LandPiece` instead: it has land that is moved to fit (`top`, `shape`), winding ways (`Way`), roots and fallen pillars (`limb`), leaves and vines.
- A carved face or front is a `Relief`: draw its right half as text, once with the stones and once with how far each stands out. The helper does the other half and rounds the edges with stairs.
- No walls (the block), fences or panes next to something solid: their shape would depend on which chunk is made first (unless you set every side yourself, as `WildPiece.pane` and `fence` do). Never replace one of the stairs in a ring or beside a corner either: the others change their shape.
- `WildPiece` adds more: `noise` for hills, `ball` and `beam` for arches and branches, `pane` for windows, lanterns, candles and skulls. A pane or bar must be told what it touches, or the halves differ at chunk borders.
- A mistake while the land is made (a property that a block doesn't have, for example) stops the chunk for ever, and the game seems to hang. So every look of a lair is built in the tests: one for each biome in which the saved piece differs.
- Hard walls or a rock skin around every room underground: caves, water and lava can be right behind it.
- Chest: `Lairs.LOOT`, or a table of your own.
- Caves lairs stay below y 30 and deep ones below y 0, so that they don't cut into the lairs above them.

## The room in which one fights
Beasts are up to 2.5 blocks wide, charge up to 16 blocks and have to see whom they attack. A room that fits them all:
- An oval of at least 25 blocks across, 5 high at the wall and 8 or more in the middle. `Arena.shell` and `hollow` build it.
- A flat floor with nothing on it that is higher than one block. No pillars, bays or niches: one could stand behind them until the beast gives up. Pillars become `Arena.ribs`, which begin 5 blocks above the floor.
- Altars, thrones and shelves stand on a sill 3 high (`Arena.sill`), because nobody can jump on that. The chest is in its front.
- Ways lead straight towards the middle. At an angle they leave a wedge of rock beside their mouth to hide behind.
- No open water one block deep where heavy beasts walk: they swim on the spot in it. Waterlogged mangrove roots look wet and carry them. Waterlogged bottom slabs look like open water and carry them too (`SwampLair`).
- The Keymaster's hold is the exception: its pillars are meant to be cover from his keys.

## Checking
- `sh ./gradlew :base:runGameTest -Ptests=lair` tests every registered lair without a line from you: data, all four directions, halves that match at chunk borders, nothing floats, no lava runs out, nothing to hide behind in the `Arena`, a way on foot to the beast and to the chest, room for the beast.
- It also puts every beast of the group in and checks that it fights somebody who stands in its room.
- `sh ./gradlew :base:runClientGameTest -Pbeast=lair_<group>` finds two in a normal world and puts pictures on one sheet, `base/build/pictures/lair_<group>.png`. It also logs how often there is one (`LAIRS`). Add your own views to `VIEWS` in `LairPictures`, and biomes to `BIOMES` if you build differently there.
- In the game: `/locate structure spellbeasts:lair_<group>`.

For use elsewhere in the code: `Lairs.isBeaten(level, start)`, `Lairs.entrance(start)`, `Lairs.at(level, pos)`.
