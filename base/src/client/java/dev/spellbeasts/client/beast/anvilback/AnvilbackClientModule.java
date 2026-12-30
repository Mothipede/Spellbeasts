package dev.spellbeasts.client.beast.anvilback;

import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Anvilback and its boulder. */
public final class AnvilbackClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("anvilback", AnvilbackShape::createLayer);

    public static void register() {
        Shown.entity(AnvilbackModule.TYPE.entity(), AnvilbackRenderer::new);
        Shown.entity(AnvilbackModule.BOULDER, BoulderRenderer::new);
    }

    private AnvilbackClientModule() {
    }
}
