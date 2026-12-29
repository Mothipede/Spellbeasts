package dev.spellbeasts.client.beast.icebear;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.icebear.IceBearModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Icemaul. */
public final class IceBearClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("ice_bear"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, IceBearShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, IceBearModule.TYPE.entity(), IceBearRenderer::new);
    }

    private IceBearClientModule() {
    }
}
