package dev.spellbeasts.client.beast.nineblades;

import dev.spellbeasts.beast.nineblades.NineBladesModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows Nine Swords and the blades that have come out of it. */
public final class NineBladesClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("nine_blades", NineBladesShape::createLayer);
    public static final ModelLayerLocation BLADE_LAYER = Shown.layer("old_blade", OldBladeShape::createLayer);

    public static void register() {
        Shown.entity(NineBladesModule.TYPE.entity(), context -> new NineBladesRenderer<>(context, NineBladesModule.TYPE.attacks()));
        Shown.entity(NineBladesModule.BLADE, OldBladeRenderer::new);
    }

    private NineBladesClientModule() {
    }
}
