# Playing Spellbeasts for the first time

Spellbeasts are wild beasts with magic in them. Beat one, and gear with a rune gets one of its enchantments. This guide is about Extended; for lairs, maps and runes start with [WHAT_TO_TRY_FIRST.md](base-mod/WHAT_TO_TRY_FIRST.md).

## 1. Install

1. In the CurseForge app, create a **new custom profile** just for this test: Minecraft **26.4.1**, mod loader **Fabric 0.20.0** or newer. Don't add the mod to a pack you play.
2. Add **Fabric API 0.170.1+26.4.1** or newer to that profile. Nothing else is needed.
3. Open the profile's folder and put the Spellbeasts jar into `mods`. Only one version of it at a time.
4. Leave shaders off for the first round.

## 2. The core loop

1. **Put a rune** on your gear with an anvil. It lasts three wins.
2. **Hunt** a beast. Most come at night, from dusk on. Glowing pawprints lead to it. Every beast has a trick that leaves it **open**: sparks over its head, and it takes double damage.
3. **Beat it.** Your gear with a rune gets one of its enchantments, or a higher level of one it has.

The **Bestiary** writes itself with the first beast you fight. Open it with the small red book in your inventory, or press B.

## 3. The first half hour

Make a new world: Survival, cheats allowed, difficulty Normal. Stay in Survival for the fights. These steps show you everything quickly. For the real first evening make a second world without commands: until you have beaten a beast, one of level I comes on each of the first three nights while you are outdoors, and calls after a minute.

1. **Get ready.** `/spellbeasts kit` gives armour, weapons and food. Put the shield in your other hand. Then `/time set 14000` and `/locate biome minecraft:plains`, and click the coordinates to go there. Do that in `/gamemode spectator`, because they may lie inside a hill or high in the air, and go back to `/gamemode survival` on the ground.
2. **First win.** `/spellbeasts summon razorback 1`. Stand in front of a tree or a wall, let it charge from a few blocks away and step aside. It gets stuck: hit it.
3. **A real hunt.** On the plains, `/time set 14000`, because the night may be over by now, and `/weather clear`, then `/spellbeasts tracks`. Emberwolves appear 40 to 80 blocks away. Follow the pawprints. The wolf with the **white mane** leads them. Rain or water puts them out.
4. **Binders.** Stand on flat, open ground: `/spellbeasts camp`. The camp appears right beside you. Open the cage.
5. **A cursed night.** In the Rune Wilds: `/spellbeasts rune_wilds`, then `/spellbeasts cursednight`. After about 20 seconds the first Clinger comes.
6. **The Rune Wilds.** `/spellbeasts rune_wilds`, and the same again to go home. For the real way in see section 5.

More commands: `summon` takes a level from 1 to 7; without one it is 3. The Creative tab **Spellbeasts** has the spawn eggs.

`/locate structure spellbeasts:binder_camp` finds a camp in the wild.

## 4. The beasts

