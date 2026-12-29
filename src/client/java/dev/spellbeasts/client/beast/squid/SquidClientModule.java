package dev.spellbeasts.client.beast.squid;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.squid.SquidModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.NoopRenderer;

/** Shows the Inkhook. The end of its tentacle is part of its model, so what can be hit there is drawn as nothing. */
public final class SquidClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("squid"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, SquidShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, SquidModule.TYPE.entity(), SquidRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, SquidModule.CLUB, NoopRenderer::new);
    }

    private SquidClientModule() {
    }
}
