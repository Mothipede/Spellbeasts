package dev.spellbeasts.client.beast.switchtail;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.switchtail.SwitchtailModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Switchtail and its rings. */
public final class SwitchtailClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("switchtail"), "main");
    static final ModelLayerLocation RING_LAYER = new ModelLayerLocation(Spellbeasts.id("tail_ring"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, SwitchtailShape::createLayer);
        ModelLayerRegistry.registerModelLayer(RING_LAYER, TailRingShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, SwitchtailModule.TYPE.entity(), SwitchtailRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, SwitchtailModule.RING, TailRingRenderer::new);
    }

    private SwitchtailClientModule() {
    }
}
