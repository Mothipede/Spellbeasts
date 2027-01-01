package dev.spellbeasts.client.beast.mendingstag;

import dev.spellbeasts.beast.mendingstag.MendingStagModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Bramblehorn. */
public final class MendingStagClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("mending_stag", MendingStagShape::createLayer);

    public static void register() {
        Shown.entity(MendingStagModule.TYPE.entity(), MendingStagRenderer::new);
    }

    private MendingStagClientModule() {
    }
}
