package dev.spellbeasts.client.beast.stormheron;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Stormheron and the rings it draws on the ground. */
public final class StormheronClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("stormheron"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, StormheronShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, StormheronModule.TYPE.entity(), StormheronRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, StormheronModule.RING, BoltRingRenderer::new);
    }

    private StormheronClientModule() {
    }
}