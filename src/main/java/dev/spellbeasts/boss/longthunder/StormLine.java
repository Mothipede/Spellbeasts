package dev.spellbeasts.boss.longthunder;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A line on the floor, from here straight ahead, where something is about to hit. It fills up until it does. */
public final class StormLine extends StormThing {
    /** From the middle of the line to its edge. Whoever stands with the middle of the body inside is hit. */
    public static final float HALF_WIDTH = 0.8F;

    private static final EntityDataAccessor<Float> DATA_LENGTH = SynchedEntityData.defineId(StormLine.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_LIFE = SynchedEntityData.defineId(StormLine.class, EntityDataSerializers.INT);

    public StormLine(EntityType<? extends StormLine> type, Level level) {
        super(type, level);
    }

    /** @param life ticks until it hits */
    static StormLine draw(LongThunder bird, Vec3 from, Vec3 to, int life) {
        StormLine line = new StormLine(LongThunderModule.LINE, bird.level());
        line.entityData.set(DATA_LIFE, life);
        line.place(from, to);
        line.appear(bird);
        return line;
    }

    /** Both ends on the floor. */
    void place(Vec3 from, Vec3 to) {
        Vec3 way = to.subtract(from);
        snapTo(from, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), 0);
        entityData.set(DATA_LENGTH, (float) way.horizontalDistance());
    }

    /** Whether this point is on the line, seen from above. */
    boolean covers(Vec3 point) {
        Vec3 along = Vec3.directionFromRotation(0, getYRot());
        Vec3 to = point.subtract(position()).multiply(1, 0, 1);
        double ahead = to.dot(along);
        return ahead >= 0 && ahead <= length() && to.subtract(along.scale(ahead)).length() < HALF_WIDTH;
    }

    public float length() {
        return entityData.get(DATA_LENGTH);
    }

    /** How full it is: from 0 up to 1, and above 1 while it crackles. */
    public float filled(float age) {
        return age / entityData.get(DATA_LIFE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_LENGTH, 0F);
        builder.define(DATA_LIFE, 1);
    }
}