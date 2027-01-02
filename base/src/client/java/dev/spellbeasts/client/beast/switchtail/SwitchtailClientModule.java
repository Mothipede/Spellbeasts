package dev.spellbeasts.client.beast.switchtail;

import dev.spellbeasts.beast.switchtail.SwitchtailModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Switchtail and its rings. */
public final class SwitchtailClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("switchtail", SwitchtailShape::createLayer);
    static final ModelLayerLocation RING_LAYER = Shown.layer("tail_ring", TailRingShape::createLayer);

    public static void register() {
        Shown.entity(SwitchtailModule.TYPE.entity(), SwitchtailRenderer::new);
        Shown.entity(SwitchtailModule.RING, TailRingRenderer::new);
    }

    private SwitchtailClientModule() {
    }
}
