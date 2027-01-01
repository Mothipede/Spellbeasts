package dev.spellbeasts.beast.dartfrog;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.boss.Show;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.Abyss;
import dev.spellbeasts.util.WarningParticles;
import java.util.Comparator;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Hops round its target, and fights with its tongue and its hind legs: the tongue shoots out far, hauls in whoever it catches,
 * and then comes a kick that nobody wants to take. It also spits darts that no shield stops, leaps on whoever keeps away and
 * lashes whoever comes close, and it jumps from wall to wall round people before it comes down on them. The bones of a rare one stay
 * in the ground. Before its great spray the throat swells up like a balloon: any hit from the front bursts it, and
 * it lies there open.
 */
public class Dartfrog extends BeastEntity {
    /** Three single darts, each aimed anew. */
    static final Attack DARTS = new Attack("darts", 16, 21, 10, 18, 8);
    static final Attack LEAP = new Attack("leap", 14, 18, 12, 10, 11);
    /** Sweeps its tongue across, and springs away backwards. */
    static final Attack LASH = new Attack("lash", 12, 5, 19, 4, 9);
    /** The great spray: a row of low darts from one side to the other. */
    static final Attack BARRAGE = new Attack("barrage", 36, 26, 18, 16, 10);
    /** Shoots its tongue out in a straight line and pulls whoever it sticks to right in front of its feet, for {@link #KICK}. */
    static final Attack TONGUE = new Attack("tongue", 14, 20, 12, 10, 4);
    /** On its back, with both hind legs. The hardest blow it has. */
    static final Attack KICK = new Attack("kick", 12, 3, 19, 2.8F, 20);
    /** Rare only: two blows with the bones of its fingers. */
    static final Attack CLAWS = new Attack("claws", 12, 15, 14, 2.5F, 9);
    /** Its own: to a wall on one side of its target, to one on the other side, and from there right at it. */
    static final Attack BOUNCE = new Attack("bounce", 14, 44, 16, 12, 12);
    /** Rare only: the bones in its back fly out all round, twice, and stay in the ground as spikes. */
    static final Attack SPINES = new Attack("spines", 24, 13, 17, 7, 9);

    private static final int REST = 25;
    private static final int WEAK_REST = 10;
    /** The great spray, and with it the chance to open it, comes after so many other attacks. */
    private static final int OTHERS_BEFORE_BARRAGE = 2;
    /** Nearer than this, the great spray would be over before anyone could get out of its way. */
    private static final double BARRAGE_FROM = 2;
    private static final double KEEPS_WITHIN = 9;

    // Hopping about
    /** How far it likes to be from its target: right for the tongue. */
    private static final double CIRCLE = 6.5;
    /** The place it hops to lies this far ahead on the circle, in radians: about two hops. */
    private static final float ROUND = 0.8F;
    private static final double HURRY = 1.25;

    // Darts
    static final double DART_SPEED = 1.2;
    private static final int BETWEEN_DARTS = 10;
    /** After each of the first two darts it aims again for so long. The rest of the time its aim stands still. */
    private static final int AIMS_AGAIN = BETWEEN_DARTS - AIM_LOCK;
    private static final double MOUTH = 0.75;

    // Leap
    private static final double LEAP_FROM = 3.5;
    private static final double LEAP_RADIUS = 1.8;
    /** With this speed upwards, gravity brings it back to the same height after {@link #LEAP_FLIGHT} ticks. */
    private static final double LEAP_RISE = 0.665;
    private static final int LEAP_FLIGHT = 17;

    // From wall to wall
    private static final int BOUNCE_INTERVAL = 200;
    private static final double BOUNCE_FROM = 9;
    /** So far it looks for a wall, and so far to the side it lands where there is none. */
    private static final double WALL_WITHIN = 7;
    private static final double LANDS_ASIDE = 4.5;
    private static final double CLINGS_AT = 2.2;
    private static final int HOP_TICKS = 9;
    /** On the first wall. */
    private static final int CLINGS = 5;
    private static final int SECOND_HOP = HOP_TICKS + CLINGS;
    /** It clings to the second wall for longer, so that one sees where it will come from. */
    private static final int POUNCE_FROM = 34;
    private static final int POUNCE_TICKS = BOUNCE.active() - POUNCE_FROM;
    private static final double HOP_ARC = 0.4;
    /** Where it jumps to first, and where from there, seen from its target in the way it looks. In radians, to one side. */
    private static final float BESIDE = Mth.HALF_PI;
    private static final float BEYOND = 0.6F;
    private static final double POUNCE_RADIUS = 1.3;

