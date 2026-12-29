package dev.spellbeasts.client.beast.owl;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.owl.OwlModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Dreadowl. */
public final class OwlClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("owl"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, OwlShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, OwlModule.TYPE.entity(), OwlRenderer::new);
    }

    private OwlClientModule() {
    }
}
