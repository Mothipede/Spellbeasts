package dev.spellbeasts.client.beast.razorback;

import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Razorback. */
public final class RazorbackClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("razorback", RazorbackShape::createLayer);

    public static void register() {
        Shown.entity(RazorbackModule.TYPE.entity(), RazorbackRenderer::new);
    }

    private RazorbackClientModule() {
    }
}