| Beast | Where and when | How you notice it | Its trick |
|---|---|---|---|
| **Emberwolf** | Plains, savanna, taiga, groves, snowy plains. Dry nights | A burning pack circles you | Water puts it out: slow, no leaps. Its leap bounces off a raised shield: open |
| **Razorback** | Forest, birch and dark forest, swamp, jungle, old growth taiga, mushroom fields. Night | A big boar scrapes the ground three times | Step aside so that it runs into a full, solid block, also one you just placed |
| **Goldwing** | Windswept hills and forest, snowy slopes, peaks, savanna plateau, cherry grove. Night until noon | A big magpie rattles and steals a gem or ingot, if you carry one | Hook it with a fishing rod and reel it in, or hit it as it dives |
| **Storm Heron** | Rivers, beaches, swamps. Night, or any time in rain | A blue ring on the ground follows you, then fills | None: it is a boss. Get to it and hit hard |
| **Anvilback** | Badlands, desert, stony shore, windswept savanna. Night | An iron tortoise with heavy steps; leaves you alone until you are close | When it rears up, hit its belly from the front until it topples. Hits on the shell do little and wear out your weapon |
| **Quarrymole** | Underground below y 45, after you mined 24 blocks of stone in 3 minutes | Scratching, cracks and dust for 5 seconds | Hold a lantern and look at it when it comes out. A torch is too dim |
| **Hushmoth** | Lush, dripstone and sulfur caves, deep dark. Any time | Cave sounds fade, then two heartbeats | Turn round and look at it: it freezes. In its mirage strike the one that dust falls from |
| **Bramblehorn** | Forests | A dark stag with huge antlers in torn velvet. Attacks on sight | Raise a shield when it charges: its antlers lock. Close by it tears the shield aside |
| **Leadtoad** | Nether: basalt deltas, nether wastes, crimson forest | A deep croak every few seconds, heard 40 blocks away. No pawprints | Hit it while it hops: it lands on its back. On the ground it takes only a quarter of the damage |
| **Mockmonkey** | Jungles, day and night | Three monkeys on branches. They sneak and jump when you do | Jump just when one has landed: it copies you, misses the branch and falls. Only the last one standing gives a win |
| **Rimehare** | Snowy land, frozen rivers and oceans at night. Ice caves at any time | A big white hare with boots of ice lays plates of ice round you and under you, hops off and thumps three times, and the ice shatters. If you get off in time, it leaps at you | Break a plate before the third thump: it tumbles |
| **Gravemare** | Plains, savanna, dark forest, swamp. Night | A black horse with a skull for a nose and a mane of blue fire. It paws the ground twice, then gallops through where you would be | Jump over the ring when it stamps, then get on its back. Three times it turns its head to one side: hold left or right to that side, and it kneels |
| **Rattlequill** | Savanna, savanna plateau, wooded badlands, sparse and bamboo jungle. Night | A black porcupine with glowing pink tips. It turns its back, rattles and shoots its quills, which stay in the ground | Walk over the quills and pull out at least half of them before it calls them back: it sits there bald |
| **Riptail** | Oceans, rivers and beaches that don't freeze. Dusk until noon | An otter in the water taps its stone three times and skips it at you | Get to the stone before the otter does. It follows you up the beach and begs |
| **Kitefox** | Windswept hills, forest and savanna, savanna plateau, stony peaks. Night | A gaunt red fox with a pale snarling muzzle. It takes off and circles you once you fight | Jump into the wind it blows at you: it carries you above the fox. A blow from there knocks it down |

Each Mockmonkey catches one arrow and throws it back.

Every wild beast is as strong as the others of its kind, wherever you meet it.

## 5. What else is in the jar

- **Binders** camp in forests, taiga, savanna, plains and meadows. The **Catcher** throws a chain. Each time it hits, he snatches what you hold and throws it behind him, and you have to go and get it. The **Guard** blocks everything from the front; an axe jams his shield. The **Scribe**, only at higher levels, shoots ink that you can hit back at him.
- **Advancements** show the way, up to The Founder.

### Bait, sleep and old foes

**Bait.** Every beast has one food it can't resist. Throw it on the ground and step back. After 5 seconds, beasts of that kind within 64 blocks come to eat. If there is none, but place, time and weather fit, one comes from 40 to 60 blocks away, 20 to 40 in a cave. That works once every 5 minutes.

| Beast | Bait | Beast | Bait |
|---|---|---|---|
| Emberwolf | raw mutton | Hushmoth | sugar |
| Razorback | apple | Bramblehorn | sweet berries |
| Goldwing | gold nugget | Leadtoad | magma cream |
| Storm Heron | raw cod | Mockmonkey | melon slice |
| Anvilback | cactus | Rimehare | carrot |
| Quarrymole | potato, also without mining first | Riptail | raw salmon |
| Gravemare | wheat | Kitefox | raw rabbit |

