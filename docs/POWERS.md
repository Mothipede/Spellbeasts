# Spellbeasts: powers

Companion to `SPEC.md` and `FIGHTS.md`.

**The whole idea:** a beast does **one good thing for each family of items**. A player who has seen it in a sword knows what it does in an axe.

| Family | Items | When it works |
|---|---|---|
| Melee | sword, axe, mace, spear, trident in hand | You hit or kill something |
| Ranged | bow, crossbow, thrown trident | Your shot hits or kills something |
| Tools | pickaxe, axe, shovel, hoe | You break a block |
| Guard | shield, fishing rod | You block a melee attacker, or reel in something hostile: the same thing happens to that creature |
| Armour | helmet, chestplate, leggings, boots, elytra | While worn |

An axe is melee against creatures and a tool on blocks.

## 1. Rules

**Reading the numbers.** Seven numbers are levels I to VII. HP are health points (2 HP = 1 heart). 20 ticks (t) = 1 s.

1. **One of each beast in an item.** Catch the same beast again and the better one stays. Two of the same level become one a level higher, up to V. **Essence** does it too: click essence of its kind onto the item, the way you fill a bundle. It eats 4, 8, 14 or 22 to reach II, III, IV or V. Never past V, never an Elder. Sound `entity.generic.eat` (1.4), then `block.amethyst_block.chime`.
2. **A full item takes nothing.** Hitting a beast with a full hot item shows "Your sword is full".
3. **Everything adds to vanilla enchantments.** Only Fortune and Looting don't add: the higher one counts.
4. **The same beast in several armour pieces doesn't add.** The highest level counts.
   **A piece of its own:** some beasts do one thing more in one piece, like the Hushmoth in boots. The tooltip of that piece has a line for it. There the level *in that piece* counts, whatever the others hold.
   **A weapon of its own:** in the same way some beasts do one thing more in a spear, a mace, a bow or a crossbow, on top of what they do in the whole family.
5. **Different beasts in one item all work.**
6. **Damage from a power never sets off another power.** It uses its own damage type, `spellbeasts:beast_power`. Beasts add at most 20 HP to one hit.
7. **Area effects** touch up to 8 hostile mobs, never you, your pets, other players or villagers. *Hostile* means always hostile, or hostile to a player at that moment. Calm neutral mobs, like zombified piglins, and beasts that haven't noticed anyone are never touched. Neither is a pet, whoever owns it.
8. **Friends stay friends.** Hit or shoot a pet, a villager, a friend, or a player whom the server protects, and nothing happens that vanilla wouldn't do: no fire, no extra damage, not even from a hot weapon. The one exception is good for them: the Mending Stag's shots heal. A rod pulls cows, pets and beasts that haven't noticed you as in vanilla.
9. **Extra blocks** broken by a power (felling, veins, 3x3): 4 a tick (up to 8 in the first), only blocks the tool can harvest, each costs durability. Never blocks that nobody can get back, like budding amethyst (tag `irreplaceable`). Off while you sneak, unless sneaking is what starts it, and off when `mobGriefing` is off. Every block goes through the normal break event, so protection works.
10. **No power places fire, fluid or real lightning**, and no power's explosion breaks blocks.
11. **Armour** comes after the shield: a blow you block completely uses up nothing.
12. **Wild beasts, Binders and bosses** can't be held, stunned, robbed, slowed or made to forget by a power or a beast from a book. The damage still counts. **Players and bosses** take half of what beasts add to a hit, and players are never held. Throws and pulls work on wild beasts and Binders at a third of their strength, and never on bosses. All but the Razorback's move them at most once every 3 s, never during a wind-up, and never open them. An Anvilback from a book can draw them all away from you.

**Tooltip:** one line for each beast with its real number, for example "Emberwolf III: burns for 6 seconds".
**Particles:** at most 12 for a hit, 40 for an area.

### Hooks
| Family | Hooks from SPEC |
|---|---|
| Melee | `onHit` (before armour), `onKill`, `onStab` for spears, `modifyDrops` |
| Ranged | `savesArrow`, `onShot`, `onProjectileHit`, `onFriendHit`, `onKill`, `modifyDrops`. The projectile remembers the beasts of the item that fired it |
| Tools | `onBlockMined`, `onSneakUse`, `modifyDrops` |
| Guard | `onGuard`, for the shield and the rod |
| Armour | `armourTick`, `onHurt`, `glideTick`, `onAirKey`, `onLanding` |

