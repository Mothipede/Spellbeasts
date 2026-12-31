package dev.spellbeasts.client.beast.cinder;

import dev.spellbeasts.beast.cinder.CinderModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows Old Cinder. */
public final class CinderClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("cinder", CinderShape::createLayer);

    public static void register() {
        Shown.entity(CinderModule.TYPE.entity(), CinderRenderer::new);
    }

    private CinderClientModule() {
    }
}
