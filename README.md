# Spellbeasts

Two Fabric mods for Minecraft 26.4.1, made from one project:

- **Spellbeasts** (`base/`): beasts replace enchanting. Make a map, follow it to a lair, beat what lives there, and your gear gets a normal enchantment.
- **Spellbeasts Extended** (`extended/`): needs the first one and adds much more to it. Catch the beasts in your weapons, hunt them by night, and find the Bookwild and its bosses.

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

Heat your sword at a campfire, track a burning wolf through the night, and land the last blow while the blade still glows. Now your sword burns. Do it with a pickaxe, and it smelts what you mine.

- **Fourteen beasts** in the Overworld and the Nether, each with its own places, signs and one trick that beats it
- **A different power for each kind of item**: weapons, bows, tools, shields and rods, armor
- **Pairs**: some beasts do more together in one item
- **Beast books**: catch a weak beast in a chained book and let it fight beside you
- **Cursed nights**: three curses with a gift and a catch
- **Archivists**, who camp in the wild and steal beasts from your weapon
- **The Bookwild**, a world of red forests, black spires, golden plains and lakes of black oil, with its own metal
- **Five bosses** in fortresses there. Their hammers improve anvils, smithing tables, enchanting tables and grindstones for the whole world
- **Small places to discover**: hides, dens, broken wagons and drowned reading rooms
- **Bait**, and beasts that remember whom they have beaten
- **A journal** that writes itself as you learn

### Your first hunt

1. Hold a weapon, sneak and use it on a lit campfire. It stays red hot for 5 minutes. Water cools it.
2. Go outside at night and follow the glowing pawprints.
3. Find the beast's trick. When sparks fly over its head, it takes double damage.
4. Last blow hot: the beast is in your weapon. Last blow cold: you get essence, which feeds a beast you already have.

If you die, your strongest beast breaks out and waits by your things.

Want to try things quickly? With cheats on, `/spellbeasts kit` gives you gear and `/spellbeasts summon razorback 1` a first opponent. [docs/PLAYTEST.md](docs/PLAYTEST.md) explains everything, tricks included.

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) 0.20.0 or newer for Minecraft 26.4.1.
2. Put Fabric API 0.170.1+26.4.1 or newer and the Spellbeasts jar into the `mods` folder. For Extended put its jar there too, of the same version.

On a server, the server and every player need the same ones.

## Good to know

- Settings are in `config/spellbeasts.json`, those of Extended in `config/spellbeasts_extended.json`. Restart the game after a change.
- With Extended, enchanting tables offer nothing above level II until a boss's hammer improves them. To turn that off, set `weakEnchantingTables` to `false`.
- Lairs, camps and the other places only appear in newly made land.
- In Peaceful, wild beasts vanish.
- Shader packs haven't been tested yet.

## Build it yourself

You need Java 25. On Windows, write `gradlew` instead of `./gradlew`.

    ./gradlew assemble                      both jars, in base/build/libs and extended/build/libs
    ./gradlew :base:runGameTest             the tests of the base mod by itself, on a server
    ./gradlew :extended:runGameTest         the tests of both mods together
    ./gradlew :base:runClientGameTest       starts the game and takes pictures; the same with :extended

Extended is built on the base mod, and the base mod knows nothing about it. What Extended needs from there is a small hook that any mod could use. A change that players of the base mod should get goes in `base/`, all else in `extended/`.

To change something, start with [docs/WORKING_ON_THE_MOD.md](docs/WORKING_ON_THE_MOD.md). To add a beast, read [docs/ADDING_A_BEAST.md](docs/ADDING_A_BEAST.md). The design is in [docs/SPEC.md](docs/SPEC.md), [docs/POWERS.md](docs/POWERS.md) and [docs/FIGHTS.md](docs/FIGHTS.md).