`wornTick` runs every 10 t for each worn item **and both hands**, `armourTick` as often but once for each beast in the armour, however many pieces hold it. All speed bonuses are set there with `PowerUse.modify`. `glideTick` runs every tick while gliding. Two more: `onDurabilityLoss` for the Anvilback, and `dropEnchantment` for beasts that stand in for Fortune, Silk Touch or Looting.

## 2. The eight beasts

### Emberwolf: fire
Colour `#FF7A1F`. Particles `flame`. Sound `item.firecharge.use`.
| Family | Effect | Numbers |
|---|---|---|
| Melee | Sets the target alight. If it dies burning, the fire jumps to the nearest hostile within 4 blocks | 3/4/6/7/9/11/14 s |
| Ranged | Burning shots | As melee |
| Tools | Drops come out smelted: ores, sand, clay, potatoes (the item tag `emberwolf_smelts`). Sneak to keep them raw. What Silk Touch mined stays as it is. With a Hushmoth in the same tool, sneaking is the switch: standing gives the whole block, sneaking smelts | 40/60/80/100/100/100/100 % chance. From V, 10/20/35 % chance of one more ingot from a raw metal |
| Guard | Sets the creature alight | 2/3/4/5/6/7/9 s |
| Armour | Melee attackers catch fire | 2/3/4/5/6/7/9 s, once every 2 s |
| *Chestplate and elytra, too* | Fire and lava hurt you less, and you stop burning sooner, like Fire Protection. The two add | Damage and time on fire -12/16/20/25/30/38/50 % |

**Elytra extra:** gliding over fire, lava or a lit campfire lifts you. Heat counts up to 8/10/12/15/18/22/28 blocks below, +0.08 upward speed a tick, at most 0.6.

### Razorback: sharpness
Colour `#C9B79A`. Particles `crit`. Sound `entity.hoglin.attack` pitch 0.8.
| Family | Effect | Numbers |
|---|---|---|
| Melee | More damage | +1/1.5/2.5/3/3.5/4.5/6 |
| *Spear, too* | Every stab carries you forward, like Lunge, for half a point of food. It adds to Lunge. Not while you sneak, ride, glide or swim, or with 3 drumsticks or less | About 1/1.2/1.5/1.8/2.2/2.6/3 blocks on the ground. A level of Lunge is one block |
| Ranged | More damage at full draw | +2/3.5/6/7.5/9.5/12/15 |
| Tools | Momentum: each block you break makes the next one faster. Lost after 2 s without breaking one | +4 % a block, up to 20/30/45/60/75/90/120 % |
| Guard | Throws the creature: away from a shield, towards a rod, never weaker than a plain one | 1/1.5/2/3/4/5/6 damage |
| Armour | Headbutt: sprint into a hostile to hit and knock it back | 2/2.5/3/4/5/6/8, once every 4 s |

### Goldwing: fortune
Colour `#F5C63C`. Particles gold `dust`. Sound `entity.experience_orb.pickup`.
| Family | Effect | Numbers |
|---|---|---|
| Melee | Looting. The half is a chance of one level more | 1/2/2.5/3/4/5/6 |
| Ranged | The same, and the drops fly to you | As melee |
| Tools | Fortune, in the same way | 1/2/2.5/3/4/5/6 |
| *Bow, too* | Now and then a shot costs no arrow, like Infinity, but also a tipped one. You still need one to shoot, and what flies then can't be picked up. With Infinity it only helps for tipped and spectral arrows | 15/22/30/38/46/58/75 % of shots |
| Guard | Rips the item from the creature's hand. Each mob can be robbed once | 15/25/35/50/65/80/100 % chance |
| Armour | Items drift to you if you have room for them. Sneak to stop. What other players threw or lost by dying stays for 30 s. Experience drifts in the game already, from 8 blocks | From 2/2.5/3/3.5/4/5/6 blocks |

### Stormheron: lightning
Colour `#6FC7F2`. Particles `electric_spark`. Sound `item.trident.thunder` 0.4 pitch 1.8.
| Family | Effect | Numbers |
|---|---|---|
| Melee | Every 4th fully charged hit discharges, and jumps to other hostiles within 4 blocks for half damage | 3/3.5/4.5/5.5/6.5/8/11, jumps to 1/1/2/2/3/4/5 |
| Ranged | Marks the target. A bolt falls on it 1 s later | 3/3.5/5/6/7/8.5/11, once every 6 s |
| Tools | Mining an ore sends a spark to the nearest other ore, so you see where to dig | Within 3/4/5/6/7/8/9 blocks, once every 2 s |
| Guard | Shocks the creature and stuns it for 10 t | 1.5/2/3/3.5/4.5/5.5/7, once every 3 s |
| Armour | Lightning can't hurt you, nor can its fire for 8 s. In rain or water you move faster | +8/11/15/18/22/26/32 % |

