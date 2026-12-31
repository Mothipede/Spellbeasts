package dev.spellbeasts.beast.riptail;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.power.Wet;
import dev.spellbeasts.util.Abyss;
import dev.spellbeasts.util.WarningParticles;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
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
 * A river wolf: an otter as heavy as a hound, with a tail like a saw. It skips a {@link RiptailStone stone} at you, bites, and
 * bores through the water at you like a drill. Water carries that roll, but dry land doesn't: a roll that ends there without
 * having hit anyone leaves it stranded. Whoever takes its stone has it at their heels, blind with rage, wherever they run.
 */
public final class Riptail extends BeastEntity {
    static final Attack SKIP = new Attack("skip", 18, 40, 0, 24, 12);
    static final Attack SPIN = new Attack("spin", 16, 20, 24, 11, 15);
    /** The tail and, from level III on, the wave that it starts. The reach is that of the wave. */
    static final Attack SLAP = new Attack("slap", 12, 24, 6, 12, 9);
    /** Two bites, one after the other. */
    static final Attack BITE = new Attack("bite", 12, 10, 12, 2.4F, 8);
    /** Three rolls without a pause. */
    static final Attack FRENZY = new Attack("frenzy", 18, 55, 24, 9, 12);
    /** The tail comes down twice, and each time a wave runs out in a ring. */
    static final Attack MAELSTROM = new Attack("maelstrom", 20, 36, 16, 9, 11);

    /** Rare: races round and round its target, and the water between draws everyone to the middle. Its damage is that of each turn. */
    static final Attack WHIRLPOOL = new Attack("whirlpool", 20, 64, 16, 7, 6);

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
    /** It runs after whoever has its stone for so long at most. Then it has the stone back, wherever that is. */
    private static final int RAGES = 200;
    /** From how near it snatches the stone from whoever has it. */
    private static final double SNATCHES = 1.6;

    // The other attacks. Speeds are blocks a tick, angles degrees.

    private static final double SPIN_SPEED = 0.7;
    /** It looks no further ahead than so many ticks after its wind-up, because hardly anyone runs straight on for longer. */
    private static final int LOOKS_AHEAD = 8;
    /** How far it turns after its target while it spins. A sidestep is still faster. */
    private static final float SPIN_TURNS = 3;
    /** Its aim is fixed this many ticks before it rolls. Longer than {@link #AIM_LOCK}, because the roll still turns after its target. */
    private static final int SPIN_LOCK = 8;
    /** How long it lies on dry land after a roll that has hit nobody. */
    static final int STRANDED = 60;
    /** A roll that ends in the air may still come down on land for so many ticks. */
    private static final int COMES_DOWN = 10;
    /** The highest bank that it leaps onto. */
    private static final double SPIN_CLIMBS = 2;
    private static final int SHIELDED = 30;
    private static final double TAIL_RANGE = 2.8;
    private static final int TAIL_TICKS = 3;
    private static final int WAVE_LEVEL = 3;
    private static final double WAVE_SPEED = 0.55;
    private static final double WAVE_RANGE = 9;
    /** To each side of its middle. */
    private static final double WAVE_WIDTH = 3.5;
    private static final int SOAKED = 80;
    /** From the start of one bite to that of the other, and how long each can hurt. */
    private static final int SECOND_BITE = 7;
    private static final int BITE_TICKS = 3;
    private static final double BITE_STEP = 0.3;
    /** How far from its body a roll still hits. In a frenzy the irons in its back whirl along. */
    private static final double SPIN_WIDTH = 0.3;
    private static final double FRENZY_WIDTH = 0.7;
    private static final double FRENZY_SPEED = 0.6;
    private static final int FRENZY_ROLL = 13;
    /** From one roll to the next. In between it turns round. */
    private static final int FRENZY_EVERY = 21;
    private static final int SECOND_RING = 14;
    private static final double RING_SPEED = 0.42;

