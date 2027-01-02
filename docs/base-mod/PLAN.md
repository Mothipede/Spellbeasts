# Spellbeasts base mod: the plan

Settled with moth, who owns the mod, on 29 December 2026. **(my pick)** marks a gap Claude filled in. Where this differs from `SPEC.md`, `FIGHTS.md` or `ADDING_A_BEAST.md`, this wins: those describe the original mod.

Beasts replace enchanting. You make a map, find a lair, beat the beast inside, and your gear gets a normal Minecraft enchantment. It should feel like vanilla, only more fun: exploration and fights of skill instead of cows, sugar cane and villagers.


## Names
- **Names (moth, 1 January 2027):** a beast has one word (Riptail), a rare one is "Rare" and that word (Rare Riptail), a boss has two words (Grand Shell). Curse beasts have two. Names must be easy to say and type, and must not sound like an AI made them up. Only what players see changed: ids, class names and file names are still the old ones.
- **New names:** Storm Heron (Stormheron), Grand Shell (Grandmother Shell), Quiet One (The Quiet One), Crystal Jaw (Thousandshard), Spindlespider (Shroudspinner), Gravelgut (Gritbeetle), Bramblehorn (Stag), Sandsting (Dunesting), Hooktalon (Dreadowl), Omen Cat (Gone Cat), Coffin Leech (Bloat Leech), the curse Ill Luck (Bad Luck), and the tablets (altar pieces). Each tablet is named after its biome in the Rune Wilds, without the color word, because the name has the color of its stone (moth, 2 January 2027): Forest, Plains, Lakes, Caves, Grove and Spires Tablet. The ones in white who become beasts are Shifters (moth, 1 January 2027; they were shapeshifters). Each of the six has its own name, after the beasts that it turns into and not after the Rune Wilds (moth, 2 January 2027): Root (Red Forest; forests, jungles and swamps), Dust (Golden Plains; desert and badlands), Tide (Black Lakes), Hollow (caves), Frost (White Grove; the cold lands and the mountains) and Nether Shifter (Black Spires; the Nether). Hushmoth belongs to Hollow Shifter, because it is a cave beast (our pick, not moth's). "Those in White" stays in the lore, and ids and class names stay `shapeshifter`. Everything of ours that was called Crimson is now called Dusk, like its Duskwood (Dusk Leaves, Dusk Moss, Dusk Rock), because the Nether already has Crimson. moth has approved all of them.

## No text ever comes up by itself (moth, 1 January 2027, 23:50)
moth: "No text messages, no pop-ups, nothing ever for anything, okay?" This goes for every branch of both mods and has no exceptions:
- Nothing in the chat, nothing above the hotbar, no title, and no pop-up in the corner, not even for a recipe or an advancement. Advancements still count and are in their tab.
- No hints, and no explanations of what to do, of what just happened or of why something didn't work. Sounds and what one sees say it, such as the click of a locked chest, and the bestiary has the rest.
- **The one exception** (moth, 2 January 2027, 00:02): the captions of sounds, for players who turn them on in Minecraft's accessibility settings. Every sound of both mods has one.
- **The tablets are an exception too** (moth, 2 January 2027, 01:04): their tooltip says "1 of 6" and that a right-click shows the way to the Temple.
- No other tooltip, slot or advancement explains anything. Advancements only have their title, and deaths use the game's own messages.
- What stays is text that one goes and looks at: the bestiary, the names of things, creatures and effects, the names over health bars, and on gear the uses of its rune and its max potential, in the words that moth chose. A command that somebody typed may answer.
- `NoMessageTests` fails as soon as a text comes back. Don't add exceptions to it without asking moth.

## Health bars and names (moth, 1 January 2027, 21:13 and 21:15)
The bar over a fight and the name on it say how rare something is: **ordinary green, rare blue, spell boss purple, super rare boss gold, Shifter white**. The bar of a super rare boss is the game's yellow one, and its name is gold.
- **Nobody sees the bar before the fight.** It shows only to a player whom the beast is after, or who has hit it. Until then one has to look at the beast, or dare to hit it. Nothing else may say how rare it is either, such as a name over its head.
- **The Founder's fight** keeps its own colours, and so do the bosses in it.
- **Archivists** have no bar. The Keymaster has one in red, like his name (red is a pick, moth said black or red).
- **A pack has one bar** for all of it, such as the three Mockmonkeys (my pick). So has a Shifter: the beast that it has turned into gets none (my pick).
- **Curse beasts** have no bar (moth, 1 January 2027, 22:26): one meets too many of them, like zombies. Should they ever get one, it is black, which the game's own bars don't have.

## Rule for how every beast looks (moth, 23:16; wins over anything older)
**Everything on a beast has a job in its fight.** Scarier means "this could beat me up", like a boar, a bull or a big scorpion. It doesn't mean horror: no long teeth, red eyes, blood, crystals or horns that are only there to look scary.
- The models to follow: **Nine Swords** (the blades in its back shake, it lands on them and drives them deeper, and that gives it power) and **Long Thunder** (the spikes on its head shoot out and call the lightning). The Gravemare is right too: soul fire, because that is what fire is where it lives.
- **Grounded:** made of the land it lives in and of what the animal is.
- **It reacts:** what an attack uses moves, grows, glows or goes away while that attack runs (flames flare, spines leave gaps, ink drains). A part that no attack uses is given a job, or it is removed. This goes for ordinary and rare ones, all of them.
- **Small, cute animals** (frog, fox, otter, hare) have to look like an actual enemy through build, stance, weight and size of what they fight with, not through gore.
- **It fights like the animal it is** (moth, 23:17). A bull rams, a horse kicks, an otter spins through the water, a monkey swings, a frog hops and shoots its tongue. Both the attack and the way it moves come from the real animal, and it is clever about it.
- **Fun, smart, and a high skill gap** (moth, 23:18). Attacks lead into each other: the frog's tongue pulls you in, and then it kicks you away hard, so the tongue is what you dodge. Whoever reads the beast well should barely be hit.
- **Check both ways:** every attack visibly comes from the part that the model shows, and every striking part shows up in an attack.
- **Base game first** (moth, 31 December 2026). Effects use what the game already has: its lightning, its ink, its particles. Something of our own only where a fight needs it, like the marks on the ground, and then as pixel art like the web spider's web, never as a smooth glow.
- **Two skins, by chance.** Model and movements stay the same, only the painting differs a little. The first keeps its names, the second is `<id>_b.png` with `<id>_b_glow(_0..3).png`, and `<id>_rare_b.png` with `<id>_rare_b_glow(_0..3).png` (more `Look`s in the painter of the beast). `/spellbeasts compare <id>` puts all four side by side in the game; which one a wild beast wears is chance, and it is saved. `runClientGameTest -Pbeast=<id>` takes pictures of both.

## The loop
1. **Get a rune.** Raid Archivist camps for rune fragments and put four of them on a **rune stone** (moth, 31 December 2026), a carved stone made of three polished blackstone bricks, three slabs of them at the bottom and a redstone dust (moth, 1 January 2027), so the first rune needs a trip to the Nether. They go in one by one like eyes into an End portal, shake, fly together and leave a rune, all in about a second. The crafting grid no longer makes runes (my pick). Put it on an item at the anvil for a small XP price that never goes up and doesn't depend on the item's enchantments: 5 levels (my pick).
2. **Make a map.** At the enchanting table: any normal map, empty or already drawn (moth, 2 January 2027), three lapis and two of the natural thing that stands for the land you want. No XP. This replaces normal table enchanting. It is called "Enchanted Map", in the colour of the land, which is the one of its pawprints, with its number and its level below (moth, 2 January 2027). Maps to treasures and the ones villagers sell can't be enchanted (moth). The table and the maps never tell which beasts live there or what they give, and neither do they list which thing stands for which land: that is for finding out, and later for the bestiary (moth, 30 December 2026). Bookshelves around the table make it better (moth, 30 December 2026), and its title and the maps say how good:

   | Table | Bookshelves (my split of the 15 that the game counts) | Maps up to | It takes |
   |---|---|---|---|
   | Level 1 | 0 to 4 | 256 blocks across | 3 lapis, 2 items |
   | Level 2 | 5 to 9 | 512 | 3 lapis, 2 items |
   | Level 3 | 10 to 14 | 1,024 | 3 lapis, 2 items |
   | Level 4 | 15 or more | 2,048 | 1 lapis, 1 item |

   **The size of a map is its level, in the game's own count** (moth, 2 January 2027): every step at the cartography table adds one, from 0 (128 blocks across) to 4. A table takes maps up to its own level, and an empty one becomes as large as the table allows. Normal maps say their level below their name as well, which the game only does with its extra information (F3 + H).

   **A map only finds lairs that are on it** (moth, 2 January 2027), with the entrance on the drawn land. So how large it is matters a lot. Measured in two worlds, in an area 4.8 km across the start:

   | Chance that a map has a lair of | Level 1 | Level 2 | Level 3 | Level 4 |
   |---|---|---|---|---|
   | Water | 22% | 55% | 87% | 100% |
   | Plains, forest | 5% | 18% | 51% | 93% |
   | Swamp, mountains, snow | 4% | 11% | 27% | 67% |
   | Jungle | 0% | 2% | 6% | 12% |
   | Caves, deep caves, the Nether (one world) | 47% | 86% | 98% | 100% |

   There was no dry land at all in that area in three worlds, so rare lands need a map drawn over there. For the Nether, an empty map at home shows the place that a portal there would lead to. The book turns its pages while the table looks, and it says in red why it refuses: a map too large for it, or "No Nether lairs in range on this map", with the land that was asked for (moth wanted the message and its words).

   Maps from chests look for their lair once you hold them, up to 10,000 blocks far, and then show the land it is on, 1,024 blocks across (level 3), so it is on the map as well. One that finds nothing is kept, and looks again once you are a quarter of its reach away. About one old chest in eight has one: dungeons, mineshafts, strongholds, temples, mansions, outposts, ancient cities, shipwrecks, ruined portals and trial chambers (moth wanted some there, more common than the really rare items; one in eight is my pick).
3. **Follow it.** Holding the map shows a trail to the closest lair: **small pawprints in the colour of the land, with small runes coming off them** (moth, 1 January 2027: footsteps for beasts, runes for places). What comes off a trail, runes or dust, was cut by 30% (moth, 2 January 2027). In the last 100 blocks the small runes tremble, the ground smokes and a deep sound comes every four seconds (my pick). The prints go up tall cliffs and lie like steps in the air on the way down. In a cave they float in the air straight towards the lair, up or down, and stand on the rock where it is in the way. Above a lair that lies deep below they go round in a ring (the last three are my picks, moth asked about cliffs and caves).

   **Ruins** show red runes flat on the ground instead, with redstone dust coming off them, and always red. They only exist in the Rune Wilds and never in the Overworld (moth, 1 January 2027), so the map to the Keymaster's hold has no trail. So far a click with a tablet shows the way to the temple like this for 10 seconds (my pick, it was a line of white sparks).

   The map itself is the game's own map. One that was drawn keeps its number, its land and a name somebody gave it, and an empty one gets the land around you, in the same piece as the game would draw it, with the enchanted glint in the hand too, and no lair marked on it (moth, 31 December 2026). A map works once. At the way in, or in the beast's room, it loses its magic with a sound and its colour, and is a normal map again that can be enchanted for the next lair (moth, 2 January 2027). If somebody else has beaten its beast, it looks for another lair on its land, and loses its magic the same way if there is none (my pick). A lair map can't be copied, enlarged or locked at a cartography table.
4. **Beat the beast.** One random enchantment from that beast's list goes up 1 level on your runed items. It skips anything you can't use or have maxed.
5. **Do it again.** A beaten lair stays empty.

## Runes and levels
- An ordinary beast gives **1 level on up to 4** runed items, a rare one **2 levels on up to 3** (moth, 1 January 2027; it was 2 items before). In this order: in the hands, worn, hotbar, rest of the inventory. Only items that can take the enchantment count.
- Every beast can set its own (`BeastType.Builder.prize`). The spell bosses give **2 levels on up to 4** (moth said so for Storm Heron).
- A rune lasts **3 wins**, then needs replacing. No rune, no enchantment.
- Vanilla maximum levels and vanilla clashes apply. Sharpness and Smite can't share a sword; the item keeps what it has.
- **Books** (moth, 30 December 2026) take a rune too, one book at a time, and it lasts **1 win**. A plain book becomes an enchanted book with one enchantment of that beast. An enchanted book can take another rune until its enchantment is at the maximum, and only a beast that gives this very enchantment raises it. A book counts as one of the 4 items, and a rare beast gives it 2 levels as well (my picks).
- A grindstone takes the enchantments but leaves the rune (my pick).

## Bestiary (built, 1 January 2027)
An old book, written and drawn by hand in ink. It fills in as you play, for each player on their own. moth picked every part of it, unless it says my pick.
- **Ribbons** at the top are the chapters: Beasts, Legends, Enchantments, the Archive, Maps and How it works. They go into the book behind one bent paper edge. The open one lies on the page. A ribbon pulses twice and pauses when its chapter has news, until you open it.
- **Nothing else moves**, except that the ink writes itself the first time you look at a page, and once more after you have met that beast.
- **Beasts you have not met:** the name, a rough outline, the same description as later (moth, 2 January 2027) and a rough idea of how it fights ("They say..."). All boxes are empty.
- **Beasts you have met:** an ink drawing in colour, a full description and how it really fights. "Lives in" and "Can give" are ticked one by one, once you fought it in its lair and once a win gave it to you. The rare one is drawn once you met a rare one.
- **Contents** of a chapter: small drawings on the left, question marks until you have met them, and all names with their page on the right.
- **Maps:** which item makes which map is known from the start, without boxes. Every land has a painted map, and shows only the beasts you have already seen there.
- **The Archive:** the four lore pages. One you have not found has "Torn out." where its text would be. Each drawing of an Archivist gets its colours once you have exchanged a blow with that one, and the Archive's mask after any of them (moth, 1 January 2027).
- **The book** is deep red with black scratches. It is no item (moth, 1 January 2027, 19:09): a button beside the one of the recipe book opens it, or the key J (my pick; it was B until 2 January 2027, which is also the waypoint key of Xaero's Minimap), and Escape leads back. What is in it belongs to the player, so dying costs nothing. The Beast Journal of Extended is gone; the advancements still count what one has done.
- **Sharing** (moth, 1 January 2027, 18:50): a bestiary can't be shared, only lore pages can. Each page is an item with its title for a name. Whoever takes it has it in their book at once, unless they know it already; then it stays an item that they can give away.
- Spellbeasts: Extended adds one more chapter, the Old Portal. It is a lore page too (moth, 2 January 2027): three out of four camps have it, which makes it the most common one, and until then it is an outline beside a torn out page. It shows what the portal looks like and tells where it led, and never which blocks it needs. The base mod does not mention it.
- A new beast gets a page by itself. What it needs is in `art/README.md` under "The bestiary".

## Groups, beasts and enchantments
The map items are natural things that you find without going to that land first: no blocks, no ores, nothing new added to the game. String for the caves is a first pick that moth isn't sure about; it is one line in `BeastGroup`.

| Group (`BeastGroup`) | Map item (settled with moth, 30 December 2026) | Beasts and what they give |
|---|---|---|
| Water: oceans, rivers, beaches | kelp | Riptail: Impaling, Aqua Affinity, Depth Strider, Luck of the Sea. Squid: Riptide, Loyalty, Respiration, Channeling. Penguin, from the Cold Lands: Lure |
| Grasslands: plains and savanna | wheat seeds | Rattlequill: Thorns, Sweeping Edge. Razorback: Sharpness, Lunge |
| Forests: all kinds, cherry, pale garden | leaf litter | **New owl**: Protection. Bramblehorn (was Mending Stag): Power, Punch, Infinity |
| Wetlands: swamps, mangroves, mushroom islands | brown mushroom | Gravemare: Smite. **New newt**, which grows its tail back: Mending |
| Cold Lands: snow and taiga | snowball | Rimehare: Frost Walker. **Ice bear** (design of the boss Slow Winter): Knockback. **New penguin**: either of the two |
| Highlands: mountains and meadows | feather | Goldwing: Fortune, Looting. Kitefox: Feather Falling, Wind Burst |
| Dry Lands: desert and badlands | bone | Anvilback: Unbreaking, Blast Protection. **New scorpion**: Breach |
| Jungles | stick | Mockmonkey: Multishot. **Switchtail** (art exists, no fight): Quick Charge, Projectile Protection. **New dart frog**: Piercing |
| Caves: the upper ones | string | Hushmoth: Silk Touch. Quarrymole: Swift Sneak |
| Deep Caves | fermented spider eye | Leadtoad: Density. **New spider**: Bane of Arthropods. **New rock-eating beetle**: Efficiency. **Shriekwing, a bat**: Sweeping Edge |
| Nether | glowstone dust | Emberwolf: Fire Aspect, Flame. Gravemare, in soul sand valleys: Soul Speed. **New lava lizard**: Fire Protection |

The End has no beast, so everything can be earned before the Ender Dragon. That is 26 beasts: 15 finished, the Switchtail, and 10 new ones. The squid can reuse the design of the boss Father Fathom.

## Spell bosses (moth, 31 December 2026)
Found like any other beast, but rarer than the rare ones. A win gives **2 levels on up to 4 items**.

| Boss | Its lands | Gives | State |
|---|---|---|---|
| Storm Heron | water, wetlands, mountains | Fortune, Looting, Feather Falling | in the mod |
| Nine Swords (`nine_blades`) | grasslands, meadows, cold lands | Sharpness, Sweeping Edge, Thorns | in the mod |
| Grand Shell (`mother_shell`) | dry lands, jungles, forests | Protection, Unbreaking, Power | in the mod |
| Quiet One (`quiet_one`) | upper caves | Efficiency, Swift Sneak, Silk Touch | in the mod |
| Crystal Jaw (`thousandshard`, a crystal centipede) | deep caves | Efficiency, Density, Bane of Arthropods | in the mod |
| Old Cinder (`cinder`) | Nether | Fire Protection, Fire Aspect, Soul Speed | in the mod |

- **How often:** each beaten lair makes one likelier in every lair that nobody has been to. On average there are 27 lairs from one boss to the next, never more than 40 (`spellBossAfterAtMost` in the config). My numbers.
- **Super rare version:** 1 boss in 20. White, gold and black, the same attacks, only stronger.
- **Halo (moth):** a super rare one has a flat halo that spins behind its head. It is only gold and glowing white gold, and its shape alone tells which boss it is: bolts, swords, crystals, flames, moth antennae, shell plates. The few sparks around it are only filler, never black, and shrink from a gold star to a single pale dot.
- **Trophy:** the first win over each super rare one gives a living one on a great plinth (`boss_trophy`), and only these golden trophies are in both mods; the small trophies of the beasts are only in the add-on (moth): its halo turns, it looks at you, and it attacks when touched. The plaque says who won it and on which day.
- **No tricks (moth, 1 January 2027):** "thug it out, kill it, don't die". No boss has a weak spot or a moment to wait for, only a lot of health, hard blows and attacks that are hard to dodge. Take a fifth of its health in a short time and it **staggers**: about 2.5 seconds of free hits, and then it goes on. The same goes for the Keymaster, the Shifters and The Founder.
- **They fill the room (moth: "things can get crazy"):** Storm Heron is the measure for how big their attacks are, then Crystal Jaw. The floor's own blocks rise in waves, stones shoot up, fire stands in walls, eyes open in the dark. All of it is drawn from the game's own blocks and never changes the world. What rolls along the floor can be jumped, everything else shows first where it lands.
- The Stormheron of before is gone as an ordinary beast. What was its rare version is the boss.

## Fights
- Always hostile, and they attack on sight. They are not pets and not Pokémon.
- Balanced for **diamond** gear. A very good player can manage in iron. If in doubt, too strong rather than too weak.
- One simple trick for each ordinary beast makes the fight easier, but is never required. A trick must make sense without reading anything.
- **If you die, the beast heals fully within 3 minutes** (moth, 2 January 2027), also while you are far away. If you are back sooner, it has healed only in part. Beasts never get stronger because they killed you.
- Beasts live only in lairs and Archivist cages. They don't roam at night, not in the base mod and not in Extended either (moth, 1 January 2027). Only curse beasts roam, each in its own biomes of the Rune Wilds, and the Clinger only comes on a cursed night there.

## Everything follows the difficulty (moth, 1 January 2027, 23:52)
moth: "literally everything does scale with the difficulty, right? [...] If it doesn't, just let it scale." And earlier that day: the numbers of today are Hard, Normal and Easy go down a little, but Easy should still be dangerous.
- **Hard is 100%, Normal 80% and Easy 60%**, for every beast, rare one, spell boss, Archivist, curse beast, Shifter and The Founder.
- **The same goes for what a hit leaves behind** (fire, poison, falls, slowness, blindness), **for all curses and for the toxic cave air**. On Easy a curse of a curse beast lasts 1.5 minutes per hit instead of 2.5. All numbers are in `docs/FIGHTS.md`.
- **My picks:** health stays the same, as in the game itself. Plants that hurt are the same everywhere, like berry bushes. Runes lost at death cost the same everywhere.

## Rare versions
About 1 lair in 20. **Still clearly the same animal**, but scarier: a Razorback with one huge razor on its back and one on each side (moth kept the nine swords for the boss Nine Swords). Never swap in another animal. 2 or 3 extra attacks, half as much health again, slightly more damage, and a win gives **2 levels on up to 3 items**.

## Looks
Dangerous, not cute. moth's favourite is the boss Nine Swords.
- **Redesign:** Riptail, Rimehare (a killer rabbit), Kitefox, Mockmonkey, Bramblehorn.
- **A bit meaner:** Hushmoth.
- **Keep:** Storm Heron, Emberwolf, Rattlequill, Razorback, Gravemare, Leadtoad, Goldwing, Quarrymole, Anvilback, Switchtail, Archivist, Keymaster, and for the add-on Omen Cat and Glutton Hound.
- **Two skins:** every beast, every Archivist and the Keymaster in his hold have two, and chance picks one for each.
- The penguin must be dangerous too: nothing that waddles around harmlessly.

## Places
- Every building gets a rework. See `BUILDING_STYLE.md`.
- Lairs are part of the land and fit their biome. No boxes or cylinders that stick out of the ground. A proper entrance and a way in. The walls can't be mined while the beast lives (my pick).
- Every biome of some size must be able to hold a lair of its group.
- **Distances fit how common the land is.** Dry Lands are rare and seldom level enough, so their lairs are tried closer together. Cold Lands take nearly any ground and had the most lairs on land, so theirs are further apart. Each beast stays in its own lands. Only beside Biomes O' Plenty, whose swamps are small, do swamp lairs search a wider area (moth, 2 January 2027), so there are about as many as in the normal game.
- **Archivist camps** are common, hold a chest with rune fragments, and sometimes a caged rare beast. A few fragments lie in chests of vanilla structures.
- **The Keymaster** is the rare boss of the Archivists. He drops a full rune and the key to a locked cage with a rare beast. His ring of keys is his main attack here; the old one is saved for the add-on.
- Librarians sell rune fragments at normal book price, and no enchanted books. Enchanted books in chests stay a rare treat.

**Dogs smell lairs** (Claude's small surprise, 31 December 2026). A tame wolf that walks with its owner stops within 48 blocks of a lair nobody has beaten, stares at the way in and growls. It doesn't say which beast lives there. A sitting one keeps quiet. `dogsSmellLairs` turns it off.

**Dogs never go in** (moth, 2 January 2027: "they won't go in no matter what. They will stick around to the entrance"). As long as the beast lives, a tame wolf stays at the way in while its owner is in the lair or in front of it: it runs up, stops, growls into it, jumps back, runs away a bit and begins again. It doesn't follow, teleport, fight the beast or climb on the lair, and can't be pushed, pulled or carried in. Once the beast is beaten it follows as always. My picks: this begins when the owner is within 12 blocks of the way in, and in a pack of more than four only about four growl at a time. Above the sunken cave dogs wait on the water. `dogsStayOutsideLairs` turns it off. Other animals are as in the normal game: cats and parrots still follow inside, but don't fight.

## The Archivists (moth, 30 December 2026, 22:18)
The players know them as Archivists. In the code and in ids they are still `binder`.
- **Who they are:** something between villagers and pillagers. They take what they want, record it, save it and study it, with craft that came from another dimension.
- **They leave you alone until you hit one.** Then the whole camp is after you, like wolves. They stay near their camp, but follow you up to 40 blocks from it (my pick), and then let you go. Beasts they fight on sight.
- **Every chain the Catcher throws and hits you with** snatches what you hold and throws it about 5 blocks behind him, so you have to go and pick it up again. It also makes you slow for 5 seconds, so getting it back is meant to be annoying. He whirls the chain for a second first, so you can sidestep it, and a raised shield stops it. After a snatch no Catcher near him throws again for 8 seconds, or 5.5 if you eat or draw a bow. The item never burns or vanishes, and only you can pick it up (my picks). His slap with the book makes you weak for 5 seconds. Nothing is counted any more.
- **Fragments are no grind:** 1 or 2 from every Archivist, 2 to 4 in a camp's chest with 2 the likeliest, a full rune from the Keymaster.
- **Only a real fight counts,** by the same rule as in the lairs: lava, flint and steel, TNT and creepers give nothing, fire from your weapon counts as yours. The Keymaster comes back to his hold unharmed, or his key would be lost (my pick).
- **Chests in camps and in the hold stay locked** as long as an Archivist of that place is alive.
- **Some camps have a map to the Keymaster's hold:** 1 in 3 (my pick).
- **Lore pages** (moth, 1 January 2027; they were books before): there are four. Half of the camps have one in a chest, and every hold has one (my pick). It is always one you are missing, in any order, and goes into your bestiary by itself. They are The Archive, Duties in Camp, The Other Side and The Black Hall. The third tells of brass, the metal that fell from the sky. Extended adds six: The Old Portal, which is the most common of all and also lies in camps, The Ruins and The Prayer in the chests of ruins, The Temple in a chest at the foot of the temple, and The Arenas and Those in White from Shifters. Until then their right pages are torn out.
- **Advancements** like the ones of vanilla, in a tab of their own. Extended adds its own to the same tab, up to The Founder (moth, 1 January 2027). They don't say where a beast lives or what it gives.

## Dying to a beast
Your things stay at the lair, every rune you carry loses one use, and you are cursed with a lasting bad effect: Heavy Limbs (slower), Thin Blood (two hearts fewer) or Hollow Gut (hungry twice as fast). Any beast can leave any of them. Milk doesn't remove it. Beating the same kind of beast lifts it (my pick).

**Books with a rune** become cursed books, whether a beast or an Archivist kills you (moth, 30 December 2026): Binding or Vanishing by chance, next to the enchantment they already had. This stays on the book for good (my pick). The one curse on your gear from an Archivist comes on top.

**Dying to an Archivist or the Keymaster** (moth, 30 December 2026): every rune you carry loses one use here too, and one item you wore or had in your hotbar gets a normal curse of the game: Binding on armor, Vanishing on anything else. Vanishing only counts from the next death on (my pick). Beating any Archivist lifts it (my pick).

**Night hunters:** the Omen Cat and the Glutton Hound are for the add-on (moth, 30 December 2026). The base mod has no nights with them, no spawn eggs and no commands for them. They roam the Rune Wilds and no longer come in the Overworld.

## The big vanilla bosses
- **Ender Dragon:** twice its normal health (400), a few new attacks. The wind of its wings throws you 15 blocks into the sky on Hard, less on the easier difficulties. The first win gives +2 to every enchantment on your runed items, every later one +1. Normal maximums.
- **Wither:** one and a half times its normal health (450), a few new attacks, normal drops. Below half health it calls three wither skeletons, and three more 30 seconds after the last of them is dead. The first win gives +1 to every enchantment on your runed items. Later wins give 3 full runes instead.

## Settings
Every change to vanilla has an on/off setting for mod packs, in `SpellbeastsConfig`.

## Saved for the add-on, "Spellbeasts Extended"
**Never delete any of this.** It is a mod of its own, in `extended/`: the night hunters (Omen Cat, Glutton Hound), the beast dens, the Bookwild, runesilver gear and armor that goes past maximum levels and mixes clashing enchantments, End enchantments. The original mod is also saved in full in the project files, `original-spellbeasts/`.

**Taken out** (moth, 1 January 2027): the eight old big bosses with their arenas, fortresses, keys and hammers, the Elder beasts and the Keymaster's fortress fight. The Shifters, the spell bosses in their lairs and The Founder took their place. How they looked is saved in `versions/old-big-bosses/`, with the commit that still has them.

**Catching beasts is gone** (moth, 1 January 2027: "it's not Pokemon mod"): no heated weapons, no beast in a weapon, tool or book, no essence, no feeding, no pairs, no beasts that break out of gear or help from a book, and no list of tricks somebody has worked out. The powers a beast gave to gear are out too (moth). What stays: sleeping beasts, cursed nights and curses on the player. A beaten beast gives what it gives in the base mod. How it was is saved in `versions/beast-catching/`, and the last commit that has it is `5d12b5f8`.

**Roaming beasts are gone** (moth, 1 January 2027: "So no roaming. Not for extended, not for normal."): with them went the sure beast of the first nights, bait, the one that got away, the pawprints to a beast outside and the advancement "Something Out There". Nothing in the progression needed them. The last commit that has them is `a8641fb1`.

**Out of play** (moth, 1 January 2027): the Page Glider is gone, see `versions/page-glider/`. Thorns only come from golden trees that grow, wild or from a sapling, and nobody can craft them.

**Blocks** (moth, 1 January 2027): plants come along whole only with shears. Turf and moss spread over wild soil and turn back into it under a block, like grass. The altar's tablets are used up when The Founder is beaten. Rune stones glow red, and only while the runes merge. The red dusk trees give Duskwood, the white ones Whitewood and the golden ones Bleached wood, each with everything the game's own woods have. Leaf litter is the game's own in red, white and gold, mixed with its brown one. The Ghostpetal is called White Ice Bloom. Rune stones, runes and fragments are black and silver with red, never blue.

**Stones and woods do what the game's own do** (moth, 1 January 2027). Every recipe that takes any wood takes ours. Every stone has stairs, slabs and walls, crafted or cut in the stonecutter, and the ones that aren't bricks also a button and a pressure plate. Wild Rock is the cobblestone of its land: furnaces, brewing stands and stone tools can be made of it, and it needs a pickaxe (my picks).

**Duskwood** is charred black since 1 January 2027, because its brown was too close to dark oak. It fits the red and black of its land (moth).

**Rune Portal** (moth, 1 January 2027): three by three blocks, like the End portal. Redstone in the four corners, and on each side a keystone between two polished blackstone bricks. Nothing in it may come from the Rune Wilds. A keystone is made of six blackstone with iron ingot, rune and redstone dust between them, from top to bottom (moth). Four key fragments make the Rune Key on a Rune Stone, the same way rune fragments make a rune, and the two kinds don't mix. No text says how the key works, and one has to look at the key or its block to turn it. The key goes in where you can see it, a click turns it, and another one takes it out. A lock stays turned without its key, and mining it locks it again. The line on a lock runs along the ring, and points at the portal once its key has turned. Inside is a thin sheet at 3/4 height, like the End portal's: dark with stars, and red light that slowly swells from its middle. One can't see through it from below. No swirl, no circle of runes, no drifting. The light along the sides stays. Not much rises out of it: about 70% old runes, the same as on the keystones, and 30% red sparks (moth). It opens with exactly this ring and nothing else: every block in its place, and all four slots turned inwards (moth). Breaking any block of the ring closes the whole portal. It works like a Nether portal: 1 block there is 128 at home, measured from the middle block, the other end builds itself and one comes out beside it. Texts in the game never say which blocks the ring takes. The way out of the colosseum looks the same and stays in the Rune Wilds: it leads to your bed there, or else to where you first arrived (moth). So a bed there sets your spawn, but one can't sleep in it, because it never gets dark (my pick).

**Toxic cave air** (moth, 1 January 2027): deep down in the Rune Wilds the air is toxic. A meter like the bubbles under water, but of toxic symbols, runs out, the player gets slower as if freezing, and mould in pixels, like the frost of powder snow, grows over the view from the edges, dark green to black. Once it is empty the player chokes: a heart every second, whatever they wear (moth, 1 January 2027, because netherite could stand it forever). Dark green fog fills the caves, so that a new player sees why, and it clears around a flame. Candles, torches and fire burn the toxins away around them, and there the meter fills up again slowly. My picks: the symbols are skulls, it takes 90 seconds to run out and 30 to fill, an empty meter costs up to 45% of the speed, Resistance doesn't help and a full stomach doesn't heal while choking, and the clean air reaches 5 blocks. Lanterns and campfires count too. Flames don't go out by themselves any more, because torches can't. The ruins and the cave arena have clean air.

**Mushrooms of the Rune Wilds** (moth, 2 January 2027): the black poison caps with green spots grow only in the caves, as one, two or three in a block at random, also when a player places one, and always drop one. The red and yellow mushroom is no poison cap: it is the Firecap, it drips magma, and it sets whoever touches it on fire. My picks: its name, two seconds of fire like the ember bloom, and that it grows only in the Red Forest, no longer at the Black Lakes, in the caves or in the cave arena.

**Plants of the White Grove and the Golden Plains** (moth, 2 January 2027): the White Grove has a fern of its own that does nothing, and many more brambles grow on the Golden Plains. My picks: the name Frost Fern, its pale fronds on dusk red ribs, and how many there are. A puffball that bursts into white dust and a pod that rattles and calls beasts were tried, and moth wants neither.

**White Ice** never melts, not beside light or lava, and is as slippery as blue ice (moth, 1 January 2027).

**Cursed nights are only in the Rune Wilds** (moth, 1 January 2027: "Cursed nights are only once every 5 nights in the Rune Wilds", and not "in the overworld"). Every fifth night, by the clock of the Overworld, because the Rune Wilds have no days of their own. A bell tolls three times, the sun goes down and the sky turns green-black, for everybody who is there. My picks: Clingers come until the morning, one every one and a half to two and a half minutes for each player, and go up in smoke at dawn.

**The Clinger is back** (moth, 1 January 2027: it "spawns alongside the mobs, but it spawns a little more frequently maybe, and it's everywhere. It's in every biome"). It comes to all lands and caves of the Rune Wilds, but only on a cursed night, which has a green sky (moth, 2 January 2027: its page should say "everywhere during a green night"). Later that day moth gave it a new fight, because holding on to a back is the leech's: it only crawls, very fast and without a rest, jumps from the ground at your face, goes through you, makes you blind, and comes back in black mist where it jumped from. My picks: 4 seconds of blindness, no more drop from above, three quick claws as its basic attack, and if its jump misses, it lies on the ground for a second.

**Curse beasts are plain sword fights** (moth, 1 January 2027): none of them has a counter, such as rotten food or a wall, and nothing opens them. The Glutton Hound doesn't care about food at all: it takes none and heals from none. You try not to get hit. The Coffin Leech can only hold on to somebody whose back is turned to it, and then it bites four times before it lets go, whatever they do. Every hit adds two and a half minutes of the curse, and nothing ends it early: beating a curse beast no longer lifts it. moth wasn't quite sure about that last part, so the setting `winLiftsCurses` in `config/spellbeasts_extended.json` brings the old way back. My pick: dying to a curse beast adds ten minutes, because a curse that only a win ended would stay forever.

**Roaming curse beasts** (moth, 1 January 2027): only curse beasts roam the Bookwild. They are animals of witchcraft, cartoon-like and out of proportion, and the Glutton Hound sets the bar. Their curses are on the player, like a potion effect that can't be removed, and never on gear. Every hit adds two and a half minutes of that beast's curse, and dying to one costs a use of every rune like dying to any other beast. moth chose the looks, the lands and the curses: Black Spires goat, cat and vulture, Red Forest hound, snake and goat, White Grove cat, hound and goat, Golden Plains vulture, snake and hound, and in the Black Lakes only anglers, in groups of 3 to 6, with one to three groups depending on the lake. The caves have the leech, the rat and the snail. My picks: the fights and their numbers. The anglers are a surprise (moth): they swim deep in the oil like fish, never come for anybody on land, and swarm whoever gets in. Every curse beast has plain hits with a part of its body, one of the eight basic attacks, and one rare attack that only that animal has (moth). Which ones those are is my pick, see `docs/FIGHTS.md`.

## Done means
Everything above is in the game. The automatic tests pass. Every beast, lair and building has been looked at in pictures from the running game. One jar for each of the two mods, and a short guide on what to try first.
