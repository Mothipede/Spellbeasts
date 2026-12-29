package dev.spellbeasts.beast.dartfrog;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.util.Abyss;
import dev.spellbeasts.util.WarningParticles;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Spits darts that no shield stops, leaps on whoever keeps away and lashes whoever comes close. Before its great spray the
 * throat swells up like a balloon: any hit from the front bursts it, and it lies there open.
 */
public final class Dartfrog extends BeastEntity {
    /** Three single darts, each aimed anew. */
    static final Attack DARTS = new Attack("darts", 16, 21, 10, 18, 8);
    static final Attack LEAP = new Attack("leap", 14, 18, 12, 10, 11);
    /** Sweeps its tongue across, and springs away backwards. */
    static final Attack LASH = new Attack("lash", 12, 5, 19, 4, 9);
    /** The great spray: a row of low darts from one side to the other. */
    static final Attack BARRAGE = new Attack("barrage", 36, 26, 18, 16, 10);
    /** Rare only: two blows with the bones of its fingers. */
    static final Attack CLAWS = new Attack("claws", 12, 15, 14, 2.5F, 9);
    /** Rare only: the bones in its back fly out all round, twice. */
    static final Attack SPINES = new Attack("spines", 24, 13, 17, 12, 9);

    private static final int REST = 25;
    private static final int WEAK_REST = 10;
    /** The great spray, and with it the chance to open it, comes after so many other attacks. */
    private static final int OTHERS_BEFORE_BARRAGE = 2;
    /** Nearer than this, the great spray would be over before anyone could get out of its way. */
    private static final double BARRAGE_FROM = 2;
    private static final double KEEPS_WITHIN = 8;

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
    private static final int SPINES_IN_RING = 14;
    private static final int BETWEEN_RINGS = 10;
    private static final double SPINE_SPEED = 0.8;

    private static final int POISON_TICKS = 4 * 20;
    /** From this level on its poison is stronger. */
    private static final int STRONG_POISON_LEVEL = 3;
    private static final DustParticleOptions VENOM = new DustParticleOptions(DartfrogModule.VENOM, 1.4F);

    private @Nullable Attack lastAttack;
    private int othersSinceBarrage;
    /** Whether the current leap has come down, and how far it goes, in blocks. */
    private boolean landed;
    private double leapLength;
    /** The middle of the current spray, and the side it begins on: 1 or -1. */
    private Vec3 sprayMiddle = Vec3.ZERO;
    private int spraySide = 1;

    public Dartfrog(EntityType<? extends Dartfrog> type, Level level) {
        super(type, level);
    }

    // Choosing

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (!hasLineOfSight(target)) {
            return null;
        }
        Attack next = isHelper() ? distance <= LASH.reach() ? LASH : distance <= DARTS.reach() ? DARTS : null : pickWild(target, distance);
        if (next != null) {
            lastAttack = next;
            othersSinceBarrage = next == BARRAGE ? 0 : othersSinceBarrage + 1;
        }
        return next;
    }

    private @Nullable Attack pickWild(LivingEntity target, double distance) {
        if (othersSinceBarrage >= OTHERS_BEFORE_BARRAGE && distance >= BARRAGE_FROM && distance <= BARRAGE.reach() - 4) {
            return BARRAGE;
        }
        if (isRare() && lastAttack != SPINES && distance <= SPINES_WITHIN && getRandom().nextInt(3) == 0) {
            return SPINES;
        }
        if (isRare() && lastAttack != CLAWS && distance <= CLAWS_WITHIN) {
            return CLAWS;
        }
        if (distance <= LASH.reach()) {
            return LASH;
        }
        boolean canLeap = distance >= LEAP_FROM && distance <= LEAP.reach() && lastAttack != LEAP
                && !Abyss.isBelow(level(), target.position());
        if (canLeap && (lastAttack == DARTS || getRandom().nextBoolean())) {
            return LEAP;
        }
        return distance <= DARTS.reach() ? DARTS : null;
    }

    @Override
    protected int restAfter(Attack attack) {
        return isHelper() ? super.restAfter(attack) : isWeak() ? WEAK_REST : REST;
    }

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (distance > KEEPS_WITHIN || !getSensing().hasLineOfSight(target)) {
            super.moveInFight(target, distance);
        } else {
            getNavigation().stop();
        }
    }

    @Override
    protected boolean canReach(LivingEntity target) {
        return distanceTo(target) <= DARTS.reach() && hasLineOfSight(target) || super.canReach(target);
    }

    // Aiming

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == DARTS ? AIM_LOCK + distance / DART_SPEED : attack == LEAP ? AIM_LOCK + LEAP_FLIGHT : 0;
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
        if (attack == DARTS) {
            tickDarts(level, tick);
        } else if (attack == LEAP) {
            tickLeap(tick);
        } else if (attack == LASH) {
            tickLash(tick);
        } else if (attack == BARRAGE) {
            tickBarrage(level, tick);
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
            sprayLow(level, BARRAGE, aim(), DART_SPEED);
            playSound(DartfrogModule.SPIT, 1.2F, 1.1F + getRandom().nextFloat() * 0.3F);
        }
    }

    /** One dart along the ground, at a height that a jump clears. */
    private void sprayLow(ServerLevel level, Attack attack, Vec3 way, double speed) {
        Dart.spit(level, this, attack, position().add(way.scale(getBbWidth() * 0.7)).add(0, SPRAY_HEIGHT, 0), way, speed);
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
            sprayLow(level, SPINES, aim().yRot(gap * (i + (ring == 0 ? 0 : 0.5F))), SPINE_SPEED);
        }
    }

    /** One of its darts touches someone. */
    void dartHits(LivingEntity victim, Dart dart, Attack attack) {
        // The same for everything it hits, so that a helper's player gets the credit.
        strike(victim, attack, isHelper() ? strikeSource() : new DamageSource(
                registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DartfrogModule.DART_DAMAGE), dart, this));
    }

    /** Everything about it is poisonous, but the bones are only sharp. */
    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == CLAWS || attack == SPINES) {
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

    // Sounds

    @Override
    protected SoundEvent getAmbientSound() {
        return DartfrogModule.AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return DartfrogModule.HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return DartfrogModule.DEATH;
    }
}