**Elytra extra:** sneak while gliding for a wing beat, +0.4/0.5/0.6/0.7/0.8/0.95/1.2 speed the way you look. Every 10 s in rain, every 30 s otherwise.

### Anvilback: unbreaking
Colour `#8E9A78`. Particles iron `block` dust. Sound `block.anvil.land` 0.2 pitch 1.6.

**In any item:** a use costs no durability 40/55/70/75/80/88/95 % of the time, and the item never breaks: at 1 durability it stops working until you repair it: no damage, no armour, no enchantments, no powers. Mending and a Mending Stag still repair it.
| Family | Effect | Numbers |
|---|---|---|
| Melee, ranged | More damage to whoever has armour, and ignores part of that armour | +0.5/1/1.5/2/2.5/3/4, 6/10/15/20/25/32/40 % |
| Tools | Durability is the effect | |
| Guard | Axes can't shut the shield | |
| Armour | Less damage. Stand your ground, and it is twice as much once you haven't moved for 10 t | -3/4.5/6.5/8/10/12.5/16 %, standing -6/9/13/16/20/25/32 % |
| *Chestplate and elytra, too* | A shell against explosions, like Blast Protection. The two add, and so does standing still | Damage and push -12/16/20/25/30/38/50 % |

### Quarrymole: efficiency
Colour `#B98A6A`. Particles of the `block` you hit. Sound `block.rooted_dirt.break` pitch 0.6.
| Family | Effect | Numbers |
|---|---|---|
| Melee | You attack faster | +4/7/10/13/17/22/30 % |
| Ranged, guard | Holds the creature in place | 0.5/0.7/0.9/1.1/1.4/1.7/2.2 s, once every 5 s |
| *Crossbow, too* | It loads in less time, like Quick Charge, and shortens what Quick Charge leaves of it | -12/18/24/30/38/48/60 % of 1.25 s. Level VII alone is as quick as Quick Charge III |
| Tools | You mine faster (Efficiency V is +26) | +3/6/12/19/28/38/50 |
| Armour | Night vision in the dark under a roof | After 10/8/6/5/4/2/1 s |

**Axe extra:** fells the tree, up to 4/8/12/16/24/32/48 logs. Only the same kind of log, never below the one you cut, and only if natural leaves touch them. Logs of a house that touch such a tree can fall too.

### Hushmoth: silk touch
Colour `#A79BC9`. Particles `white_ash`. Sound `entity.bat.takeoff` 0.2, and no hit sound.
| Family | Effect | Numbers |
|---|---|---|
| Melee, ranged | More damage from behind, or to a mob that hasn't noticed you. Bosses always notice | +20/30/45/55/70/90/120 % of the weapon's own damage |
| Tools | Silk Touch. Sneak to mine normally | Free of durability 15/25/35/45/55/65/75 % of the time |
| Guard | The creature forgets you until you strike it; damage from a beast's power doesn't count as a blow. Not the Warden, which goes by its anger | 1/1.3/1.7/2/2.4/2.8/3.5 s, once every 8 s |
| Armour | Mobs notice you later, and your steps make no vibrations | Range -8/12/18/24/30/38/50 % |
| *Leggings, too* | You sneak faster, like Swift Sneak. The two add, up to walking speed. Plain sneaking has 30 % of it | +8/12/17/22/28/36/45 % of walking speed |
| *Boots, too* | Softer landings, like a weak Feather Falling | -8/12/16/20/24/30/36 % damage from falls |

### Mending Stag: mending
Colour `#6FCB6A`. Particles `heart` and `happy_villager`. Sound `block.azalea_leaves.place`.

**In any item:** it repairs itself by 1/2/3/4/5/6/8 durability every 5 s while held or worn.
| Family | Effect | Numbers |
|---|---|---|
| Melee | A kill heals you | 1/1/1.5/2/2.5/3/4 HP, once every 2 s |
| Ranged | Shooting a pet, villager, golem or team mate heals it instead. Arrows only reach team mates if friendly fire is on | 2/2.5/3.5/4.5/5.5/7/10 HP |
| Tools | Self-repair is the effect | |
| Guard | Heals you | 0.5/0.5/1/1/1.5/2/3 HP, once every 4 s |
| Armour | Slow healing when nothing has hurt you for a while | After 10/9/8/7/6/5/4 s, 1 HP every 6/5/4/3.5/3/2.5/1.5 s |

