package dev.spellbeasts.client.beast.emberwolf;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Emberwolf. */
public final class EmberwolfClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("emberwolf"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, EmberwolfShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, EmberwolfModule.TYPE.entity(), EmberwolfRenderer::new);
    }

    private EmberwolfClientModule() {
    }
}
