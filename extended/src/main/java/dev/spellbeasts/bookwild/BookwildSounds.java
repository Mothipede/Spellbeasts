package dev.spellbeasts.bookwild;

import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;

/** The sound of going through a portal. What it plays is in {@code src/main/sounds/portal.json}. */
public final class BookwildSounds {
    public static final SoundEvent PORTAL_TRAVEL = ModSounds.register("block.bookwild_portal.travel");

    private BookwildSounds() {
    }

    /** Does nothing itself: calling it loads this class, and that registers the field above. */
    static void register() {
    }
}
