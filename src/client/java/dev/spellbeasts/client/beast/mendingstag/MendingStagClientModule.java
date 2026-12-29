package dev.spellbeasts.client.beast.mendingstag;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.mendingstag.MendingStagModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Stag and its hinds. */
public final class MendingStagClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("mending_stag"), "main");
    static final ModelLayerLocation HIND_LAYER = new ModelLayerLocation(Spellbeasts.id("mending_hind"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, MendingStagShape::createLayer);
        ModelLayerRegistry.registerModelLayer(HIND_LAYER, MendingHindShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MendingStagModule.TYPE.entity(), MendingStagRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MendingStagModule.HIND, MendingHindRenderer::new);
    }

    private MendingStagClientModule() {
    }
}