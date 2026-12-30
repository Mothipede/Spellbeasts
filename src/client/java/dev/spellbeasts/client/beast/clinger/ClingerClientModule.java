package dev.spellbeasts.client.beast.clinger;

import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Clinger. */
public final class ClingerClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("clinger", ClingerShape::createLayer);

    public static void register() {
        Shown.entity(ClingerModule.TYPE.entity(), ClingerRenderer::new);
    }

    private ClingerClientModule() {
    }
}
