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
    /** A beast goes into the item that killed it. */
    public static final SoundEvent BEAST_BIND = register("beast.bind");
    /** The weight on the feet of a big beast. */
    public static final SoundEvent BEAST_STEP = register("beast.step");
    /** A trick has worked: the beast is open and takes double damage. */
    public static final SoundEvent BEAST_OPEN = register("beast.open");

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
