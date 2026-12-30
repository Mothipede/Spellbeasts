package dev.spellbeasts.client.beast.dartfrog;

import dev.spellbeasts.beast.dartfrog.DartfrogModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Dartfrog and its darts. */
public final class DartfrogClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("dart_frog", DartfrogShape::createLayer);
    static final ModelLayerLocation DART_LAYER = Shown.layer("dart_frog_dart", DartShape::createLayer);

    public static void register() {
        Shown.entity(DartfrogModule.TYPE.entity(), DartfrogRenderer::new);
        Shown.entity(DartfrogModule.DART, DartRenderer::new);
    }

    private DartfrogClientModule() {
    }
}
