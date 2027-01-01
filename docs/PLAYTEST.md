# Playing Spellbeasts for the first time

Spellbeasts are wild beasts with magic in them. Kill one with a red-hot weapon and its power moves into the weapon.

## 1. Install

1. In the CurseForge app, create a **new custom profile** just for this test: Minecraft **26.4.1**, mod loader **Fabric 0.20.0** or newer. Don't add the mod to a pack you play.
2. Add **Fabric API 0.170.1+26.4.1** or newer to that profile. Nothing else is needed.
3. Open the profile's folder and put the Spellbeasts jar into `mods`. Only one version of it at a time.
4. Leave shaders off for the first round.

## 2. The core loop

1. **Heat** a weapon, tool, bow, shield or armour piece: hold it, sneak and use it on a lit campfire, fire, lava or a lava cauldron. It glows red for **5 minutes**, and its tooltip counts down. Water cools all you carry at once, rain cools it slowly.
2. **Hunt** a beast. Most come at night, from dusk on. Glowing pawprints lead to it. Every beast has a trick that leaves it **open**: sparks over its head, and it takes double damage.
3. **Last blow hot:** the beast goes into that item. **Last blow cold:** it drops essence of its kind instead.
4. **Feed** it: in your inventory, pick up the essence and left-click it onto the item. That costs 4, 8, 14 and 22 essence for levels II, III, IV and V.
5. **Combine:** the same beast at the same level makes it one level higher, up to V. Two different beasts in one item can make a pair. An item holds 1 beast, diamond tools and weapons, bow, crossbow, trident and mace 2, netherite tools and weapons 3, runesilver ones 5.

**Set free or keep in a book:** craft a chained book from a book, an iron chain and an amethyst shard. Throw it at a beast that has a quarter of its health or less. Use the beast book and the beast fights beside you for a while. Sneak and use it to set the beast free, then finish it hot to move it into an item.

**If you die,** the strongest beast in your gear breaks out and waits where your things lie. Kill it hot to get it back.

The **Beast Journal** comes to you with the first beast you track or fight. It writes itself: signs, tricks, and what you have caught.

## 3. The first half hour

Make a new world: Survival, cheats allowed, difficulty Normal. Stay in Survival for the fights. These steps show you everything quickly. For the real first evening make a second world without commands: until you have caught a beast, one of level I comes on each of the first three nights while you are outdoors, and calls after a minute.

1. **Get ready.** `/spellbeasts kit` gives armour, tools, campfires, chained books and food. Put the shield in your other hand. Then `/time set 14000` and `/locate biome minecraft:plains`, and click the coordinates to go there. Do that in `/gamemode spectator`, because they may lie inside a hill or high in the air, and go back to `/gamemode survival` on the ground.
2. **First catch.** Place a campfire and heat the sword. `/spellbeasts summon razorback 1`. Stand in front of a tree or a wall, let it charge from a few blocks away and step aside. It gets stuck: hit it. Look at the sword's tooltip.
3. **Essence.** Empty the water bucket on the ground and step in, so that the sword goes cold. `/spellbeasts summon razorback 3` and kill it cold. It drops 4 to 6 essence. Click 4 of them onto the sword: Razorback II.
4. **A real hunt.** Heat the sword again. On the plains, `/time set 14000`, because the night may be over by now, and `/weather clear`, then `/spellbeasts tracks`. Emberwolves appear 40 to 80 blocks away. Follow the pawprints. Only the wolf with the **white mane** carries the power. Rain or water puts them out.
5. **Beast book.** `/spellbeasts summon stormheron 2`, weaken it until it sheds scraps of paper, throw a chained book at it. Then use the book. After a bit more than three minutes, when it is no longer grey, sneak and use it.
6. **A pair.** Hold the netherite pickaxe: `/spellbeasts give quarrymole 3`, then `/spellbeasts give goldwing 3`. Mine one block of a coal vein. Hold sneak to mine just one block.
7. **Binders.** Stand on flat, open ground with a hot sword: `/spellbeasts camp`. The camp appears right beside you. Open the cage.
8. **The Keymaster.** On flat, open ground, sword with a beast in hand: `/spellbeasts key_hall old_cinder`. The hall appears in front of you and replaces what is there.
9. **Old Cinder**, the first boss. On open ground: `/spellbeasts boss old_cinder`. It builds his arena around you and gives you the Cinder Key. Heat your sword at the campfire outside the door, then use the key on the lectern in the middle.
10. **A cursed night.** `/time set 14000`, then `/spellbeasts cursednight`. Something comes for you.
11. **The Rune Wilds.** `/spellbeasts rune_wilds`, and the same again to go home. For the real way in see section 5.
12. **Hammer.** `/give @s minecraft:enchanting_table` and `/give @s spellbeasts:old_cinder_hammer`. Place the table, use the hammer on it and look at the marks in the top right corner of the table's screen.

More commands: `/spellbeasts heat` heats the item in your hand. `/spellbeasts unbind` moves a curse out of your gear into a book. `summon` and `give` take a level from 1 to 7; without one it is 3. The Creative tab **Spellbeasts** has the journal, spawn eggs, beast books and essence.

`/locate structure spellbeasts:binder_camp` finds a camp in the wild.

## 4. The beasts

"In a weapon" means a sword, axe, spear, mace or trident. In tools, bows, shields and armour each beast does something else; hold it there and read the tooltip. From three beasts in one item on, hold Shift for the full text.

