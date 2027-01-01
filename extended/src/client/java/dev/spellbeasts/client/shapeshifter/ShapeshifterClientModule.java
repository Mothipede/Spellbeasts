package dev.spellbeasts.client.shapeshifter;

import dev.spellbeasts.client.Shown;
import dev.spellbeasts.shapeshifter.ShapeshifterModule;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the shapeshifters and the boss of the bosses. */
public final class ShapeshifterClientModule {
    static final ModelLayerLocation SHAPESHIFTER = Shown.layer("shapeshifter", ShapeshifterShape::createLayer);
    static final ModelLayerLocation FOUNDER = Shown.layer("founder", ShapeshifterShape::createLayer);

    public static void register() {
        Shown.entity(ShapeshifterModule.SHAPESHIFTER.entity(), ShapeshifterRenderer::new);
        Shown.entity(ShapeshifterModule.FOUNDER.entity(), FounderRenderer::new);
    }

    private ShapeshifterClientModule() {
    }
}
