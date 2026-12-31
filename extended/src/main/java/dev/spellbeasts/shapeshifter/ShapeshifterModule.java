package dev.spellbeasts.shapeshifter;

import dev.spellbeasts.item.ModItems;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;

/** The shapeshifters in the arenas of the Bookwild, and the boss of the bosses. */
public final class ShapeshifterModule {
    public static void register() {
        CreativeModeTabEvents.modifyOutputEvent(ModItems.TAB).register(output -> {
            for (Lands lands : Lands.values()) {
                output.accept(lands.piece());
            }
        });
    }

    private ShapeshifterModule() {
    }
}
