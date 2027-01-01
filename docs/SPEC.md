# Spellbeasts: master design and contracts

**Magic lives in wild beasts, and it goes into whatever you kill them with.** Finish the burning wolf with your sword, and your sword burns.

Fabric, Minecraft 26.4.1, Mojang's own names (the game is no longer obfuscated), Java 25. The only dependency is Fabric API. It must run beside Sodium, Iris, Lithium, C2ME, Entity Texture Features and Distant Horizons.

## What the player wants from it
- Works in any survival world. Feels like vanilla Minecraft: pixel art at vanilla resolution, blocky models, vanilla-style sounds and text.
- Fun that changes how you play, not a gimmick. Every fight is different: one clear trick per beast that a player can work out by watching it.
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
2. **Heat your weapon.** Sneak and use a weapon or tool on a lit campfire, fire, lava or a lava cauldron: it glows **red hot** for 5 minutes. It lights things it hits, and it can hold a beast. Water or rain cools it (rain slowly). Heated items show a glow and a timer in the tooltip.
3. **Finish the beast with the hot item.** The killing item takes the beast. A cold kill gives only essence and ordinary drops. Projectiles count for the bow, crossbow or trident that fired them. A bare-handed kill while you are on fire puts it in the chestplate you wear, hot or not. Without one it is a cold kill.
4. **Use it.** A beast does one good thing for each family of items: melee, ranged, tools, shield and rod, armour. Emberwolf burns what you hit, smelts what you mine and scorches whoever hits you.
5. **Feed it.** Essence of its kind raises its level, up to V.
6. **Lose it.** If you die, your strongest beast breaks out and stands over your dropped gear, wild again, at its full level. Kill it with a hot item to get it back. If you die in the void, it comes back to you in a beast book when you respawn. When an item breaks, its beasts break out in the same way: the strongest first, the next one when you have killed or caught it (not on a mob or in a dispenser: there they are lost).

**Levels.** Beasts come at level I to V by distance from spawn and local difficulty; Elders' kin go to VII. Higher level means tougher and a stronger power.
**Capacity.** Wood, stone, copper, gold, iron and vanilla armour hold 1 beast; diamond tools and weapons, bow, crossbow, trident and mace 2; netherite tools and weapons 3; everything of runesilver 5. Vanilla enchantments still work alongside.
**Enchanting table.** With config `weakEnchantingTables` (default true) tables offer nothing above level II. Books, loot and villagers stay as they are.

## Beasts of the normal world
| Id | Power | Lives in | The trick |
|---|---|---|---|
| `emberwolf` | fire | plains, savanna, taiga; packs of 3-4 at night | The pack circles and takes turns lunging. Rain or a water splash puts them out: no fire, half speed for 6 s. |
| `razorback` | sharpness | forests, dark forest, swamp | Paws the ground, then charges in a line. If it hits a wall it sticks fast for 2.5 s and takes double damage. |
| `goldwing` | fortune | windswept hills and forests, savanna plateau, cherry grove | Large magpie. Steals a gem or ingot, flies to its tree nest. Follow it; hooked with a fishing rod it drops to the ground. |
| `stormheron` | lightning | rivers, beaches, swamps, mangroves; most in rain | Marks the ground, then calls a bolt. A lightning rod catches the bolt and stuns the bird. |
| `anvilback` | unbreaking | badlands, desert, stony shore | Heavy tortoise. The shell blocks hits and wears weapons. It rears up to stamp: hit the belly then. |
| `quarrymole` | efficiency | underground, stone layers, near players who mine | Bursts from the wall, digs back in. Bright light in its face stuns it: hold or place a lantern. |
| `hushmoth` | silk touch | lush caves, dripstone, deep dark edges | Cave sound fades out when it is close behind you. Turning to look at it makes it freeze; hit it then. |
| `mending_stag` | mending | flower forest, birch, meadow | Heals its herd. A goat horn scatters the herd, so you can catch it alone. |
| `leadtoad` | weight | Nether: basalt deltas, nether wastes, crimson forest | Heavy on the ground, light in the air: hit it while it hops. |
| `mockmonkey` | multishot | jungles; three in the trees | Copies you. Jump just after one has landed, and it misses its branch. |
| `rimehare` | ice | snowy land, ice caves | Lays ice round you and under you, and shatters it. Break a piece first and it falls. |

**The curses** (the mid-game Banemoor idea: random fights, strong loot with a nasty catch). After a player has caught 3 beasts, a night can be cursed, at most every third. A curse then comes for that player, besides whatever else is about. The sky warns when it begins. Ten seconds of fire lift any curse from an item.
| Id | Gift and catch | Fight |
|---|---|---|
| `clinger` | An item that can't be thrown away or taken off, but stays with you through death | Drops onto your back; shake it off by jumping into a wall or water |
| `gone_cat` | Blade makes you invisible while you stand still; you take more damage while moving | Invisible until it pounces; leaves pawprints and moves grass particles |
| `glutton_hound` | Hits feed you; you get hungry twice as fast | Eats food from your hotbar mid-fight and heals; poisoned or rotten food makes it sick |

