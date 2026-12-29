package dev.spellbeasts.beast.switchtail;

import dev.spellbeasts.beast.Attack;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A ring of light that a Switchtail has laid on the ground. At first it is dull and does nothing. Once it is lit it snaps shut
 * round the first one who stands in it. Whoever jumps over it is safe, and so is the Switchtail, as long as it knows where it
 * is going; see {@link Switchtail}.
 */
public final class TailRing extends Entity {
    /** Blocks, as it is drawn. */
    static final float RADIUS = 1.25F;
    /** Feet higher than this above it are out of its reach: a jump, or a step up. */
    private static final double HEIGHT = 0.4;
    /** As long as its animation. */
    private static final int SNAPS_IN = 6;

    private static final EntityDataAccessor<Boolean> DATA_LIT = SynchedEntityData.defineId(TailRing.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SNAPPED = SynchedEntityData.defineId(TailRing.class, EntityDataSerializers.BOOLEAN);

    /** Client: how long ago it closed. */
    public final AnimationState snapping = new AnimationState();

    // Server only.
    private @Nullable Switchtail maker;
    private Attack attack = Switchtail.SNARE;
    private int dullFor;
    private int ticksLeft;

    public TailRing(EntityType<? extends TailRing> type, Level level) {
        super(type, level);
    }

    /**
     * Puts one on the ground.
     *
     * @param attack  the one that it belongs to, for its damage
     * @param dullFor ticks until it can catch anyone
     * @param litFor  ticks from then on until it goes out
     */
    static TailRing lay(ServerLevel level, Switchtail maker, Vec3 at, Attack attack, int dullFor, int litFor) {
        TailRing ring = new TailRing(SwitchtailModule.RING, level);
        ring.maker = maker;
        ring.attack = attack;
        ring.dullFor = dullFor;
        ring.ticksLeft = dullFor + litFor;
        ring.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360, 0);
        level.addFreshEntity(ring);
        return ring;
    }

    /** Whether it still lies there, dull or lit. */
    boolean isWhole() {
        return isAlive() && !isSnapped();
    }

    /** Whether it catches whoever stands in it. Works on both sides. */
    public boolean isLit() {
        return entityData.get(DATA_LIT);
    }

    /** Works on both sides. */
    public boolean isSnapped() {
        return entityData.get(DATA_SNAPPED);
    }

    /** Closes it, with or without someone in it. */
    void snap() {
        if (isWhole()) {
            entityData.set(DATA_SNAPPED, true);
            ticksLeft = SNAPS_IN;
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            return;
        }
        if (--ticksLeft <= 0 && isSnapped()) {
            discard();
        } else if (ticksLeft <= 0 || maker == null || !maker.isAlive()) {
            // A Switchtail that was unloaded or caught isn't alive either.
            snap();
        } else if (dullFor > 0) {
            if (--dullFor == 0) {
                entityData.set(DATA_LIT, true);
                playSound(SwitchtailModule.RING_READY, 0.6F, 0.95F + getRandom().nextFloat() * 0.1F);
            }
        } else if (isWhole()) {
            catchSomeone(maker);
        }
    }

    private void catchSomeone(Switchtail maker) {
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0, HEIGHT, 0))) {
            double height = victim.getY() - getY();
            boolean isInside = victim.position().subtract(position()).horizontalDistance() <= RADIUS && Math.abs(height) < HEIGHT;
            if (isInside && maker.snatch(victim, attack)) {
                playSound(SwitchtailModule.RING_SNAP, 1, 1);
                snap();
                return;
            }
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_SNAPPED.equals(accessor) && isSnapped()) {
            snapping.start(tickCount);
        }
    }

    @Override
    protected MovementEmission getMovementEmission() {
        return MovementEmission.NONE;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_LIT, false);
        builder.define(DATA_SNAPPED, false);
    }

    // Never saved, see SwitchtailModule.

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
