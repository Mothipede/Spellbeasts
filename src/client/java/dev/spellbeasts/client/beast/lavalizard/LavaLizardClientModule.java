package dev.spellbeasts.client.beast.lavalizard;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.lavalizard.LavaLizardModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

/** Shows the Slagmaw and what it spits. */
public final class LavaLizardClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("lava_lizard"), "main");
    /** A magma block lying on the ground is small, and this has to be seen coming. */
    private static final float GLOB_SCALE = 2.2F;

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, LavaLizardShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, LavaLizardModule.TYPE.entity(), LavaLizardRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, LavaLizardModule.GLOB,
                context -> new ThrownItemRenderer<>(context, GLOB_SCALE, true));
    }

    private LavaLizardClientModule() {
    }
}
