package dev.spellbeasts.util;

import dev.spellbeasts.Spellbeasts;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.stats.StatFormatter;
import net.minecraft.stats.Stats;

/** What the game counts for each player, as its own statistics screen shows it. */
public final class ModStats {
    /** Beasts taken into an item or a chained book. Cursed nights start after a few. */
    public static final Identifier BEASTS_CAUGHT = Spellbeasts.id("beasts_caught");

    public static void register() {
        Registry.register(BuiltInRegistries.CUSTOM_STAT, BEASTS_CAUGHT, BEASTS_CAUGHT);
        Stats.CUSTOM.get(BEASTS_CAUGHT, StatFormatter.DEFAULT);
    }

    private ModStats() {
    }
}