    private static final int POOL_INTERVAL = 240;
    /** How far from the middle it runs, and how far one is drawn in. */
    private static final double POOL_RIM = 3.6;
    private static final double POOL_DRAWS_FROM = 6;
    /** One who sprints gets out, one who walks hardly. */
    private static final double POOL_DRAWS = 0.075;
    /** So near to the middle it hurts, once in so many ticks. */
    private static final double POOL_MIDDLE = 1.4;
    private static final int POOL_HURTS = 16;
    private static final int POOL_ROUND = 16;
    private static final double RACES = 1.3;

    // Moving

    private static final double SWIM_SPEED = 0.35;
    /** Of its walking speed, for running after its prey or its stone: a little slower than one sprints. */
    private static final double EAGER = 1.12;
    private static final int LOOKS_FOR_WATER = 30;
    private static final int REST = 22;
    private static final int RAGING_REST = 8;
    /** After every other attack or so it comes straight for its target, for so long at most. */
    private static final int HUNTS = 50;
    /** After the others it first goes back to the water, if there is any, for so long at most. */
    private static final int RETURNS = 60;

    private static final EntityDataAccessor<Boolean> DATA_HAS_STONE = SynchedEntityData.defineId(Riptail.class, EntityDataSerializers.BOOLEAN);

    // Server only, all of it.
    private @Nullable RiptailStone stone;
    private int stoneLostFor;
    /** Whoever has its stone, and how long it will still rage. */
    private @Nullable Player thief;
    private int rageTicks;
    private int huntTicks;
    private int returnTicks;
    /** Whether its current attack has hit anyone, or a shield. */
    private boolean hasHit;
    /** The height at which the spin began. */
    private double spinFrom;
    /** Where the wave began, or the middle of the whirlpool. */
    private Vec3 waveFrom = Vec3.ZERO;
    /** The place in the water that it swims to, or null if it has none. */
    private @Nullable Vec3 swimsTo;
    private int nextLook;

    public Riptail(EntityType<? extends Riptail> type, Level level) {
        super(type, level);
        setPathfindingMalus(PathType.WATER, 0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_HAS_STONE, true);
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

    // Choosing

    /**
     * Whoever comes to the water's edge is slapped away or bitten, those farther off get its stone. A rare one spins the water
     * round someone until it drags them down.
     */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        boolean sees = getSensing().hasLineOfSight(target);
        if (thief != null) {
            return sees && distance < SPIN.reach() ? begin(SPIN) : null;
        }
        boolean isNear = distance < TAIL_RANGE;
        boolean returns = returnTicks > 0 && swimsTo != null && !isInWater();
        // Otherwise it has other things in mind than to keep its distance.
        boolean isFree = sees && !isFetching() && huntTicks <= 0 && !returns;
        boolean canDoMore = isFree && !isHelper();
        boolean makesWave = canDoMore && !isNear && beastLevel() >= WAVE_LEVEL && distance < WAVE_RANGE;
        Attack next = choose()
                .add(isNear || makesWave, SLAP, isCrowded() ? 6 : 3)
                .add(isNear && !isHelper(), BITE, 3)
                .add(isFree && hasStone() && distance < SKIP.reach(), SKIP, isNear ? 1 : 4)
                .add(canDoMore && distance < SPIN.reach(), SPIN, 3)
                .add(canDoMore && lastAttack() != FRENZY && distance < FRENZY.reach(), FRENZY, isNear ? 1 : 2)
                .add(canDoMore && lastAttack() != MAELSTROM && distance < MAELSTROM.reach(), MAELSTROM, isCrowded() ? 5 : 2)
                .add(canDoMore && isRare() && distance < WHIRLPOOL.reach() && hasRested(WHIRLPOOL, POOL_INTERVAL), WHIRLPOOL, 6)
                .pick();
        return next == null ? null : begin(next);
    }

    private Attack begin(Attack attack) {
        huntTicks = !isHelper() && getRandom().nextBoolean() ? HUNTS : 0;
        returnTicks = isHelper() || huntTicks > 0 ? 0 : RETURNS;
        return attack;
    }

