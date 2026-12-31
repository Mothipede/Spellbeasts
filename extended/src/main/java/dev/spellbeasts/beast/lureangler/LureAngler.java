package dev.spellbeasts.beast.lureangler;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * An anglerfish of the black lakes. Its own eyes are blind. It sees with the one on its rod, and whoever looks into that one has to come.
 * They live in groups, see {@link AnglerLake}.
 *
 * <p>They swim deep under the black oil, where nobody sees them, and leave everybody on land alone. Whoever gets into the oil has the whole
 * group around them, and sees each one only when it is right before their face.
 *
 * <p><b>Its trick is that eye.</b> A blow or a shot while it stares puts it out, and the angler drifts about blind.
 */
public final class LureAngler extends BeastEntity {
    static final Attack BITE = new Attack("bite", 12, 4, 16, 1.7F, 6);
    /** Through its target and back, three times. */
    static final Attack RUSH = new Attack("rush", 18, 52, 20, 0.3F, 4);
    /** A light in the dark that pulls whoever looks at it to the teeth, and at the end those snap shut. */
    static final Attack STARE = new Attack("stare", 20, 30, 16, 1.7F, 10);

    private static final double RUSH_SPEED = 0.6;
    /** Ticks. */
    private static final int RUSHES_FOR = 12;
    private static final int TURNS_FOR = 8;
    /** It stops turning so many ticks before it comes back. In the oil its target is slow, so this is short. */
    private static final int TURN_LOCK = 4;
    private static final double RUSHES_FROM = 3;
    private static final double RUSHES_WITHIN = 8;
    private static final double SWIM_SPEED = 0.2;
    /** While nobody is there: sometimes slowly, sometimes in a dash. */
    private static final double SLOWEST_DRIFT = 0.05;
    private static final double FASTEST_DRIFT = 0.22;
    private static final double RISES = 0.08;
    /** So deep under the surface not even its rod sticks out. */
    private static final double HIDDEN_BELOW = 1.7;
    /** The group circles its target this far away, just out of sight, and at this many radians a tick. */
    private static final double CIRCLES_AT = 2;
    private static final double CIRCLES_BY = 0.07;
    /** Nearer than this its eye pulls nobody any more. */
    private static final double NEAR = 1.2;

    /** No farther than one can see in the oil. */
    private static final double SHINES = 4;
    private static final double PULL = 0.2;
    private static final int PULLS_EVERY = 4;
    /** The cosine of how far from the middle of their view the eye still catches somebody: 30 degrees. */
    private static final double LOOKS_AT = 0.87;
    private static final int BLINDED = 70;
    /** So many of a group attack somebody at the same time. The others wait their turn. */
    private static final int AT_ONCE = 2;
    private static final double GROUP_WITHIN = 14;

    private static final int DRIFTS_FOR = 40;
    private static final int FLOPS_EVERY = 14;
    private static final int LOOKS_FOR_WATER_WITHIN = 8;

    /** Where it drifts while nobody is there. */
    private @Nullable Vec3 driftsTo;
    private double driftSpeed;
    private int nextDrift;

    public LureAngler(EntityType<? extends LureAngler> type, Level level) {
        super(type, level);
        setPathfindingMalus(PathType.WATER, 0);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // It swims by itself, and never walks.
        goalSelector.removeAllGoals(goal -> goal instanceof FloatGoal || goal instanceof WaterAvoidingRandomStrollGoal);
    }

    @Override
    protected void onAppear(ServerLevel level) {
        AnglerLake.fill(level, this);
    }

    // Fighting

