package dev.spellbeasts.client.boss;

import dev.spellbeasts.boss.FloorMarks;
import dev.spellbeasts.client.Shown;

/** Shows the marks on the floor of wide attacks. */
public final class FloorMarksClientModule {
    public static void register() {
        Shown.entity(FloorMarks.LINE, FloorLineRenderer::new);
        Shown.entity(FloorMarks.RING, FloorRingRenderer::new);
        Shown.entity(FloorMarks.BURST, BurstRenderer::new);
    }

    private FloorMarksClientModule() {
    }
}
