package dev.spellbeasts.client.beast.penguin;

import dev.spellbeasts.beast.penguin.PenguinModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Spearbill. */
public final class PenguinClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("penguin", PenguinShape::createLayer);

    public static void register() {
        Shown.entity(PenguinModule.TYPE.entity(), PenguinRenderer::new);
    }

    private PenguinClientModule() {
    }
}
