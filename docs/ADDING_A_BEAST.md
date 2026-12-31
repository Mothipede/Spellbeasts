# Adding a beast

A beast is one folder of code, one folder of client code, its art and a few small data files. Nothing shared needs editing except one line in `Modules` and one in `ClientModules`, and for Extended one entry in `WildBeasts`. **The Emberwolf is the full example**: copy its files and change them.

`docs/FIGHTS.md` says how the beast fights, `docs/POWERS.md` what it does in an item.

## Rules
1. **Small.** The clearest code that does the job. No hook, option or class without a real use today. If two beasts need the same thing, it goes into the shared code.
2. **Comments** on every class and method, and on every line whose reason isn't obvious. Say *why*, in plain words. Change them in the same commit as the code.
3. **No loose ends**: no dead code, unused files or TODOs.
4. **Shader packs**: only the render types the shared renderer uses. No shaders, no direct OpenGL.
5. **Dedicated server**: nothing from `net.minecraft.client` outside `src/client`. The server decides everything.
6. **No scans every tick.** Once a second is nearly always enough.
7. Read your own diff as a stranger who wants to find a mistake, before you call it done.

## Files
The beast itself is in the base mod, `base/`. What it does in an item, when it comes by itself, its bait and its page in the journal belong to Extended, `extended/`. With `<id>` as `emberwolf` and `<Name>` as `Emberwolf`:

| File | What |
|---|---|
| `base/src/main/java/dev/spellbeasts/beast/<id>/<Name>Module.java` | Its data, and `register()` |
| `base/src/main/java/dev/spellbeasts/beast/<id>/<Name>.java` | How it fights |
| `extended/src/main/java/dev/spellbeasts/beast/<id>/<Name>Power.java` | What it does in an item |
| `base/src/client/java/dev/spellbeasts/client/beast/<id>/<Name>ClientModule.java` | Registers model and renderer |
| `base/src/client/java/dev/spellbeasts/client/beast/<id>/<Name>Renderer.java` | Joins shape, animations and textures |
| `art/models/<id>.model`, `art/beasts/<Name>.java` | The art; see `art/README.md` |
| `base/src/main/lang/<id>.json` | Text. Merged into `en_us.json` by the build |
| `base/src/main/sounds/<id>.json` | Sounds, each with a subtitle. Merged into `sounds.json` |
| `base/src/main/resources/data/spellbeasts/loot_table/entities/<id>.json` | Ordinary drops |
| `extended/src/main/resources/data/spellbeasts/tags/worldgen/biome/spawns/<id>.json` | Where it lives |
| `base/src/gametest/java/dev/spellbeasts/test/<Name>Tests.java` | Its tests. Found by the name ending in `Tests` |

Then add `<Name>Module::register` to `Modules` and `<Name>ClientModule::register` to `ClientModules`, and what Extended knows about it to `WildBeasts` there. The spawn egg, essence and beast book come by themselves, in the beast's colour.

## The fight
`BeastEntity` (and its parent `Fighter`) does levels, rhythm, aiming, the open state, leaving, capture and helping from a book. A beast says three things:

```java
/** What to do next, or null to keep moving. Asked once it has rested. */
protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
    return distance < SNAP.reach() ? SNAP : null;
}

/** Makes the attack happen. Turning, animation and timing are done already. */
protected void tickAttack(ServerLevel level, Attack attack, int tick) {
    if (attack.isActive(tick)) {
        strikeInFront(attack, 90);
    }
}

/** How it moves in between. Leave it out to walk up to the target. */
protected void moveInFight(LivingEntity target, double distance) { ... }
```