| Beast | Where and when | How you notice it | Its trick | In a weapon |
|---|---|---|---|---|
| **Emberwolf** | Plains, savanna, taiga, groves, snowy plains. Dry nights | A burning pack circles you | Water puts it out: slow, no leaps. Its leap bounces off a raised shield: open | Sets alight; the fire jumps on when the target dies |
| **Razorback** | Forest, birch and dark forest, swamp, jungle, old growth taiga, mushroom fields. Night | A big boar scrapes the ground three times | Step aside so that it runs into a full, solid block, also one you just placed | More damage |
| **Goldwing** | Windswept hills and forest, snowy slopes, peaks, savanna plateau, cherry grove. Night until noon | A big magpie rattles and steals a gem or ingot, if you carry one | Hook it with a fishing rod and reel it in, or hit it as it dives | Looting |
| **Stormheron** | Rivers, beaches, swamps. Night, or any time in rain | A blue ring on the ground follows you, then fills | A lightning rod near the ring, under open sky, sends the bolt into the bird | Every fourth full hit is lightning and jumps to others |
| **Anvilback** | Badlands, desert, stony shore, windswept savanna. Night | An iron tortoise with heavy steps; leaves you alone until you are close | When it rears up, hit its belly from the front until it topples. Hits on the shell do little and wear out your weapon | Ignores part of the armour, wears slowly and never breaks |
| **Quarrymole** | Underground below y 45, after you mined 24 blocks of stone in 3 minutes | Scratching, cracks and dust for 5 seconds | Hold a lantern and look at it when it comes out. A torch is too dim | Faster attacks |
| **Hushmoth** | Lush, dripstone and sulfur caves, deep dark. Any time | Cave sounds fade, then two heartbeats | Turn round and look at it: it freezes. In its mirage strike the one that dust falls from | More damage from behind or unnoticed |
| **Stag** | Forests | A dark stag with huge antlers in torn velvet. Attacks on sight | Raise a shield when it charges: its antlers lock. Close by it tears the shield aside | Kills heal you, and the item repairs itself |
| **Leadtoad** | Nether: basalt deltas, nether wastes, crimson forest | A deep croak every few seconds, heard 40 blocks away. No pawprints | Hit it while it hops: it lands on its back. On the ground it takes only a quarter of the damage | Drags nearby enemies into a pile, every 5 seconds |
| **Mockmonkey** | Jungles, day and night | Three monkeys on branches. They sneak and jump when you do | Jump just when one has landed: it copies you, misses the branch and falls. Only the last one standing carries the power | Sneak and swing at nothing: you throw the weapon, and it comes back |
| **Rimehare** | Snowy land, frozen rivers and oceans at night. Ice caves at any time | A big white hare with boots of ice lays plates of ice round you and under you, hops off and thumps three times, and the ice shatters. If you get off in time, it leaps at you | Break a plate before the third thump: it tumbles | A few hits freeze the enemy, the next one shatters the ice for more damage |
| **Gravemare** | Plains, savanna, dark forest, swamp. Night | A black horse with a skull for a nose and a mane of blue fire. It paws the ground twice, then gallops through where you would be | Jump over the ring when it stamps, then get on its back. Three times it turns its head to one side: hold left or right to that side, and it kneels | More damage to the undead |
| **Rattlequill** | Savanna, savanna plateau, wooded badlands, sparse and bamboo jungle. Night | A black porcupine with glowing pink tips. It turns its back, rattles and shoots its quills, which stay in the ground | Walk over the quills and pull out at least half of them before it calls them back: it sits there bald | Also pricks other enemies around your target |
| **Riptail** | Oceans, rivers and beaches that don't freeze. Dusk until noon | An otter in the water taps its stone three times and skips it at you | Get to the stone before the otter does. It follows you up the beach and begs | More damage to whatever is wet, also in rain |
| **Kitefox** | Windswept hills, forest and savanna, savanna plateau, stony peaks. Night | A gaunt red fox with a pale snarling muzzle. It takes off and circles you once you fight | Jump into the wind it blows at you: it carries you above the fox. A blow from there knocks it down | Critical hits throw you up again, without fall damage |

Each Mockmonkey catches one arrow and throws it back. With a Leadtoad in your boots or other armour, sneak in the air to drop fast and land unhurt. With a Rimehare in it you walk on water, and an arrow shot into water makes a raft of ice. A Riptail gives longer breath in any armour, digging under water in a helmet and faster wading in boots. Boots are special for three more beasts: a Kitefox in them takes most of the harm out of a fall, a Hushmoth some of it, and a Gravemare makes you fast on soul sand. A Rattlequill in any armour pricks whoever hits you, and in a chestplate or elytra it also takes harm out of arrows.

Every wild beast is as strong as the others of its kind, wherever you meet it.

Some beasts also do one thing more in one kind of item. The tooltip has a line of its own for it, and it adds to the vanilla enchantment:

| Item | Beast | What it adds | Like |
|---|---|---|---|
| Spear | Razorback | Every stab carries you forward. Sneak to stay put | Lunge |
| Mace | Leadtoad | A smash does more damage for each block you fell | Density |
| Crossbow | Quarrymole | Loads faster | Quick Charge |
| Bow | Goldwing | Some shots cost no arrow, tipped ones too | Infinity |
| Chestplate, elytra | Emberwolf | Less damage from fire and lava, and you stop burning sooner | Fire Protection |
| Chestplate, elytra | Anvilback | Explosions hurt and throw you less | Blast Protection |
| Leggings | Hushmoth | You sneak faster | Swift Sneak |

