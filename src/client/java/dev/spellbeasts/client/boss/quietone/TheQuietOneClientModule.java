package dev.spellbeasts.client.boss.quietone;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.boss.quietone.TheQuietOneModule;
import dev.spellbeasts.client.beast.hushmoth.Silence;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Quiet One and its false moths, and silences its room. */
public final class TheQuietOneClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("the_quiet_one"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, TheQuietOneShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, TheQuietOneModule.TYPE.entity(), TheQuietOneRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, TheQuietOneModule.FALSE_MOTH, FalseMothRenderer::new);
        Silence.add(new QuietRoom());
    }

    private TheQuietOneClientModule() {
    }
}
