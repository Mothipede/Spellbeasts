package dev.spellbeasts.client.beast.gonecat;

import dev.spellbeasts.beast.gonecat.GoneCatModule;
import dev.spellbeasts.client.Shown;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Omen Cat, when it can be seen, and its prints. */
public final class GoneCatClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("gone_cat", GoneCatShape::createLayer);

    public static void register() {
        Shown.entity(GoneCatModule.TYPE.entity(), GoneCatRenderer::new);
        ParticleProviderRegistry.getInstance().register(GoneCatModule.PRINT, CatPrintParticle.Provider::new);
    }

    private GoneCatClientModule() {
    }
}