### Which beast for which enchantment

Finish the beast with this item while it is hot. "Partly" means close, but not the same. [POWERS.md](POWERS.md) says how. Nobody has Bane of Arthropods, Luck of the Sea, Lure or Riptide yet.

| Enchantment | Beast | Put it in |
|---|---|---|
| Aqua Affinity | Riptail | Helmet |
| Blast Protection | Anvilback | Chestplate, elytra |
| Breach | Anvilback | Weapon |
| Channeling (partly) | Stormheron | Weapon, bow |
| Curse of Binding | Clinger | Armour |
| Density | Leadtoad | Mace |
| Depth Strider | Riptail | Boots |
| Efficiency | Quarrymole | Tool |
| Feather Falling | Kitefox | Boots |
| Fire Aspect | Emberwolf | Weapon |
| Fire Protection | Emberwolf | Chestplate, elytra |
| Flame | Emberwolf | Bow |
| Fortune | Goldwing | Tool |
| Frost Walker | Rimehare | Armour |
| Impaling | Riptail | Weapon, trident |
| Infinity (partly) | Goldwing | Bow |
| Knockback (partly) | Razorback | Shield, armour |
| Looting | Goldwing | Weapon, bow |
| Loyalty (partly) | Mockmonkey | Weapon |
| Lunge | Razorback | Spear |
| Mending | Mending Stag | Anything |
| Multishot | Mockmonkey | Bow, crossbow |
| Piercing | Gravemare | Bow, crossbow |
| Power | Razorback | Bow |
| Projectile Protection (partly) | Kitefox | Armour |
| Protection (partly) | Gravemare, Anvilback, Clinger | Armour |
| Punch | Kitefox | Bow, crossbow |
| Quick Charge | Quarrymole | Crossbow |
| Respiration | Riptail | Helmet |
| Sharpness | Razorback | Weapon |
| Silk Touch | Hushmoth | Tool |
| Smite | Gravemare | Weapon |
| Soul Speed | Gravemare | Boots |
| Sweeping Edge (partly) | Stormheron, Emberwolf | Weapon |
| Swift Sneak | Hushmoth | Leggings |
| Thorns (partly) | Emberwolf | Armour |
| Unbreaking | Anvilback | Anything |
| Wind Burst | Kitefox | Weapon |

## 5. What else is in the jar

- **Pairs.** *Thunderhead* (Emberwolf + Stormheron, weapons and bows): critical hits and full shots explode. *Backstab* (Hushmoth + Razorback, weapons): up to triple damage from behind. *Motherlode* (Quarrymole + Goldwing, pickaxe): the whole ore vein. *Wide Bore* (Quarrymole + Anvilback, pickaxe and shovel): 3 x 3. *Light Fingers* (Hushmoth + Goldwing, tools): Fortune on ores and crops, Silk Touch on the rest. *Flash Freeze* (Rimehare + Riptail, weapons and bows): whatever is wet freezes at the first hit.
- **A red hot axe** with a Razorback: hit something, wait a second until it has burned once, and hit again. The boar grunts at every full blow.
- **Bosses** take only half of what beasts add to a hit. Is it still worth it to bring the best sword?
- **Binders** camp in forests, taiga, savanna, plains and meadows. The **Catcher** puts a chain on you with each hit. Hit him to shake one off. At three he takes the strongest beast from the item in your hand; kill him to get it back. The **Guard** blocks everything from the front; an axe jams his shield. The **Scribe**, only at higher levels, shoots ink that you can hit back at him.
- **The journal** gets a golden edge once you have caught every beast and beaten each at level III or higher without being hurt. Curses don't count. If you lose the book, craft a new one from a book and a feather; nothing in it is lost. Short hints over the hotbar explain heating, a few times each, and sixteen advancements follow the same path, up to the Rune Wilds, the first boss and its hammer.
- **The Keymaster** pulls the beast out of the item in your hand and sets it on you. Only that item hurts it properly. Beat it, and he is open. You never lose the beast; with a full inventory its book waits for a free slot. In Old Cinder's hall he drops the Cinder Key, in the Quiet One's the Hushed Key.
- **Hammers** improve all anvils, smithing tables, enchanting tables or grindstones in the world, two steps each, for everyone and for good. Until then enchanting tables offer nothing above level II.

### Old Cinder

An old Emberwolf with 750 health in a dark hall. Dry, he takes less than half the damage. Lure him onto the drain below a water tank, then pull the lever beside it or shoot the tank. The water puts him out: **open** for 4 seconds. A tank needs 30 seconds to fill again.

From a few blocks away he leaps to where you are running, so turn back once he crouches and no longer turns. Up close he leaps straight at you: keep running. From the second phase on he often leaps a second time. He has three phases and calls two Emberwolves in the second and the third. A shield stops one blow, then it is down for 5 seconds. Nobody can build in there while he is awake. If nobody inside is alive for 10 seconds, he sleeps again and the door opens. From then on you can wake him without the key. He doesn't wake in Peaceful.

He drops his hammer, 4 to 8 runesilver ingots and 16 essence. Finish him with a hot item and he goes into it at level VII: while you wear or hold it, fire and lava can't hurt you, and you swim in lava. 8 Emberwolf essence on the lectern wake him again.

### Long Thunder

An old Stormheron with 500 health on an open roof with four rods. `/spellbeasts boss long_thunder` on open ground, then the Thunder Key on the lectern. The door, the shield, dying and everything it drops work as with Old Cinder. 8 Stormheron essence wake it again.

