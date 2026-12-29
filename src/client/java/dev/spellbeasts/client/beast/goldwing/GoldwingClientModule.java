package dev.spellbeasts.client.beast.goldwing;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.goldwing.GoldwingModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

/** Shows the Goldwing and its feathers. The nest is an ordinary block model. */
public final class GoldwingClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("goldwing"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, GoldwingShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, GoldwingModule.TYPE.entity(), GoldwingRenderer::new);
        // At full brightness, so that the gaps between them can be seen at night.
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, GoldwingModule.FEATHER,
                context -> new ThrownItemRenderer<>(context, 1.5F, true));
    }

    private GoldwingClientModule() {
    }
}
