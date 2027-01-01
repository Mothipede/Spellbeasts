# Spellbeasts: fights

Companion to `SPEC.md` and `POWERS.md`. One short sheet for each creature. Anything not on a sheet follows section 1.

## 1. Shared rules

### Numbers
Health and damage on the sheets are for **level III**, in HP, on Hard, before armour. Other levels multiply them (round to 0.5):

| | I | II | III | IV | V | VI | VII |
|---|---|---|---|---|---|---|---|
| Health | x0.65 | x0.8 | x1 | x1.2 | x1.45 | x1.75 | x2.15 |
| Damage | x0.75 | x0.85 | x1 | x1.15 | x1.35 | x1.55 | x1.75 |
| Size | x0.95 | x0.97 | x1 | x1.03 | x1.06 | x1.1 | x1.15 |

Timings, speeds and ranges are the same at every level: learn a beast once.

**Difficulty** (moth, 1 January 2027): all numbers and the ladder below are for Hard. On Normal everything of ours does 80 % of its damage to players, on Easy 60 % (`DamageScale`). Health, attacks and timings stay the same. Our creatures don't follow the game's own rule, which halves blows on Easy and makes them half as strong again on Hard. It can be changed at any time, also in a fight.

**Level of a wild beast:** always III, wherever it is (moth, 1 January 2027: all of them should be about equally hard). The other levels are for what isn't wild: beasts of the first nights in Extended (I), old foes and shapes.

### How hard they are
moth's ladder (1 January 2027). The number is for the whole fight: health, damage, speed, size and how hard it is to get out of the way all count.

| | |
|---|---|
| 1 | every spell beast, and a camp of Archivists together |
| 1.5 | rare spell beasts |
| 2 | the Keymaster |
| 2.5 | spell bosses |
| 3 | super rare spell bosses: the same attacks, only stronger |
| 3.5 to 4 | shapeshifters |
| 5 | The Founder, for somebody in the best gear |

`FightReportTests` measures it: a careless and a careful player with a sword and one with a bow, all in diamond without enchantments, fight each of them again and again. What counts is how much health a win costs them, two thirds for the better weapon and one third for the other. The number goes by the square root of that, so a 2 has twice the health and also hits twice as hard. Chance moves it by up to 0.3 from one run to the next.

    ./gradlew :base:runGameTest -Ptests=fight_report -Pfights=2400 -Pof=ice_bear,cinder

Whole fights against shapeshifters and The Founder, in the gear that one can have before him:

    ./gradlew :extended:runGameTest -Ptests=shapeshifter_fight_report -Pfights=10000 -Pof=red_forest,founder -Pgear=runesilver

`-Pdifficulty=normal` or `easy` measures on that difficulty instead of on Hard. `-Preads` adds a skilled player who also jumps waves and leaves marks. They don't count for the number, they only show what skill is worth. `-Ptests=dodge_report -Pfights -Pof=cinder` tries twelve ways out of every attack of a boss, each early and late.

After any change to an attack, measure again and set `health` in the module of the beast until it fits, and `rareHealth` for the rare one (1.5 times as much unless it says otherwise). If it would need far more health than suits its size, use `strength` too, which multiplies all its damage.

### Attacks
- **Timing** is wind-up / active / recovery in ticks (20 t = 1 s). No wind-up is under 12 t.
- The aim stops following you for the **last 6 t** of every wind-up. After that, stepping aside always works.
- **Nobody stands still.** A leap, charge or shot aims at the place where you will be if you just run on, judged by your last few steps. So running on is what gets you hit: turn round or stop once it has fixed its aim. It aims no further ahead than 10 blocks or the next wall.
- A creature rests 40 t between attacks unless its sheet says otherwise.
- Some runs, rolls and slides **bend after you** a few degrees a tick. From 3 blocks away they go straight on, so a late step aside always works.
- Speeds: blocks a second (b/s) for walking, blocks a tick (b/t) for leaps and shots. You walk 4.3 b/s and sprint 5.6. For a walking mob the speed attribute is `sqrt(b/s / 43.2)`.

### Which attack
A creature does what the moment asks for, not the next move of a list. `Fighter.choose()` holds the attacks that make sense right now, each with a weight, and picks one by chance. What it has just done counts 0.15 of its weight, the one before that 0.6, and what it has not shown yet in this fight counts double. So you can tell what it wants from where you stand, but not count its attacks along.
- **Every attack has a job:** get somebody off (push, throw, sweep), reach somebody (leap, charge, pull), or make the ground bad for whoever stays away (rain, lightning, thorns).
- **Crowded:** you have been at its side for 2.5 s, or hit it three times since its last attack. Now it wants you gone, and the attacks that do that weigh two or three times as much. After the third blow it also rests only 8 t more: three hits and out.
- **Kept away:** you have been more than 8 away for 3 s. Now it reaches for you.
- **Eating, drinking or drawing a bow** within 10 blocks of it cuts its rest short too. Heal behind something, or right after an opening.
- **Behind it:** the attacks that reach there weigh more.
- Wind-ups never get shorter, and a trick always opens it. Bosses have no trick.

**Every beast's set:** one plain hit or charge, two of the common types (breath, fan of shots, shock ring, spin, burst, rain, three in a row, haul) and one attack that is its own. A rare one has a second one of its own. Attacks of the same kind are about as hard on every beast.

| Beast | Health | You won't leave it alone | You keep away |
|---|---|---|---|
| Anvilback | 170 | stamp; rare: quake | boulder, three stones at once; rare: spin |
| Bat | 120 | clap, a wail, and then the shriek for the dive; rare: drop | shriek, echo |
| Dartfrog | 80 | kick; from wall to wall and then at you; rare: bones that stay in the ground | tongue, darts and the leap after them |
| Emberwolf | 58 | shakes embers off all round; rare: encircle | three leaps |
| Goldwing | 145 | rare: whirl | feathers, three fans, three dives; rare: two rows of falling blades |
| Gravemare | 100 | hind kick | pass, grave fire, also under runners; rare: with two ghost horses |
| Hushmoth | 100 | needle, mirage, gale | scale cloud, falling scales; rare: brood |
| Ice bear | 110 | slam, breath | ice wall in front of you, which hides the next attack: slide, slam or breath, right through it; rare: the wall bursts at you |
| Kitefox | 105 | whirl, updraft | gust and dive; rare: razor |
| Lava lizard | 90 | tail, which throws you to where its fire reaches; a hard crust that bursts off | furnace, three globs; rare: pounce, eruption |
| Leadtoad | 160 | heavy instead of the hop that opens it, quake; rare: lash | high hop, tongue |
| Bramblehorn | 140 | vault, stamp, whirl | tilt; rare: a circle of thorns, roar |
| Mockmonkey | 44 | frenzy | stones, swing; rare: barrage, slam |
| Newt | 125 | arch, sweep, breath of poison; rare: flail | slide; rare: cast |
| Owl | 125 | hides under its wings, and whoever hits it gets the claws; shout, and then it takes off | swoop, or three of them; rare: stare, snatch |
| Penguin | 115 | slap, and it slides after you; twirls on its belly; rare: bray | slide, plunge, rift; rare: a crack that hunts you, rebound |
| Quarrymole | 115 | pounds the ground, digs in sooner, fissure | mound run; rare: upheaval |
| Rattlequill | 85 | rush; rare: burst | volley, rain; rare: lances |
| Razorback | 115 | throws itself on its side, quake; rare: spins after you like a top | charge, three in a row |
| Rimehare | 125 | thorns | the track, three leaps; rare: kicks plates of ice |
| Riptail | 170 | slap, two rings of water; rare: whirlpool | stone, spin, wave, three rolls |
| Rock beetle | 170 | bite; rare: shatter | rush, spew, rockfall, a heap of stone that it shoves; rare: rampage |
| Scorpion | 100 | burrow, whirl; rare: two stings | burrow, venom; rare: stings along your tracks |
| Squid | 110 | whirl; rare: grasp | jet, dart; rare: ink rain |
| Storm Heron (spell boss) | 400 | calls the bolt down on its own feet, ring 4 wide, throws you | call, three steps, cage, march, dive |
| Nine Swords (spell boss) | 480 | three hooks with its horns, the last one tears a furrow of swords open; rolls over, which drives swords up beside it | gallop with swords shooting up out of its tracks, clods, its own blades, which the jolts of its fight shake out of its hide and which lie on the ground |
| Crystal Jaw (spell boss) | 480 | coils round you, or slams | dives into the ground, ploughs after you with only its crystals showing, and bites from below; volley, sings its crystals to bits |
| Old Cinder (spell boss) | 240 | claws, or the tail for whoever stands behind it, both with rows of flames | leaps and lands in a wave of fire, whirls a burning ball on its chain twice round and slams it down, breath, wildfire that ends in an eruption, howls burning rock down |
| Quiet One (spell boss) | 380, and below 60 % it heals up to a quarter until somebody hits it | slams its wings down: the floor rolls away in a ring of small moths | swoops with two likenesses of itself (four when weak), whirlwinds that lift you, a wall of ten eyes that shoot one after another, turns into a swarm and comes to kiss you |
| Grand Shell (spell boss) | 450 | sweeps with her tusks, tail behind, throws you off her back with two rings of stone | charge between slabs of earth, stamps waves through the floor (three when weak) or rows of standing stones, throws the five stones that hang round her |
| Switchtail | 90 | a ring under your feet, lash | rings and trades; rare: cage, juggle |
| Web spider | 140 | rare: flurry | snare, web, pounce, a ring of webs; its pounce comes next once you are in a web; rare: brood |
| Catcher | 45 | slap, then he darts off | the chain, sooner at whoever eats or draws a bow |
| Guard | 66 | shove, and the smash once there is room | smash |
| Scribe | 36 | burn | ink shot; blot under whoever settles down |
| Keymaster | 300 | chain sweep, or a ring of keys round you | key fan, ring of keys |

### Open
Solving a trick makes the creature **open**: it can't act and takes **double damage**. The sign is the same for all: `crit` over its head and `entity.ravager.stunned`. It can't be opened again for 60 t afterwards.

### Bosses
No boss has a trick (moth, 1 January 2027: "thug it out, kill it, don't die"). Nothing but fighting beats the spell bosses, the Keymaster, the shapeshifters with their shapes, and The Founder. They have much health, hit hard and are hard to dodge, and there is nothing to wait for.

The one thing on top is the **stagger**. Take a fifth of a boss's health within a short time, and it can't act for 2.5 s. Hits do no more damage than usual then, they are just free. Only the blows and shots of players count. How long that time is depends on its health: 7 HP a second on average, so 7 s for Old Cinder and 11 s for Grand Shell. It can't stagger again for 60 t, and what it lost while it staggered doesn't count for the next time. The numbers are at the top of `Fighter.java`.

