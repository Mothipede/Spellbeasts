package dev.spellbeasts.beast.nineblades;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.beast.SpellBoss;
import dev.spellbeasts.util.Fleeting;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A blade that somebody has pulled out of the bull. It sticks in the ground until the fight is over, and shows where the
 * lines of old iron will run. It hurts nobody by itself: the bull does that.
 */
public final class OldBlade extends Fleeting {
    /** What it does, in the order in which clients are sent it. */
    public enum Pose {
        /** Turns over and over in a high arc, and hurts nobody. */
        SPINNING,
        STUCK,
        /** Still in the ground, but called. */
        SHAKING,
        /** Point first, straight at the bull. */
        FLYING
    }

    private static final EntityDataAccessor<Integer> DATA_POSE = SynchedEntityData.defineId(OldBlade.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_GOLDEN = SynchedEntityData.defineId(OldBlade.class, EntityDataSerializers.BOOLEAN);
    private static final int ARC_TICKS = 14;
    private static final double ARC_HEIGHT = 2.5;
    /** How high it flies when it is called, about at the hip of a player. */
    private static final double FLIGHT = 0.9;

    private @Nullable Fighter bull;
    /** The attack for which the bull calls it. */
    private @Nullable Attack call;
    /** Where it sticks in the ground. */
    private Vec3 home = Vec3.ZERO;
    private Vec3 arcFrom = Vec3.ZERO;
    private int arcTick;

    OldBlade(EntityType<? extends OldBlade> entityType, Level level) {
        super(entityType, level);
        noPhysics = true;
    }

    /** Throws a new one from here to the place where it will stay. */
    public static OldBlade fling(Fighter bull, Attack call, Vec3 from, Vec3 home) {
        OldBlade blade = new OldBlade(NineBladesModule.BLADE, bull.level());
        blade.bull = bull;
        blade.call = call;
        blade.entityData.set(DATA_GOLDEN, SpellBoss.isGodly(bull));
        blade.home = home;
        blade.snapTo(from, bull.getRandom().nextFloat() * 360, 0);
        blade.goHome();
        bull.level().addFreshEntity(blade);
        return blade;
    }

    public Vec3 home() {
        return home;
    }

    /** Out of a super rare bull. Works on both sides. */
    public boolean isGolden() {
        return entityData.get(DATA_GOLDEN);
    }

    /** Works on both sides. */
    public Pose pose() {
        return Pose.values()[entityData.get(DATA_POSE)];
    }

    private void setPose(Pose pose) {
        entityData.set(DATA_POSE, pose.ordinal());
    }

    /** Flies in an arc to where it belongs, from wherever it is. */
    public void goHome() {
        arcFrom = position();
        arcTick = 0;
        setPose(Pose.SPINNING);
    }

    public void shake() {
        setPose(Pose.SHAKING);
    }

    /** Puts it above this place on the floor, on its way in this direction. */
    public void flyAt(Vec3 floor, float yaw) {
        setPose(Pose.FLYING);
        setYRot(yaw);
        setPos(floor.add(0, FLIGHT, 0));
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel)) {
            return;
        }
        if (bull == null || bull.isRemoved()) {
            discard();
            return;
        }
        Pose pose = pose();
        if (pose == Pose.SPINNING) {
            tickArc();
        } else if (pose != Pose.STUCK && bull.currentAttack() != call) {
            // Something has stopped the bull, such as the end of its life.
            goHome();
        }
    }

    private void tickArc() {
        if (++arcTick < ARC_TICKS) {
            float done = arcTick / (float) ARC_TICKS;
            setPos(arcFrom.lerp(home, done).add(0, 4 * ARC_HEIGHT * done * (1 - done), 0));
        } else {
            setPos(home);
            setPose(Pose.STUCK);
            playSound(NineBladesModule.STUCK, 1, 1);
        }
    }

    /** The game would go by the small hitbox and hide it from the other side of the room. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return isSeenAcrossArena(distance);
    }

    /** Clients would otherwise show it jump from place to place. */
    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_POSE, Pose.SPINNING.ordinal());
        builder.define(DATA_GOLDEN, false);
    }
}