**Sleep.** Beasts that came at night lie down at sunrise and sleep until they leave at noon. So does the owner of a den, every morning; it only comes to bait near its home. The Quarrymole, the Hushmoth, the Leadtoad, the Mockmonkey, the Gravemare and the Kitefox never sleep. The Riptail sleeps on its back in the water whenever nothing is going on.

**Sneak up.** While a beast eats or sleeps it notices you at 4 blocks if you sneak, at 10 if you walk, at 16 if you run. The first blow does double damage, but at most a quarter of its health extra.

**The one that got away.** A wild beast that kills you gets a name and comes back for you one level higher: half the time when the next one of its kind appears for you. Beat it, and you are even.

### Curses

Every fifth night is cursed in the Rune Wilds, and never in the Overworld. Nights are counted by the clock of the Overworld. A bell rings three times, the sun goes down and the sky turns green-black. Until the morning one Clinger after the other comes for everybody there, besides the other beasts.

| Curse | How you notice it |
|---|---|
| **Omen Cat** | Pawprints and moving grass, but no cat. When the prints stop, two eyes open and it pounces |
| **Glutton Hound** | A fat red hound gallops straight at you, as fast as you can sprint |
| **Clinger** | An empty coat crawls at you very fast, jumps at your face and goes through you. You are blind for 4 seconds, and it comes back out of black mist where it jumped from |

To meet one at once: `/spellbeasts summon gone_cat`, `glutton_hound` or `clinger`.

**Seven more roam the Rune Wilds,** and besides them only the Omen Cat and the Glutton Hound do. The Clinger comes to every land, but only on a cursed night. Of the others each land has its own, in the black lakes only Lure Anglers swim, and three live in the caves.

**Every blow of a curse beast adds two and a half minutes of its curse.** It shows up like a potion effect with its time, and milk doesn't help. If one kills you, it adds ten minutes. Nothing ends a curse before its time is up, so try not to get hit.

**They have no tricks.** Dodge, and hit them between their attacks.

| Beast | Its curse | What to watch for |
|---|---|---|
| **Grudge Goat** | Numb Hands: you hit and mine slower | Its horns throw you up, and it waits below |
| **Pale Adder** | Open Wounds: everything heals you half as much | Two lines of dust in the ground, where its teeth come up |
| **Bone Vulture** | Brittle Bones: falls hurt you twice as much | Rings on the ground, where its bones come down |
| **Omen Cat** | Ill Luck: a quarter of what you mine or kill drops nothing | Prints that stop, and two eyes |
| **Glutton Hound** | Hollow Gut: you get hungry twice as fast | It breathes you in, and jumps on you with its belly |
| **Coffin Leech** (caves) | Thin Blood: two hearts fewer | Never turn your back to it. Once it is on, it bites four times |
| **Grave Rat** (caves) | Rat Stink: monsters notice you from twice as far | It runs up to three times in a row |
| **Horn Snail** (caves) | Heavy Limbs: you move slower | Its track of slime holds your feet, and it comes along it |
| **Lure Angler** (black lakes) | Short Breath: air runs out twice as fast | Look away when the eye on its rod opens. You see nothing of it until you are in the oil |

To meet one at once: `/spellbeasts summon bloat_leech 3`, and the same with `grave_rat`, `horn_snail`, `lure_angler`, `grudge_goat`, `pale_adder` or `bone_vulture`. `/spellbeasts uncurse` lifts every curse.

### The Rune Wilds

Another world: a red forest, a white grove, black spires, golden plains and lakes of black oil, with caves of crimson rock below.

