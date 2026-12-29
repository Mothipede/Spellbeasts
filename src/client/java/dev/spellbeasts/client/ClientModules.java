package dev.spellbeasts.client;

import dev.spellbeasts.client.beast.clinger.ClingerClientModule;
import dev.spellbeasts.client.beast.emberwolf.EmberwolfClientModule;
import dev.spellbeasts.client.beast.gluttonhound.GluttonHoundClientModule;
import dev.spellbeasts.client.beast.gonecat.GoneCatClientModule;
import java.util.List;

/** The client half of every feature module; see {@code Modules} in the common code. */
final class ClientModules {
    private static final List<Runnable> ALL = List.of(
            EmberwolfClientModule::register,
            GoneCatClientModule::register,
            ClingerClientModule::register,
            GluttonHoundClientModule::register,
            CursedSky::register
    );

    static void registerAll() {
        ALL.forEach(Runnable::run);
    }

    private ClientModules() {
    }
}
