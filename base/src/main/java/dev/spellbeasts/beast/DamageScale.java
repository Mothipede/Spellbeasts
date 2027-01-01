package dev.spellbeasts.beast;

import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;

/**
 * How hard our creatures hit players on each difficulty. All numbers in the mod are for Hard, and the easier ones take a part of
 * that away. The game itself halves every blow on Easy and makes it half as strong again on Hard, which is far too much for
 * fights that are measured like these.
 */
public final class DamageScale {
    private static final float NORMAL = 0.8F;
    private static final float EASY = 0.6F;

    private DamageScale() {
    }

    /** Whether a blow goes by this and not by the game's own rule. What a helper does counts as its player's. */
    public static boolean appliesTo(DamageSource source) {
        return source.getEntity() instanceof Fighter;
    }

    /** What is left of the damage on Hard. */
    public static float of(Difficulty difficulty) {
        return switch (difficulty) {
            case PEACEFUL -> 0;
            case EASY -> EASY;
            case NORMAL -> NORMAL;
            case HARD -> 1;
        };
    }
}
