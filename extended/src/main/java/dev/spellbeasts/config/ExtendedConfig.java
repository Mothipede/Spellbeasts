package dev.spellbeasts.config;

import dev.spellbeasts.SpellbeastsExtended;

/** {@code config/spellbeasts_extended.json}, read once at start. */
public final class ExtendedConfig implements ConfigFile.Settings {
    private static ExtendedConfig instance = new ExtendedConfig();

    /** How long a heated item stays red hot, in seconds. */
    public int heatSeconds = 300;
    /** Whether the strongest beast in a dead player's gear breaks out. Never happens while keepInventory is on. */
    public boolean breakoutOnDeath = true;
    /** Multiplies the chance that a hunt starts. 0 turns natural spawns off. */
    public double spawnRate = 1.0;
    /** Whether new players see a few lines above the hotbar that explain the basics, each once or a few times ever. */
    public boolean hints = true;
    /**
     * Whether enchanting tables offer nothing above level II until a hammer improves them. Books, loot and villagers are
     * never touched. Turn it off to keep vanilla enchanting, for example in an old world.
     */
    public boolean weakEnchantingTables = true;
    /** Whether the Clinger, the Gone Cat and the Glutton Hound come on rare nights. They have at least level 3. */
    public boolean nightHunters = true;
    /** How many minutes every blow of a curse beast adds to its curse. 0 means that only dying to one curses you. */
    public double curseMinutesPerBlow = 1;

    /**
     * How many blocks at home one block in the Bookwild counts for. A block in the Nether counts for 8, so with 128 one here is as
     * good as 16 there. Decide on it before anybody builds a portal, because a change
     * moves where new ones lead. Portals that somebody has gone through already keep their other end.
     */
    public double bookwildRatio = 128;
    /** Whether a portal to the Bookwild only opens in a world whose Ender Dragon has been beaten. */
    public boolean portalNeedsDragon = true;
    /** The old way into the Bookwild: a beast book used on one of two chiseled bookshelves. It goes around the portal and all it takes. */
    public boolean bookshelfDoorways = false;

    public static ExtendedConfig get() {
        return instance;
    }

    public static void load() {
        instance = ConfigFile.load(SpellbeastsExtended.MOD_ID, ExtendedConfig.class, new ExtendedConfig());
    }

    @Override
    public void clamp() {
        heatSeconds = Math.clamp(heatSeconds, 5, 86400);
        bookwildRatio = Double.isFinite(bookwildRatio) ? Math.clamp(bookwildRatio, 1, 1024) : 128;
        spawnRate = Double.isFinite(spawnRate) ? Math.clamp(spawnRate, 0.0, 20.0) : 1.0;
        curseMinutesPerBlow = Double.isFinite(curseMinutesPerBlow) ? Math.clamp(curseMinutesPerBlow, 0.0, 60.0) : 1.0;
    }
}
