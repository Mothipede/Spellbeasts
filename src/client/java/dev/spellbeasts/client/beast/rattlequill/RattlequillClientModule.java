package dev.spellbeasts.client.beast.rattlequill;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.rattlequill.RattlequillModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Rattlequill and its quills. */
public final class RattlequillClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("rattlequill"), "main");
    static final ModelLayerLocation SPINE_LAYER = new ModelLayerLocation(Spellbeasts.id("rattlequill_spine"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, RattlequillShape::createLayer);
        ModelLayerRegistry.registerModelLayer(SPINE_LAYER, RattlequillSpineShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, RattlequillModule.TYPE.entity(), RattlequillRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, RattlequillModule.SPINE, RattlequillSpineRenderer::new);
    }

    private RattlequillClientModule() {
    }
}