**Hoe extra:** ripe crops you break replant themselves with one of their own seeds. Sneak to clear them for good.

## 2b. The beasts of the Nether

### Leadtoad: weight
Colour `#7C7F92`. Particles `block` of the ground. Sound `item.mace.smash_ground` 0.7.
| Family | Effect | Numbers |
|---|---|---|
| Melee, ranged | Drags enemies near the target into a pile round it. Those that fly fall down | From 3/3.5/4/4.5/5/6/8 blocks, once every 5 s |
| *Mace, too* | A smash does more damage for each block you fell, like Density, and adds to it. Drop with a Leadtoad in your armour and it all fits together | +0.5/0.7/0.9/1.2/1.5/2/2.5 a block, at most 20 in all, as with every hit |
| Tools | Sneak and use it on the block under you to sink a shaft. You land unhurt. It stops above holes, lava and water, and at chests and whatever the tool can't dig. Not with a block in the other hand | 3/4/6/8/10/12/16 deep |
| Guard | Slams the creature into the ground, which also hurts enemies beside it | 2/3/4/5/6/8/11, once every 5 s |
| Armour | Sneak in the air to drop like a stone, without fall damage. Enemies round you are hurt. Never above lava or the void | Radius 2.5/3/3/3.5/4/5/6, damage 2/2.5/3/4/5/6.5/9, once every 2 s |

## 2c. The beasts of the snow

### Rimehare: ice
Colour `#A9DDF0`. Particles `snowflake`. Sound `entity.ice_ball.break` 0.7.
| Family | Effect | Numbers |
|---|---|---|
| Melee, ranged | Full swings and shots chill. Enough of them freeze the creature solid: it can't move or attack, and the next hit shatters the ice for more damage. It also puts out a fire. Players, wild beasts, Binders and bosses aren't held, but the ice shatters on them too | After 4/4/3/3/3/2/2 hits, for 1/1.2/1.5/1.8/2.2/2.6/3 s, shatter +2/3/4/5/6/7.5/10. Once every 8 s for each creature |
| Tools | Lava behind a block you mine hardens: still lava to obsidian, flowing lava to cobblestone. Not while you sneak | 1/2/3/4/5/6/8 blocks |
| Guard | Freezes the creature | 0.6/0.8/1/1.2/1.5/1.8/2.4 s, once every 5 s |
| Armour | Walk on water. Sneak to sink. Not when you fall from more than 3 blocks up | Ice 1/2/2/3/3/4/5 blocks around you |

**Arrow extra:** a shot into water freezes a raft, 1/1/1/2/2/2/3 blocks each way. The ice is Frost Walker's, and melts like it.

## 2d. The beast of the water

