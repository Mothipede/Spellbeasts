package dev.spellbeasts.util;

import net.minecraft.sounds.SoundEvent;

/** The sounds that belong to no beast's power, boss or place. */
public final class ExtendedSounds {
    /** An item turns red hot. */
    public static final SoundEvent ITEM_HEAT = ModSounds.register("item.heat");
    /** A hot item goes cold in water. */
    public static final SoundEvent ITEM_QUENCH = ModSounds.register("item.quench");
    /** A beast breaks out of a dead player's gear or of an item that broke. */
    public static final SoundEvent BEAST_BREAKOUT = ModSounds.register("beast.breakout");
    /** The Catcher takes a beast. */
    public static final SoundEvent ROB = ModSounds.register("binder.rob");
    /** The Keymaster pulls a beast out of an item, and it jumps back in. */
    public static final SoundEvent PULL = ModSounds.register("keymaster.pull");
    public static final SoundEvent RETURN = ModSounds.register("keymaster.return");

    /** Loads this class, which registers the sounds. */
    public static void register() {
    }

    private ExtendedSounds() {
    }
}
