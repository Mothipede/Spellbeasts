package dev.spellbeasts.bookwild;

import dev.spellbeasts.Spellbeasts;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** The Bookwild's sound events. What they play is in {@code src/main/sounds/bookwild.json}. */
public final class BookwildSounds {
    public static final SoundEvent DOORWAY_OPEN = register("block.doorway.open");
    public static final SoundEvent DOORWAY_CLOSE = register("block.doorway.close");
    public static final SoundEvent DOORWAY_TRAVEL = register("block.doorway.travel");

    private BookwildSounds() {
    }

    /** The biomes name their ambient sounds in data, so those only have to exist here. */
    static void register() {
        for (String biome : new String[] {"shelves", "forest", "fen"}) {
            register("ambient.bookwild." + biome);
            register("ambient.bookwild." + biome + "_additions");
        }
        register("ambient.bookwild.blank_additions");
    }

    private static SoundEvent register(String name) {
        Identifier id = Spellbeasts.id(name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }
}
