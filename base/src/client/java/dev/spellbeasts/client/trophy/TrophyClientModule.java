package dev.spellbeasts.client.trophy;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.client.Shown;
import dev.spellbeasts.trophy.TrophyBlockEntity;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Registry;

/** The trophies on the client. */
public final class TrophyClientModule {
    static final ModelLayerLocation GREAT = Shown.layer("boss_trophy", BossTrophyShape::createLayer);

    public static void register() {
        BlockEntityRendererProvider<TrophyBlockEntity, TrophyRenderer.State> renderer = TrophyRenderer::new;
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, Spellbeasts.id("trophy"), renderer);
        Registry.register(BuiltInClientRegistries.SPECIAL_MODEL_RENDERER_TYPE, Spellbeasts.id("trophy"), TrophyItemRenderer.Unbaked.CODEC);
    }

    private TrophyClientModule() {
    }
}
