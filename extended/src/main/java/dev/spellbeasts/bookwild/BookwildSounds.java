package dev.spellbeasts.bookwild;

import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;

/** The sounds of a portal and of the plants. What they play is in {@code src/main/sounds}, in portal.json and plants.json. */
public final class BookwildSounds {
    public static final SoundEvent PORTAL_TRAVEL = ModSounds.register("block.bookwild_portal.travel");
    public static final SoundEvent PUFF_BURST = ModSounds.register("block.snow_puff.burst");
    public static final SoundEvent PODS_RATTLE = ModSounds.register("block.rattle_pod.rattle");

    private BookwildSounds() {
    }

    /** Does nothing itself: calling it loads this class, and that registers the fields above. */
    static void register() {
    }
}
