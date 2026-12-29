# Work split

Read `PLAN.md` first. Then `docs/ADDING_A_BEAST.md` for the code rules, `docs/FIGHTS.md` section 1, and `art/README.md` for art.

## For everyone
- **Start from** `claude/project-thread-vrbnh9`, not from `main`. Push to your own branch. **Don't open a pull request.** Say when a branch is ready, and the core thread merges it into `claude/project-thread-vrbnh9`.
- **While pushing to GitHub is refused (403)**, branches travel as git bundles in the project's shared folder:
  - Get the start: `git fetch /mnt/project-files/git/core.bundle claude/project-thread-vrbnh9 && git checkout -b <piece> FETCH_HEAD`. Fetch it again and merge now and then, above all when the core or the lair base has news.
  - Hand over, after every step that compiles: `git bundle create /tmp/<piece>.bundle origin/main..HEAD && cp /tmp/<piece>.bundle /mnt/project-files/git/<piece>.bundle`. Only ever write your own file, named after your piece, for example `7f-scorpion.bundle`. The core thread merges it from there.
  - Try a normal push now and then; once it works, use that.
- `. docs/base-mod/setup.sh` prepares the container. Then `sh ./gradlew assemble`, `sh ./gradlew runGameTest -Ptests=<name>`, `sh ./gradlew runClientGameTest -Pbeast=<id>` (pictures in `build/pictures`). Where the docs say `art\run.ps1 X`: `javac -d build/art/classes $(find art/kit art/beasts art/voices -name '*.java') && java -cp build/art/classes kit.Main X`.
- Edit only the files your piece owns. If you need a change in shared code, make it a small commit of its own and name it when you hand over.
- Text goes in a new `src/main/lang/<piece>.json`, sounds in `src/main/sounds/<piece>.json`. Files are merged by the build; a key may only be in one of them. Put a new beast's journal texts there as well, not in `journal.json`.
- New modules: one line at the end of the list in `Modules` and `ClientModules`. Git keeps both sides there.
- Settings exist already in `SpellbeastsConfig`; use the one for your piece, don't add more without need.
- After a failed test run, run only the failed tests again (`-Ptests=<name>`). The full run takes about 3.5 minutes. At the start of this work one test fails: `place_tests_broken_wagon` (a block floats). It belongs to piece 4.
- Never delete original features. Switch them off or leave them; the core thread parks what goes to the add-on.
- Commit and push after every step that compiles. Containers are not kept.
- Done: tests for your piece pass, you have **looked at** the pictures, and the branch is pushed. Say what you did not check.

## What is there to build on
- `BeastGroup`: the 11 groups with colour, map item, `biomes()` (tag `lairs/<group>`), `lairs()` (structure tag) and `beasts()`.
- `BeastType.Builder.gives(group, enchantments...)`; done for the 15 existing beasts. `.rareAttacks(...)`.
- `BeastEntity.isRare()` / `setRare(true)`: 1.5 times the health and 1.15 times the damage by themselves. `pickAttack` may only choose a rare attack if `isRare()`. `/spellbeasts rare <id> 3` summons one, and the pictures show one.
- **Rare looks:** model parts named `rare_1` to `rare_24` are only drawn on a rare one. `<id>_rare.png` and `<id>_rare_glow.png` replace its textures if they exist.

- **Runes** (`dev.spellbeasts.rune`): `RuneItems.FRAGMENT` and `RuneItems.RUNE` (`spellbeasts:rune_fragment`, `spellbeasts:rune`; four fragments make a rune), `Rewards.win(player, beastType, levels)` (called by itself when a player beats a beast), `Rewards.raiseAll(player, levels)`, `Runes.loseUse(player)`.
- **`SpellbeastsConfig.isExtended()`**: false in the base mod. Everything for the add-on asks it: hunts, heat, essence, books, journal, hammers, big bosses, Bookwild, bait and sleep. Data files can have `"fabric:load_conditions": [{"condition": "spellbeasts:extended"}]`.
- **Tests run with it on**, so that the old ones still pass. What only happens in the base mod goes in a class of tests that starts with `if (SpellbeastsConfig.isExtended()) { helper.succeed(); return; }`; name it `Base<Something>Tests` and run it with `-Pbase`.
- In the base mod every beast notices players within 24 blocks at least, whatever `noticesWithin` says.
- `group.beastsIn(biome)`: the beasts a lair in this biome can hold. The Gravemare is in the Nether's soul sand valleys too.

