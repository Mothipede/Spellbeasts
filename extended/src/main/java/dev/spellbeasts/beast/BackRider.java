package dev.spellbeasts.beast;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A beast that can hang on to somebody's back until it is shaken off. While it hangs there, its attack is {@link #hold}. */
public abstract class BackRider extends BeastEntity {
    /** The entity id of the creature it holds; 0 for none. Not saved, so it never comes back from disk holding someone. */
    private static final EntityDataAccessor<Integer> DATA_HOST = SynchedEntityData.defineId(BackRider.class, EntityDataSerializers.INT);

    protected BackRider(EntityType<? extends BackRider> type, Level level) {
        super(type, level);
    }

    /** The attack that goes on for as long as it hangs on. */
    protected abstract Attack hold();

    /** Where it is on a host who stands here. */
    public abstract Vec3 placeOn(LivingEntity host, Vec3 hostPos, float hostYaw);

    /** Whether what the host is doing right now makes it let go. */
    protected abstract boolean isShakenOff(LivingEntity host);

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_HOST, 0);
    }

    private boolean isRiding() {
        return entityData.get(DATA_HOST) != 0;
    }

    /** Whom it holds, or null. Works on both sides. Also null when the host has left this world or logged out. */
    public final @Nullable LivingEntity host() {
        return isRiding() && level().getEntity(entityData.get(DATA_HOST)) instanceof LivingEntity host ? host : null;
    }

    /** One on a back is enough. */
    protected final boolean canHold(LivingEntity victim) {
        return level().getEntitiesOfClass(BackRider.class, victim.getBoundingBox().inflate(1), other -> other.host() == victim).isEmpty();
    }

    protected final void holdOnTo(LivingEntity victim) {
        entityData.set(DATA_HOST, victim.getId());
        startAttack(hold());
    }

    /**
     * Call it every tick of {@link #hold}.
     *
     * @param firmGrip nothing shakes it off before this tick
     * @param open     how long it is open after it was shaken off
     * @return the host, or null if it has let go
     */
    protected final @Nullable LivingEntity tickHold(ServerLevel level, int tick, int firmGrip, int open) {
        LivingEntity host = host();
        if (host == null || !canAttack(host)) {
            stopAttack();
            return null;
        }
        stickTo(host);
        if (tick < firmGrip || !isShakenOff(host)) {
            return host;
        }
        level.sendParticles(ParticleTypes.POOF, getX(), getY(0.6), getZ(), 8, 0.3, 0.3, 0.3, 0.02);
        if (!open(open)) {
            // It was open a moment ago. It still has to let go.
            stopAttack();
        }
        return null;
    }

    private void stickTo(LivingEntity host) {
        setPos(placeOn(host, host.position(), host.yBodyRot));
        setDeltaMovement(Vec3.ZERO);
        setYRot(host.yBodyRot);
        setYHeadRot(host.yBodyRot);
        yBodyRot = host.yBodyRot;
    }

    /** Runs as soon as the hold is over, for whatever reason. */
    private void getOff() {
        LivingEntity host = host();
        entityData.set(DATA_HOST, 0);
        noPhysics = false;
        if (host != null && !level().noCollision(this)) {
            // The host's back was in a wall, but where the host stands there is room.
            setPos(host.position());
        }
        setDeltaMovement(Vec3.directionFromRotation(0, getYRot()).scale(-0.3).add(0, 0.2, 0));
    }

    @Override
    public void tick() {
        if (level() instanceof ServerLevel && isRiding() && (!isAlive() || currentAttack() != hold())) {
            getOff();
        }
        noPhysics = isRiding();
        super.tick();
        if (level().isClientSide() && host() instanceof LivingEntity host) {
            // The host moves smoothly here, so it must not wait for the next packet.
            stickTo(host);
        }
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return isRiding() && source.getEntity() == host() || super.isInvulnerableTo(level, source);
    }

    /** The host's eyes are inside its box. Without this they could aim at nothing else. */
    @Override
    public boolean canBePickedFromInside() {
        return !isRiding();
    }

    @Override
    public boolean isPushable() {
        return !isRiding() && super.isPushable();
    }

    @Override
    protected void pushEntities() {
        if (!isRiding()) {
            super.pushEntities();
        }
    }

    @Override
    public boolean isNoGravity() {
        return isRiding() || super.isNoGravity();
    }
}
