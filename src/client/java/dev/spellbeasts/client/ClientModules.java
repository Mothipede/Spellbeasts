package dev.spellbeasts.client;

import dev.spellbeasts.client.beast.emberwolf.EmberwolfClientModule;
import dev.spellbeasts.client.beast.goldwing.GoldwingClientModule;
import dev.spellbeasts.client.beast.quarrymole.QuarrymoleClientModule;
import java.util.List;

/** The client half of every feature module; see {@code Modules} in the common code. */
final class ClientModules {
    private static final List<Runnable> ALL = List.of(
            EmberwolfClientModule::register,
            GoldwingClientModule::register,
            QuarrymoleClientModule::register
    );

    static void registerAll() {
        ALL.forEach(Runnable::run);
    }

    private ClientModules() {
    }
}