**Coming from the lair piece:** structures `spellbeasts:lair_<group>`, already named in the tags.

## Pieces
| | Piece | Owns | Start |
|---|---|---|---|
| 0 | **Core and merging** (this thread): runes, anvil, crafting, win reward, always hostile, night spawns off, add-on parts switched off, grindstone, settings, merging, jar, guide | `rune/`, `beast/*.java`, `config/`, `item/`, `power/`, `hammer/`, `journal/`, `Modules` order | now |
| 1 | **Maps**: map at the enchanting table, trail, used up when the lair is reached, librarian trades | new `map/`, enchanting table mixins and screen, `villager_trade` data, `Tracks` | now |
| 2 | **Lair base and the desert lair**: places a lair of several pieces in the right biome, underground and Nether ones too, puts a beast of the group in it (1 in 20 rare), remembers when it is beaten, walls that hold, `/locate` works; and a test that takes pictures of a lair | new `lair/`, `places/PlaceStructure`, `places/DenPiece`, worldgen `lair_*` | now, **urgent** |
| 3a | **Lairs**: water, swamp, snow | `lair/WaterLair` and so on, one class each | after 2 |
| 3b | **Lairs**: plains, forest, jungle, mountain | the same | after 2 |
| 3c | **Lairs**: upper caves, deep caves, Nether | the same | after 2 |
| 4 | **Binders**: camps, caged rare beasts, fragments as drops and in vanilla chests, the Keymaster's new main attack, his hold and key; rework of hide, wagon and drowned reading room | `binder/` except fortresses, `places/` hide, wagon, reading room | now; fragments when the core has them |
| 5 | **Death curse and night hunters** | new `curse/`, `CurseRemoval`, `CursedNight`, `clinger/`, `gonecat/`, `gluttonhound/` | now; `Runes.loseUse` later |
| 6 | **Ender Dragon and Wither** | new `vanillaboss/` and its mixins | now; rewards later |
| 7 | **New beasts**, one thread each: 7a squid, 7b owl, 7c newt, 7d ice bear, 7e penguin, 7f scorpion, 7g dart frog, 7h spider, 7i rock beetle, 7j lava lizard, 7k Switchtail's fight | that beast's own folder, art, text, sounds, tests | now |
| 8 | **Existing beasts**: balance for diamond, rare version, and the new look where the plan asks for one. 8a Riptail (redesign) and Stormheron. 8b Rattlequill and Razorback. 8c Stag (redesign, shown as "Stag"; the id stays `mending_stag`) and Gravemare. 8d Rimehare and Kitefox (both redesign). 8e Goldwing and Anvilback. 8f Mockmonkey (redesign) and Hushmoth (meaner). 8g Quarrymole and Leadtoad. 8h Emberwolf | those beasts' own folders, art, text, sounds, tests | now |

Each new beast (7) comes with its rare version. Ids: `squid`, `owl`, `newt`, `ice_bear`, `penguin`, `scorpion`, `dart_frog`, `web_spider`, `rock_beetle`, `lava_lizard`, `switchtail`; the names players see are up to the thread, in the style of the others (Rattlequill, Leadtoad). `BeastPower` may be left at its default: powers belong to the add-on. New beasts need no bait and no sleep. Voices come from `art/voices/Recipes.java`: add your recipes in a block of their own at the end.

`gives`, for pieces 7: squid `WATER` Riptide, Loyalty, Respiration; owl `FOREST` Protection; newt `SWAMP` Mending; ice bear `SNOW` Knockback; penguin `SNOW` Frost Walker, Knockback; scorpion `DESERT` Breach; dart frog `JUNGLE` Piercing; spider `DEEP_CAVES` Bane of Arthropods; beetle `DEEP_CAVES` Efficiency; lava lizard `NETHER` Fire Protection; Switchtail `JUNGLE` Quick Charge, Projectile Protection. The core thread adds the Gravemare's second home in the Nether with Soul Speed.

## If not everything can run at once
First 2, 1, 4, 8b. Then 3a to 3c, 5, 7, the rest of 8. Then 6.