It takes only a tenth of the damage. **Its trick:** once it has used all its attacks, it circles under the clouds, and the small clouds over the rods light up one after another. When sparks fly from all four rods, use the rods in the same order. Get it right and the bolt hits the bird: **open** for 5 seconds, and it takes double damage. The song has three notes, then four, then five. You have 4 seconds, and 2 more for each note.

Lightning goes past a shield, so walk out of the rings and lines. Walk against the gale, and from the second phase on stand between the lines that fill up along the wind. A raised rod catches a ball of lightning.

**In an item:** at level VII, sneak and jump in the rain to leap about 13 blocks into the sky, without fall damage.

### Grandmother Shell

A giant old Anvilback with 500 health in a round sandstone hall with three bronze plates in the floor. `/spellbeasts boss grandmother_shell`, then the Shell Key on the lectern. Door, hammer, runesilver, essence and waking her again work as with Old Cinder.

**Her trick:** lead her onto a plate. It sinks and holds her feet: **open** for 5 seconds. Jump from the kerb onto her back and hit the glowing crack on top. The crack shatters like a pot. Everywhere else her shell clangs and lets only a tenth of the damage through; her head takes a bit more. When she trembles, jump off. From the second phase on she walks round the plates, and one she steps over only clunks. Only her straight charge takes her onto one, so stand behind it. A plate needs 20 seconds until it works again.

Finish her with a hot item, and while you wear or hold it, sneaking stops the next hit, once every 20 seconds.

### Nine Swords

An old wild bull, an aurochs with 1250 health, in a round den of earth and roots with nothing in it to use. `/spellbeasts boss nine_swords` on open ground, then the Rusty Key on the lectern. Key, door, runesilver, essence and waking it again work as with Old Cinder. It drops no hammer.

**Its trick:** after its third hook, and after the way back of a gallop, one of the nine hilts in its hide wobbles, glints and clinks for not quite 2 seconds. Click on the bull with anything in your hand: the blade comes out and it is **open** for 4 seconds. The blade sticks in the ground behind you. In phase 3 it calls them all back, along lines on the floor, so where you pulled decides where you can stand.

**In an item:** each hit makes the next one stronger, by up to 5, until you get hurt.

- [ ] Do you see which hilt is loose, and is there time to get there? Also when you were on the other side?
- [ ] The gallop turns a little while it runs. Does stepping aside late feel right, or like luck?
- [ ] Clod rain: do you understand that you have to run towards it?
- [ ] Do the red lines and rings stand out from the brown floor?
- [ ] Does it look and sound like an old bull?

### The Quiet One

A pale moth in a dark, silent room with four bells. `/spellbeasts boss the_quiet_one`, then the Hushed Key on the lectern. Key, door, hammer, runesilver, essence and waking it again work as with Old Cinder.

**Its trick:** you hardly see it, only falling dust and candle flames that lean away. Find it, and ring the bell whose ring on the floor it hovers over. It drops: **open** for 5 seconds. A bell that can reach it hums and shows a note. Don't guess: it feeds on the noise of a wrong bell, gets health back and comes for you, and that bell rests for 20 seconds. Arrows ring them too. Two heartbeats mean that it is behind you: turn round. Running doesn't shake it off.

**In an item:** you make no vibrations, and Wardens don't notice you unless you hit them.

### Father Fathom

A giant old squid with 700 health in a round cistern with four basins. `/spellbeasts boss father_fathom`, then the Fathom Key on the lectern. Key, door, hammer, runesilver, essence and waking him again work as with Old Cinder. 8 Riptail essence wake him again.

**His trick:** every few attacks he is thirsty and drinks from the nearest basin. Clear water comes back as a flood across the whole room, so run to one of the two gaps between the bright lines. Ink in the water chokes him: **open** for 5 seconds. So stand behind a basin when he sprays, and the ink turns it black for a while. He aims at where you will be, so running straight on is no way out: turn round when the line on the floor stops moving. Jump his arms and the ring that closes in.

**In an item:** under water you breathe, see clearly and dig faster, as near a conduit.

### Slow Winter

An old polar bear with 1300 health and a coat of ice, in a round den with four campfires. `/spellbeasts boss slow_winter` on open ground, then the Winter Key on the lectern. Key, door, runesilver, essence and waking it again work as with Old Cinder. It drops no hammer.

**Its trick:** only a red-hot weapon or a shot from a red-hot bow breaks the coat: **open** for 5 seconds. Sneak and use the weapon on one of the fires. When the bear gets up, everything you carry goes cold the coat grows again, and the two fires nearest to it go out. Its breath puts out the fires it sweeps over for 20 seconds, but never the last one.

**In an item:** when you break a frozen creature, the ice jumps to hostile ones within 3 blocks.

- [ ] Is there time to reach a fire and heat the weapon between two attacks?
- [ ] Can you see the slide and the kerb coming while you run?

### Hundredhide

The first beast, with 1200 health, on a round white page under the open sky. It has no key of its own: four glowing keys of different Elders wake it, whichever you have. A key glows once its Elder has been beaten; a copy glows when you touch the lectern of a beaten Elder with it. Lost one? Four essence of that kind of beast and four runesilver ingots make a new one.

`/spellbeasts boss hundredhide` on open ground builds the arena and gives you four glowing keys. Put one on each stand beside the lectern. They stay there until it falls, however often you try.

It folds itself from one shape into another, and always after its trick has worked. All its attacks aim at the place you are running to, so change your direction when it stops turning.

