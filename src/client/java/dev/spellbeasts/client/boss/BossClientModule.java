package dev.spellbeasts.client.boss;

import dev.spellbeasts.boss.BossModule;
import dev.spellbeasts.client.Shown;

/** Shows the marks on the floor that all bosses share. */
public final class BossClientModule {
    public static void register() {
        Shown.entity(BossModule.LINE, FloorLineRenderer::new);
        Shown.entity(BossModule.RING, FloorRingRenderer::new);
    }

    private BossClientModule() {
    }
}
