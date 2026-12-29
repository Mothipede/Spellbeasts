package dev.spellbeasts.client.boss.longthunder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.boss.longthunder.LongThunderModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows Long Thunder and its lightning. */
public final class LongThunderClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("long_thunder"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, LongThunderShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, LongThunderModule.TYPE.entity(), LongThunderRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, LongThunderModule.LINE, StormLineRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, LongThunderModule.BALL, BallLightningRenderer::new);
    }

    private LongThunderClientModule() {
    }
}
