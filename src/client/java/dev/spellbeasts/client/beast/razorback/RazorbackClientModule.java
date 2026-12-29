package dev.spellbeasts.client.beast.razorback;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Razorback. */
public final class RazorbackClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("razorback"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, RazorbackShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, RazorbackModule.TYPE.entity(), RazorbackRenderer::new);
    }

    private RazorbackClientModule() {
    }
}
