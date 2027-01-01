# Spellbeasts: master design and contracts

**Magic lives in wild beasts.** Beat one, and your gear learns from it.

Fabric, Minecraft 26.4.1, Mojang's own names (the game is no longer obfuscated), Java 25. The only dependency is Fabric API. It must run beside Sodium, Iris, Lithium, C2ME, Entity Texture Features and Distant Horizons.

## What the player wants from it
- Works in any survival world. Feels like vanilla Minecraft: pixel art at vanilla resolution, blocky models, vanilla-style sounds and text.
- Fun that changes how you play, not a gimmick. Every fight is different: one clear trick per ordinary beast that a player can work out by watching it. Bosses and curse beasts have none, they are plain hard fights.
- Beasts live in biomes that make sense for them.
- Limits: no handcrafted worlds, no big hand-built maps, no changes to how vanilla mobs think, nothing that needs unloaded chunks. Small code-built structures are fine.
- No lag: no per-tick world scans, no block-entity spam, particles kept modest.
- **Not big for its own sake.** No beast is heavier than a horse, no boss much bigger than a ravager. They stand out by shape, movement, markings and light.
- **Nothing knows or needs a player's base.** A dirt shack and a castle are the same to this mod. Nothing detects, raids, guards or needs a home.
- **No bloat.** The simplest version that is fun and works really well. If a rule needs a long explanation, cut it.
- **Grounded look.** Creatures look like believable animals with good proportions. Close to vanilla, but looking good comes first.
- **Works with shader packs.** Vanilla render types only: no own shaders, post effects or render targets.

## The core loop
1. **Track.** At night, pawprints in its colour lead towards a beast nearby. Each beast also has a sound you learn to recognise.
2. **Work out its trick and beat it.** Gear with a rune gets one of its enchantments, or a higher level of one it has, just as in a lair (`Rewards`).
3. **Come back for the one that beat you.** A beast that kills you gets a name and returns for you, one level higher.

**Levels.** Wild beasts are always level III. Higher level means tougher.

## Beasts of the normal world
| Id | Lives in | The trick |
|---|---|---|
| `emberwolf` | plains, savanna, taiga; packs of 3-4 at night | The pack circles and takes turns lunging. Rain or a water splash puts them out: no fire, half speed for 6 s. |
| `razorback` | forests, dark forest, swamp | Paws the ground, then charges in a line. If it hits a wall it sticks fast for 2.5 s and takes double damage. |
| `goldwing` | windswept hills and forests, savanna plateau, cherry grove | Large magpie. Steals a gem or ingot, flies off with it and drops it where it lands. Hooked with a fishing rod it drops to the ground. |
| `stormheron` | rivers, beaches, swamps, mangroves; most in rain | Marks the ground, then calls a bolt. It is a boss now, so it has no trick. |
| `anvilback` | badlands, desert, stony shore | Heavy tortoise. The shell blocks hits and wears weapons. It rears up to stamp: hit the belly then. |
| `quarrymole` | underground, stone layers, near players who mine | Bursts from the wall, digs back in. Bright light in its face stuns it: hold or place a lantern. |
| `hushmoth` | lush caves, dripstone, deep dark edges | Cave sound fades out when it is close behind you. Turning to look at it makes it freeze; hit it then. |
| `mending_stag` | flower forest, birch, meadow | Heals its herd. A goat horn scatters the herd, so you can fight it alone. |
| `leadtoad` | Nether: basalt deltas, nether wastes, crimson forest | Heavy on the ground, light in the air: hit it while it hops. |
| `mockmonkey` | jungles; three in the trees | Copies you. Jump just after one has landed, and it misses its branch. |
| `rimehare` | snowy land, ice caves | Lays ice round you and under you, and shatters it. Break a piece first and it falls. |

