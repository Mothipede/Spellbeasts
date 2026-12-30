package dev.spellbeasts.client.beast.scorpion;

import dev.spellbeasts.beast.scorpion.ScorpionModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Scorpion. */
public final class ScorpionClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("scorpion", ScorpionShape::createLayer);

    public static void register() {
        Shown.entity(ScorpionModule.TYPE.entity(), ScorpionRenderer::new);
    }

    private ScorpionClientModule() {
    }
}
