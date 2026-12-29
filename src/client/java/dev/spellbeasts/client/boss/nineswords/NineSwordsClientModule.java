package dev.spellbeasts.client.boss.nineswords;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.boss.nineswords.NineSwordsModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows Nine Swords and the blades that have come out of it. */
public final class NineSwordsClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("nine_swords"), "main");
    static final ModelLayerLocation BLADE_LAYER = new ModelLayerLocation(Spellbeasts.id("old_blade"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, NineSwordsShape::createLayer);
        ModelLayerRegistry.registerModelLayer(BLADE_LAYER, OldBladeShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, NineSwordsModule.TYPE.entity(), NineSwordsRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, NineSwordsModule.BLADE, OldBladeRenderer::new);
    }

    private NineSwordsClientModule() {
    }
}