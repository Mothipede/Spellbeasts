package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.emberwolf.Emberwolf;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;

/** Adds a beast and a curse beast, so that the tests don't depend on what the real ones do. */
public final class ExtendedTestMod implements ModInitializer {
    static BeastType<Emberwolf> testBeast;
    static BeastType<Emberwolf> testCurse;

    @Override
    public void onInitialize() {
        // Only for the server tests. It has no renderer, so a client couldn't show it.
        if (FabricLoader.getInstance().getEnvironmentType() == EnvType.SERVER) {
            testBeast = BeastType.builder("test_beast", Emberwolf::new).health(30).speed(5).register();
            BeastTraits.add(testBeast, beast -> beast.noticesWithin(0));
            testCurse = BeastType.builder("test_curse", Emberwolf::new).health(30).speed(5).register();
            BeastTraits.add(testCurse, beast -> beast.noticesWithin(0).curse());
        }
    }
}
