# Spellbeasts: fights

Companion to `SPEC.md` and `POWERS.md`. One sheet per creature. Build from the sheet; if it isn't written here, use the shared rules in section 1.

## 1. Shared rules

### Reading an attack row
- **Timing** is `wind-up / active / recovery` in ticks (20 t = 1 s). No wind-up is under 12 t.
- **Lock** is the tick of the wind-up at which the aim stops following the player. After it, stepping aside always works.
- **Damage codes** such as D5 are looked up by level:

| Code | I | II | III | IV | V | VI | VII |
|---|---|---|---|---|---|---|---|
| D1 | 1 | 1 | 1.5 | 1.5 | 1.5 | 2 | 2 |
| D2 | 2 | 2.5 | 2.5 | 3 | 3.5 | 4 | 4.5 |
| D3 | 3 | 3.5 | 4 | 4.5 | 5 | 6 | 7 |
| D4 | 4 | 4.5 | 5 | 6 | 7 | 8 | 9 |
| D5 | 5 | 6 | 6.5 | 7.5 | 8.5 | 10 | 11 |
| D6 | 6 | 7 | 8 | 9 | 10 | 11.5 | 13.5 |
| D7 | 7 | 8 | 9 | 10.5 | 12 | 13.5 | 16 |
| D8 | 8 | 9 | 10.5 | 12 | 13.5 | 15.5 | 18 |

Values are HP on Normal, before armour. The damage types use vanilla's `when_caused_by_living_non_player` scaling for Easy and Hard.

### Levels
| | I | II | III | IV | V | VI | VII |
|---|---|---|---|---|---|---|---|
| Size (scale attribute; sheets give level III) | 0.90 | 0.95 | 1.00 | 1.06 | 1.12 | 1.20 | 1.30 |
| Speed multiplier | 1.00 | 1.02 | 1.04 | 1.06 | 1.08 | 1.10 | 1.12 |
| Wait between attacks, multiplier | 1.20 | 1.10 | 1.00 | 0.95 | 0.90 | 0.85 | 0.80 |

- Wind-ups never get shorter with level. A player learns a beast once.
- **Level of a wild beast:** `1 + min(3, distance from spawn / 1200) + 1.5 x clamped local difficulty (0 to 1) + random(-0.5 to 0.5)`, rounded, from I to V.
- **Bookwild:** 3 + random 0 to 2. Elders' kin, in fortresses and as 5 % of Bookwild spawns: VI or VII.

### Speed
Sheets give speeds in blocks a second. For a walking mob the attribute is `sqrt(speed / 43.2)`: 2.3 b/s is 0.23 (a zombie), 3.9 is 0.30, 5.0 is 0.34, 5.6 is 0.36. A player walks at 4.3 and sprints at 5.6. Lunges and charges set velocity directly, in blocks per tick (b/t).

### States every beast has
- `isVulnerable()`: the trick has worked. Damage taken is multiplied as the sheet says (usually x2). Show 1 `crit` over its head every 5 t and play `entity.ravager.stunned` (pitch by size), so players learn one signal for "now!".
- **After a stun** the same trick can't stun again for 60 t, unless the sheet says otherwise.
- **Weak:** at 25 % health or less it limps (walk animation at 0.8), drips `white_ash` and scraps of paper particle. That tells the player a chained book will work now.
- **Knockback resistance** 0.6 for beasts wider than 1.3 blocks, else 0.2.

### Spawning: the hunt director
There is no natural spawn cap to fight with. On each player's own timer:
1. At nightfall and every 3 minutes of night, roll 35 %. Skip if the player has an active beast within 128 blocks, is within 24 blocks of a bed or beacon they used, or is in creative or spectator.
2. Pick a spot 40 to 80 blocks away in already loaded, ticking chunks. Try 12 random columns, then give up until the next roll. Never load a chunk.
3. Choose among beasts whose biome, height and conditions fit there, by weight.
4. Place it with its den marker (a stored position, not a block). Tracks lead there.

Underground beasts use the same director with their own conditions, day and night. At most one beast group for each player and 4 in a dimension area of 256 blocks.
**Leaving:** a beast that isn't fighting disappears at noon, or when no player has been within 128 blocks for 60 s. Never while it holds a stolen item, and never if it broke out of gear.

### Unreachable targets, water, doors, boats
- **Unreachable** means no path for 60 t while the target is within 24. Each sheet has an *Answer*. After 200 t without a way in, the beast walks out of sight (24 blocks), heals 5 % a second and waits. It comes back when the player is reachable. Nobody can kill one from a safe box for free.
- **Shots from more than 28 blocks** do half damage and wake it.
- **Water:** all beasts swim at half speed unless the sheet says otherwise, and none drown.
- **Doors, fences, walls:** beasts don't open doors and don't break player blocks. Houses are safe.
- **Boats and minecarts:** the first hit on a rider throws them out and drops the boat as an item. The hit does half damage.
- **Several players:** health +40 % for each further player within 24 at the start, up to +120 %. The target is the last player who hurt it, and it looks again every 100 t. The hot killing blow decides who gets it.
- **Peaceful:** beasts disappear, except those from broken-out gear: those stay asleep over the gear and give the beast back at a touch.
- **Mounts:** a hit on a ridden animal goes to the rider at half damage.

### Drops
Every kill: `level + random 0 to 2` essence of its kind and `5 x level` experience. "Drops" in a sheet are on top. Drops never depend on the kill being hot.

### Art rules
- Vanilla pixel density: 16 pixels to a block, no part thinner than 1 px, no smooth shading in the texture, 3 or 4 tones to each colour. Boxes are given in pixels as width x height x length.
- **Emissive layer** (eyes and glow) is a second texture drawn like a spider's eyes.
- Every model must be recognised as a black cut-out. "From 30 blocks" says by what.
- Every creature needs these animations: `idle`, `walk`, `hurt_flinch` (6 t), `stunned` (loop), `weak_walk`, `death` (20 t), and one for each attack, named in its row.

---

## 2. Emberwolf

**The fight in a line:** a pack that takes turns. Watch the circle, sidestep the one that lunges, find water.

**Look.** A lean, long-legged wolf, 1.0 wide, 1.3 tall, 1.9 long. Bigger than a vanilla wolf and all sharp angles.
- Parts: body 9x9x18, chest ruff 12x11x8, head 8x7x7, snout 4x4x5, ears 2x4x1 leaning back, legs 3x11x3, tail 3x3x12, mane of three flat flame planes 10x8 standing up along the neck, animated by a 4-frame texture.
- Palette: charred coat `#2B2320`, `#3D302A`, `#54413A`; glowing cracks `#FF7A1F`; mane `#FFB347` to `#E8421A`; eyes `#FFE08A` (emissive).
- **The leader** is 15 % bigger, with a white-hot mane `#FFF3C4`. Packmates have orange ones.
- Soaked: mane and glow layers hidden, coat `#1E1A19`, steam.
- From 30 blocks: a ring of low orange flames moving in the dark.

**Sound.** Idle `entity.wolf.ambient` 0.7 + `block.fire.ambient` 0.3. Growl `entity.wolf.growl` 0.7. Howl `entity.wolf.ambient` 0.45 + `entity.fox.screech` 0.5. Hurt `entity.wolf.hurt` 0.7. Soaked `block.fire.extinguish` + `entity.wolf.whine` 0.8.

**Lives in** plains, sunflower plains, savanna, taiga, snowy taiga. Night, on the surface, not in rain. Weight 10. Pack: leader + 2 packmates (level I to II) or + 3 (III and up).

| | I | II | III | IV | V | VI | VII |
|---|---|---|---|---|---|---|---|
| Leader health | 20 | 25 | 30 | 36 | 43 | 52 | 64 |
| Packmate health | 12 | 15 | 18 | 22 | 26 | 31 | 38 |

Speed: circling 5.0 b/s, stalking 2.3. Packmates count one level lower for damage (at least I).

**Only the leader carries the power.** If it dies to a cold hit, the packmate with most health becomes the leader after 60 t (its mane flares white) with its own health topped up to half a leader's. The last wolf is always the leader. If the leader is caught hot, the others go out like candles and flee.

**Idle.** Trots in single file round the den, one lies down, ears turn to sounds. At 20 blocks they stop and stare for 30 t. At 14 they fan out.

**Rhythm.** The pack circles at radius 6. One "turn" token passes round, every 32 t times the level's wait multiplier. Only the holder attacks. Others back off if the player walks at them.

| Attack | Timing | Lock | Range, shape | Damage | What you see | How to dodge |
|---|---|---|---|---|---|---|
| Lunge `lunge` | 14/8/18 | 10 | Leaps 6 blocks at 0.8 b/t, 1.2 wide | D4 + burn 3 s | Crouches, mane flares tall, growl | Step 1.5 to the side. A shield bounces it: 30 t stun at x1.5 |
| Snap `snap` | 12/3/10 | 8 | 2 blocks, only if you stay within 2 for 20 t | D2 | Head pulls back, teeth show | Step back |
| Pincer howl `howl` (leader, 2+ packmates alive, every 14 s) | 24/10/20 | - | Whole pack | - | Leader stops, head up | Hit it for 3 HP or more during the wind-up to cancel. Otherwise two wolves lunge from opposite sides, 10 t apart: step sideways, not back |
| Ember shake `shake` (leader, level IV+, every 12 s) | 16/6/20 | - | 6 embers land in a ring 3 to 4 blocks out and burn there for 60 t (particles and a damage check, no fire blocks) | D2 a touch, once every 20 t | Shakes like a wet dog, sparks fly | Stay close or go wide |

**The trick: put them out.**
1. A wolf becomes **soaked** if: it stands in rain or water; a splash or lingering water bottle bursts within 4 blocks; or water placed by a player touches it.
2. Soaked lasts **120 t**: half speed, no burn, no lunge (it only snaps), no turn token, damage taken x1.5.
3. It lights again at the end with a 20 t flare (`item.firecharge.use`), unless still wet.
4. Splashes don't cool the weapon in your hand. Standing in rain or water yourself does. That is the choice: rain wins the fight but costs you the heat.

**If you ignore it:** sidestep and hit during the 18 t recovery. About 1.5 times as long, and you burn a little.

**Low health.** Leader at 30 %: the circle closes to radius 4.5 and it lunges twice in a row, 14 t wind-up each.

**Drops.** 0 to 2 coal and 0 to 1 blaze powder (leader, level IV+).

**Edge cases.** Answer to unreachable: the pack lies down in a ring at 10 blocks, out of melee range, and runs off if shot. Pillar: they circle the foot and lunge up to 2 blocks high. Low ceilings: lunges flatten. Water around the player: they stop at the edge. In rain that starts mid-fight they stay and fight soaked. Powder snow counts as water. Several players: one token for every two players.

---

## 3. Razorback

**The fight in a line:** a bullfight. Stand in front of something solid, wait, step aside.

**Look.** A wild boar the height of the player's chest, 1.5 wide, 1.5 tall, 2.4 long. All shoulder.
- Parts: shoulders 20x18x14, rump 14x13x14, head 12x11x12 low and forward, snout disc 7x5x3, two tusks 2x7x2 curving up (two boxes each), ears 4x4x1, legs 5x8x5, back ridge of five blade plates 2x8x5 getting shorter to the back, tail 1x6x1.
- Palette: bristle `#4A3528`, `#5E4433`, `#7A5A42`; belly `#8C6E54`; blades and tusks `#C9B79A`, `#EFE6CF` with a steel edge `#B9C0C4`; eyes `#D9412E`.
- Stuck: head tilted into the wall, back legs scrabbling.
- From 30 blocks: a hump with a row of blades like a saw.

**Sound.** Idle `entity.pig.ambient` 0.5. Paw scrape `item.brush.brushing.gravel` 0.7 + `entity.hoglin.step`. Charge `entity.hoglin.angry` 0.7, hooves `entity.horse.gallop` 0.7. Stuck `entity.goat.ram_impact` 0.6 + `block.anvil.land` 0.3 + `entity.ravager.stunned`. Hurt `entity.hoglin.hurt` 0.8.

**Lives in** forest, birch forest, dark forest, old growth birch, swamp. Night on the surface, any weather. Alone. Weight 10. Needs 9x9 mostly flat ground at the spot.

| | I | II | III | IV | V | VI | VII |
|---|---|---|---|---|---|---|---|
| Health | 40 | 50 | 60 | 72 | 86 | 104 | 128 |

Speed: walk 2.1 b/s, turning slow (8 degrees a tick). Charge 0.6 b/t (12 b/s).

**Idle.** Roots at the ground (dirt particles), scratches its flank on a tree. Neutral until you come within 10, then a 40 t warning snort. Walk away and it lets you go.

