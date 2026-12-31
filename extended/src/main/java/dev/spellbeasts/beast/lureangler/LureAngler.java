package dev.spellbeasts.beast.lureangler;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
 * They live in groups, see {@link AnglerLake}, and never leave the water.
 *
 * <p><b>Its trick is that eye.</b> A blow or a shot while it stares puts it out, and the angler drifts about blind.
 */
public final class LureAngler extends BeastEntity {
    static final Attack BITE = new Attack("bite", 12, 4, 16, 1.7F, 8);
    static final Attack RUSH = new Attack("rush", 18, 14, 20, 0.3F, 10);
    /** Does no harm by itself, but it pulls whoever looks at it to the teeth of the others. */
    static final Attack STARE = new Attack("stare", 20, 30, 16, 10, 0);

    private static final double RUSH_SPEED = 0.6;
    private static final double RUSHES_FROM = 2.5;
    private static final double RUSHES_WITHIN = 8;
    private static final double SWIM_SPEED = 0.2;
    private static final double DRIFT_SPEED = 0.05;
    private static final double RISES = 0.08;
    /** The part of it that stays under the surface. Nobody could see through the ink, so its teeth and its rod stick out. */
    private static final double UNDER_WATER = 0.5;
    /** How near it comes to its target. */
    private static final double NEAR = 1.2;

    private static final double PULL = 0.2;
    private static final int PULLS_EVERY = 4;
    /** The cosine of how far from the middle of their view the eye still catches somebody: 30 degrees. */
    private static final double LOOKS_AT = 0.87;
    private static final int BLINDED = 70;
    /** So many of a group attack somebody at the same time. The others wait their turn. */
    private static final int AT_ONCE = 2;
    private static final double GROUP_WITHIN = 14;

    private static final int DRIFTS_FOR = 80;
    private static final int FLOPS_EVERY = 14;
    private static final int LOOKS_FOR_WATER_WITHIN = 8;

    /** Where it drifts while nobody is there. */
    private @Nullable Vec3 driftsTo;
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

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (!isSwimming(this) || !getSensing().hasLineOfSight(target) || !isItsTurn(target)) {
            return null;
        }
        return choose()
                .add(distance - getBbWidth() / 2 < BITE.reach(), BITE, 5)
                .add(isSwimming(target) && distance > RUSHES_FROM && distance < RUSHES_WITHIN, RUSH, 3)
                .add(distance > RUSHES_FROM && distance < STARE.reach() && hasRested(STARE, 200) && !isStaredAt(target), STARE, 3)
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
        if (tick == RUSH.windUp()) {
            playSound(LureAnglerModule.RUSH, 1.2F, 1);
        }
        if (!RUSH.isActive(tick)) {
            return;
        }
        if (isBankAhead(aim()) || horizontalCollision && tick > RUSH.windUp() + 1) {
            setDeltaMovement(Vec3.ZERO);
            endEarly();
            return;
        }
        LivingEntity target = getTarget();
        setDeltaMovement(aim().scale(RUSH_SPEED).add(0, target == null ? 0 : rise(placeToAttack(target).y - getY()), 0));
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
        LivingEntity target = getTarget();
        if (!STARE.isActive(tick) || target == null) {
            return;
        }
        turnAim(target.position(), 10);
        Vec3 way = eye.subtract(target.getEyePosition());
        boolean isCaught = way.length() < STARE.reach() && way.length() > NEAR && target.getLookAngle().dot(way.normalize()) > LOOKS_AT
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

    /** From the bank it can only be reached by its stare, and that is enough for a fight. */
    @Override
    protected boolean canReach(LivingEntity target) {
        return isSwimming(this) && (isSwimming(target) || distanceTo(target) < STARE.reach() && hasLineOfSight(target));
    }

    // Swimming

    /** In water or in ink. The game's own check knows only water. */
    private static boolean isSwimming(LivingEntity creature) {
        return creature.getFluidHeight(FluidTags.WATER) > 0;
    }

    /** It hangs where it is. */
    @Override
    public boolean isNoGravity() {
        return isSwimming(this) || super.isNoGravity();
    }

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        getNavigation().stop();
        if (isSwimming(this)) {
            swim(placeToAttack(target), NEAR + getBbWidth() / 2, SWIM_SPEED);
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (!isSwimming(this)) {
            flop();
        } else if (getTarget() == null && currentAttack() == null && !isOpen()) {
            drift();
        } else if (isOpen() || currentAttack() != null && currentAttack() != RUSH) {
            setDeltaMovement(getDeltaMovement().scale(0.8));
        }
    }

    /** It follows down whoever dives, and comes to the surface for everybody else. */
    private Vec3 placeToAttack(LivingEntity target) {
        return target.isEyeInFluid(FluidTags.WATER) ? target.position() : atSurface(target.position());
    }

    /** So far up that it rises until it is there. */
    private Vec3 atSurface(Vec3 place) {
        return place.with(Direction.Axis.Y, getY() + 1);
    }

    /** From one place to the next at the surface, slowly. */
    private void drift() {
        if (--nextDrift <= 0) {
            nextDrift = DRIFTS_FOR + random.nextInt(DRIFTS_FOR);
            BlockPos place = blockPosition().offset(random.nextInt(13) - 6, 0, random.nextInt(13) - 6);
            driftsTo = isWater(place) ? Vec3.atBottomCenterOf(place) : null;
        }
        if (driftsTo != null) {
            swim(atSurface(driftsTo), 0.5, DRIFT_SPEED);
        }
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

    /** How fast it goes up or down for this difference in height. It never leaves the water. */
    private double rise(double difference) {
        double up = Math.clamp(difference * 0.2, -RISES, RISES);
        return getFluidHeight(FluidTags.WATER) > getBbHeight() * UNDER_WATER ? up : Math.min(up, 0);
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
