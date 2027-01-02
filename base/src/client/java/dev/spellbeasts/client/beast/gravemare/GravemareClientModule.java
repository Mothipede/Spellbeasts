package dev.spellbeasts.client.beast.gravemare;

import dev.spellbeasts.beast.gravemare.GravemareModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Gravemare. */
public final class GravemareClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("gravemare", GravemareShape::createLayer);

    public static void register() {
        Shown.entity(GravemareModule.TYPE.entity(), GravemareRenderer::new);
    }

    private GravemareClientModule() {
    }
}