**Rhythm.** Face, paw, charge, turn. One big commitment every 70 t.

| Attack | Timing | Lock | Range, shape | Damage | What you see | How to dodge |
|---|---|---|---|---|---|---|
| Charge `charge` (target 4 to 16 away) | 24/up to 28/24 | 16 | Straight line up to 16 blocks, 1.6 wide | D7, throws you 1.2 | **Three** scrapes at 0, 8 and 16 t, head drops at 20 | Step 2 aside after the third scrape. Too early and it follows you |
| Tusk sweep `sweep` (within 2.5) | 12/4/14 | 8 | 100 degrees in front, 2.5 | D5 | Head dips to one side | Step back or go to the other side |
| Back kick `kick` (you are behind for 20 t) | 12/3/12 | 8 | 90 degrees behind, 2 | D4, throws you 1.0 | Looks over its shoulder, rump rises | Don't stand behind |
| Clods `clods` (level III+, target 6 to 14 up or unreachable) | 18/3/16 | 14 | 3 clods of dirt in a fan, 0.9 b/t | D3, Slowness II 1 s | Tusks dig in, ground cracks | Sidestep or shield |

A shield stops the charge's damage, but pushes you 3 blocks and shuts the shield for 60 t.

**The trick: make it hit a wall.**
1. The charge must have run at least **4 blocks**.
2. It meets a full solid block at its shoulder height (0.5 to 1.2 above its feet): stone, logs, planks, dirt walls. Anything with a full cube collision counts, including a block you place in its path. Leaves, fences and glass panes stop it but don't hold it (10 t pause).
3. **Stuck for 80 t.** Can't move, turn or attack. Damage taken **x2**.
4. It tears loose with a 12 t shake and a 1 block push around it (no damage).

**If you ignore it:** a charge that hits nothing ends in a 24 t skid: 3 sword hits each time.

**Low health.** Under 35 %, a charge that misses is followed at once by a second, with 16 t wind-up and two scrapes. Getting it stuck still works on either.

**Drops.** 1 to 3 porkchops (cooked if burning), 0 to 2 leather, 0 to 2 bones.

**Edge cases.** Pillar: it charges the foot of the pillar. The shock throws a player standing within 4 above it sideways by 0.5 and it gets stuck as usual. Water deeper than 1: it can't charge, wades and sweeps. Cliffs: it does run off them, takes half fall damage and is stunned 40 t. Lava: it won't start a charge if lava lies in the first 6 blocks. Tight caves: it can't turn if the space is under 2 wide, so it backs out. Answer to unreachable: clods, then leaves.

---

## 4. Goldwing

**The fight in a line:** a robbery and a chase. You are after your diamond, it is after your diamond.

**Look.** A magpie as big as a player, 1.1 wide, 1.6 tall, 2.6 long with the tail. Wingspan 4.
- Parts: body 11x11x16, head 8x8x8, beak 3x3x7, crest feathers 1x4x5, legs 2x8x2 with 5x1x5 feet, wings in two sections 14x2x12 and 14x1x10, long tail 6x1x20 of three blades that fan.
- Palette: black `#17181C`, `#24262D` with blue shine `#2F4A78`; white shoulder and belly `#EDEBE2`; gold leading edges and tail tips `#F5C63C`, `#D99A1E`; eyes `#FFD94A`; beak `#3A3A3A`.
- The stolen item is really shown in its beak.
- From 30 blocks: a black and white cross with a long gold-tipped tail.

**Sound.** Idle `entity.parrot.ambient` 0.5 as a rattle of three. Cackle (it has your item) the same, 5 quick, 0.7. Wings `entity.phantom.flap` 1.3. Swoop `entity.phantom.swoop` 1.4. Hurt `entity.parrot.hurt` 0.6. Broken wing `entity.parrot.death` 0.6.

**Lives in** windswept hills, windswept forest, savanna plateau, cherry grove, meadow edges. Night to noon. Alone. Weight 8.
**The nest** is built when it spawns: `goldwing_nest`, one block with a wide 1.5 block model, on the top solid or leaf block of the highest tree within 24 blocks (or a rock ledge). It holds up to 9 stacks and opens like a barrel. If no place is found, no Goldwing. It starts with a small treasure: 1 to 3 gold nuggets, a gold ingot at III+, an emerald at V+.

| | I | II | III | IV | V | VI | VII |
|---|---|---|---|---|---|---|---|
| Health | 24 | 30 | 36 | 43 | 52 | 62 | 77 |

Speed: hopping 3.0 b/s, flying with loot 5.2 b/s (a sprinting player keeps up), without loot 8 b/s.

**Idle.** Hops round the nest, turns its head, taps shiny things. It looks for players who carry something in tag `goldwing_wants` (gems, ingots, gold tools excluded, nothing with a custom name).

**The robbery.**
1. Lands 10 blocks off and hops nearer, head tilted, for up to 100 t. It shies from a player who runs at it.
2. **Swoop** (below). On a hit it takes **1/1/2/2/3/3/3** of one kind of gem or ingot, from the hotbar first, then the rest. Never from worn or held items or containers.
3. Flies to its nest in legs of about 16 blocks. After each leg it perches 50 t in the open and cackles. The way is at most 64 blocks. It trails gold `dust`.
4. At the nest it drops the loot in and defends it. **Your items are always there.** If the bird vanishes for any reason, what it carries goes to the nest first.

| Attack | Timing | Lock | Range, shape | Damage | What you see | How to dodge |
|---|---|---|---|---|---|---|
| Swoop `swoop` (steals) | 20/12/30 | 16 | Dive from 6 up at 0.8 b/t, 1.2 wide | D2 + theft | Circles once overhead, one gold glint, wings fold | Hit it (1 HP is enough) or raise a shield: it tumbles, **grounded 40 t**, steals nothing |
| Peck `peck` | 12/3/10 | 8 | 2 blocks | D3 | Beak pulls back twice | Step back |
| Feather fan `feathers` (at the nest or from a perch, every 5 s) | 16/2/20 | 12 | 5 feathers in a 50 degree fan, 1.0 b/t, 16 blocks | D3 each, at most 2 can hit | Wings spread, gold edges light up | Stand between two feathers, or behind the trunk |
| Talon stoop `stoop` (at the nest, every 7 s) | 18/12/24 | 14 | As swoop, lands on you | D5, throws you down (away from the tree) | Rises 5 blocks, hangs still | Move sideways. It lands and stays down for the 24 t |

**The trick: the fishing rod.**
1. Hook it anywhere, flying or perched, within the rod's 32 blocks. Reel in.
2. It is yanked to the ground at your end of the line, up to 10 blocks towards you: **grounded 100 t**, damage taken **x1.5**. It can only hop (1.5 b/s) and peck.
3. It drops what it is carrying at once.
4. It can be hooked again 80 t after it takes off.
Also: one arrow for 8 HP or more in flight grounds it for 30 t.

**If you ignore it:** follow it from perch to perch and climb to the nest. It has to come down to defend it.

**Low health.** Under 20 % a wing breaks: a burst of black feathers, it drops everything and can't fly again. So the end is always on the ground, where a sword can finish it.

**Drops.** 2 to 4 feathers, 1 to 4 gold nuggets. The nest stays as a decoration and can be mined.

**Edge cases.** Nothing worth stealing: it still swoops, takes nothing, then loses interest and flies home, where it defends the nest. Indoors: it never flies under a roof and waits outside. Unreachable nest: it is at most 24 above ground and always has a tree or ledge to climb. Answer to unreachable player: feather fan, at most 3 times, then home. Several players: it robs the richest. Water: hooked over water it floats and is still grounded. If the tree is burned or cut, the nest drops as an item with its contents, and the bird fights on where it fell.

---

## 5. Stormheron

**The fight in a line:** artillery. Keep moving, or bring a lightning rod and shoot it with its own gun.

**Look.** A heron twice the player's height, 1.0 wide, 3.4 tall, 2.0 long. Mostly legs and neck.
- Parts: body 11x10x18 tilted up, neck in three pieces 4x9x4 making an S, head 6x5x8, beak 2x2x14, crest of three long quills 1x1x12 pointing back, legs 2x26x2 with a knee, feet 7x1x7, wings folded 2x9x18, opening to a span of 5.
- Palette: slate `#4B5F78`, `#6A829C`, `#93A9BD`; belly `#D9E4EA`; crest and wing bars `#6FC7F2` (emissive while calling); beak `#E3B23C`; legs `#2F3640`; eyes `#BDF0FF`.
- From 30 blocks: a tall, thin question mark standing in the shallows, blue sparks at the crest.

**Sound.** Idle `entity.llama.ambient` 0.5 quietly, `block.pointed_dripstone.drip_water`. Call `item.trident.thunder` 0.6 at 0.4 volume, with `block.beacon.activate` 1.8 rising. Bolt `entity.lightning_bolt.impact` + `entity.lightning_bolt.thunder` 0.5. Stunned `block.copper_bulb.turn_off` + `entity.llama.hurt` 0.6. Steps `entity.generic.splash` 0.3.

**Lives in** river, beach, swamp, mangrove swamp, stony shore. Night, or any time in rain. Weight 6, in rain 14. Needs water within 6 blocks.

| | I | II | III | IV | V | VI | VII |
|---|---|---|---|---|---|---|---|
| Health | 34 | 43 | 51 | 61 | 73 | 88 | 109 |

Speed: wading 3.4 b/s on land and in water up to 2 deep. Keeps 10 to 14 blocks away.

**Idle.** Stands on one leg, dead still. Every 10 s it stabs the water and eats a fish. Its crest sparks before rain.

**Rhythm.** A steady beat: mark, mark, mark. One call every 70 t times the wait multiplier.

| Attack | Timing | Lock | Range, shape | Damage | What you see | How to dodge |
|---|---|---|---|---|---|---|
| Called bolt `call` | 30/1/20 | 10 | Up to 24 blocks. Circle, radius 1.8 | D8, no fire | A blue ring follows you for 10 t, then stays and fills inward for 20 t | Walk out of the ring |
| Three steps `call_triple` (III+, every 3rd call) | 24/25/24 | each when placed | Three rings along your direction of travel, 3 blocks apart, landing 12 t after each other | D5 each | Crest lifts three times, three rings | Turn round. Running on is what it wants |
| Spear `spear` (within 4) | 14/4/20 | 10 | Line, 4 long, 0.8 wide | D5 | Neck folds right back into an S | Step aside, then hit in the long recovery |
| Wing clap `clap` (you stay within 4 for 40 t) | 16/4/16 | - | Everyone within 4, pushed 1.0 | D1 | Both wings open wide | Back off or shield. It then hops 8 blocks away |

**Water conducts:** a bolt that lands in water hits everyone standing in connected water within 4 blocks of the ring for half damage.

**The trick: the lightning rod.**
1. A vanilla `lightning_rod` block within **6 blocks** of the ring's centre (3 up or down) catches the bolt. No damage to anyone.
2. If the heron is within **12 blocks** of that rod, the charge jumps back along a visible spark line: **stunned 80 t**, folded flat on the ground, damage taken **x2**.
3. That rod then smokes and can't catch another for 200 t. A second rod is a good idea.
4. For the programmer: look for a rod once when the ring locks, through the vanilla `LIGHTNING_ROD` point of interest. No ticking scan.

**If you ignore it:** chase it. It retreats a little slower than you run, and each spear leaves it open for 20 t.

**Low health.** Under 30 % it stops retreating, plants its feet and calls every 45 t. A rod now stuns it for 100 t.

**Drops.** 1 to 3 feathers, 0 to 2 raw copper, a trident at 1 % (level V+).

**Edge cases.** Under a roof: bolts need open sky above the ring. If you are covered it comes closer and uses the spear. A ceiling of leaves counts as open. Pillar: the bolt comes to the top of it. Boats: a bolt on a boat drops the rider. Answer to unreachable: it calls anyway, so it never needs one. Real thunderstorms: vanilla lightning ignores all this. Rods with a copper bulb or other redstone get a normal pulse. Several players: rings go to a different player each time.

---

## 6. Anvilback

**The fight in a line:** a walking bunker. Stand in the dangerous place on purpose, to make it show its belly.

**Look.** A tortoise the size of a minecart loaded with an anvil, 2.2 wide, 1.8 tall, 2.8 long.
- Parts: shell base 32x10x38, shell top 26x8x30, a flat anvil-like crown 18x5x22 with a horn at the front 8x4x8, head 10x9x12, thick neck 7x7x8, legs 9x10x9, tail 4x4x8. The belly plate under the base is a separate box in a much lighter colour.
- Palette: shell iron `#3E4347`, `#575E62`, `#737C80`; mossy sand edges `#8E9A78`, `#B59A6A`; skin `#6B6A4F`, `#85835F`; belly `#E8C98F` with a heart-shaped seam `#D9704A`; eyes `#F2B84B`.
- From 30 blocks: an anvil that walks.

