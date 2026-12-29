# Spellbeasts

A Fabric mod for Minecraft 26.4.1. Magic lives in wild beasts, and it goes into whatever you kill them with.

Heat your sword at a campfire, track a burning wolf through the night, and land the last blow while the blade still glows. Now your sword burns. Do it with a pickaxe, and it smelts what you mine.

**Early version.** Automatic tests check the rules, but hardly anyone has played it. Expect rough balance, and back up your world.

## What is in it

- **Fourteen beasts** in the Overworld and the Nether, each with its own places, signs and one trick that beats it
- **A different power for each kind of item**: weapons, bows, tools, shields and rods, armor
- **Pairs**: some beasts do more together in one item
- **Beast books**: catch a weak beast in a chained book and let it fight beside you
- **Cursed nights**: three curses with a gift and a catch
- **Binders**, who camp in the wild and steal beasts from your weapon
- **The Bookwild**, a world of giant bookcases, paper trees and ink, with its own metal
- **Five bosses** in fortresses there. Their hammers improve anvils, smithing tables, enchanting tables and grindstones for the whole world
- **Small places to discover**: hides, dens, broken wagons and drowned reading rooms
- **Bait**, and beasts that remember whom they have beaten
- **A journal** that writes itself as you learn

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) 0.20.0 or newer for Minecraft 26.4.1.
2. Put Fabric API 0.170.1+26.4.1 or newer and the Spellbeasts jar into the `mods` folder.

On a server, the server and every player need both.

## Your first hunt

1. Hold a weapon, sneak and use it on a lit campfire. It stays red hot for 5 minutes. Water cools it.
2. Go outside at night and follow the glowing pawprints.
3. Find the beast's trick. When sparks fly over its head, it takes double damage.
4. Last blow hot: the beast is in your weapon. Last blow cold: you get essence, which feeds a beast you already have.

If you die, your strongest beast breaks out and waits by your things.

Want to try things quickly? With cheats on, `/spellbeasts kit` gives you gear and `/spellbeasts summon razorback 1` a first opponent. [docs/PLAYTEST.md](docs/PLAYTEST.md) explains everything, tricks included.

## Good to know

- Enchanting tables offer nothing above level II until a boss's hammer improves them. To turn that off, set `weakEnchantingTables` to `false`.
- Settings are in `config/spellbeasts.json`. Restart the game after a change.
- Binder camps, dens and the other places only appear in newly made land.
- In Peaceful, wild beasts vanish.
- Shader packs haven't been tested yet.

## Build it yourself

You need Java 25. On Windows, write `gradlew` instead of `./gradlew`.

    ./gradlew assemble             the jar, in build/libs
    ./gradlew runGameTest          the tests on a server
    ./gradlew runClientGameTest    starts the game and takes pictures

To add a beast, read [docs/ADDING_A_BEAST.md](docs/ADDING_A_BEAST.md). The design is in [docs/SPEC.md](docs/SPEC.md), [docs/POWERS.md](docs/POWERS.md) and [docs/FIGHTS.md](docs/FIGHTS.md).
