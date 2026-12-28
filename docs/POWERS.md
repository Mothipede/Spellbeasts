# Spellbeasts: powers

Companion to `SPEC.md` and `FIGHTS.md`. Every number here is final unless a balance pass changes it.

## 1. How to read this file

- **Seven numbers in a row** (`3/4/6/7/9/11/14`) are levels I to VII. One number means it is the same at every level.
- **HP** are health points (2 HP = 1 heart). 20 **ticks** (t) = 1 second. Distances are blocks.
- **CD** is the cooldown, counted per player, per beast, per item kind. "-" means none.
- **Fully charged** means attack cooldown progress of 0.9 or more. **Smash** is the vanilla mace smash (fell more than 1.5 blocks).
- **Hostile** means a `Monster`, or any mob currently targeting the player. Area and chain effects touch only these unless the row says otherwise. They never touch the player, their pets, team mates, villagers, iron golems, armour stands or bosses' helpers in a wall.
- **Equivalent levels** ("Fortune 4") mean: run the vanilla loot or enchantment maths as if that level were on the item.

### Hooks
The hooks from SPEC are used like this:

| Hook | When it runs |
|---|---|
| `onHit` | A melee hit by a player, **before** armour. The context allows `addFlat`, `addWeaponPercent`, `ignoreArmour`, and `after(...)` for effects that need the hit to have landed. |
| `onProjectileHit` | The same context, for an arrow, bolt or thrown trident. The projectile keeps a copy of `BoundBeasts` from the moment it was fired. |
| `onKill` | The victim died to this item or its projectile. |
| `onBlockMined` | After the player really broke the block. |
| `modifyDrops` | The list of drops from a block or mob, after vanilla enchantments. |
| `onShieldBlock` | A raised shield stopped a hit. |
| `onReel` | The rod is reeled in with a creature, or with a catch. |
| `onHurt` | The wearer is about to take damage. The context can reduce it or cancel it. |
| `wornTick` | Every 10 ticks for items in the four armour slots **and both hands**. Attribute modifiers are added and removed here, with ids `spellbeasts:<beast>_<slot>`. |

**Four small hooks this design needs on top of SPEC:**

| Hook | Why | Where it comes from |
|---|---|---|
| `modifyBreakSpeed(ctx, state, speed)` | Mining speed that depends on the block | Mixin on `PlayerEntity.getBlockBreakingSpeed`, both sides |
| `onUseBlock(ctx, hit)` | Right-clicks with hoe and axe | Fabric `UseBlockCallback` |
| `onDurabilityLoss(ctx, amount)` | Anvilback | Mixin on `ItemStack.damage` |
| `onProjectileFired(ctx, projectile)` | Pierce, extra arrow damage, silent shots | Mixin on `RangedWeaponItem.shootAll` and the trident throw |

## 2. Rules that hold everywhere

### Stacking
1. **One of each beast per item.** If the new beast is a type the item already holds:
   - higher level: it replaces the old one;
   - same level: the two become one, a level higher, up to V (as two equal books do in an anvil);
   - lower level: it becomes essence.
2. **A full item takes nothing.** The kill counts as a cold kill. Hitting any beast with a full hot item shows "Your sword is full" on the action bar, once per fight, so nobody finds out too late.
3. **Same job as a vanilla enchantment: the stronger counts fully, the weaker counts half.** This covers Sharpness/Smite/Bane, Power, Density, Breach, Fire Aspect/Flame, Efficiency, Unbreaking, Fortune, Looting, Luck of the Sea, Lure, Piercing, Swift Sneak and Feather Falling. Halves of whole-number levels round down.
   - Example: Sharpness V (+3) with Razorback III (+2.5) gives 3 + 1.25 = +4.25.
4. **Different jobs add up freely.** Mending and the Mending Stag both work. Fire Aspect works beside the Stormheron.
5. **The same effect from two worn pieces doesn't add.** The higher level counts. Rows that share an effect say "shared".
6. **Different beasts in one item all work.** Order: flat damage, then weapon percentages (added together, not multiplied), then armour, then area and chain effects, then healing.
7. **Curses.** Each catch counts once, however many items carry that curse.

### Limits
- **Power damage starts nothing.** Everything a power deals uses the damage type `spellbeasts:beast_power` and never calls `onHit` or a pair combination. It credits the player, so `onKill` runs once for loot, but an `onKill` effect can't start another `onKill` effect.
- **One hit gains at most +20 HP** from all beasts together, before armour. A mace's vanilla fall damage is not part of this cap.
- **Weapon percentages** use only the item's own attack damage and the charge. They ignore the critical hit, Sharpness and mace fall damage.
- **At most 8 creatures** per area effect and 5 per chain.
- **Chained block breaking:** at most 4 blocks per tick and 48 per action, only in loaded chunks, only blocks the held tool can harvest. Each block costs 1 durability and 0.005 exhaustion. It stops when the tool would reach 1 durability. Sneaking turns it off.
- **Block changes** need `mobGriefing` on, and each block must pass `canPlayerModifyAt`, game mode, spawn protection and Fabric's `PlayerBlockBreakEvents.BEFORE`. The one block the player broke by hand is always theirs. Changing that block's *drops* is not a block change.
- **No power places real fire, water or lava**, and no power's explosion breaks blocks.
- **Lightning from powers** is a cosmetic bolt plus our own damage. It never lights fires, charges creepers or turns villagers into witches.
- **Against players:** half extra damage, half duration, no stun or root (Slowness II instead).
- **Against bosses and Wardens:** no stun, root, daze, blindness or item theft. Damage works in full.
- **Particles:** at most 12 per ordinary hit, 40 per area effect, 3 per worn effect every 10 ticks.

### Telling the player
- A cooldown of 5 seconds or more plays `block.amethyst_block.chime` (volume 0.3, pitch 1.6) to that player alone when it is ready.
- The tooltip lists each beast with level, one plain sentence, and its real number: "Emberwolf III: burns for 6 seconds".
- Beast colours, used for tooltips and dust particles: Emberwolf `#FF7A1F`, Razorback `#C9B79A`, Goldwing `#F5C63C`, Stormheron `#6FC7F2`, Anvilback `#8E9A78`, Quarrymole `#B98A6A`, Hushmoth `#A79BC9`, Mending Stag `#6FCB6A`, Clinger `#B7A3A0`, Gone Cat `#5F6B7A`, Glutton Hound `#C4574E`.

## 3. Emberwolf (fire)

**In short:** burn them, and burn yourself usefully.

