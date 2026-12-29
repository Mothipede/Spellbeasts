package dev.spellbeasts.client.beast.bat;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.bat.BatModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Shriekwing. */
public final class BatClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("bat"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, BatShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BatModule.TYPE.entity(), BatRenderer::new);
    }

    private BatClientModule() {
    }
}