**Sound.** Step `entity.ravager.step` 0.6 + `block.anvil.step` 0.3. Shell hit `block.anvil.land` 0.25 pitch 1.6. Rear `entity.polar_bear.warning` 0.5. Stamp `item.mace.smash_ground_heavy` 0.7. Toppled `block.anvil.fall` 0.5 + `entity.turtle.hurt` 0.5. Withdraw `entity.armadillo.roll` 0.5.

**Lives in** badlands, eroded badlands, desert, stony shore. Night, and found asleep by day at its den. Weight 8.

| | I | II | III | IV | V | VI | VII |
|---|---|---|---|---|---|---|---|
| Health | 60 | 75 | 90 | 108 | 129 | 156 | 192 |

Speed: 1.2 b/s and it never stops coming. Turns 4 degrees a tick. Can't be knocked back.

**Idle.** Asleep it is a boulder: legs and head in. Awake it chews on dead bushes. Neutral until hit or until you come within 5.

**Where you hit it matters.**
| Part | How it is worked out | Damage taken |
|---|---|---|
| Shell | Any hit not listed below | x0.1. The weapon loses 4 extra durability. Clang, sparks |
| Head | Attacker within 40 degrees of its front, head out | x0.5 |
| Belly | It is rearing or on its back, attacker within 60 degrees of its front | **x2** |
| Pickaxe or mace on the shell | - | x0.3, no extra wear |

**Rhythm.** Slow, slow, slow, BOOM.

| Attack | Timing | Lock | Range, shape | Damage | What you see | How to dodge |
|---|---|---|---|---|---|---|
| Stamp `stamp` (you are within 4, every 90 t) | 34/12/30 | - | A ring runs outward 6 blocks at 0.5 b/t, 1 high | D8, throws you up 0.6 | Rears right up over 10 t, **belly shows from tick 10 to 34**, then falls | **Jump** as the ring reaches you, or be more than 6 away |
| Headbutt `butt` (in front within 2.5) | 14/4/16 | 10 | 70 degrees, 2.5 | D5, throws you 1.0 | Neck pulls into the shell | Step to the side |
| Boulder kick `boulder` (target 7+ away) | 22/up to 32/20 | 16 | A rolling stone, 0.5 b/t, 16 blocks, 1.2 wide | D6 | Front foot rakes, a stone rises from the dust | Step aside or jump it |
| Withdraw `withdraw` (after each 25 % of its health lost) | 12/60/0 | - | Itself | - | Head and legs snap in | Rest. Hits do x0.05, arrows bounce off |
| Dust burst `burst` (ends Withdraw) | 20/3/16 | - | Everyone within 3.5 | D4, Slowness II 2 s | Shell rattles, dust leaks from every gap | Step back while it rattles |

**The trick: the belly.**
1. Stand **within 4 blocks** so that it chooses the stamp. Go to its front.
2. From tick 10 of the wind-up you have **24 t** to hit the belly.
3. Deal **25 % of its full health** (counted after the x2) to the belly in one rearing and it **topples** before the stamp lands: on its back for **100 t**, everything counts as belly.
4. It rolls upright with a 12 t rock to and fro. The next stamp comes at least 60 t later.

**If you ignore it:** hit the head at x0.5. Around three times as long, and hard on your sword.

**Low health.** Under 30 % it stamps twice in a row: the second ring comes 20 t after the first, and the belly stays open between them.

**Drops.** 1 to 3 iron ingots, 1 to 2 turtle scutes at III+.

**Edge cases.** Pillar: it butts the pillar (2 HP and a 0.4 push for the player on top, within 5 up) and kicks boulders at the base. Pits and water: it walks along the bottom at full speed. Ceiling under 3 high: it can't rear, so it backs out into the open instead. Fences: it steps up 1 block. Doors: too wide. Answer to unreachable: withdraws and waits, asleep, until you come down. Arrows at the belly while it rears count x2: that is a fair way to do it. Several players: one stands in front as bait.

---

## 7. Quarrymole

**The fight in a line:** whack-a-mole, and it is holding the hammer. Read the walls.

**Look.** A mole the size of a barrel, 1.3 wide, 1.2 tall, 1.9 long.
- Parts: body 18x16x24 like a loaf, head 12x10x10 with no neck, star nose of eight pink fingers 2x2x3 round a 4x4x2 disc, huge front paws 10x3x9 with four claws 2x2x6, small back feet 4x3x5, stump tail 3x3x4.
- Palette: fur `#3B322F`, `#4F4440`, `#695B54`; nose and paws `#D98C8C`, `#B96A72`; claws `#D8D3C4` with ore flecks `#7FD6C2`; eyes tiny `#101010`, white rings when stunned.
- From 30 blocks: two huge pale claws and a pink star.

**Sound.** Digging `entity.warden.dig` 1.6 at 0.4 volume + `block.stone.break` 0.7. Burst `entity.warden.emerge` 1.8 cut short + `block.deepslate.break`. Sniff `entity.sniffer.sniffing` 1.5. Stunned `entity.sniffer.hurt` 1.5 + `entity.ravager.stunned` 1.6. Hurt `entity.fox.hurt` 0.6.

**Lives in** any overworld biome below y 45, not deep dark. Any time of day. **Condition:** the player has mined 24 or more natural stone blocks in the last 3 minutes. Then the director rolls 20 % each minute. Weight alone. It starts 12 to 20 blocks away, inside stone.

| | I | II | III | IV | V | VI | VII |
|---|---|---|---|---|---|---|---|
| Health | 36 | 45 | 54 | 65 | 77 | 94 | 115 |

Speed: inside rock 6 b/s, in the open 3.0.

**How it moves through rock.** It has no body while inside: not shown, not hit, not a block changed. The server moves a point through full natural blocks (tag `mole_digs`: stones, deepslate, tuff, dirt, gravel, sand, clay, ores). Player-placed-only blocks such as planks, bricks and polished stone stop it. A visible trail follows: `block` particles and a cracking overlay on the surfaces it passes behind.

**Idle.** You hear scratching far off, from a direction. Dust falls from the ceiling. This lasts at least 100 t before the first attack.

**Rhythm.** Quiet, crack, BURST, scramble, gone. About 9 s a round, so the player has time to turn.

| Attack | Timing | Lock | Range, shape | Damage | What you see | How to dodge |
|---|---|---|---|---|---|---|
| Wall burst `burst` | 20/8/0 | 14 | Out of a wall, floor or ceiling 2 to 5 blocks from you, leaps 4 blocks, 1.4 wide | D6 | A 2x2 patch cracks and spits dust, a rising rumble from there | Leave the line. Your back to a wide open space is safest |
| Claw rake `rake` (after a burst, twice) | 12/4/8 | 8 | 110 degrees, 2.5 | D4 | One paw lifts high, then the other | Step back |
| Dig in `dig_in` (40 to 60 t after a burst) | 16/8/0 | - | Nearest natural block within 4 | - | Turns its back and digs | Hit it: 6 HP during this stops it for another 40 t |
| Mound run `mound` (you are in the open, 5+ from any wall) | 24/up to 30/20 | 18 | A mound runs at you at 0.45 b/t along the ground, 12 blocks | D6, throws you up 0.7 | A hump of dirt rises and shivers, then comes | Step aside, or stand on planks: it stops at them with 30 t stun |
| Cave-in `cave_in` (III+, every 15 s) | 24/12/0 | 0 | 4 marks, 1 block each, round you. Stones fall from the ceiling (entities, no blocks) | D5 | Trickling dust above each mark | Stand between the marks |

