package dev.spellbeasts.boss;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.util.Fleeting;
import dev.spellbeasts.util.ModEntities;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Something that a beast puts into the room for one attack. An entity, so that every client draws it smoothly at the
 * right place. It does nothing by itself: its owner moves it and does the damage. When that attack ends, for whatever
 * reason, it goes away.
 */
public abstract class ArenaThing extends Fleeting {
    private @Nullable Fighter owner;
    private @Nullable Attack attack;

    protected ArenaThing(EntityType<? extends ArenaThing> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Registers one kind of these, with a hitbox of this size. */
    public static <T extends ArenaThing> EntityType<T> register(String path, EntityType.EntityFactory<T> factory, float size) {
        // Every tick, so that it follows without jerks.
        return ModEntities.register(Spellbeasts.id(path), ModEntities.fleeting(factory, size, size, 4, 1).fireImmune());
    }

    /** Ties it to the attack that is going on, and shows it. */
    public final void appear(Fighter owner) {
        this.owner = owner;
        attack = owner.currentAttack();
        owner.level().addFreshEntity(this);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && (owner == null || !owner.isAlive() || owner.isRemoved() || owner.currentAttack() != attack)) {
            discard();
        }
    }

    /** The game would go by the tiny hitbox and hide it from a few blocks away. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return isSeenAcrossArena(distance);
    }
}
