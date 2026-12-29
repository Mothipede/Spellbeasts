package dev.spellbeasts.beast.riptail;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.power.Wet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * An otter that circles offshore and skips its favourite {@link RiptailStone stone} at you. Where the stone comes to rest a
 * race begins: whoever takes it first has the otter at their heels, up the beach and as far as they like, until it begs.
 */
public final class Riptail extends BeastEntity {
    static final Attack SKIP = new Attack("skip", 18, 40, 0, 24, 5);
    static final Attack SPIN = new Attack("spin", 16, 20, 24, 10, 6.5F);
    /** The tail and, from level III on, the wave that it starts. The reach is that of the wave. */
    static final Attack SLAP = new Attack("slap", 12, 24, 6, 12, 4);

    // The stone

    /** When it taps in the animation. */
    private static final List<Integer> TAPS = List.of(5, 10, 15);
    /** The stone flies this much further than its target stands. Too far, and nobody would run after it. */
    private static final double BEYOND = 6;
    /** It leaves the stone lying at least this long, so that there is a race to win. */
    static final int FETCHES_AFTER = 50;
    /** If it can't get at the stone, or the stone is lost, it has it back after this long. */
    private static final int STONE_RETURNS = 200;
    private static final int LOST_STONE_RETURNS = 60;
    /** It runs after whoever has its stone for so long at most. Then it begs from where it is. */
    private static final int FOLLOWS = 160;
    static final int BEGS = 100;

    // The other attacks. Speeds are blocks a tick, angles degrees.

    private static final double SPIN_SPEED = 0.5;
    /** How far it turns after its target while it spins. A sidestep is still faster. */
    private static final float SPIN_TURNS = 2;
    /** The highest bank that it leaps onto. */
    private static final double SPIN_CLIMBS = 2;
    private static final int SHIELDED = 40;
    private static final double TAIL_RANGE = 2.8;
    private static final int TAIL_TICKS = 3;
    private static final int WAVE_LEVEL = 3;
    private static final double WAVE_SPEED = 0.55;
    private static final double WAVE_RANGE = 9;
    /** To each side of its middle. */
    private static final double WAVE_WIDTH = 3.5;
    private static final int SOAKED = 80;

    // Moving

    private static final double SWIM_SPEED = 0.35;
    /** Of its walking speed, for running after its stone: 5 blocks a second. */
    private static final double EAGER = 1.45;
    private static final int LOOKS_FOR_WATER = 30;
    private static final int FALLS_ASLEEP_AFTER = 100;

