package dev.spellbeasts.rune;

/**
 * What a win over a beast is worth.
 *
 * @param levels how far the enchantment rises on each item
 * @param items  the most items with a rune that it rises on
 */
public record Prize(int levels, int items) {
    public static final Prize ORDINARY = new Prize(1, 4);
    /** For a rare one of any kind: deeper, but on fewer items. */
    public static final Prize RARE = new Prize(2, 3);
    /** For a spell boss, also for a rare one. */
    public static final Prize BOSS = new Prize(2, 4);
}