    @Override
    protected int restAfter(Attack attack) {
        return isHelper() ? super.restAfter(attack) : thief != null ? RAGING_REST : REST;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (tick == 0) {
            hasHit = false;
        }
        if (attack == SKIP) {
            tickSkip(level, tick);
        } else if (attack == SPIN) {
            tickSpin(level, tick);
        } else if (attack == BITE) {
            tickBite(tick);
        } else if (attack == FRENZY) {
            tickFrenzy(level, tick);
        } else if (attack == MAELSTROM) {
            tickMaelstrom(level, tick);
        } else if (attack == WHIRLPOOL) {
            tickWhirlpool(level, tick);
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
        if (target != null && tick < attack.windUp() - (attack == SPIN ? SPIN_LOCK : AIM_LOCK)) {
            double wait = attack.windUp() - tick + Math.min(LOOKS_AHEAD, distanceTo(target) / speed);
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
            stone = RiptailStone.fling(level, this, aim(), way, isWeak() || isRare());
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

    /** Somebody was faster. Now it is after them alone. @return false if it is a helper, whose stone nobody can take */
    boolean stoneTaken(Player player) {
        if (isHelper()) {
            return false;
        }
        thief = player;
        rageTicks = RAGES;
        stopAttack();
        setTarget(player);
        playSound(RiptailModule.SNARL, 2, 1);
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
        stoneLostFor = 0;
        entityData.set(DATA_HAS_STONE, true);
    }

    private void tickStone() {
        if (hasStone()) {
            return;
        }
        if (stone == null || stone.isRemoved()) {
            thief = null;
            if (++stoneLostFor >= LOST_STONE_RETURNS) {
                takeStoneBack();
            }
        } else if (thief != null) {
            boolean snatches = !isOpen() && currentAttack() == null && distanceTo(thief) < SNATCHES;
            if (--rageTicks <= 0 || snatches) {
                takeStoneBack();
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
            playSound(RiptailModule.SPIN, 1.5F, 0.8F);
        }
        if (tick < SPIN.windUp()) {
            showRing(level, tick, SPIN);
        } else if (SPIN.isActive(tick)) {
            if (getTarget() != null) {
                turnAim(getTarget().position(), SPIN_TURNS);
            }
            roll(level, SPIN, SPIN_SPEED, tick == SPIN.windUp());
        } else {
            strandIfMissed(tick, SPIN);
        }
    }

    /** Three rolls, each at where its target is by then. The Riptide of the trident in its back carries them. */
    private void tickFrenzy(ServerLevel level, int tick) {
        aimAhead(tick, FRENZY, FRENZY_SPEED);
        if (tick == 0) {
            playSound(RiptailModule.SNARL, 2, 0.8F);
        }
        if (tick < FRENZY.windUp()) {
            showRing(level, tick, FRENZY);
        } else if (FRENZY.isActive(tick)) {
            int ticks = (tick - FRENZY.windUp()) % FRENZY_EVERY;
            if (ticks == 0) {
                nextStrike();
                playSound(RiptailModule.SPIN, 1.5F, 1);
                // The trident in its shoulders, which it has just driven in again.
                playSound(SoundEvents.TRIDENT_RIPTIDE_1.value(), 1.2F, 1);
            }
            if (ticks < FRENZY_ROLL) {
                roll(level, FRENZY, FRENZY_SPEED, ticks == 0);
            } else {
                setDeltaMovement(getDeltaMovement().multiply(0.6, 1, 0.6));
                if (getTarget() != null && ticks < FRENZY_EVERY - 3) {
                    turnAim(getTarget().position(), 40);
                }
            }
        } else {
            strandIfMissed(tick, FRENZY);
        }
    }

    /** The ring it swims before it rolls, which one can also see from the bank. */
    private void showRing(ServerLevel level, int tick, Attack attack) {
        double angle = tick * Mth.TWO_PI / attack.windUp();
        level.sendParticles(ParticleTypes.SPLASH, getX() + 1.2 * Math.cos(angle), getY(0.6), getZ() + 1.2 * Math.sin(angle),
                6, 0.15, 0.1, 0.15, 0.1);
    }

    /** One tick of boring through whatever is in its way. */
    private void roll(ServerLevel level, Attack attack, double speed, boolean isFirst) {
        if (isFirst) {
            spinFrom = getY();
        }
        dash(speed);
        if (horizontalCollision && getY() - spinFrom < SPIN_CLIMBS) {
            // Up the bank, but not up a cliff.
            setDeltaMovement(getDeltaMovement().with(Direction.Axis.Y, 0.42));
        }
        level.sendParticles(ParticleTypes.SPLASH, getX(), getY(0.5), getZ(), 8, 0.3, 0.3, 0.3, 0.2);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(attack == FRENZY ? FRENZY_WIDTH : SPIN_WIDTH))) {
            strike(victim, attack);
        }
    }

    /** The trick: a roll that has hit nobody and comes down on dry land leaves it lying there. */
    private void strandIfMissed(int tick, Attack attack) {
        boolean isOver = tick < attack.windUp() + attack.active() + COMES_DOWN;
        if (isOver && !hasHit && !isHelper() && onGround() && !isInWater()) {
            open(STRANDED);
        }
    }

    private void tickBite(int tick) {
        aimAhead(tick, BITE, BITE_STEP);
        int ticks = tick - BITE.windUp();
        if (ticks == 0 || ticks == SECOND_BITE) {
            nextStrike();
            playSound(RiptailModule.BITE, 1.2F, ticks == 0 ? 1 : 1.15F);
        }
        if (ticks >= 0 && BITE.isActive(tick)) {
            if (ticks % SECOND_BITE < BITE_TICKS) {
                dash(BITE_STEP);
                strikeInFront(BITE, 80);
            } else if (getTarget() != null) {
                turnAim(getTarget().position(), 12);
            }
        }
    }

    @Override
    protected void blockedByItem(LivingEntity defender, DamageSource source, float damage, boolean fullyBlocked) {
        super.blockedByItem(defender, source, damage, fullyBlocked);
        hasHit = true;
        if (currentAttack() == SPIN || currentAttack() == FRENZY) {
            setDeltaMovement(aim().scale(-0.4).add(0, 0.2, 0));
            openByChance(SHIELDED);
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        hasHit = true;
        Wet.soak(victim, SOAKED);
        if (attack == SLAP) {
            // Away from the otter, and never down.
            toss(victim, aim(), 0.8);
        } else if (attack == SPIN && victim == thief) {
            takeStoneBack();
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
                foam(level, at);
            }
        }
        AABB near = AABB.ofSize(waveFrom.add(aim().scale(way)), 2 * WAVE_WIDTH + 1, 5, 2 * WAVE_WIDTH + 1);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, near)) {
            Vec3 to = victim.position().subtract(waveFrom);
            boolean isInIt = Math.abs(to.dot(aim()) - way) < 0.8 && Math.abs(to.dot(across)) < WAVE_WIDTH + 0.3;
            if (isInIt && isSweptByWaves(victim)) {
                strike(victim, SLAP);
            }
        }
    }

