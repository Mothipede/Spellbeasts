package dev.spellbeasts.client.beast.stormheron;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.client.boss.longthunder.LongThunderShape;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.MeshTransformer;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Stormheron. */
public final class StormheronClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("stormheron"), "main");
    static final ModelLayerLocation RARE = new ModelLayerLocation(Spellbeasts.id("stormheron"), "rare");

    /** A rare one has the shape of the first Stormheron, which is much larger. */
    static final float RARE_SCALE = 0.7F;

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, StormheronShape::createLayer);
        ModelLayerRegistry.registerModelLayer(RARE, () -> LongThunderShape.createLayer().apply(MeshTransformer.scaling(RARE_SCALE)));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, StormheronModule.TYPE.entity(), StormheronRenderer::new);
    }

    private StormheronClientModule() {
    }
}