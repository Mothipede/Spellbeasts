package dev.spellbeasts.client.beast.kitefox;

import dev.spellbeasts.beast.kitefox.KitefoxModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Kitefox. */
public final class KitefoxClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("kitefox", KitefoxShape::createLayer);

    public static void register() {
        Shown.entity(KitefoxModule.TYPE.entity(), KitefoxRenderer::new);
    }

    private KitefoxClientModule() {
    }
}
