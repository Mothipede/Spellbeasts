# Playing Spellbeasts for the first time

Spellbeasts are wild beasts with magic in them. Kill one with a red-hot weapon and its power moves into the weapon.

## 1. Install

1. In the CurseForge app, create a **new custom profile** just for this test: Minecraft **26.4.1**, mod loader **Fabric 0.20.1** or newer. Don't add the mod to a pack you play.
2. Add **Fabric API 0.170.1+26.4.1** or newer to that profile. Nothing else is needed.
3. Open the profile's folder and put the Spellbeasts jar into `mods`. Take the one with the highest stage number, and only one. **Never stage 11:** it freezes while it makes new land.
4. Leave shaders off for the first round.

## 2. The core loop

1. **Heat** a weapon, tool, bow, shield or armour piece: hold it, sneak and use it on a lit campfire, fire, lava or a lava cauldron. It glows red for **5 minutes**, and its tooltip counts down. Water cools all you carry at once, rain cools it slowly.
2. **Hunt** a beast at night. Glowing pawprints lead to it. Every beast has a trick that leaves it **open**: sparks over its head, and it takes double damage.
3. **Last blow hot:** the beast goes into that item. **Last blow cold:** it drops essence of its kind instead.
4. **Feed** it: in your inventory, pick up the essence and left-click it onto the item. That costs 4, 8, 14 and 22 essence for levels II, III, IV and V.
5. **Combine:** the same beast at the same level makes it one level higher, up to V. Two different beasts in one item can make a pair. An item holds 1 beast, diamond tools and weapons, bow, crossbow, trident and mace 2, netherite tools and weapons 3.

**Set free or keep in a book:** craft a chained book from a book, an iron chain and an amethyst shard. Throw it at a beast that has a quarter of its health or less. Use the beast book and the beast fights beside you for a while. Sneak and use it to set the beast free, then finish it hot to move it into an item.

**If you die,** the strongest beast in your gear breaks out and waits where your things lie. Kill it hot to get it back.

## 3. The first half hour

Make a new world: Survival, cheats allowed, difficulty Normal. Stay in Survival for the fights.

1. **Get ready.** `/spellbeasts kit` gives armour, tools, campfires, chained books and food. Put the shield in your other hand. Then `/time set 14000` and `/locate biome minecraft:plains`, and click the coordinates to go there.
2. **First catch.** Place a campfire and heat the sword. `/spellbeasts summon razorback 1`. Stand in front of a tree or a wall, let it charge from a few blocks away and step aside. It gets stuck: hit it. Look at the sword's tooltip.
3. **Essence.** Empty the water bucket on the ground and step in, so that the sword goes cold. `/spellbeasts summon razorback 3` and kill it cold. It drops 4 to 6 essence. Click 4 of them onto the sword: Razorback II.
4. **A real hunt.** Heat the sword again. On the plains, at night, `/weather clear`, then `/spellbeasts tracks`. Emberwolves appear 40 to 80 blocks away. Follow the pawprints. Only the wolf with the **white mane** carries the power. Rain or water puts them out.
5. **Beast book.** `/spellbeasts summon stormheron 2`, weaken it until it sheds scraps of paper, throw a chained book at it. Then use the book, and later sneak and use it.
6. **A pair.** Hold the netherite pickaxe: `/spellbeasts give quarrymole 3`, then `/spellbeasts give goldwing 3`. Mine one block of a coal vein. Hold sneak to mine just one block.
7. **Binders.** Stand on flat, open ground with a hot sword: `/spellbeasts camp`. The camp appears right beside you. Open the cage.
8. **The Keymaster.** On flat, open ground, sword with a beast in hand: `/spellbeasts key_hall old_cinder`. The hall appears in front of you and replaces what is there.
9. **Hammer.** `/give @s spellbeasts:hundredhide_hammer`, use it on an enchanting table and look at the marks in the top right corner of the table's screen.

More commands: `/spellbeasts heat` heats the item in your hand. `summon` and `give` take a level from 1 to 7; without one it is 3. The Creative tab **Spellbeasts** has spawn eggs, beast books and essence for every beast.

`/locate structure spellbeasts:binder_camp` finds a camp in the wild.

## 4. The beasts

"In a weapon" means a sword, axe, spear, mace or trident. In tools, bows, shields and armour each beast does something else; hold it there and read the tooltip.

