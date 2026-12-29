package dev.spellbeasts.util;

import dev.spellbeasts.Spellbeasts;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * Registers sound events. Each module keeps its sounds as constants in its own class and describes them in
 * {@code src/main/sounds/<module>.json}, which the build merges into {@code sounds.json}.
 */
public final class ModSounds {
    /** An item turns red hot. */
    public static final SoundEvent ITEM_HEAT = register("item.heat");
    /** A hot item goes cold in water. */
    public static final SoundEvent ITEM_QUENCH = register("item.quench");
    /** A beast goes into the item that killed it. */
    public static final SoundEvent BEAST_BIND = register("beast.bind");
    /** A beast breaks out of a dead player's gear or of an item that broke. */
    public static final SoundEvent BEAST_BREAKOUT = register("beast.breakout");
    /** A trick has worked: the beast is open and takes double damage. */
    public static final SoundEvent BEAST_OPEN = register("beast.open");

    /** A sleeping beast breathes. */
    public static final SoundEvent BEAST_SLEEP = register("beast.sleep");

    /** @param path for example {@code "beast.emberwolf.howl"}, the same as the key in the sounds file */
    public static SoundEvent register(String path) {
        Identifier id = Spellbeasts.id(path);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    /** Loads this class, which registers the shared sounds above. */
    public static void register() {
    }

    private ModSounds() {
    }
}
