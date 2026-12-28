package dev.spellbeasts.client.beast.clinger;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.clinger.ClingerModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Clinger. */
public final class ClingerClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("clinger"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, ClingerShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ClingerModule.TYPE.entity(), ClingerRenderer::new);
    }

    private ClingerClientModule() {
    }
}
