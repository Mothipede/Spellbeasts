package dev.spellbeasts.client.beast.newt;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.newt.NewtModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the newt and the tails it loses. */
public final class NewtClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("newt"), "main");
    static final ModelLayerLocation TAIL_LAYER = new ModelLayerLocation(Spellbeasts.id("newt_tail"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, NewtShape::createLayer);
        ModelLayerRegistry.registerModelLayer(TAIL_LAYER, NewtTailShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, NewtModule.TYPE.entity(), NewtRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, NewtModule.TAIL, NewtTailRenderer::new);
    }

    private NewtClientModule() {
    }
}