    // Tongue
    private static final double TONGUE_FROM = 3.5;
    /** So many ticks it flies out, and it is as fast on the way back when it has caught nothing. */
    private static final int TONGUE_OUT = 5;
    /** It sticks to whoever is this near to its line, on each side. Less than a step. */
    private static final double TONGUE_MARGIN = 0.25;
    /** It can't be aimed up or down. */
    private static final double TONGUE_HEIGHT = 1.5;
    private static final double HAUL_SPEED = 0.9;
    /** Whoever is hauled in ends up so far from its middle. */
    private static final double HAULED_TO = 1.7;
    /** The tongue still holds for the first ticks of the kick. After that there is just time to run aside or raise a shield, but not to back off. */
    private static final int HELD = 8;
    /** A shield that the tongue sticks to drags the frog off its feet. */
    static final int YANKED = 30;

    // Kick
    private static final float KICK_ANGLE = 60;
    private static final double KICK_THROW = 1.4;
    /** Whoever stands right under its nose may get the kick without the tongue. */
    private static final double KICK_WITHIN = 2.4;

    // Lash
    private static final float LASH_ANGLE = 140;
    private static final double SPRING_RISE = 0.4;
    private static final double SPRING_SPEED = 0.5;
    /** Ticks after the start of the recovery in which it springs back, as in the animation. */
    private static final int SPRING_FROM = LASH.windUp() + LASH.active() + 1;
    private static final int SPRING_UNTIL = SPRING_FROM + 10;

    // The great spray
    /** To each side, in degrees. */
    private static final float SWEEP = 60;
    private static final int BETWEEN_SPRAYED = 2;
    /** Above the ground, at its end too: low enough to jump over. */
    private static final double SPRAY_HEIGHT = 0.45;
    /** From this tick of the wind-up on its throat is plainly bigger than usual, and can be burst. */
    static final int SWOLLEN_FROM = 8;
    static final int OPEN = 70;

    // Bones
    private static final int BETWEEN_CLAWS = 11;
    private static final float CLAWS_ANGLE = 110;
    /** It pushes itself forward before each blow. */
    private static final double CLAWS_SPEED = 0.35;
    private static final int CLAWS_PUSH = 3;
    private static final double CLAWS_WITHIN = 4;
    private static final double SPINES_WITHIN = 7;
    private static final int SPINES_IN_RING = 8;
    /** Where those of the first ring come down. The second ring goes as far as the attack. */
    private static final double SPINES_NEAR = 3.5;
    /** The bones hurt whoever touches one, each of them once. */
    static final int BONES_STAND = 140;
    private static final double BONE_HEIGHT = 1.1;
    private static final int BETWEEN_RINGS = 10;
    private static final double SPINE_SPEED = 0.8;

    private static final int POISON_TICKS = 4 * 20;
    /** From this level on its poison is stronger. */
    private static final int STRONG_POISON_LEVEL = 3;
    private static final DustParticleOptions VENOM = new DustParticleOptions(DartfrogModule.VENOM, 1.4F);

    /** How far its tongue is out, in blocks from its middle; 0 while it is in the mouth. */
    private static final EntityDataAccessor<Float> DATA_TONGUE = SynchedEntityData.defineId(Dartfrog.class, EntityDataSerializers.FLOAT);

    /** Which way round it hops: 1 or -1. */
    private int side = 1;
    /** Who sticks to its tongue, and whether that is on its way back with nobody. */
    private @Nullable LivingEntity caught;
    private boolean hasMissed;
    /** Client: how far the tongue was out a tick ago and is now. */
    private float tongueBefore;
    private float tongueNow;
    private int othersSinceBarrage;
    /** Whether the current leap has come down, and how far it goes, in blocks. */
    private boolean landed;
    private double leapLength;
    /** How it moves in each tick of the current jump from wall to wall. */
    private Vec3 jump = Vec3.ZERO;
    /** The middle of the current spray, and the side it begins on: 1 or -1. */
    private Vec3 sprayMiddle = Vec3.ZERO;
    private int spraySide = 1;

