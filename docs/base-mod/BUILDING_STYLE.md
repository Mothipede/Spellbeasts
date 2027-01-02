# Building style

From moth's own reference board of Minecraft builds, all of it looked through. Most builds there are far bigger than ours should be. What counts is how much happens in a small space.

## What the board has in common
1. **No flat walls.** Pillars, buttresses and windows stand a block in front of the wall or sit a block behind it, but in the room of a beast only from 5 blocks above the floor. Stairs, slabs, walls and trapdoors break every edge.
2. **Mixed materials.** Blocks close in colour, in patches: darker and mossier at the foot, lighter towards the top. Never a chequered mix. See below for where this fits and where not.
3. **A silhouette you know from far away.** A sword, a ribcage, a horned gate, a leaning tower, a crooked roof. One strong shape for each place.
4. **Built into the land.** Rock grows up round the build, roots hang over it, a path leads to it. Terrain in layers and slabs, like the rock assets on the board.
5. **Ruin tells a story.** Half an arch still standing, a tower broken in two, a cracked statue without head or arms.
6. **Small things.** Lanterns on crooked posts, chains, banners, graves with a wooden lid, carts, log piles, wells, barrels, candles.
7. **Ground that was walked on.** Paths that widen, narrow and lose blocks at the edge, with grass, gravel, coarse dirt and leaf litter creeping in. "Noob" on the board is a straight strip of one block.
8. **Light with a reason.** A few warm lights in a dark room, or one shaft from above. Never an even row of torches.
9. **One accent colour** on dark or grey material: orange leaves on grey rock, red on blackstone, purple in a portal, teal roof on red wood.

## Mixing blocks, and what has to match
moth, about blocks that looked scattered: "I can't tell if it's texture painting or literally just because you made mistakes. It should be more uniform and precise and symmetric." The rule behind all of these: whoever looks at a block must be able to say why it is there.

**First decide what it is.**
| | Blocks | Symmetry |
|---|---|---|
| Something built and in use, above all indoors | One block for each surface. All interest comes from lines: a foot, a band at eye height, an edge under the roof, a post at equal distances | Exact, left and right and at every post. No `chance` in it |
| A ruin | The same, then one or two damaged places with a reason: a corner where the roof fell, damp at the foot, moss under a hole | The plan is symmetric, the damage is not |
| Rock, earth, paths | Mixed, in layers that follow the height, and in patches | None |

**When blocks are mixed**
1. Sort them by how light they are, and only let neighbours in that order touch. Colour comes second, the pattern on the block third. Squint at a picture: if single blocks jump out, they are wrong.
2. Two or three blocks for a wall. Never one odd block alone: a patch is at least three, and patches differ in size.
3. Go from one to the next in one direction, with a reason: darker and rougher at the foot, in corners and under edges where water runs, lighter where one should look.
4. No sprinkling. It only works where nobody looks, or between kinds of soil.
5. Not two busy patterns side by side. A busy block (chiseled, cracked, cobbled) needs plain ones around it.
6. Look at the side that one sees. Sandstone is smooth on top and rough below: in a roof only smooth sandstone looks clean. Check logs, slabs and stairs the same way.
7. Something that is missing is empty: empty shelves, a bare hook. Not a block of stone in its place.

**Stairs, slabs and railings**
1. Each has a job: a step, an edge that carries something, an arch, a seat. If it runs along a wall, it runs along the whole wall and turns the corners. Never at some posts and not at others.
2. They touch what they carry with a whole side, not only at a corner.
3. Corners close. `Rooms.soften` and `BuiltPiece.ledge` do that, and `PlaceTests.stairsJoin` checks it.
4. Trapdoors only flat against one straight wall, or as a lid. A railing that turns is made of fences, with `BuiltPiece.rail`.

In code: `Mix.of(block)` with one block is a clean wall. For chance that looks the same on both sides, give `chance` the distance from the middle.

After Westeroscraft (gradients, exteriors), Conquest Reforged (gradients) and Axewemolga's building lessons on Planet Minecraft, compared with our own lairs that moth likes most: the burrow is mixed too, but in layers.

## Every version is kept
Before a building changes, its pictures go to `/mnt/project-files/versions/<thing>/<number>-<short name>/` with a `NOTE.md`: date, what changed, commit. Never overwrite one.

