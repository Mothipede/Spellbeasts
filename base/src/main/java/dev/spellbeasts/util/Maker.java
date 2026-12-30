package dev.spellbeasts.util;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** Makes the entities of one type. A mod built on this one can put a class of its own in the place of ours. */
public final class Maker<T extends Entity> implements EntityType.EntityFactory<T> {
    private EntityType.EntityFactory<T> factory;

    public Maker(EntityType.EntityFactory<T> factory) {
        this.factory = factory;
    }

    /** Call it while the game starts. */
    public void use(EntityType.EntityFactory<T> factory) {
        this.factory = factory;
    }

    @Override
    public @Nullable T create(EntityType<T> type, Level level) {
        return factory.create(type, level);
    }
}