| Shape | Its trick | Look out for |
|---|---|---|
| **Wolf** | Stand behind a pool of ink and let it leap or run into it, or throw a splash bottle of water at it | After its run, the paper on both sides of its track snaps shut. In later phases it leaps two or three times in a row |
| **Tortoise** | It rises for a stamp: hit its pale belly from in front, about two blows | Jump the ring, and from the second phase on a second one. Torn pages snap twice: first the strips, then the gaps |
| **Heron** | Its quills stay in the floor. Stand by one when the ring of a bolt fills, then leave: the bolt runs back into it | Three bolts, and the second falls ahead of you. In the last phase the whole floor is ruled in bands: change over after the first snap |

**It leaves** its hammer, 8 to 16 runesilver ingots and 4 essence each of eight beasts. The weapon that kills it, hot or not, can hold one of every beast from then on.

**Find it:** in the Rune Wilds, on the Golden Plains, `/locate structure spellbeasts:hundredhide_arena`.

- [ ] Can you see in time where it will land, and is there always a way out while you keep moving?
- [ ] Is it clear without this page what the pools, the belly and the quills are for?

### Bait, sleep and old foes

**Bait.** Every beast has one food it can't resist. Throw it on the ground and step back. After 5 seconds, beasts of that kind within 64 blocks come to eat. If there is none, but place, time and weather fit, one comes from 40 to 60 blocks away, 20 to 40 in a cave. That works once every 5 minutes. The journal names the bait once you have found a beast's tracks.

| Beast | Bait | Beast | Bait |
|---|---|---|---|
| Emberwolf | raw mutton | Hushmoth | sugar |
| Razorback | apple | Mending Stag | sweet berries |
| Goldwing | gold nugget | Leadtoad | magma cream |
| Stormheron | raw cod | Mockmonkey | melon slice |
| Anvilback | cactus | Rimehare | carrot |
| Quarrymole | potato, also without mining first | Riptail | raw salmon |
| Gravemare | wheat | Kitefox | raw rabbit |

**Sleep.** Beasts that came at night lie down at sunrise and sleep until they leave at noon. So does the owner of a den, every morning; it only comes to bait near its home. The Quarrymole, the Hushmoth, the Leadtoad, the Mockmonkey, the Gravemare and the Kitefox never sleep. The Riptail sleeps on its back in the water whenever nothing is going on.

**Sneak up.** While a beast eats or sleeps it notices you at 4 blocks if you sneak, at 10 if you walk, at 16 if you run. The first blow does double damage, but at most a quarter of its health extra.

**The one that got away.** A wild beast that kills you gets a name and comes back for you one level higher: half the time when the next one of its kind appears for you. Beat it with a hot item, and the name stays in the item.

### Curses

Once you have caught three beasts, one night in five is cursed for you, with at least two normal nights between. The horizon turns green-black, a bell rings three times, and you read "Something is following you". One curse hunts you, and nobody else, until sunrise. It is over when it dies, when you die or when you sleep the night through.

You can catch a curse like any beast. It has a gift and a catch.

| Curse | How you notice it | Its trick | Gift | Catch |
|---|---|---|---|---|
| **Clinger** | It jumps onto your back and squeezes | Jump against a wall, or get into water | The item stays with you when you die | You can't throw the item away or take it off |
| **Gone Cat** | Pawprints and moving grass, but no cat. When the prints stop, two eyes open and it pounces | Hit where the prints lead, before it pounces | Stand still and you turn invisible | While you move, you take 20 % more damage |
| **Glutton Hound** | It eats food from your hotbar and heals | Give it rotten flesh or other spoiled food | Hits on hostile mobs feed you | Running, fighting and mining make you hungry twice as fast |

**Get rid of one:** burn for 10 seconds in a row with the item worn or in your hand. The curse jumps off, wild. Curses don't fight for you from a book.

To meet one at once: `/spellbeasts summon clinger`, `gone_cat` or `glutton_hound`.

**Seven more roam the Rune Wilds,** and besides them only the Gone Cat and the Glutton Hound do. The seven can't be caught. Each land has its own, the black lakes have only Lure Anglers, and three live in the caves.

**Every blow of a curse beast adds one minute of its curse.** It shows up like a potion effect with its time, and milk doesn't help. If one kills you, its curse stays. Beat any curse beast to lift them all.

| Beast | Its curse | Its trick |
|---|---|---|
| **Grudge Goat** | Numb Hands: you hit and mine slower | Sprint at it while it stands on its hind legs |
| **Pale Adder** | Open Wounds: everything heals you half as much | Let it miss, then jump on its head |
| **Bone Vulture** | Brittle Bones: falls hurt you twice as much | Take the great bone it drops |
| **Gone Cat** | Bad Luck: a quarter of what you mine or kill drops nothing | As above |
| **Glutton Hound** | Hollow Gut: you get hungry twice as fast | As above |
| **Bloat Leech** (caves) | Thin Blood: two hearts fewer | Jump against a wall while it is on your back |
| **Grave Rat** (caves) | Rat Stink: monsters notice you from twice as far | Step aside in front of a wall when it runs at you |
| **Horn Snail** (caves) | Heavy Limbs: you move slower | Hit it right after it comes out of its shell |
| **Lure Angler** (black lakes) | Short Breath: air runs out twice as fast | Hit it while the eye on its rod stares at you, or look away. You see nothing of it until you are in the oil |

