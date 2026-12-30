package dev.spellbeasts.client;

import dev.spellbeasts.Spellbeasts;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

/** Tells the game how the mod's creatures and things look. */
public final class Shown {
    /** Registers a shape under the name of its creature or thing. */
    public static ModelLayerLocation layer(String id, ModelLayerRegistry.TexturedLayerDefinitionProvider shape) {
        return layer(id, "main", shape);
    }

    /** Registers one of several shapes that belong to the same name. */
    public static ModelLayerLocation layer(String id, String part, ModelLayerRegistry.TexturedLayerDefinitionProvider shape) {
        ModelLayerLocation layer = new ModelLayerLocation(Spellbeasts.id(id), part);
        ModelLayerRegistry.registerModelLayer(layer, shape);
        return layer;
    }

    /** Says what draws an entity. */
    public static <T extends Entity> void entity(EntityType<? extends T> type, EntityRendererProvider<T> renderer) {
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, type, renderer);
    }

    private Shown() {
    }
}
