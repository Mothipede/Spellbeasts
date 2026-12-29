package dev.spellbeasts.client.beast.gluttonhound;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.gluttonhound.GluttonHoundModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Glutton Hound. */
public final class GluttonHoundClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("glutton_hound"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, GluttonHoundShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, GluttonHoundModule.TYPE.entity(), GluttonHoundRenderer::new);
    }

    private GluttonHoundClientModule() {
    }
}
