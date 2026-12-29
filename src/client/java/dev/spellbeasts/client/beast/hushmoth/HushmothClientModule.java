package dev.spellbeasts.client.beast.hushmoth;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the Hushmoth, and the silence around it. */
public final class HushmothClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("hushmoth"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, HushmothShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, HushmothModule.TYPE.entity(), HushmothRenderer::new);
        Silence.register();
        Silence.add(new HushmothSilence());
    }

    private HushmothClientModule() {
    }
}