- **In:** a portal. Build a ring round a hole of three by three blocks, like the End portal's: a block of redstone in each corner, and on each side a keystone between two polished blackstone bricks. A keystone is made of blackstone down the left and right side of the grid, and iron ingot, rune and redstone dust down the middle. Put a Rune Key into each keystone, click again to turn it, and once more to take it out (one key does all four and is never used up; it is made of four fragments on a Rune Stone, like a rune, and each Keymaster of a hold drops one), and throw a splash or lingering bottle of dragon's breath into the middle. The portal fades in over three seconds, and only then lets you through. The Ender Dragon has to be beaten first. Then drop into the hole. One block in the Rune Wilds is 128 blocks at home, so 16 in the Nether.
- **Out:** through the portal at the other end, which builds itself.
- **The altar:** on top of a stepped temple in the Golden Plains. Six Shifters wait in the arenas, and each leaves a piece. Once all six lie on the altar, they come together and take everyone beside them to the colosseum and The Founder. The tablets stay until you beat The Founder, and until then a touch brings you back to it. Then they are used up. The way out opens in the middle of the arena and leads to your bed in the Rune Wilds, or to where you first arrived there if you have none. A bed there sets your spawn, but you can't sleep in it.
- **From start to end in half an hour:** see [TRY_EXTENDED.md](TRY_EXTENDED.md).
- **Quick way for testing:** `/spellbeasts rune_wilds`, and the same again to go home. To go straight to a place: `/spellbeasts rune_wilds red_forest`, `white_grove`, `black_spires`, `black_lakes`, `golden_plains`, `caves`, `ruin`, `arena` or `cave_arena`, from home or from one to the next.
- **Places:** Red Forest, White Grove, Black Spires, Golden Plains and Black Lakes. Some plants hurt: brambles scratch, black mushrooms with green spots poison, ember blooms burn. Don't swim in the lakes. Each place has its own sights: ribs, thorn trees and cracked red earth on the plains, giant trees two blocks thick in the forest, frozen pools and small points of white ice in the grove, lava pools and glowing cracks between the spires, and dead trees, mud and giant mushrooms at the lakes. There is no weather. It is always late afternoon, so beasts come at any time.
- **Runesilver** ore grows only in the walls of the caves.
- **Runesilver upgrade:** turns diamond into runesilver. Put the upgrade, a diamond tool, weapon or piece of armor and one runesilver ingot in a smithing table. It keeps its enchantments and wear. The upgrades lie in the chests of the dungeons below the ruins, in about every second one. Seven diamonds and a block of Wild Rock turn one into two. To try it: `/give @s spellbeasts:runesilver_upgrade`. The game's own netherite upgrade now shows netherite in the middle instead of diamond.
- **Runesilver's enchantments:** the metal is as strong as diamond, but beasts can raise its enchantments one level past the normal maximum, and all enchantments go together, also those that clash elsewhere. A pickaxe with Fortune and Silk Touch uses Fortune, and Silk Touch while you sneak. The first win over The Founder, the boss of the bosses, raises every enchantment on your gear with a rune by three levels. From then on beasts can raise everything one level further: runesilver to two past the maximum, all other gear to one. `/spellbeasts last_level` gives you that now. The tooltips show each level out of its highest, such as Sharpness V / VI, and on runesilver whether you have unlocked its max potential. Hold H over an item to see what each of its enchantments does, in numbers. The key can be changed in the controls. `/spellbeasts last_level take` lets you try it again.
- You can just about swim in the oil. You see three blocks far in it, it slows you, and a breath lasts seven and a half seconds. It spreads almost as slowly as lava.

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
- [ ] Do you find out each trick by yourself, without the table above?
- [ ] Do hunts come too often or too rarely? The chance is one in two at dusk and about one in three every 3 minutes, while no beast is near.
- [ ] A new world without commands: does the first night bring a beast, and do you find it?
- [ ] After your first beasts: do the advancements lead you to the Rune Wilds without this guide?
- [ ] The bosses aim at where you run to: does that feel fair, and do you see in time that you have to stop or turn?
- [ ] Go for a swim in a black lake. Are the Lure Anglers a nasty surprise, and can you still get out?
- [ ] When the Pale Adder bites into the ground, do you see quickly enough that the fangs come up in front of you, left and right?
- [ ] Does each curse beast's own attack feel like something only that animal would do? Can you dodge all of them?
- [ ] Is a cursed night in the Rune Wilds frightening, or only annoying? Are there too many Clingers, or too few? Can you find the Omen Cat by its prints?
- [ ] Can you follow the pawprints in the dark and in tall grass?
- [ ] Is sneaking up on a sleeping or eating beast worth it? Does bait make hunting too easy?
- [ ] Do Mockmonkeys find their way down from the trees to a melon slice?
- [ ] Meeting a beast with a name again: do you want revenge, or is it only a harder fight?
- [ ] The Rune Wilds, when you arrive: does it make you want to walk on? Is runesilver too easy or too hard to find?
- [ ] Can you find the Leadtoad by its croak alone?
- [ ] Can you see the Rimehare's plates on snow, and do you find out that you can break them?
- [ ] Slide off the Rimehare's ice before the third thump: is there time enough? And do you see the leap after it coming?
- [ ] Beasts now aim at where you are running to. Do you get hit when you just run on, and does it feel fair when you turn or stop in time? Try the Emberwolf, Razorback, Leadtoad and Bramblehorn.
- [ ] The Gravemare: can you see from the saddle to which side its head turns, and is there time to answer? Do you find out by yourself that you can get on? Is a pass fair when you run?
- [ ] The Rattlequill: do you find out that its quills can be pulled out, and can you see them in tall grass? Can you get half of them while it shoots? Do you slip through the gaps of a volley, and stop in time for the rain?
- [ ] The Riptail: do you want to run for its stone, and can you win the race? Is it fun from the bank, or do you feel you have to swim?
- [ ] Binders and curses do the same. Run from a Guard: do you see the dust where he will land, and can you still turn round? Is the Scribe's ink still slow enough, now that he throws two drops at runners? Can you get between them?
- [ ] The Catcher now steps into his slap. Do you still get away when you back off as soon as the book swings? And can you sidestep his chain, and get your sword back before the next one?
- [ ] When a curse beast comes, just run. The Glutton Hound keeps up, and the Omen Cat's prints get ahead of you. Is that frightening or only annoying?
- [ ] Is the Mockmonkey's copying funny, and do you find its trick through it?
- [ ] The Kitefox's gust: do you see it come early enough to jump into it? Does the ride bring you within reach of the fox, and does it feel good? Try it on a slope too. And do its columns of wind throw you up so that the fall hurts, but not so much that it feels unfair?
- [ ] The Kitefox's dive and whirl: can you tell where they go while you are running? Is it ever out of reach for so long that it gets boring?
- [ ] The Rimehare and the Kitefox: do they look like enemies to take seriously, and does everything on them do something in the fight? And their rare versions (dark with antlers of ice, bone white with a wrecked kite)?
- [ ] The rare Rimehare's leaps: do you get its antlers stuck in a wall? The Icemaul: do you notice that it is unprotected while its wall of ice stands?
- [ ] The rare Rimehare's star of ice: do you see in time where to stand? The rare Kitefox's blades: do you notice that they come back?
- [ ] **Sounds: a person has to listen to them.** See the next part.
- [ ] Looks: models, glow and animations at night, by day and in caves.
- [ ] Is it clear at a glance that a beast is open?
- [ ] Tooltips: too long? Anything you had to read twice?
- [ ] Do the weak enchanting tables bother you?
- [ ] Video Settings, Particles on "Minimal": can you still see everything that hurts? The stain of a Scribe, the shock ring of an Anvilback.
- [ ] At the end: the same evening with shaders on.

