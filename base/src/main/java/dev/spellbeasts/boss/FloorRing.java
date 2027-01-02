package dev.spellbeasts.boss;

import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.beast.SpellBoss;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A broad ring on the floor around this place where clods of earth are about to fall. Inside and outside of it nobody is hurt. */
public final class FloorRing extends ArenaThing {
    /** From the middle of the band to its edges. Whoever stands with the middle of the body inside is hit. */
    public static final float HALF_WIDTH = 1.25F;
    /** It fills up during its last ticks. Until then it only shows where the next one will be. */
    private static final int FILL = 20;

    private static final EntityDataAccessor<Float> DATA_RADIUS = SynchedEntityData.defineId(FloorRing.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_LIFE = SynchedEntityData.defineId(FloorRing.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_LOOK = SynchedEntityData.defineId(FloorRing.class, EntityDataSerializers.INT);

    public FloorRing(EntityType<? extends FloorRing> type, Level level) {
        super(type, level);
    }

    /**
     * @param middle on the floor
     * @param radius to the middle of the band
     * @param life   ticks until it hits
     */
    public static FloorRing draw(Fighter owner, MarkLook look, Vec3 middle, float radius, int life) {
        FloorRing ring = new FloorRing(FloorMarks.RING, owner.level());
        ring.entityData.set(DATA_RADIUS, radius);
        ring.entityData.set(DATA_LIFE, life);
        ring.entityData.set(DATA_LOOK, (SpellBoss.isGodly(owner) ? MarkLook.GOLD : look).ordinal());
        ring.snapTo(middle);
        ring.appear(owner);
        return ring;
    }

    /** Whether this point is on the band, seen from above. */
    public boolean covers(Vec3 point) {
        return Math.abs(point.subtract(position()).horizontalDistance() - radius()) < HALF_WIDTH;
    }

    public float radius() {
        return entityData.get(DATA_RADIUS);
    }

    public MarkLook look() {
        return MarkLook.values()[entityData.get(DATA_LOOK)];
    }

    /** How full it is: up to 1 when it hits, and above 1 while the clods lie on the floor. Below 0 it hasn't begun. */
    public float filled(float age) {
        return 1 - (entityData.get(DATA_LIFE) - age) / FILL;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_RADIUS, 1F);
        builder.define(DATA_LIFE, FILL);
        builder.define(DATA_LOOK, 0);
    }
}
