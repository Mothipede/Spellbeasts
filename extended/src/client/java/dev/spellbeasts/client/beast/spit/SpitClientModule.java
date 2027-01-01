package dev.spellbeasts.client.beast.spit;

import dev.spellbeasts.beast.spit.SpitModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the drops that curse beasts spit. */
public final class SpitClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("spit", SpitShape::createLayer);

    public static void register() {
        Shown.entity(SpitModule.SPIT, SpitRenderer::new);
    }

    private SpitClientModule() {
    }
}
