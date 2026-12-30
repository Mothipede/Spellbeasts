package dev.spellbeasts.client.boss.nineswords;

import dev.spellbeasts.boss.nineswords.NineSwordsModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows Nine Swords and the blades that have come out of it. */
public final class NineSwordsClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("nine_swords", NineSwordsShape::createLayer);
    static final ModelLayerLocation BLADE_LAYER = Shown.layer("old_blade", OldBladeShape::createLayer);

    public static void register() {
        Shown.entity(NineSwordsModule.TYPE.entity(), NineSwordsRenderer::new);
        Shown.entity(NineSwordsModule.BLADE, OldBladeRenderer::new);
    }

    private NineSwordsClientModule() {
    }
}
