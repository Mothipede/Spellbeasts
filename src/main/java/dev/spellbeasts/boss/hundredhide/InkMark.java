package dev.spellbeasts.boss.hundredhide;

import dev.spellbeasts.beast.Attack;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A strip of the floor that fills with ink, from here straight ahead, and then snaps shut. An entity, so that every client
 * draws it smoothly at the right place. It does nothing by itself: Hundredhide does the damage. When the attack that it
 * belongs to ends, for whatever reason, it goes away.
 */
public final class InkMark extends Entity {
    private static final EntityDataAccessor<Float> DATA_LENGTH = SynchedEntityData.defineId(InkMark.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_HALF_WIDTH = SynchedEntityData.defineId(InkMark.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_LIFE = SynchedEntityData.defineId(InkMark.class, EntityDataSerializers.INT);

    private @Nullable Hundredhide owner;
    private @Nullable Attack attack;

    InkMark(EntityType<? extends InkMark> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /**
     * Draws one for the attack that is going on.
     *
     * @param way  its direction, flat and one block long
     * @param life ticks until it snaps
     */
    static InkMark draw(Hundredhide owner, Vec3 from, Vec3 way, double length, double halfWidth, int life) {
        InkMark mark = new InkMark(HundredhideModule.MARK, owner.level());
        mark.owner = owner;
        mark.attack = owner.currentAttack();
        mark.entityData.set(DATA_HALF_WIDTH, (float) halfWidth);
        mark.entityData.set(DATA_LIFE, life);
        mark.place(from, way, length);
        owner.level().addFreshEntity(mark);
        return mark;
    }

    /** Moves it, for one that still follows somebody. */
    void place(Vec3 from, Vec3 way, double length) {
        snapTo(from, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), 0);
        entityData.set(DATA_LENGTH, (float) length);
    }

    /** Whether this point is on the strip, seen from above. */
    boolean covers(Vec3 point) {
        Vec3 to = point.subtract(position()).multiply(1, 0, 1);
        double ahead = to.dot(way());
        return ahead >= 0 && ahead <= length() && to.subtract(way().scale(ahead)).length() < halfWidth();
    }

    Vec3 way() {
        return Vec3.directionFromRotation(0, getYRot());
    }

    public float length() {
        return entityData.get(DATA_LENGTH);
    }

    public float halfWidth() {
        return entityData.get(DATA_HALF_WIDTH);
    }

    /** How full it is, from 0 to 1. */
    public float filled(float age) {
        return Math.min(1, age / entityData.get(DATA_LIFE));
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
        double range = 64 * getViewScale();
        return distance < range * range;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_LENGTH, 0F);
        builder.define(DATA_HALF_WIDTH, 1F);
        builder.define(DATA_LIFE, 1);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    // Never saved: without its owner it means nothing.

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
