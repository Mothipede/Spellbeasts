package dev.spellbeasts.client.beast.gravemare;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.gravemare.GravemareModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Gravemare. */
public final class GravemareClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("gravemare"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, GravemareShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, GravemareModule.TYPE.entity(), GravemareRenderer::new);
    }

    private GravemareClientModule() {
    }
}
