package dev.spellbeasts.config;

import dev.spellbeasts.SpellbeastsExtended;

/** {@code config/spellbeasts_extended.json}, read once at start. */
public final class ExtendedConfig implements ConfigFile.Settings {
    private static ExtendedConfig instance = new ExtendedConfig();

    /** How often curse beasts come in the Bookwild. 2 is twice as often, and with 0 none roams there. */
    public double spawnRate = 1.0;
    /** Every how many nights the night is cursed in the Bookwild. 0 means never. */
    public int cursedNightEvery = 5;
    /** How many minutes every hit of a curse beast adds to its curse. 0 means that only dying to one curses you. */
    public double curseMinutesPerHit = 2.5;
    /** How many minutes more it is for whoever dies to one. */
    public double curseMinutesPerDeath = 10;
    /** Whether beating any curse beast lifts the curses of all of them. Then the curse of one that kills you stays until you do. */
    public boolean winLiftsCurses = false;

    /**
     * How many blocks at home one block in the Bookwild counts for. A block in the Nether counts for 8, so with 128 one here is as
     * good as 16 there. Decide on it before anybody builds a portal, because a change
     * moves where new ones lead. Portals that somebody has gone through already keep their other end.
     */
    public double bookwildRatio = 128;
    /** Whether a portal to the Bookwild only opens in a world whose Ender Dragon has been beaten. */
    public boolean portalNeedsDragon = true;

    public static ExtendedConfig get() {
        return instance;
    }

    public static void load() {
        instance = ConfigFile.load(SpellbeastsExtended.MOD_ID, ExtendedConfig.class, new ExtendedConfig());
    }

    @Override
    public void clamp() {
        bookwildRatio = Double.isFinite(bookwildRatio) ? Math.clamp(bookwildRatio, 1, 1024) : 128;
        cursedNightEvery = Math.max(0, cursedNightEvery);
        spawnRate = Double.isFinite(spawnRate) ? Math.clamp(spawnRate, 0.0, 20.0) : 1.0;
        curseMinutesPerHit = Double.isFinite(curseMinutesPerHit) ? Math.clamp(curseMinutesPerHit, 0.0, 60.0) : 2.5;
        curseMinutesPerDeath = Double.isFinite(curseMinutesPerDeath) ? Math.clamp(curseMinutesPerDeath, 0.0, 600.0) : 10.0;
    }
}
