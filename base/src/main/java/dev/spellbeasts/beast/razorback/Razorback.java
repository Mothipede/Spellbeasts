package dev.spellbeasts.beast.razorback;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.GroundRing;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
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

/**
 * Charges in a straight line, and gets its tusks stuck in any solid block that is in the way. Whoever gets round it is under the ridge
 * of blades on its back when it throws itself down. It also charges several times in a row, and shakes the ground by falling on its
 * back. That drives the razors which are stuck in a rare one deeper, and for a while it hardly rests. And a rare one spins across the
 * ground on them like a top, until it hits a wall.
 */
public final class Razorback extends BeastEntity {
    static final Attack CHARGE = new Attack("charge", 30, 28, 24, 16, 18);
    static final Attack SWEEP = new Attack("sweep", 12, 4, 14, 2.5F, 12);
    /** Onto its side, with the blades on its back first, for whoever is beside or behind it. Then it has to get up again. */
    static final Attack WALLOW_LEFT = new Attack("wallow_left", 16, 4, 26, 2.2F, 13);
    static final Attack WALLOW_RIGHT = new Attack("wallow_right", 16, 4, 26, 2.2F, 13);

    /** A short charge, up to {@link #RUNS} times in a row and each bending after its target, until one hits somebody or a wall. */
    static final Attack RAMPAGE = new Attack("rampage", 16, 26, 8, 16, 14);
    /**
     * Throws itself flat on its back, onto its razors. The shock runs along the ground, and whoever jumps it isn't hurt and finds it
     * belly up. But the razors of a rare one go in deeper, see {@link #hasRazorsDriven}.
     */
    static final Attack QUAKE = new Attack("quake", 20, 14, 26, 8, 12);
    /** Only a rare one: spins on its back after its target like a top. Lead it into a wall, and it lies there. */
    static final Attack RAZOR_SPIN = new Attack("razor_spin", 20, 50, 24, 9, 13);

    static final SoundEvent GRUNT = ModSounds.register("beast.razorback.attack");
    static final SoundEvent AMBIENT = ModSounds.register("beast.razorback.ambient");
    static final SoundEvent HURT = ModSounds.register("beast.razorback.hurt");
    static final SoundEvent DEATH = ModSounds.register("beast.razorback.death");
    private static final SoundEvent SCRAPE = ModSounds.register("beast.razorback.scrape");
    private static final SoundEvent ANGRY = ModSounds.register("beast.razorback.charge");
    private static final SoundEvent RAZORS = ModSounds.register("beast.razorback.razors");
    private static final SoundEvent THUD = ModSounds.register("beast.razorback.thud");
    private static final SoundEvent QUAKES = ModSounds.register("beast.razorback.quake");
    private static final SoundEvent CRASH = ModSounds.register("beast.razorback.crash");

    /** Blocks a tick. */
    private static final double SPEED = 0.6;
    /** Its runs are shorter, so they have to be faster to catch anyone. */
    private static final double RAMPAGE_SPEED = 0.8;
    /** How far these runs bend after their target, in degrees a tick. That catches who walks to and fro, but not who steps aside late. */
    private static final float RAMPAGE_TURNS = 3;
    /** It looks for walls in steps this long, so that the tusks always end up equally deep in the block. */
    private static final double LOOK = 0.1;
    /** How far a shoulder may brush against something without stopping the charge. */
    private static final double BRUSH = 0.2;
    /** How far the head reaches out of the hitbox, less the part that goes into the block. */
    private static final double SNOUT = 0.5;
    /** A charge shorter than this has no force yet. With the snout it makes a run-up of 4 blocks. */
    private static final double RUN_UP = 4 - SNOUT;
    /** Time for about four blows of a diamond sword. A level III takes two crashes and some blows in between. */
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
    private static final int RUNS = 3;
    /** A rare one shakes the ground when its target is this near, but not near enough for its tusks. */
    private static final double QUAKE_RANGE = 5.5;
    private static final double CLOSE = 3.2;
    private static final double TOP_SPEED = 0.34;
    /** Degrees a tick: too little for whoever turns round it. */
    private static final float TOP_TURNS = 4;
    private static final double TOP_RADIUS = 1.5;
    /** The same for its back, when they aren't in front of it. */
    private static final double BESIDE = 2.8;
    private static final int REST = 30;
    /** For so long the razors stay deep, unless a wall jolts them loose, and it rests this short between its attacks. */
    private static final int DRIVEN = 200;
    private static final int DRIVEN_REST = 10;
    /** It lies on its back for so many ticks after it has come down, and takes this much more there. */
    private static final int BELLY_UP = 24;
    private static final float SOFT_BELLY = 1.5F;
    /** It steps into its sweep, in blocks a tick, or everyone who keeps walking would get past the tusks. */
    private static final double LUNGE = 0.35;
    /** For so long nobody can raise the shield that has stopped a charge, as after the blow of an axe. */
    private static final float SHIELD_DOWN = 5;
    /** Makes a helper charge about every 4 seconds, with the attack itself. */
    private static final int HELPER_REST = 20;