**The trick: light in its face.** While it is out of the rock:
- **Held:** a player within 6 blocks holds something in tag `bright_lights` (lantern, soul lantern, glowstone, sea lantern, shroomlight, jack o'lantern, froglight, end rod) in either hand and looks within 30 degrees of it for **10 t** without a break, or
- **Placed:** the block light where its head is reaches **13** (a lantern within 2, a torch right beside it).

Then: **stunned 60 t**, paws over its eyes, damage taken **x2**. Afterwards it can't be stunned for 100 t, and digs in at the first chance. Placed lights where it comes out stun it as it lands, so a lit corner is a trap you can build.

**If you ignore it:** hit it between the burst and the dig in, 40 to 60 t a round.

**Low health.** Under 30 %: three patches crack at once, only one real. The false ones spit grey dust, the real one spits dust and little sparks from its claws, and only the real one rumbles.

**Drops.** 1 to 3 raw iron, 0 to 2 raw gold, 0 to 1 diamond at V+.

**Edge cases.** Your room is all planks or bricks: it can't burst out, waits outside and leaves after 60 s. On the surface it won't follow above y 60. Water: it doesn't dig through water and comes out on another side. Pillar: a mound run bumps the pillar and throws you 0.4 sideways. Ladders and shafts: it bursts across the shaft, the throw is halved so it isn't a death sentence. Lava behind a wall: it picks points that don't touch lava. Several players: it goes for whoever mined last. If no point is found within 60 t it uses the floor under a spot 4 blocks from you.

---

## 8. Hushmoth

**The fight in a line:** it is only there when you aren't looking. Listen for nothing.

**Look.** A moth with a body as big as a sheep, 1.0 wide, 1.4 tall, 1.4 long. Wingspan 3.6.
- Parts: furry body 9x9x16 hanging at a slant, ruff 13x8x7, head 7x6x6, two feather antennae 9x1x4, six legs 1x8x1, upper wings 24x1x16, lower wings 16x1x12. Each upper wing has a big eye spot.
- Palette: dust grey `#8F8A96`, `#A9A3B3`, `#C9C3D1`; ruff `#EDE7E3`; spots `#2A2438` with a ring `#A79BC9`; eyes `#1C1626` with one light pixel.
- Frozen, its wings are open flat, showing two "eyes". It really does look like a pattern on the cave wall.
- From 30 blocks: two staring eye spots, too far apart to be a face.

**Sound.** Its voice is silence. For its target, the volume of ambient, cave, weather, music and block sounds fades from 100 % at 16 blocks behind to 15 % at 3 blocks. When it is there: soft `entity.bat.takeoff` 0.4. Attack: `entity.warden.heartbeat` twice. Hurt `entity.allay.hurt` 0.5. Flit `block.wool.break` 0.6.
Not everyone can hear it, so with it behind you the subtitle reads "Silence" and the edges of the screen get a little paler, by the same curve.

**Lives in** lush caves, dripstone caves, and within 32 blocks of deep dark (never inside). Any time. Weight 8.

| | I | II | III | IV | V | VI | VII |
|---|---|---|---|---|---|---|---|
| Health | 28 | 35 | 42 | 50 | 60 | 73 | 90 |

Speed: drifting 2.6 b/s, closing in 4.0. Flies and passes through no blocks.

**Watched** means: any player within 24 blocks, a clear line from eye to body, and the look within 35 degrees of it. Checked every 2 t on the server.

**Idle.** Hangs on a wall with wings open. Follows a player at 16 blocks without attacking for 10 to 30 s, just quiet coming and going.

**Rhythm.** You set it. Turn, strike, lose it, listen.
1. **Approach:** always to a point 3 blocks behind the target. If the back is against a wall, it comes from the side furthest from the view.
2. **Watched: frozen.** Stops in the air within 2 t, wings flat. Damage taken **x2**. Stays frozen while watched, at most **50 t** in one go. The first hit doesn't wake it, but each hit takes 8 t off what is left.
3. **Scatter:** at the end it bursts into dust and flits 8 to 12 blocks to a spot out of sight. 60 to 100 t of rest, times the wait multiplier.
4. Unwatched and moving, it flutters: damage taken x0.6.

| Attack | Timing | Lock | Range, shape | Damage | What you see | How to dodge |
|---|---|---|---|---|---|---|
| Dust kiss `kiss` (behind you, within 2.5) | 20/3/16 | - | 2.5, single target | D7, Darkness 2 s | No sound at all, then two heartbeats at 4 and 14 t. Your screen edge pales | **Turn round** before 20 t. That freezes it |
| Scale cloud `cloud` (when it scatters, III+) | 14/40/0 | 0 | Cloud, radius 3, where it was | D1 every 20 t, Slowness I | Wings tremble, dust pours off | Step out of the cloud |
| Wing shears `shears` (you stand with your back in a corner for 100 t) | 18/6/20 | 14 | Straight dash of 8 blocks from the front, 2 wide | D5 | It appears before you, unfrozen, antennae flat back, and folds its wings into a point | Sidestep. It ends clinging to your wall, open for 20 t |

**The trick** is step 2: turn when the world goes quiet, and hit it while it hangs there.

**If you ignore it:** you can hit it in the 16 t after a kiss and the 20 t after the shears. Slow and painful.

**Low health.** Under 35 %, when it scatters it leaves two false moths (1 HP, 200 t). They hang frozen in sight. Their eye spots are **shut**. Hitting one gives a puff (D1, radius 1.5). The real one is behind you as ever.

**Drops.** 1 to 3 string, 0 to 2 glow berries, 0 to 1 amethyst shard.

**Edge cases.** Two or more players: any look freezes it, so it picks whoever nobody is covering. Back to back is meant to beat it. F5 view: the server uses the player's real look. Spectators and creative players don't count as watching. Water: it won't go under, and a player in water is safe but can't hurt it. Narrow tunnel: it stays 3 blocks behind, and if there is no room it waits. Carved pumpkin: the look still counts. Sculk and Wardens never notice it. Answer to unreachable: it can fly nearly anywhere. In a sealed room it goes away. Glass doesn't block the look but blocks the moth.

---

## 9. Mending Stag

**The fight in a line:** a duel you have to earn. First break up the family, then face the father.

**Look.** A stag as tall as a horse, 1.4 wide, 2.4 tall to the head (3.3 with antlers), 2.2 long.
- Parts: body 14x14x26, neck 8x14x8 leaning forward, head 7x7x11, ears 5x2x1, legs 4x18x4, tail 4x5x2, antlers like two small trees: trunk 2x12x2 with four branches 2x6x2 and leaf planes 8x8.
- Palette: coat `#A8774A`, `#C08F5C`, `#8A5F3B`; throat and belly `#EFE0C2`; spots `#F6EBD0`; antler bark `#5B4630`; leaves `#6FCB6A`, `#4C9A52` with pink blossoms `#F2A7C3`; eyes `#2B1B12` with a green light when it heals.
- Hinds: same body at 0.75, no antlers, spots.
- Its antlers show its health: leaves fall off at 75, 50 and 25 %.
- From 30 blocks: a small tree in blossom that lifts its head.

**Sound.** Idle `entity.horse.breathe` 0.8. Bellow `entity.ravager.ambient` 1.5 + `entity.goat.ambient` 0.5. Healing `block.amethyst_block.chime` 0.8 + `block.azalea_leaves.place`. Hooves `entity.horse.gallop` 1.1. Hurt `entity.horse.hurt` 0.7.

**Lives in** flower forest, birch forest, old growth birch, meadow. Dusk to noon. Weight 6. Stag + 3 hinds (I to III) or 4 (IV and up).

| | I | II | III | IV | V | VI | VII |
|---|---|---|---|---|---|---|---|
| Stag health | 50 | 63 | 75 | 90 | 108 | 130 | 160 |
| Hind health | 14 | 16 | 18 | 21 | 24 | 28 | 34 |

Speed: grazing 1.5 b/s, canter 6.0 (faster than you sprint).

**Neutral.** It attacks only if you hurt the herd, or come within 8 blocks holding a red hot item. Otherwise the herd watches you and walks off.

**Idle.** Hinds graze, one always has its head up. Flowers open (particles) where the stag stands. It touches a hurt animal nearby and heals it.

**The herd's bond.**
- Every hind within 14 blocks of the stag is joined to it by a thin green line of `happy_villager` dust, one dot every 5 t.
- Each bond heals the stag **1.5 % of its health a second** (not in the 40 t after a hit for 6 HP or more).
- Hinds stand between you and the stag. They nudge (12/3/20, 1.5 blocks, D1).
- A hind at 0 HP kneels, not dead, and the stag wakes it after **100 t** if it is within 14. Kneeling hinds give no bond and can't be hurt. They leave unharmed at the end. No drops, so there is no reason to be cruel to them.

| Attack | Timing | Lock | Range, shape | Damage | What you see | How to dodge |
|---|---|---|---|---|---|---|
| Antler toss `toss` | 16/4/18 | 12 | 100 degrees, 3 | D5, up 0.8 | Head goes down to the grass, one hoof back | Step back, it is slow to lift |
| Vault and kick `vault` | 14/14/16 | 10 | Leaps over you, up to 8 blocks, kicks where it lands, 2.5 behind it | D6, throws you 1.2 | Sits back on its haunches | Run **under** it, not away |
| Bloom `bloom` (with the herd, every 12 s) | 28/10/16 | 0 | A ring of flowers, radius 6, round itself, closes inward | Slowness IV 2 s. Heals the herd by 15 % | Antlers light green, flowers rise at the edge | Leave the ring, or hit the stag for 8 HP to stop it |
| Tilt `tilt` (**alone only**) | 20/up to 24/16 | 16 | Circles you at 9 blocks, then crosses through, 0.65 b/t, 1.6 wide, three passes 20 t apart | D7 | Lowers its antlers and turns in to face you. A bellow for each pass | Step aside and **hit it as it passes**: such a hit counts x1.5. A shield stops it dead: 40 t stun, x2, and ends the passes |

**The trick: the goat horn.**
1. Any goat horn (or a rung bell) within **24 blocks** scatters the hinds: they run for **160 t** and the bonds break.
2. The stag can't use Bloom or heal while they are gone. It bellows and starts the Tilt: the duel.
3. After 160 t the hinds come trotting back. Drive them off again: a goat horn is ready after 140 t (7 s).
4. Chasing or fencing the hinds more than 14 away works as well.

**If you ignore it:** make the hinds kneel, one after the other, and hit hard in the 5 s windows.

**Low health.** Under 25 % it canters towards its hinds, wherever they are, for up to 100 t. If it gets within 5 it heals 20 %, once only. Block the way with the horn, fences or yourself.

**Drops.** 1 to 3 leather, 1 to 3 flowers, 1 oak sapling, 0 to 1 golden apple at V+.

**Edge cases.** Pillar: it stands off at 12 and heals, so come down. Water: hinds swim, the bond works, Tilt doesn't. Forest too dense for a circle: it uses toss and vault only. Boats: vault throws you out. Leads can hold hinds away, which counts as solving it. Wolves of players attack hinds as usual. Answer to unreachable: takes the herd and leaves. Several players: the Tilt changes target after each pass.

---

## 10. Cursed nights

After a player has caught 3 beasts, a cursed night can replace normal tracks: 20 % a night, at most every 3rd night. Counted per player, but everyone within 64 blocks sees it.
- **Dusk warning:** from time 12000 the horizon turns a sick green-black (`#1C2A22` over 60 s), `block.bell.use` 0.5 three times, 40 t apart, and "Something is following you" on the action bar.
- At time 14000 one curse spawns 24 to 40 blocks away, in loaded chunks, and hunts that player. Its level is the highest wild level at that place, at least II.
- It gives up at sunrise. Sleeping isn't possible that night: "You don't dare close your eyes."
- Curses ignore the "weak" sign at 25 %, but chained books do work.

---

## 11. Clinger

**The fight in a line:** it is on your back. Use the world to get it off.

**Look.** A wet hide coat with nobody in it. Upright 0.9 wide, 1.7 tall. Flat as a rug when it creeps.
- Parts: a hollow hood 9x9x8 with nothing inside but two pale dots, body of three hanging hide panels 12x16x2, two far too long arms 3x20x3, hands with four fingers 1x5x1, a trailing hem 14x4x10. No legs.
- Palette: hide `#6E5F58`, `#87766E`, `#A08E84`; lining `#B7A3A0`, `#8A4F52`; stitches `#D8C9B5`; dots `#F4F0DC` (emissive).
- On your back: the arms come round your shoulders, and you see the two hands at the bottom of your own screen.
- From 30 blocks: a coat on a branch. It has fingers.

**Sound.** Creeping `entity.spider.step` 0.6 + `item.armor.equip_leather` 0.6. Creak above you `block.wood.step` 0.5. Drop `entity.phantom.swoop` 0.7. Squeeze `block.honey_block.slide` 0.5. Shaken off `entity.fox.screech` 0.5. Hurt `item.armor.unequip_wolf` + `entity.spider.hurt` 0.6.

**Comes** on cursed nights to forests, swamps, caves, taiga and anywhere with something to hang from (weight 10, else 4).

| | I | II | III | IV | V | VI | VII |
|---|---|---|---|---|---|---|---|
| Health | 22 | 28 | 33 | 40 | 47 | 57 | 70 |

Speed: 5.0 b/s on ground, walls and ceilings (spider climbing).

**Rhythm.** Hide, drop, wrestle, tumble, repeat.

| Attack | Timing | Lock | Range, shape | Damage | What you see | How to dodge |
|---|---|---|---|---|---|---|
| Drop `drop` (from 3 to 12 above) | 16/15/20 | 12 | Straight down, 1.4 wide | D2, then it clings | Bark or stone dust falls on you, a creak from above | Take two steps. It splats: 20 t open |
| Leap `leap` (from the ground, 4 to 9 away) | 18/12/20 | 14 | An arc of up to 9 blocks, 1.2 wide | D2, then it clings | Folds flat, arms spread on the ground | Sidestep. A shield knocks it off: 30 t stun |
| Arm lash `lash` (within 3.5) | 12/4/14 | 8 | 90 degrees, 3.5 | D4 | One arm swings back over the hood | Step back |

**Clinging.**
- It rides on you. **D2 every 30 t**, speed -20 %, and your screen edge shows the hands. You can't hit it. Others can, for half.
- **Shake it off:** jump into a wall (you are in the air, moving at 0.12 b/t or more, and you hit a solid block sideways), or put your body in water for 10 t.
- Then it lies on its back: **stunned 60 t**, damage taken **x2**.
- Left alone, it lets go by itself after **200 t** and scuttles away for 40 t.

**The trick** is a good wall. Fight beside one.

**If you ignore it:** hit it after each missed drop and each time it lets go.

**Low health.** Under 30 % it no longer lashes, it leaps every 50 t. You need the wall twice as often.

**Drops.** 1 to 3 leather, 1 to 2 string.

**Edge cases.** Open plains: no ceiling, so it only leaps, and a single dirt block 2 high is wall enough. Any full block counts: a tree, a bank, a block you placed. Gliding or riding: it pulls you off after 60 t. Creative flight: it lets go. Death while it clings: it stands over your things like any beast. Armour isn't changed by the riding itself. Two players: one can be carrying it while the other cuts it down. Boats and doors: it can creep through any gap a spider can. Answer to unreachable: it can climb to nearly anything. In a sealed room, it waits on the roof (you hear it).

---

## 12. Gone Cat

**The fight in a line:** you can't see it. Read the ground.

**Look.** A lynx-like cat, too thin, 0.8 wide, 1.1 tall, 1.7 long.
- Parts: body 7x7x20, head 7x6x7, tall tufted ears 2x6x1, legs 2x12x2, a tail of 3x3x16 that fades out in the texture before its end, whiskers as a flat plane.
- Palette: smoke `#3A434E`, `#4C5764`, `#5F6B7A`; belly `#8E99A6`; stripes `#262C34`; eyes `#FFC24A` (emissive).
- Unseen: nothing is drawn, except the eyes during a wind-up and drops of water in rain.
- From 30 blocks: two amber eyes, then a flat grey streak.

**Sound.** Unseen it has only footsteps: `block.grass.step` or the real block's step at 0.35 volume. Purr when still `entity.cat.purr` 0.5. Pounce `entity.cat.hiss` 0.6. Yowl `entity.cat.stray_ambient` 0.4 + `entity.fox.screech` 0.6. Hurt `entity.cat.hurt` 0.6.

**Comes** on cursed nights to any open land, more in taiga, snowy plains, savanna and jungle (weight 10).

| | I | II | III | IV | V | VI | VII |
|---|---|---|---|---|---|---|---|
| Health | 30 | 38 | 45 | 54 | 65 | 78 | 96 |

Speed: stalking 3.2 b/s, running 6.5.

**What gives it away, always:**
- A pawprint every 0.9 blocks, on every surface: a flat print particle that lasts 60 t.
- Grass, flowers, crops and leaves it passes shed 2 of their own `block` particles.
- In rain, drops outline it. In water, ripples and a visible body from the waist down. On snow, prints last 200 t.
- Seen for as long as it is hurt, wet from a splash bottle (80 t) or glowing (all of it).

**Rhythm.** Circles unseen at 7 to 9 blocks for 60 to 120 t, stops still for 20 t, pounces.

| Attack | Timing | Lock | Range, shape | Damage | What you see | How to dodge |
|---|---|---|---|---|---|---|
| Pounce `pounce` | 16/9/40 | 12 | Leap of 7 blocks at 0.8 b/t, 1 wide | D6 | The prints stop. **Two amber eyes open** and it hisses | Sidestep. It is then **visible for the 40 t**. A shield makes that 80 t |
| Rake `rake` (visible, within 2) | 12/8/12 | 8 | Two swipes, 2 | D3 each | Both ears flat, paw up | Step back |
| False trail `false_trail` (III+, instead of a circle) | 20/60/0 | - | A second line of prints splits off | - | Two trails | The false one moves no grass and makes no sound |

**The trick: strike first.**
1. Face where the prints lead. Hitting it while unseen counts **x2** and makes it visible for **60 t**.
2. To make that possible: its real hitbox stays, sweeping hits count, and it won't stop you from guessing right.
3. Or let it pounce, dodge, and use the 40 t.
4. Any splash bottle or thrown snowball that hits it shows it as well (snowball 40 t).

**If you ignore it:** raise a shield and wait for the hiss.

**Low health.** Under 30 %: **the yowl** (24/10/0): Darkness for 60 t, then three pounces from three sides, 30 t apart, each with its eyes and hiss. Then it stands panting, visible, for 60 t.

**Drops.** 0 to 2 string, 1 to 2 phantom membranes at III+.

**Edge cases.** On bare stone prints still show. Indoors: it slips through open doors, not shut ones, and waits on the doorstep. Creepers near it run away as from any cat. Night vision doesn't show it. Spectral arrows do. Pillar: it sits, purrs and is visible after 100 t. Answer to unreachable: the same, then goes. Several players: false trails lead to the one it isn't after. Water: it goes round, or wades in full sight. Glow from Hushmoth's helmet shows it, as that outline is meant to beat it.

---

## 13. Glutton Hound

**The fight in a line:** it eats your dinner to win. Serve it something rotten.

**Look.** A hound as wide as it is long, 1.5 wide, 1.4 tall, 2.2 long.
- Parts: barrel body 22x18x26 that swells by up to 25 % as it eats, head 14x12x12, a jaw 14x5x13 hinged far back, tongue 5x1x14, folded ears 4x7x2, short legs 6x7x6, rope tail 2x2x10, collar with a broken chain 16x3x3.
- Palette: hide `#7A3B38`, `#96504A`, `#B0675C`; belly `#D9A79A`; mouth `#C4574E`, `#5A1E22`; teeth `#F0E6CC`; collar `#8C7A3E`; eyes `#F4E27A`. Sick: skin tint `#8FA85A`.
- From 30 blocks: a mouth with a dog behind it.

**Sound.** Belly rumble `entity.ravager.ambient` 0.6 at 0.3 volume, always just before you see it. Bite `entity.generic.eat` 0.5 + `entity.fox.bite` 0.5. Inhale `entity.breeze.inhale` 0.5. Flop `entity.elder_guardian.flop` 0.6. Sick `entity.panda.sneeze` 0.5 + `entity.player.burp` 0.6. Hurt `entity.wolf.hurt` 0.5.

**Comes** on cursed nights to plains, savanna, badlands, near villages (weight 10).

| | I | II | III | IV | V | VI | VII |
|---|---|---|---|---|---|---|---|
| Health | 52 | 65 | 78 | 94 | 112 | 135 | 166 |

Speed: 3.6 b/s, after food 5.0.

**Eating.**
- A bite, or the end of an inhale, takes **one item of ordinary food** from the hotbar (the most filling one), never from the rest of the inventory. Never anything in tag `glutton_refuses`: golden apples, golden carrots, chorus fruit, cakes, named items.
- Each meal heals **6 %** of its health and makes it 5 % bigger, up to five times.
- **Food on the ground comes first.** It goes for a food item within 10 blocks before it goes for you, whoever threw it.

| Attack | Timing | Lock | Range, shape | Damage | What you see | How to dodge |
|---|---|---|---|---|---|---|
| Gulp `gulp` | 16/5/16 | 12 | Short lunge, 3.5, 1.4 wide | D4 + a meal | Jaw drops open, tongue rolls out | Sidestep. A shield saves dinner and you |
| Belly flop `flop` | 26/3/26 | 20 | Hops 5 blocks, lands in radius 3 | D8, throws you 0.8 | Squats, wobbles, looks up | Walk out of the shadow it throws |
| Inhale `inhale` (every 12 s) | 20/40/20 | - | Cone, 8 long, 50 degrees. Pulls players at 0.05 b/t each tick and items at 0.12, ends in a bite within 2 | D6 + a meal | Plants its feet, chest swells, dust streams in | Get behind it or behind a block. Or drop something rotten in |
| Belch `belch` (after 3 meals) | 14/20/16 | 10 | Cone, 5 long, 60 degrees | D3, Weakness I 3 s | Cheeks puff, goes green round the mouth | Go to its side |

**The trick: spoil its dinner.**
1. Tag `glutton_spoils`: rotten flesh, spider eye, poisonous potato, pufferfish, raw chicken, suspicious stew, fermented spider eye.
2. **Any way it eats one counts:** dropped in front of it, sucked in, or bitten from your hotbar. Spoiled food counts as food, so if it is the most filling thing in your hotbar, that is what it bites off. A hotbar with nothing but rotten flesh is a trap.
3. **Sick for 100 t:** staggers, retches, doesn't attack, damage taken **x2**, and coughs up the last meal's size.
4. It is wary for 200 t: it ignores spoiled food on the ground, but not in an inhale.
5. A splash potion of Poison makes it sick for 60 t.

**If you ignore it:** empty your hotbar of food. No meals, no healing, just a big dog.

**Low health.** Under 30 % it is starving: it chases food for everything it is worth (speed 5.0) and ignores you for up to 100 t while there is some about. Throw bread one way, hit it from the other, but each loaf it reaches heals it.

**Drops.** 1 to 3 bones, 1 to 3 of what it ate last, a name tag at 5 %.

**Edge cases.** Creative players' food is ignored. Offhand counts as hotbar. Water: it paddles, floats and can't flop. Pillar: it inhales: the pull works upward too, at half strength. Shulker boxes and bundles are never opened. Dropped food for animals: it takes it. Several players: it goes for the one with the best hotbar. Doors: too fat. Answer to unreachable: sits, whines, eats what you throw, leaves.

---
## 14. The Binders

People in iron masks who want every beast locked in a book. All three share a body: player-sized (0.6 x 1.95), long coat, chain belt, a flat iron mask with one straight slit and no mouth.
- Shared palette: coat `#2E2A33`, `#433D4A`, trim `#8A2F2F`; mask `#6C7074`, `#9BA1A5`; slit `#F2D27A` (emissive); chains `#4A4E52`; paper `#E9DFC4`.
- Shared sound: idle `entity.vindicator.ambient` 0.6 behind the mask, `block.chain.step` when walking, hurt `entity.vindicator.hurt` 0.7 + `block.chain.hit`, death `entity.vindicator.death` 0.7 + `item.armor.equip_chain`.
- **Rank** I to V uses the level tables in section 1. Normal world camps: rank I to III by distance. Bookwild: III to V.
- They fight wild beasts on sight, but not each other. Villagers fear them. They open doors.
- Their patrols come only from camps, fortresses and Bookwild spawns. At most 4 near one player.
- They can't be caught, and no curse or beast can be pulled from them by Goldwing theft except the Warden's mace, which never drops that way.

**Camp** (code-built, 13x13, on fairly flat ground, `spellbeasts:binder_camp`): two grey tents, a campfire, a barrel with loot, a **cage** 3x3x3 of iron bars holding a beast (rank level), and 1 Catcher, 1 Warden, and a Scribe from rank II. Break the bars or hit the cage's lock (10 HP) and the beast fights the Binders for 20 s, then you.

### 14a. Catcher (`binder_catcher`)

**The fight in a line:** a thief of powers. Count the chains, don't let him touch you three times.

**Look.** The thin one. No weapon: an open book 8x10x3 on a chain in the right hand, five more swinging from the belt, hood up. From 30 blocks: books flapping round a figure like crows.

| | I | II | III | IV | V |
|---|---|---|---|---|---|
| Health | 30 | 38 | 45 | 54 | 65 |

Speed 5.0 b/s. Keeps moving sideways, darts in and out.

| Attack | Timing | Lock | Range, shape | Damage | What you see | How to dodge |
|---|---|---|---|---|---|---|
| Book slap `slap` | 14/4/16 | 10 | 90 degrees, 2.5 | D3 + 1 chain | Book swings back, pages open | Step back or block: **a blocked slap adds no chain** |
| Chain throw `chain` (6 to 12 away) | 20/10/20 | 14 | A line of 12 blocks at 1.2 b/t, 0.6 wide | D2, pulls you 5 blocks, no chain mark | Chain whirls overhead | Sidestep. It misses and he is open for the 20 t |
| Smoke step `smoke` (after he is hit twice in 40 t) | 12/6/20 | - | Vanishes and appears 6 blocks to the side | - | Pulls his coat round him | Watch where the paper scraps drift |

**The trick: three chains.**
1. Each slap puts a chain link round your held item: shown as 1, 2, 3 links over the hotbar and a rattle that gets louder.
2. **Every hit you land on him takes one link off.** Links fall off by themselves 200 t after the last.
3. The third link pulls out your **strongest beast** (held item first, else your strongest worn piece) into his book. `block.vault.insert_item` + the beast's cry, and you see it dragged across.
4. He runs: 5.6 b/s for 400 t, trailing its colour, then turns and fights with that beast's colour on the book.
5. **Kill him and the book drops** as a `beast_book` at the same level. An Elder stays an Elder in that book.
A Catcher who carries a book never disappears, is saved with the world and has a set of tracks leading to him at night. If he is removed by other means, the beast goes back to its owner's inventory as a book at the next login.

**If you have no beasts:** the third link instead gives Weakness I for 10 s.
**Low health:** under 30 % he throws an empty book as a decoy that flaps at you (1 HP, 100 t) and backs off.
**Drops:** 1 to 2 books, 0 to 1 chained book, 0 to 2 amethyst shards.
**Edge cases:** unreachable: chain throw also pulls you off pillars. Water: wades, chain goes half as far. Curses can be pulled out too, which is one more way to lose a Clinger. Several players: links are counted for each player and item.

### 14b. Warden-Binder (`binder_warden`)

(Always called "Binder Guard" in the game text, so nobody mixes him up with the vanilla Warden. The id stays.)

**The fight in a line:** a closed door with a hammer. Open it.

**Look.** The wide one, scaled 1.15. A tall shield 14x24x2 made from a book cover with an iron clasp, a mace, shoulder plates 7x5x7. From 30 blocks: a book standing on legs.

| | I | II | III | IV | V |
|---|---|---|---|---|---|
| Health | 44 | 55 | 66 | 79 | 95 |

Armour 8. Speed 3.0 b/s behind the shield, 4.3 without.

| Attack | Timing | Lock | Range, shape | Damage | What you see | How to dodge |
|---|---|---|---|---|---|---|
| Shield shove `shove` (within 2.5) | 14/4/12 | 10 | 90 degrees, 2.5 | D3, throws you 1.4 | Shield pulls in to the chest | Step back or round |
| Leaping smash `smash` (3 to 8 away, every 6 s) | 22/10/34 | 18 | Leaps up to 8, lands in radius 2.5 | D8 | Bends his knees, mace behind him, shield drops | Walk through under him. **His shield is down for the 34 t** |
| Mace swing `swing` (shield broken) | 14/5/14 | 10 | 110 degrees, 3 | D6 | Two hands, over the shoulder | Step back |

**The trick: get round the shield.** Raised, it stops everything from the front 130 degrees (sparks, `item.shield.block`). Ways past:
- hit him in the 34 t after a smash (x1.5);
- an axe hit on the shield (fully charged): **shield down for 100 t**;
- come from behind: he turns 5 degrees a tick, so one player can circle him, two make it easy;
- arrows from two sides.

**If you ignore it:** wait for each smash.
**Low health:** under 35 % he throws the shield at you (16/14/20, line of 14 at 1.0 b/t, D5), then fights two-handed and faster.
**Drops:** 1 to 3 iron ingots, 3 % chance of his shield. Never the mace.
**Edge cases:** guards the Scribe if one is within 12, standing between you. Unreachable: holds the shield up and backs out of range. Water: can't leap. Low ceiling: the leap turns into a run of 5 blocks with the same timing.

### 14c. Scribe (`binder_scribe`)

**The fight in a line:** he writes, you erase. Knock his own ink back at him.

**Look.** The bent one, with a writing desk 14x10x6 strapped to the front, a quill as long as an arm (1x1x16) and ink-black gloves. From 30 blocks: a hunched shape and a white feather.

| | I | II | III | IV | V |
|---|---|---|---|---|---|
| Health | 24 | 30 | 36 | 43 | 52 |

Speed 3.9 b/s. Keeps 10 to 16 away.

| Attack | Timing | Lock | Range, shape | Damage | What you see | How to dodge |
|---|---|---|---|---|---|---|
| Ink shot `ink` (every 60 t) | 18/up to 30/14 | 14 | A black ball 0.6 b/t, 24 blocks | D3, Blindness 40 t | Dips the quill, flicks it | Sidestep, shield, or **hit it back** like a ghast's fireball |
| Blot `blot` (every 8 s) | 24/100/14 | 0 | A puddle, radius 2.5, under you | D1 every 20 t, Slowness II | A dark round stain spreads for 24 t before it bites | Walk off |
| Page ward `ward` (allies within 12, every 15 s) | 30/6/20 | - | Pages circle an ally: half damage for 6 s | - | Writes fast, pages rise off the desk | Any hit of 2 HP or more stops it |

**The trick:** an ink ball hit back at him blinds him: **stunned 80 t**, wiping his mask, damage taken **x2**.
**If you ignore it:** run him down. He is weak in the open. He steps back (12/6/20, 5 blocks) at most every 100 t.
**Low health:** under 40 % he tears out a page and reads it: three ink shots in a fan, 20 t wind-up, 35 degrees apart by 17.
**Drops:** 1 to 3 ink sacs, 1 to 3 paper, 0 to 1 enchanted book of level I to II.
**Edge cases:** no line of sight: he walks to find one. Unreachable players are his favourite: his shots go up 16. Water washes a blot away in half the time.

---

## 15. Fortresses and the Keymaster

Each of the four fortresses has a gate, 6 to 10 room pieces (13x13 or 13x26, 8 high), the **Key Hall** and the Elder's arena behind it. A key door 5x5 of runesilver-edged bookcases stops everyone until the key turns in it. Beside every arena door: a lit campfire (to heat a weapon), a barrel with 8 bread and 4 water bottles, and a `return_shelf` (see 16).

**Where they stand** in the Bookwild: Old Cinder's in the `shelf_cliffs`, Grandmother Shell's in the `ink_fen`, the Quiet One's in the `paper_forest`, Long Thunder's on top of the `shelf_cliffs`, at least 32 blocks above the ground around it. At least 400 blocks apart.

**The key** (`elder_key_cinder`, `_shell`, `_quiet`, `_thunder`) isn't used up at the door. When its Elder dies while you carry it, or you touch the dead Elder's lectern with it, it wakes and glows. Four woken keys open the Blank Page.

### Keymaster (`keymaster`)

**The fight in a line:** your own power, fighting you.

**Look.** Gaunt and too tall: 0.9 wide, 3.0 tall. An iron mask shaped like a keyhole plate, a ring 14x14x1 of long keys behind the head like a sun, six arms' length of chain, coat split into four tails 5x18x1. In the fortress's colour: Cinder `#C4502A`, Shell `#7F8C6A`, Quiet `#8E82B8`, Thunder `#5FA8D0`. Metal `#B08D3C`, `#D9B95C`, coat `#1F1C24`. From 30 blocks: a black figure with a halo of keys.

**Sound.** Idle keys: `block.chain.hit` 1.6 + `block.amethyst_block.step`. Voice `entity.illusioner.ambient` 0.5. Turning the key `block.vault.activate` 0.5 + `block.iron_door.open` 0.5. Hurt `entity.illusioner.hurt` 0.6.

**Where.** Key Hall, 21x21, 9 high, four square pillars 3x3 at (+-6, +-6), doors shut while he fights. Health **140** at every fortress. Boss bar. Damage plain numbers, Normal. Speed 3.6 b/s, gliding.

| Attack | Timing | Lock | Range, shape | Damage | What you see | How to dodge |
|---|---|---|---|---|---|---|
| Key fan `fan` | 16/2/16 | 12 | 5 keys, 60 degree fan, 0.9 b/t, 18 blocks | 6 each, at most 2 hit | Five keys lift off the ring and turn to you | Between two keys or behind a pillar |
| Chain sweep `sweep` | 20/14/18 | 0 | Full circle, 5.5, **ankle high** | 8, pulls you in 2 | Chain hits the floor and starts to drag | Jump as it comes round, or stand further off |
| Lock `lock` (every 9 s) | 26/40/12 | 16 | A 3x3 square under you: bars rise round it | 4, held for 40 t, he follows with the fan | A keyhole glows on the floor | Leave the square. If caught: 8 HP to a bar breaks it |
| **Turnkey** `turnkey` (at 75, 50 and 25 % health) | 50/20/0 | - | The item you hold, within 24 and in sight | - | A great key appears at your weapon and turns three times, with three clicks | Can't be dodged. You choose what you hold, and may switch until tick 40 |

**The trick: Turnkey.**
1. He takes the **strongest beast** in the item in your main hand and sets it on you. That item is dimmed and holds nothing meanwhile.
2. The beast is a normal one of its type and level with **60 % health** and no pack, herd or nest (Goldwing steals nothing and stays under the roof).
3. He hangs in chains above the hall: he can't be hurt and only throws the key fan every 5 s.
4. **Only the item it came from does full damage to it.** Everything else does a quarter. A bow, crossbow or trident counts by its projectiles.
5. Beaten, it **jumps back into the item**. No heat needed. That item then does +25 % damage for 30 s.
6. He falls: **stunned 100 t**, damage taken x1.5.
7. If it takes longer than 60 s he comes down, the beast stays out, and both fight you.

**No beast in your hand:** he pulls out a grey *kin* of the fortress's own beast at level III, and any weapon hurts it. So an empty hand is never a way to cheat.
**Tools, armour and curses** follow the same rule. A shield counts as an item, but then only a full hit with an empty main hand and that shield up counts as "its" damage: allow any weapon in that case.
**Beasts never get lost.** If the item is gone, broken, dropped or in another hand when the beast is beaten, or if the server stops, the beast goes to its owner as a `beast_book`, at once or at the next login. If the player dies, the beast goes into the item where it dropped, and breaks out from there by the normal rule, outside the hall door.
**Phases:** under 50 % the sweep comes twice, the second time the other way. Under 25 % two locks at once.
**Drops:** the key (one for each player who fought), 2 to 4 runesilver ingots, 1 to 2 chained books.
**Edge cases:** several players: Turnkey takes from the one who did most damage since the last one. Everyone's hits follow rule 4 except that player's item. Leaving the hall for 10 s resets him to full health and gives every beast back. Pillaring: the fan and the chain reach 7 up.

---

## 16. Rules for all bosses

- **Waking.** Turn the key in the arena door, walk in, and the boss wakes when a player is 8 blocks inside. The door shuts 60 t later with a clang, open again from the inside only by a boss reset. In Peaceful the key says "Nothing stirs in a peaceful world."
- **Damage** is in plain HP on Normal, before armour, scaled by difficulty like other mobs.
- **More players:** +50 % health each, up to +150 %. Rests between attacks get 10 % shorter each, up to 30 %.
- **Phases.** At 66 % and 33 % (Hundredhide 70 and 35) health stops at the line, extra damage is lost, and a change of 60 t follows in which the boss can't be hurt or hurt anyone.
- **One window can't skip a phase:** at most 20 % of full health lost in one vulnerable window.
- **Before waking** each boss can be seen through the door: Old Cinder asleep as a heap of embers, Grandmother Shell as a mossy hill that breathes, the Quiet One as a pattern on the dome, Long Thunder on one leg on the parapet. They don't react to anything until woken.
- **Death:** 60 t. It sinks down, its trick's sign fades last (embers, moss, eye spots, sparks), and the drops appear at the arena's middle. A hot kill also draws a 40 t ribbon of its colour into the weapon.
- **Movement:** bosses ignore knockback, slowing and every status effect. They step over 1.5 blocks and never leave the arena.
- **Arena blocks can't be broken or placed on** by anyone, in survival, while the boss is alive (`arena_seal` area check). Exceptions are named. No pillars, no holes.
- **Water, ender pearls and elytra** work inside. Nothing lets you leave.
- **You die:** gear drops as usual, then the `return_shelf` by the door gathers it within 20 t and keeps it for you alone. The breakout beast sleeps in front of the shelf until you come back, and wakes when you are within 6. The boss doesn't wait on your gear.
- **Reset:** no living player inside for 10 s: health full, arena rebuilt, door open.
- **Catching it.** Only a hot item takes the Elder. A cold kill still gives the hammer and everything else. The campfire is outside the door, and each arena has one brazier inside that heats like a campfire.
- **Again.** After its first death, an Elder can be woken again, as often as you like, with a new offering at its lectern each time: 8 essence of its beast and 2 runesilver ingots. It drops a hammer again.
- **Drops for every Elder:** its hammer, 16 essence, 4 to 8 runesilver ingots, 500 experience.
- **Multipart bodies:** hit parts are child entities in the way of the ender dragon's. Never one giant hitbox.
- **Attack choice:** never the same attack three times running, and at least 20 t between two attacks.

---

## 17. Old Cinder

The First Emberwolf. **The fight in a line:** a house on fire that hunts you round four water tanks.

**Look.** 3.6 wide, 4.8 tall at the shoulder, 8 long.
- Parts: body 52x44x86, chest ruff 60x54x34, head 34x30x34, snout 18x16x24 with an open jaw 16x5x22, ears 8x18x5, one broken; legs 13x46x13 with paws 17x7x19, tail 12x12x56 in three pieces, mane of eight flame planes 48x40. Ribs show as glowing slots along the flanks.
- Palette: slag `#1C1715`, `#2F2622`, `#463831`; cracks `#FF5A14`, `#FFB13D`; mane by phase: orange `#FF7A1F`, yellow `#FFC94A`, white `#FFF6DA`; eyes `#FFF0A0`.
- Soaked: black, smaller by 5 %, streaming with steam, mane gone. You see the old, thin animal under it.
- Parts to hit: head, body, back legs.

**Sound.** Steps `entity.ravager.step` 0.5. Breath `block.blastfurnace.fire_crackle` 0.5 loop. Howl `entity.wolf.ambient` 0.3 + `entity.ender_dragon.growl` 0.6. Soaked `block.lava.extinguish` 0.5 + `entity.wolf.whine` 0.35. Music cue: a low, quick drum from `block.note_block.basedrum`, faster in each phase.

**Health 320.** Speed 4.4 b/s, 5.4 in phase 3. **Dry:** damage taken x0.3, and melee attackers within 2.5 catch fire for 3 s. **Soaked:** x2, no fire at all.

**Arena: the Boiler.** 41x41, 16 high, blackstone and deepslate tile.
- Four copper **tanks** 5x5x3, bottom at height 9, centres at (+-12, +-12), each hung on four chains, a glass strip showing how full.
- A **winch** (`tank_winch`) at (+-18, +-18) on the floor beside each. Using it takes 20 t of holding.
- Under each tank a **drain** 7x7 of iron-grate look, so everyone sees where water will fall.
- Four pillars 3x3x7 at (+-6, 0) and (0, +-6): cover from breath.
- Eight floor **grates** 3 wide and 41 long, running north to south with 2 block gaps.
- Brazier at the south wall.

**The trick: tip a tank over it.**
1. Winch, or an arrow or trident at the tank: it tips after **10 t**, and water falls on the 7x7 drain for **40 t**. (Shown by particles and a falling water model, no fluid blocks.)
2. If Cinder's body centre is within 3.5 of the drain's centre while it falls: **soaked for 160 t**. It staggers for the first 30 t.
3. Soaked, it attacks only with lunge, slam and tail, with 6 t longer wind-ups.
4. The tank fills again in **900 t**. After it dries it can't be soaked for 100 t.
5. Players under the water are put out, and their hot weapon cools by 60 s.

| Attack | Phases | Timing | Lock | Range, shape | Damage | What you see | How to dodge |
|---|---|---|---|---|---|---|---|
| Great lunge `lunge` | all | 18/14/26 | 14 | Leap of up to 16, lands in radius 3 | 14 | Sinks to its elbows, mane flares | Run under or sideways. Stand on the far side of a drain and it lands on it |
| Paw slam `slam` | all | 16/4/16 | 10 | 110 degrees in front, 5 | 12 | Paw lifts over its head | Go for the back legs |
| Tail brand `tail` | all | 14/7/14 | 8 | 140 degrees behind, 6 | 9 | Tail curls high | Duck in close or stay out |
| Ember breath `breath` | all | 26/50/24 | slow turn 1.5 degrees a tick | Cone, 14 long, 40 degrees | 4 every 10 t + burn | Chest swells and glows, throat lights | Behind a pillar, or run round faster than it turns |
| Grates `grates` | 2, 3 | 30/50/0 | 0 | Every second grate strip burns | 5 every 10 t + burn | Those strips glow dull red, then orange | Stand on the strips between |
| Call the pack `call` | 2 (at 66 and 50 %) | 40/0/20 | - | 3 packmates at level III. They hold no power and die with the phase | - | A long howl | Tanks put them out too |
| Wildfire run `wildfire` | 3 | 28/80/40 | 20 | Runs once round the wall at 0.6 b/t, then straight through the middle, leaving fire 3 wide for 100 t | 14 | Backs up to the wall, claws screech | Middle while it circles, wall when it turns in. The last leg always crosses a drain |

**Phase 1 (100 to 66).** Learn the tanks. One attack every 60 t.
**Phase 2 (66 to 33).** It snaps at winches: any winch it hits by slam or lunge glows and can't be used for 400 t. Shoot the tank or lead it elsewhere. Every 50 t.
**Phase 3 (33 to 0).** White fire. One tank soaks it only for 80 t. A **second** within those 80 t gives the full 160. All tanks fill at once at the start.
**If you ignore the trick:** x0.3 by arrows. About four times as long.
**Edge cases.** Splash bottles hiss off, 1 HP of damage. Buckets can't be emptied here. Fire Resistance helps against burns, not blows. If all tanks are empty, the one furthest from Cinder fills three times as fast.

---

## 18. Grandmother Shell

The First Anvilback. **The fight in a line:** move a mountain onto a scale, then climb it.

**Look.** 7 wide, 6.5 tall, 10 long. A hill with a ruined little library on it.
- Parts: shell base 104x34x140, dome 88x30x116, crown with crooked bookcases and a dead tree 40x36x30, head 34x28x40 with a beard of moss planes, neck 26x24x26, legs 30x34x30, tail 14x12x30. Belly plate 90x8x120 with a heart seam 24x28x3 (emissive when open).
- Palette: stone `#4A4F4C`, `#636A64`, `#7F8878`; moss `#6E7F45`, `#8E9A78`; skin `#6E6248`, `#8C7D5C`; belly `#E3C28A`; heart `#E0653F`; eyes `#F0B040`, kind and tired.

**Sound.** Step `entity.warden.step` 0.5 + `block.stone.fall` 0.5. Voice `entity.sniffer.idle` 0.4 + `entity.ravager.ambient` 0.35. Plate `block.piston.extend` 0.5 + `block.anvil.land` 0.4. Heart hit `block.bell.use` 0.6. Music cue: slow `block.note_block.didgeridoo`.

**Health 360.** Speed 1.7 b/s, turns 2.5 degrees a tick. Shell x0.05, head x0.25, heart **x1.5**, belly round the heart x0.5.

**Arena: the Weighing Hall.** Round, 47 across, 20 high, smooth sandstone and bronze-coloured copper.
- Four **plates** 7x7 at north, east, south and west, centres 14 from the middle, slightly sunk.
- Over each plate two **chain columns** waiting in the ceiling.
- Four stone blocks 3x3x4 at the diagonals, 16 out: cover from boulders, breakable by her only.
- Brazier at the south-west wall.

**The trick: weigh her, then climb.**
1. She follows the nearest player. When her body centre is within **2.5** of a plate's centre, the plate clicks, sinks and shakes for **20 t**.
2. Its counterweight shoots up under her front feet: she **rears for 140 t**, legs waving.
3. The two chain columns drop on either side of the heart. Climb them: the heart sits **4.5 blocks up**, and is in reach from the chains between 3 and 6 up. Arrows and tridents reach it too.
4. In the last **24 t** she sways and creaks, then falls on her front: 16 in radius 6. Jump off and run.
5. That plate stays down for 600 t.

| Attack | Phases | Timing | Lock | Range, shape | Damage | What you see | How to dodge |
|---|---|---|---|---|---|---|---|
| Great stamp `stamp` | all | 36/32/28 | - | Ring running out 16 blocks at 0.5 b/t, 1 high | 14, up 0.8 | One front leg rises slowly | Jump the ring |
| Head sweep `sweep` | all | 18/8/18 | 12 | 160 degrees in front, 7 | 11, throws you 1.6 | Head swings far to one side | Close in to the shell on that side |
| Plough `plough` | all | 32/up to 60/30 | 24 | Straight, 0.45 b/t, 7 wide, to the wall | 15 | Head tucks under the rim like a shovel | Step out of the lane. She stops at once on a plate |
| Boulders `boulders` | all | 24/50/16 | each 12 t before | 5 stones roll out one after another, 0.6 b/t, 1.5 wide | 9 | Shell shakes, stones rattle loose from the crown | Move across, or behind a block |
| Dust cough `cough` | 2, 3 | 20/24/16 | 14 | Cone, 9 long, 60 degrees | 4, Slowness II 3 s | Cheeks swell, dust at the nose | Go to the side |
| Heavy steps `heavy` | 3 | 24/160/0 | - | For 160 t each step sends a ring of 5 blocks | 5 | All four feet lift and thump once | Keep 6 away and keep jumping if you can't |

**Phase 1 (100 to 66).** She walks over any plate. Two good rearings end it, three if you are slow on the chains.
**Phase 2 (66 to 33).** She has learned: walking, she goes round the plates. Only the **plough** still takes her onto one. Stand so that a plate lies between you and her.
**Phase 3 (33 to 0).** The crown breaks and falls off (visible rubble, 40 t warning), leaving a crack on top. She rears for only 100 t, but from the chains you can now jump onto her back and hit the **crack** too: x0.75, for as long as you can stay on. She shakes you off with a 24 t wobble, 3 damage and a throw, every 120 t.
**If you ignore the trick:** the head at x0.25. Possible, dreadful.
**Edge cases.** Standing on her outside phase 3: the shell counts as a moving floor; she shakes after 60 t. Riding her on foot uses the shulker way of moving players; if that proves shaky, simply slide them off in phases 1 and 2. If a player hides so she can't plough for 300 t, she walks onto a plate by herself. Two players on the chains: fine.

---

## 19. The Quiet One

The First Hushmoth. **The fight in a line:** a dark, silent room and six bells.

**Look.** Body 2.2 wide, 3.4 long, wingspan 10.
- Parts: body 26x26x54, ruff 36x24x18, head 18x16x16, feathered antennae 26x1x10 each, six legs 2x22x2, upper wings 72x1x44 in two hinged halves, lower wings 46x1x34 with long torn tails.
- Palette: pale dust `#B8B2C4`, `#D6D1DD`, `#EFECEF`; wing pattern of a face with closed eyes in `#3A3350` that **opens** `#A79BC9` when it is revealed; eyes `#0E0B14`.
- Hidden: drawn at 8 % with dust falling under it.

**Sound.** None, by design. For players inside, everything is at 10 % volume except the bells, heartbeats and its attack signs. Bells `block.bell.use` + `block.bell.resonate`. Revealed `entity.phantom.death` 0.5. Hurt `entity.allay.hurt` 0.3. No music: only a slow `entity.warden.heartbeat` that quickens in each phase.

**Health 300.** Flies at 5.5 b/s, 2 to 6 up. **Hidden:** damage taken x0.25, homing and area effects can't find it. **Revealed:** x1.5.

**Arena: the Reading Room.** Round, 43 across, dome 14 high, dark oak, bookshelves and grey wool.
- Six **bells** on posts at 3 high, on a circle of 15, one each 60 degrees. Ring by hand, hit, arrow or trident.
- Three book towers 5x5x8 on a circle of 8, for cover.
- Candles in three thirds of the room: the only light.
- Brazier by the south wall, in every third's reach.

**The trick: bells.**
1. A bell shows the Quiet One if it is within **18** of that bell: **revealed 100 t**. For the first 30 it drops to 1.5 above the floor and can't attack.
2. That bell is then dumb for **300 t** (it sways without a sound, a grey cloth pattern on it).
3. If it wasn't in reach, the bell is spent all the same. So first find out where it is: dust falling, a candle that dips, heartbeats from one side.
4. Unlike its children, it **doesn't freeze** when watched.

| Attack | Phases | Timing | Lock | Range, shape | Damage | What you see | How to dodge |
|---|---|---|---|---|---|---|---|
| Dust line `dustline` | all | 22/16/24 | 14 | Swoops along a line of 24, 4 wide | 13 | A line of dust drifts down to the floor along its path | Step out of the line |
| Kiss `kiss` | all | 24/3/20 | - | Behind you, 3 | 12, Darkness 3 s | Two heartbeats, screen edge pales | **Turn round** and it breaks off, dropping visible dust for 40 t |
| Snuff `snuff` | all | 30/up to 400/16 | 0 | Puts out one third of the candles. In that dark: small moths bite | 2 every 20 t | Flames lean over, one after another | Leave that third. Ringing its bell lights it again |
| Scale spiral `spiral` | all | 26/90/24 | - | Three arms of dust, 16 long, turning 1.5 degrees a tick | 5 a touch, once every 15 t | Hangs in the middle, wings open, dust curls | Walk with the turn, or behind a tower |
| Wing beat `beat` | 2, 3 | 18/6/20 | - | Radius 7, pushes 1.5 | 6 | Both wings up, the wool ripples | Get out or behind a tower |
| Silk `silk` | 2, 3 | 40/20/20 | 0 | Flies to a ready bell and wraps it | - | A thread runs from it to a bell | 10 HP stops it. A wrapped bell needs 3 hits to free |
| False moths `false` | 3 | 20/0/16 | - | 3 false ones, 1 HP, each does one dust line | 6 | Three more shadows. **Their wing-eyes stay shut** | One ring clears all within 18 |

**Phase 1 (100 to 66).** One attack every 60 t.
**Phase 2 (66 to 33).** Silk. Now two bells at most are wrapped at a time.
**Phase 3 (33 to 0). The peal:** a single bell reveals it for only 60 t. **Three different bells within 160 t**, wherever it is, bring it down: **on the floor for 160 t, x2**. Bells rest only 200 t now.
**If you ignore the trick:** hit it at x0.25, or in the recovery after a dust line, when it shows itself for the 24 t (x0.6).
**Edge cases.** Hearing isn't needed: every sound sign has a picture and a subtitle. Bells rung while it is in a phase change aren't spent. If all six are spent, the bell nearest to the players wakes after 100 t. Glowing arrows show its outline, but it still counts as hidden.

---

## 20. Long Thunder

The First Stormheron. **The fight in a line:** remember the song, then play it on the rods.

**Look.** 2.4 wide, 7.5 tall standing, wingspan 14.
- Parts: body 30x28x52, neck of five pieces 9x18x9, head 14x12x18, beak 5x5x36, crest of seven quills 2x2x34 like a comb of lightning rods, legs 5x58x5 with knees, feet 18x2x18, wings of three sections 38x3x34, 40x2x28, 34x1x20.
- Palette: storm `#2E3A4F`, `#465872`, `#6B82A0`; belly `#C9D8E2`; quills and wing bars `#6FC7F2`, white `#F2FCFF` when charged; beak `#D9A62E`; eyes `#FFFFFF`.

**Sound.** Voice `entity.llama.ambient` 0.3 + `item.trident.thunder` 0.5. Wing beat `entity.ender_dragon.flap` 0.8. Clouds: `block.note_block.bell`, one note for each rod (F#, A, B, C#, E). Fall `entity.lightning_bolt.thunder` 0.6 + `block.anvil.fall` 0.4. Music cue: the wind, and those five notes.

**Health 340.** Flying (8 up, 6.5 b/s): damage taken x0.3. Standing on the roof: x0.5. **Fallen: x2.**

**Arena: the Lightning Court.** The open roof of a tower, 45x45, with a wall 4 high all round and invisible barriers above it to 24. Copper and dark prismarine.
- Five **rods** (`sky_rod`) on a circle of 15, each with its own colour band and note: red `#D9534A`, yellow `#F2C94C`, green `#6FCB6A`, blue `#4F8FE0`, violet `#A06FD9`. Down, a rod is a copper plate in the floor. Raised, it stands 4 high.
- Over each, 14 up, hangs a small **cloud** with the same band of colour and a mark (one to five dots), so colour isn't the only sign.
- Four low walls 5x1x2 on a circle of 8.
- Brazier under a little roof at the south wall.

**The trick: the song.**
1. Every 500 t (first after 200) it flies up, and the clouds light one after another: **3, 4, 5** lights in phases 1, 2, 3. Each 20 t, with its note. In phase 3 one rod may come twice.
2. You have **240, 280, 320 t** to use the rods in the **same order**. A touch raises a rod with its note. It attacks meanwhile, but only with volley and gale.
3. **Right:** all rods hum, one bolt runs through them into the bird. It **falls: stunned 160 t**, near the last rod.
4. **Wrong:** that rod spits sparks (6 in radius 3), all rods drop, and the song is shown **once more** with 200 t on the clock. Wrong again: it is lost until the next.
5. Several players can share the rods. In phase 3 with one player, the time counts only while no attack is winding up.

| Attack | Phases | Timing | Lock | Range, shape | Damage | What you see | How to dodge |
|---|---|---|---|---|---|---|---|
| Volley `volley` | all | 30/1/16 | 10 | 3 rings, radius 2: one on you, two at your sides | 12 each | Rings fill inward | Forwards or back, not sideways |
| Spear dive `dive` | all | 24/12/50 | 18 | From the air, 18 long, 2 wide. The beak sticks in the floor | 15 | Folds up, beak glows, a thin line on the floor | Step aside, then hit it for the 50 t (standing: x0.5) |
| Gale `gale` | all | 20/40/16 | 10 | A push over half the roof, 0.06 b/t each tick | 3 at the wall | Wings open, puddles run one way | Behind a low wall, or walk against it |
| Spokes `spokes` | 2, 3 | 28/60/20 | 0 | 6 lines from the middle to the wall, 1.5 wide, then turned by 30 degrees 30 t later | 11 | Thin lines crackle on the floor | Stand between, take one step at the change |
| Wet roof `wet` | 2, 3 | 40/300/0 | 0 | Rain fills 5 shallow puddles, 6 across. Any bolt in one hits all of it | half the bolt | Rain, puddles spread | Stay on dry copper |
| Ball lightning `orbs` | 3 | 24/160/20 | - | 3 balls, 0.22 b/t, follow the nearest player | 9 in radius 2 | Gathers sparks between its quills | Lead one past a raised rod: it is swallowed, and hits the bird for 10 |

**Phase 1 (100 to 66).** Mostly on foot, stalking, 3.6 b/s. **Phase 2 (66 to 33).** Half its time in the air. **Phase 3 (33 to 0).** In the air, down only for the dive. Its crest burns white.
**If you ignore the trick:** hit it after each dive.
**Edge cases.** Hiding under the brazier's roof: volleys can't reach, so it lands and spears under it. Vanilla lightning rods placed before the fight can't be: the arena is sealed. Stormheron helmet or lightning immunity: volley still hurts for half, since its bolts are our own damage. Sound off: lights and dots are enough.

---

## 21. Hundredhide

The first beast. **The fight in a line:** three animals in one skin, and you must know what each can't bear.

**Look.** A patchwork of every hide there is, sewn over folded white paper. Each shape is its own model with one shared texture style. Between shapes it folds flat like a letter and opens again.
- Palette: paper `#F4F0E4`, `#DDD6C4`; ink `#14131A`; patches in the colours of all eight beasts, dulled (`#B5622F`, `#8C6E54`, `#C9A33A`, `#5F86A3`, `#6F7A64`, `#7A5E52`, `#8A82A0`, `#5F9E5C`); stitches gold `#D9B95C`; eyes, always the same in every shape: two ink rings with a gold point `#FFD96A`.
- **Wolf:** 2.6 wide, 3.4 tall, 5.5 long, blue-white paper fire `#CFE8FF`. **Tortoise:** 5 wide, 4.2 tall, 6.5 long, shell of book covers. **Heron:** 1.8 wide, 6 tall, wingspan 10, quills like pens.
- On the white plain each is one dark shape. That is the picture this fight is for.

**Sound.** Folding `item.book.page_turn` 0.4 x4 + `entity.ravager.ambient` 0.4. Voice by shape: `entity.wolf.growl` 0.4, `entity.turtle.ambient_land` 0.3, `entity.llama.angry` 0.4, always with `entity.warden.ambient` 0.6 at 0.3 volume. Hurt `item.armor.equip_leather` 0.4 + `entity.ravager.hurt` 0.5. Music cue: one long `block.note_block.didgeridoo`, joined by the tune of whichever Elder's shape it wears.

**Waking.** A ring of four lecterns in the middle of the Blank Page. Put a woken key on each. The keys are used up. The page tears from edge to edge, and it climbs out: 100 t.

**Health 600.** Phases at 70 % and 35 %.

**Arena: the Blank Page.** Round, 65 across. The paper curls up into a wall 8 high around it (code-built, taken down after). Flat and white, with:
- six **ink pools** 5x5, half a block deep, on a circle of 18 (safe for players: Slowness I);
- the four lecterns at the middle;
- a brazier at the south rim.

**Changing shape:** 40 t of folding, no damage either way. The first 20 t show the outline of what comes, so you can get where you need to be.

### Wolf (dry-paper runner). Damage taken x0.5
**Its trick: ink holds paper.** If a leap lands in an ink pool or a run crosses one, its paws stick: **stuck 80 t, x2**, black to the shoulders. That pool is dry for 400 t. Stand behind a pool and let it come.

| Attack | Timing | Lock | Range, shape | Damage | What you see | How to dodge |
|---|---|---|---|---|---|---|
| Fold-leap `w_leap` | 16/12/20 | 12 | Leap of up to 14, radius 2.5 | 13 | Crouches, creases in its legs snap shut | Sideways, late |
| Run-through `w_run` | 20/30/18 | 16 | 20 blocks at 0.7 b/t, 2.6 wide, turns once towards you halfway (12 t stop) | 11 | Low head, paper fire streams back | Step aside twice |
| Tear `w_tear` | 14/8/14 | 10 | Two bites, 100 degrees, 4 | 8 each | Jaw unfolds wider than it should | Back, back |

### Tortoise (the weight of all books). Damage taken x0.15
**Its trick: come from above.** Its stamp throws up **paper ridges**: two curved walls 3 high, 2 thick and 9 long, 7 blocks from it, with a slope at one end. They stand 240 t. Go up, and hit it while **falling at least 1.5 blocks onto its back**, with any weapon. The spine cracks: **open 100 t, x2**, flat on the ground.

| Attack | Timing | Lock | Range, shape | Damage | What you see | How to dodge |
|---|---|---|---|---|---|---|
| Page stamp `t_stamp` | 32/24/24 | - | Ring to 12 at 0.5 b/t, 1 high, ridges rise behind it | 14 | Rears up, all covers open | Jump |
| Slam shut `t_slam` | 20/4/24 | 14 | 120 degrees in front, 6 | 15 | Shell opens in front like a book | Behind it |
| Spines `t_spines` | 24/40/16 | 0 | 12 strips, 1 wide, run outward from it, 14 long, every second one first, then the others | 9 | Creases show in the floor | Between them, then one step |

### Heron (pens and thunder). Damage taken x0.4
**Its trick: its own quills.** It throws four quills that stick upright in the page for 240 t. Its line of lightning runs straight from beak to target. If a standing quill is **within 1.2 blocks of that line and nearer to it than you are**, the bolt runs up the quill and back: **stunned 80 t, x2**. Put a quill between you and it.

| Attack | Timing | Lock | Range, shape | Damage | What you see | How to dodge |
|---|---|---|---|---|---|---|
| Quills `h_quills` (always first) | 18/10/14 | 12 | 4 quills, 50 degree fan, 1.0 b/t | 7 each, at most 2 hit | Crest rises and rattles | Between them |
| Ink lightning `h_line` | 28/2/18 | 18 | Line of 30, 1.2 wide | 14 | A thin ink line draws itself to you and stops moving at 18 t | Out of the line, or a quill in it |
| Pen stab `h_stab` | 14/5/20 | 10 | Line, 6 long | 11 | Neck folds back | Sideways |

### Phases
- **Phase 1 (100 to 70).** Wolf and tortoise in turn, 600 t each, or changing 60 t after its trick has worked.
- **Phase 2 (70 to 35).** All three, 440 t each. Every change ends with a shake that throws you back 0.8 if you are within 4.
- **Phase 3 (35 to 0). Two at once.** The seams break. It wears one shape and borrows one attack from another, 360 t at a time: wolf with **ink lightning**, tortoise with **quills**, heron with **page stamp**. The trick of **both** shapes works: a wolf's leap into ink, or a quill in its lightning. All pools fill again at the start.
- **The last page (at 10 %).** 60 t of stillness, then the rim curls inward and the arena shrinks from 65 to 33 across over 400 t. The curling edge pushes and does 4. It no longer changes shape by the clock, only after a trick.

**If you ignore the tricks:** wolf at x0.5 is the shape to hit. About three times as long.
**Attack count:** nine, of which any moment offers three or four.

**Drops.** Its hammer (worth two tiers), 32 mixed essence, 8 to 16 runesilver ingots, 2000 experience. The killing weapon gains *Every hide* (POWERS.md section 16), hot or not. If the blow comes from nothing you can hold (a pet, a power, fists), the weapon in your main hand gets it. If that is empty too, the hide drops as an item to be used on one weapon.
**It ends** by folding smaller and smaller, 80 t, until it is a letter. The page stays written on: a scatter of ink pawprints that remains there for good.
**Edge cases.** Pools lost to bad luck: if fewer than two are wet, one near a player refills in 60 t. Ridges can trap no one: all have a slope, and they fall flat in 20 t if a player stands inside. A mace smash from a ridge counts as the trick and does its normal damage, limited by the 20 % rule. Elytra dives count too. Waking it again costs four keys again: 4 runesilver ingots and 8 essence each, crafted.

---

## 22. No two alike: the check

| Fight | It moves | Rhythm | It asks you to | Trick opens |
|---|---|---|---|---|
| Emberwolf | in a circle, as a group | steady turns | watch many, use water | 120 t, x1.5 |
| Razorback | in straight lines | one big rush | choose your ground, wait | 80 t, x2 |
| Goldwing | away from you | chase and pause | pursue, aim the rod | 100 t, x1.5 |
| Stormheron | keeps its distance | a beat | keep walking, place a rod | 80 t, x2 |
| Anvilback | slowly at you | long build-up | stand close, jump | 100 t, x2 |
| Quarrymole | through walls | quiet, then burst | read surfaces, light | 60 t, x2 |
| Hushmoth | behind you | yours | listen, turn | up to 50 t, x2 |
| Mending Stag | with a family, then a joust | two acts | split them up, parry | 160 t alone, x1.5 to x2 |
| Clinger | onto you | wrestle | use walls | 60 t, x2 |
| Gone Cat | unseen | stalk, pounce | read the ground | 60 t, x2 on the first hit |
| Glutton Hound | towards food | greedy | manage your hotbar | 100 t, x2 |
| Catcher | in and out | hit counts | hit back in time | - |
| Guard | behind a shield | patient | get round | 34 or 100 t |
| Scribe | away | ranged | hit shots back | 80 t, x2 |
| Keymaster | glides | duel, then your own beast | fight with one weapon | 100 t, x1.5 |
| Old Cinder | hunts | chase | lead it under tanks | 160 t, x2 |
| Grandmother Shell | crawls | slow, huge | steer, climb | 140 t, x1.5 |
| The Quiet One | unseen in the air | dark, tense | find it, spend bells well | 100 t, x1.5 |
| Long Thunder | overhead | musical | remember | 160 t, x2 |
| Hundredhide | changes | changes | know all three | 80 to 100 t, x2 |

## 23. Checks for game tests

1. Every attack has a wind-up of 12 t or more (test the data, not the eye).
2. No D-code hit exceeds 18 HP on Normal. No boss hit exceeds 16.
3. Emberwolf: splash bottle soaks for 120 t. Rain keeps it soaked. A cold-killed leader passes the lead on. A hot-killed one makes the rest flee.
4. Razorback: a 3 block run into stone doesn't stick, a 4 block run does, for 80 t. A block placed in its path counts.
5. Goldwing: the stolen item is in the nest or the beak after every way it can vanish, including `/kill` and an unloaded chunk.
6. Stormheron: a rod at 6 blocks catches the bolt, at 7 doesn't. The same rod waits 200 t.
7. Anvilback: 25 % to the belly in one rearing topples it. 24 % doesn't.
8. Quarrymole: no block has changed after a fight. A lantern in the offhand works.
9. Hushmoth: freezes within 2 t of being watched, and never for more than 50 t.
10. Stag: a goat horn at 24 blocks scatters the hinds for 160 t, and healing stops.
11. Clinger comes off at a wall, in water, and by itself at 200 t.
12. Catcher: the stolen beast is never lost: killed, unloaded, removed by command, server restart.
13. Keymaster: item dropped, broken, or its owner dead: the beast comes back each time.
14. Each boss resets fully when the last player dies, and no window takes more than 20 %.
