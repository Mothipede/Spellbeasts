package dev.spellbeasts.client.beast.rockbeetle;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.rockbeetle.RockBeetleModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Gritbeetle and its stones. */
public final class RockBeetleClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("rock_beetle"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, RockBeetleShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, RockBeetleModule.TYPE.entity(), RockBeetleRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, RockBeetleModule.STONE, BeetleStoneRenderer::new);
    }

    private RockBeetleClientModule() {
    }
}
