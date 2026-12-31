package dev.spellbeasts.boss;

import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.beast.SpellBoss;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A line on the floor, from here straight ahead, where something is about to hit. It fills up until it does. */
public final class FloorLine extends ArenaThing {
    /** From the middle of most lines to their edge. Whoever stands with the middle of the body inside is hit. */
    public static final float HALF_WIDTH = 0.8F;

    private static final EntityDataAccessor<Float> DATA_LENGTH = SynchedEntityData.defineId(FloorLine.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_HALF_WIDTH = SynchedEntityData.defineId(FloorLine.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_LIFE = SynchedEntityData.defineId(FloorLine.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_LOOK = SynchedEntityData.defineId(FloorLine.class, EntityDataSerializers.INT);

    public FloorLine(EntityType<? extends FloorLine> type, Level level) {
        super(type, level);
    }

    /** @param life ticks until it hits */
    public static FloorLine draw(Fighter owner, MarkLook look, Vec3 from, Vec3 to, int life) {
        return draw(owner, look, from, to, HALF_WIDTH, life);
    }

    /** One of another width. */
    public static FloorLine draw(Fighter owner, MarkLook look, Vec3 from, Vec3 to, float halfWidth, int life) {
        FloorLine line = new FloorLine(FloorMarks.LINE, owner.level());
        line.entityData.set(DATA_HALF_WIDTH, halfWidth);
        line.entityData.set(DATA_LIFE, life);
        line.entityData.set(DATA_LOOK, (SpellBoss.isGodly(owner) ? MarkLook.GOLD : look).ordinal());
        line.place(from, to);
        line.appear(owner);
        return line;
    }

    /** Both ends on the floor. */
    public void place(Vec3 from, Vec3 to) {
        Vec3 way = to.subtract(from);
        snapTo(from, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), 0);
        entityData.set(DATA_LENGTH, (float) way.horizontalDistance());
    }

    /** Whether this point is on the line, seen from above. */
    public boolean covers(Vec3 point) {
        Vec3 along = Vec3.directionFromRotation(0, getYRot());
        Vec3 to = point.subtract(position()).multiply(1, 0, 1);
        double ahead = to.dot(along);
        return ahead >= 0 && ahead <= length() && to.subtract(along.scale(ahead)).length() < halfWidth();
    }

    public float length() {
        return entityData.get(DATA_LENGTH);
    }

    public float halfWidth() {
        return entityData.get(DATA_HALF_WIDTH);
    }

    public MarkLook look() {
        return MarkLook.values()[entityData.get(DATA_LOOK)];
    }

    /** How full it is: from 0 up to 1, and above 1 while it hurts. */
    public float filled(float age) {
        return age / entityData.get(DATA_LIFE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_LENGTH, 0F);
        builder.define(DATA_HALF_WIDTH, HALF_WIDTH);
        builder.define(DATA_LIFE, 1);
        builder.define(DATA_LOOK, 0);
    }
}
