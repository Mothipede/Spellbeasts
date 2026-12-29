package dev.spellbeasts.beast.razorback;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Charges in a straight line, and gets its tusks stuck in any solid block that is in the way. */
public final class Razorback extends BeastEntity {
    static final Attack CHARGE = new Attack("charge", 30, 28, 24, 16, 9);
    static final Attack SWEEP = new Attack("sweep", 12, 4, 14, 2.5F, 6.5F);
    static final Attack KICK = new Attack("kick", 12, 3, 12, 2, 5);

    static final SoundEvent GRUNT = ModSounds.register("beast.razorback.attack");
    private static final SoundEvent AMBIENT = ModSounds.register("beast.razorback.ambient");
    private static final SoundEvent HURT = ModSounds.register("beast.razorback.hurt");
    private static final SoundEvent DEATH = ModSounds.register("beast.razorback.death");
    private static final SoundEvent SCRAPE = ModSounds.register("beast.razorback.scrape");
    private static final SoundEvent ANGRY = ModSounds.register("beast.razorback.charge");
    private static final SoundEvent CRASH = ModSounds.register("beast.razorback.crash");

    /** Blocks a tick. */
    private static final double SPEED = 0.6;
    /** It looks for walls in steps this long, so that the tusks always end up equally deep in the block. */
    private static final double LOOK = 0.1;
    /** How far a shoulder may brush against something without stopping the charge. */
    private static final double BRUSH = 0.2;
    /** How far the head reaches out of the hitbox, less the part that goes into the block. */
    private static final double SNOUT = 0.5;
    /** A charge shorter than this has no force yet. With the snout it makes a run-up of 4 blocks. */
    private static final double RUN_UP = 4 - SNOUT;
    /** Time for about four blows of an iron sword, so that a level III needs two crashes. */
    private static final int STUCK = 50;
    /**
     * A wild one charges from this distance on. Any closer, a player with some lag couldn't step aside in time, and with their
     * back to a wall the run-up would be too short to hold it.
     */
    private static final double CLOSEST = 5;
    /** It jumps down this far in a charge, and stops at anything deeper. */
    private static final int DEEPEST_DROP = 3;
    private static final double THROW = 1;
    /** The sign to step aside, with a roar. The aim is fixed 4 ticks later, sooner than anyone reacts. */
    private static final int LAST_SCRAPE = 20;
    /** Makes a helper charge about every 4 seconds, with the attack itself. */
    private static final int HELPER_REST = 20;

    private Vec3 chargeStart = Vec3.ZERO;
    private boolean chargeHit;
    /** Whether this charge directly follows one that missed. There is only one such extra charge. */
    private boolean secondCharge;

    public Razorback(EntityType<? extends Razorback> type, Level level) {
        super(type, level);
    }

