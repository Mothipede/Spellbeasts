package dev.spellbeasts.client.beast.rockbeetle;

import dev.spellbeasts.beast.rockbeetle.RockBeetleModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Gritbeetle and its stones. */
public final class RockBeetleClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("rock_beetle", RockBeetleShape::createLayer);

    public static void register() {
        Shown.entity(RockBeetleModule.TYPE.entity(), RockBeetleRenderer::new);
        Shown.entity(RockBeetleModule.STONE, BeetleStoneRenderer::new);
    }

    private RockBeetleClientModule() {
    }
}
