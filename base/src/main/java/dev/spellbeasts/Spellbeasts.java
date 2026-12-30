package dev.spellbeasts;

import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.rune.RuneItems;
import dev.spellbeasts.util.Later;
import dev.spellbeasts.util.ModSounds;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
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
        ModSounds.register();
        ModItems.register();
        RuneItems.register();
        Later.register();
        SpellbeastsCommand.register();
        Modules.registerAll();
        // Mods built on this one come after everything that they add to.
        FabricLoader.getInstance().getEntrypoints(MOD_ID, ModInitializer.class).forEach(ModInitializer::onInitialize);
    }
}