### Listening to the creatures

Except for the voices of the Archivists and the Shifters, every sound is made of the game's own recordings, lower or higher and several at once (`docs/SOUND.md`). They were only measured: length, loudness, how deep they are. **Nobody has heard them all.** Turn on subtitles and play them one by one, several times each:

`/playsound spellbeasts:binder.catcher.ambient hostile @s`

| Creature | Names after `spellbeasts:` |
|---|---|
| Binders | `binder.catcher.`, `binder.guard.`, `binder.scribe.` ambient, hurt, death; `binder.` ink_shot, blot |
| Keymaster | `keymaster.` ambient, hurt, death |
| Emberwolf | `beast.emberwolf.` ambient, hurt, death, yelp, snap, **growl**, **howl** |
| Razorback | `beast.razorback.` ambient, hurt, death, attack, **charge** |
| Rimehare | `beast.rimehare.` ambient, hurt, death, kick, box, snarl |
| Rattlequill | `beast.rattlequill.` ambient, hurt, death, **rattle**, **call** |
| Storm Heron | `beast.stormheron.` ambient, hurt, death, **spear** |
| Anvilback | `beast.anvilback.` ambient, hurt, death, step, butt, **rear** |
| Quarrymole | `beast.quarrymole.` sniff, hurt, death, **rumble** |
| Hushmoth | `beast.hushmoth.` **heartbeat**, burst |
| Goldwing | `beast.goldwing.` rattle, hurt, death, wings |
| Leadtoad | `beast.leadtoad.` ambient, hurt, death, leap, tongue, **squat**, **swell**, **fall** |
| Bramblehorn | `beast.mending_stag.` breathe, graze, hurt, death, leap, strike, **bellow**, **lower** |
| Mockmonkey | `beast.mockmonkey.` ambient, hurt, death, laugh, splat, **chatter** |
| Kitefox | `beast.kitefox.` ambient, hurt, death, gust, land, **inhale**, **fold**, **whirl**, razor |
| Riptail | `beast.riptail.` ambient, hurt, death, beg, **tap** |
| Gravemare | `beast.gravemare.` ambient, hurt, death, gallop, kick, stamp, **neigh**, **snort**, **held** |
| Curses | `beast.gone_cat.` **hiss**, hurt, death; `beast.glutton_hound.` belly, bite, hurt, death, **inhale**; `beast.clinger.` step, creak, rake, **crouch**, jump, through, vanish, return, skid, hurt, death; `beast.grudge_goat.` bleat, huff, slam, hurt, death; `beast.pale_adder.` **hiss**, strike, spit, teeth_in, fangs, hurt, death; `beast.bone_vulture.` **cry**, swoop, bone_lands, hurt, death; `beast.bloat_leech.` squirm, leap, slam, **gulp**, burst, hurt, death; `beast.grave_rat.` **squeal**, bite, scurry, whip, stuck, hurt, death; `beast.horn_snail.` slurp, bite, creak, gore, spit, slide, retreat, whirl, clack, hurt, death; `beast.lure_angler.` gurgle, bite, rush, **stare**, flop, hurt, death |
| Nine Swords | `boss.nine_swords.` grunt, hurt, death, **bellow**, **snort**, **roar** |
| Every beast | `beast.open` (it is open now) |

