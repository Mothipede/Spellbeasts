package dev.spellbeasts.boss.longthunder;

import dev.spellbeasts.beast.Attack;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Something that Long Thunder puts into its arena for one attack. An entity, so that every client draws it smoothly at the
 * right place. It does nothing by itself: the bird moves it and does the damage. When that attack ends, for whatever
 * reason, it goes away.
 */
abstract class StormThing extends Entity {
    private @Nullable LongThunder bird;
    private @Nullable Attack attack;

    StormThing(EntityType<? extends StormThing> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Ties it to the attack that is going on, and shows it. */
    final void appear(LongThunder bird) {
        this.bird = bird;
        attack = bird.currentAttack();
        bird.level().addFreshEntity(this);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && (bird == null || !bird.isAlive() || bird.isRemoved() || bird.currentAttack() != attack)) {
            discard();
        }
    }

    /** The game would go by the tiny hitbox and hide it from a few blocks away. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        double range = 64 * getViewScale();
        return distance < range * range;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    // Never saved: without its bird it means nothing.

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}