- `new Attack("snap", 12, 3, 10, 2, 2.5F)`: name, wind-up, active and recovery ticks, reach, damage at level III. A wind-up under 12 ticks is refused. The name must have an animation.
- Hit with `strike`, `strikeInFront` or `strikeAround`, never with `hurtServer`: they handle levels, helpers pets and villagers next to the fight, walls, and hitting each victim once. For anything that isn't its own body, like a bolt or a stone, call `strike` with a damage source: that one goes wherever you say, and a shield only stops it from the side it comes from. `onStrike` is the place for fire, throws and the like. Throw with `toss`: it never sends a player into lava or the void. Straight up with `Targets.lift`, by a height in blocks.
- `open(ticks)` when its trick is solved: it stands still and takes double damage, and everyone who sees it learns the trick for their journal. `openByChance(ticks)` if something else opens it, like a shield anyone would raise. `trickWorked()` if the trick does something other than open it.
- `onAppear` brings a pack. Spawn the others with `EntitySpawnReason.REINFORCEMENT`.
- Clear up what it changed in the world when it dies *and* when it is unloaded.
- `isEdgeAhead` before a dash, `WingControl` for a flier. What it throws or leaves on the ground for a moment extends `Fleeting` and is registered with `ModEntities.fleeting`; on the client, `ThingRenderer` or `BlockThingRenderer` draws it.

## The power
Extend `BeastPower`, override only the hooks it uses, and give it to the beast in `WildBeasts` with `.power(new <Name>Power())`.

```java
/** Burns what the item hits. */
final class EmberwolfPower extends BeastPower {
    private static final ByLevel SECONDS = new ByLevel(3, 4, 6, 8, 10, 12, 15);

    @Override
    public void onHit(PowerUse use, Hit hit) {
        // Only if the blow lands: a shield also stops the fire.
        hit.afterwards(() -> hit.target().igniteForSeconds(use.at(SECONDS)));
    }

    @Override
    protected Object[] numbers(Family family, int level) {
        return family == Family.MELEE ? new Object[]{SECONDS.text(level)} : super.numbers(family, level);
    }
}
```

- Text: `"power.spellbeasts.<id>.<family>": "burns for %s s"` for `melee`, `ranged`, `tools`, `guard` and `armour`. All five are shown to players, so all five are needed.
- Damage only through `PowerDamage.hurt` or `hit.add`. Groups only through `PowerTargets.hostilesNear`. Holding, slowing or robbing only if `Targets.canControl`. Throwing or pulling with `Targets.toss`, straight up with `Targets.lift`, and only if `PowerTargets.tryThrow` allows it. More blocks with `ExtraBlocks.mine`, or `mineSneaking` from `onSneakUse`.
- `use.tryUse(ticks)` is a pause, `use.count(n)` counts to n, `use.modify(attribute, ...)` lasts while the item is worn.
- Nothing a power causes sets off another power.

## The journal
It gets a page by itself. Its three texts are in `extended/src/main/lang/journal.json`: `journal.spellbeasts.<id>.signs`, `.hint` and `.trick`. A player reads the hint after a lost fight and the trick once it has worked. A fourth, `.enchantments`, names the enchantments of the game that it is really like, not those it is only partly, as in the table of `docs/POWERS.md`; leave it out if there are none. The painted head is `textures/gui/sprites/journal/<id>.png`, from `art/README.md`.
It gets a page by itself. Its three texts are in `extended/src/main/lang/journal.json`: `journal.spellbeasts.<id>.signs`, `.hint` and `.trick`. A player reads the hint after a lost fight and the trick once it has worked. If it makes a pair with another beast, `.pair` hints at that once it is taken, on the pages of both. The painted head is `textures/gui/sprites/journal/<id>.png`, from `art/README.md`.

## Art
```
art\run.ps1 <Name>
```
writes the textures. The build writes `<Name>Shape` and `<Name>Animations` from the model file by itself. Register the shape with `Shown.layer` and the renderer with `Shown.entity`. `BeastAnimations.of(<Name>Animations.ALL, ...)` finds the animations by the names of the attacks; one called `fly` plays by itself while the renderer's `flight` says that it flies. A beast that needs nothing of its own is drawn by `PlainBeastRenderer`, without a class. In the renderer, the numbers of `Gait` are the `stride` and `duty` of the model's `step` lines, so that feet don't slide. Files: `<id>.png`, and `<id>_glow.png` or `<id>_glow_0.png` to `_3.png` for what glows. For other looks override `skin(state)` and `glow(state)`. For lights that go on while it uses them, let `flare(state)` name them: `"saw"` stands for `<id>_saw_glow.png`, and for `<id>_b_saw_glow.png`, `<id>_rare_saw_glow.png` and `<id>_rare_b_saw_glow.png`.