**The curse beasts of the Bookwild:** `grudge_goat`, `pale_adder` and `bone_vulture` roam there together with the three above, and nothing else does. They can't be caught and give no power. Their main attack leaves a lasting effect on the player, see `docs/FIGHTS.md`.

## Powers
Each beast defines one `BeastPower` with one effect for each item family. Every effect listed in `docs/POWERS.md` must do something you can see and feel. Pairs in one item can combine: `emberwolf+stormheron` heavy hits explode (no block damage); `quarrymole+goldwing` mines the whole ore vein (cap 32); `hushmoth+razorback` triples a blow from behind. Two more are in `docs/POWERS.md`.
**Beast book:** use a captured book anywhere and the beast fights beside you for 20 to 40 s, then goes back into the book and rests. One at a time. Each beast helps in its own way: Emberwolf burns your target, Goldwing brings you the drops, Mending Stag heals you. Curses refuse. Sneak and use the book to set the beast free instead, wild, so you can finish it with a hot item.

## Capture
**Chained book** (book + `iron_chain` + amethyst): throw at a beast below a quarter of its health. It becomes a `beast_book` with that beast and level. Use it to call the beast to your side, sneak and use it to set the beast free, or use it on a chiseled bookshelf to open the Bookwild.

## The Bookwild (dimension)
Generated from code and data, never by hand. Five biomes: Red Forest (`paper_forest`), White Grove (`blank_page`), Black Spires (`black_spires`), Golden Plains (`golden_plains`) and Black Lakes (`ink_fen`), with round caves of red wax below. The lakes are thick oil that nobody should swim in. **Runesilver ore** grows only in the caves. Every beast that lives here keeps to the biomes that fit it, at levels III to V.

