package dev.spellbeasts.client.beast.kitefox;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.kitefox.KitefoxModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Kitefox. */
public final class KitefoxClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("kitefox"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, KitefoxShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, KitefoxModule.TYPE.entity(), KitefoxRenderer::new);
    }

    private KitefoxClientModule() {
    }
}
