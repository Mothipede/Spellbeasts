package dev.spellbeasts.client.beast.quietone;

import dev.spellbeasts.beast.quietone.QuietOneModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows The Quiet One. */
public final class QuietOneClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("quiet_one", QuietOneShape::createLayer);

    public static void register() {
        Shown.entity(QuietOneModule.TYPE.entity(), QuietOneRenderer::new);
    }

    private QuietOneClientModule() {
    }
}