    // Choosing

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (!isHelper() && hasLineOfSight(target)) {
            Vec3 to = target.position().subtract(position());
            boolean isBehind = to.dot(Vec3.directionFromRotation(0, yBodyRot)) < -0.3 * distance;
            if (isBehind && distance < 2.8) {
                return KICK;
            }
            if (!isBehind && distance < 3.2) {
                return SWEEP;
            }
        }
        // Finding out whether there is a way to the target takes the game some work, so it isn't done every tick.
        if (tickCount % 10 == 0 && canCharge(target) && canReach(target)) {
            secondCharge = false;
            return CHARGE;
        }
        return null;
    }

    /**
     * Whether the way to the target is long enough and free. It never runs into what was there before, or a single block would
     * catch it again and again. What gets in its way later, or stands behind a target that steps aside, does catch it.
     */
    private boolean canCharge(LivingEntity target) {
        double distance = distanceTo(target);
        Vec3 way = target.position().subtract(position()).multiply(1, 0, 1).normalize();
        return distance <= CHARGE.reach() && (isHelper() || distance >= CLOSEST) && hasLineOfSight(target)
                && findWall(way, distance - (getBbWidth() + target.getBbWidth()) / 2) == null;
    }

    /** Cuts off the way of whoever runs, also with its tusks. It still never leaves its line. */
    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == CHARGE ? AIM_LOCK + distance / SPEED : attack == SWEEP ? AIM_LOCK : 0;
    }

    /** Not where a tree or wall is in the way, or everyone who runs about in a wood would have it stuck all the time. */
    @Override
    protected Vec3 aimedPlace(Attack attack, LivingEntity target) {
        Vec3 place = super.aimedPlace(attack, target);
        Vec3 way = place.subtract(position()).multiply(1, 0, 1);
        return attack == CHARGE && findWall(way.normalize(), way.length()) != null ? target.position() : place;
    }

    @Override
    protected int restAfter(Attack attack) {
        return isHelper() ? HELPER_REST : super.restAfter(attack);
    }

    /** Helping from a book, it hits twice as hard as other beasts, but only every 4 seconds. */
    @Override
    protected float damageOf(Attack attack) {
        return isHelper() ? super.damageOf(attack) * 2 : super.damageOf(attack);
    }

    /** It kicks with its back to the target. */
    @Override
    protected float facing(Attack attack) {
        return attack == KICK ? 180 : 0;
    }

    // Attacking

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == CHARGE) {
            tickCharge(level, tick);
            return;
        }
        if (tick == 0) {
            playSound(GRUNT, 0.8F, getVoicePitch());
        }
        if (attack.isActive(tick)) {
            strikeInFront(attack, 100);
        }
    }

    private void tickCharge(ServerLevel level, int tick) {
        if (tick < CHARGE.windUp()) {
            // The hoof touches the ground in the middle of each of the three scrapes, see the animation.
            if (tick % 8 == 4 && tick <= LAST_SCRAPE) {
                playSound(SCRAPE, 1, getVoicePitch());
                kickUpDust(level, 10);
            }
            if (tick == LAST_SCRAPE) {
                playSound(ANGRY, 1, getVoicePitch());
            }
        } else if (CHARGE.isActive(tick)) {
            if (tick == CHARGE.windUp()) {
                chargeStart = position();
                chargeHit = false;
            }
            boolean goesOn = run(level, tick);
            if (!isOpen() && (!goesOn || tick == CHARGE.windUp() + CHARGE.active() - 1)) {
                finishCharge();
            }
        } else if (isEdgeAhead()) {
            // It skids to a halt, on ice for several blocks.
            stopRunning();
        }
    }

    /** One tick of the charge. Returns false if something has ended it. */
    private boolean run(ServerLevel level, int tick) {
        AABB lane = getBoundingBox().move(aim().scale(SNOUT)).inflate(0.15, 0, 0.15);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, lane)) {
            chargeHit |= strike(victim, CHARGE);
        }
        if (chargeHit && isHelper()) {
            // A helper has done its work and shouldn't run away from its owner.
            return false;
        }
        double speed = isInWater() ? SPEED / 2 : SPEED;
        Wall wall = findWall(aim(), SNOUT + speed);
        if (wall != null) {
            move(MoverType.SELF, aim().scale(Math.max(0, wall.distance - SNOUT)));
            crash(level, wall.pos);
            return false;
        }
        // The collision is the one of the last tick. Full blocks were found above, so this is a fence, a door or a trunk
        // at its shoulder.
        boolean isHeldUp = tick > CHARGE.windUp() && horizontalCollision && !slipPast();
        if (isHeldUp || isEdgeAhead()) {
            stopRunning();
            return false;
        }
        dash(speed);
        if (!isInWater()) {
            // Pressed to the ground, or it would sail off every downward slope, and every hit would make it hop.
            setDeltaMovement(getDeltaMovement().with(Direction.Axis.Y, Math.min(getDeltaMovement().y, -SPEED)));
        }
        if (tickCount % 3 == 0) {
            kickUpDust(level, 4);
        }
        return true;
    }

    private void stopRunning() {
        setDeltaMovement(0, getDeltaMovement().y, 0);
    }

    /** Ends the run. When it is weak and has missed, it turns round for one more. */
    private void finishCharge() {
        LivingEntity target = getTarget();
        if (isWeak() && !isHelper() && !chargeHit && !secondCharge && target != null && canCharge(target)) {
            secondCharge = true;
            startAttack(CHARGE);
        } else {
            endEarly();
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == CHARGE) {
            toss(victim, aim(), THROW);
        }
    }

    /** Runs into a block, and is stuck in it if the run-up was long enough. */
    private void crash(ServerLevel level, BlockPos wall) {
        setDeltaMovement(Vec3.ZERO);
        boolean hasForce = position().subtract(chargeStart).horizontalDistance() >= RUN_UP;
        // A helper is never stuck: that would only punish its owner.
        if (hasForce && !isHelper() && open(STUCK)) {
            playSound(CRASH, 1, 1);
            Vec3 tusks = position().add(aim().scale(getBbWidth() / 2 + SNOUT));
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(wall)),
                    tusks.x, getY(0.4), tusks.z, 30, 0.3, 0.3, 0.3, 0.1);
        }
    }

    // Reading the ground

    /** A full block in its way, and how many blocks it is in front of its chest. */
    private record Wall(BlockPos pos, double distance) {
    }

    /** The first wall within this many blocks in this direction, or null. */
    private @Nullable Wall findWall(Vec3 way, double range) {
        // Lifted a hair, so that the ground it stands on is never in the way.
        AABB chest = getBoundingBox().inflate(-BRUSH, -0.01, -BRUSH).move(way.scale(BRUSH));
        // On a slope the way ahead is higher than its feet are now.
        double climbed = 0;
        for (double distance = 0; distance <= range; distance += LOOK) {
            double higher = climbed;
            for (BlockPos pos : BlockPos.betweenClosed(chest.move(way.scale(distance)).move(0, climbed, 0))) {
                if (isFull(pos)) {
                    double top = pos.getY() + 1 - getY();
                    if (top - climbed > maxUpStep() || !isSlope(pos, Direction.getApproximateNearest(way))) {
                        return new Wall(pos.immutable(), distance);
                    }
                    higher = Math.max(higher, top);
                }
            }
            climbed = higher;
        }
        return null;
    }

    private boolean isFull(BlockPos pos) {
        return level().getBlockState(pos).isCollisionShapeFullBlock(level(), pos);
    }

    /**
     * Whether this step belongs to a slope, which it runs up, and isn't an obstacle. A slope goes on behind the step and to
     * at least one side of it. A block that a player has just put down stands alone.
     */
    private boolean isSlope(BlockPos pos, Direction ahead) {
        return isFull(pos.relative(ahead))
                && (isFull(pos.relative(ahead.getClockWise())) || isFull(pos.relative(ahead.getCounterClockWise())));
    }

    /** Whether the ground ends just in front of it, with a deep drop or lava behind the edge. */
    private boolean isEdgeAhead() {
        BlockPos.MutableBlockPos pos = BlockPos.containing(position().add(aim().scale(getBbWidth() / 2 + SPEED))).mutable();
        // From the height of its feet down to the ground below the deepest drop.
        for (int down = 0; down <= DEEPEST_DROP + 1; down++) {
            BlockState state = level().getBlockState(pos);
            if (state.getFluidState().is(FluidTags.LAVA)) {
                return true;
            }
            if (!state.getFluidState().isEmpty() || !state.getCollisionShape(level(), pos).isEmpty()) {
                return false;
            }
            pos.move(Direction.DOWN);
        }
        return true;
    }

    /** Moves aside a little when only a shoulder is caught. Returns whether the way is free then. */
    private boolean slipPast() {
        for (float turn : new float[] {Mth.HALF_PI, -Mth.HALF_PI}) {
            Vec3 aside = aim().yRot(turn).scale(BRUSH * 1.5);
            // Without the lowest part, because a step is no hindrance.
            AABB next = getBoundingBox().move(aside.add(aim().scale(SPEED))).contract(0, -maxUpStep(), 0);
            if (level().noCollision(this, next)) {
                move(MoverType.SELF, aside);
                return true;
            }
        }
        return false;
    }

    private void kickUpDust(ServerLevel level, int amount) {
        BlockState ground = getBlockStateOn();
        if (!ground.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.1, getZ(), amount, 0.4, 0.05, 0.4, 0.1);
        }
    }

    /** While it is stuck, neither blows nor explosions nor a rod move it, or the first one would pull it out of the wall. */
    @Override
    public void aiStep() {
        if (isOpen()) {
            setDeltaMovement(0, Math.min(getDeltaMovement().y, 0), 0);
        }
        super.aiStep();
    }

    // Sounds

    @Override
    protected SoundEvent getAmbientSound() {
        return AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return DEATH;
    }
}
