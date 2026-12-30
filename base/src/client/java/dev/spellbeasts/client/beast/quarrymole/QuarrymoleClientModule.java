package dev.spellbeasts.client.beast.quarrymole;

import dev.spellbeasts.beast.quarrymole.QuarrymoleModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Quarrymole. */
public final class QuarrymoleClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("quarrymole", QuarrymoleShape::createLayer);

    /** Called once when the client starts. */
    public static void register() {
        Shown.entity(QuarrymoleModule.TYPE.entity(), QuarrymoleRenderer::new);
    }

    private QuarrymoleClientModule() {
    }
}