To meet one at once: `/spellbeasts summon bloat_leech 3`, and the same with `grave_rat`, `horn_snail`, `lure_angler`, `grudge_goat`, `pale_adder` or `bone_vulture`. `/spellbeasts uncurse` lifts every curse.

### The Rune Wilds

Another world: a red forest, a white grove, black spires, golden plains and lakes of black oil, with caves of red wax below.

- **In:** a portal. Put four key blocks round an empty block, one on each side, turn a gate key in each of them (one key does all four and is never used up; it is made of four fragments, one from each Keymaster of a hold), and throw a splash bottle of dragon's breath into the middle. The Ender Dragon has to be beaten first. Then drop into the hole. One block in the Rune Wilds is 128 blocks at home, so 16 in the Nether.
- **Out:** through the portal at the other end, which builds itself.
- **The altar:** on top of a stepped temple in the Golden Plains. Six shapeshifters wait in the arenas, and each leaves a piece. Once all six lie on the altar, they come together and take everyone beside them to the colosseum and The Founder. After that a touch is enough.
- **From start to end in half an hour:** see [TRY_EXTENDED.md](TRY_EXTENDED.md).
- **Quick way for testing:** `/spellbeasts rune_wilds`, and the same again to go home. To go straight to a place: `/spellbeasts rune_wilds red_forest`, `white_grove`, `black_spires`, `black_lakes`, `golden_plains`, `caves`, `ruin`, `arena` or `cave_arena`, from home or from one to the next.
- **Places:** Red Forest, White Grove, Black Spires, Golden Plains and Black Lakes. Some plants hurt: brambles scratch, black mushrooms with green spots poison, ember blooms burn. Don't swim in the lakes. Each place has its own sights: ribs, thorn trees and cracked red earth on the plains, giant trees two blocks thick in the forest, frozen pools and small points of white ice in the grove, lava pools and glowing cracks between the spires, and dead trees, mud and giant mushrooms at the lakes. There is no weather. It is always late afternoon, so beasts come at any time.
- **Runesilver** ore grows only in the walls of the caves. Runesilver tools and weapons hold 5 beasts. At a smithing table improved by a hammer it also tempers netherite gear.
- **Runesilver upgrade:** turns diamond into runesilver. Put the upgrade, a diamond tool, weapon or piece of armor and one runesilver ingot in a smithing table. It keeps its enchantments, beasts and wear. The upgrades lie in the chests of the dungeons below the ruins, in about every second one. Seven diamonds and a block of Wild Rock turn one into two. To try it: `/give @s spellbeasts:runesilver_upgrade`. The game's own netherite upgrade now shows netherite in the middle instead of diamond.
- **Runesilver's enchantments:** the metal is as strong as diamond, but beasts can raise its enchantments one level past the normal maximum, and all enchantments go together, also those that clash elsewhere. A pickaxe with Fortune and Silk Touch uses Fortune, and Silk Touch while you sneak. The first win over The Founder, the boss of the bosses, raises every enchantment on your gear with a rune by three levels. From then on beasts can raise everything one level further: runesilver to two past the maximum, all other gear to one. `/spellbeasts last_level` gives you that now. The tooltips show each level out of its highest, such as Sharpness V / VI, and on runesilver whether you have unlocked its max potential. Hold H over an item to see what each of its enchantments does, in numbers. The key can be changed in the controls. `/spellbeasts last_level take` lets you try it again.
- **Page glider:** from page leaves, a string and a stick. Hold use in the air to glide where you look. It lasts 24 seconds of flight.
- You can just about swim in the oil. You see three blocks far in it, it slows you, and a breath lasts seven and a half seconds. It spreads almost as slowly as lava.

### Fortresses

A small hut with red banners and smoke over its roof leads down to four or five rooms with Binders, then to the Keymaster's hall and the arena of a boss. A campfire stands in front of the arena, so you can go in hot. The Keymaster drops the key, runesilver and a chained book. What stands on the roof tells whose fortress it is: a chimney for Old Cinder, a mossy shell for Grandmother Shell, a belfry for The Quiet One, a spire with lightning rods for Long Thunder, the top of a lighthouse for Father Fathom, a great blade driven into the roof for Nine Swords, and a crown of ice for Slow Winter.

| Fortress | Place |
|---|---|
| Old Cinder, Long Thunder | Golden Plains |
| Grandmother Shell, Father Fathom | Black Lakes |
| The Quiet One | Red Forest |
| Nine Swords | Dark forest and old growth taiga in the normal world |
| Slow Winter | Snowy plains, snowy taiga and groves in the normal world |

**Find one:** in the Rune Wilds, `/locate structure spellbeasts:old_cinder_fortress`, `spellbeasts:long_thunder_fortress`, `spellbeasts:grandmother_shell_fortress`, `spellbeasts:the_quiet_one_fortress` or `spellbeasts:father_fathom_fortress`. In the normal world, `/locate structure spellbeasts:nine_swords_fortress` or `spellbeasts:slow_winter_fortress`.

### Places to find

| Place | Command | What is there |
|---|---|---|
| Binders' camp | `/locate structure spellbeasts:binder_camp` | A red flag or the red roof of a look-out shows above the trees. Others have the Scribe's desk or a yard to practise in |

- [ ] Do you see each from far enough away to want to go there?
- [ ] Do you meet camps too often or too rarely?
- [ ] Do old chests, such as those in dungeons and mineshafts, have a lair map often enough? It should be about one in eight.

## 6. Please look at this especially

No test can judge these.

