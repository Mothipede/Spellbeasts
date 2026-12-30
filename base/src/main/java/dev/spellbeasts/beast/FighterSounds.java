package dev.spellbeasts.beast;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

/**
 * What a fighter sounds like by itself. One whose sounds depend on something overrides the method of the game as well.
 *
 * @param ambient now and then, when it isn't fighting. Null if it has no voice
 */
public record FighterSounds(@Nullable SoundEvent ambient, SoundEvent hurt, SoundEvent death) {
    /** What the game gives every monster. */
    public static final FighterSounds VANILLA = new FighterSounds(null, SoundEvents.HOSTILE_HURT, SoundEvents.HOSTILE_DEATH);
}