    /** A bit of a wave: a white crest that is gone at once, so that one sees where it is by now, and spray. */
    private static void foam(ServerLevel level, Vec3 at) {
        WarningParticles.send(level, ParticleTypes.BUBBLE_POP, at.x, at.y + 0.25, at.z, 5, 0.25, 0.12, 0.25, 0);
        level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.2, at.z, 3, 0.3, 0.15, 0.3, 0.15);
    }

    /** Whoever is in the air or has their head under water is safe. */
    private static boolean isSweptByWaves(LivingEntity victim) {
        boolean isAtSurface = victim.isInWater() && !victim.isUnderWater();
        return victim.onGround() && !victim.isInWater() || isAtSurface || victim.isPassenger();
    }

    /** Two rings of water, one after the other, each to be jumped like the wave. */
    private void tickMaelstrom(ServerLevel level, int tick) {
        int ticks = tick - MAELSTROM.windUp();
        if (tick == 0) {
            playSound(RiptailModule.SNARL, 2, 0.9F);
        }
        if (ticks == 0 || ticks == SECOND_RING) {
            // The second ring hits everyone once more.
            nextStrike();
            waveFrom = position();
            playSound(RiptailModule.SLAP, 1.8F, 0.8F);
        }
        if (ticks >= 0 && MAELSTROM.isActive(tick)) {
            for (int start = 0; start <= Math.min(ticks, SECOND_RING); start += SECOND_RING) {
                double radius = 1 + RING_SPEED * (ticks - start);
                if (radius <= MAELSTROM.reach()) {
                    rollRing(level, radius);
                }
            }
        }
    }

    /** It comes running to the rim during the wind-up, where rings of foam already show the place. */
    private void tickWhirlpool(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        int since = tick - WHIRLPOOL.windUp();
        if (tick == 0) {
            waveFrom = target == null ? position() : target.position();
            playSound(RiptailModule.SNARL, 2, 1.1F);
        } else if (since < -AIM_LOCK && target != null) {
            waveFrom = target.position();
        }
        if (since >= WHIRLPOOL.active()) {
            setDeltaMovement(getDeltaMovement().multiply(0.6, 1, 0.6));
            return;
        }
        Vec3 out = position().subtract(waveFrom).multiply(1, 0, 1).normalize();
        Vec3 next = waveFrom.add(out.yRot(Mth.TWO_PI / POOL_ROUND).scale(POOL_RIM)).subtract(position()).multiply(1, 0, 1);
        Vec3 step = next.normalize().scale(Math.min(RACES, next.length()));
        setDeltaMovement(step.x, horizontalCollision ? 0.35 : getDeltaMovement().y, step.z);
        turnAim(position().add(step), 60);
        // Three arms of foam that wind inwards.
        for (int arm = 0; arm < 3; arm++) {
            double way = (tick * 0.35 + arm * POOL_RIM / 3) % POOL_RIM;
            Vec3 at = RiptailStone.surfaceNear(level, waveFrom.add(out.yRot(arm * Mth.TWO_PI / 3 - (float) way).scale(POOL_RIM - way)));
            if (at != null) {
                foam(level, at);
            }
        }
        if (since < 0) {
            return;
        }
        if (since % POOL_HURTS == 0) {
            nextStrike();
            playSound(RiptailModule.SPIN, 1.2F, 0.8F + since * 0.005F);
        }
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(waveFrom, 2 * POOL_DRAWS_FROM, 4, 2 * POOL_DRAWS_FROM), this::mayStrike)) {
            double distance = victim.position().subtract(waveFrom).horizontalDistance();
            if (distance < POOL_DRAWS_FROM && !Abyss.isOnTheWay(level, victim.position(), waveFrom.subtract(victim.position()), distance)) {
                Targets.draw(victim, waveFrom, POOL_DRAWS);
            }
            if (distance < POOL_MIDDLE) {
                strike(victim, WHIRLPOOL);
            }
        }
    }

    private void rollRing(ServerLevel level, double radius) {
        int points = 6 + (int) (radius * 5);
        for (int i = 0; i < points; i++) {
            Vec3 way = Vec3.directionFromRotation(0, 360F * i / points).scale(radius);
            Vec3 at = RiptailStone.surfaceNear(level, waveFrom.add(way));
            if (at != null) {
                foam(level, at);
            }
        }
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(waveFrom, 2 * radius + 2, 5, 2 * radius + 2))) {
            if (Math.abs(victim.position().subtract(waveFrom).horizontalDistance() - radius) < 0.6 && isSweptByWaves(victim)) {
                strike(victim, MAELSTROM);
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
        } else if (huntTicks > 0) {
            huntTicks--;
            hurryTo(target.position());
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
        returnTicks--;
        boolean isThere = swimsTo != null && position().subtract(swimsTo).horizontalDistance() < 1;
        if (--nextLook <= 0 && (swimsTo == null || isThere) || horizontalCollision && isInWater()) {
            swimsTo = waterAround(target);
            nextLook = LOOKS_FOR_WATER;
        }
        if (swimsTo != null && !isThere) {
            hurryTo(swimsTo);
        } else if (swimsTo == null && distance > 4) {
            super.moveInFight(target, distance);
        }
    }

    /** A place on the water 4 to 8 blocks from the target, or null if there is none. */
    private @Nullable Vec3 waterAround(LivingEntity target) {
        for (int i = 0; i < 12; i++) {
            Vec3 way = Vec3.directionFromRotation(0, getRandom().nextFloat() * 360).scale(4 + 4 * getRandom().nextDouble());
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
        }
    }
}