    private static final EntityDataAccessor<Boolean> DATA_HAS_STONE = SynchedEntityData.defineId(Riptail.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ASLEEP = SynchedEntityData.defineId(Riptail.class, EntityDataSerializers.BOOLEAN);

    // Server only, all of it.
    private @Nullable RiptailStone stone;
    private int stoneLostFor;
    /** Whoever has its stone, and how long it will still run after them. */
    private @Nullable Player thief;
    private int followTicks;
    private boolean isBegging;
    private @Nullable Attack lastAttack;
    /** The height at which the spin began. */
    private double spinFrom;
    /** Where the wave began. */
    private Vec3 waveFrom = Vec3.ZERO;
    /** The place in the water that it swims to, or null if it has none. */
    private @Nullable Vec3 swimsTo;
    private int nextLook;
    private int calmTicks;

    public Riptail(EntityType<? extends Riptail> type, Level level) {
        super(type, level);
        setPathfindingMalus(PathType.WATER, 0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_HAS_STONE, true);
        builder.define(DATA_ASLEEP, false);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // The usual stroll would take it out of the water. This one is for land; in the water it just floats.
        goalSelector.removeAllGoals(goal -> goal instanceof WaterAvoidingRandomStrollGoal);
        goalSelector.addGoal(6, new RandomStrollGoal(this, 1) {
            @Override
            public boolean canUse() {
                return !isInWater() && super.canUse();
            }
        });
    }

    /** Whether the stone is under its arm. Works on both sides. */
    public boolean hasStone() {
        return entityData.get(DATA_HAS_STONE);
    }

    /** Whether it floats on its back with its eyes shut. Works on both sides. */
    public boolean isAsleep() {
        return entityData.get(DATA_ASLEEP);
    }

    // Choosing

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (thief != null) {
            return null;
        }
        boolean isClose = distance < TAIL_RANGE;
        if (isFetching()) {
            return isClose ? SLAP : null;
        }
        List<Attack> usable = new ArrayList<>();
        if (hasStone() && distance < SKIP.reach() && getSensing().hasLineOfSight(target)) {
            usable.add(SKIP);
        }
        if (!isHelper() && distance < SPIN.reach() && (isInWater() || target.isInWater())) {
            usable.add(SPIN);
        }
        if (isClose || beastLevel() >= WAVE_LEVEL && !isHelper() && distance < WAVE_RANGE) {
            usable.add(SLAP);
        }
        if (usable.size() > 1) {
            // Never the same twice in a row while there is something else to do.
            usable.remove(lastAttack);
        }
        if (usable.isEmpty()) {
            return null;
        }
        lastAttack = usable.get(getRandom().nextInt(usable.size()));
        return lastAttack;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == SKIP) {
            tickSkip(level, tick);
        } else if (attack == SPIN) {
            tickSpin(level, tick);
        } else {
            tickSlap(level, tick);
        }
    }

    /** It aims by itself, at the place where its target will be. */
    @Override
    protected float turnSpeed() {
        return 0;
    }

    /** Turns to where the target will be in so many ticks if it goes on like this. */
    private void aimAhead(int tick, Attack attack, double speed) {
        LivingEntity target = getTarget();
        if (target != null && tick < attack.windUp() - AIM_LOCK) {
            double wait = attack.windUp() - tick + distanceTo(target) / speed;
            turnAim(target.position().add(target.getKnownMovement().multiply(1, 0, 1).scale(wait)), 30);
        }
    }

    // The stone

    private void tickSkip(ServerLevel level, int tick) {
        aimAhead(tick, SKIP, RiptailStone.SPEED);
        if (TAPS.contains(tick)) {
            playSound(RiptailModule.TAP, 1.5F, 1 + TAPS.indexOf(tick) * 0.12F);
            level.sendParticles(ParticleTypes.SPLASH, getX(), getY(0.9), getZ(), 6, 0.2, 0.1, 0.2, 0.1);
        } else if (tick == SKIP.windUp() && hasStone()) {
            double way = getTarget() == null ? SKIP.reach() : Math.min(SKIP.reach(), distanceTo(getTarget()) + BEYOND);
            stone = RiptailStone.fling(level, this, aim(), way, isWeak());
            entityData.set(DATA_HAS_STONE, false);
        }
    }

    /** Hurts someone in the way of the stone. @return whether a shield has stopped it */
    boolean isStoppedBy(LivingEntity victim, RiptailStone stone) {
        return mayStrike(victim) && !strike(victim, SKIP, isHelper() ? strikeSource() : damageSources().mobProjectile(stone, this))
                && victim.isBlocking();
    }

    /** From here on it hits everyone once more. */
    void stoneTurnsBack() {
        nextStrike();
    }

    /** Somebody was faster. Now it wants nothing else. @return false if it is a helper, whose stone nobody can take */
    boolean stoneTaken(Player player) {
        if (isHelper()) {
            return false;
        }
        thief = player;
        followTicks = FOLLOWS;
        stopAttack();
        playSound(RiptailModule.BEG, 1.5F, 1);
        return true;
    }

    /** Whether it has waited long enough and goes for its stone. */
    private boolean isFetching() {
        return stone != null && stone.restingFor() >= FETCHES_AFTER;
    }

    private void takeStoneBack() {
        if (stone != null) {
            stone.discard();
            stone = null;
        }
        thief = null;
        isBegging = false;
        stoneLostFor = 0;
        entityData.set(DATA_HAS_STONE, true);
    }

    private void tickStone() {
        if (hasStone()) {
            return;
        }
        if (isBegging) {
            if (!isOpen()) {
                // It has begged long enough, and snatches it.
                takeStoneBack();
            }
        } else if (stone == null || stone.isRemoved()) {
            thief = null;
            if (++stoneLostFor >= LOST_STONE_RETURNS) {
                takeStoneBack();
            }
        } else if (thief != null) {
            // It can't be opened again right after the last time. Then it goes on looking up at them.
            if (--followTicks <= 0 || distanceTo(thief) < 2.5) {
                isBegging = open(BEGS);
            }
        } else if (stone.restingFor() >= STONE_RETURNS || isHelper() && stone.restingFor() > 0
                || isFetching() && distanceTo(stone) < 1.3) {
            takeStoneBack();
        }
    }

    // Its body

    private void tickSpin(ServerLevel level, int tick) {
        aimAhead(tick, SPIN, SPIN_SPEED);
        if (tick == 0) {
            spinFrom = getY();
            playSound(RiptailModule.SPIN, 1.5F, 0.8F);
        }
        if (tick < SPIN.windUp()) {
            // The ring it swims, which one can also see from the bank.
            double angle = tick * Mth.TWO_PI / SPIN.windUp();
            level.sendParticles(ParticleTypes.SPLASH, getX() + 1.2 * Math.cos(angle), getY(0.6), getZ() + 1.2 * Math.sin(angle),
                    6, 0.15, 0.1, 0.15, 0.1);
        } else if (SPIN.isActive(tick)) {
            if (getTarget() != null) {
                turnAim(getTarget().position(), SPIN_TURNS);
            }
            dash(SPIN_SPEED);
            if (horizontalCollision && getY() - spinFrom < SPIN_CLIMBS) {
                // Up the bank, but not up a cliff.
                setDeltaMovement(getDeltaMovement().with(Direction.Axis.Y, 0.42));
            }
            level.sendParticles(ParticleTypes.SPLASH, getX(), getY(0.5), getZ(), 8, 0.3, 0.3, 0.3, 0.2);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.3))) {
                strike(victim, SPIN);
            }
        }
    }

    @Override
    protected void blockedByItem(LivingEntity defender, DamageSource source, float damage, boolean fullyBlocked) {
        super.blockedByItem(defender, source, damage, fullyBlocked);
        if (currentAttack() == SPIN) {
            setDeltaMovement(aim().scale(-0.4).add(0, 0.2, 0));
            openByChance(SHIELDED);
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        Wet.soak(victim, SOAKED);
        if (attack == SLAP) {
            // Away from the otter, and never down.
            toss(victim, aim(), 0.8);
        }
    }

    private void tickSlap(ServerLevel level, int tick) {
        aimAhead(tick, SLAP, WAVE_SPEED);
        int ticks = tick - SLAP.windUp();
        if (ticks == 0) {
            waveFrom = position();
            playSound(RiptailModule.SLAP, 1.5F, 1);
            level.sendParticles(ParticleTypes.SPLASH, getX() + aim().x, getY(0.3), getZ() + aim().z, 40, 0.6, 0.1, 0.6, 0.3);
        }
        if (ticks >= 0 && ticks < TAIL_TICKS) {
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(TAIL_RANGE - 0.8, 2, TAIL_RANGE - 0.8))) {
                Vec3 to = victim.position().subtract(position()).multiply(1, 0, 1);
                if (to.lengthSqr() < 0.01 || to.normalize().dot(aim()) > 0) {
                    strike(victim, SLAP);
                }
            }
        } else if (ticks == TAIL_TICKS && (beastLevel() < WAVE_LEVEL || isHelper())) {
            endEarly();
        } else if (ticks >= TAIL_TICKS && SLAP.isActive(tick)) {
            rollWave(level, 1 + WAVE_SPEED * (ticks - TAIL_TICKS));
        }
    }

    /** One step of the wave. It runs along the ground and over the water, and whoever is in the air or has their head under is safe. */
    private void rollWave(ServerLevel level, double way) {
        Vec3 across = aim().yRot(Mth.HALF_PI);
        for (double side = -WAVE_WIDTH; side <= WAVE_WIDTH; side += 1) {
            Vec3 at = RiptailStone.surfaceNear(level, waveFrom.add(aim().scale(way)).add(across.scale(side)));
            if (at != null) {
                level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.2, at.z, 5, 0.3, 0.15, 0.3, 0.15);
            }
        }
        AABB near = AABB.ofSize(waveFrom.add(aim().scale(way)), 2 * WAVE_WIDTH + 1, 5, 2 * WAVE_WIDTH + 1);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, near)) {
            Vec3 to = victim.position().subtract(waveFrom);
            boolean isInIt = Math.abs(to.dot(aim()) - way) < 0.8 && Math.abs(to.dot(across)) < WAVE_WIDTH + 0.3;
            boolean isAtSurface = victim.isInWater() && !victim.isUnderWater();
            if (isInIt && (victim.onGround() && !victim.isInWater() || isAtSurface || victim.isPassenger())) {
                strike(victim, SLAP);
            }
        }
    }

    // Moving

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (thief != null) {
            hurryTo(thief.position());
        } else if (isFetching()) {
            hurryTo(stone.position());
        } else if (isHelper()) {
            super.moveInFight(target, distance);
        } else {
            stayOffshore(target, distance);
        }
    }

    private void hurryTo(Vec3 place) {
        if (isInWater()) {
            swim(place);
        } else if (tickCount % 5 == 0) {
            getNavigation().moveTo(place.x, place.y, place.z, EAGER);
        }
    }

    /** Swims from place to place round its target, never far off. Without water near it follows on foot. */
    private void stayOffshore(LivingEntity target, double distance) {
        boolean isThere = swimsTo != null && position().subtract(swimsTo).horizontalDistance() < 1;
        if (--nextLook <= 0 && (swimsTo == null || isThere) || horizontalCollision && isInWater()) {
            swimsTo = waterAround(target);
            nextLook = LOOKS_FOR_WATER;
        }
        if (swimsTo != null && !isThere) {
            hurryTo(swimsTo);
        } else if (swimsTo == null && distance > 7) {
            super.moveInFight(target, distance);
        }
    }

    /** A place on the water 5 to 10 blocks from the target, or null if there is none. */
    private @Nullable Vec3 waterAround(LivingEntity target) {
        for (int i = 0; i < 12; i++) {
            Vec3 way = Vec3.directionFromRotation(0, getRandom().nextFloat() * 360).scale(5 + 5 * getRandom().nextDouble());
            Vec3 at = RiptailStone.surfaceNear(level(), target.position().add(way));
            if (at != null && level().getFluidState(BlockPos.containing(at.subtract(0, 0.2, 0))).is(FluidTags.WATER)) {
                return at;
            }
        }
        return null;
    }

    /** One tick of swimming, straight there. At a bank it climbs out. */
    private void swim(Vec3 place) {
        Vec3 way = place.subtract(position()).multiply(1, 0, 1);
        if (way.length() < 0.3) {
            return;
        }
        Vec3 step = way.normalize().scale(SWIM_SPEED);
        float yaw = (float) Math.toDegrees(Mth.atan2(-way.x, way.z));
        setYRot(yaw);
        yBodyRot = yaw;
        setDeltaMovement(step.x, horizontalCollision ? 0.35 : getDeltaMovement().y, step.z);
    }

    /** The stone gets everywhere that isn't high above it. */
    @Override
    protected boolean canReach(LivingEntity target) {
        return distanceTo(target) < SKIP.reach() && Math.abs(target.getY() - getY()) < 3 && hasLineOfSight(target) || super.canReach(target);
    }

    // Every tick

    /** While it is open the game doesn't let it swim, and it would sink away from whoever has earned the hits. */
    private void stayAfloat() {
        if (isOpen() && isInWater()) {
            Vec3 speed = getDeltaMovement();
            setDeltaMovement(speed.x, Math.max(speed.y, isUnderWater() ? 0.08 : 0), speed.z);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel && isAlive()) {
            tickStone();
            stayAfloat();
            calmTicks = getTarget() == null && isInWater() ? calmTicks + 1 : 0;
            entityData.set(DATA_ASLEEP, calmTicks > FALLS_ASLEEP_AFTER);
        }
    }

    // Sounds

    @Override
    protected SoundEvent getAmbientSound() {
        // Asleep too: a new player is led to it by this voice.
        return RiptailModule.AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return RiptailModule.HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return RiptailModule.DEATH;
    }
}