- [ ] Are the fights fair in iron and in diamond? Which beast is too hard, too easy or just annoying?
- [ ] Do you find out each trick by yourself, or with the journal, without the table above?
- [ ] Do hunts come too often or too rarely? The chance is one in two at dusk and about one in three every 3 minutes, while no beast is near.
- [ ] A new world without commands: does the first night bring a beast, and do you find it? Do the hints tell you enough, or do they come too often?
- [ ] After your first beasts: do the advancements lead you to the Rune Wilds, a fortress and its boss without this guide?
- [ ] Old Cinder: how long did the fight take, how often did you die, and did you understand the tanks by yourself?
- [ ] Long Thunder: can you remember the song while you dodge? Can you tell the rods apart?
- [ ] Grandmother Shell: do you see by yourself that you have to climb onto her, and is it easy enough?
- [ ] The Quiet One: is its room too dark, or just right? Also with shaders. Do you find it by dust and candles, or only by the hum?
- [ ] Father Fathom: do you find out by yourself why he chokes? Can you see the gaps in the flood in time, and are the attacks that aim ahead of you fair?
- [ ] The bosses aim at where you run to: does that feel fair, and do you see in time that you have to stop or turn? Do you get between the lanes of Long Thunder's gale while it pushes you?
- [ ] Go for a swim in a black lake. Are the Lure Anglers a nasty surprise, and can you still get out?
- [ ] When the Pale Adder bites into the ground, do you see quickly enough that the fangs come up in front of you, left and right?
- [ ] Does each curse beast's own attack feel like something only that animal would do? Can you dodge all of them?
- [ ] Is a cursed night frightening, or only annoying? Can you find the Gone Cat by its prints?
- [ ] Can you follow the pawprints in the dark and in tall grass?
- [ ] Is sneaking up on a sleeping or eating beast worth it? Does bait make hunting too easy?
- [ ] Do Mockmonkeys find their way down from the trees to a melon slice?
- [ ] Meeting a beast with a name again: do you want revenge, or is it only a harder fight?
- [ ] The Rune Wilds, when you arrive: does it make you want to walk on? Is runesilver too easy or too hard to find?
- [ ] The fortress: do you see its smoke from far enough away? Is the way through too long, too short, too full of Binders?
- [ ] Can you find the Leadtoad by its croak alone?
- [ ] Can you see the Rimehare's plates on snow, and do you find out that you can break them?
- [ ] Slide off the Rimehare's ice before the third thump: is there time enough? And do you see the leap after it coming?
- [ ] Beasts now aim at where you are running to. Do you get hit when you just run on, and does it feel fair when you turn or stop in time? Try the Emberwolf, Razorback, Leadtoad and Mending Stag.
- [ ] The Gravemare: can you see from the saddle to which side its head turns, and is there time to answer? Do you find out by yourself that you can get on? Is a pass fair when you run?
- [ ] The Rattlequill: do you find out that its quills can be pulled out, and can you see them in tall grass? Can you get half of them while it shoots? Do you slip through the gaps of a volley, and stop in time for the rain?
- [ ] The Riptail: do you want to run for its stone, and can you win the race? Is it fun from the bank, or do you feel you have to swim?
- [ ] A spear with a Razorback: is the leap behind every stab fun, or does it carry you where you don't want to go? Is it too hungry?
- [ ] Binders and curses do the same. Run from a Guard: do you see the dust where he will land, and can you still turn round? Is the Scribe's ink still slow enough, now that he throws two drops at runners? Can you get between them?
- [ ] The Catcher now steps into his slap. Do you still get away when you back off as soon as the book swings? He must not be able to rob you without giving you a chance.
- [ ] On a cursed night, just run. The Clinger is a little faster than a sprint, the Glutton Hound keeps up, and the Gone Cat's prints get ahead of you. Is that frightening or only annoying?
- [ ] Is the Mockmonkey's copying funny, and do you find its trick through it?
- [ ] The Kitefox's gust: do you see it come early enough to jump into it? Does the ride bring you within reach of the fox, and does it feel good? Try it on a slope too. And do its columns of wind throw you up so that the fall hurts, but not so much that it feels unfair?
- [ ] The Kitefox's dive and whirl: can you tell where they go while you are running? Is it ever out of reach for so long that it gets boring?
- [ ] The Rimehare and the Kitefox: do they look like enemies to take seriously, and does everything on them do something in the fight? And their rare versions (dark with antlers of ice, bone white with a wrecked kite)?
- [ ] The rare Rimehare's leaps: do you get its antlers stuck in a wall? The Icemaul: do you notice that it is unprotected while its wall of ice stands?
- [ ] The rare Rimehare's star of ice: do you see in time where to stand? The rare Kitefox's blades: do you notice that they come back?
- [ ] The Kitefox in a sword: is bouncing from one critical hit to the next fun, or in the way?
- [ ] **Sounds: a person has to listen to them.** See the next part.
- [ ] Looks: models, glow and animations at night, by day and in caves.
- [ ] Is it clear at a glance that an item is hot, and that a beast is open?
- [ ] Tooltips: too long? Anything you had to read twice?
- [ ] Is feeding by clicking in the inventory easy to find?
- [ ] Is losing a beast when you die exciting, or just bad?
- [ ] Do the weak enchanting tables bother you?
- [ ] Video Settings, Particles on "Minimal": can you still see everything that hurts? The stain of a Scribe, the shock ring of an Anvilback, the burning trail of Old Cinder.
- [ ] At the end: the same evening with shaders on.

