package dev.spellbeasts.client;

import dev.spellbeasts.client.beast.anvilback.AnvilbackClientModule;
import dev.spellbeasts.client.beast.emberwolf.EmberwolfClientModule;
import dev.spellbeasts.client.beast.quarrymole.QuarrymoleClientModule;
import dev.spellbeasts.client.boss.grandmothershell.GrandmotherShellClientModule;
import dev.spellbeasts.client.boss.oldcinder.OldCinderClientModule;
import java.util.List;

/** The client half of every feature module; see {@code Modules} in the common code. */
final class ClientModules {
    private static final List<Runnable> ALL = List.of(
            EmberwolfClientModule::register,
            QuarrymoleClientModule::register,
            AnvilbackClientModule::register,
            OldCinderClientModule::register,
            GrandmotherShellClientModule::register
    );

    static void registerAll() {
        ALL.forEach(Runnable::run);
    }

    private ClientModules() {
    }
}
