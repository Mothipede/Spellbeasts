package dev.spellbeasts.client.beast.squid;

import dev.spellbeasts.beast.squid.SquidModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.NoopRenderer;

/** Shows the Inkhook. The end of its tentacle is part of its model, so what can be hit there is drawn as nothing. */
public final class SquidClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("squid", SquidShape::createLayer);

    public static void register() {
        Shown.entity(SquidModule.TYPE.entity(), SquidRenderer::new);
        Shown.entity(SquidModule.CLUB, NoopRenderer::new);
    }

    private SquidClientModule() {
    }
}