    /** Only who is in the oil, and not in a boat. That also makes it forget whoever gets out. */
    @Override
    public boolean canAttack(LivingEntity target) {
        return isInOil(target) && super.canAttack(target);
    }

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (!isAfloat() || !getSensing().hasLineOfSight(target) || !isItsTurn(target)) {
            return null;
        }
        return choose()
                .add(distance - getBbWidth() / 2 < BITE.reach(), BITE, 5)
                .add(distance > RUSHES_FROM && distance < RUSHES_WITHIN, RUSH, 3)
                .add(distance < SHINES && hasRested(STARE, 200) && !isStaredAt(target), STARE, 3)
                .pick();
    }

    private boolean isItsTurn(LivingEntity target) {
        return level().getEntitiesOfClass(LureAngler.class, getBoundingBox().inflate(GROUP_WITHIN),
                other -> other != this && other.currentAttack() != null && other.getTarget() == target).size() < AT_ONCE;
    }

    private boolean isStaredAt(LivingEntity target) {
        return !level().getEntitiesOfClass(LureAngler.class, getBoundingBox().inflate(GROUP_WITHIN),
                other -> other.currentAttack() == STARE && other.getTarget() == target).isEmpty();
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == RUSH ? AIM_LOCK + distance / RUSH_SPEED : attack == BITE ? AIM_LOCK : 0;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == RUSH) {
            tickRush(level, tick);
        } else if (attack == STARE) {
            tickStare(level, tick);
        } else {
            if (tick == BITE.windUp()) {
                playSound(LureAnglerModule.BITE, 1.2F, 1);
            }
            if (BITE.isActive(tick)) {
                strikeInFront(BITE, 90);
            }
        }
    }

    private void tickRush(ServerLevel level, int tick) {
        if (!RUSH.isActive(tick)) {
            return;
        }
        LivingEntity target = getTarget();
        int ofThisRush = (tick - RUSH.windUp()) % (RUSHES_FOR + TURNS_FOR);
        if (ofThisRush >= RUSHES_FOR || isBankAhead(aim()) || horizontalCollision && ofThisRush > 1) {
            setDeltaMovement(getDeltaMovement().scale(0.4));
            if (target != null && ofThisRush < RUSHES_FOR + TURNS_FOR - TURN_LOCK) {
                turnAim(target.position(), 45);
            }
            return;
        }
        if (ofThisRush == 0) {
            nextStrike();
            playSound(LureAnglerModule.RUSH, 1.2F, 1);
        }
        setDeltaMovement(aim().scale(RUSH_SPEED).add(0, target == null ? 0 : rise(target.getY() - getY()), 0));
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(RUSH.reach()))) {
            strike(victim, RUSH);
        }
    }

    /** Pulls its target for as long as they look at it. Looking away is enough to get free. */
    private void tickStare(ServerLevel level, int tick) {
        Vec3 eye = lure();
        if (tick == 0) {
            playSound(LureAnglerModule.STARE, 1.5F, 1);
        } else if (tick < STARE.windUp() && tick % 3 == 0) {
            level.sendParticles(ParticleTypes.GLOW, eye.x, eye.y, eye.z, 2, 0.2, 0.2, 0.2, 0);
        }
        if (tick == STARE.windUp() + STARE.active() - 1) {
            playSound(LureAnglerModule.BITE, 1.3F, 0.8F);
            strikeInFront(STARE, 90);
            return;
        }
        LivingEntity target = getTarget();
        if (!STARE.isActive(tick) || target == null) {
            return;
        }
        turnAim(target.position(), 10);
        Vec3 way = eye.subtract(target.getEyePosition());
        boolean isCaught = way.length() < SHINES && way.length() > NEAR && target.getLookAngle().dot(way.normalize()) > LOOKS_AT
                && hasLineOfSight(target);
        if (isCaught && tick % PULLS_EVERY == 0) {
            target.stopRiding();
            Vec3 pull = way.multiply(1, 0, 1).normalize().scale(PULL);
            target.setDeltaMovement(pull.x, target.getDeltaMovement().y, pull.z);
            // Players move themselves, so they have to be told.
            target.syncVelocity = true;
        }
    }

    /** Where the eye on its rod is. */
    private Vec3 lure() {
        return position().add(Vec3.directionFromRotation(0, yBodyRot).scale(0.6 * getScale())).add(0, 1.5 * getScale(), 0);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean stared = currentAttack() == STARE;
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && stared && isAlive() && source.getEntity() instanceof Player) {
            playSound(LureAnglerModule.BLINDED, 1.3F, 1);
            open(BLINDED);
        }
        return hurt;
    }

    @Override
    protected boolean canReach(LivingEntity target) {
        return isAfloat() && isInOil(target);
    }

    /** Silent until it has somebody, or its voice would give it away. */
    @Override
    public void playAmbientSound() {
        if (getTarget() != null) {
            super.playAmbientSound();
        }
    }

    // Swimming

    /** In water or in oil. The game's own check knows only water. */
    private boolean isAfloat() {
        return getFluidHeight(FluidTags.WATER) > 0;
    }

    private boolean isInOil(LivingEntity creature) {
        return !creature.isPassenger() && isWater(creature.blockPosition());
    }

    /** It hangs where it is. */
    @Override
    public boolean isNoGravity() {
        return isAfloat() || super.isNoGravity();
    }

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        getNavigation().stop();
        if (isAfloat()) {
            // Each one at its own place in the circle.
            double angle = getId() * 2.4 + tickCount * CIRCLES_BY;
            swim(target.position().add(Math.cos(angle) * CIRCLES_AT, 0, Math.sin(angle) * CIRCLES_AT), 0.2, SWIM_SPEED);
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (!isAfloat()) {
            flop();
        } else if (getTarget() == null && currentAttack() == null && !isOpen()) {
            drift();
        } else if (isOpen() || currentAttack() != null && currentAttack() != RUSH) {
            setDeltaMovement(getDeltaMovement().scale(0.8));
        }
    }

    /** Now here, now there, like any fish. */
    private void drift() {
        if (--nextDrift <= 0) {
            nextDrift = DRIFTS_FOR + random.nextInt(DRIFTS_FOR);
            BlockPos place = blockPosition().offset(random.nextInt(17) - 8, random.nextInt(5) - 2, random.nextInt(17) - 8);
            driftsTo = isWater(place) ? Vec3.atBottomCenterOf(place) : null;
            driftSpeed = Mth.nextDouble(random, SLOWEST_DRIFT, FASTEST_DRIFT);
        }
        swim(driftsTo == null ? position() : driftsTo, 0.5, driftSpeed);
    }

    /** One tick of swimming there, but neither up the bank nor out of the water. */
    private void swim(Vec3 to, double near, double speed) {
        Vec3 way = to.subtract(position());
        Vec3 flat = way.multiply(1, 0, 1);
        if (flat.lengthSqr() > 0.01) {
            // Adding 0 turns -0 into 0, which the game can't turn to.
            setYRot(Mth.approachDegrees(getYRot() + 0F, (float) Math.toDegrees(Mth.atan2(-flat.x, flat.z)), 12));
            yBodyRot = getYRot();
        }
        Vec3 step = flat.length() < near || isBankAhead(flat.normalize()) ? Vec3.ZERO : flat.normalize().scale(speed);
        setDeltaMovement(step.x, rise(way.y), step.z);
    }

    /** How fast it goes up or down for this difference in height. Where the oil is deep enough, nothing of it ever sticks out. */
    private double rise(double difference) {
        double tooHigh = Math.max(0, HIDDEN_BELOW * getScale() - depth());
        return Math.clamp(tooHigh > 0 ? -tooHigh * 0.4 : Math.min(difference, depth() - HIDDEN_BELOW * getScale()) * 0.2, -RISES, RISES);
    }

    /** How far its feet are below the surface. */
    private double depth() {
        BlockPos pos = blockPosition();
        double surface = getY();
        while (isWater(pos) && surface < getY() + 4) {
            surface = pos.getY() + level().getFluidState(pos).getHeight(level(), pos);
            pos = pos.above();
        }
        return surface - getY();
    }

    private boolean isBankAhead(Vec3 way) {
        return !isWater(BlockPos.containing(position().add(way.scale(getBbWidth() / 2 + 0.6))));
    }

    private boolean isWater(BlockPos pos) {
        return level().getFluidState(pos).is(FluidTags.WATER);
    }

    /** On dry land it can only hop towards the nearest water. */
    private void flop() {
        if (!onGround() || tickCount % FLOPS_EVERY != 0) {
            return;
        }
        Vec3 way = Vec3.directionFromRotation(0, random.nextFloat() * 360);
        for (BlockPos pos : BlockPos.withinManhattan(blockPosition(), LOOKS_FOR_WATER_WITHIN)) {
            if (isWater(pos)) {
                way = Vec3.atBottomCenterOf(pos).subtract(position()).multiply(1, 0, 1).normalize();
                break;
            }
        }
        setDeltaMovement(way.x * 0.3, 0.35, way.z * 0.3);
        playSound(LureAnglerModule.FLOP, 0.8F, 1);
    }

    /** Nobody can catch it: all it has to give is its curse. */
    @Override
    public boolean holdsPower() {
        return false;
    }
}