**Runesilver gear** is made at a smithing table from a diamond piece, one ingot and a runic upgrade, and keeps what was on the piece. Runic upgrades lie in the dungeons below the ruins (`chests/archivist_ruin`) and can be copied with diamonds. The gear has the raw strength of diamond. Its enchantments go one level past their maximum. The first win over the boss of the bosses (`LastLevel`; he isn't built yet) gives three levels on every enchantment of gear with a rune. From then on beasts can raise all of that player's gear one level further, so runesilver to +2 and everything else to +1. Books stay at the maximum. Tooltips show each level out of the highest that this player can reach and, while H is held, what each enchantment does (`EnchantmentStats`). The levels count on as the game does, except these two on runesilver:

| | Maximum | +1 | +2 |
|---|---|---|---|
| Sharpness | V: +3 damage | VI: +5 | VII: +7 |
| Protection, full set | IV: 64% blocked | V: 85% | VI: 90% |

Curses and the enchantments that a higher level would do nothing for stay at their maximum: Channeling, Depth Strider, Flame, Infinity, Mending and Silk Touch (tag `stays_at_maximum`). On runesilver all enchantments go together. With both Fortune and Silk Touch, a player gets Silk Touch while sneaking and Fortune otherwise. An anvil keeps levels past the maximum, but only an improved one makes them, as before.

**Way in:** two chiseled bookshelves with one block of air between them. Use any beast book on one, and the gap opens like a page for 30 s. The same page stands on the other side. The book isn't used up. After a death in the Bookwild an empty chained book does it too, once.
**Way back:** any beast book works on the same shape there, and a permanent return page stands at the arrival spot, so nobody can be stranded.

**Binders** want every beast locked up. Iron-masked, with chained books. `binder_catcher` (three hits with an empty book pull the strongest beast out of the item in your hand; kill him to get it back in a book), `binder_warden` (shield and mace, called Binder Guard in the game), `binder_scribe` (ranged ink that blinds). Camps with caged beasts also appear in the normal world.

**Fortresses:** seven kinds, one for each Elder but Hundredhide, assembled by code from the same few small room pieces. In each a **Keymaster** guards the key: he pulls a beast out of your weapon and sets it on you; beat it with that weapon and it jumps back in.

**Small places** (`places/`): hunter's hide, beast den, broken wagon and, in the Ink Fen, the drowned reading room. Each is one piece of 13x13 in one chunk with four looks, and is something to read from afar, something to do, something to take and a hint that leads on. One try in every 20x20 chunks for the first three together, 8x8 for the reading room, which needs a deep lake, and 40x40 for camps; land that is too steep or wet stays empty.

## Bosses
Each Elder has its own arena, three phases, a boss bar, music cue, at least five telegraphed attacks, and its own turn on its beast's trick. Each has one normal hitbox.
| Id | Boss | Trick | Elder power |
|---|---|---|---|
| `old_cinder` | First Emberwolf | Tip the water tanks over it | Swim in lava |
| `grandmother_shell` | First Anvilback | Lead her onto a plate that clamps her feet, then climb on her back and hit the crack in her shell | Sneak to shrug off one hit every 20 s |
| `the_quiet_one` | First Hushmoth | The room goes silent; a bell rung near it brings it down | Silent, even to a Warden |
| `long_thunder` | First Stormheron | Raise the rods in the order the clouds light up | Leap into the sky in rain |
| `father_fathom` | First Riptail | It drinks from the nearest basin; its own ink in the water chokes it | Breathe and see under water |
| `hundredhide` | The first beast, on the Blank Page, woken by any four keys | Shifts between wolf, tortoise and heron, each beaten by its beast's trick: ink pool, belly, its own quill as a lightning rod | The weapon that kills it can hold every beast |
| `slow_winter` | First Rimehare | Break its coat of ice with a red-hot weapon, while it blows the fires out | The ice of a shattered creature jumps to the next |
| `nine_swords` | An aurochs, as old as the first Razorback | Pull out the old blade that has come loose. Those you have pulled fly back at it later | Each hit makes the next one stronger until you are hurt |

**Elder hammers** (the Nine Hammers idea): each boss except Slow Winter and Nine Swords drops a hammer. Use it on an anvil, smithing table, enchanting table or grindstone to upgrade that block type **for everyone in the world, permanently**. Two tiers each; Hundredhide's hammer raises all four. Upgrades strengthen gear past netherite.

## Code contracts
Package `dev.spellbeasts`. Client-only code goes in `src/client/java/dev/spellbeasts/client`. There are two mods with these packages, `base/` and `extended/`: see the README. The powers, the journal, heat and all that is caught are Extended.

- **Feature modules.** Each feature registers itself through one class with `public static void register()` (`beast/emberwolf/EmberwolfModule`, and `client/beast/emberwolf/EmberwolfClientModule`). `Modules.java` and `ClientModules.java` hold the only shared lists, and only the lead edits them.
- **Beasts.** `beast/BeastEntity` (extends `Monster`) holds level, the place it appeared, its helper timer (when called from a book) and how it is caught. What it shares with Binders and bosses is in its parent `beast/Fighter`: attacks, the open state (`isOpen()`) and synced animation. `beast/BeastType` holds id, power, colours, biomes and spawn rules. `beast/BeastTypes` is the registry.
- **Storage.** Data component `spellbeasts:beasts` (`BoundBeasts`: list of `{type, level, elder, name}`), and `spellbeasts:heat` (`Heat`: game time it cools). `item/BeastItems` holds all reads and writes. Nobody touches the components directly.
- **Powers.** `power/BeastPower` with a hook for everything that can happen to an item, such as `onHit`, `onBlockMined` or `onGuard`. By default they do nothing. `docs/POWERS.md` says when each one runs. `power/PowerEvents` is the only place that dispatches them.
- **Mixins.** One mixin class per target, in `mixin/`, tiny, calling out to normal code. Prefer Fabric events. Prefix everything added with `spellbeasts$`.
- **Text.** Never edit one shared lang file: each module writes `src/main/lang/<module>.json`, and the build merges them into `en_us.json`.
- **Art.** Textures are painted by our own Java programs in `art/` (one per module), written to the assets folder as PNG, and looked at by eye before they count as done. No game or third-party assets are copied. Enchanted shimmer comes from the vanilla glint layer.
- **Animation.** Vanilla keyframe animations (`AnimationDefinition`). Every attack has a wind-up the player can read, of at least 12 ticks.
- **Sound.** Vanilla sounds, repitched and layered through our own `sounds.json`, so everything has subtitles.
- **Config.** `config/spellbeasts.json`, read once at start, with safe defaults. Extended has its own, `config/spellbeasts_extended.json`.
- **Test command.** `/spellbeasts` (needs operator): `summon <beast> [level]`, `give <beast> [level]`, `heat`, `tracks`, `kit`, `camp`, `key_hall <elder>`, `boss <id>`, `cursednight`, `unbind [player]`, and with the Bookwild also `bookwild`. This is the quick way to try things.

## Done means
1. `gradlew build` is clean and the jar starts on a dedicated server and in the client.
2. Server game tests cover the rules: hot kill binds, cold kill doesn't, capacity, breakout on death, each beast's trick, each power.
3. Client game tests take pictures of every beast, item, block and place, and someone has looked at each picture and fixed what looked wrong.
4. It also starts together with the mods named at the top. Shaders are checked by hand by someone who has Iris; that isn't a test.
5. No errors or missing textures or text in the log.
6. `README.md` and `docs/PLAYTEST.md` say how to install it and what to try first.

## Build order
1. Core: storage, heat, powers, base beast, modules, lang merge, test command, test setup.
2. The eight beasts, their art and all their powers. **First playable jar.**
3. Tracks, nests, chained books, beasts that help from a book, breakout, enchanting change.
4. Curses and cursed nights, Binders and camps.
5. The Bookwild, runesilver, fortresses, Keymaster.
6. Four Elders, Hundredhide, hammers.
7. Balance, full audit, final jar. A playable jar is kept after every stage.
