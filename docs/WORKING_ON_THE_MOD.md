# Working on the mod

For anyone who wants to change something. What the mod should be is in [base-mod/PLAN.md](base-mod/PLAN.md).

## Two mods in one repository
- `base/` is Spellbeasts. It works by itself and never names anything of Extended.
- `extended/` is Spellbeasts Extended, built on top of it. Where it has to join in, the base mod offers a hook, such as `BeastExtra`.
- `art/` draws the textures and models. [art/README.md](../art/README.md) explains how.

Nothing that once worked is lost. What the base mod no longer has is in `extended/`, and what Extended no longer has is in the history here. [PLAN.md](base-mod/PLAN.md) says under "Taken out" which commit still has it.

## Build and test
You need Java 25. On Windows, write `.\gradlew.bat` instead of `./gradlew`.

| Command | What it does |
|---|---|
| `./gradlew assemble` | Builds both jars, into `base/build/libs` and `extended/build/libs` |
| `./gradlew :base:runGameTest` | Runs the tests of the base mod alone |
| `./gradlew :extended:runGameTest` | Runs the tests of both mods together |
| `./gradlew :base:runGameTest -Ptests=<name>` | Runs only the tests of one thing, such as `razorback` |
| `./gradlew :base:runClientGameTest -Pbeast=<id>` | Takes pictures of one beast, into `base/build/pictures` |
| `-Pmods=<folder>` after a test command, `runClient` or `runServer` | Starts it together with the mod jars in that folder, to see whether we get along |

In a test, never call `runAfterDelay` or `onEachTick` from inside another one of them: that can crash the whole test server by chance. `helper.startSequence().thenExecuteAfter(...)` does the same safely.

## Where to read more
- [ADDING_A_BEAST.md](ADDING_A_BEAST.md): a new beast, step by step
- [base-mod/ADDING_A_LAIR.md](base-mod/ADDING_A_LAIR.md) and [base-mod/BUILDING_STYLE.md](base-mod/BUILDING_STYLE.md): lairs and other buildings
- [FIGHTS.md](FIGHTS.md): what makes a fight fair, and what every attack does
- [SOUND.md](SOUND.md): how sounds are put together

## Names and notes
Everything on GitHub is written for people who don't know what came before.
- **Branches** say what is in them: `bookwild-caves`, `louder-razorback`. No generated names or codes.
- **Titles and commit messages** say in plain words what changed in the game or the code: "The Razorback's razors are bigger".
- **Pull requests** start with what changes for the player and how to try it, and then say what was tested. Leave out how the work was divided and who asked whom.
- **Merge with a normal merge commit**, never squashed, and keep merged branches. Together they show how the mod grew.
- **Comments** in the code explain what the code can't say itself.