### Riptail: water
Colour `#2F9E9A`. Particles `splash`. Sound `item.trident.riptide_1`. *Wet* means in water, in rain, or soaked by a wave in the last seconds. The game's own Impaling only counts sea creatures.
| Family | Effect | Numbers |
|---|---|---|
| Melee | More damage to whatever is wet | +2/3.5/5/6.5/8/10/13 |
| Ranged | The same, and shots fly under water | 14/18/22/28/36/46/60 blocks at full draw, instead of about 10. A trident flies far under water anyway |
| Tools | Dig under water, also while you float | 40/60/80/100/100/120/150 % of the speed on land |
| Guard | A wave: soaks the creature and hostile mobs near it for 4 s, puts out fire (an Emberwolf's too) and throws them back. A rod keeps its catch | Radius 2/2.5/3/3/3.5/4/5, throw 3/3.5/4/5/6/7/9 blocks, once every 4 s |
| Armour | Respiration: you hold your breath longer | 30/38/45/52/60/75/105 s instead of 15 |
| *Helmet, too* | Aqua Affinity: any tool digs under water, on your feet | 40/60/80/100/100/120/150 % of the speed on land |
| *Boots, too* | Depth Strider | Water slows you 25/40/60/80/100/100/100 % less |

With the enchantment of the same name the helmet and tools don't dig faster than the higher of the two. Breath and boots add to theirs.
**As a helper:** skips its stone at your target and soaks it.

## 3. The curses
Strong gifts with a catch. The catch is the same at every level and counts once.

**Getting rid of one:** burn for 10 seconds in a row with the item worn or in your hand, also if it is a beast book. The curse jumps off, wild, and the fire goes out. Putting the item away or the fire out starts it over. In Peaceful it stays, and says so. For an operator, `/spellbeasts unbind` frees the item in the hand, or else the first cursed one, and gives the curse back in a book.

### Clinger
Colour `#B7A3A0`. Sound `block.honey_block.slide`.
**Gift:** the item stays with you when you die, and nothing in it breaks out. If the item itself breaks, the Clinger comes out like any beast. **Catch:** you can't throw it away (Q), and can't take it off while you wear it.
| Family | Effect | Numbers |
|---|---|---|
| Melee, ranged, guard | Slows the creature for 2 s | -10/14/18/22/28/34/42 % |
| Tools | Drops go straight into your inventory | |
| Armour | More armour | +1/1/1.5/1.5/2/2.5/3 |

### Gone Cat
Colour `#5F6B7A`. Sound `entity.cat.hiss` 0.5.
**Gift:** stand still and you turn invisible, after 60/50/40/35/30/20/10 t. It is vanilla Invisibility without particles. Moving, attacking or being hurt ends it. **Catch:** 20 % more damage taken while you move.
| Family | Effect | Numbers |
|---|---|---|
| Melee, ranged | The first hit out of hiding is stronger | +2/3/4/5/6/7.5/10 |
| Tools, guard | Mining, blocking and fishing don't end the hiding | |
| Armour | Less fall damage | -30/40/50/60/75/90/100 % |

### Glutton Hound
Colour `#C4574E`. Sound `entity.generic.eat` 0.4 pitch 0.7.
**Gift:** it feeds you. **Catch:** running, fighting and mining make you hungry twice as fast. Healing costs no more than usual.
| Family | Effect | Numbers |
|---|---|---|
| Melee, ranged, guard | A hit on a hostile feeds you | 1/1/1/2/2/2/3 food, saturation 0.4/0.8/1.2/1.2/1.6/2.4/3, once every 1.5 s |
| Tools | Eats the plain stone, dirt and gravel you dig. Sneak to keep it | 1 food for every 24/20/16/14/12/9/6 blocks |
| Armour | Eats ordinary food from your hotbar for you when you are 6 food down | Once every 20/16/12/10/8/6/4 s |

## 4. Pairs

Two beasts in one item. The pair's level is the lower of the two.

| Pair | Items | What happens | Numbers |
|---|---|---|---|
| Emberwolf + Stormheron: **Thunderhead** | melee, ranged | Critical hits, mace smashes and full-draw shots explode | Radius 3, damage 3/4/5/6/7/9/12, once every 3 s |
| Hushmoth + Razorback: **Backstab** | melee | From behind, the weapon's own damage is tripled (instead of the Hushmoth's bonus). Like every bonus it is halved against players, and all bonuses together add at most 20 | Once every 3 s |
| Quarrymole + Goldwing: **Motherlode** | pickaxe | Mines the whole ore vein with its fortune | Up to 32 blocks |
| Quarrymole + Anvilback: **Wide Bore** | pickaxe, shovel | Mines 3x3. An ore with Motherlode goes first | Only blocks no harder than the one you broke |
| Rimehare + Riptail: **Flash Freeze** | melee, ranged | Whatever is wet freezes solid at the first hit | For as long as the Rimehare freezes, and as often |
| Hushmoth + Goldwing: **Light Fingers** | tools | Fortune on ores and crops, Silk Touch on the rest | |

## 5. The beast book

A chained book that caught a beast becomes a `beast_book`. It works anywhere.

**Use it: the beast helps you.** It jumps out and fights beside you for a short time, then goes back into the book and rests.

| | I | II | III | IV | V | VI | VII |
|---|---|---|---|---|---|---|---|
| Time out, s | 20 | 22 | 25 | 28 | 32 | 36 | 40 |
| Rest after, s | 180 | 170 | 160 | 150 | 140 | 120 | 100 |
| Health | 20 | 25 | 30 | 36 | 43 | 52 | 64 |
| Damage of a hit | 3 | 3.5 | 4.5 | 5.5 | 6.5 | 8 | 10 |

| Beast | How it helps |
|---|---|
| Emberwolf | Lunges at your target every 2 s and sets it alight for 3 s |
| Razorback | Charges your target every 4 s: double damage and a long knockback. It never gets stuck |
| Goldwing | Rips held items from mobs, one every 5 s, and brings you all drops within 12 blocks. It doesn't fight |
| Stormheron | Stays back and calls a bolt on your target every 3 s, range 16 |
| Anvilback | Mobs within 8 blocks go for it instead of you. It takes only 30 % damage |
| Quarrymole | Bursts up under your target every 5 s, hits it and holds it for 1 s |
| Hushmoth | Every 4 s makes the mob nearest you forget you for 3 s |
| Mending Stag | Heals you 1 HP every 2 s while you are within 8 blocks |
| Leadtoad | Hops onto your target every 4 s: double damage |
| Rimehare | Runs round your target, slows it and kicks it |
| Mockmonkey | Throws a fruit at your target about every 1.5 s, range 20 |
| Kitefox | Dives at your target every 5 s and throws it up |