| Item | What it does | Numbers | CD | Hook | What you notice |
|---|---|---|---|---|---|
| Sword | Sets the target alight. If a burning creature dies to the sword, the fire jumps to hostiles within 4 blocks for half as long. | Burn 3/4/6/7/9/11/14 s. Jumps to 1/1/2/2/3/4/5. | - | `onHit`, `onKill` | 8 `flame` on the target, a thin line of `small_flame` on each jump. `item.firecharge.use` 0.5, pitch 1.3 |
| Axe | Light, then crack. A fully charged hit lights the target for 4 s. If it already burns, the hit puts the fire out and deals bonus damage at once. | Bonus 3/4/5/6/7.5/9/12 | - | `onHit` | 6 `lava` and 10 `smoke`. `block.fire.extinguish` 0.8 pitch 0.8 with `entity.blaze.hurt` 0.4 |
| Mace | A smash throws out a ring of fire. | Radius 2.5/3/3.5/4/4.5/5/6, damage 2/2.5/3/3.5/4/5/6, burn 4/4/5/6/7/8/10 s | 2 s | `onHit` | Ring of 32 `flame` running outward at ground level. `entity.blaze.shoot` pitch 0.6 |
| Trident | Scalds, even under water: 1 HP every second. Works on melee and thrown hits. Out of water it burns normally for the same time. | 3/4/5/6/7/8/10 s | - | `onHit`, `onProjectileHit` | `bubble_column_up` and `cloud` around the target. `block.lava.extinguish` 0.4 pitch 1.4 |
| Bow | Burning arrows that also light campfires, candles and TNT, as Flame does. | Burn 4/5/6/8/10/12/15 s | - | `onProjectileFired`, `onProjectileHit` | Arrow trails `small_flame`. Vanilla arrow sound |
| Crossbow | The bolt bursts where it lands, on a creature or a block. | Radius 1.5/1.5/2/2/2.5/3/3.5, damage 1.5/2/3/3.5/4/5/6, burn 3 s | 1.5 s | `onProjectileHit` | 20 `flame`, 1 `explosion`. `entity.firework_rocket.blast` pitch 0.7 |
| Pickaxe | Drops come out smelted (tag `spellbeasts:pickaxe_smelts`: raw iron, gold, copper and the ores themselves). Fortune first, then smelting. Sneak to keep them raw. | Chance per drop 40/60/80/100/100/100/100 %. One extra ingot per block: 0/0/0/0/10/20/35 % | - | `modifyDrops` | 5 `flame` in the hole. `block.furnace.fire_crackle` pitch 1.3 |
| Shovel | Smelts sand to glass and clay balls to bricks. Sneak to keep them raw. | Same chance as the pickaxe, no extra item | - | `modifyDrops` | As pickaxe |
| Hoe | Breaking grass, ferns or dead bush burns off the same kind around it. Potatoes and kelp come out cooked. | Radius 1/2/2/3/3/4/4, cap 48. Cooking chance as pickaxe | - | `onBlockMined`, `modifyDrops` | Each plant gives 1 `ash` and 1 `small_flame`. `block.fire.ambient` |
| Shield | Whoever hits your shield in melee burns. | 2/3/4/5/6/7/9 s | 1 s | `onShieldBlock` | 8 `flame` on the shield face. `item.firecharge.use` pitch 1.5 |
| Fishing rod | Reeling in a creature burns it. Fish come out cooked. | Burn 2/3/4/5/6/7/9 s. Cooking chance as pickaxe | 1 s | `onReel` | `cloud` at the hook, `block.fire.extinguish` 0.3 |
| Helmet, leggings | You stop burning sooner (`burning_time`). Shared. | -15/-25/-40/-50/-60/-70/-85 % | - | `wornTick` | `smoke` when the fire goes out early |
| Chestplate | Melee attackers burn. Your bare fists set things alight too. | 2/3/4/5/6/7/9 s | 2 s | `onHurt`, `onHit` | 6 `flame` from your chest. `entity.blaze.burn` 0.4 |
| Boots | Magma blocks and campfires can't hurt you. While you are burning you run faster. | +10/15/20/25/30/35/45 % speed | - | `wornTick`, `onHurt` | `small_flame` at your heels while it works |
| Elytra | Heat lifts you. Gliding above fire, lava, magma or a lit campfire pushes you up. One downward ray every 10 ticks. | Heat found up to 8/10/12/15/18/22/28 below, +0.05/0.06/0.07/0.08/0.09/0.10/0.12 upward speed per tick, rising at most 0.6 per tick | - | `wornTick` | 2 `campfire_cosy_smoke` streaming past. `item.elytra.flying` pitch 1.3 |

**Limits.** The elytra lift ends at the listed height above the heat, so it is a boost and not endless flight.
**Vanilla.** Fire Aspect and Flame follow the half rule in seconds. A burning creature drops cooked meat as usual. Emberwolf's smelting never touches a block picked up by Silk Touch or the Hushmoth.

## 4. Razorback (sharpness)

**In short:** momentum. Run at things.

