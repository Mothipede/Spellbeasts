package dev.spellbeasts.client.beast.mendingstag;

import dev.spellbeasts.beast.mendingstag.MendingStagModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Bramblehorn and its hinds. */
public final class MendingStagClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("mending_stag", MendingStagShape::createLayer);
    static final ModelLayerLocation HIND_LAYER = Shown.layer("mending_hind", MendingHindShape::createLayer);

    public static void register() {
        Shown.entity(MendingStagModule.TYPE.entity(), MendingStagRenderer::new);
        Shown.entity(MendingStagModule.HIND, MendingHindRenderer::new);
    }

    private MendingStagClientModule() {
    }
}
