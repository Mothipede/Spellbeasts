package dev.spellbeasts.client.boss.nineswords;

import dev.spellbeasts.boss.nineswords.NineSwordsModule;
import dev.spellbeasts.client.Shown;
import dev.spellbeasts.client.beast.nineblades.NineBladesRenderer;

/** Shows Nine Swords, which looks like the one of the base mod. */
public final class NineSwordsClientModule {
    public static void register() {
        Shown.entity(NineSwordsModule.TYPE.entity(), context -> new NineBladesRenderer<>(context, NineSwordsModule.TYPE.attacks()));
    }

    private NineSwordsClientModule() {
    }
}
