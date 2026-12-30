package dev.spellbeasts.util;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Something that is only there for a moment: a stone in the air, a ring on the floor, a mark. Never saved, because without
 * whoever made it it means nothing. Nothing hurts it and it makes no noise when it moves, unless its own class says
 * otherwise. Register it with {@link ModEntities#fleeting}.
 */
public abstract class Fleeting extends Entity {
    protected Fleeting(EntityType<? extends Fleeting> type, Level level) {
        super(type, level);
    }

    /**
     * For {@link #shouldRenderAtSqrDistance} of a small or flat one that everyone in an arena should see. The game would go by
     * the tiny hitbox and hide it from a few blocks away.
     */
    protected final boolean isSeenAcrossArena(double sqrDistance) {
        double range = 64 * getViewScale();
        return sqrDistance < range * range;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    protected MovementEmission getMovementEmission() {
        return MovementEmission.NONE;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
