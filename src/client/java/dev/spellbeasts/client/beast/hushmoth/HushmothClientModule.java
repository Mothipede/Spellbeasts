package dev.spellbeasts.client.beast.hushmoth;

import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Hushmoth, and the silence around it. */
public final class HushmothClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("hushmoth", HushmothShape::createLayer);

    public static void register() {
        Shown.entity(HushmothModule.TYPE.entity(), HushmothRenderer::new);
        Silence.register();
        Silence.add(new HushmothSilence());
    }

    private HushmothClientModule() {
    }
}
