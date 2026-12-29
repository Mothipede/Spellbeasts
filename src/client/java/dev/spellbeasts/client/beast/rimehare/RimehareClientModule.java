package dev.spellbeasts.client.beast.rimehare;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.rimehare.RimehareModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Rimehare and the ice of its track. */
public final class RimehareClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("rimehare"), "main");
    static final ModelLayerLocation PLATE_LAYER = new ModelLayerLocation(Spellbeasts.id("rime_plate"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, RimehareShape::createLayer);
        ModelLayerRegistry.registerModelLayer(PLATE_LAYER, RimePlateShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, RimehareModule.TYPE.entity(), RimehareRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, RimehareModule.PLATE, RimePlateRenderer::new);
    }

    private RimehareClientModule() {
    }
}
