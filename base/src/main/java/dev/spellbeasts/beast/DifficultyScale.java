package dev.spellbeasts.beast;

import dev.spellbeasts.Spellbeasts;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * How hard everything of ours is for players on each difficulty. All numbers in the mod are for Hard, and the easier ones take a part
 * of that away. The game itself halves every blow on Easy and makes it half as strong again on Hard, which is far too much for
 * fights that are measured like these.
 */
public final class DifficultyScale {
    private static final float NORMAL = 0.8F;
    private static final float EASY = 0.6F;

    /** Ticks for which fire, poison and falls count as the work of the creature that struck a player. None of them lasts longer. */
    private static final int FOLLOWS_FOR = 120;
    /** The game time until which that goes. Never saved. The game remembers the attacker too, but forgets it once that is dead. */
    private static final AttachmentType<Long> STRUCK_UNTIL = AttachmentRegistry.create(Spellbeasts.id("struck_until"));

    private DifficultyScale() {
    }

    /** What is left of the numbers for Hard. */
    public static float of(Difficulty difficulty) {
        return switch (difficulty) {
            case PEACEFUL -> 0;
            case EASY -> EASY;
            case NORMAL -> NORMAL;
            case HARD -> 1;
        };
    }

    /** For what stays on Peaceful too, such as curses and toxic air. There it is like on Easy. */
    public static float ofLasting(Difficulty difficulty) {
        return Math.max(EASY, of(difficulty));
    }

    /** Whether a blow goes by this and not by the game's own rule. */
    public static boolean appliesTo(DamageSource source) {
        return source.getEntity() instanceof Fighter;
    }

    /**
     * What is left of this damage to a player. That goes for blows of our creatures, and also for the fire, the poison and the fall that
     * follow a blow within six seconds: the game doesn't know whose those are.
     */
    public static float damage(Player victim, DamageSource source, float onHard) {
        if (appliesTo(source)) {
            struck(victim);
        }
        boolean followsBlow = source.getEntity() == null && victim.level().getGameTime() < victim.getAttachedOrElse(STRUCK_UNTIL, 0L)
                && (source.is(DamageTypes.ON_FIRE) || source.is(DamageTypes.MAGIC) || source.is(DamageTypes.FALL));
        return appliesTo(source) || followsBlow ? onHard * of(victim.level().getDifficulty()) : onHard;
    }

    /** Call it for a player whom one of our creatures sets on fire without a blow. */
    public static void struck(Player victim) {
        victim.setAttached(STRUCK_UNTIL, victim.level().getGameTime() + FOLLOWS_FOR);
    }

    /** The effect that one of our creatures gives a player, shorter on the easier difficulties. */
    public static MobEffectInstance effect(Player victim, MobEffectInstance onHard, Entity source) {
        // Poison already hurts less, see above.
        boolean isScaled = source instanceof Fighter && onHard.getEffect().value().getCategory() == MobEffectCategory.HARMFUL && !onHard.is(MobEffects.POISON);
        float scale = of(victim.level().getDifficulty());
        return isScaled && scale > 0 && scale < 1 ? onHard.withScaledDuration(scale) : onHard;
    }
}
