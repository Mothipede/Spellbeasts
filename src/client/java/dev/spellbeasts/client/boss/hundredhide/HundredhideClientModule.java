package dev.spellbeasts.client.boss.hundredhide;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.boss.hundredhide.HundredhideModule;
import dev.spellbeasts.client.beast.anvilback.AnvilbackShape;
import dev.spellbeasts.client.boss.longthunder.LongThunderShape;
import dev.spellbeasts.client.boss.oldcinder.OldCinderShape;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.MeshTransformer;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows Hundredhide in its three shapes, its quills and its ink. The shapes are those of the beasts it is sewn from. */
public final class HundredhideClientModule {
    static final ModelLayerLocation WOLF = layer("wolf");
    static final ModelLayerLocation TORTOISE = layer("tortoise");
    static final ModelLayerLocation HERON = layer("heron");
    static final ModelLayerLocation QUILL = layer("quill");

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(Spellbeasts.id("hundredhide"), name);
    }

    public static void register() {
        ModelLayerRegistry.registerModelLayer(WOLF, OldCinderShape::createLayer);
        // An Anvilback is much smaller than the two bosses.
        ModelLayerRegistry.registerModelLayer(TORTOISE, () -> AnvilbackShape.createLayer().apply(MeshTransformer.scaling(1.5F)));
        ModelLayerRegistry.registerModelLayer(HERON, LongThunderShape::createLayer);
        ModelLayerRegistry.registerModelLayer(QUILL, QuillShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, HundredhideModule.TYPE.entity(), HundredhideRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, HundredhideModule.QUILL, QuillRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, HundredhideModule.MARK, InkMarkRenderer::new);
    }

    private HundredhideClientModule() {
    }
}
