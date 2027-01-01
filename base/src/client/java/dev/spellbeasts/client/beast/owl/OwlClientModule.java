package dev.spellbeasts.client.beast.owl;

import dev.spellbeasts.beast.owl.OwlModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Hooktalon. */
public final class OwlClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("owl", OwlShape::createLayer);

    public static void register() {
        Shown.entity(OwlModule.TYPE.entity(), OwlRenderer::new);
    }

    private OwlClientModule() {
    }
}
