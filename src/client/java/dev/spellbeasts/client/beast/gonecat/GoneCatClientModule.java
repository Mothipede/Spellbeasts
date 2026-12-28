package dev.spellbeasts.client.beast.gonecat;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.gonecat.GoneCatModule;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Gone Cat, when it can be seen, and its prints. */
public final class GoneCatClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("gone_cat"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, GoneCatShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, GoneCatModule.TYPE.entity(), GoneCatRenderer::new);
        ParticleProviderRegistry.getInstance().register(GoneCatModule.PAWPRINT, PawprintParticle.Provider::new);
    }

    private GoneCatClientModule() {
    }
}