| Item | What it does | Numbers | CD | Hook | What you notice |
|---|---|---|---|---|---|
| Sword | More damage on every hit. | +1/1.5/2.5/3/3.5/4.5/6 | - | `onHit` | 4 `enchanted_hit` tinted bone. `entity.player.attack.strong` pitch 0.8 |
| Axe | Gore: a fully charged hit after sprinting 5 blocks in a row hits much harder and shoves. Other hits get half the sword bonus. | +2/3/4/5/6/7.5/10, knockback +0.5 | 3 s | `onHit` | 10 `crit`, dirt `block` particles. `entity.hoglin.attack` pitch 0.8 |
| Mace | More damage for each block fallen, counted up to 20 blocks. Not part of the +20 cap. | +0.5/1/1.75/2.25/2.75/3.25/4 per block | - | `onHit` | 12 `crit`. `item.mace.smash_ground` pitch 0.8 |
| Trident | Sword bonus on melee and throws, against everything. | As sword | - | `onHit`, `onProjectileHit` | As sword |
| Bow | Heavier arrows (added to the arrow's damage value, so a full draw gives about 3 times this). | +0.75/1.25/2.25/2.75/3.25/4/5 | - | `onProjectileFired` | Arrow trails 1 `crit` a tick. `entity.arrow.shoot` pitch 0.8 |
| Crossbow | The bolt goes through creatures and gains 10 % damage for each one it passes. | Pierces 1/2/3/4/5/6/8 | - | `onProjectileFired`, `onProjectileHit` | `sweep_attack` at each creature. `item.crossbow.hit` pitch rising 0.1 each |
| Pickaxe | Breaks hard blocks faster (hardness 3 or more: deepslate, ores, obsidian, metal). Hits as a weapon with half the sword bonus. | Mining speed +15/25/40/55/70/90/120 % | - | `modifyBreakSpeed`, `onHit` | Stone chips double. `block.deepslate.break` 0.3 pitch 0.7 |
| Shovel | Roots up food. Digging a natural grass block, podzol or mycelium may turn up a carrot, potato, beetroot, mushroom or, rarely, a truffle-sized surprise (glow berries, golden carrot at 2 % of finds). | 3/5/7/9/12/15/20 % | - | `onBlockMined` | Dirt burst. `entity.pig.ambient` 0.3 pitch 0.7 |
| Hoe | Harvests a straight line of ripe crops ahead of you. | 2/3/4/5/6/8/10 blocks | - | `onBlockMined` | Crop particles run down the row. `item.hoe.till` |
| Shield | After you block, your next melee hit within 2 s is stronger. | +2/2.5/3.5/4/5/6/8 | 3 s | `onShieldBlock`, `onHit` | Your hand sparks 2 `crit` until used. `entity.hoglin.angry` 0.4 |
| Fishing rod | Reeling yanks a creature harder and hurts it. | Damage 1/1.5/2/2.5/3/4/5, pull x1.2/1.3/1.4/1.5/1.6/1.8/2 | 1 s | `onReel` | `damage_indicator`. `entity.fishing_bobber.retrieve` pitch 0.6 |
| Helmet | Headbutt: sprinting into a hostile hits it and knocks it back. | 2/2.5/3/4/5/6/8, knockback 0.8 | 4 s | `wornTick` while sprinting | `crit` at head height. `entity.goat.ram_impact` |
| Chestplate | After a melee hit hurts you, your next melee hit within 3 s is stronger. Shares its charge with the shield: only one can be stored. | +1.5/2/2.5/3/4/5/6.5 | 4 s | `onHurt`, `onHit` | As shield |
| Leggings | After sprinting for 3 s you go faster, until you stop. | +8/11/15/18/22/26/32 % | - | `wornTick` | Dirt at your heels. `entity.hoglin.step` |
| Boots | You run straight up full blocks while sprinting (`step_height` +0.5) and are harder to knock back while sprinting. | Knockback resistance 10/20/30/40/50/65/80 % | - | `wornTick` | `block` dust on each step up |
| Elytra | Ram: gliding into a hostile at 0.8 blocks per tick or more hurts it and costs you no crash damage. | 4/5/7/8.5/10/13/16 | 3 s | `wornTick` | `explosion`, 10 `crit`. `entity.ravager.attack` |

**Limits.** Rooted grass blocks become dirt items, and grass takes time to regrow, so rooting can't be looped with placed dirt. Rooting does nothing with Silk Touch.

## 5. Goldwing (fortune)

**In short:** more loot, and it comes to you.

| Item | What it does | Numbers | CD | Hook | What you notice |
|---|---|---|---|---|---|
| Sword | More drops from kills. | Looting 1/1/2/3/4/5/6 | - | `modifyDrops` | 5 gold `dust` over the drops. `block.amethyst_block.chime` pitch 1.5 |
| Axe | Looting as the sword. Logs and leaves broken with it give extra apples and saplings. | Looting as sword. Extra item 2/3/5/6/8/10/14 % per natural leaf decayed or broken within the next 10 s, cap 6 per tree | - | `modifyDrops`, `onBlockMined` | As sword |
| Mace | Looting as the sword, and creatures killed by a smash give more experience. | +20/30/45/60/80/100/150 % | - | `onKill`, `modifyDrops` | Gold `dust` ring. `entity.experience_orb.pickup` pitch 0.8 |
| Trident | Looting as the sword. Where a thrown trident lands, loose items nearby fly to you. | Radius 2/2.5/3/4/5/6/8, 16 stacks | 1 s | `onProjectileHit`, `modifyDrops` | Gold `dust` trails. `entity.item.pickup` |
| Bow, crossbow | Looting as the sword, and drops from anything you shoot fly to you (within 48 blocks). | As sword | - | `onKill`, `modifyDrops` | As trident |
| Pickaxe, shovel, hoe | More from ores, gravel, clay, glowstone and crops: everything Fortune affects. | Fortune 1/1/2/3/4/5/6 | - | `modifyDrops` | 4 gold `dust` when it pays extra. `entity.experience_orb.pickup` 0.4 pitch 1.8 |
| Hoe, also | Ripe carrots sometimes come up golden. | 0.5/0.75/1/1.5/2/3/4 % | - | `modifyDrops` | `wax_on` sparkle |
| Shield | Keeps the arrows it stops: they go into your inventory. | 40/50/65/80/100/100/100 % | - | `onShieldBlock` | `entity.item.pickup` pitch 1.4 |
| Fishing rod | Better catches, and reeling a creature rips the item from its hand. | Luck of the Sea 1/1/2/3/4/5/6. Theft 15/25/35/50/65/80/100 % | 10 s for theft | `onReel` | `entity.parrot.ambient` pitch 1.6, gold `dust` |
| Helmet | Chimes near chests, barrels and buried treasure nobody has opened. Faster chimes mean closer. It looks only at block entities in loaded chunks that still have a loot table. | Range 8/12/16/20/24/32/40 | Checks every 2 s | `wornTick` | `block.note_block.bell` 0.4, pitch 0.8 far to 1.8 near, to you alone |
| Chestplate, leggings | Dropped items and experience drift to you from further off. Shared. Sneak to stop. | Radius +1/1.5/2/2.5/3/4/5, 16 item entities each check | - | `wornTick` | Items slide with 1 gold `dust` |
| Boots | You land lightly, and piglins treat you as wearing gold. | Fall damage -12/20/30/40/50/60/75 % | - | `wornTick` (`fall_damage_multiplier`) | Two gold feathers (`dust`) on landing. `entity.parrot.fly` |
| Elytra | Picks up items as you fly over them. | Radius 2/3/4/5/6/8/10 | - | `wornTick` | As chestplate |

**Limits.** Theft takes the real item out of the mob's hand and marks the mob, so nothing is duplicated and each mob can be robbed once. Items a player dropped in the last 2 s, and items with another owner, are left alone.
**Vanilla.** Fortune 4 (level V) averages x2.6 on diamond ore, against x2.2 for Fortune III.

## 6. Stormheron (lightning)

**In short:** build a charge, let it go.

| Item | What it does | Numbers | CD | Hook | What you notice |
|---|---|---|---|---|---|
| Sword | Every 4th fully charged hit discharges and jumps to others within 4 blocks for half damage. | Damage 3/3.5/4.5/5.5/6.5/8/11, jumps 1/1/2/2/3/4/5 | Count resets after 6 s | `onHit` | `electric_spark` lines. The first 3 hits play `block.copper.hit`, each higher than the last. The 4th plays `item.trident.thunder` 0.4 pitch 1.8 |
| Axe | A critical hit shocks the target: extra damage and a 10 tick stun. | 2/2.5/3.5/4.5/5.5/7/9 | 4 s | `onHit` | 14 `electric_spark`. `entity.lightning_bolt.impact` 0.4 pitch 1.6 |
| Mace | A smash brings a bolt down on you both. It can't hurt you. | Radius 3/3/3.5/4/4/4.5/5, damage 4/5/6/7.5/9/11/14 | 4 s | `onHit` | Cosmetic bolt. `entity.lightning_bolt.thunder` 0.5 pitch 1.4 |
| Trident | A thrown hit under open sky calls a bolt in any weather. | Damage 4/5/6/7/8/10/13 | 8/7/6/5/4/3.5/3 s, half in rain | `onProjectileHit` | Cosmetic bolt, vanilla thunder |
| Bow | The arrow marks its target. One second later a bolt hits wherever the target is. | Damage 3/3.5/5/6/7/8.5/11 | 6 s | `onProjectileHit` | Blue `dust` ring round the target for 20 t, then a cosmetic bolt |
| Crossbow | The bolt's charge arcs on to more creatures within 5 blocks. | Damage 2/2.5/3/3.5/4.5/5.5/7, arcs 1/2/2/3/3/4/5 | 2 s | `onProjectileHit` | `electric_spark` lines. `block.copper_bulb.turn_on` |
| Pickaxe | Mining an ore charges your arm: faster mining for 3 s. Sparks also run over the touching blocks of the same vein, up to 8, so you see where it goes. | +20/30/40/50/60/75/100 % | - | `onBlockMined`, `modifyBreakSpeed` | `electric_spark` on the vein. `block.copper_bulb.turn_on` pitch 1.4 |
| Shovel | The same burst from clay, gravel and soul sand. | As pickaxe | - | As pickaxe | As pickaxe |
| Hoe | Sneak-use on a crop: a spark grows crops around it by one stage. Costs 5 durability. | 1x1/3x3/3x3/5x5/5x5/7x7/7x7 | 40/35/30/25/20/15/12 s, half in rain | `onUseBlock` | `electric_spark` and `happy_villager`. `item.trident.thunder` 0.3 pitch 2 |
| Shield | A blocked melee attacker is shocked and stunned for 10 ticks. | 1.5/2/3/3.5/4.5/5.5/7 | 3 s | `onShieldBlock` | 10 `electric_spark` |
| Fishing rod | Reeling in a creature shocks it, twice as hard if it is in water. In rain fish bite sooner. | 2/2.5/3/4/5/6/8. Bite 2/4/6/8/10/12/15 s sooner in rain | 3 s | `onReel` | Sparks down the line |
| Helmet | Lightning can't hurt you. In rain, thunder or water you attack faster. | +5/8/12/15/18/22/30 % attack speed | - | `wornTick`, `onHurt` | 1 `electric_spark` at your head |
| Chestplate | Being hit in melee discharges at the attacker and 2 others within 3 blocks. | 2/2.5/3.5/4.5/5.5/7/9 | 5 s | `onHurt` | Spark ring. `block.copper.break` pitch 1.6 |
| Leggings | You move faster in rain, thunder or water. | +8/11/15/18/22/26/32 % | - | `wornTick` | Splash and sparks underfoot |
| Boots | Sprinting builds a charge that your next melee hit lets go. | After 20/18/16/14/12/10/8 blocks: +2/2.5/3.5/4/5/6/8 | 3 s | `wornTick`, `onHit` | Boots spark when charged. `block.copper_bulb.turn_on` |
| Elytra | Sneak while gliding for a wing beat that pushes you the way you look. | +0.4/0.5/0.6/0.7/0.8/0.95/1.2 blocks per tick | In rain 10/9/8/7/6/5/4 s, otherwise three times that | `wornTick` (watches for a new sneak) | `cloud` and sparks. `entity.phantom.flap` |

**Vanilla.** During thunder, vanilla Channeling and this power never both fire: the vanilla bolt goes first and our cooldown starts. The hoe never works on nether wart, chorus or anything bone meal can't grow.

## 7. Anvilback (unbreaking)

**In short:** nothing you own breaks, and nor do you.

**On every item it is put in** (`onDurabilityLoss`):
- Chance that a use costs no durability: **40/55/70/75/80/88/95 %**. Unbreaking follows the half rule, and the total never passes 97 %.
- The item **never breaks**. At 1 durability it stops working (as an elytra does) and shows as cracked in the tooltip. Sound: `item.shield.break` 0.5.

| Item | What it also does | Numbers | CD | Hook | What you notice |
|---|---|---|---|---|---|
| Sword, axe | Hits ignore part of the target's armour. A fully charged axe hit also shuts shields for longer. | Ignores 6/10/15/19/24/30/40 %. Shield +0.5/1/1.5/2/2.5/3/4 s | - | `onHit` | Grey `crit`. `block.anvil.land` 0.15 pitch 1.8 |
| Mace | Ignores far more armour. | 15/25/38/50/65/75/90 % | - | `onHit` | As above, pitch 1.2 |
| Trident | As the sword. A thrown trident that falls into the void or lava comes back to you. | As sword | - | `onHit`, `onProjectileHit` | `item.trident.return` |
| Bow | Some shots don't use up the arrow (plain arrows only). | 20/30/40/50/65/80/90 % | - | `onProjectileFired` | Quiet `block.anvil.land` pitch 2 |
| Crossbow | The bolt weighs the target down with slowness. | -20/25/30/35/45/55/70 % speed for 2 s | 3 s | `onProjectileHit` | Falling `block` dust of iron. `block.chain.place` |
| Pickaxe, shovel, hoe | Durability only. This is already the best thing a tool can have. | - | - | - | - |
| Shield | Axes shut it for less time. | Shut time -20/30/45/60/80/100/100 % | - | `onShieldBlock` | Thick `block.anvil.land` 0.2 pitch 1.4 |
| Fishing rod | A hooked creature drags the weight of the line. | -20/28/36/44/52/60/70 % speed while hooked | - | `onReel` and the bobber's hook state | `block.chain.step` |
| Helmet | Less damage from arrows and other projectiles. | -5/8/12/15/18/23/30 % | - | `onHurt` | `item.shield.block` 0.3 pitch 1.4 |
| Chestplate | Stand your ground: less damage when you haven't moved sideways for 10 ticks. | -6/9/13/16/20/25/32 % | - | `onHurt`, `wornTick` | Green-grey `dust` ring at your feet when it starts |
| Leggings | Hard to knock back. | Knockback resistance 15/25/35/45/60/75/100 % | - | `wornTick` | Low `entity.turtle.shamble` when it saves you |
| Boots | Falls of 3 blocks or more stamp the ground, hurting hostiles around you. Slightly less fall damage. | Radius 2.5/2.5/3/3/3.5/4/5, damage 1.5/2/3/3.5/4.5/6/8. Fall damage -8/12/16/20/25/30/40 % | 3 s | `onHurt` (fall) | Dust ring. `item.mace.smash_ground` 0.5 |
| Elytra | Less damage from flying into walls. | -25/40/55/70/85/100/100 % | - | `onHurt` | `item.shield.block` pitch 0.8 |

**Limits.** Percentages that lower damage multiply with armour and Protection and with each other. All beasts together never take off more than 50 %.

## 8. Quarrymole (efficiency)

**In short:** dig like nothing is in the way.

| Item | What it does | Numbers | CD | Hook | What you notice |
|---|---|---|---|---|---|
| Pickaxe | Mines faster (the same kind of bonus Efficiency gives; Efficiency V is +26). | +3/6/12/19/28/38/50 | - | `modifyBreakSpeed` | Extra block chips. Pitch 1.2 on the break sound |
| Shovel | Digs faster. Breaking the bottom of a column of sand or gravel brings the column down as items. | Speed as pickaxe. Up to 3/4/6/8/10/12/16 blocks | - | `modifyBreakSpeed`, `onBlockMined` | `falling_dust`. `block.gravel.break` layered |
| Axe | Chops faster and fells the logs of the same kind above and touching. Only trees: at least 4 natural leaves must touch the logs. | Speed as pickaxe. Up to 4/8/12/16/24/32/48 logs | - | `modifyBreakSpeed`, `onBlockMined` | Logs pop from the bottom up. `block.wood.break`, pitch rising |
| Hoe | Harvests faster and tills an area with one use. | 1x3/3x3/3x3/5x5/5x5/7x7/7x7 | - | `modifyBreakSpeed`, `onUseBlock` | Dirt chips. `item.hoe.till` |
| Sword, trident | You attack faster while holding it. | +4/7/10/13/17/22/30 % attack speed | - | `wornTick` | Short dust on each swing |
| Mace | A smash sinks nearby hostiles into the ground: they can't move, but can still hit. | Radius 2.5/3/3/3.5/4/4.5/5 for 1/1.2/1.5/1.8/2.2/2.6/3 s | 6 s | `onHit` | Block chips round their feet. `block.rooted_dirt.break` pitch 0.6 |
| Bow, crossbow | The hit roots the target in place. | 0.5/0.7/0.9/1.1/1.4/1.7/2.2 s | 5 s | `onProjectileHit` | As mace |
| Shield | A blocked attacker gets a face full of dust and loses sight of you. | 1/1.2/1.5/1.8/2.2/2.6/3.2 s | 6 s | `onShieldBlock` | `campfire_cosy_smoke` and dirt. `block.sand.break` |
| Fishing rod | Fish bite sooner (Lure III is 15 s). A wait is never shorter than 1 s. | 4/7/11/14/17/20/24 s sooner | - | Read when the bobber sets its wait | Bubbles arrive early |
| Helmet | Your eyes get used to the dark. Under a roof in light 7 or less you gain night vision after a short wait. It ends when you leave. | Wait 10/8/6/5/4/2/1 s | - | `wornTick` | Soft `block.sculk_sensor.clicking_stop` |
| Chestplate | Falling blocks and suffocation can't hurt you. Explosions hurt less. | Explosions -8/12/16/20/25/32/40 % | - | `onHurt` | Stone dust |
| Leggings | You sneak faster (`sneaking_speed`; Swift Sneak III is +0.45). Sneaking never passes walking speed. | +0.10/0.17/0.27/0.36/0.48/0.58/0.70 | - | `wornTick` | Dirt particles |
| Boots | Mining in the air, on a ladder or swimming costs you less speed. | Penalty -30/45/60/75/90/100/100 % | - | `modifyBreakSpeed` | - |
| Elytra | Same as the Anvilback's: less damage from flying into walls. Shared. | -25/40/55/70/85/100/100 % | - | `onHurt` | Dirt puff |

**Vanilla.** A diamond pickaxe (8) with Efficiency V and Quarrymole V gives 8 + 28 + 13 = 49, just enough to break plain stone at once without a beacon. Deepslate still takes time, even at VII, without Haste.

## 9. Hushmoth (silk touch)

**In short:** take things whole, and never be heard.

| Item | What it does | Numbers | CD | Hook | What you notice |
|---|---|---|---|---|---|
| Sword, axe, trident | More damage from behind (more than 110 degrees off where the target faces) or to a mob that hasn't noticed you. | +20/30/45/55/70/90/120 % of weapon damage | - | `onHit`, `onProjectileHit` | 6 pale `dust` and no hit sound at all except `entity.bat.takeoff` 0.2 |
| Mace | You fall silently, and a smash makes nearby hostiles forget you. | Radius 3/3/4/4/5/6/7 for 2/2.5/3/3.5/4/5/6 s. Creatures you hit don't forget | 10 s | `onHit` | Ring of `white_ash`. All sound dips for 10 t |
| Bow, crossbow | Shots make no vibrations, and hurt more if the mob hasn't noticed you. | +15/25/35/45/55/70/100 % | - | `onProjectileFired`, `onProjectileHit` | As sword |
| Pickaxe, shovel, hoe | Blocks come up whole, as with Silk Touch. Sneak to mine normally. Digging makes no vibrations. | Free of durability 15/25/35/45/55/65/75 % of the time | - | `modifyDrops`, `onBlockMined` | Break sound at 20 % volume. 3 pale `dust` |
| Tools at VI and VII | Lift what Silk Touch can't. VI: budding amethyst (pickaxe), dirt path and farmland (shovel). VII: also spawners, with their creature (pickaxe). Tags `spellbeasts:hush_lifts_6` and `_7`, so a server can empty them. | - | 60 s | `modifyDrops` | `block.amethyst_block.resonate` |
| Shield | After a block you vanish for a moment. Attacking ends it. | 1/1.2/1.5/2/2.5/3/4 s | 12 s | `onShieldBlock` | Burst of `white_ash` |
| Fishing rod | A creature you reel in isn't angered and stands dazed. A hit wakes it. | 1/1.3/1.7/2/2.4/2.8/3.5 s | 8 s | `onReel` | `white_ash` over its head |
| Helmet | Stand still and sneak for 1 s: you see the outline of every creature nearby through walls. Sent to you alone. | Range 8/10/12/16/20/24/32 for 3 s, up to 24 creatures | 10 s | `wornTick` | One `entity.warden.heartbeat` 0.3, outlines in pale violet |
| Chestplate, boots | Mobs notice you from less far away. Shared. Boots also make your footsteps and landings silent to sculk and leave turtle eggs and farmland whole. | -8/12/18/24/30/38/50 % | - | `wornTick` sets a value read by a small mixin on `LivingEntity.getAttackDistanceScalingFactor` | Your steps are quiet |
| Leggings | As Quarrymole leggings: you sneak faster. Shared. | +0.10/0.17/0.27/0.36/0.48/0.58/0.70 | - | `wornTick` | - |
| Elytra | Sneak while gliding to hover down slowly, like a moth. | Falls at 0.10 blocks per tick for up to 2/2.5/3/4/5/6/8 s, refilled on the ground | - | `wornTick` | `white_ash` off the wings. No wind sound |

**Vanilla.** With Fortune or a Goldwing in the same tool, silk wins and sneaking gives Fortune. The pair *Light Fingers* (section 14) removes that choice. Sculk picked up this way gives no experience.

## 10. Mending Stag (mending)

**In short:** everything around you gets better.

**On every item it is put in** (`wornTick`, while held or worn):
- Repairs itself by **1/1/2/2/3/4/5** durability every 10 s, twice that while you stand on grass, moss or a flower. No experience needed. Vanilla Mending still works.
- A repair shows 1 `happy_villager` on the item at most every 30 s.

| Item | What it also does | Numbers | CD | Hook | What you notice |
|---|---|---|---|---|---|
| Sword, axe, trident | A kill heals you. | 1/1/1.5/2/2.5/3/4 HP | 2 s | `onKill` | 3 `heart`. `block.azalea_leaves.place` |
| Mace | A smash heals you, your pets and other players on your side. | Radius 4/4/5/5/6/7/8, 1/1.5/2/2.5/3/4/6 HP | 8 s | `onHit` | Ring of `happy_villager`. `block.beacon.power_select` 0.3 pitch 1.6 |
| Bow | Shooting a friend heals instead of hurting: pets, villagers, golems, team mates. | 2/2.5/3.5/4.5/5.5/7/10 HP | 1.5 s | `onProjectileHit` | `heart` at the hit. `entity.arrow.hit_player` pitch 1.5 |
| Crossbow | The same, for every friend within 2.5 blocks of the hit. | 1/1.5/2/2.5/3.5/4.5/6 HP | 2 s | `onProjectileHit` | As bow |
| Pickaxe | Mining an ore repairs your most damaged worn piece. | 2/3/4/5/7/9/12 durability | - | `onBlockMined` | `happy_villager` on the piece |
| Shovel | The same, once every 8 blocks dug. | As pickaxe | - | `onBlockMined` | As pickaxe |
| Hoe | Ripe crops replant themselves, using one seed from the drops, and may push a neighbouring crop on by a stage. | Neighbour 5/8/12/16/20/28/40 % | - | `modifyDrops`, `onBlockMined` | `happy_villager`. `item.bone_meal.use` |
| Shield | A block heals you. | 0.5/0.5/1/1/1.5/2/3 HP | 4 s | `onShieldBlock` | 1 `heart` |
| Fishing rod | Each catch heals you, and gear you fish up comes repaired. Reeling a friend heals it by the same amount and pulls it gently. | 1/1/1.5/2/2.5/3/4 HP. Gear repaired 20/30/45/60/80/100/100 % | - | `onReel` | `heart` at the bobber |
| Helmet | Bad effects run out sooner. | 10/15/22/30/38/48/65 % faster | - | `wornTick` | `happy_villager` when one ends |
| Chestplate | Slow healing when nothing has hurt you for a while. It uses no food. | After 10/9/8/7/6/5/4 s: 1 HP every 6/5/4/3.5/3/2.5/1.5 s | - | `wornTick`, `onHurt` | 1 `heart` each time |
| Leggings | Pets and mounts within 8 blocks heal. | 1 HP every 12/10/8/6/5/4/2.5 s, up to 8 animals | - | `wornTick` | `heart` on the animal |
| Boots | Walking and sprinting on grass, moss or leaves makes you less hungry. | -15/22/30/40/50/65/80 % exhaustion | - | `wornTick` | A tuft of green `dust` |
| Elytra | Repairs at twice the item rate above, also in the air. | - | - | `wornTick` | - |

## 11. Clinger (curse)

**Gift:** it stays with you through death. **Catch:** it doesn't let go.

- **Armour and elytra.** Can't be taken off, and stays on you when you die. It never breaks out on death.
- **Held items.** Can't be dropped or moved out of your inventory, and stay with you when you die. After each hit or block broken your hand stays on that hotbar slot for 1.5 s.
- **Getting rid of it.** Burn for 10 seconds in a row with it on you, or let the item wear out. The Clinger jumps off, wild, at its full level. The tooltip says so: "Holds on until you have burned for 10 seconds".

| Item | What it also does | Numbers | CD | Hook | What you notice |
|---|---|---|---|---|---|
| Sword, axe, mace | Hits stick to the target and slow it. | -10/14/18/22/28/34/42 % speed for 2 s | - | `onHit` | Grey `item_slime`-like threads. `block.honey_block.slide` |
| Trident, bow, crossbow | The same slow, and the arrow or trident drops at your feet when the target dies. | As sword | - | `onProjectileHit`, `onKill` | As sword |
| Pickaxe, shovel, hoe, axe | Drops go straight into your inventory. | - | - | `modifyDrops` | `entity.item.pickup` |
| Shield | Grabs a melee attacker so it can't move. | 0.5/0.6/0.8/1/1.3/1.6/2 s | 5 s | `onShieldBlock` | `block.honey_block.place` |
| Fishing rod | A hooked creature can't shake the hook, and the line is longer. | Length 32/34/36/40/44/48/56 | - | `onReel` | Line creaks: `block.wood.step` |
| Helmet, chestplate | More armour. Added per piece. | +1/1/1.5/1.5/2/2.5/3 armour | - | `wornTick` | - |
| Leggings, boots, elytra | Hold sneak against a wall to cling to it, sliding slowly. Jump to let go. Shared. | Slides 0.10/0.08/0.06/0.05/0.03/0.02/0 blocks per tick, for up to 3/4/5/6/8/10/15 s, refilled on the ground | - | `wornTick`, sent to the client as a state | Bark or stone dust at your hands. `entity.spider.step` |

**Limits.** `keepInventory` changes nothing. An operator command removes a stuck Clinger: `/spellbeasts unbind`.

## 12. Gone Cat (curse)

**Gift:** you vanish while you stand still. **Catch:** while you move you take **20 % more damage**, at every level.

- "Still" means you moved less than 0.05 blocks a tick. You vanish after **60/50/40/35/30/20/10** ticks. Moving, attacking or being hurt ends it.
- While vanished you, your armour and what you hold can't be seen by other players, and mobs lose you beyond 2 blocks. Bosses, Wardens and mobs already hitting you are not fooled for the first 3 s.
- You see yourself faintly, and a `block.wool.step` with 6 `smoke` marks the moment.

| Item | Extra | Numbers | CD | Hook |
|---|---|---|---|---|
| Sword, axe, mace, trident | Pounce: the first hit out of hiding is stronger. | +2/3/4/5/6/7.5/10 | - | `wornTick`, `onHit` |
| Bow, crossbow | The same for a shot. Drawing doesn't end the hiding, letting go does. | +1.5/2/3/4/5/6/8 | - | `onProjectileHit` |
| Pickaxe, shovel, hoe | Digging doesn't end the hiding. | - | - | `wornTick` |
| Shield | Raising it doesn't end the hiding. A blocked hit does. | - | - | `onShieldBlock` |
| Fishing rod | Fishing doesn't end the hiding. | - | - | `onReel` |
| Helmet | You see in the dark while hidden. | - | - | `wornTick` |
| Chestplate, leggings | Same vanishing as the blade, nothing more. Shared. | - | - | `wornTick` |
| Boots | Cats land on their feet: less fall damage. | -30/40/50/60/75/90/100 % | - | `wornTick` |
| Elytra | You are hidden while gliding, as long as you hold sneak. | Up to 2/2.5/3/4/5/6/8 s, refilled on the ground | - | `wornTick` |

Pounce sound: `entity.cat.hiss` 0.5 pitch 0.8. Particles: 8 `smoke`, 4 `crit`.

## 13. Glutton Hound (curse)

**Gift:** it feeds you. **Catch:** you get hungry **twice as fast**, at every level (all exhaustion x2, counted once).

| Item | What it does | Numbers | CD | Hook | What you notice |
|---|---|---|---|---|---|
| Sword, mace, trident | Hits feed you. | Food 1/1/1/2/2/2/3, saturation 0.4/0.8/1.2/1.2/1.6/2.4/3 | 1.5 s | `onHit` | 4 meat-red `dust` flying to you. `entity.generic.eat` 0.4 pitch 0.7 |
| Axe, bow, crossbow | Kills feed you more. | Food 2/2/3/3/4/5/6, saturation 1/1.5/2/3/4/5/6 | - | `onKill` | As above, then `entity.player.burp` |
| Pickaxe, shovel | Eats the junk you dig (tags `hound_eats_pickaxe`: cobblestone, cobbled deepslate, granite, diorite, andesite, tuff, netherrack; `hound_eats_shovel`: dirt, gravel, sand). Sneak to keep it. | 1 food for every 24/20/16/14/12/9/6 blocks | - | `modifyDrops` | Crumbs. `entity.generic.eat` 0.2 |
| Hoe | Eats seeds and spare plants the same way. | As pickaxe | - | `modifyDrops` | As pickaxe |
| Shield | Blocked hits feed you. | As sword | 3 s | `onShieldBlock` | As sword |
| Fishing rod | Reeling in a creature takes a bite out of it: damage, and food for you. | Damage 1/1/2/2/3/3/4, food as sword | 3 s | `onReel` | As sword |
| Helmet | Eats for you: when you are down 6 food or more it swallows the best ordinary food from your hotbar at once. Never golden apples, stews with effects or anything harmful. | Waits 20/16/12/10/8/6/4 s between meals | As listed | `wornTick` | `entity.player.burp` |
| Chestplate | Food you have no room for turns into absorption. | Up to 2/2/4/4/6/8/10 HP, gone after 30 s | - | `wornTick` | Yellow hearts |
| Leggings, boots, elytra | A full belly carries you: with 18 food or more you move faster. Shared. In the air it is glide speed instead, up to 1.6 blocks per tick. | +5/7/10/12/15/18/24 % | - | `wornTick` | - |

**Limits.** Hits on armour stands, passive farm animals under 4 HP and creatures from a spawner cage's first second don't feed. Peaceful: the catch and the gift both rest.

## 14. Pairs

Two beasts in the **same item** make a pair. Its level is the lower of the two. A hit triggers **one** damage pair only: the first in this list that is ready. The tooltip shows the pair's name and sentence.

| Pair | Name | Items | What happens | Numbers | CD |
|---|---|---|---|---|---|
| `hushmoth` + `razorback` | Backstab | sword, axe, trident | From behind, the weapon's own damage is **tripled** (replaces the Hushmoth bonus). | x3 | 3 s |
| `emberwolf` + `stormheron` | Thunderhead | sword, axe, mace, trident, bow, crossbow | A heavy hit explodes: a critical hit, a smash, or a full-power shot. No block damage, none to you. | Radius 2/2/2.5/3/3/3.5/4, damage 3/4/5/6/7/9/12 | 3 s |
| `razorback` + `emberwolf` | Burning Charge | sword, axe, trident | A hit after sprinting 5 blocks sends fire on ahead: 5 blocks long, 2 wide. | Damage 2/3/4/5/6/7.5/10, burn 4 s | 4 s |
| `stormheron` + `hushmoth` | Silent Storm | sword, axe, trident, bow, crossbow | A blow from behind always lets the Stormheron's power go, whatever its count or cooldown. | - | 5 s |
| `anvilback` + `razorback` | Battering Ram | axe, mace, shield | A full hit, or a blocked hit, throws back everything in front of you (4 blocks, 90 degrees). Thrown into a wall, they are hurt. | Wall damage 3/4/5/6/7/9/12 | 5 s |
| `quarrymole` + `goldwing` | Motherlode | pickaxe | Mines the whole ore vein, up to 32 blocks touching, corners included. Every block gets the tool's fortune. | 1/1/2/2/3/4/4 blocks per tick | - |
| `quarrymole` + `anvilback` | Wide Bore | pickaxe, shovel | Mines a 3x3 face. Only blocks no harder than the one you broke. | - | - |
| `hushmoth` + `goldwing` | Light Fingers | pickaxe, shovel, hoe | Picks for you: ores and crops give Fortune, everything else comes up whole. | - | - |
| `emberwolf` + `mending_stag` | Hearth | any weapon | Killing a burning creature heals twice as much. | x2 | - |
| `anvilback` + `mending_stag` | Old Growth | any | The item repairs itself twice as fast. | x2 | - |
| `gone_cat` + `hushmoth` | Nowhere | any held | Sneaking slowly no longer ends the hiding. The catch still counts. | - | - |
| `glutton_hound` + `mending_stag` | Feast | any held | Food you have no room for repairs the item. | 3 durability per point | - |

**What you notice.** Thunderhead: `explosion`, 20 `flame`, 20 `electric_spark`, `entity.generic.explode` 0.6 pitch 1.3. Backstab: `sweep_attack` in pale violet, then half a second with your own sounds muffled. Motherlode: ore blocks pop outward with rising `block.amethyst_block.break`. Battering Ram: `entity.ravager.attack` 0.7. The rest use the sounds of their two beasts.

**Limits.** Motherlode and Wide Bore together: an ore starts Motherlode, anything else Wide Bore, never both. Neither starts from a block that a power broke. Both follow the chain rules in section 2.

## 15. House beasts

Use a `beast_book` on the block. One beast per block, at most 8 in a chunk. The book drops again if the block breaks or if you use an empty hand on it while sneaking. Curses refuse: "It doesn't want a home."
Store them in one chunk attachment (position to beast and level), because anvils, composters and lightning rods have no block entity. Work happens only when the block itself does something, or every 20 ticks for the Goldwing and Stag.

| Beast | Block | What it does | Numbers | What you notice |
|---|---|---|---|---|
| Emberwolf | Furnace, blast furnace, smoker | Smelts without fuel. | Speed x1/1/1.25/1.5/2/2.5/3 | Two ember eyes in the furnace mouth. Now and then a sleepy `entity.wolf.pant` |
| Goldwing | Chest, barrel | Pulls in items lying nearby. Stops when full. | Radius 4/5/6/7/8/9/10, 4 stacks a second | Gold `dust` arcs. `entity.parrot.ambient` pitch 1.5, rare |
| Mending Stag | Armour stand | Repairs what hangs there. | 1/1/2/2/3/4/6 durability each piece every 10 s | Small flowers at its base |
| Stormheron | Lightning rod | Every bolt nearby comes to this rod and does no harm. | Radius 32/48/64/80/96/112/128 | A slow blue spark |
| Anvilback | Anvil | The anvil never wears, and work costs less. | Level cost -10/12/15/18/22/26/33 %, at least 1 | Low `entity.turtle.shamble` on use |
| Quarrymole | Dispenser | When powered, digs the block in front and drops it. Iron tier at I-II, diamond tier at III and up. Never block entities. Follows the block-change rules in section 2. | Wait 30/25/20/16/12/8/6 ticks, blocks up to hardness 50 from V, 5 below | Claws poke out. `block.stone.break` |
| Hushmoth | Bed | You can sleep there with monsters near, and phantoms don't come for players who slept in it for 5 nights. | - | A moth circles the pillow |
| Razorback | Composter | Eats anything a pig would: every compostable item counts for more. | Chance x1.3/1.5/1.7/2/2.3/2.6/3 | Happy `entity.pig.ambient` |

## 16. Elder powers

An Elder is caught like any beast, by the item that lands the killing blow. It counts as its beast at level VII, uses one slot and replaces an ordinary beast of its type. **The elder power works while the item is worn or in either hand.** You can't catch an Elder with a chained book, and it never moves into a house. The one exception: if a Binder Catcher pulls it out of your gear, his book holds it, still an Elder, until you kill him. Opening that book on a weapon in your other hand puts the Elder into it. They break out on death as an ordinary level VII beast with the elder mark, not as the boss, and are caught again the same way.

| Elder | Power | Exact rules |
|---|---|---|
| `old_cinder` (Emberwolf) | **Swim in lava** | No damage from fire, lava or magma. You swim in lava as in water (3.5 blocks a second while sprint-swimming) and see 16 blocks through it. Items you drop still burn. |
| `grandmother_shell` (Anvilback) | **Shrug off a hit** | While sneaking, the next hit does nothing: no damage, knockback or effect. Once every 20 s. Not against the void or `/kill`. `block.anvil.land` 0.6 pitch 0.7, green-grey shell of `dust` for 10 t |
| `the_quiet_one` (Hushmoth) | **Silence** | You make no vibrations at all. Wardens don't hear or smell you and never get angry unless you hit them. Other mobs notice you at half range. |
| `long_thunder` (Stormheron) | **Leap into the sky** | In rain or thunder under open sky, sneak and jump: upward speed 1.6, about 13 blocks. No fall damage from the next landing. You can open an elytra at the top. CD 5 s. `item.trident.riptide_3`, 20 `electric_spark` |
| `hundredhide` | **Every hide** | The weapon that kills it can hold one of every beast, whatever it is made of. Hundredhide itself takes no slot. The killing weapon doesn't need to be hot. |

## 17. Hammers

Every boss drops one **Elder Hammer** (Cinder, Shell, Quiet, Thunder or Hundredhide Hammer: different heads, same use). Use it on one of the four blocks and that kind of block moves up a tier **for everyone, in every dimension, forever**. The hammer is used up.

- Each block has three tiers. Hundredhide's hammer raises a block **two** tiers.
- Four Elders and Hundredhide give 6 of the 12 tiers, so the first time round it is a real choice. Elders can be woken again (see FIGHTS.md), so everything can be had in the end.
- On a finished block the hammer does nothing and is not used up.
- Everyone sees a message: "Alex struck the anvil with the Cinder Hammer. Anvils everywhere hold their edge." Everyone hears `block.anvil.use` pitch 0.5 with `block.bell.resonate`. Saved in the overworld as `spellbeasts_hammers`.

| Block | Tier 1 | Tier 2 | Tier 3 |
|---|---|---|---|
| Anvil | "Too Expensive" is gone. No job costs more than 39 levels. | Anvils never wear, and repair material restores twice as much. | One enchantment per item can go one level past its limit, by combining two books at the limit. |
| Smithing table | **Tempered I**: netherite or runesilver gear + netherite ingot + 1 runesilver ingot. +25 % durability. | **Tempered II** (+2 runesilver): also +1 attack damage, or +1 armour toughness per piece, or +15 % mining speed. | **Tempered III** (+4 runesilver): netherite tools and weapons hold 5 beasts, runesilver 6, armour and elytra hold 2. |
| Enchanting table | Offers up to level III, even with weak tables on. | Offers everything vanilla does. | Shows every enchantment of an offer before you pay. |
| Grindstone | Moves one enchantment you choose onto a book, for 5 levels. The rest are lost as usual. | Moves a beast out of an item into an empty chained book, unharmed. Not Elders. | Hones a weapon: +1.5 damage for the next 250 hits. Costs 1 runesilver ingot or 4 iron ingots. |

With `weakEnchantingTables` off, enchanting tiers 1 and 2 instead make table use cost 1 and 2 levels less.
Tempering is a data component, so it survives renaming, trims and the grindstone. No tier changes what vanilla recipes already do.

## 18. Checks for game tests

1. Razorback III with Sharpness V adds 4.25, and no non-smash hit ever gains more than 20.
2. A Stormheron chain that kills a burning creature doesn't start a second chain.
3. Motherlode on a 60-block vein breaks exactly 32, over at least 8 ticks, and stops at 1 durability.
4. With `mobGriefing` off: felling, veins, 3x3 and columns break only the one block.
5. Anvilback items stop at 1 durability and never vanish.
6. Goldwing theft leaves the mob's hand empty and can't happen twice.
7. Two worn pieces with one shared effect give the higher number, not the sum.
8. Gone Cat and Glutton Hound catches apply once with three cursed items on.
9. Hushmoth and Fortune in one pickaxe: silk standing, Fortune sneaking. With Goldwing: Fortune on ores, silk on stone.
10. Beasts fired with an arrow still count if the player switches items before it lands.
