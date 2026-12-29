package dev.spellbeasts.client.boss.slowwinter;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.boss.slowwinter.SlowWinterModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows Slow Winter and the ice it raises. */
public final class SlowWinterClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("slow_winter"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, SlowWinterShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, SlowWinterModule.TYPE.entity(), SlowWinterRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, SlowWinterModule.KERB, IceKerbRenderer::new);
    }

    private SlowWinterClientModule() {
    }
}
