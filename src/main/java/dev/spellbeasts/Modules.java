package dev.spellbeasts;

import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.quarrymole.QuarrymoleModule;
import dev.spellbeasts.boss.BossModule;
import dev.spellbeasts.boss.grandmothershell.GrandmotherShellModule;
import dev.spellbeasts.boss.oldcinder.OldCinderModule;
import java.util.List;

/**
 * Every feature module, in the order they register. A module is one class with a {@code register()} method; this list is
 * the only line outside its own files that it needs.
 */
final class Modules {
    private static final List<Runnable> ALL = List.of(
            EmberwolfModule::register,
            QuarrymoleModule::register,
            AnvilbackModule::register,
            OldCinderModule::register,
            GrandmotherShellModule::register,
            BossModule::register
    );

    static void registerAll() {
        ALL.forEach(Runnable::run);
    }

    private Modules() {
    }
}