"Your target" is the last mob you hit, or that hit you, within 16 blocks.

**Limits**
- One beast out for each player. The rest counts for **all** your books, so carrying ten doesn't help. Until it is over, a book does nothing at all: it can't set its beast free either. Show it with the vanilla item cooldown, and save the end time with the player.
- At 0 HP it goes back into the book and rests twice as long. It is never lost.
- It can't be caught, drops nothing and never hurts players, pets or villagers.
- More than 24 blocks away, it comes back to your side. It returns to the book when you die, change dimension or log out. It isn't saved with the world: the book always holds the beast.
- Bosses can be fought with it. The Keymaster and Binders can't take it.
- **Curses refuse:** "It won't serve you."

**Sneak and use it: set it free.** The beast comes out wild, at full health and its own level, and only a plain book is left. Finish it with a hot item to put it there. This is how you move a beast into an item. Curses can be set free too.

## 6. Elder powers

The hot item that finishes an Elder takes it. It counts as its beast at level VII, and its own power works while the item is worn or in either hand. Elders don't fit in a book, and a Catcher can't take them. The one exception is the book that brings back an Elder the Keymaster took: it can only be set free. If you die or set it free, it comes out as a level VII beast of its kind, and gives the Elder back when you finish it hot.

| Elder | Power |
|---|---|
| `old_cinder` | **Swim in lava.** Fire and lava can't hurt you. You swim in lava as in water and see 16 blocks through it |
| `grandmother_shell` | **Shrug off a hit.** While you sneak, the next hit does nothing. Once every 20 s |
| `the_quiet_one` | **Silence.** You make no vibrations. Wardens don't hear or smell you unless you hit them |
| `long_thunder` | **Leap into the sky.** In rain under open sky, sneak and jump to fly up about 13 blocks (upward speed 1.6), without fall damage on the next landing. Once every 5 s |
| `hundredhide` (not built yet) | **Every hide.** The weapon that kills it can hold one of every beast. It takes no slot and the weapon needn't be hot |
| `father_fathom` | **At home in the deep.** Under water you breathe, see clearly and dig faster, as near a conduit |
| `slow_winter` | **Hard winter.** When you shatter a frozen creature, the ice jumps to the hostile ones within 3 blocks and freezes them too. Not wild beasts, Binders and bosses, and not what was frozen less than 8 s ago |
| `nine_swords` | **Blood up.** Each hit you land without being hurt adds 1 damage to the next, up to 5. Being hurt ends it. The limit of 20 for all bonuses still counts |

## 7. Hammers

Each boss drops a hammer. Use an Elder's hammer on an anvil, smithing table, enchanting table or grindstone, and **every block of that kind in the world** goes up a tier, for everyone, forever. Each kind has two tiers. **Hundredhide's hammer raises all four kinds at once**, but that boss isn't built yet. On a finished kind the hammer isn't used up.
Each boss except Slow Winter and Nine Swords drops a hammer. Use an Elder's hammer on an anvil, smithing table, enchanting table or grindstone, and **every block of that kind in the world** goes up a tier, for everyone, forever. Each kind has two tiers. **Hundredhide's hammer raises all four kinds at once.** On a finished kind the hammer isn't used up.

| Block | Tier 1 | Tier 2 |
|---|---|---|
| Anvil | Never wears, and "Too Expensive" is gone | Two books at an enchantment's limit combine to one level past it. One such enchantment for each item |
| Smithing table | **Tempered:** netherite or runesilver gear + 1 netherite ingot + 1 runesilver ingot gives +25 % durability and +1 attack damage or +1 armour toughness | Tempered tools and weapons hold 2 more beasts, tempered armour 1 more |
| Enchanting table | Full vanilla levels, whatever the config says | Shows every enchantment of an offer before you pay |
| Grindstone | Moves one enchantment onto a book instead of destroying it | Moves one beast from an item into an empty chained book |

Everyone gets a message and hears `block.anvil.use` pitch 0.5. The tiers are saved with the world.

## 8. Game tests

