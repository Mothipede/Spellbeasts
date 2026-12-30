package dev.spellbeasts.client.beast.newt;

import dev.spellbeasts.beast.newt.NewtModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the newt and the tails it loses. */
public final class NewtClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("newt", NewtShape::createLayer);
    static final ModelLayerLocation TAIL_LAYER = Shown.layer("newt_tail", NewtTailShape::createLayer);

    public static void register() {
        Shown.entity(NewtModule.TYPE.entity(), NewtRenderer::new);
        Shown.entity(NewtModule.TAIL, NewtTailRenderer::new);
    }

    private NewtClientModule() {
    }
}
