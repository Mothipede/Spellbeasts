package dev.spellbeasts.client.beast.emberwolf;

import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Emberwolf. */
public final class EmberwolfClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("emberwolf", EmberwolfShape::createLayer);

    public static void register() {
        Shown.entity(EmberwolfModule.TYPE.entity(), EmberwolfRenderer::new);
    }

    private EmberwolfClientModule() {
    }
}