1. Each family effect of each beast works at level III, checked once for each family.
2. No hit gains more than 20 HP. Power damage never sets off a second power.
3. Fortune and Looting take the higher value. Silk Touch turns off while sneaking.
4. Motherlode on a 60-block vein breaks exactly 32. With `mobGriefing` off, felling, veins and 3x3 break only one block.
5. Anvilback items stop at 1 durability.
6. Two worn pieces with the same beast give the higher number.
7. Beast book: one beast out at a time, back in the book after its time, at 0 HP, on death and after a restart. The rest covers all books. Curses refuse. Sneak-use sets it free.
8. Hammers: tiers survive a restart, and Hundredhide's hammer raises all four.
9. Essence: the right cost for each level, nothing past V, nothing for an Elder.
10. A wild beast, a Binder and a boss take a power's damage but none of its holds, stuns, theft, slowing or forgetting. An area effect leaves a calm zombified piglin alone and hits an angry one.

## 9. The beasts of the expansion

### Mockmonkey: multishot
Colour `#D98A3D`. Particles `cloud`. Sound `item.trident.throw` pitch 1.3.
| Family | Effect | Numbers |
|---|---|---|
| Melee | **Throw your weapon:** sneak and swing at nothing. It hits up to 3 creatures with its beasts and comes back. A hot throw can take a beast | 10/11/12/14/16/18/22 blocks, 70/75/80/85/90/95/100 % damage, once every 3 s |
| Ranged | Extra ghost shots in a fan. They set off no beasts and can't be picked up. They fly through whoever isn't hostile, and only one of a shot hurts the same creature, for at most 20 | 1/1/2/2/2/3/4, each 40/50/50/60/70/80/90 % damage |
| Tools | The next blocks of the same kind in the row break too: straight ahead, or along the ground when you look down at the last one. Ripe crops only take ripe ones with them | 1/2/3/4/5/6/7 |
| Guard | The creature is hit with its own strength | 40/50/60/75/90/110/140 % of its attack damage, at most 20, once every 3 s |
| Armour | **Jump once more in the air.** The fall until then doesn't hurt | 0.8/0.9/1/1.1/1.2/1.35/1.6 of a jump |

What flies is a picture. The weapon stays in your hand on cooldown, so it can't be lost. Put it away and the picture vanishes.

### Gravemare: smite
Colour `#52D6D0`. Particles `soul_fire_flame`. Sound `particle.soul_escape` 0.7.
| Family | Effect | Numbers |
|---|---|---|
| Melee | More damage to the undead | +2.5/4/6/8/10/12.5/16 |
| Ranged | Arrows fly on through creatures, like Piercing. Not a thrown trident | Through 1/1/2/2/3/4/5 |
| Tools | A block you mine shows hostile undead through the walls for 3 s | Within 8/10/12/14/16/20/24 blocks, once every 3 s |
| Guard | Takes the creature's strength: its blows do 4 less | 2/2.5/3/3.5/4/5/6 s, once every 5 s |
| Armour | Less damage from the undead, also from what they shoot | -6/9/12/15/18/22/28 % |
| *Boots, too* | Soul Speed: faster on soul sand and soul soil, which don't hold you | +20/30/40/50/60/75/90 % |

**As a helper:** kicks your target. It carries nobody.

### Rattlequill: thorns
Colour `#E86A8C`. Particles `crit`. Sound `enchant.thorns.hit`.
| Family | Effect | Numbers |
|---|---|---|
| Melee, ranged | Full swings and shots also prick other enemies within 2.5 blocks of the target, like Sweeping Edge | 2/2/3/3/4/5/6 others, 15/20/25/30/40/50/65 % of the damage |
| Tools | Reaches blocks farther away | +0.5/0.75/1/1.25/1.5/2/2.5 blocks |
| Guard | Quills fly at the creature and at all enemies in front of you within 5 blocks | 1.5/2/2.5/3/4/5/6.5, once every 3 s |
| Armour | Whoever hits you by hand is pricked | 1/1.5/2/2.5/3/4/5, once every second |
| *Chestplate, elytra, too* | Projectile Protection | -12/16/20/24/28/34/42 % |

**As a helper:** shoots volleys at your target from up to 12 blocks away and rushes it when it is close. Its quills vanish where they land.