    public Dartfrog(EntityType<? extends Dartfrog> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_TONGUE, 0F);
    }

    // Choosing

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (!hasLineOfSight(target)) {
            return null;
        }
        Attack next = isHelper() ? distance <= LASH.reach() ? LASH : distance <= DARTS.reach() ? DARTS : null : pickWild(target, distance);
        if (next != null) {
            othersSinceBarrage = next == BARRAGE ? 0 : othersSinceBarrage + 1;
        }
        return next;
    }

    /**
     * Up close it lashes, and kicks whoever won't go away far enough for its darts. A rare one claws there, or lets its spines
     * go. From farther off it pulls people in, or shoots and then leaps where they have run to.
     */
    private @Nullable Attack pickWild(LivingEntity target, double distance) {
        boolean isNear = distance <= LASH.reach();
        boolean canPull = distance >= TONGUE_FROM && distance <= TONGUE.reach() - 1 && Math.abs(target.getY() - getY()) < TONGUE_HEIGHT
                && lastAttack() != KICK;
        boolean canLeap = distance >= LEAP_FROM && distance <= LEAP.reach() && lastAttack() != LEAP && !Abyss.isBelow(level(), target.position());
        return choose()
                .add(isNear, LASH, 3)
                .add(distance <= KICK_WITHIN, KICK, isCrowded() ? 9 : 2)
                .add(isRare() && distance <= CLAWS_WITHIN, CLAWS, 4)
                .add(isRare() && distance <= SPINES_WITHIN, SPINES, isCrowded() ? 6 : 2)
                .add(distance <= BOUNCE_FROM && hasRested(BOUNCE, BOUNCE_INTERVAL) && !Abyss.isBelow(level(), target.position()), BOUNCE, 5)
                .add(!isNear && canPull, TONGUE, 5)
                .add(!isNear && canLeap, LEAP, lastAttack() == DARTS ? 20 : 4)
                .add(!isNear && distance <= DARTS.reach(), DARTS, 3)
                .add(othersSinceBarrage >= OTHERS_BEFORE_BARRAGE && distance >= BARRAGE_FROM && distance <= BARRAGE.reach() - 4, BARRAGE, 20)
                .pick();
    }

    @Override
    protected int restAfter(Attack attack) {
        return isHelper() ? super.restAfter(attack) : isWeak() ? WEAK_REST : REST;
    }

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (distance > KEEPS_WITHIN || !getSensing().hasLineOfSight(target)) {
            super.moveInFight(target, distance);
        } else if (isHelper()) {
            getNavigation().stop();
        } else if (tickCount % 10 == 0 || getNavigation().isDone()) {
            // Never sits still: from one side of its target to the other, always at the distance that suits its tongue.
            Vec3 out = position().subtract(target.position()).multiply(1, 0, 1).normalize();
            Vec3 place = target.position().add(out.yRot(side * ROUND).scale(CIRCLE));
            if (Abyss.isBelow(level(), place) || !getNavigation().moveTo(place.x, place.y, place.z, HURRY) || horizontalCollision) {
                side = -side;
            }
        }
    }

    @Override
    protected boolean canReach(LivingEntity target) {
        return distanceTo(target) <= DARTS.reach() && hasLineOfSight(target) || super.canReach(target);
    }

    // Aiming

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == DARTS ? AIM_LOCK + distance / DART_SPEED : attack == LEAP ? AIM_LOCK + LEAP_FLIGHT
                : attack == TONGUE ? AIM_LOCK + TONGUE_OUT * distance / TONGUE.reach() : 0;
    }

    /** Whoever turns round just before the lava must not make it leap in, where nobody can fight it. */
    @Override
    protected Vec3 aimedPlace(Attack attack, LivingEntity target) {
        Vec3 place = super.aimedPlace(attack, target);
        return attack == LEAP && Abyss.isBelow(level(), place) ? target.position() : place;
    }

    // Attacks

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (tick == 0 && attack != KICK) {
            side = -side;
        }
        if (attack == DARTS) {
            tickDarts(level, tick);
        } else if (attack == LEAP) {
            tickLeap(tick);
        } else if (attack == LASH) {
            tickLash(tick);
        } else if (attack == BARRAGE) {
            tickBarrage(level, tick);
        } else if (attack == TONGUE) {
            tickTongue(level, tick);
        } else if (attack == KICK) {
            tickKick(tick);
        } else if (attack == BOUNCE) {
            tickBounce(tick);
        } else if (attack == CLAWS) {
            tickClaws(tick);
        } else {
            tickSpines(level, tick);
        }
    }

    private void tickDarts(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick == 0) {
            playSound(DartfrogModule.GULP);
        }
        if (!DARTS.isActive(tick)) {
            return;
        }
        int since = (tick - DARTS.windUp()) % BETWEEN_DARTS;
        if (since == 0) {
            // Each may hit the same creature again.
            nextStrike();
            Vec3 mouth = mouth();
            // At the middle of the body, however high it stands.
            double distance = target == null ? 0 : target.position().subtract(mouth).horizontalDistance();
            double climb = distance < 1 ? 0 : (target.getY(0.5) - mouth.y) / distance;
            Dart.spit(level, this, DARTS, mouth, aim().add(0, Math.clamp(climb, -2, 2), 0).normalize(), DART_SPEED);
            playSound(DartfrogModule.SPIT, 1.2F, 0.9F + getRandom().nextFloat() * 0.2F);
        } else if (target != null && since < AIMS_AGAIN) {
            turnAim(aimedPlace(DARTS, target), turnSpeed());
        }
    }

    private Vec3 mouth() {
        return position().add(aim().scale(getBbWidth() * 0.7)).with(Direction.Axis.Y, getY(MOUTH));
    }

    private void tickLeap(int tick) {
        int flown = tick - LEAP.windUp();
        if (tick == 0) {
            playSound(DartfrogModule.GULP, 1, 0.7F);
        }
        if (tick == LEAP.windUp() - AIM_LOCK) {
            // Its aim is fixed now, so the place where it lands is too.
            LivingEntity target = getTarget();
            leapLength = target == null ? LEAP.reach()
                    : Math.min(aimedPlace(LEAP, target).subtract(position()).horizontalDistance(), LEAP.reach());
        }
        if (flown == 0) {
            landed = false;
            playSound(DartfrogModule.LEAP);
            setDeltaMovement(0, LEAP_RISE, 0);
        } else if (flown > 0 && !landed && (onGround() || isInLiquid())) {
            land(tick);
        }
        if (flown >= 0 && !landed) {
            // Longer in the air than usual means that the ground is lower there. Then it drops straight down.
            dash(flown < LEAP_FLIGHT ? leapLength / LEAP_FLIGHT : 0);
        }
    }

    private void land(int tick) {
        landed = true;
        setDeltaMovement(Vec3.ZERO);
        playSound(DartfrogModule.LAND);
        strikeAround(position(), LEAP_RADIUS, LEAP);
        if (LEAP.isActive(tick)) {
            endEarly();
        }
    }

    private void tickBounce(int tick) {
        LivingEntity target = getTarget();
        int since = tick - BOUNCE.windUp();
        if (tick == 0) {
            playSound(DartfrogModule.GULP, 1.2F, 1.3F);
        }
        if (target == null || !BOUNCE.isActive(tick)) {
            return;
        }
        int hop = since < SECOND_HOP ? since : since - SECOND_HOP;
        if (since < POUNCE_FROM && hop == 0) {
            jump = perch(target, since == 0 ? BESIDE : BEYOND).subtract(position()).scale(1.0 / HOP_TICKS);
            side = -side;
            playSound(DartfrogModule.LEAP, 1, 1.2F);
        } else if (since == POUNCE_FROM - AIM_LOCK) {
            playSound(DartfrogModule.GULP, 1.5F, 1);
            Vec3 there = ahead(target, AIM_LOCK + POUNCE_TICKS / 2.0);
            Vec3 way = (Abyss.isBelow(level(), there) ? target.position() : there).subtract(position());
            jump = way.scale(Math.min(1, BOUNCE.reach() / way.length()) / POUNCE_TICKS);
        } else if (since == POUNCE_FROM) {
            playSound(DartfrogModule.LEAP, 1.3F, 0.8F);
        }
        turnAim(since < POUNCE_FROM - AIM_LOCK ? target.position() : position().add(jump), turnSpeed());
        if (since >= POUNCE_FROM) {
            setDeltaMovement(jump);
            strikeAround(position(), POUNCE_RADIUS, BOUNCE);
            if (tick == BOUNCE.windUp() + BOUNCE.active() - 1) {
                playSound(DartfrogModule.LAND);
            }
        } else {
            setDeltaMovement(hop >= HOP_TICKS ? Vec3.ZERO : jump.add(0, HOP_ARC * (1 - 2.0 * hop / (HOP_TICKS - 1)), 0));
        }
    }

    /** A place on the wall on this side of its target, or on the ground where there is no wall. */
    private Vec3 perch(LivingEntity target, float turn) {
        Vec3 from = target.position().add(0, CLINGS_AT, 0);
        Vec3 out = aim().yRot(side * turn);
        HitResult wall = look(from, from.add(out.scale(WALL_WITHIN)));
        if (wall.getType() != HitResult.Type.MISS) {
            return wall.getLocation().subtract(out.scale(getBbWidth() / 2 + 0.1));
        }
        Vec3 aside = from.add(out.scale(LANDS_ASIDE));
        HitResult floor = look(aside, aside.subtract(0, 2 * CLINGS_AT, 0));
        return floor.getType() == HitResult.Type.MISS || Abyss.isBelow(level(), aside) ? target.position() : floor.getLocation();
    }

    private HitResult look(Vec3 from, Vec3 to) {
        return level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
    }

    private void tickTongue(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(DartfrogModule.GULP, 1.2F, 0.6F);
            caught = null;
            hasMissed = false;
        }
        int since = tick - TONGUE.windUp();
        if (since == 0) {
            playSound(DartfrogModule.LASH, 1.5F, 1.2F);
        }
        if (!TONGUE.isActive(tick)) {
            if (since > 0) {
                letGo();
            }
        } else if (caught != null) {
            haul(caught);
        } else if (since < TONGUE_OUT && !hasMissed) {
            shoot(level, TONGUE.reach() * (since + 1) / TONGUE_OUT);
        } else {
            hasMissed = true;
            stretch(Math.max(0, tongue() - TONGUE.reach() / TONGUE_OUT));
        }
    }

    /** The tongue is this far out now, unless there is a wall. The first one in its way sticks to it. */
    private void shoot(ServerLevel level, double length) {
        Vec3 from = with(position(), getY(MOUTH));
        Vec3 to = from.add(aim().scale(length));
        HitResult wall = look(from, to);
        if (wall.getType() != HitResult.Type.MISS) {
            to = wall.getLocation();
            hasMissed = true;
        }
        Vec3 end = to;
        stretch(end.subtract(from).length());
        level.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1), victim -> mayStrike(victim)
                        && (victim.getBoundingBox().inflate(TONGUE_MARGIN, 0.4, TONGUE_MARGIN).clip(from, end).isPresent()
                        || victim.getBoundingBox().contains(from)))
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).ifPresent(victim -> {
                    // A shield may end the attack here, see blockedByItem.
                    if (strike(victim, TONGUE) && victim.isAlive() && !isHelper()) {
                        caught = victim;
                    }
                    hasMissed = true;
                    stretch(distanceAlongGround(victim));
                });
    }

    private static Vec3 with(Vec3 place, double height) {
        return place.with(Direction.Axis.Y, height);
    }

    private double distanceAlongGround(LivingEntity other) {
        return other.position().subtract(position()).horizontalDistance();
    }

    /** Drags its catch closer. Once that lies before its feet, it kicks. */
    private void haul(LivingEntity victim) {
        double distance = distanceAlongGround(victim);
        if (!mayStrike(victim) || distance > TONGUE.reach() + 2 || !hasLineOfSight(victim)
                || !Targets.canControl(victim) && !(victim instanceof Player)) {
            letGo();
            return;
        }
        turnAim(victim.position(), turnSpeed());
        stretch(distance);
        if (distance <= HAULED_TO + 0.3) {
            letGo();
            victim.setDeltaMovement(Vec3.ZERO);
            victim.syncVelocity = true;
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, HELD, 5, false, false));
            startAttack(KICK);
            return;
        }
        Vec3 way = position().subtract(victim.position()).multiply(1, 0, 1).normalize();
        if (Abyss.isOnTheWay(level(), victim.position(), way, distance - HAULED_TO)) {
            // Nobody is pulled into lava. The tongue slips off.
            letGo();
            return;
        }
        Vec3 pull = way.scale(Math.min(HAUL_SPEED, distance - HAULED_TO));
        victim.setDeltaMovement(pull.x, victim.onGround() ? 0.1 : Math.min(0, victim.getDeltaMovement().y), pull.z);
        // Players move themselves, so they have to be told.
        victim.syncVelocity = true;
        victim.resetFallDistance();
    }

    private void letGo() {
        caught = null;
        hasMissed = true;
        stretch(0);
    }

    private void stretch(double length) {
        entityData.set(DATA_TONGUE, (float) length);
    }

    private float tongue() {
        return entityData.get(DATA_TONGUE);
    }

    /** How far its tongue is out, in blocks from its middle, for drawing. Client only. */
    public float tongue(float partialTicks) {
        return Mth.lerp(partialTicks, tongueBefore, tongueNow);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            tongueBefore = tongueNow;
            tongueNow = tongue();
        } else if (tongue() > 0 && currentAttack() != TONGUE) {
            // Whatever ended the attack.
            letGo();
        }
    }

    /** The tongue sticks to the shield, and whoever holds it doesn't move an inch. So the frog does. */
    @Override
    protected void blockedByItem(LivingEntity defender, DamageSource source, float damage, boolean fullyBlocked) {
        super.blockedByItem(defender, source, damage, fullyBlocked);
        if (currentAttack() == TONGUE) {
            Vec3 way = aim();
            letGo();
            if (openByChance(YANKED)) {
                setDeltaMovement(way.scale(0.5).add(0, 0.2, 0));
            }
        }
    }

    private void tickKick(int tick) {
        if (tick == 0) {
            playSound(DartfrogModule.GULP, 1.3F, 0.5F);
        } else if (tick == KICK.windUp()) {
            playSound(DartfrogModule.KICK, 1.5F, 0.9F);
        }
        if (KICK.isActive(tick)) {
            strikeInFront(KICK, KICK_ANGLE);
        }
    }

    private void tickLash(int tick) {
        if (tick == 0) {
            playSound(DartfrogModule.GULP, 1, 1.2F);
        } else if (tick == LASH.windUp()) {
            playSound(DartfrogModule.LASH);
        }
        if (LASH.isActive(tick)) {
            strikeInFront(LASH, LASH_ANGLE);
        } else if (tick >= SPRING_FROM && tick < SPRING_UNTIL && !isHelper()) {
            springBack(tick);
        }
    }

    /** Out of the reach of a sword, unless there is lava or a chasm behind it. */
    private void springBack(int tick) {
        Vec3 back = aim().scale(-SPRING_SPEED);
        if (Abyss.isOnTheWay(level(), position(), back, tick == SPRING_FROM ? SPRING_SPEED * (SPRING_UNTIL - SPRING_FROM) : 1)) {
            return;
        }
        if (tick == SPRING_FROM) {
            playSound(DartfrogModule.LEAP, 0.8F, 1.2F);
            setDeltaMovement(back.x, SPRING_RISE, back.z);
        } else if (!onGround()) {
            setDeltaMovement(back.x, getDeltaMovement().y, back.z);
        }
    }

    private void tickBarrage(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(DartfrogModule.SWELL, 1.6F, 1);
            spraySide = getRandom().nextBoolean() ? 1 : -1;
        }
        if (tick == BARRAGE.windUp() - AIM_LOCK) {
            sprayMiddle = aim();
        }
        if (tick >= BARRAGE.windUp() - AIM_LOCK && tick < BARRAGE.windUp() + BARRAGE.active()) {
            // During the last ticks of the wind-up it turns to the side where the spray begins, for everyone to see.
            double share = Math.max(0, tick - BARRAGE.windUp()) / (double) (BARRAGE.active() - BETWEEN_SPRAYED);
            float turn = (float) (spraySide * SWEEP * (1 - 2 * Math.min(1, share)));
            turnAim(position().add(sprayMiddle.yRot(turn * Mth.DEG_TO_RAD)), turnSpeed());
        }
        if (BARRAGE.isActive(tick) && (tick - BARRAGE.windUp()) % BETWEEN_SPRAYED == 0) {
            sprayLow(level, BARRAGE, aim(), DART_SPEED, BARRAGE.reach());
            playSound(DartfrogModule.SPIT, 1.2F, 1.1F + getRandom().nextFloat() * 0.3F);
        }
    }

    /** One dart along the ground, at a height that a jump clears. */
    private Dart sprayLow(ServerLevel level, Attack attack, Vec3 way, double speed, double far) {
        return Dart.spit(level, this, attack, position().add(way.scale(getBbWidth() * 0.7)).add(0, SPRAY_HEIGHT, 0), way, speed, far);
    }

    private void tickClaws(int tick) {
        if (tick == 0) {
            playSound(DartfrogModule.BONES);
        }
        LivingEntity target = getTarget();
        int until = CLAWS.windUp() - tick + (tick >= CLAWS.windUp() ? BETWEEN_CLAWS : 0);
        if (tick >= CLAWS.windUp() && until > AIM_LOCK && target != null) {
            turnAim(target.position(), turnSpeed());
        }
        if (until > 0 && until <= CLAWS_PUSH && !Abyss.isOnTheWay(level(), position(), aim(), 1)) {
            dash(CLAWS_SPEED);
        }
        if (tick == CLAWS.windUp() || tick == CLAWS.windUp() + BETWEEN_CLAWS) {
            nextStrike();
            playSound(DartfrogModule.LASH, 1, 0.8F);
            strikeInFront(CLAWS, CLAWS_ANGLE);
        }
    }

    private void tickSpines(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(DartfrogModule.BONES, 1.3F, 0.7F);
        }
        int ring = tick - SPINES.windUp();
        if (ring != 0 && ring != BETWEEN_RINGS) {
            return;
        }
        nextStrike();
        playSound(DartfrogModule.SPIT, 1.5F, 0.6F);
        float gap = Mth.TWO_PI / SPINES_IN_RING;
        for (int i = 0; i < SPINES_IN_RING; i++) {
            // Those of the second ring fly through the gaps of the first.
            sprayLow(level, SPINES, aim().yRot(gap * (i + (ring == 0 ? 0 : 0.5F))), SPINE_SPEED, ring == 0 ? SPINES_NEAR : SPINES.reach()).makeBone();
        }
    }

    /** One of its bones comes down here, and stands there until someone breaks it. */
    void boneSticks(Vec3 at) {
        HitResult floor = look(at, at.subtract(0, 2, 0));
        if (floor.getType() != HitResult.Type.MISS) {
            Show.of(this, Show.Kind.SPIKE, floor.getLocation(), getRandom().nextInt(360), BONES_STAND).size(BONE_HEIGHT).wide(22)
                    .block(Blocks.BONE_BLOCK.defaultBlockState()).stands(1, false)
                    .hits(victim -> strikeLate(victim, SPINES, strikeSource())).appear();
        }
    }

    /** One of its darts touches someone. */
    void dartHits(LivingEntity victim, Dart dart, Attack attack) {
        // The same for everything it hits, so that a helper's player gets the credit.
        strike(victim, attack, isHelper() ? strikeSource() : new DamageSource(
                registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DartfrogModule.DART_DAMAGE), dart, this));
    }

    /** Its skin and what it spits are poisonous. The bones are only sharp, and a kick is bad enough. */
    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == KICK) {
            toss(victim, aim(), KICK_THROW);
        }
        if (attack == CLAWS || attack == SPINES || attack == TONGUE || attack == KICK || attack == BOUNCE) {
            return;
        }
        victim.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_TICKS, beastLevel() >= STRONG_POISON_LEVEL ? 1 : 0), this);
        if (attack == LASH && !isHelper()) {
            toss(victim, aim(), 0.4);
        }
    }

    // The trick

    /** Whether its throat is full, so that a hit bursts it. Works on both sides. */
    public boolean isSwollen() {
        return shownAttack() == BARRAGE && attackTicks() >= SWOLLEN_FROM && attackTicks() < BARRAGE.windUp();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean bursts = isSwollen() && !isHelper() && isFromTheFront(source);
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && caught != null && source.getEntity() == caught && currentAttack() == TONGUE) {
            // A blow from whoever sticks to it: it has to let go. That takes good timing on the way in.
            stopAttack();
            letGo();
        }
        if (hurt && bursts && isAlive() && open(OPEN)) {
            playSound(DartfrogModule.BURST, 1.5F, 1);
            Vec3 throat = mouth();
            WarningParticles.send(level, VENOM, throat.x, throat.y, throat.z, 40, 0.4, 0.3, 0.4, 0);
        }
        return hurt;
    }

    /** Whether a blow or a shot comes from the side where its throat is. Poison and the like come from nowhere. */
    private boolean isFromTheFront(DamageSource source) {
        Vec3 from = source.getSourcePosition();
        return from != null && from.subtract(position()).dot(Vec3.directionFromRotation(0, yBodyRot)) > 0;
    }

    // Body

    /** It leaps for a living. */
    @Override
    public boolean causeFallDamage(double distance, float factor, DamageSource source) {
        return false;
    }
}