    private static final EntityDataAccessor<Boolean> DATA_DRIVEN = SynchedEntityData.defineId(Razorback.class, EntityDataSerializers.BOOLEAN);

    /** Client: how deep its razors are, 1 driven in and less than 0 flung out, and the same a tick ago. */
    private float razorDepth;
    private float lastRazorDepth;
    private int drivenFor;

    private Vec3 chargeStart = Vec3.ZERO;
    private boolean chargeHit;
    /** Whether this charge directly follows one that missed. There is only one such extra charge. */
    private boolean secondCharge;
    /** How many runs of its rampage are still to come. */
    private int runsLeft;
    /** Whether it does something else next than the usual charge. Drawn anew with each attack. */
    private boolean wantsSpecial;
    private final GroundRing ring = new GroundRing(this, QUAKE);

    public Razorback(EntityType<? extends Razorback> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_DRIVEN, false);
    }

    // The razors of a rare one

    /** Whether it has just driven its razors in deeper. Until they work loose again it hardly rests. Works on both sides. */
    public boolean hasRazorsDriven() {
        return entityData.get(DATA_DRIVEN);
    }

    private void driveRazors(boolean driven) {
        if (driven != hasRazorsDriven()) {
            entityData.set(DATA_DRIVEN, driven);
            playSound(RAZORS, 1.2F, driven ? 0.7F : 1.2F);
        }
        drivenFor = driven ? DRIVEN : 0;
    }

    /** Client: how deep its razors are, 1 driven in, 0 as usual, and less while they swing out in its whirl. */
    public float razorDepth(float partialTicks) {
        return Mth.lerp(partialTicks, lastRazorDepth, razorDepth);
    }

    private void moveRazors() {
        boolean swings = shownAttack() == RAZOR_SPIN && RAZOR_SPIN.isActive(attackTicks());
        lastRazorDepth = razorDepth;
        razorDepth = Mth.lerp(0.5F, razorDepth, hasRazorsDriven() ? 1 : swings ? -0.7F : 0);
    }

    /** Whether it lies on its back after it has thrown itself onto its razors. */
    private boolean isBellyUp() {
        return currentAttack() == QUAKE && attackTicks() >= QUAKE.windUp() && attackTicks() < QUAKE.windUp() + BELLY_UP;
    }

    @Override
    protected float damageTaken(DamageSource source, float amount) {
        return super.damageTaken(source, isBellyUp() ? amount * SOFT_BELLY : amount);
    }

    // Choosing

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        // With its razors deep in it only runs, and neither whirls nor throws itself down again.
        boolean isSpecial = (wantsSpecial || isRare() && lastAttack() == null) && !isHelper() && !hasRazorsDriven();
        if (!isHelper() && hasLineOfSight(target)) {
            Attack special = choose()
                    .add(isSpecial && isRare() && distance < QUAKE_RANGE, RAZOR_SPIN, 3)
                    .add(isSpecial && distance < QUAKE_RANGE && onGround(), QUAKE, 3)
                    .pick();
            if (special != null) {
                return special;
            }
            Vec3 to = target.position().subtract(position());
            Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot);
            boolean isInFront = to.dot(ahead) > 0.3 * distance;
            // It throws itself down on whoever stands beside it, and also turns its side to those who won't leave its tusks.
            if (distance < BESIDE && (!isInFront || isCrowded() && lastAttack() == SWEEP)) {
                return to.dot(ahead.yRot(Mth.HALF_PI)) > 0 ? WALLOW_LEFT : WALLOW_RIGHT;
            }
            if (isInFront && distance < CLOSE) {
                return SWEEP;
            }
        }
        // Finding out whether there is a way to the target takes the game some work, so it isn't done every tick.
        if (tickCount % 10 == 0 && canCharge(target) && canReach(target)) {
            if (isSpecial || hasRazorsDriven()) {
                runsLeft = RUNS - 1;
                return RAMPAGE;
            }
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

    /** Cuts off the way of whoever runs, also with its tusks. In a charge it still never leaves its line. */
    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == CHARGE ? AIM_LOCK + distance / SPEED : attack == RAMPAGE || attack == SWEEP || isWallow(attack) ? AIM_LOCK : 0;
    }

    /** Not where a tree or wall is in the way, or everyone who runs about in a wood would have it stuck all the time. */
    @Override
    protected Vec3 aimedPlace(Attack attack, LivingEntity target) {
        Vec3 place = super.aimedPlace(attack, target);
        Vec3 way = place.subtract(position()).multiply(1, 0, 1);
        return isCharge(attack) && findWall(way.normalize(), way.length()) != null ? target.position() : place;
    }

    @Override
    protected int restAfter(Attack attack) {
        return isHelper() ? HELPER_REST : hasRazorsDriven() ? DRIVEN_REST : REST;
    }

    private static boolean isWallow(Attack attack) {
        return attack == WALLOW_LEFT || attack == WALLOW_RIGHT;
    }

    private static boolean isCharge(Attack attack) {
        return attack == CHARGE || attack == RAMPAGE;
    }

    private static double speedOf(@Nullable Attack attack) {
        return attack == RAMPAGE ? RAMPAGE_SPEED : SPEED;
    }

    /** A shield still stops its charge, but only one. */
    @Override
    public float getSecondsToDisableBlocking() {
        Attack attack = currentAttack();
        return attack != null && isCharge(attack) ? SHIELD_DOWN : super.getSecondsToDisableBlocking();
    }

    /** Helping from a book, it hits twice as hard as other beasts, but only every 4 seconds. */
    @Override
    protected float damageOf(Attack attack) {
        return isHelper() ? super.damageOf(attack) * 2 : super.damageOf(attack);
    }

    /** It throws itself down with its side to the target. */
    @Override
    protected float facing(Attack attack) {
        return attack == WALLOW_LEFT ? 90 : attack == WALLOW_RIGHT ? -90 : 0;
    }

    // Attacking

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (tick == 0) {
            wantsSpecial = getRandom().nextBoolean();
        }
        if (isCharge(attack)) {
            tickCharge(level, attack, tick);
            return;
        }
        if (tick == 0) {
            playSound(GRUNT, 0.8F, getVoicePitch());
        }
        if (attack == QUAKE) {
            if (tick == QUAKE.windUp()) {
                playSound(QUAKES, 1.2F, 1);
                kickUpDust(level, 30);
                driveRazors(isRare());
            }
            ring.tick(level, tick);
        } else if (attack == RAZOR_SPIN) {
            tickTop(level, tick);
        } else if (isWallow(attack)) {
            if (tick == attack.windUp() + 1) {
                // Now it lies on the ground.
                playSound(THUD, 1, 1);
                kickUpDust(level, 20);
            }
            if (attack.isActive(tick)) {
                strikeInFront(attack, 150);
            }
        } else if (attack.isActive(tick)) {
            if (attack == SWEEP && !isHelper() && !isEdgeAhead(speedOf(currentAttack()), 0, DEEPEST_DROP)) {
                dash(LUNGE);
            }
            strikeInFront(attack, 100);
        }
    }

    private void tickTop(ServerLevel level, int tick) {
        int since = tick - RAZOR_SPIN.windUp();
        if (tick == 0 || since >= 0 && RAZOR_SPIN.isActive(tick) && since % 8 == 0) {
            playSound(RAZORS, 1.2F, 0.9F + 0.03F * (since % 16));
        }
        if (!RAZOR_SPIN.isActive(tick)) {
            if (since > 0) {
                stopRunning();
            }
            return;
        }
        LivingEntity target = getTarget();
        if (target != null) {
            turnAim(target.position(), TOP_TURNS);
        }
        if (since == RAZOR_SPIN.active() / 2) {
            nextStrike();
        }
        strikeAround(position(), TOP_RADIUS, RAZOR_SPIN);
        if (tick % 2 == 0) {
            kickUpDust(level, 6);
        }
        Wall wall = findWall(aim(), TOP_SPEED);
        if (wall != null) {
            stopRunning();
            if (openByChance(STUCK)) {
                playSound(CRASH, 1, 1.2F);
            } else {
                endEarly();
            }
        } else if (isEdgeAhead(TOP_SPEED, 0, DEEPEST_DROP)) {
            stopRunning();
            endEarly();
        } else {
            dash(TOP_SPEED);
        }
    }

    private void tickCharge(ServerLevel level, Attack attack, int tick) {
        if (attack == RAMPAGE && tick < RAMPAGE.windUp()) {
            // One scrape, see the animation.
            if (tick == 5) {
                playSound(SCRAPE, 1, getVoicePitch());
                playSound(ANGRY, 1, getVoicePitch() * 0.85F);
                kickUpDust(level, 10);
            }
        } else if (tick < CHARGE.windUp() && attack == CHARGE) {
            // The hoof touches the ground in the middle of each of the three scrapes, see the animation.
            if (tick % 8 == 4 && tick <= LAST_SCRAPE) {
                playSound(SCRAPE, 1, getVoicePitch());
                kickUpDust(level, 10);
            }
            if (tick == LAST_SCRAPE) {
                playSound(ANGRY, 1, getVoicePitch());
            }
        } else if (attack.isActive(tick)) {
            if (tick == attack.windUp()) {
                chargeStart = position();
                chargeHit = false;
            }
            if (attack == RAMPAGE && getTarget() != null) {
                turnAim(getTarget().position(), RAMPAGE_TURNS);
            }
            boolean goesOn = run(level, attack, tick);
            if (!isOpen() && (!goesOn || tick == attack.windUp() + attack.active() - 1)) {
                finishCharge(attack);
            }
        } else if (isEdgeAhead(speedOf(currentAttack()), 0, DEEPEST_DROP)) {
            // It skids to a halt, on ice for several blocks.
            stopRunning();
        }
    }

    /** One tick of the charge. Returns false if something has ended it. */
    private boolean run(ServerLevel level, Attack attack, int tick) {
        AABB lane = getBoundingBox().move(aim().scale(SNOUT)).inflate(0.15, 0, 0.15);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, lane)) {
            chargeHit |= strike(victim, attack);
        }
        if (chargeHit && isHelper()) {
            // A helper has done its work and shouldn't run away from its owner.
            return false;
        }
        double speed = isInWater() ? speedOf(attack) / 2 : speedOf(attack);
        Wall wall = findWall(aim(), SNOUT + speed);
        if (wall != null) {
            move(MoverType.SELF, aim().scale(Math.max(0, wall.distance - SNOUT)));
            crash(level, wall.pos);
            return false;
        }
        // The collision is the one of the last tick. Full blocks were found above, so this is a fence, a door or a trunk
        // at its shoulder.
        boolean isHeldUp = tick > attack.windUp() && horizontalCollision && !slipPast();
        if (isHeldUp || isEdgeAhead(speedOf(currentAttack()), 0, DEEPEST_DROP)) {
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

    /** Ends the run. When it is weak and has missed, it turns round for one more. A rampage goes on until it has hit. */
    private void finishCharge(Attack attack) {
        LivingEntity target = getTarget();
        if (attack == RAMPAGE) {
            if (!chargeHit && runsLeft > 0 && target != null && canCharge(target)) {
                runsLeft--;
                stopRunning();
                startAttack(RAMPAGE);
            } else {
                endEarly();
            }
        } else if (isWeak() && !isHelper() && !chargeHit && !secondCharge && target != null && canCharge(target)) {
            secondCharge = true;
            startAttack(CHARGE);
        } else {
            endEarly();
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (isCharge(attack)) {
            toss(victim, aim(), THROW);
        } else if (attack == RAZOR_SPIN) {
            toss(victim, victim.position().subtract(position()), 0.6);
        } else if (isWallow(attack)) {
            toss(victim, aim(), 0.4);
        }
    }

    /** Runs into a block, and is stuck in it if the run-up was long enough. */
    private void crash(ServerLevel level, BlockPos wall) {
        setDeltaMovement(Vec3.ZERO);
        boolean hasForce = position().subtract(chargeStart).horizontalDistance() >= RUN_UP;
        // A helper is never stuck: that would only punish its owner.
        if (hasForce && !isHelper() && open(STUCK)) {
            playSound(CRASH, 1, 1);
            driveRazors(false);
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
        if (level().isClientSide()) {
            ring.show();
            moveRazors();
        } else if (drivenFor > 0) {
            if (--drivenFor == 0) {
                driveRazors(false);
            } else if (drivenFor % 8 == 0 && level() instanceof ServerLevel level) {
                // It snorts.
                Vec3 snout = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(getBbWidth() / 2 + SNOUT + 0.2));
                level.sendParticles(ParticleTypes.WHITE_SMOKE, snout.x, getY(0.35), snout.z, 3, 0.1, 0.05, 0.1, 0.01);
            }
        }
    }
}
