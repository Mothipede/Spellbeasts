package dev.spellbeasts;

import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.beast.quarrymole.QuarrymoleModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.boss.BossModule;
import dev.spellbeasts.boss.oldcinder.OldCinderModule;
import dev.spellbeasts.boss.quietone.TheQuietOneModule;
import java.util.List;

/**
 * Every feature module, in the order they register. A module is one class with a {@code register()} method; this list is
 * the only line outside its own files that it needs.
 */
final class Modules {
    private static final List<Runnable> ALL = List.of(
            EmberwolfModule::register,
            HushmothModule::register,
            RazorbackModule::register,
            QuarrymoleModule::register,
            AnvilbackModule::register,
            OldCinderModule::register,
            TheQuietOneModule::register,
            BossModule::register
    );

    static void registerAll() {
        ALL.forEach(Runnable::run);
    }

    private Modules() {
    }
}
