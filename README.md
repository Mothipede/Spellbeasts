# Spellbeasts

Two Fabric mods for Minecraft 26.4.1, made from one project:

- **Spellbeasts** (`base/`): beasts replace enchanting. Make a map, follow it to a lair, beat what lives there, and your gear gets a normal enchantment.
- **Spellbeasts Extended** (`extended/`): needs the first one and adds much more to it. A portal leads to the Rune Wilds, where curse beasts roam and the biggest bosses wait.

**Early version.** Automatic tests check the rules, but hardly anyone has played it. Expect rough balance, and back up your world.

## Spellbeasts

- **Beasts in every kind of land**, each with its own places, enchantments and one trick that beats it, and a rare, stronger version
- **Lairs** to find with maps from the enchanting table
- **Runes**, which let your gear and your books learn from a win
- **Six spell bosses** that hardly anyone ever sees, now and then in a lair
- **A bestiary** that fills in with what you find out
- **Archivists**, who camp in the wild, and the Keymaster in his hold
- **Curses** for those who lose
- **New fights** with the Ender Dragon and the Wither

[docs/base-mod/WHAT_TO_TRY_FIRST.md](docs/base-mod/WHAT_TO_TRY_FIRST.md) shows it all in 15 minutes.

## Spellbeasts Extended

There is a second world to find, and there not every beast waits in a lair.

- **Cursed nights**: every fifth night in the Rune Wilds, Clingers come until the morning
- **Curse beasts**, which roam only there, each in its own lands. Every hit keeps their curse on you for longer
- **The Rune Wilds**, a world of red forests, black spires, golden plains and lakes of black oil, with its own metal, runesilver
- **Shifters** in the arenas there, and The Founder, the boss of the bosses, in its colosseum

### Your first hunt

1. Put a rune on your gear, so that a win counts for it.
2. Follow a map to a lair.
3. Find the beast's trick. When sparks fly over its head, it takes double damage.
4. Beat it, and it gives your gear one of its enchantments.

Want to try things quickly? With cheats on, `/spellbeasts kit` gives you gear and `/spellbeasts summon razorback 1` a first opponent. [docs/PLAYTEST.md](docs/PLAYTEST.md) explains everything, tricks included.

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) 0.20.0 or newer for Minecraft 26.4.1.
2. Put Fabric API 0.170.1+26.4.1 or newer and the Spellbeasts jar into the `mods` folder. For Extended put its jar there too, of the same version.

On a server, the server and every player need the same ones.

## Good to know

- Settings are in `config/spellbeasts.json`, those of Extended in `config/spellbeasts_extended.json`. Restart the game after a change.
- Lairs, camps and the other places only appear in newly made land.
- In Peaceful, wild beasts vanish.
- It runs together with about 60 popular mods, such as Sodium, Iris, JEI, Lootr and Xaero's maps. Lairs also appear in the biomes of Terralith and Biomes O' Plenty.
- Which shader packs go well with it is in [docs/SHADER_PACKS.md](docs/SHADER_PACKS.md).

## Build it yourself

You need Java 25. On Windows, write `gradlew` instead of `./gradlew`.

    ./gradlew assemble                      both jars, in base/build/libs and extended/build/libs
    ./gradlew :base:runGameTest             the tests of the base mod by itself, on a server
    ./gradlew :extended:runGameTest         the tests of both mods together
    ./gradlew :base:runClientGameTest       starts the game and takes pictures; the same with :extended

Extended is built on the base mod, and the base mod knows nothing about it. What Extended needs from there is a small hook that any mod could use. A change that players of the base mod should get goes in `base/`, all else in `extended/`.

To change something, start with [docs/WORKING_ON_THE_MOD.md](docs/WORKING_ON_THE_MOD.md). To add a beast, read [docs/ADDING_A_BEAST.md](docs/ADDING_A_BEAST.md). The design is in [docs/SPEC.md](docs/SPEC.md) and [docs/FIGHTS.md](docs/FIGHTS.md).
