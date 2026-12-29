package dev.spellbeasts.beast.newt;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A tail without its newt. One that was struck off lies there thrashing for a while and harms nobody. One that a rare newt has
 * thrown flies in an arc, swells up where it lands, and bursts.
 */
public final class NewtTail extends Entity {
    /** Ticks in the air, and from landing to bursting: as long as its animation. */
    static final int FLIGHT = 14;
    static final int SWELLS_FOR = 30;
    private static final int LIES_FOR = 10 * 20;
    private static final double ARC = 3;
    private static final double GRAVITY = 0.06;

    private static final int LYING = 0;
    private static final int FLYING = 1;
    private static final int SWELLING = 2;
    private static final EntityDataAccessor<Integer> DATA_STATE = SynchedEntityData.defineId(NewtTail.class, EntityDataSerializers.INT);
    /** Whether it comes from a newt that shows its second skin. */
    private static final EntityDataAccessor<Boolean> DATA_SECOND = SynchedEntityData.defineId(NewtTail.class, EntityDataSerializers.BOOLEAN);

    /** Client: how long it has been swelling. */
    public final AnimationState swelling = new AnimationState();

    // Server only.
    private @Nullable Newt thrower;
    private Vec3 from = Vec3.ZERO;
    private Vec3 to = Vec3.ZERO;
    /** Ticks since the current state began. */
    private int age;

    public NewtTail(EntityType<? extends NewtTail> type, Level level) {
        super(type, level);
    }

    /** Leaves one lying where the newt has lost it. */
    static void drop(ServerLevel level, Newt newt, Vec3 at) {
        NewtTail tail = create(level, newt, at);
        // It jumps a little to a side, each of a rare one's to another.
        tail.setDeltaMovement((newt.getRandom().nextDouble() - 0.5) * 0.7, 0.3, (newt.getRandom().nextDouble() - 0.5) * 0.7);
        level.addFreshEntity(tail);
    }

    /** Throws one to this place, or as far as the way there is free. */
    static void fling(ServerLevel level, Newt newt, Vec3 place) {
        Vec3 start = newt.position().add(0, 1.4, 0);
        // At the height of a head, above steps and low plants.
        Vec3 end = level.clip(new ClipContext(start, place.add(0, 1.4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, newt)).getLocation();
        NewtTail tail = create(level, newt, start);
        tail.thrower = newt;
        tail.from = start;
        // A little short of a wall, or it would stick in it.
        tail.to = end.subtract(end.subtract(start).multiply(1, 0, 1).normalize().scale(0.4)).subtract(0, 1.2, 0);
        tail.entityData.set(DATA_STATE, FLYING);
        level.addFreshEntity(tail);
    }

    private static NewtTail create(ServerLevel level, Newt newt, Vec3 at) {
        NewtTail tail = new NewtTail(NewtModule.TAIL, level);
        tail.snapTo(at.x, at.y, at.z, newt.getRandom().nextFloat() * 360, 0);
        tail.entityData.set(DATA_SECOND, newt.showsSecondSkin());
        return tail;
    }

    /** Whether it has the second skin, like its newt. Works on both sides. */
    public boolean showsSecondSkin() {
        return entityData.get(DATA_SECOND);
    }

    /** Works on both sides. */
    public boolean isFlying() {
        return entityData.get(DATA_STATE) == FLYING;
    }

    /** Whether it will burst soon. Works on both sides. */
    public boolean isSwelling() {
        return entityData.get(DATA_STATE) == SWELLING;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_STATE.equals(accessor) && level().isClientSide() && isSwelling()) {
            swelling.start(tickCount);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        age++;
        if (isFlying()) {
            fly();
            return;
        }
        fall();
        if (isSwelling()) {
            swell(level);
        } else if (age >= LIES_FOR) {
            vanish(level);
        }
    }

    private void fly() {
        double part = Math.min((double) age / FLIGHT, 1);
        setPos(from.lerp(to, part).add(0, 4 * ARC * part * (1 - part), 0));
        if (age >= FLIGHT) {
            age = 0;
            setDeltaMovement(Vec3.ZERO);
            entityData.set(DATA_STATE, SWELLING);
        }
    }

    /** Down to the ground, and there it soon lies still. */
    private void fall() {
        setDeltaMovement(getDeltaMovement().add(0, -GRAVITY, 0));
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().multiply(onGround() ? 0.5 : 0.95, 0.95, onGround() ? 0.5 : 0.95));
    }

    private void swell(ServerLevel level) {
        if (thrower == null || !thrower.isAlive()) {
            // With the newt its poison dies too.
            vanish(level);
            return;
        }
        if (age % 3 == 1) {
            Newt.ring(level, position(), Newt.BURST_RADIUS, Newt.GREEN);
        }
        if (age >= SWELLS_FOR) {
            thrower.burst(level, this);
            playSound(NewtModule.BURST);
            level.sendParticles(Newt.GREEN, getX(), getY() + 0.5, getZ(), 60, Newt.BURST_RADIUS / 2, 0.4, Newt.BURST_RADIUS / 2, 0);
            discard();
        }
    }

    private void vanish(ServerLevel level) {
        level.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.2, getZ(), 6, 0.3, 0.1, 0.3, 0.01);
        discard();
    }

    @Override
    protected MovementEmission getMovementEmission() {
        return MovementEmission.NONE;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_STATE, LYING);
        builder.define(DATA_SECOND, false);
    }

    // Never saved, see NewtModule.

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
