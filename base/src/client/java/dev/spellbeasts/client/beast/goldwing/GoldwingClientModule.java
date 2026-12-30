package dev.spellbeasts.client.beast.goldwing;

import dev.spellbeasts.beast.goldwing.GoldwingModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

/** Shows the Goldwing and its feathers. The nest is an ordinary block model. */
public final class GoldwingClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("goldwing", GoldwingShape::createLayer);

    public static void register() {
        Shown.entity(GoldwingModule.TYPE.entity(), GoldwingRenderer::new);
        // At full brightness, so that the gaps between them can be seen at night.
        Shown.entity(GoldwingModule.FEATHER,
                context -> new ThrownItemRenderer<>(context, 1.5F, true));
    }

    private GoldwingClientModule() {
    }
}
