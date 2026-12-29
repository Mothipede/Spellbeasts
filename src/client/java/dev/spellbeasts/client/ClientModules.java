package dev.spellbeasts.client;

import dev.spellbeasts.client.beast.anvilback.AnvilbackClientModule;
import dev.spellbeasts.client.beast.clinger.ClingerClientModule;
import dev.spellbeasts.client.beast.emberwolf.EmberwolfClientModule;
import dev.spellbeasts.client.beast.gluttonhound.GluttonHoundClientModule;
import dev.spellbeasts.client.beast.gonecat.GoneCatClientModule;
import dev.spellbeasts.client.beast.hushmoth.HushmothClientModule;
import dev.spellbeasts.client.beast.quarrymole.QuarrymoleClientModule;
import dev.spellbeasts.client.beast.razorback.RazorbackClientModule;
import java.util.List;

/** The client half of every feature module; see {@code Modules} in the common code. */
final class ClientModules {
    private static final List<Runnable> ALL = List.of(
            EmberwolfClientModule::register,
            HushmothClientModule::register,
            RazorbackClientModule::register,
            QuarrymoleClientModule::register,
            AnvilbackClientModule::register,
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
