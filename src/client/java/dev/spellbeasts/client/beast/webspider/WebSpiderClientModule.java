package dev.spellbeasts.client.beast.webspider;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.webspider.WebSpiderModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Shroudspinner and its silk. */
public final class WebSpiderClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("web_spider"), "main");
    static final ModelLayerLocation SILK_LAYER = new ModelLayerLocation(Spellbeasts.id("spider_silk"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, WebSpiderShape::createLayer);
        ModelLayerRegistry.registerModelLayer(SILK_LAYER, SpiderSilkShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, WebSpiderModule.TYPE.entity(), WebSpiderRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, WebSpiderModule.THREAD_ENTITY, SilkThreadRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, WebSpiderModule.WEB_ENTITY, SilkWebRenderer::new);
    }

    private WebSpiderClientModule() {
    }
}
