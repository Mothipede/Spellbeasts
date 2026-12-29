# Spellbeasts

A Fabric mod for Minecraft 26.4.1. Work in progress.

Magic lives in wild beasts. Heat your weapon at a campfire, hunt a beast, and land the last blow while the weapon still glows: its power moves into the weapon. Feed it to make it stronger, or keep the beast in a book and let it fight beside you.

- Eight beasts, each with its own places, signs and weak spot
- Every beast does something different in weapons, bows, tools, shields and armour
- Pairs: two beasts in one item that do more together
- Binders, who hunt beasts too and will take yours
- Cursed nights, with curses that have a gift and a catch
- A journal that writes itself
- Old Cinder, the first boss. For now he only comes with a command
- Everything can be tried with `/spellbeasts` (needs cheats)

How to play and what to try first: [docs/PLAYTEST.md](docs/PLAYTEST.md). The design: [docs/SPEC.md](docs/SPEC.md).

## What you need

- Minecraft 26.4.1
- Fabric Loader 0.20.0 or newer
- Fabric API 0.170.1+26.4.1 or newer

## Building

You need Java 25.

    ./gradlew build

On Windows: `gradlew build`. The jar is in `build/libs`.

Tests: `./gradlew runGameTest` runs the fights on a server. `./gradlew runClientGameTest` starts the game and puts pictures into `build/pictures`.
