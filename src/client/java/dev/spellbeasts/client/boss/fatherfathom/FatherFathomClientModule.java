package dev.spellbeasts.client.boss.fatherfathom;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.boss.fatherfathom.FatherFathomModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows Father Fathom. */
public final class FatherFathomClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("father_fathom"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, FatherFathomShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, FatherFathomModule.TYPE.entity(), FatherFathomRenderer::new);
    }

    private FatherFathomClientModule() {
    }
}
