package dev.spellbeasts;

import dev.spellbeasts.beast.Hunts;
import dev.spellbeasts.beast.LostBeasts;
import dev.spellbeasts.beast.ThrownChainedBook;
import dev.spellbeasts.beast.Tracks;
import dev.spellbeasts.config.ExtendedCondition;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.item.BeastBook;
import dev.spellbeasts.item.Heating;
import dev.spellbeasts.item.ModComponents;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.power.PowerEvents;
import dev.spellbeasts.rune.RuneItems;
import dev.spellbeasts.util.Later;
import dev.spellbeasts.util.ModSounds;
import dev.spellbeasts.util.ModStats;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Where the mod starts, on clients and dedicated servers alike. */
public final class Spellbeasts implements ModInitializer {
    public static final String MOD_ID = "spellbeasts";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    /** An id of this mod, for example {@code spellbeasts:emberwolf}. */
    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        SpellbeastsConfig.load();
        ExtendedCondition.register();
        ModComponents.register();
        ModSounds.register();
        ModStats.register();
        ModItems.register();
        RuneItems.register();
        BeastBook.register();
        Heating.register();
        Later.register();
        LostBeasts.register();
        PowerEvents.register();
        Hunts.register();
        ThrownChainedBook.register();
        Tracks.register();
        SpellbeastsCommand.register();
        Modules.registerAll();
    }
}
