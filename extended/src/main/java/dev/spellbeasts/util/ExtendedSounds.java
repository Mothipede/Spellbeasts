package dev.spellbeasts.util;

import net.minecraft.sounds.SoundEvent;

/** The sounds that belong to no beast or place. */
public final class ExtendedSounds {
    /** A shapeshifter turns into a beast, and back into itself. */
    public static final SoundEvent PULL = ModSounds.register("keymaster.pull");
    public static final SoundEvent RETURN = ModSounds.register("keymaster.return");

    /** Loads this class, which registers the sounds. */
    public static void register() {
    }

    private ExtendedSounds() {
    }
}