### Weak
At a quarter of its health a beast limps and sheds scraps of paper. A chained book works now.

### Where they come from
- **Night** for beasts begins at dusk (12000), before beds work, and ends at sunrise (23000). At dusk roll 50 % for each player without a beast within 128 blocks, and every 3 minutes 35 %. Beasts that never leave don't count, nor those in the caves for a player on the surface. Pick a spot 40 to 80 blocks away in loaded chunks where a beast's biome and conditions fit, as far from every other player too, and not in block light above 7. Tracks lead there. They stop while the beast fights and come back for the same player when it is calm. Everyone near them sees them. In a cave it is 20 to 40 blocks, because caves farther away rarely connect, and there are no tracks.
- Underground beasts roll the same way, day and night.
- **First nights.** Until a player has taken a beast, the first three nights outdoors surely bring one, at level I. Emberwolves come as two. Each new player gets their own. A minute later they hear it twice from its direction. If no place fits, it is tried again every 3 minutes.
- **Without a day cycle** (Nether, Rune Wilds) the time of day never matters: roll every 3 minutes, always, and leave after 10 minutes instead of at noon. In the Rune Wilds the roll is 70 %.
- A beast that isn't fighting leaves at noon, or after 60 s with nobody within 128 blocks. One that carries your things, or broke out of your gear, stays.

### Bait
Every beast has one food it can't resist. Throw it on the ground and step back. After 5 s:
- **Beasts of that kind within 64 blocks** that aren't fighting come and eat for 100 t, head down. The whole pack comes. One item for each of them, and then they want no more for 5 minutes.
- **If there is none,** but place, time and weather fit, one appears 40 to 60 blocks away (20 to 40 in a cave) and comes. Tracks lead to it as usual. Once every 5 minutes for each player, and not in Peaceful or without monsters.

| Emberwolf | Razorback | Goldwing | Storm Heron | Anvilback | Quarrymole |
|---|---|---|---|---|---|
| raw mutton | apple | gold nugget | raw cod | cactus | potato, also without mining first |

| Hushmoth | Bramblehorn | Leadtoad | Mockmonkey | Rimehare | Riptail | Gravemare | Kitefox |
|---|---|---|---|---|---|---|---|
| sugar | sweet berries | magma cream | melon slice | carrot | raw salmon | wheat | raw rabbit |

The owner of a den only comes to what lies within 12 blocks of its home.

The journal names the bait of a beast as soon as you have found its first track.

### Sleep
A beast that came by night lies down where it is at sunrise and sleeps until it leaves at noon. Its glow goes out. The owner of a den does so every morning, at home. The Quarrymole, the Hushmoth, the Leadtoad, the Mockmonkey, the Gravemare, the Kitefox and the Riptail never sleep, and nothing sleeps where there are no days. The hinds keep watch while their stag lies there, but don't warn it.

**On the way to its bait, eating or asleep** it notices you, if it can see you, at 4 blocks when you sneak, 10 when you walk and 16 when you run. The first blow does double damage, but at most a quarter of its health on top: a good start, no kill. Then it stays awake for at least 10 s.

