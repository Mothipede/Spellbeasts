package dev.spellbeasts.client.beast.rattlequill;

import dev.spellbeasts.beast.rattlequill.RattlequillModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Rattlequill and its quills. */
public final class RattlequillClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("rattlequill", RattlequillShape::createLayer);
    static final ModelLayerLocation SPINE_LAYER = Shown.layer("rattlequill_spine", RattlequillSpineShape::createLayer);

    public static void register() {
        Shown.entity(RattlequillModule.TYPE.entity(), RattlequillRenderer::new);
        Shown.entity(RattlequillModule.SPINE, RattlequillSpineRenderer::new);
    }

    private RattlequillClientModule() {
    }
}
