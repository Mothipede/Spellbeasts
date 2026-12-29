package dev.spellbeasts.client;

import dev.spellbeasts.client.beast.anvilback.AnvilbackClientModule;
import dev.spellbeasts.client.beast.emberwolf.EmberwolfClientModule;
import dev.spellbeasts.client.beast.quarrymole.QuarrymoleClientModule;
import dev.spellbeasts.client.beast.stormheron.StormheronClientModule;
import dev.spellbeasts.client.boss.longthunder.LongThunderClientModule;
import dev.spellbeasts.client.boss.oldcinder.OldCinderClientModule;
import dev.spellbeasts.client.lightning.LightningClientModule;
import java.util.List;

/** The client half of every feature module; see {@code Modules} in the common code. */
final class ClientModules {
    private static final List<Runnable> ALL = List.of(
            LightningClientModule::register,
            EmberwolfClientModule::register,
            StormheronClientModule::register,
            OldCinderClientModule::register,
            LongThunderClientModule::register,
            AnvilbackClientModule::register,
            QuarrymoleClientModule::register
    );

    static void registerAll() {
        ALL.forEach(Runnable::run);
    }

    private ClientModules() {
    }
}
