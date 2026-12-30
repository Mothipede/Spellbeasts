package dev.spellbeasts.client.boss.oldcinder;

import dev.spellbeasts.boss.oldcinder.OldCinderModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows Old Cinder. */
public final class OldCinderClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("old_cinder", OldCinderShape::createLayer);

    public static void register() {
        Shown.entity(OldCinderModule.TYPE.entity(), OldCinderRenderer::new);
    }

    private OldCinderClientModule() {
    }
}
