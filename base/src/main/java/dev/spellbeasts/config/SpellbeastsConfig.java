package dev.spellbeasts.config;

import dev.spellbeasts.Spellbeasts;

/** {@code config/spellbeasts.json}, read once at start. Missing or broken values fall back to safe defaults. */
public final class SpellbeastsConfig implements ConfigFile.Settings {
    private static SpellbeastsConfig instance = new SpellbeastsConfig();

    /** Blocks from the world spawn for each extra beast level (at most three levels). */
    public int blocksPerLevel = 1200;
    /** Highest level at which wild beasts appear, in every dimension (1 to 7). */
    public int maxWildLevel = 5;
    // Each of these turns one change off, for packs that want something else there.
    /** Whether a win over a beast raises an enchantment on items with a rune, and anvils put runes on items. */
    public boolean runes = true;
    /** Levels that putting a rune on an item costs. It never rises. */
    public int runeCost = 5;
    /** Whether enchanting tables make maps to lairs instead of enchanting. */
    public boolean beastMaps = true;
    /** Whether librarians sell rune fragments and no enchanted books. */
    public boolean librarianRunes = true;
    /** Of how many lairs one holds a rare beast. 0 for none. */
    public int rareLairOneIn = 20;
    /** After how many beaten lairs without a spell boss the next one is sure to hold one. 0 for no spell bosses. */
    public int spellBossAfterAtMost = 40;
    /** Whether the walls of a lair can't be mined while its beast lives. */
    public boolean lairWallsHold = true;
    /** Whether a player who is killed by a beast or a Binder is cursed and their runes lose a use. */
    public boolean deathCurse = true;
    /** Whether the Keymaster and his hold can be found. */
    public boolean keymaster = true;
    /** The first win over each kind of beast, and over each rare one, leaves a small one for the shelf. */
    public boolean trophies = true;
    /** Whether a tame wolf stops, stares and growls when it smells a lair that nobody has beaten. */
    public boolean dogsSmellLairs = true;
    /** Whether the Ender Dragon and the Wither are stronger, fight in new ways and raise enchantments. */
    public boolean strongerDragon = true;
    public boolean strongerWither = true;

    public static SpellbeastsConfig get() {
        return instance;
    }

    public static void load() {
        instance = ConfigFile.load(Spellbeasts.MOD_ID, SpellbeastsConfig.class, new SpellbeastsConfig());
    }

    @Override
    public void clamp() {
        blocksPerLevel = Math.max(blocksPerLevel, 1);
        maxWildLevel = Math.clamp(maxWildLevel, 1, 7);
        runeCost = Math.clamp(runeCost, 1, 39);
        spellBossAfterAtMost = Math.max(spellBossAfterAtMost, 0);
        rareLairOneIn = Math.max(rareLairOneIn, 0);
    }
}
