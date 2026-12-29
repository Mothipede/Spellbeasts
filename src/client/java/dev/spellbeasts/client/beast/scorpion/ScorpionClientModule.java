package dev.spellbeasts.client.beast.scorpion;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.scorpion.ScorpionModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Scorpion. */
public final class ScorpionClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("scorpion"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, ScorpionShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ScorpionModule.TYPE.entity(), ScorpionRenderer::new);
    }

    private ScorpionClientModule() {
    }
}
