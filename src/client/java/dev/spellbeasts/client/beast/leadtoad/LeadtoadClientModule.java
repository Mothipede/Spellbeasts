package dev.spellbeasts.client.beast.leadtoad;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.leadtoad.LeadtoadModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Leadtoad. */
public final class LeadtoadClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("leadtoad"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, LeadtoadShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, LeadtoadModule.TYPE.entity(), LeadtoadRenderer::new);
    }

    private LeadtoadClientModule() {
    }
}
