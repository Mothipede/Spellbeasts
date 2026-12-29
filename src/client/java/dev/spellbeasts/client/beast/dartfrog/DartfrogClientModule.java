package dev.spellbeasts.client.beast.dartfrog;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.dartfrog.DartfrogModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Dartfrog and its darts. */
public final class DartfrogClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("dart_frog"), "main");
    static final ModelLayerLocation DART_LAYER = new ModelLayerLocation(Spellbeasts.id("dart_frog_dart"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, DartfrogShape::createLayer);
        ModelLayerRegistry.registerModelLayer(DART_LAYER, DartShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, DartfrogModule.TYPE.entity(), DartfrogRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, DartfrogModule.DART, DartRenderer::new);
    }

    private DartfrogClientModule() {
    }
}
