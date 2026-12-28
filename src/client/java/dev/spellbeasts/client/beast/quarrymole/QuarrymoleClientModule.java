package dev.spellbeasts.client.beast.quarrymole;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.quarrymole.QuarrymoleModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Quarrymole. */
public final class QuarrymoleClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("quarrymole"), "main");

    /** Called once when the client starts. */
    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, QuarrymoleShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, QuarrymoleModule.TYPE.entity(), QuarrymoleRenderer::new);
    }

    private QuarrymoleClientModule() {
    }
}