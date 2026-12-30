package dev.spellbeasts.client.beast.gluttonhound;

import dev.spellbeasts.beast.gluttonhound.GluttonHoundModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Glutton Hound. */
public final class GluttonHoundClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("glutton_hound", GluttonHoundShape::createLayer);

    public static void register() {
        Shown.entity(GluttonHoundModule.TYPE.entity(), GluttonHoundRenderer::new);
    }

    private GluttonHoundClientModule() {
    }
}
