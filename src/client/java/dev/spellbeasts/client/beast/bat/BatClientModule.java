package dev.spellbeasts.client.beast.bat;

import dev.spellbeasts.beast.bat.BatModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Shriekwing. */
public final class BatClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("bat", BatShape::createLayer);

    public static void register() {
        Shown.entity(BatModule.TYPE.entity(), BatRenderer::new);
    }

    private BatClientModule() {
    }
}
