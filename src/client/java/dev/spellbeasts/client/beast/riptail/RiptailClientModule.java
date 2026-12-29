package dev.spellbeasts.client.beast.riptail;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.riptail.RiptailModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Riptail and its stone. */
public final class RiptailClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("riptail"), "main");
    static final ModelLayerLocation STONE_LAYER = new ModelLayerLocation(Spellbeasts.id("riptail_stone"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, RiptailShape::createLayer);
        ModelLayerRegistry.registerModelLayer(STONE_LAYER, RiptailStoneShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, RiptailModule.TYPE.entity(), RiptailRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, RiptailModule.STONE, RiptailStoneRenderer::new);
    }

    private RiptailClientModule() {
    }
}