| Beast | Where and when | How you notice it | Its trick | In a weapon |
|---|---|---|---|---|
| **Emberwolf** | Plains, savanna, taiga. Dry nights | A burning pack circles you | Water puts it out: slow, no leaps. Its leap bounces off a raised shield: open | Sets alight; the fire jumps on when the target dies |
| **Razorback** | Forests, birch, dark forest, swamp. Night | A big boar scrapes the ground three times | Step aside so that it runs into a full, solid block, also one you just placed | More damage |
| **Goldwing** | Windswept hills and forest, savanna plateau, cherry grove. Night until noon | A big magpie rattles and steals a gem or ingot, if you carry one | Hook it with a fishing rod and reel it in, or hit it as it dives | Looting |
| **Stormheron** | Rivers, beaches, swamps. Night, or any time in rain | A blue ring on the ground follows you, then fills | A lightning rod near the ring, under open sky, sends the bolt into the bird | Every fourth full hit is lightning and jumps to others |
| **Anvilback** | Badlands, desert, stony shore. Night | An iron tortoise with heavy steps; leaves you alone until you are close | When it rears up, hit its belly from the front until it topples. Hits on the shell do little and wear out your weapon | Ignores part of the armour, wears slowly and never breaks |
| **Quarrymole** | Underground below y 45, after you mined 24 blocks of stone in 3 minutes | Scratching, cracks and dust for 5 seconds | Hold a lantern and look at it when it comes out. A torch is too dim | Faster attacks |
| **Hushmoth** | Lush and dripstone caves, deep dark. Any time | Cave sounds fade, then two heartbeats | Turn round and look at it: it freezes | More damage from behind or unnoticed |
| **Mending Stag** | Flower forest, birch forest, meadow. Dusk until noon | A leafy stag with three hinds. Peaceful until you hurt one | A goat horn or a bell sends the hinds away. Then a raised shield stops its charge | Kills heal you, and the item repairs itself |

Wild beasts are stronger far from spawn: about one level for every 1200 blocks.

## 5. What else is in the jar

- **Pairs.** *Thunderhead* (Emberwolf + Stormheron, weapons and bows): critical hits and full shots explode. *Backstab* (Hushmoth + Razorback, weapons): up to triple damage from behind. *Motherlode* (Quarrymole + Goldwing, pickaxe): the whole ore vein. *Wide Bore* (Quarrymole + Anvilback, pickaxe and shovel): 3 x 3. *Light Fingers* (Hushmoth + Goldwing, tools): Fortune on ores and crops, Silk Touch on the rest.
- **Binders** camp in forests, taiga, savanna, plains and meadows. The **Catcher** puts a chain on you with each hit. Hit him to shake one off. At three he takes the strongest beast from the item in your hand; kill him to get it back. The **Guard** blocks everything from the front; an axe jams his shield. The **Scribe**, only at higher levels, shoots ink that you can hit back at him.
- **The Keymaster** pulls the beast out of the item in your hand and sets it on you. Only that item hurts it properly. Beat it, and he is open. You never lose the beast.
- **Hammers** improve all anvils, smithing tables, enchanting tables or grindstones in the world, two steps each, for everyone and for good. Until then enchanting tables offer nothing above level II.

## 6. Please look at this especially

No test can judge these.

- [ ] Are the fights fair in iron and in diamond? Which beast is too hard, too easy or just annoying?
- [ ] Do you find out each trick by yourself, without the table above?
- [ ] Do hunts come too often or too rarely? The chance is about one in three, every 3 minutes of the night, while no beast is near.
- [ ] Can you follow the pawprints in the dark and in tall grass?
- [ ] Sounds: nobody has listened to them yet. Too loud, too quiet, wrong?
- [ ] Looks: models, glow and animations at night, by day and in caves.
- [ ] Is it clear at a glance that an item is hot, and that a beast is open?
- [ ] Tooltips: too long? Anything you had to read twice?
- [ ] Is feeding by clicking in the inventory easy to find?
- [ ] Is losing a beast when you die exciting, or just bad?
- [ ] Do the weak enchanting tables bother you?
- [ ] At the end: the same evening with shaders on.

## 7. Known limits

- Many automatic tests pass, but **no person has played a fight yet**, and nothing has been tried with shaders.
- Bosses don't exist yet. So there is no hammer in Survival, and enchanting tables stay weak.
- The Keymaster only comes with the command, and drops just a chained book.
- Tempering at the smithing table needs runesilver, which doesn't exist yet.
- The game doesn't explain heating yet. The recipe for the chained book appears once you have an amethyst shard.
- Camps only appear in land that is newly made.
- A beast is lost if its item breaks in a dispenser or on a mob.
- Emberwolf, Hushmoth and Goldwing in one tool: ore is smelted whether you sneak or not.
- An axe with Quarrymole also fells logs of a house that touch a natural tree.
- After a crash of the server a beast could, rarely, be there twice.
- In Peaceful, wild beasts vanish.

## 8. Settings

`config/spellbeasts.json` in the profile's folder. It appears after the first start. Restart the game after a change.

| Setting | Default | What it does |
|---|---|---|
| `heatSeconds` | 300 | How long an item stays hot |
| `breakoutOnDeath` | true | The strongest beast breaks out when you die. With `keepInventory` it never does |
| `spawnRate` | 1.0 | How often beasts come. 2 is twice as often, 0 is never |
| `blocksPerLevel` | 1200 | Blocks from spawn for each level more |
| `maxWildLevel` | 5 | The highest level of wild beasts, 1 to 7 |
| `weakEnchantingTables` | true | Tables offer nothing above level II until a hammer improves them |