**Skins and size:** every beast needs four: `<id>`, `<id>_b`, `<id>_rare` and `<id>_rare_b`. The game picks A or B by chance. A rare one must look dangerous and unlike the usual one at first sight: darker, with parts that it fights with. `.rareScale(1.3F)` in the module makes it bigger, `.scale(...)` makes all of them bigger.

**Bait and sleep:** `.bait(Items.MUTTON).sleepsAtSunrise()` in `WildBeasts`, and looping animations called `eat` and `sleep` in the model file: they are found by their names. `<id>_asleep.png` and `<id>_asleep_glow.png` (and those of the other three skins) are used by themselves if they exist; without the second one it doesn't glow in its sleep. All the rest is in `CalmGoal`. Whatever the beast does by itself every tick, outside a goal, must ask `isDistracted()` first.

## Data
Biomes: `{"values": ["minecraft:plains", "#minecraft:is_taiga"]}`. Time, weather and place go into `.spawns((level, pos, hunter) -> ...)` in `WildBeasts`.

Sounds: `.sounds(AMBIENT, HURT, DEATH)` in the module gives it its three usual ones (null if it has no voice). A creature's voice is made in `art/voices/Recipes.java` (see `art/README.md`), so that it doesn't sound like a vanilla mob. Only stone, water, chains and the like are borrowed: `"beast.<id>.dig": {"subtitle": "subtitles.spellbeasts.beast.<id>.dig", "sounds": [{"name": "minecraft:block.stone.break", "type": "event", "pitch": 0.7}]}`, registered with `ModSounds.register("beast.<id>.dig")`.

Loot: write `"modifier": [{"type": "minecraft:set_count", ...}]` and `"condition"`. The older `"functions"` and `"conditions"` are ignored **without an error**.

## Tests and pictures
```
gradlew :base:runGameTest                       server tests of the base mod
gradlew :extended:runGameTest                   server tests of both mods together
gradlew :base:runClientGameTest -Pbeast=<id>    pictures of one beast, about two minutes
gradlew :base:runClientGameTest -Pbeast=clip_<id>   films a fight, as single pictures in base/build/run/clientGameTest/screenshots
gradlew :extended:runClientGameTest             pictures of all of them, with Extended
gradlew build                                   all of it, and the jars in base/build/libs and extended/build/libs
```
- `Fixtures` has what tests need: a floor, a real player, beasts that stand still; `ExtendedFixtures` has hot items.
- Test each attack's timing and dodge, the trick (and that it doesn't work otherwise), low health, drops, and each family with its numbers.
- Each test stands between barrier walls, with others right behind them and little land loaded. A beast that flies or runs out of its test needs `padding`, a start outside the walls and loaded chunks: see `GoldwingTests.withoutANestItDropsTheLootWhereItLands`.
- The pictures need no code. They end up in `build/pictures/<id>.png`: all sides, night, each attack at its wind-up and strike, open, eating, asleep, dying. **Look at them**: floating feet, clipping, missing glow, wrong size.
- If the client sits at the title screen for minutes, the test library has locked up. Stop it and run it again.
- In the game: `/spellbeasts summon <id> 3`, `/spellbeasts give <id> 5`, `/spellbeasts kit`, `/spellbeasts heat`, `/spellbeasts tracks`.

## Working next to others
```
git worktree add ../<id> -b <id> main
```
Work only in that folder and commit in small steps. Shared code changes go in commits of their own, so they can be picked. Merge `main` before you finish, and test the **commit**, not your working copy: an uncommitted file can hide a mistake.