**The curses** (the mid-game Banemoor idea: random fights, a fright you didn't ask for). They roam the Rune Wilds. Every fifth night is cursed there: a bell tolls, the sky turns green-black, and Clingers come until the morning, which come at no other time. The Overworld has none of this.
| Id | Fight |
|---|---|
| `gone_cat` | Invisible until it pounces; leaves pawprints and moves grass particles |
| `glutton_hound` | Gallops after you, breathes you in and drops its belly on you |
| `clinger` | Crawls very fast, jumps through faces, blinds, and comes back in black mist where it jumped from |

**The curse beasts of the Rune Wilds:** `grudge_goat`, `pale_adder`, `bone_vulture`, `bloat_leech`, `grave_rat`, `horn_snail` and `lure_angler` roam there together with `gone_cat` and `glutton_hound`, and nothing else does. `clinger` only comes on a cursed night. Every blow of a curse beast adds two and a half minutes of its effect on the player, and dying to one adds ten. Nothing ends it sooner, and no curse beast has a trick, see `docs/FIGHTS.md`.

## The Rune Wilds (dimension)
Generated from code and data, never by hand. Five biomes: Red Forest (`paper_forest`), White Grove (`blank_page`), Black Spires (`black_spires`), Golden Plains (`golden_plains`) and Black Lakes (`ink_fen`), with round caves of dusk rock below. The lakes are thick oil that nobody should swim in. **Runesilver ore** grows only in the caves. There is no weather. `LandmarkFeature` builds the sights of each biome, mostly from the game's own blocks. Only curse beasts roam here, at level III, each in the biomes that fit it.

**Runesilver gear** is made at a smithing table from a diamond piece, one ingot and a runesilver upgrade, and keeps what was on the piece. Runesilver upgrades lie in the dungeons below the ruins (`chests/archivist_ruin`) and can be copied with diamonds. The gear has the raw strength of diamond. Its enchantments go one level past their maximum. The first win over the boss of the bosses (`LastLevel`) gives three levels on every enchantment of gear with a rune. From then on beasts can raise all of that player's gear one level further, so runesilver to +2 and everything else to +1. Books stay at the maximum. Tooltips show each level out of the highest that this player can reach and, while H is held, what each enchantment does (`EnchantmentStats`). The levels count on as the game does, except these two on runesilver:

| | Maximum | +1 | +2 |
|---|---|---|---|
| Sharpness | V: +3 damage | VI: +5 | VII: +7 |
| Protection, full set | IV: 64% blocked | V: 85% | VI: 90% |

Curses and the enchantments that a higher level would do nothing for stay at their maximum: Channeling, Depth Strider, Flame, Infinity, Mending and Silk Touch (tag `stays_at_maximum`). On runesilver all enchantments go together. With both Fortune and Silk Touch, a player gets Silk Touch while sneaking and Fortune otherwise. An anvil keeps levels past the maximum, but never makes them.

**Way in and back:** a Rune Portal: a ring round three by three empty blocks, with redstone in the corners and a keystone between two polished blackstone bricks on each side, a Rune Key turned in each keystone, and a splash or lingering bottle of dragon's breath thrown into the middle. It fades in over three seconds, and only then lets anyone through. The portal at the other end builds itself.

**In the bestiary** Extended adds three bookmarks (`client/bestiary/WildPages`): the old portal, which never says what it is made of; the Rune Wilds, with a page for each land, the ruins, the arenas, the Shifters and the temple; and the curses, with a page for each curse beast, what its curse does and where it lives. `WildFinds` notes what a player finds out: a place by being there, a beast by fighting it, a curse by being hit, a shape by seeing it, a tablet by winning it. The Founder isn't mentioned, so that it stays a surprise.

**Binders** want every beast locked up. Iron-masked, with chained books. `binder_catcher` (every chain that hits snatches what you hold and throws it behind him), `binder_warden` (shield and mace, called Binder Guard in the game), `binder_scribe` (ranged ink that blinds). Camps with caged beasts also appear in the normal world.

## Code contracts
Package `dev.spellbeasts`. Client-only code goes in `src/client/java/dev/spellbeasts/client`. There are two mods with these packages, `base/` and `extended/`: see the README. What roams by night, the curses and the Rune Wilds are Extended.

- **Feature modules.** Each feature registers itself through one class with `public static void register()` (`beast/emberwolf/EmberwolfModule`, and `client/beast/emberwolf/EmberwolfClientModule`). `Modules.java` and `ClientModules.java` hold the only shared lists, and only the lead edits them.
- **Beasts.** `beast/BeastEntity` (extends `Monster`) holds level and the place it appeared. What Extended adds to it is in `ExtendedBeast`. What it shares with Binders and bosses is in its parent `beast/Fighter`: attacks, the open state (`isOpen()`) and synced animation. `beast/BeastType` holds id, power, colours, biomes and spawn rules. `beast/BeastTypes` is the registry.
- **Mixins.** One mixin class per target, in `mixin/`, tiny, calling out to normal code. Prefer Fabric events. Prefix everything added with `spellbeasts$`.
- **Text.** Never edit one shared lang file: each module writes `src/main/lang/<module>.json`, and the build merges them into `en_us.json`.
- **Art.** Textures are painted by our own Java programs in `art/` (one per module), written to the assets folder as PNG, and looked at by eye before they count as done. No game or third-party assets are copied. Enchanted shimmer comes from the vanilla glint layer.
- **Animation.** Vanilla keyframe animations (`AnimationDefinition`). Every attack has a wind-up the player can read, of at least 12 ticks.
- **Sound.** Vanilla sounds, repitched and layered through our own `sounds.json`, so everything has subtitles.
- **Config.** `config/spellbeasts.json`, read once at start, with safe defaults. Extended has its own, `config/spellbeasts_extended.json`.
- **Test command.** `/spellbeasts` (needs operator): `summon <beast> [level]`, `tracks`, `kit`, `camp`, `cursednight`, and with the Rune Wilds also `rune_wilds`. This is the quick way to try things.

## Done means
1. `gradlew build` is clean and the jar starts on a dedicated server and in the client.
2. Server game tests cover the rules: what a win gives, each beast's trick, each curse.
3. Client game tests take pictures of every beast, item, block and place, and someone has looked at each picture and fixed what looked wrong.
4. It also starts together with the mods named at the top. Shaders are checked by hand by someone who has Iris; that isn't a test.
5. No errors or missing textures or text in the log.
6. `README.md` and `docs/PLAYTEST.md` say how to install it and what to try first.

## Build order
1. Core: base beast, modules, lang merge, test command, test setup.
2. The eight beasts and their art. **First playable jar.**
3. Tracks, enchanting change.
4. Curses and cursed nights, Binders and camps.
5. The Rune Wilds and runesilver.
6. Shifters, the altar, the colosseum and The Founder.
7. Balance, full audit, final jar. A playable jar is kept after every stage.
