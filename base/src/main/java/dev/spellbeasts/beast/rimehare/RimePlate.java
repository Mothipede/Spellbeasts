package dev.spellbeasts.beast.rimehare;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.util.Fleeting;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * One flat piece of ice in a Rimehare's track. Any hit breaks it, and that is the way to beat the hare. It lies on the ground
 * without changing a block, and {@link Rimehare} does everything else that happens on it.
 */
public final class RimePlate extends Fleeting {
    static final float WIDTH = 0.9F;
    /** Higher than it looks, so that it is easy to hit. */
    static final float HEIGHT = 0.2F;
    private static final int LIFETIME = 200;
    /** As long as its animation. */
    private static final int SHATTERS_IN = 12;

    private static final EntityDataAccessor<Boolean> DATA_LIT = SynchedEntityData.defineId(RimePlate.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SHATTERED = SynchedEntityData.defineId(RimePlate.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDataAccessor<Boolean> DATA_THORNS = SynchedEntityData.defineId(RimePlate.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_RARE = SynchedEntityData.defineId(RimePlate.class, EntityDataSerializers.BOOLEAN);

    /** How it flies in each tick once it has been kicked. Both sides move it by themselves. */
    private static final EntityDataAccessor<Vector3fc> DATA_FLIGHT = SynchedEntityData.defineId(RimePlate.class, EntityDataSerializers.VECTOR3);
    private static final double FLIES_AT = 0.7;

    /** Client: how long ago thorns grew out of it. */
    public final AnimationState piercing = new AnimationState();
    /** Client: how long ago it broke. */
    public final AnimationState shattering = new AnimationState();

    /** Server only. */
    private @Nullable Rimehare maker;
    private int ticksLeft = LIFETIME;

    public RimePlate(EntityType<? extends RimePlate> type, Level level) {
        super(type, level);
    }

    /** Puts one on the ground. */
    static RimePlate lay(ServerLevel level, Rimehare maker, Vec3 at, float yaw) {
        RimePlate plate = new RimePlate(RimehareModule.PLATE, level);
        plate.maker = maker;
        plate.entityData.set(DATA_RARE, maker.isRare());
        plate.snapTo(at.x, at.y, at.z, yaw, 0);
        level.addFreshEntity(plate);
        plate.playSound(RimehareModule.LAY_PLATE, 0.5F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        return plate;
    }

    /** Whether it isn't broken yet. */
    boolean isWhole() {
        return isAlive() && !isShattered();
    }

    /** Works on both sides. */
    public boolean isShattered() {
        return entityData.get(DATA_SHATTERED);
    }

    /** Whether something is about to happen on it. Works on both sides. */
    public boolean isLit() {
        return entityData.get(DATA_LIT);
    }

    /** Whether somebody slides on one. Works on both sides, because players move themselves. */
    public static boolean isUnder(Entity entity) {
        return !entity.level().getEntitiesOfClass(RimePlate.class, entity.getBoundingBox(), plate -> !plate.isShattered()).isEmpty();
    }

    void setLit(boolean lit) {
        entityData.set(DATA_LIT, lit);
    }

    /** Whether a rare one has laid it. Works on both sides. */
    public boolean isRare() {
        return entityData.get(DATA_RARE);
    }

    /** Lets thorns shoot out of it. That only shows; the hare does the damage. */
    void growThorns() {
        entityData.set(DATA_THORNS, true);
    }

    /** Sends it off, for so many ticks. */
    void fly(Vec3 way, int ticks) {
        snapTo(getX(), getY() + FLIES_AT, getZ());
        entityData.set(DATA_FLIGHT, way.toVector3f());
        setLit(true);
        ticksLeft = ticks;
    }

    /** Its time starts over, so that it can't melt away in the middle of an attack. */
    void renew() {
        ticksLeft = LIFETIME;
    }

    void shatter() {
        if (isWhole()) {
            entityData.set(DATA_SHATTERED, true);
            ticksLeft = SHATTERS_IN;
            playSound(RimehareModule.BREAK_PLATE, 0.7F, 0.9F + getRandom().nextFloat() * 0.2F);
        }
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 flight = new Vec3(entityData.get(DATA_FLIGHT));
        boolean flies = !flight.equals(Vec3.ZERO) && !isShattered();
        if (flies) {
            setPos(position().add(flight));
        }
        if (level().isClientSide()) {
            return;
        }
        if (flies && maker != null && (maker.plateFlies(this) || !level().noCollision(this))) {
            shatter();
        }
        if (--ticksLeft <= 0 && isShattered()) {
            discard();
        } else if (ticksLeft <= 0 || maker == null || !maker.isAlive()) {
            // A hare that was unloaded or caught isn't alive either.
            shatter();
        }
    }

    /** Whatever hits it, a fist or an arrow, breaks it. Only beasts don't, or the hare would cut its own track. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (!isWhole() || source.getEntity() instanceof BeastEntity) {
            return false;
        }
        shatter();
        return true;
    }

    /** So that players and arrows can hit it, until it is broken. */
    @Override
    public boolean isPickable() {
        return !isShattered();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_SHATTERED.equals(accessor) && isShattered()) {
            shattering.start(tickCount);
        }
        if (DATA_THORNS.equals(accessor) && entityData.get(DATA_THORNS)) {
            piercing.start(tickCount);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_LIT, false);
        builder.define(DATA_SHATTERED, false);
        builder.define(DATA_THORNS, false);
        builder.define(DATA_RARE, false);
        builder.define(DATA_FLIGHT, new Vector3f());
    }
}
