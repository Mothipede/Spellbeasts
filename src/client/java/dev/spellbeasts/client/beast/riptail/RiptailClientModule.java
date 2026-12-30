package dev.spellbeasts.client.beast.riptail;

import dev.spellbeasts.beast.riptail.RiptailModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Riptail and its stone. */
public final class RiptailClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("riptail", RiptailShape::createLayer);
    static final ModelLayerLocation STONE_LAYER = Shown.layer("riptail_stone", RiptailStoneShape::createLayer);

    public static void register() {
        Shown.entity(RiptailModule.TYPE.entity(), RiptailRenderer::new);
        Shown.entity(RiptailModule.STONE, RiptailStoneRenderer::new);
    }

    private RiptailClientModule() {
    }
}
