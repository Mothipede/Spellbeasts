package dev.spellbeasts.client.beast.penguin;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.penguin.PenguinModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Spearbill. */
public final class PenguinClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("penguin"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, PenguinShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, PenguinModule.TYPE.entity(), PenguinRenderer::new);
    }

    private PenguinClientModule() {
    }
}