Bold ones are warnings or tell you that something has changed. Please ask yourself: does it fit the body? Would you know who it is with your eyes shut? Do you hear the bold ones in the middle of a fight? Is anything so loud, shrill or frequent that it gets on your nerves? Start with the Binders, `beast.open` and the Emberwolf, which you will hear most.

**With shaders.** Look at the ring of a Storm Heron on snow at noon: it should be a bright line with a dark edge. Two things may look different, depending on the shader pack, and are no fault of a fight. The Rune Wilds and a cursed night may get the pack's own sky and fog. Ink may look clear from inside, but it still blinds you.

## 7. Known limits

- **Nobody has played it yet.** Hundreds of automatic tests check the rules, but no person has fought a beast.
- The balance comes from calculations and from test players that fight like machines. Expect some of it to be wrong.
- Shaders are untested, and the sounds were measured, not listened to.
- Camps and the other places only appear in land that is newly made. `/locate` and the maps can point to one that was left out because a ravine runs through its ground. Then look for the next one.
- In Peaceful, wild beasts vanish.

## 8. Settings

`config/spellbeasts_extended.json` in the profile's folder. It appears after the first start. Restart the game after a change.

| Setting | Default | What it does |
|---|---|---|
| `spawnRate` | 1.0 | How often beasts come. 2 is twice as often, 0 is never |