## Pieces worth borrowing
- **Bones:** the dragon skeleton with ribs you walk between, the standing dinosaur skeleton, the skull half in a red cliff.
- **Rock:** a natural arch, tilted slabs like claws, a cliff with a carved face for an entrance, a carved temple front in a canyon wall.
- **Statues:** torso without arms on a plinth, blindfolded crowned bust, hooded figure, gargoyles, a dragon's head that spouts water.
- **Giant swords** stuck in the ground with steps around them.
- **Nature:** curled giant root or wave with something hanging in it, twisted trees with bare forked trunks and hanging leaves, a sinkhole with a pool, an overgrown pit in a forest floor.
- **Halls:** black hall with red carpet and red light, round shaft with galleries and one beam from above, sewers with barred arches, a walk between two pools to a dark door.
- **Gates and walls:** dark bridge with spiked towers, low stone fence with iron bars, black iron gate, a red wooden gate on a hill with worn steps.
- **Scaffolds:** watchtower on crossed beams, wooden stairs round a castle wall, cranes with chains, broken chain bridge.
- **Fire and metal:** copper pipes and cogs, furnaces with three chimneys, hanging hooks.

Leave out what doesn't belong: modern houses, space bases, trains, farms, jokes and banners with faces.

## A lair for each group
Suggestions. Every lair has: something you see from about 60 blocks away, a worn path or marks that lead in, an entrance at least 3 wide and 3 high, a short way in with a bend so that you don't see the beast at once, and a room in which its fight works (an `Arena`: at least 25 across, round, and nothing to hide behind; see `ADDING_A_LAIR.md`). Loot at the far end. Traces of former hunters.

| Group | Outside | Inside |
|---|---|---|
| Water | A broken ship's hull or a huge stone head at the water's edge; on open ocean a reef that rises to an arch | A half-flooded grotto with dry ledges, so that nobody has to fight only under water |
| Plains | A long barrow with a broken stone front, standing stones, old carts and spears | A round burial hall under stone ribs |
| Forest | A giant hollow stump or an uprooted tree whose roots make the gate; bare forked trunks around | A root hall with a beam of light from above |
| Swamp | A crooked tent of sticks and hides over the way down, two smaller ones, and a pond with an old tree | A witch's cave under the pond, with a closed roof: half a block of water with lily pads and islands of mud, two thin waterfalls, glow berries, a shelf with a cauldron |
| Snow | A crevasse between big straight spikes of ice that point in all directions, frozen banners and a frozen hunter's camp | An ice cave with a frozen pool and bones in the ice |
| Mountain | A carved face in the cliff or a broken watchtower on crossed beams, worn stairs up to it | A cave behind it, open to the sky on one side |
| Desert | One giant skeleton with spikes along its back. Outside are the hollow skull, the neck that reaches down into the sand and the spikes | A round hall inside its chest, closed and below the sand, with a dome of stairs, the backbone along the roof and into the ground behind it, and thick ribs that end high on the walls |
| Jungle | An overgrown sinkhole with worn steps round its wall and a waterfall | The floor of the sinkhole with a pool, and a temple hall behind |
| Upper caves, Quarrymole | Molehills that lead to a hole through old mine props | A round den of earth with roots in its roof |
| Upper caves, Hushmoth | A pale stone moth over a door in the cave wall | A round reading room with a gallery, a painted sky and a moth in the carpet |
| Deep ocean, Inkhook | Eight stone arms that curl up from the sea bed, some break the surface | A flooded cave under a crater, with bubble streams and air pockets |
| Deep caves | A cracked wall of deepslate tiles with a round broken gate | A round black shaft with galleries, one cold light |
| Nether | A blackstone gate with horns and hanging chains, a skull half in the wall | A red-lit hall, lava behind bars, islands of soul sand |

**Archivist camps** (31 December): round, behind a low bank of earth with leaning, sharpened stakes and a gate of two crossed, bent timbers. About the fire: the big archive tent with their book and their barrel, two sleeping tents, a lookout with a red flag, a barred cage with a roof of its own, a frame with chains, a stone with a rune. Four layouts, which differ in where each of them stands. The tents are drawn by `Tents`, which the hunters at the snow lair use too. **The Keymaster's hold:** a black dome in the grip of eight horns, with a keyhole as its door that glows red. Inside a round hall under a red dome with black ribs, pillars to hide behind from his keys, keys on the walls, and the cage in a niche at the back.

Keep each lair small enough to build in a few pieces. Everything goes through `BuiltPiece`, which cuts at chunk borders by itself: anything random must come from `chance(x, y, z, bound)`, not from the random source, or the halves won't match.