### Kitefox: wind burst, punch and feather falling
Colour `#B4E07A`. Particles `small_gust`. Sound `kitefox/burst`.
| Family | Effect | Numbers |
|---|---|---|
| Melee | **A critical hit throws you up again,** ready for the next one. The fall back doesn't hurt. Sneak to stay down | 1/1.5/2/2.5/3/4/6 blocks |
| Ranged | Shots blow the target back | 3/4/5/6/7/8/10 blocks |
| Tools | **Digs well off the ground:** in a jump, on a ladder, on wings. Not under water | 40/55/70/85/100/115/140 % of the usual speed, where the game leaves 20 % |
| Guard | Throws the creature straight up, and the fall is its own | 3/4/5/6/7/9/12 blocks, once every 4 s |
| Armour | The wind turns a shot aside | Once every 15/12/10/8/6.5/5/3 s |
| *Boots, too* | Feather Falling | -24/36/48/55/62/70/80 % damage from falls |

In boots it is the beast for falls: the Hushmoth does less, and only the Gone Cat, a curse, does more. Wild beasts and Binders are thrown a third as fast, and bosses not at all.

## 10. Which beast for which enchantment

What to hunt if you want a certain enchantment. "Like it" means the same thing happens, with the numbers of section 2 to 9. "Partly" means close, but not the same. The last group are gaps: for those there are only vanilla's books, which still work beside the beasts.

| Enchantment | Beast | Put it in | How close |
|---|---|---|---|
| Aqua Affinity | Riptail | Helmet | Like it |
| Blast Protection | Anvilback | Chestplate, elytra | Like it |
| Breach | Anvilback | Weapon | Like it, and on every weapon |
| Channeling | Stormheron | Weapon, bow | Partly: a bolt that hurts, in any weather, but no real lightning, so no charged creepers |
| Curse of Binding | Clinger | Armour | Like it, with a gift |
| Density | Leadtoad | Mace | Like it, up to 20 more damage |
| Depth Strider | Riptail | Boots | Like it. A Stormheron in armour is partly it |
| Efficiency | Quarrymole | Tool | Like it |
| Feather Falling | Kitefox | Boots | Like it. A Hushmoth in boots is a weaker one, and a Gone Cat in armour a stronger one, with its curse |
| Fire Aspect | Emberwolf | Weapon | Like it, and the fire jumps |
| Fire Protection | Emberwolf | Chestplate, elytra | Like it. Old Cinder's elder power makes fire harmless |
| Flame | Emberwolf | Bow | Like it |
| Fortune | Goldwing | Tool | Like it |
| Frost Walker | Rimehare | Armour | Like it, but magma still burns you |
| Impaling | Riptail | Weapon, trident | Like it |
| Infinity | Goldwing | Bow | Partly: not every shot, but tipped arrows too, and it goes with Mending |
| Knockback | Razorback | Shield, armour | Partly: a throw when you block or run into somebody, not with a blow |
| Looting | Goldwing | Weapon, bow | Like it |
| Loyalty | Mockmonkey | Weapon | Partly: a weapon you throw comes back, but not a trident you throw as usual |
| Lunge | Razorback | Spear | Like it, and less hungry |
| Mending | Mending Stag | Anything | Like it, but with time instead of experience |
| Multishot | Mockmonkey | Bow, crossbow | Like it |
| Piercing | Gravemare | Bow, crossbow | Like it |
| Power | Razorback | Bow | Like it |
| Projectile Protection | Rattlequill | Chestplate, elytra | Like it. A Kitefox in armour is partly it: now and then a shot does nothing at all |
| Protection | Gravemare, Anvilback, Clinger | Armour | Partly: against the undead, while you stand still, or as more armour |
| Punch | Kitefox | Bow, crossbow | Like it, and stronger |
| Quick Charge | Quarrymole | Crossbow | Like it |
| Respiration | Riptail | Helmet | Like it |
| Sharpness | Razorback | Weapon | Like it |
| Silk Touch | Hushmoth | Tool | Like it |
| Smite | Gravemare | Weapon | Like it |
| Soul Speed | Gravemare | Boots | Like it, without wearing them out |
| Sweeping Edge | Rattlequill | Weapon | Like it, and on every weapon. With a Stormheron or Emberwolf lightning and fire jump to others |
| Swift Sneak | Hushmoth | Leggings | Like it, and unheard |
| Thorns | Rattlequill | Armour | Like it, without wearing the armour out. With an Emberwolf attackers burn, and a Mockmonkey in a shield gives the blow back |
| Unbreaking | Anvilback | Anything | Like it |
| Wind Burst | Kitefox | Weapon | Like it, with a critical hit of any weapon |
| **No beast yet** | | | |
| Bane of Arthropods | - | Weapon | Gap |
| Luck of the Sea, Lure | - | Fishing rod | Gap |
| Riptide | - | Trident | Gap. Long Thunder's elder power leaps into the sky in the rain |
| Curse of Vanishing | - | Anything | Gap on purpose: nobody wants it |
