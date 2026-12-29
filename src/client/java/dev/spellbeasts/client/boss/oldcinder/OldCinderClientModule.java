package dev.spellbeasts.client.boss.oldcinder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.boss.oldcinder.OldCinderModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows Old Cinder. */
public final class OldCinderClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("old_cinder"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, OldCinderShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, OldCinderModule.TYPE.entity(), OldCinderRenderer::new);
    }

    private OldCinderClientModule() {
    }
}