### The one that got away
A wild beast that kills a player gets a name, and that player will meet it again: when the next beast to appear for them is of its kind, half the time it is this one, one level higher (up to the highest in the wild, V). At most three wait for one player; if it wins again, it only grows. The sure beasts of the first nights are never old foes.
- **You know it** by the name over its head.
- **Take it, and the name stays in the item:** "Emberwolf IV, *Old Ashjaw*". It keeps it when an equal beast joins it, and when it breaks out. However it dies, you are even.
- Beasts that never leave by themselves (out of gear or a book, from an egg, in a den, a boss's helpers) and curses don't count.
- Names: Old Ashjaw, Split-Ear, Mother Thorn, Grey Widow, Half-Tail, The Miller, Crooked Nell, Nobody's Friend, Tatter, Hollow Jack.

### Always
- Beasts don't open doors and never break or place blocks.
- **Can't reach you for 5 s** (pillar, boat, closed room): it backs off out of sight, heals 5 % a second, and returns when it can reach you.
- Attacks don't go through walls, floors or closed doors, unless the sheet says so. Pets and villagers next to you are spared; only its target gets hurt, and a pet that attacks it.
- No throw or pull sends a player into lava or the void. The damage still counts.
- They swim at half speed and don't drown. A hit throws you out of a boat or minecart.
- For each extra player within 24 blocks at the start, health +40 %. The finishing blow decides who gets the beast.
- In Peaceful beasts vanish, and Binders stop fighting. A beast that broke out of your gear stays, and gives itself back at a touch.
- **Drops:** 1 to 3 essence of its kind plus one for each level, experience, and the extras on its sheet. If it dies over lava or the void, they appear at the feet of the player who killed it.

### Look
- **Real animals first.** Good proportions, a clear pose, muted natural colours, and one glowing accent each. Close to vanilla in blockiness (16 pixels to a block), with a little more shape: jointed legs, a neck that moves, a readable face.
- They stand out by silhouette, movement and light, **not by size**. Only rare ones are bigger. No other beast is heavier than a horse, no boss much bigger than a ravager.
- Model parts are in pixels, width x height x length. Sizes in blocks are the hitbox (width x height), then the length.
- Glow is a second texture in the vanilla eyes layer. No shaders of our own, no post effects, no custom render targets, so Iris shader packs work. Screen effects are plain images drawn with the HUD.
- Every creature needs `idle`, `walk`, `open`, `death` and one animation for each attack. With bait it also needs one for eating, and one for sleeping if it sleeps.
- Sounds are vanilla ones with the pitch in brackets.

---

### The two skins and the rare ones
Every beast has two skins, A and B, with the same shape and movements. Which one it wears is chance, half and half, for usual and rare ones alike, and it keeps it. `/spellbeasts compare <id>` puts all four side by side. A rare one is always darker, has parts that it fights with, and is bigger. Its hitbox grows along, and so does its reach, by half its extra width.

| Beast | A | B | A rare one | Rare size |
|---|---|---|---|---|
| Emberwolf | charred black | rust brown | blue fire, on black or on ash | x1.2 |
| Razorback | brown | grey | black or dark red, red eyes, three razors | x1.15 |
| Goldwing | black and white | black and grey | black or dark brown, long gold blades in wings and tail | x1.5 |
| Storm Heron | the tall shape of Long Thunder, storm blue with long sparking quills | black as night | white, with black and gold flight feathers | x1.15 |
| Nine Swords | dark brown | red brown | white, with golden swords and black horns | x1.15 |
| Anvilback | iron | bronze | charred and glowing inside, a helmet, spikes, a hammer in its crown | x1.15 |
| Quarrymole | dark brown | clay brown | black or slate blue, a miner's cap with a light, shovels in its back | x1.25 |
| Hushmoth | ash grey | bark brown | black or ash, the hems of its wings on fire | x1.35 |
| Bramblehorn | red brown | dark brown | black or dark green, antlers overgrown with thorns | x1.3 |
| Leadtoad | light lead | dark lead | black or violet, full of glowing cracks, a spiked ball | x1.25 |
| Rimehare | white | grey | black or dark blue, antlers of ice | x1.45 |
| Riptail | dark brown | chestnut | black or dark teal, a snapped trident in its back | x1.4 |
| Mockmonkey | olive brown | dark brown | black or slate, arrows in its back | x1.4 |
| Gravemare | black | brown | darker, much more fire, a saddle | x1.1 |
| Rattlequill | dark, pale mane | brown, brown mane | black or burnt brown, seven quills like lances | x1.3 |
| Kitefox | russet | grey | black or dark blue, blades of bone on its back | x1.3 |
| Inkhook | dark blue | dark green | black or dark red, yellow lights, an anchor | x1.3 |
| Dartfrog | yellow | yellow and black | black or brown, its own bones on its back | x1.4 |
| Switchtail | violet | grey violet | black or deep violet, a sting and barbs | x1.4 |
| Shriekwing | rust brown | slate | black or dark brown, edges of its wings glow | x1.3 |
| Spindlespider | black | brown | black or dark green, blades on its legs, its eggs under it | x1.2 |
| Sandsting | sand | orange | black or dark red, three stings | x1.25 |
| Slagmaw | basalt | bluish basalt | burst open, a sail of slag | x1.35 |
| Gravelgut | grey | mossy | black or dark blue, crystals that blaze | x1.3 |
| Icemaul | white | cream | black or dark blue, armour of ice | x1.3 |
| Spearbill | black | slate blue | darker, a crest, blades and a lance of ice | x1.2 |
| Stitchnewt | dark green | sand | black or deep green, bright seams, a sail | x1.25 |
| Hooktalon | bark brown | grey | nearly black, ear tufts and claws that glow, eyes painted on its wings | x1.35 |

The usual Shriekwing is also a third bigger than its model.

## 2. The eight beasts

### Emberwolf
**A pack that takes turns. Watch the circle, sidestep the one that lunges.**

**Look:** a lean wolf, 0.9 x 1.1, 1.6 long, charred, with embers in the cracks of its coat and a low mane of fire. Body 8x8x15, ruff 10x9x7, head 7x6x6, snout 3x3x5, legs 3x9x3, tail 3x3x10, three flame planes 8x6 along the neck. Coat `#2B2320` `#3D302A` `#54413A`, glow `#FF7A1F`, eyes `#FFE08A`. **The leader's mane is white** `#FFF3C4`.
**Sound:** `entity.wolf.growl` (0.7), `block.fire.ambient`.
**Lives in** plains, savanna, taiga, groves and snowy plains. Night, dry weather. A leader and 2 others, 3 from level III.
**Health** 58, others 42. **Speed** 5.0.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Lunge | 14/8/18 | Leaps 6 at 0.8 b/t | 12, burns 3 s | Crouch, mane flares, growl | Sidestep. On a shield it bounces off: open 30 t |
| Snap | 12/3/10 | 2 | 7 | Head pulls back | Step back |
| Howl (leader, every 14 s) | 24/10/20 | Pack | - | Leader stops, head up | Hit it to cancel, or face two lunges from opposite sides |
| Encircle (rare) | 20/44/18 | A ring 3.6 wide round where you are | 6 for touching the wolf or its fire, burns 4 s | Looks round, the tail flares up | Get out before the ring is closed, or jump the low fire. When it is closed the wolf lunges through the middle |
| Shake (leader) | 20/16/16 | A ring of embers to 4.5 | 8, burns 4 s | Shakes itself like a wet dog, embers fly | Step back |
| Harry (leader, every 9 s, rare 6 s) | 16/50/30 | Three leaps of 5, one every 20 t | 7 each, burns 4 s | Crouch, hackles up | Step aside three times. Then it pants with its fire low: that is your chance. A shield opens it as with the lunge |

**Rare:** a heavier wolf with hackles that rise before it attacks, more fire on neck, back and tail, blue, and a coat of ash. 6 s between encircling and harrying, never while wet. Water also puts out the ring it has made. The rest of the pack is ordinary.

They circle at 6 blocks, 60 t before the first lunge. One wolf attacks at a time, every 32 t, mostly one you are looking at. The first howl comes after 7 s, and only while two others burn.

**Trick: put them out.** Rain, water, a snowball, or a splash water bottle within 4 blocks soaks a wolf for **120 t**: no fire, half speed, no lunge. Standing in rain cools your weapon too. A splash bottle doesn't.
**The power is in the leader.** If a cold hit kills it, another wolf's mane turns white, and that wolf keeps its wounds. Only the last one leaves essence. If a hot hit takes it, the rest go out and run.
**Low health:** the leader lunges twice in a row. **Extras:** coal.

### Razorback
**A bullfight. Stand in front of something solid, wait, step aside.**

**Look:** a wild boar, 1.3 x 1.4, 2.1 long, heavy in the shoulder, with a ridge of steel-edged bristles. Shoulders 17x15x12, rump 13x12x11, head 10x10x10 carried low, snout 6x5x3, two curved tusks, legs 5x7x5, five ridge plates getting smaller. Bristle `#4A3528` `#5E4433` `#7A5A42`, tusks `#EFE6CF`, steel `#B9C0C4`, eyes `#D9412E`.
**Sound:** `entity.pig.ambient` (0.5), charge `entity.hoglin.angry` (0.7).
**Lives in** forest, birch and dark forest, swamp, old growth taiga, jungles, mushroom fields. Night. Leaves you alone until you come within 10.
**Health** 115. **Speed** 2.1, charge 0.6 b/t.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Charge (5 to 16 away, with a free way) | 30/28/24 | 16 in a line, 1.6 wide | 9, long throw | Scrapes the ground **three times** with its head up. With the third it roars and drops its head | Step aside after the third scrape. If you run, turn round: it cuts off your way, unless a tree or wall is in between |
| Tusk sweep (close) | 12/4/14 | 2.5, 100 degrees | 6.5 | Head dips to one side | Step back |
| Wallow (beside or behind it) | 16/4/26 | 2.2, to that side | 13 | Leans away from you, and the ridge on its back stands up | Step back. It lies on its side for a second: hit it |

The ridge stands up like the hackles of any angry boar: before a charge, while it runs, and when it is about to come down on you.

**A rare one** has nine old swords in its back, and fights with them.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Rampage (all) | 16/20/8 | 16 at 0.9 b/t, up to three runs, each bends after you 1.5 degrees a tick | 14 | One scrape | Step aside each time, best with a wall behind you |
| Spin like a top | 20/50/24 | 1.5 round it, after you at 0.34 b/t, turns 4 degrees a tick | 8, twice | On its back, the swords fly out level | Lead it into a wall: it lies there |
| Quake (all, up to 5.5) | 20/14/26 | 8, a ring along the ground | 12 | Rears up and throws itself on its back, onto the swords | Jump the ring, then run in: for 24 t it is belly up and takes x1.5 |

**The swords.** Landing on them drives them in deeper, and for 10 s it hardly rests and only runs, tusks or wallows. A wall that holds its tusks jolts them loose again.

**Trick: make it hit a wall.** A charge of 4 blocks or more into any full solid block, also one you just placed, sticks it fast: **open 50 t**, about four blows of an iron sword, so it takes two crashes. It doesn't charge at all when something solid is in the way already. It runs up slopes and jumps down 3 blocks, but stops at a deeper drop or lava. Fences and doors end the charge without holding it. In water it charges at half speed.
**Low health:** a charge that misses is followed at once by another, one time. **Extras:** porkchops, leather.

### Goldwing
**A robbery and a chase.**

**Look:** a large magpie, 0.8 x 1.1, 1.9 long with its tail, wings 3 across. Body 8x8x12, head 6x6x6, beak 2x2x5, legs 1x6x1, wings in two sections 10x1x9 and 10x1x7, a tail fan of three blades 5x1x14. Black `#17181C` with a blue shine `#2F4A78`, white belly `#EDEBE2`, gold feather tips `#F5C63C`. You can see your item in its beak.
**Sound:** `entity.parrot.ambient` (0.5) as a rattle, wings `entity.phantom.flap` (1.3).
**Lives in** windswept hills and forests, savanna plateau, cherry grove, snowy slopes and all peaks. Night to noon.
**Health** 145. **Speed** flying 5.2, a little slower than your sprint.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Swoop (steals) | 20/12/30 | Dives from 6 up | 2.5 | Circles once, a gold glint, wings fold | Hit it or raise a shield: it steals nothing and is open for 40 t |
| Feather fan (in a lair) | 16/2/20 | 5 feathers, 16 far | 4 | Wings spread, edges glow | Stand between two feathers |
| Peck (on the ground) | 12/3/10 | 2 | 4 | Beak pulls back | Step back |
| Reap | 20/64/26 | Three dives without a rest | 12 | Calls, and turns round between the dives | One hit ends all three |
| Storm | 18/26/22 | Three fans, the second through the gaps of the others. Two feathers of a rare one are blades | 7 | Wings spread wide, edges glow | Stand in a gap, then step aside |
| Whirl (rare) | 14/10/18 | 2.6 all round | 13 | Winds itself up | Step back |
| Falling blades (rare, every 15 s) | 20/48/24 | Two rows of 16 blades under its way, at 0.8 b/t, the second across the first | 10 | Hangs level in the air, a gold glint | One step to the side |

It takes one gem or ingot from your inventory, 2 from level III. Then it flies off, one flight of about 20 blocks, and lets go of it where it lands. **Your things always drop from the bird.** If you carry nothing it wants, it leaves you alone. In a lair it fights everybody.

**Trick: the fishing rod.** Hook it in the air or on a perch and reel in: it drops what it holds and is grounded, **open 100 t**. One arrow for 8 HP or more grounds it for 30 t.
**Low health:** a wing breaks and it can't fly any more. **Extras:** feathers, gold nuggets.

### Storm Heron
**Artillery. Keep moving, and get to it.**

**Look:** a heron, 0.9 x 2.4, all legs and neck. Body 8x8x13, neck in three pieces 3x6x3, head 4x4x6, beak 1x1x10, a comb of quills down its head, neck and back, legs 2x17x2, wings 3.5 across when open. Slate `#4B5F78` `#6A829C`, belly `#D9E4EA`, beak `#E3B23C`, crest glow `#6FC7F2`.
Sparks climb its quills before each bolt, and leave them for the sky when it falls.
**A rare one** has the shape of Long Thunder: tall, with long sparking quills on its head and neck. They catch a charge when it calls. What is left goes into the ground where a dive ends.
**Sound:** call `item.trident.thunder` (0.6, quiet) under `block.beacon.activate` (1.8).
**Lives in** rivers, beaches, swamps, mangroves. Night, and any time in rain.
**Health** 300. **Speed** 3.4. Stays 10 to 14 away.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Called bolt (every 70 t) | 30/1/20 | Ring of radius 1.8, up to 24 away | 17 | A blue ring follows you, then stops and fills for 15 t (in water it stops at once, 30 t). In the last 10 t it shoots up and turns white | Walk out of it. A shield does not help |
| Three steps (every 2nd call, from III, not in water) | 24/25/24 | Three rings ahead of you, one after another | 12 | Crest lifts three times | Turn round |
| Spear (close) | 14/4/20 | 4 in a line | 13 | Neck folds into an S | Step aside, then hit it |
| Rare: cage | 30/21/20 | Six rings in a circle round you, shown after 10 t, then one in the middle at 50 t | 14 | Wings and beak go up and stay up | Stand still in the middle, then walk out |
| Rare: march | 30/29/16 | Eight rings in a row from the bird through you, 3 apart, one every 4 t | 14 | Neck straight out, nods with every bolt | Step out of the row |
| Rare: dive (from 5 to 16 away) | 22/14/26 | Comes down where you will be, 2 wide | 16 | Crouches, wings straight up | Turn round, then hit it while its beak is stuck |

Bolts need open sky. Under a roof it comes in with the spear, also as a helper. On a ladder or the edge of a pillar you are out of its reach.
**Low health:** it stops backing away and calls every 45 t. **Extras:** feathers, raw copper.

### Anvilback
**A walking bunker. Stand close on purpose, to see its belly.**

**Look:** a heavy tortoise, 1.6 x 1.4, 2.1 long, with a shell worn flat like an anvil. Shell base 25x8x28, top 20x7x22, flat crown 13x3x15 with a small horn, head 8x7x9, neck 5x5x6, legs 7x7x7. Iron `#3E4347` `#575E62` `#737C80`, moss `#8E9A78`, skin `#6B6A4F`, belly `#E8C98F`, eyes `#F2B84B`.
**Sound:** steps `entity.ravager.step` (0.8), a hit on the shell `block.anvil.land` (1.6, quiet).
**Lives in** badlands, desert, stony shore, windswept savanna. Night. Leaves you alone until you come within 5.
**Health** 170. **Speed** 1.2, and it can't be pushed.
**Armour:** hits do 10 % and wear your weapon 4 extra, except from its front, on the head: 50 %.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Stamp (within 4, every 90 t) | 34/12/30 | A ground ring to 6 blocks | 10.5 | Rears up on its back legs | **Hit the belly**, then jump the ring |
| Headbutt (in front) | 14/4/16 | 2.5 | 6.5 | Neck pulls in | Step to the side |
| Boulder (5 or more away) | 22/32/20 | Rolls 16 in a line. Every second one goes to where you are running | 8 | Rakes the ground, a stone rises | Step aside; if you run, turn round |
| Three stones | 26/32/20 | Three boulders, 24 degrees apart | 13 | Digs its plough in three times | Stand between two |

**Trick: the belly.** Between t 10 and 34 of the stamp, hits from the front do full damage. A fifth of its health in one rearing (18 HP at level III, two good hits with an iron sword) topples it: **open 100 t**, on its back.
**Low health:** it stamps twice in a row, belly showing both times. **Extras:** iron ingots, turtle scutes.

### Quarrymole
**It comes out of the wall. Read the cracks, bring a lantern.**

**Look:** a fat mole, 1.0 x 0.9, 1.4 long, with digging claws and a pink star nose. Body 15x13x18, head 9x8x8, ten nose fingers, front paws 7x2x6 with four spades up to 10 long that end in pale points. Fur `#322A28` `#463B38` `#5F524C`, claws `#DAD4C2`. Copper ore has stuck in its fur and on its claws: dull `#2F7468` while it is quiet, bright `#8FEBD6` when it strikes or is struck, the way redstone lights up.
**Sound:** digging `block.stone.break` (0.7), sniff `entity.sniffer.sniffing` (1.5).
**Lives** below y 45, near a player who mined 24 stone blocks in the last 3 minutes. Any time. You hear scratching for 5 s before it first attacks.
**Health** 115. **Speed** 3.0 in the open.

It moves inside natural stone and dirt **without changing a block**: it is simply hidden and can't be hit there. Particles and a cracking overlay show where it is.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Burst | 20/8/40 | Out of a wall, floor or ceiling 2 to 5 away, leaps 4. If you have no room to dodge, from just beyond its reach | 16 | Cracks and dust on that spot, a rumble | Get out of its line, then hit it |
| Rake (twice) | 12/4/8 | 2.5 | 11 | A paw lifts high, then sparks where the claws scrape the stone | Step back |
| Mound run (you are away from walls) | 24/30/20 | 12 at 0.6 b/t on natural ground, bends after you 3 degrees a tick | 15, throws you up | A hump of earth comes at you | Step aside |
| Fissure (within 9, every 8 s) | 22/28/18 | Three lines, 40 degrees apart, 11 long | 14, throws you up | Drives both paws into the ground, a rare one two of the shovels from its back, which cracks 8 t before it bursts | Stand between two lines |
| Pound (within 4.5, every 7 s) | 18/14/18 | A ground ring to 7 | 10 | Up on its hind legs | Jump the ring |
| Upheaval (rare, often instead of digging in) | 16/40/22 | Follows you below the ground for 20 t, then radius 2.2 | 12, throws you up | It dives until only the shafts in its back cut through the ground like fins, they run to you, and a round patch cracks for 20 t | Walk off the patch |

It stays out for 60 t, then digs back in (16 t). In its own lair it comes up and fights on foot where it finds no rock to burst out of.

**Rare:** old and scarred, with miners' shovels in its back, which it fights with and which rattle when it is hit, and veins of redstone in its fur that light up like its copper.

**Trick: light in its face.** While it is out, look at it from within 6 blocks holding a lantern or another full light (level 15) in either hand for 10 t. A torch in the hand is not enough. Or have one placed where it comes out (block light 13). It covers its eyes: **open 60 t**.
**Low health:** three spots crack at once. Only the real one rumbles. **Extras:** raw iron, raw gold.

### Hushmoth
**It is only there when you aren't looking. Look, strike, and get out of the way.**

**Look:** an ash-grey death's-head moth, 0.8 x 1.0, wings 2.6 across, with an eye spot on each upper wing, a pale skull in the hair of its back, thin hairy legs and a tongue like a needle. Dust `#5C5566` `#787182` `#9790A1`, spots `#2A2438` ringed `#A79BC9`. They glimmer, and flare up when it strikes or is caught. Dust falls from its wings all the time and pours off them in an attack.
**Sound:** none of its own. The closer it is behind you, the quieter cave sounds and music get, from 16 blocks down to 15 % at 3. The subtitle says "Silence" and the screen edge pales, so you don't need to hear it.
**Lives in** the lairs of the upper caves.
**Health** 100. **Speed** 5.3, flying: it catches a walking player, and only just not a sprinting one.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Dust kiss | 20/3/16 | 2.5, only from behind | 18, Darkness 2 s | Silence, then two heartbeats | **Turn round** |
| Scale cloud (as it tears loose, from III) | 14/40/0 | Radius 2.5 | 5 every 20 t | Wings tremble, dust pours off | Step out |
| Needle (as it tears loose while you still stare) | 14/8/12 | 7.5 at 0.9 b/t, to where you are running | 14 | Wings fold back, the tongue points at you | Step aside, then hit it before it is dust |
| Mirage (as it tears loose, from III, within 10) | 16, then 44 in the ring | It and three images of dust fly round you at 3.4, and the ring follows you at 0.1 b/t. Then all four shoot at you with the needle | 14 from the real one, Darkness 1 s from an image | It spins in a whirl of its dust | **Find the one that dust falls from** (the others are a little thin and throw no shadow) and strike it: the images fall apart, and it sags for 22 t and takes double damage. An image that you strike bursts in your face: Darkness 1.5 s |
| Gale | 18/6/18 | 7, 80 degrees | 11, throws you back. A rare one burns you 3 s | Three slow beats, then the wings and the tails behind them crack forward | Get out from in front of it |
| Falling scales | 20/42/12 | Four clouds, radius 1.6, one every 9 t, each where you are running to | 7 each | Beats its wings high over its head. A ring of dust marks each place for 14 t | Turn at every mark |
| Brood (**rare**) | 20/2/14 | - | - | Wraps itself in its wings | Two false moths fly out, and theirs bite for a third: strike them |

**Trick: look at it.** It always goes for the spot behind you. The moment a player within 24 has it in view (35 degrees, clear line), it freezes in the air: **open**, for as long as you look, up to **36 t** or until it has lost a third of its health. Then it answers, first with the cloud, the next time with the needle, then with a mirage, and so on; a rare one puts an answer of its own before each of these. Then it falls to dust and comes back after 50 t. Who looks away early is spared the needle.
With several players it goes for someone nobody is covering.
**Low health:** it leaves two false moths behind (1 HP). Their eye spots are shut. **Extras:** string, glow berries.
**The rare one** has flown into too many flames: black with soot, the hems of its wings and the two burnt tails of its lower wings still smoulder. What falls from it is embers, so its cloud burns for 2 s, and the images of its mirage hurt for a third.

### Bramblehorn
**A duel. It rides at you three times, and a raised shield catches its antlers.**

**Look:** a red deer stag in the rut, 1.2 x 2.0, dark as peat, with a shaggy neck, a scowl and pale old scars on its flanks. Antlers wider than its body is long, polished to bone at the points, with dry rags of velvet that fall as it loses health. Its antlers and hooves tear up the ground. Eyes that throw the light back `#D6F29A`. Its id is still `mending_stag`.
**Rare:** nearly black, with a bramble hedge torn out by its antlers. The strands hang down, trail behind it when it runs, blow forward when it roars and fly out in the whirl.
**Sound:** deep snorts, a bellow before the first tilt. The rare one roars.
**Lives in** forests. Attacks on sight.
**Health** 170. **Speed** 6.0. **Rest** 24 t, 44 t after the last tilt.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Tilt | 20/24/16 | Three passes through you at 0.7 b/t, four at low health. Each bends after you 2 degrees a tick, until it is 3 away | 13 | Lowers its antlers and scrapes the ground | Sidestep late, get behind a tree, or raise a shield |
| Antler toss | 16/4/18 | 3, 100 degrees | 12, throws you up. **Tears a raised shield aside** for 5 s | Head goes down into the grass | Step back |
| Vault and kick | 14/14/16 | Leaps over the place you are running to, kicks behind it | 14 | Sits back on its haunches | Run under it |
| Roar (rare) | 22/12/16 | 9, 100 degrees, not through trees | 7, pushes you off and slows you 2.5 s. The tilts follow at once | Head up and back, breath like smoke | Get beside it or behind a tree |
| Whirl | 18/8/18 | 3.6 all round | 11, throws you away. **The brambles of a rare one drag you in** and slow you 1.5 s, and its toss follows at once | Lays its antlers down and winds itself up to one side | Step back or raise a shield. Once caught, get behind it before the toss |
| Stamp (every 6 s) | 18/14/18 | A ground ring to 7 | 9 | Rears up | Jump the ring |
| Thorns (rare, every 15 s) | 16/44/14 | Gallops once round you, 5 blocks away. Thorns grow behind it and stand for 6 s | 9 | Shakes its hedge and sets off sideways | One blow cuts a gap |

After its tilts it comes close for two attacks, and then makes room again for the next run. At somebody 8 or more blocks away it tilts at once.

**Trick: lock antlers with it.** A raised shield stops the tilt and holds it fast: **open 60 t**. **Extras:** leather, flowers.

**The herd** is switched off in the base mod (`MendingStagModule.HINDS`) and kept for the add-on: three hinds heal it, it doesn't tilt while they are near, and a goat horn or a bell scatters them.

---

## 2b. The beasts of the Nether

### Leadtoad
**Heavy as an anvil on the ground, light as a ball in the air.**

**Look:** a broad toad as heavy as an anvil, 1.05 x 0.75, in grey lead plates, with heavy lids over its eyes. Colour `#7C7F92`. In the air the plates open and glow `#CDB8FF`: that is when it can be hurt. A blow counts in a box a tenth of a block larger all round.
**Sound:** croak `entity.frog.ambient` (0.5), about every 3 s and 40 blocks far until it has a target, because the Nether has no tracks. Landing `item.mace.smash_ground` (0.8).
**Lives in** basalt deltas, nether wastes, crimson forest.
**Health** 160. **Speed** 2.5, hopping, and 4.6 while its target is more than 7 away: faster than you walk, slower than you sprint. Fire, lava and falls don't hurt it, but it never walks into lava.

On the ground it takes **40 %** of the damage, and nothing pushes it.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Hop | 14/18/12 | 6, lands in radius 1.8 | 14 | Squats down | Step aside, or hit it in the air |
| High hop (from III, in the base mod at any level, every 10 s, needs 8 blocks of free height) | 22/44/24 | Up to 16 away, lands in radius 2.5 | 18 | It is gone, and a shadow runs just ahead of you. For the last 20 t the shadow stands still, and cracks fill a ring round it | Don't run into it, or shoot it down |
| Tongue | 14/6/14 | 7 in a line, at targets 3 to 7 away | 7, pulls you 4 blocks, and it attacks again after 6 t | Its throat swells | Sidestep, or raise a shield. Caught: get away from it at once |
| Heavy (every 12 s) | 24/40/16 | Drags in everyone in sight within 6, then stamps in radius 2.5 | 13 | Small stones roll towards it, and it swells with the air it draws in | Walk away |
| Quake | 26/22/16 | A ground ring to 9 blocks | 14 | Flips over backwards onto its back | Jump the ring, then hit it: until it rolls back over, 28 t after it lands, no lead covers its belly |
| Lash (rare) | 18/24/16 | Its tongue goes round once to its right, 6 long | 11, throws you 3 blocks | Its throat swells, the ball flies off its back, the tongue catches it, and it turns to its left | Jump over the tongue, or step back |

The high hop and the heavy only come after a small attack. At a target more than 7 away the high hop may come first.

**Trick: hit it while it hops.** Any hit bats it about 8 blocks away, where you look or your arrow flies, and it lands on its back: **open 80 t**. With lava or the void on the way it falls straight down instead. An enemy on its way takes 5.
**Low health:** three hops in a row. **Extras:** iron nuggets, magma cream.
**Rare:** black slag that never cooled down, with molten cracks, fists of slag, and a spiked ball of lead on its back, which it fights with. The cracks open wide when it strains. Wherever it lands, molten metal splashes: its hops and the heavy burn you for 3 s.

---

## 2c. The beasts of the snow

### Rimehare
**It lays ice round you and under you, hops off, and a second later all of it shatters.**

**Look:** a big, muscular mountain hare in its winter coat, crouched to jump, ears laid back, with amber eyes and black ear tips. Its ice does the work: boots and spurs of ice on its hind feet thump, kick and lay the track, and grow with every thump. The frozen crest on its back swells up, grows back when it is spent. Colour `#A9DDF0`. Blows and shots hit it in a box of 1 x 1.3.
**A rare one** is nearly black, with antlers of ice, which it gores with and rams into the ground. Its ice is deep blue.
**Sound:** it snarls, its paws drum, thump `block.brittle_ice.crack` (0.6), run `block.ice.ambient` (1.5).
**Lives in** snowy biomes, on frozen rivers and oceans, at night. In ice caves at any time.
**Health** 110. **Speed** 7.0 while it lays ice, 4.0 otherwise. It rests 28 t.

It runs round you and in under your feet, and leaves a track of ice plates. Then it hops off and thumps three times, and the ice shatters. You slide on the plates as on any ice, and standing on them freezes you slowly, like powder snow.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Track | track, then 22 t | Every plate | 14 | It curves round you, hops off and thumps three times | Get off the ice, or break a plate |
| Leap (after the ice shatters, if you got off it) | 16/9/14 | 8 in a line, 0.9 b/t | 12 | Ears up, a high thump, and turns to you | Step aside |
| Kick (up close) | 12/3/12 | 2 | 11, long throw | Turns its back and looks over its shoulder | Step away |
| Boxing (after a kick, up to 3.6 away; then it makes room) | 12/8/10 | 3 in a line | 9 | Stands up tall on its hind legs, forepaws raised, then drums with them | Step aside |
| Frenzy | 13/8/24 | Three leaps of 7, aimed anew each time | 11 each | Flat on the ground, head down, a snarl before each leap | Step aside three times. Stand in front of a wall: it runs its head into it, **open 50 t** |
| Thorns | 26/8/16 | Six straight rays of ice, 8 long, 1 round each plate | 13 | Strikes its head against the ground (a rare one rams its antlers in, and they are gone from its head), and the ice spreads from it like a star and lights up. They grow back at the end | Stand between two rays, or break the plates near you |
| Rare: kicks its ice | 16/26/16 | Three plates, 10 t apart, 14 at 0.7 b/t | 6 each | Turns its back, and a plate freezes behind its feet before each kick | Step aside, or hit the plate in the air |

It uses one of these three every 8 s at most.

**Trick: cut its track.** Any hit breaks a plate, also an arrow. If there is a gap in the ice when it shatters, the hare goes head over heels: **open 70 t**.
**Extras:** snowballs, rabbit hide.
Plates are small entities, gone after 10 s, never saved, and change no blocks.

---

## 2d. The beast of the water

### Riptail
**A river wolf. Water carries it, dry land doesn't: step aside from its roll, and it lies stranded.**

**Look:** an otter as heavy as a hound, 1.1 x 1.0, 3 long with its tail. Nearly black and always wet, high shoulders, a pale torn throat, a broad blunt muzzle, and a tail that ends in a saw. The teeth of the saw lie flat and dull; for the roll and the tail slap they spread and light up. Its hackles stand up before it bites. Fur `#2E231D`, saw `#2F9E9A` `#A6F2EA`, eyes amber. Its stone is under its left arm.
**A rare one** is nearly black, is blind in one eye, and has a snapped trident in its back. Before a frenzy the trident shakes loose, and it throws itself down and drives it back in: its Riptide carries the three rolls. In those three the trident whirls along, so they hit 0.4 blocks wider than its usual roll. (Measured with `HitRates`: 61 of 69 hit someone who only runs about, 0 of 22 someone who heeds the warning. With the usual roll just as wide, 6 of 13 hit even the latter, so that one stays narrow.)
**Sound:** a wet growl, teeth, and three taps on a stone.
**Lives in** oceans, rivers and on beaches where nothing freezes, from dusk until noon. It never sleeps.
**Health** 170. **Speed** 7.0 in the water, 4.2 on land, 5.3 when it hunts. It rests 22 t.

It swims round you, 4 to 8 blocks off, and after about every second attack it comes straight for you, on land too. After the others it goes back to the water first. It never dives and never pulls you under.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Skipping stone | 18/40/0 | 24, 0.9 b/t, aimed where you will be | 9, soaks | Rears up, whets the stone on its teeth three times, each higher | Turn round after the last tap, or raise a shield |
| Roll | 16/20/24 | 11, 0.7 b/t. Its aim is fixed 8 t before it rolls, then turns after you 3 degrees a tick | 15, soaks | Coils into a ring of spray | Step aside late |
| Bites (close) | 12/10/12 | 2.4, two of them, 7 t apart | 8 each | Head back and to one side, jaws wide open | Step back twice |
| Tail slap | 12/24/6 | 2.8 in front | 9, long throw, soaks | Lifts its tail | Step back |
| ...and its wave (from III) | the same | 12, 7 wide, 0.55 b/t | 9, throw, soaks | A line of spray rolls at you | Jump over it. In the water, dive under it |
| Frenzy | 18/55/24 | Three rolls of 8 blocks, aimed anew each time, 21 t apart | 7 each | Snarls, tail up, jaws wide open | Step aside three times |
| Maelstrom | 20/36/16 | Two rings of water to 9 blocks, 14 t apart, 0.42 b/t | 7 each | Tail over its back like a scorpion | Jump each of them |
| Rare: whirlpool (every 12 s) | 20/64/16 | Races round you, 3.6 away, and the water draws everyone within 6 to the middle | 6 every 16 t in the middle | Rings of foam round you | Sprint out |

**Trick: strand it.** A roll or a frenzy that hits nobody and ends on dry land leaves it lying there: **open 60 t**. In the water nothing happens.
**Its stone brings it ashore.** It skips up to 6 blocks past you and lies there in a ring of bubbles; the otter leaves it for 50 t. Touch it first and it hovers over your head: for up to 200 t the otter does nothing but roll at you, with only 8 t of rest, wherever you run, until it has hit you or reached you. A shield drops the stone 3 blocks in front of you, and stops a roll: open 30 t.
**Low health, and always if it is rare:** the stone turns round behind you and comes back along the same line. **Extras:** salmon, prismarine shards.
A stone lost in lava or the void is back after 60 t. It is part of the otter, no item, and never saved.

---

## 3. The curses
**Cursed night** (only with the add-on): once a player has beaten 3 beasts, a night can be cursed: 20 %, at most every 3rd, or 50 % and any night for a player whom a night hunter has cursed. It begins together with the night of the beasts. Then the horizon turns green-black, a bell rings three times and the action bar says "Something is following you". One curse of level III appears 24 to 40 blocks away and hunts that player, and nobody else, until sunrise. Sleeping through the night ends it, and so does the death of the curse or of the player. If the player logs out or leaves the Overworld, the curse is gone at once, and one comes again if they return in the same night.

### The death curse
**By a beast.** Whoever is killed by one loses a use of every rune they carry and suffers one of these: 15 % slower (Heavy Limbs), two hearts fewer (Thin Blood), or hungry twice as fast (Hollow Gut). A curse beast leaves its own, the others any that is free. Milk and death don't end it. Beating the same kind lifts it, for everyone within 32 blocks; for a curse beast's, any curse beast will do. One curse for each kind, three at most.

**By a Binder or the Keymaster.** Also a use of every rune, and one item that was worn or in the hotbar gets a curse of the game: Binding if it can be worn, otherwise Vanishing. It takes hold once the player has the item back, so Vanishing costs it only at the next death. Every such death curses one more item. Beating any Binder lifts it from all of them, even from what lay somewhere else.

For an operator: `/spellbeasts uncurse`. The code is in `curse/`.

### Clinger
**It is on your back. Use the world to get it off.**

**Look:** a wet hide coat with nobody in it, 0.9 x 1.7, flat when it creeps. Hood 9x9x8 with two pale dots inside, three hide panels 12x16x2, long arms 3x20x3 with thin fingers. Hide `#6E5F58` `#87766E`, lining `#8A4F52`, dots `#F4F0DC`.
**Sound:** `entity.spider.step` (0.6), `item.armor.equip_leather` (0.6).
**Health** 60. **Speed** 6.0, a little faster than you sprint, and climbs like a spider.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Drop (from above) | 16/15/20 | Straight down, onto the place you are running to | 5, clings | Dust falls just ahead of you, a creak | Stop or turn round |
| Leap (from up to 9 away) | 18/12/20 | 11 in a line, 0.9 b/t | 5, clings | Folds flat, arms spread | Sidestep, against the way you were running, or shield |
| Arm lash (within 2.5) | 12/4/14 | 3.5 | 10 | One arm swings back, then its empty sleeve runs out to more than twice its length | Step back |

**Trick: shake it off.** While it clings it does 5 every 30 t and you can't hit it. **Jump into a wall**, or get into water: it falls off, **open 60 t**. Before each squeeze the seams of the coat light up and it closes round your sides. Otherwise it lets go by itself after 200 t. Friends can hit it while it rides you. In first person you see only its arms around you.
**Low health:** it only leaps, every 50 t. **Extras:** leather, string.

### Omen Cat
**You can't see it. Read the ground.**

**Look:** a small black cat, 0.65 x 0.85, whose head is mostly two huge amber eyes and a grin of crooked square teeth. One ear is bent, and no two whiskers are alike.
**Sound:** only its steps, quiet. Pounce `entity.cat.hiss` (0.6).
**Health** 140. **Speed** 3.2 stalking.

Unseen, it is not drawn at all, but always leaves pawprints, rustles grass and drips in rain. It circles at 7 to 9 blocks, stops for 20 t, then pounces. If you run, it circles the place you are running to, and hurries there at 8.2 b/s, so the prints get ahead of you.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Rake (visible, close) | 12/8/12 | 2, two swipes, and creeps 2.5 forward | 9 | Ears flat, paw up, claws out | Step back |
| Hiss (visible, within 4.5) | 18/24/10 | 5, 50 degrees, turns after you by 2 degrees a tick | 4 every 10 t | Arches its back, black smoke in its throat | Walk round behind it. It vanishes in its own smoke |
| Own: pounce (unseen) | 16/9/40 | Leaps 8, 0.95 b/t | 14 | The prints stop. **Two amber eyes open**, a hiss | Sidestep, or turn round if you run. It stays visible for the 40 t, 80 t after a shield |

Its claws only come out to pounce and rake. Before it vanishes again its tail smokes more and more for 16 t: the last chance to hit it.

**Trick: strike first.** Hit it while it is unseen: **open 60 t**, and visible. Swing where the prints lead. A snowball or splash bottle that hits it counts too.
**Low health:** Darkness for 60 t and three pounces, each with its eyes and hiss. Then it stands panting: open 60 t. **Extras:** string, phantom membrane.

### Glutton Hound
**It eats your food to heal. Serve it something rotten.**

**Look:** a barrel-shaped hound, 1.2 x 1.2, 1.7 long, mostly mouth. Body 17x14x20, head 12x10x10, jaw 12x4x11 hinged far back, tongue 4x1x10, legs 5x6x5, a collar with a broken chain. Hide `#7A3B38` `#96504A`, belly `#D9A79A`, mouth `#C4574E`, sick tint `#8FA85A`.
**Sound:** belly `entity.ravager.ambient` (0.6, quiet), bite `entity.fox.bite` (0.5).
**Health** 150. **Speed** 3.6, after food 5.0, and 5.6 while you are more than 7 away.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Gulp (within 3.5) | 16/5/16 | 2.4, and lunges 2.5. The jaws shut at 18 | 10, and eats one food from your hotbar | Jaw drops open, its throat lights up | Step back, or shield |
| Own: belly flop | 20/9/26, lands at 26 | Hops 5 towards the place you are running to, radius 2.5 | 14 | Squats and looks up. The aim is fixed 12 t before it lands | Turn round, or stay close: it hops over you |
| Inhale (every 12 s) | 20/40/20 | Cone of 7, pulls you and dropped items in, turns after you by 1.5 degrees a tick | 11 at the mouth | Plants its feet, chest swells | Run round behind it, or behind a block |
| Whirl (every 5 s, only at who stands within 3.2 behind it) | 14/8/22 | 2.4 all round, once and a half, with its broken chain | 9 | Turns its head away and the chain rattles out to full length | Don't stay behind it: hit and back off |

Each meal is one piece and heals it 6 %. Food lying within 10 blocks comes before you, but between two meals it fights for 3 s. It never takes golden or named food, and eats nothing off the ground while it has nobody to fight, so what a dead player lost stays there.

**Trick: spoiled food.** Rotten flesh, spider eyes, poisonous potatoes, pufferfish or raw chicken make it sick, whether you throw it, it inhales it, or it bites it from your hotbar: **open 100 t**. For 200 t afterwards it won't pick spoiled food off the ground.
**Low health:** it goes for any food first and ignores you for a moment. **Extras:** bones.

## The curse beasts of the Rune Wilds
Only curse beasts roam the Rune Wilds: the Omen Cat and the Glutton Hound from above, and the seven below, which live nowhere else. The Clinger comes on cursed nights only.

| Where | Who |
|---|---|
| Black Spires | Grudge Goat, Omen Cat, Bone Vulture |
| Red Forest | Glutton Hound, Pale Adder, Grudge Goat |
| White Grove | Omen Cat, Glutton Hound, Grudge Goat |
| Golden Plains | Bone Vulture, Pale Adder, Glutton Hound |
| Black Lakes | only Lure Anglers, deep in the oil |
| The caves under all of them | Coffin Leech, Grave Rat, Horn Snail |

To move one: its lands are in `tags/worldgen/biome/spawns/<id>.json`, and `inBookwildCaves()` in its module puts it in the caves.

**Every blow adds one minute** of the beast's own curse to you, and the icon shows how much is left. The Clinger does this too. Milk and dying to something else don't stop the clock. The setting is `curseMinutesPerBlow`. **Dying to one** costs the same as dying to any other beast: a use of every rune, and its curse stays until you beat any curse beast. A win ends the minutes of all of them as well.

| Beast | Curse | What it does |
|---|---|---|
| Grudge Goat | Numb Hands | You hit and mine 20 % slower |
| Pale Adder | Open Wounds | Everything heals you half as much |
| Bone Vulture | Brittle Bones | Falls hurt you twice as much |
| Glutton Hound | Hollow Gut | You get hungry twice as fast |
| Omen Cat | Ill Luck | A quarter of what you mine or kill drops nothing. What somebody owned is never lost: neither what is in a chest, nor what a mob wore |
| Coffin Leech | Thin Blood | You have two hearts fewer |
| Horn Snail, Clinger | Heavy Limbs | You move 15 % slower |
| Grave Rat | Rat Stink | Monsters notice you from twice as far |
| Lure Angler | Short Breath | Air runs out twice as fast |

**Every curse beast fights with three kinds of attack:** plain hits with a part of its body, one of the eight basic attacks, and one attack of its own that no other beast has. At level III a plain hit does 6 to 10, a basic attack 9 to 12 in all, and its own 10 to 14. The basic ones are the cat's hiss (breath), the hound's inhale (haul), the goat's rear (shock ring), the adder's spit (fan), the vulture's bones (rain), the leech's burst (burst), the rat's gnaw (three in a row), the snail's whirl (spin) and the angler's rush (three in a row). The hound keeps its chain as well.

The seven below stay out of the cursed nights, and nobody can catch them, because all they have to give is a curse.

### Grudge Goat
**It rises to scare you. Scare it first.**

**Look:** an old billy, 1.1 x 1.7, with a skirt of long hair and ribbed horns that sweep back over its neck. Coal black with bone horns, or ash white with black horns. Two gold eyes bulge out of the sides of its head and a third out of its forehead, each with a lying black bar.
**Health** 150. **Speed** 3.5. **Curse: Numb Hands**, 20 % slower to hit and to mine.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Ram (2.5 to 11 away) | 18/12/24 | 8.4 in a line, 0.7 b/t | 10, throws you | Head down, a hoof paws the ground twice | Sidestep |
| Kick (at who stands behind it) | 12/3/14 | 2.2 behind it | 9 | Looks back over its shoulder | Don't stay behind it |
| Rear (within 5) | 20/12/12 | A shock ring to 6 blocks | 10 | Bleats and rises on its hind legs | Jump the ring, or run at it |
| Own: juggle (within 3.8, every 8 s) | 18/34/20 | 2.2 in front of its horns | 6.5, twice | Lowers its horns to the ground and scrapes. The first butt throws you 4.5 up, and it runs to where you come down | Step back. In the air, steer aside |

**Trick: run at it.** Sprint straight at it while it stands on its hind legs, from 4.5 blocks or nearer: it goes stiff and falls over, **open 80 t**. Walking isn't enough. **Extras:** leather.

### Pale Adder
**It reaches farther than you think, and then it lies there.**

**Look:** a fat viper with a head far too big for it. Bone white with a red zigzag, or black with a gold one.
**Health** 130. **Speed** 3.3. **Curse: Open Wounds**, everything heals you half as much.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Strike | 16/5/30 | 2.8, 50 degrees | 10 | Its neck draws back into a tight S, mouth open | Sidestep, then jump on its head |
| Dart (4.5 to 11 away) | 18/14/22 | 10.5 in a line, 0.75 b/t | 9 | Presses itself flat, coils gathered | Sidestep |
| Spit (2.8 to 10 away, every 5 s) | 16/4/18 | Five drops in a fan, 20 degrees apart, 0.8 b/t | 9 | Rises high and swells its throat | Stand between two drops |
| Own: fangs (3.5 to 8 away, every 7 s) | 20/18/30 | Two straight fangs come up 1.1 to the side and in front of you and stab at your stomach, 14 t after the blow. 0.65 round that place, and along each fang | 13 | Rises high with its teeth bared and rams them into the ground. Two lines of dust run to the left and right in front of you, and the points look out | Step aside or back. Then jump on its head: its teeth stick until 36 t after the blow |

**Trick: jump on its head.** After a strike that hit nobody its head lies flat on the ground for 30 t. While its teeth stick in the ground it can't lift it either. Land on it: **open 80 t**. **Extras:** spider eyes.

### Bone Vulture
**It wants its bone back.**

**Look:** a bearded vulture, 1.2 x 1.4, hunched, with a red ring round its eye. Rust red breast and white head, or black with a gold breast.
**Health** 150. It circles 5 above you and 6 away, at 5.6 b/s. **Curse: Brittle Bones**, falls hurt you twice as much.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Peck (on the ground) | 12/3/12 | 1.8 | 9 | Stretches up, wings half open | Step back |
| Swoop | 20/12/30 | A straight line, 1 b/t | 7, throws you 5 up | Hangs in the air with its claws open | Sidestep. It sits on the ground afterwards |
| Bones (every 6 s) | 20/45/20 | Five small bones, 1.3 round each place | 10 | A ring marks each place 18 t before. They fall where you are running to or just beside that | Stay out of the rings |
| Own: drop (every 6 s, with 4 blocks of air above you) | 24/2/22 | 1.7 round the place where the bone lands, about 9 t later | 13 | Climbs above you with a great bone. A ring marks the place | Walk out of the ring |

**Trick: take the bone.** The great one lies there for 160 t. Walk over it, and the vulture comes straight down for it: **open 90 t**.
**Low health:** it can't get higher than a sword reaches. **Extras:** bones.

### Coffin Leech
**It wants your back. Give it a wall.**

**Look:** a fat leech as long as a dog, 0.9 x 0.6, that is all mouth in front: thick lips round a ring of teeth, and darker teeth further in.
**Health** 120. **Speed** 2.8. **Curse: Thin Blood**.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Slam (within 2.4) | 18/4/24 | 2.4, 60 degrees | 10 | Rears up | Step back |
| Burst (within 7, every 5 s) | 24/4/20 | Ten drops of blood all round, 0.5 b/t, to 9 blocks | 10 | Its back end swells up fat and red | Stand between two drops, the farther away the wider the gap |
| Own: latch (2 to 7 away) | 16/8/20 | 0.85 b/t | 4, holds on | Bunches up, mouth wide open | Sidestep, or shield |
| Drink (on your back) | 20/120 | | 2 every 20 t, and heals it 5 % each time | It swells | See below |

**Trick: crush it.** Jump against a wall while it drinks, or burn: it falls off, **open 80 t**. Otherwise it lets go when it is full. **Extras:** slime balls.

### Grave Rat
**It can't turn once it runs.**

**Look:** a mangy brown rat, 0.8 x 0.8, with long front teeth and three tails that have grown into one knot.
**Health** 110. **Speed** 4.2. **Curse: Rat Stink**.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Nip | 12/4/12 | 1.8, and comes 1.2 forward | 8 | Head back | Step back |
| Gnaw (3 to 10 away) | 16/57/22 | Three runs of 7.7, 0.7 b/t, 12 t to turn between them. It stops at the first one that hits | 10 | Crouches with its mouth open and squeals | Sidestep each run, best in front of a wall |
| Own: knot (more often if you crowd it or stand behind it) | 18/18/20 | 3.6 behind it: three lanes 42 degrees apart, and 14 t later the space between them | 13 | Turns its back and lifts its three tails apart | Stand between two tails, then get out before they snap together. Or step back |

**Trick: its own teeth.** If a run ends at a wall it bites into it and is stuck: **open 80 t**. **Extras:** rotten flesh.

### Horn Snail
**Wait until it looks out.**

**Look:** a snail, 1 x 1.1, whose shell is a ram's horn that ends in a long point, with white eyes on stalks.
**Health** 170. **Speed** 2.0. **Curse: Heavy Limbs**.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Bite | 12/4/14 | 1.7 | 8 | Stretches up | Step back |
| Gore | 20/5/26 | 2.6, 45 degrees, and comes 1.75 forward | 10, throws you | Tips the horn back, it creaks | Sidestep |
| Whirl (within 9, every 8 s) | 18/40/30 | 1.6 all round, 0.24 b/t, turns after you | 6 each time round, throws you | Pulls itself into its shell | Walk away. Nothing hurts it now |
| Own: slide (3 to 11 away, every 6 s) | 28/14/26 | 11.9 along its track, 0.85 b/t | 13 | Spits a track of slime past you, which sticks to your feet, and tips its horn forward | Get off the track |

**Trick: hit its eyes.** For 24 t after the whirl it is dizzy. Hit it then: **open 90 t**. **Extras:** bone meal.

### Lure Angler
**The lake looks empty.**

**Look:** a round black anglerfish, 0.9 x 1, all teeth, with blind white eyes. The eye it sees with hangs from its rod, with a soft glow round it.
**Health** 38. It swims at 4 b/s and never leaves the oil. **Curse: Short Breath**.

**A surprise.** They drift deep down like fish, where nobody can see them from above, and make no sound. Whoever stands on the shore is left alone. As soon as somebody is in the oil the whole group comes and circles them, and you only see them once they are right in front of you.

They come in groups of 3 to 6. A small lake has one group, a middle one two and a large one three (from about 2000 and 5000 blocks of open oil), and no more come while one is near. At most two attack you at once.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Bite | 12/4/16 | 1.7 | 6 | Its jaw drops open | Swim back |
| Rush (3 to 8 away) | 18/52/20 | Three rushes of 7.2, 0.6 b/t, 8 t to turn between them | 4 each | Draws back, fins spread | Swim aside, or get out |
| Own: stare (within 4, every 10 s) | 20/30/16 | 1.7, once the light has pulled you in | 10 | The eye on the rod opens and glitters. It pulls whoever looks at it | Look away |

**Trick: put the eye out.** Hit or shoot it while it stares: **open 70 t**. **Extras:** glow ink.

---

## 4. The Binders

People in iron masks who want every beast in a book. Player-sized, long coat, chain belt, a flat mask with one slit. Coat `#2E2A33` `#433D4A`, trim `#8A2F2F`, mask `#6C7074` `#9BA1A5`, slit glow `#F2D27A`. One model, three sets of gear. **Sound:** `entity.vindicator.ambient` (0.6), `block.chain.step`.
They fight wild beasts too. They come from camps and the Rune Wilds, always level III.

**Camp:** two tents, a campfire, a barrel, a 3x3x3 cage with a beast in it, and a Catcher and a Guard, with a Scribe from level II. Open the cage and the beast goes for the Binders first. Camps are part of new terrain only, on dry and nearly level ground, and keep away from villages and ravines.
Whoever shoots at them from far away has them coming. In Peaceful they stay where they are and fight nobody, and the beast stays in its cage, even with the door open.

### Catcher (`binder_catcher`)
**He steals your power. Don't let him touch you three times.** Hood up, an open book on a chain in his hand, more on his belt.
**Health** 45. **Speed** 5.0, darting in and out.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Book slap (from up to 3.5 away) | 14/4/16 | 2.5, and comes 2.5 along with it | 4, and one chain | Book swings back, open | Back off at once, or block: no chain |
| Chain throw (6 to 12 away) | 20/10/20 | 16 in a line, 1.8 b/t, up to pillars too | 2.5, pulls you 5 | Chain whirls overhead | Sidestep, against the way you were running |

**Trick: three chains.** The links show over your hotbar. Each hit you land takes one off, and they fall off after 10 s. At the third he pulls the strongest beast out of the item in your hand and runs. **Kill him and it comes back to you as a beast book.** It also comes back if he gets left behind, goes through a portal, or the server stops. No beast in your hand: Weakness for 10 s instead.

### Guard (`binder_warden`)
**A closed door with a mace. Get round it.** ("Binder Guard" in the game text, so nobody thinks of the Warden.) Broad, with a tall shield made from a book cover.
**Health** 66. **Speed** 3.0.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Shield shove (from up to 3.5 away) | 14/4/12 | 2.5, and pushes 2 forward | 4, long throw | Shield pulls in | Step back |
| Leaping smash (every 6 s) | 22/10/34 | Leaps up to 8 to the place you are running to, radius 2.5 | 10.5 | Bends his knees, shield drops. 16 t before he lands, dust jumps up where he will | Turn round and go under him, then hit: **open for the 34 t** |

The raised shield stops everything from the front. **Trick:** a fully charged axe hit shuts it for 100 t, or get behind him: he turns slowly, except to aim a smash.

### Scribe (`binder_scribe`)
**Knock his ink back at him.** Bent over a small writing desk on his chest, with a long white quill.
**Health** 36. **Speed** 3.9. Stays 10 to 16 away.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Ink shot (every 60 t) | 18/8/14 | 0.6 b/t, 24 far. If you run, two drops: one to where you are, one to where you are running | 4, Blindness 2 s | Dips the quill | Get between the two or turn, or **hit it back** like a ghast's fireball: he is **open 80 t** |
| Blot (every 8.5 s) | 30/20/14 | Puddle, radius 2.5, lies 94 t while he moves on | 1.5 every 20 t, slows | He lifts his inkwell. For 20 t a dark stain spreads where you are running to, or under you if you stand | Turn round, or walk off it |
| Burn (every 7 s, within 3.2) | 17/5/18 | 2.2, a wide swing | 5, and you burn for 3 s | Pulls a roll of paper off his back and lights it at his candle | Step back, or hit him first and go |

---

## 5. Shapeshifters and The Founder

The spell bosses, which both mods have, are in the table near the top. The Keymaster and his hold are in the base mod, see `docs/base-mod/PLAN.md`.

### Shapeshifters (`shapeshifter`)

One waits in the middle of every open arena of the Rune Wilds. The groups of lands, their pieces and their islands are in
`Lands.java`, the numbers at the top of `Shapeshifter.java`.

* Wakes when a player comes within 20 blocks on the arena floor. Its lands are those of the place that the arena stands in.
* Turns into real beasts of its lands, one after another: 20% more health, 60% more damage, rare from the third on.
* A beaten shape costs it a fifth of its health and leaves it helpless for five seconds: hit it then, and the fight is over sooner. Its shapes have no tricks either, and stagger like every boss.
* Leaves the piece of its lands for the altar and nothing else. Five seconds after the last player died or left, it waits again, unhurt.

### The Founder (`founder`)

The boss of the bosses, in the middle of the colosseum (`Founder.java`, and `FounderFight.java` for the colosseum around it). It is a shapeshifter
and no archivist: the same white robe with red runes, about two players tall, but in pain and hardly holding together. Its right side crumbles
away without end and that arm is gone. Its own model is `art/models/extended/founder.model`. The shapeshifters wear their robe in the colour
of their lands, and their aura is of red runes and stays round their shapes too.

White is for those who become a beast, black and red for those who only take its power.

* Wakes when a player steps over the inner ring. Its bosses hit 2.6 times as hard as wild ones and it itself 1.7 times, because it is made for the best gear there is.
* Turns into the six spell bosses by turns (moth): it is one for about 15 seconds, then itself for a move or two, and then another one. Each boss
  has a bar of its own and comes back with the health that it had left. One with less than a tenth left fights to the end. The island of its
  lands follows that health, so it breaks open in the last tenth and blows up at the end.
* Before each boss it stands there for 2.5 seconds and can't be hurt. The rune on its robe runs through those of the
  lands and stops at that of the boss. Then it flies to pieces. Afterwards it comes back out of them where the boss stood, and goes on crumbling.
* As long as one boss is left it takes only a tenth of all damage and can't die, and its bar is white. Once all six are beaten, its bar turns
  red, every blow counts in full, and it only fights as itself.
* Its own moves, with the one arm that it has left: a fan of cuts, a sweep all round it with a wave behind it, stones that
  it pulls out of the sky, and a slam with two rings of waves.
  Whoever keeps more than ten blocks away finds it right in front of them.
* Everybody in the colosseum gets the last level and runesilver's max potential the first time. The way back opens.
* To fight it again, go out and come in once more. It sits there again, the islands are back, and there is no second reward.

## 6. Game tests

1. No wind-up under 12 t, read from the attack data.
2. Each trick opens its beast for the listed time, and only under the listed condition. Nothing opens a boss: it staggers once it has lost a fifth of its health in a short time, and not if that took longer.
3. Emberwolf: a cold-killed leader passes on the power. A hot-killed one sends the rest running.
4. Goldwing: the stolen item is on the ground after `/kill` and after the chunk was unloaded.
5. Quarrymole: no block has changed after a fight.
6. Catcher: the beast comes back after death, `/kill`, a dropped weapon and a restart.
7. Clinger comes off at a wall, in water, and after 200 t.
8. Every boss resets when all players are dead, and stops at each phase line.
9. Every sound in our `sounds.json` exists.
10. Each beast, curse and Binder fights a player who circles it, runs away or strafes without watching. Its attacks hit that player now and then, and hardly ever one who heeds the warnings with a delay of 7 t. The log has the numbers.

## 7. The beasts of the expansion

### Mockmonkey
**Three mandrills copy everything you do, and come down for you. Use that.**

**Look:** a gaunt mandrill, 0.9 x 1.0, with huge maned shoulders, a dog's muzzle, long arms with claws and a whip of a tail. The mane stands on end before every attack, and glows when it copies you.
**Sound:** hoarse barks, a rising growl before each attack, a scream when you didn't fool it.
**Lives in** jungle lairs, day and night. Always three, on leaves or logs 3 to 7 above you if there are any. Whoever has the only perch hops on the spot, and without trees they hop on any block.
**Health** 44 each. **Speed** 5.5.

Shortly after you, each one sneaks when you sneak and jumps when you jump. They hop from perch to perch, one at a time, every 40 t.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Stone | 14/30/12 | 20, in an arc, to where you are running | 8 | Arm goes back | Turn or stop when it is in the air |
| Three at once (every 10 s, from level III) | 20/30/20 | 20, on you and 1.8 to both sides | 8 | All rear up with a stone in each hand | Go forwards or back |
| Pounce (one of them every 4.5 s) | 14/10/20 | 3 to 11, to where you are running | 12, throws you | Draws itself together, teeth bare, and bites as it lands | Step aside, or raise a shield: that throws it on its back, open 40 t |
| Swing (instead of two pounces in three, under leaves or a roof) | 14/20/18 | 12, through where you are running and up on the other side | 11, throws you far along | Tears a liana loose and leans back into it | Turn off to the side. Or stand your ground and **hit it as it comes**: it loses its hold, open 50 t. A shield does it too, 40 t |
| Rake (on the ground) | 12/3/12 | 2.4, 110 degrees | 9 | One arm goes out wide | Step back |
| Drop (you stand under it) | 14/10/24 | Straight down | 13 | Hangs by its tail, looks down | Step away, then hit it |
| Barrage (**rare**, with three arrows or more in its back) | 20/30/16 | 20, three in a row, each to where you are running by then | 7 each | Reaches over its shoulder and tears an arrow out of its own back for each throw | Turn with each one. Count the arrows that are left |
| Slam (**rare**) | 20/12/24 | Like the pounce, and 3.5 all round where it lands | 14, throws you up | Both fists over its head | Get well away |
| Frenzy (on the ground) | 14/24/16 | 2.6, three blows with a step after each | 8 each | One arm out wide, screaming teeth | Walk round it or back off |

In the trees it swings from one to the next on a liana as well. After a pounce or a swing it fights on the ground for 5 s, then climbs again. That is the time to hit it.

Each of them catches one arrow in its life, the first that comes while it has its hands free: not in an attack, a hop or while it is open. It throws it back for at most 20 damage. It stays the one you shot, so you can pick it up.

**Trick: jump at the right moment.** One that has just landed has to catch itself for 24 t. Jump then and it jumps too, misses the branch and falls to the ground, or into the water: **open 70 t**. Jump at any other time and it lands again, beats the ground and screams. Only your first jump in 30 t counts, so holding the key does nothing.
**The win is in the last one standing.** The others leave nothing but cocoa and melon.
**Low health:** the last one throws all three stones itself and hops more often. **Extras:** cocoa beans, melon slices.
**A rare troop** is rare altogether: nearly black, with four old arrows in their backs, which they throw. Another works its way out of the fur every 6 s, and each one that you hit them with stays in there too.

### Gravemare
**It rides at where you will be. When it rests, get on.**

**Look:** a starved black horse, 1.3 x 1.7, 2 long, with a bare skull for a nose. It carries its head low like an old nag until it runs. Mane, tail and fetlocks are soul fire `#52D6D0`, low at rest. **They flare up for every attack**, white at the root, and the fire shows between its ribs and in its nostrils; most of all where the attack comes from, like the front hooves for the stamp and the hind ones for the kick. After the stamp they burn down to almost nothing: then it is tired. It is undead.
**Rare:** it is burning up from inside. The fire always shows between its ribs, stands along its croup and is higher behind the hooves, and it feeds its ghosts and its threefold stamp. It still wears a saddle, with empty stirrups that swing: a hint at the trick.
**Sound:** the skeleton horse, lower (0.7). Before a pass a hoof tears at the ground twice. When it rears, it neighs.
**Lives in** plains, savanna, dark forest and swamp, where horses once lived. Night.
**Health** 130. **Speed** 7: faster than a sprint. It circles you at 7 blocks, and in front of a runner it cuts in.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Pass (at 5 to 16 blocks, at a runner from 2) | 20/28/16 | 16 at 0.6 b/t, straight through you | 15, throws you along | Head down, fire pulled back, two scrapes | Turn off to the side when the second scrape is over, or raise a shield |
| Rear (within 4.5) | 26/10/30 | A ring of soul fire that runs out to 9 at 0.85 b/t | 12 | Neighs, up on its hind legs | **Jump** as the hooves come down |
| Hind kick (you stand or creep behind it, or are still beside it when it has rested after the stamp) | 12/3/12 | 2 | 12, long throw | Whirls round, ears flat, looks over its shoulder, hind fetlocks flare | Step away. Get on it or get away before its head comes up |
| Buck (you sit on it) | 18/5/17 | Its rider | 9, throws you off | Its head turns to one side and stays there | Hold the key to that side |
| Threefold stamp (rare) | 26/44/30 | Three rings to 9, 16 t apart | 7 each | Rears and stays up longer | Jump three times. Then get on |
| Grave fire (every 12 s) | 20/50/14 | Four fires, 1.6 wide, where you are running to, one every 10 t | 10 each, throws you up | Screams with its mane straight up and beats the ground. Fire runs from the hoof to a ring of small flames, 14 t before each fire | Turn round when a ring appears |
| Ghost horses (rare, every 13 s) | 20/28/16 | The pass, and two likenesses of it from both sides to where you will be | 8 each | As for the pass, and two pale horses beside you | Out of all three lines |

**A pass aims ahead:** at the place where you are when it gets there, if you run on like that. If it misses it wheels round and comes a second time, 24 t later. So who only runs is ridden down, and who turns at the right moment isn't.

**Soul fire burns:** its rings and fires set you alight for 3 s.

**Trick: ride it.** For the 30 t after the stamp its head hangs: use it to get on. It bucks, left or right as it likes. Lean to the side its head turns to, by holding left or right when the back humps up. Stay on for **three** in a row and it kneels: **open 90 t**, and you stand beside it. Lean wrong, or not at all, and it throws you.
**Low health:** three passes in a row. **Extras:** bones, leather.

### Rattlequill
**Quills that move hurt. Quills that stand are yours.**

**Look:** a crested porcupine, 1.1 x 1.1, wider than high. Nearly black coat, a pale mane, and four rows of quills in ivory and dark rings. The tips glow like cactus flowers `#E86A8C`. A row that it has shot is gone from its back, so you see how many are left.
**Sound:** grumbles through its nose. Its quills rattle like dry reeds before it shoots, and it wails when it calls them back.
**Lives in** savanna, savanna plateau, wooded badlands, sparse and bamboo jungle. Night. Leaves you alone until you come within 12 blocks.
**Health** 95. **Speed** 3.4.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Volley (first two rows) | 22/11/14 | 12, a fan of 5 quills, 20 degrees apart, and 10 t later 4 into the gaps | 4.5 | Turns its back, quills up, rattles | Turn round when it has aimed, or stand in a gap and step into the next one |
| Rain (last two rows, from level III; below that a second volley) | 20/32/14 | A row of 7 across your way, 20 t in the air, and 10 t later 3 on top of you | 5.5 | Makes itself round, every quill on end. Pink dust where they come down | Stop in front of the row, then go on |
| Rush (within 4, hardly ever twice in a row) | 14/10/14 | 6 at 0.6 b/t, backwards | 6.5, throws you | Turns its back and ducks, quills flat towards you, stamps twice | Step aside |
| Recall (no row left) | 28/24/16 | From every quill in a straight line to the beast | 5, once | It is bald, throws its head back, shakes itself and wails. The quills tremble, and sparks run along their ways | Pull them out, or stand where no line goes through |
| Burst (only a rare one) | 22/14/14 | 12, a ring of 8 quills, and 10 t later 8 into the gaps | 12 | Stands up tall with every quill spread, and shakes | Stand in a gap and step into the next one |
| Lances (only a rare one) | 20/32/14 | 14 at 0.45 b/t, backwards, turns 1.5 degrees a tick | 15, throws you | Turns its back, stamps its hind feet, then drops its seven long quills level towards you | Step aside late. If it misses, it shoots almost at once |

The long quills of a rare one also fly with the others and stand in the ground like them.

**It aims ahead**, at where you will be when the quills arrive, and the rain falls across the way you are running. A blow by hand from behind pricks you for 2 as long as it has quills.

**Trick: take its quills.** They stay in the ground like arrows. Walk over them to pull them out, also while they tremble. If players have pulled out at least as many as are left when it calls, nothing comes: it sits there bald, **open 80 t**, and then grows new ones.
**Low health:** the rain follows the volley at once. **Extras:** arrows, cactus flowers.

### Kitefox
**It rides the wind it makes. Ride it too, and strike from above.**

**Look:** a starved fox the size of a wolf, rust red with black legs, a pale snarling muzzle, slit green eyes, spines along its back and torn skins between its legs (hitbox 1 x 1). While it glides, the veins in the skins glow `#B4E07A`.
**A rare one** is black, with long tusks and blades of bone along its back.
**Sound:** it screams like a fox at night. Before a gust the air is drawn in, before a dive it whistles, higher and higher.
**Lives in** windswept hills, forest and savanna, savanna plateaus, stony peaks. Night.
**Health** 105. **Speed** 4.2 on foot, 6.6 in the air. It rests 28 t.

On foot it is an ordinary fox. In a fight it takes off and circles you, 6.5 away and 3 up. No fall hurts it.

| Attack | Timing | Reach | Damage | You see | You do |
|---|---|---|---|---|---|
| Gust (every second attack) | 16/24/12 | A fan of 50 degrees and 14 long, 0.58 a tick, to where you are running | 7, throws you 2.5 up | It hangs low in the air, and dust runs towards it | Jump into the front, or leave the fan |
| Dive | 20/14/26 | 2 round the place where you will be | 15 | Rises and folds. A ring of wind marks the place 17 t before it lands | Turn or stop, then hit it on the ground |
| Whirl (every 10 s, from level III) | 24/30/16 | 1.6, after you at 0.45 a tick | 11, throws you 2.5 up | Spins faster and faster just above the ground | It turns only 4 degrees a tick: go round it close by, or aside late |
| Updraft (every 13 s) | 26/8/16 | Three columns 1.2 round, 4.5 apart, one where you will be. They stand for 90 t | 4, throws you 10 up, and the fall does 7 more that armour doesn't hold off | Pumps its skins three times. Rings of wind show the places for 14 t | Leave the ring and keep out of the columns. Whoever steps into one is thrown up as well. One that has thrown somebody dies down in 20 t, so nobody is thrown twice by it |
| Rare: razor wind | 22/34/14 | Three blades of wind, 14 long, 1.2 wide, 24 degrees apart. After 20 t all three come back through where you are then | 11 each way | Low in the air, skins pulled up and back, a rising hiss. Small clouds show both ways | Step between two blades, then look behind you and step aside again |

Every round begins with a gust, so the trick always comes round.

After a gust or an updraft that threw somebody it dives at once, 8 t later instead of 28.

**Trick: jump into its gust.** Whoever is off the ground when the front passes isn't hurt but carried, 3.5 up and over the fox. With nothing but a drop under the fox, only up. A blow by anyone whose feet are higher than its middle knocks it down: **open 70 t**. A ledge or your own wind charge gets you there as well, and a column of its updraft, if you can bear the fall.
**Low health:** it dives twice in a row. **Extras:** wind charges, phantom membrane.
