package dev.spellbeasts.util;

import dev.spellbeasts.Spellbeasts;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Registers entities. */
public final class ModEntities {
    public static <T extends Entity> EntityType<T> register(Identifier id, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, id);
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    /**
     * Registers something that is only there for a moment, like a stone in the air or a mark on the floor. It is never saved,
     * drops nothing, and commands can't make one, because it means nothing without whoever made it.
     *
     * @param range  from how far clients see it, in chunks
     * @param update how often they hear where it is, in ticks. {@link Integer#MAX_VALUE} for one that never moves
     */
    public static <T extends Entity> EntityType<T> fleeting(String path, EntityType.EntityFactory<T> factory, float width, float height,
                                                            int range, int update) {
        return register(Spellbeasts.id(path), fleeting(factory, width, height, range, update));
    }

    /** The same, for one that also stands fire or needs something else besides. */
    public static <T extends Entity> EntityType.Builder<T> fleeting(EntityType.EntityFactory<T> factory, float width, float height,
                                                                    int range, int update) {
        return EntityType.Builder.of(factory, MobCategory.MISC).sized(width, height).clientTrackingRange(range).updateInterval(update)
                .noSave().noSummon().noLootTable();
    }

    private ModEntities() {
    }
}
