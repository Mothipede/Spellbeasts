# Spellbeasts: what to try first

**Install:** Minecraft 26.4.1 with Fabric Loader and Fabric API. Put `spellbeasts-0.1.0.jar` in the `mods` folder. Make a new world: lairs, camps and holds only appear in land that hasn't been visited yet. Turn cheats on, so that the commands below work.

## The quick look (15 minutes)
1. Type `/spellbeasts kit`. You get diamond gear with runes on it, an enchanting table with all its bookshelves, empty maps, lapis, and the item for every kind of land.
2. Type `/spellbeasts summon emberwolf` and fight it. Win, and an enchantment on up to four of your runed items goes up by one. Look at your items to see which.
3. Type `/spellbeasts rare emberwolf`. Rare ones are about one in twenty: more to them, more attacks that use it, and two levels on up to three items for a win.
4. Put the enchanting table down. It makes maps now: a map, empty or drawn, three lapis, and two of something natural that stands for the land you want (bones for the dry lands, for example). Bookshelves around it take it from level 1 to level 4, which are the sizes that the game's own maps have. A map only finds lairs that are on it, so larger ones find more, and at level 4 a map takes only one lapis and one item. Take the finished map from the slot on the right. It is a normal map of the land around you, but enchanted. Hold it and follow the pawprints to a lair. Close to it the small runes that come off them begin to tremble.
5. Beat what lives there. While it is alive you can't dig through the walls. The chest stays locked until then too, and the win has to be yours: if mostly lava, TNT or a pet killed the beast, you get nothing and a new one comes.

After that, swap `emberwolf` for any other name the command suggests. `bat` is your bat. `dart_frog` pulls you in with its tongue and kicks you away.

**Spell bosses:** `/spellbeasts summon` with `stormheron`, `nine_blades` (Nine Swords), `thousandshard`, `cinder` (Old Cinder), `quiet_one` or `mother_shell` (Grand Shell). They move into ordinary lairs now and then, rarer than the rare beasts, and a win gives two levels on up to four items. `/spellbeasts rare stormheron` shows the super rare white one with its halo, and so on for the others. The first win over a super rare one gives a living trophy.

Every beast has two skins. `/spellbeasts compare bat` puts them side by side, usual and rare. Which one you meet is chance. The Archivists and the Keymaster have two as well.

## The real way, from an empty world
- **Fragments:** raid Archivist camps, or buy them from librarians. Librarians no longer sell enchanted books.
- **Rune:** four fragments on a rune stone.
- **On your gear:** anvil, item and rune, always 5 levels. A rune lasts three wins.
- **Or on a book:** anvil, one book and a rune, same price. The next win makes it an enchanted book, which you can put on gear later. Another rune and the right beast raise it by one, up to the normal maximum. Leave your good gear at home if you like, but die with a runed book on you and it becomes a cursed book.
- **Map, lair, beast.** Each beast gives its own enchantments. Which ones, and what lives where, is for you to find out. For now, these things make the maps:

| Land | Item for the map | Land | Item for the map |
|---|---|---|---|
| Water | Kelp | Grasslands | Wheat seeds |
| Forests | Leaf litter | Wetlands | Brown mushroom |
| Cold Lands | Snowball | Highlands | Feather |
| Dry Lands | Bone | Jungles | Stick |
| Caves | String | Deep Caves | Fermented spider eye |
| Nether | Glowstone dust |  |  |

## Also worth finding
- **Rune stone:** craft one from three polished blackstone bricks, three slabs of them and a redstone dust (bricks, redstone, bricks in the top row, one brick below the redstone, the slabs at the bottom), and hold right click on it with four fragments.
- **Archivists:** walk into a camp. They leave you alone and their barrel is locked, until you hit one. Let a Catcher hit you with his chain while you hold a sword, and go and get it back. Half of the camps have a lore page in the barrel, which goes into your bestiary by itself, and some barrels a map to the Keymaster.
- **The Keymaster** in his hold: `/locate structure spellbeasts:keymaster_hold`. Camps: `/locate structure spellbeasts:binder_camp`.
- **Dying to a beast** curses you: you are slower, have two hearts fewer or get hungry twice as fast. Beating one of its kind lifts it.
- **Dying to an Archivist or the Keymaster** curses something you wear or have in your hotbar: Binding on armor, Vanishing on anything else. Beating any Archivist lifts it.
- Either way, every rune you carry loses a use, and books with a rune become cursed books.
- **The Ender Dragon and the Wither** fight in new ways, and raise every enchantment on your runed items.
- **Every beast has one trick** that makes it easier. None is needed. Try what feels sensible: water on fire, a wall in front of something that charges. **Bosses have none:** just fight. Hit one hard for a few seconds and it staggers, which gives you a few free hits.
- **Your bestiary** is the small red book in your inventory, or press J. Look up a beast before you meet it and again after, and watch for a pulsing ribbon. Give a friend a lore page that you have twice.
- **A small extra** is waiting after your first win. Put it on a shelf and touch it.
- **Another small one:** take a tamed wolf with you when you explore, and watch it when it stops.

## If something is too much
Close the game and open `config/spellbeasts.json`. Nearly every change has its own switch there. Curse beasts and the Rune Wilds are in a mod of their own, Spellbeasts Extended. Put its jar next to this one to have them too.

## What to tell me
Which fights are too easy or too hard in diamond gear, which sounds are annoying, and which lairs look wrong. Those three are what I couldn't judge myself: I have looked at pictures of everything and the tests play the fights, but nobody has played it yet.
