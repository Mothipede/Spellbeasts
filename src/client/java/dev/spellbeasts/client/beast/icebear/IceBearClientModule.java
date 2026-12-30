package dev.spellbeasts.client.beast.icebear;

import dev.spellbeasts.beast.icebear.IceBearModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Icemaul. */
public final class IceBearClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("ice_bear", IceBearShape::createLayer);

    public static void register() {
        Shown.entity(IceBearModule.TYPE.entity(), IceBearRenderer::new);
    }

    private IceBearClientModule() {
    }
}
