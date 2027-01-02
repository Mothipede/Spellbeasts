package dev.spellbeasts.client.beast.rimehare;

import dev.spellbeasts.beast.rimehare.RimehareModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Rimehare and the ice of its track. */
public final class RimehareClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("rimehare", RimehareShape::createLayer);
    static final ModelLayerLocation PLATE_LAYER = Shown.layer("rime_plate", RimePlateShape::createLayer);

    public static void register() {
        Shown.entity(RimehareModule.TYPE.entity(), RimehareRenderer::new);
        Shown.entity(RimehareModule.PLATE, RimePlateRenderer::new);
    }

    private RimehareClientModule() {
    }
}