### Listening to the creatures

Every sound is made of the game's own recordings, lower or higher and several at once (`docs/SOUND.md`). They were only measured: length, loudness, how deep they are. **Nobody has heard them all.** Turn on subtitles and play them one by one, several times each:

`/playsound spellbeasts:binder.ambient hostile @s`

| Creature | Names after `spellbeasts:` |
|---|---|
| Binders | `binder.` ambient, hurt, death, ink_shot, blot |
| Keymaster | `keymaster.` ambient, hurt, death |
| Emberwolf | `beast.emberwolf.` ambient, hurt, death, yelp, snap, **growl**, **howl** |
| Razorback | `beast.razorback.` ambient, hurt, death, attack, **charge** |
| Rimehare | `beast.rimehare.` ambient, hurt, death, kick, box, snarl |
| Rattlequill | `beast.rattlequill.` ambient, hurt, death, **rattle**, **call** |
| Stormheron | `beast.stormheron.` ambient, hurt, death, **spear**; `power.stormheron.wing_beat` |
| Anvilback | `beast.anvilback.` ambient, hurt, death, step, butt, **rear** |
| Quarrymole | `beast.quarrymole.` sniff, hurt, death, **rumble** |
| Hushmoth | `beast.hushmoth.` **heartbeat**, burst; `power.hushmoth` |
| Goldwing | `beast.goldwing.` rattle, hurt, death, wings |
| Leadtoad | `beast.leadtoad.` ambient, hurt, death, leap, tongue, **squat**, **swell**, **fall** |
| Mending Stag | `beast.mending_stag.` breathe, graze, hurt, death, leap, strike, **bellow**, **lower**; `beast.mending_hind.kneel` |
| Mockmonkey | `beast.mockmonkey.` ambient, hurt, death, laugh, splat, **chatter** |
| Kitefox | `beast.kitefox.` ambient, hurt, death, gust, land, **inhale**, **fold**, **whirl**, razor; `power.kitefox` |
| Riptail | `beast.riptail.` ambient, hurt, death, beg, **tap** |
| Gravemare | `beast.gravemare.` ambient, hurt, death, gallop, kick, stamp, **neigh**, **snort**, **held** |
| Curses | `beast.clinger.` step, hurt, death; `beast.gone_cat.` **hiss**, hurt, death; `power.gone_cat.hide`; `beast.glutton_hound.` belly, bite, hurt, death, **inhale**; `beast.grudge_goat.` bleat, huff, slam, faint, hurt, death; `beast.pale_adder.` **hiss**, strike, spit, teeth_in, fangs, pinned, hurt, death; `beast.bone_vulture.` **cry**, swoop, bone_lands, hurt, death; `beast.bloat_leech.` squirm, leap, slam, **gulp**, burst, squashed, hurt, death; `beast.grave_rat.` **squeal**, bite, scurry, whip, stuck, hurt, death; `beast.horn_snail.` slurp, bite, creak, gore, spit, slide, retreat, whirl, clack, dazed, hurt, death; `beast.lure_angler.` gurgle, bite, rush, **stare**, blinded, flop, hurt, death |
| Old Cinder | `boss.old_cinder.` ambient, hurt, death, **growl**, **roar**, **inhale**, **howl** |
| Long Thunder | `boss.long_thunder.` croak, hurt, death, flap, gust, **call**, **screech**, **inhale**, **charge**; `power.long_thunder.leap` |
| Grandmother Shell | `boss.grandmother_shell.` ambient, hurt, death, step, **voice** |
| The Quiet One | `boss.the_quiet_one.` hurt, death, flutter, fed, **swoop**, **heartbeat**, **caught** |
| Father Fathom | `boss.father_fathom.` ambient, hurt, death, jet, **voice**, **swell**, **choke** |
| Slow Winter | `boss.slow_winter.` voice, hurt, death, **roar**, **inhale**, breath |
| Nine Swords | `boss.nine_swords.` grunt, hurt, death, **bellow**, **snort**, **roar** |
| Hundredhide | `boss.hundredhide.` rustle, hurt, death, **fold**, **crouch**, snap |
| Every beast | `beast.open` (it is open now), `beast.breakout` |

Bold ones are warnings or tell you that something has changed. Please ask yourself: does it fit the body? Would you know who it is with your eyes shut? Do you hear the bold ones in the middle of a fight? Is anything so loud, shrill or frequent that it gets on your nerves? Start with the Binders, `beast.open` and the Emberwolf, which you will hear most.

**With shaders.** Look at the ring of a Stormheron on snow at noon: it should be a bright line with a dark edge. Three things may look different, depending on the shader pack, and are no fault of a fight. The Rune Wilds and a cursed night may get the pack's own sky and fog. Old Cinder's power may no longer let you see through lava, though you still swim in it. Ink may look clear from inside, but it still blinds you.

## 7. Known limits

- **Nobody has played it yet.** Hundreds of automatic tests check the rules, but no person has fought a beast.
- The balance comes from calculations and from test players that fight like machines. Expect some of it to be wrong.
- Shaders are untested, and the sounds were measured, not listened to.
- Enchanting tables stay weak until you have beaten a boss and used its hammer on one.
- Camps and the other places only appear in land that is newly made. `/locate` and the maps can point to one that was left out because a ravine runs through its ground. Then look for the next one.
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
| `hints` | true | Short hints over the hotbar for new players |
| `weakEnchantingTables` | true | Tables offer nothing above level II until a hammer improves them |
