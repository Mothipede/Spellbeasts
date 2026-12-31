package dev.spellbeasts.beast.newt;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.util.Abyss;
import dev.spellbeasts.util.WarningParticles;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A newt whose wounds close by themselves. The light it heals with sits in its tail. Blows from behind take the tail off: then
 * it is open, stops healing and has lost its best weapon, until the tail has grown back.
 *
 * <p>A rare one has three tails. It whirls them, and throws pieces of them that burst.
 */
public class Newt extends BeastEntity {
    static final Attack SNAP = new Attack("snap", 12, 4, 14, 1.8F, 10);
    static final Attack SWEEP = new Attack("sweep", 14, 5, 16, 3.4F, 11);
    static final Attack SLIDE = new Attack("slide", 16, 12, 18, 10, 11);
    static final Attack ARCH = new Attack("arch", 24, 6, 20, 4, 6);
    /** A cloud of poison bubbles, for as long as its breath lasts. */
    static final Attack BREATH = new Attack("breath", 20, 26, 18, 6, 8);
    // Only a rare one has these.
    static final Attack FLAIL = new Attack("flail", 16, 24, 16, 3.4F, 9);
    static final Attack CAST = new Attack("cast", 18, 6, 16, 14, 8);

    /** A little less than usual, so that it stays on whoever it fights. */
    private static final int PAUSE = 30;

    // The tail
    /** The part of its health that the tail can take. Two blows with a diamond sword at level III. */
    private static final float TAIL_HEALTH = 0.075F;
    /** From how far behind a blow meets the tail, as the cosine of the angle to where it looks. */
    private static final double BEHIND = -0.35;
    private static final int OPEN = 60;
    /** How long it has none, and for how long at the end of that one can see it grow. */
    private static final int WITHOUT_TAIL = 16 * 20;
    private static final int GROWS_FOR = 5 * 20;
    /** The part of its health that it heals in a second. */
    private static final float HEALS = 0.01F;

    // Slide
    private static final double SLIDE_SPEED = 0.95;
    /** How far it bends after its target, in degrees a tick. */
    private static final float SLIDE_TURNS = 3;
    /** Nearer than this it bites instead. */
    private static final double SLIDE_FROM = 3.5;
    /** How often it slides without a rest when it is weak. */
    private static final int WEAK_SLIDES = 2;

    // Arch
    private static final int ARCH_PAUSE = 14 * 20;
    private static final double ARCH_WITHIN = 4;
    private static final int POISON = 4 * 20;

    // Breath
    private static final int BREATH_PAUSE = 10 * 20;
    private static final float BREATH_ANGLE = 50;
    /** Degrees a tick that it turns after its target: too slow for whoever goes round it. */
    private static final float BREATH_TURNS = 2;

    // Flail
    private static final int FLAIL_PAUSE = 10 * 20;
    private static final double FLAIL_WITHIN = 6;
    /** In blocks a tick, a little less than a player sprints. */
    private static final double FLAIL_SPEED = 0.22;
    private static final float FLAIL_TURN = 5;

    // Cast
    private static final int CAST_PAUSE = 9 * 20;
    private static final double CAST_FROM = 3;
    /** How far to the left and right of the middle one the two others land. */
    private static final double CAST_SPREAD = 4;
    static final double BURST_RADIUS = 2.2;

    /** The colours of its belly and of the light in its tail: poison and healing. */
    private static final DustParticleOptions ORANGE = new DustParticleOptions(0xF28A2C, 1.3F);
    static final DustParticleOptions GREEN = new DustParticleOptions(0xA6F04A, 1);

    /** How much of its tail there is, 0 to 1. */
    private static final EntityDataAccessor<Float> DATA_TAIL = SynchedEntityData.defineId(Newt.class, EntityDataSerializers.FLOAT);

    // None of this is saved: whoever comes back later finds it with its tail.
    private int ticksWithoutTail;
    private float tailWounds;
    private int slidesInRow;

    public Newt(EntityType<? extends Newt> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_TAIL, 1F);
    }

    // Choosing

    /**
     * It snaps at what is in front of it, and sweeps its tail at whoever goes for that. Whoever sticks to it gets the poison out
     * of its skin, or the three tails of a rare one, and has to give it room. It slides at those farther away, and a rare one
     * throws. The big ones around its body never open a fight and never follow each other. Without its tail it can only bite,
     * slide and burst with poison.
     */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (!hasLineOfSight(target)) {
            return null;
        }
        boolean isAfterSmallOne = lastAttack() == SNAP || lastAttack() == SWEEP || lastAttack() == SLIDE;
        boolean canDoMore = isRare() && hasTail();
        Attack next = choose()
                .add(distance <= SNAP.reach() + getBbWidth() / 2, SNAP, 3)
                .add(hasTail() && distance <= SWEEP.reach(), SWEEP, isBehind(target.position()) ? 9 : 2)
                .add(isAfterSmallOne && distance <= ARCH_WITHIN && hasRested(ARCH, isCrowded() ? ARCH_PAUSE / 2 : ARCH_PAUSE), ARCH, isCrowded() ? 7 : 2)
                .add(distance >= SLIDE_FROM && distance <= SLIDE.reach() && canSlideTo(target), SLIDE, 4)
                .add(isAfterSmallOne && distance <= BREATH.reach() - 1 && hasRested(BREATH, BREATH_PAUSE), BREATH, 4)
                .add(canDoMore && isAfterSmallOne && distance <= FLAIL_WITHIN && hasRested(FLAIL, FLAIL_PAUSE), FLAIL, 5)
                // From far away it may come at any time, or one would hardly ever see it.
                .add(canDoMore && (isAfterSmallOne || distance > FLAIL_WITHIN) && distance >= CAST_FROM && distance <= CAST.reach()
                        && hasRested(CAST, CAST_PAUSE), CAST, isKeptAway() ? 8 : 4)
                .pick();
        if (next != null) {
            slidesInRow = 0;
        }
        return next;
    }

    /** It slides along the ground, so neither up a wall nor into lava. */
    private boolean canSlideTo(LivingEntity target) {
        return Math.abs(target.getY() - getY()) <= 1.5
                && !Abyss.isOnTheWay(level(), position(), target.position().subtract(position()), SLIDE_SPEED * SLIDE.active());
    }

    @Override
    protected int restAfter(Attack attack) {
        return PAUSE;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == SLIDE ? AIM_LOCK + distance / SLIDE_SPEED : attack == SNAP ? AIM_LOCK : 0;
    }

    // Attacks

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == SNAP) {
            tickSnap(tick);
        } else if (attack == SWEEP) {
            tickSweep(tick);
        } else if (attack == SLIDE) {
            tickSlide(level, tick);
        } else if (attack == ARCH) {
            tickArch(level, tick);
        } else if (attack == FLAIL) {
            tickFlail(tick);
        } else if (attack == BREATH) {
            tickBreath(level, tick);
        } else {
            tickCast(level, tick);
        }
    }

    private void tickSnap(int tick) {
        if (tick == 0) {
            playSound(NewtModule.GAPE);
        } else if (tick == SNAP.windUp()) {
            playSound(NewtModule.BITE);
        }
        if (SNAP.isActive(tick)) {
            strikeInFront(SNAP, 80);
        }
    }

    private void tickSweep(int tick) {
        if (tick == SWEEP.windUp() - 2) {
            playSound(NewtModule.LASH);
        }
        if (SWEEP.isActive(tick)) {
            strikeAround(position(), SWEEP.reach(), SWEEP);
        }
    }

    private void tickSlide(ServerLevel level, int tick) {
        if (tick == 0) {
            slidesInRow++;
            playSound(NewtModule.AMBIENT, 1.3F, 1.3F);
        } else if (tick == SLIDE.windUp()) {
            playSound(NewtModule.SLIDE);
        }
        if (SLIDE.isActive(tick)) {
            if (horizontalCollision && tick > SLIDE.windUp() + 1 || Abyss.isOnTheWay(level, position(), aim(), 1)) {
                // Against a wall, or at the edge of something that nobody could fight it in.
                setDeltaMovement(Vec3.ZERO);
                endEarly();
                return;
            }
            bendAfterTarget(SLIDE_TURNS);
            dash(SLIDE_SPEED);
            level.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 0.1, getZ(), 6, 0.5, 0.05, 0.5, 0.1);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.4), this::mayStrike)) {
                strike(victim, SLIDE);
            }
        } else if (tick == SLIDE.windUp() + SLIDE.active()) {
            setDeltaMovement(Vec3.ZERO);
        } else if (tick == SLIDE.length() - 1 && isWeak() && !isHelper() && slidesInRow < WEAK_SLIDES
                && getTarget() != null && canSlideTo(getTarget())) {
            startAttack(SLIDE);
        }
    }

    private void tickArch(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(NewtModule.ARCH, 1.5F, 1);
        }
        if (tick < ARCH.windUp() && tick % 3 == 0) {
            ring(level, position(), ARCH.reach(), ORANGE);
        } else if (tick == ARCH.windUp()) {
            playSound(NewtModule.BURST);
            level.sendParticles(ORANGE, getX(), getY() + 0.6, getZ(), 120, ARCH.reach() / 2, 0.4, ARCH.reach() / 2, 0);
        }
        if (ARCH.isActive(tick)) {
            strikeAround(position(), ARCH.reach(), ARCH);
        }
    }

    private void tickBreath(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(NewtModule.GAPE, 1.3F, 0.7F);
        } else if (tick == BREATH.windUp()) {
            playSound(NewtModule.BURST, 1.2F, 1.4F);
        }
        if (tick < BREATH.windUp()) {
            Vec3 mouth = position().add(aim().scale(1.2)).add(0, 0.6, 0);
            WarningParticles.send(level, ORANGE, mouth.x, mouth.y, mouth.z, 2, 0.2, 0.15, 0.2, 0);
        }
        if (!BREATH.isActive(tick)) {
            return;
        }
        if (getTarget() != null) {
            turnAim(getTarget().position(), BREATH_TURNS);
        }
        for (int i = 0; i < 14; i++) {
            double out = 1 + getRandom().nextDouble() * (BREATH.reach() - 1);
            float side = (getRandom().nextFloat() - 0.5F) * BREATH_ANGLE;
            Vec3 at = position().add(aim().yRot(side * Mth.DEG_TO_RAD).scale(out));
            WarningParticles.send(level, ORANGE, at.x, at.y + 0.6, at.z, 1, 0.1, 0.25, 0.1, 0);
        }
        strikeInFront(BREATH, BREATH_ANGLE);
    }

    private void tickFlail(int tick) {
        int turning = tick - FLAIL.windUp();
        if (tick == 0) {
            playSound(NewtModule.GAPE, 1.3F, 0.8F);
        }
        if (!FLAIL.isActive(tick)) {
            return;
        }
        if (turning % (FLAIL.active() / 2) == 0) {
            // Each of the two turns hits again.
            nextStrike();
            playSound(NewtModule.LASH, 1.3F, 0.9F);
        }
        LivingEntity target = getTarget();
        if (target != null) {
            turnAim(target.position(), FLAIL_TURN);
        }
        dash(Abyss.isOnTheWay(level(), position(), aim(), 1) ? 0 : FLAIL_SPEED);
        strikeAround(position(), FLAIL.reach(), FLAIL);
    }

    private void tickCast(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(NewtModule.ARCH, 1.3F, 1.2F);
        } else if (tick == CAST.windUp()) {
            playSound(NewtModule.LASH, 1.5F, 1.1F);
            LivingEntity target = getTarget();
            Vec3 middle = target == null ? position().add(aim().scale(CAST.reach() / 2)) : ahead(target, NewtTail.FLIGHT);
            Vec3 across = new Vec3(-aim().z, 0, aim().x);
            for (int side = -1; side <= 1; side++) {
                NewtTail.fling(level, this, middle.add(across.scale(side * CAST_SPREAD)));
            }
        }
    }

    /** One of the tails it has thrown bursts. Whoever has been hit by its running attack already is spared. */
    void burst(ServerLevel level, NewtTail tail) {
        Vec3 from = tail.position().add(0, 0.5, 0);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, tail.getBoundingBox().inflate(BURST_RADIUS, 1.5, BURST_RADIUS),
                victim -> mayStrike(victim) && isWithin(victim, tail.position(), BURST_RADIUS) && ServerExplosion.getSeenPercent(from, victim) > 0)) {
            strike(victim, CAST, isHelper() ? strikeSource() : damageSources().mobProjectile(tail, this));
        }
    }

    /** Whether any part of the creature is this near, along the ground. */
    private static boolean isWithin(LivingEntity victim, Vec3 place, double radius) {
        return victim.position().subtract(place).horizontalDistance() <= radius + victim.getBbWidth() / 2;
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == ARCH || attack == CAST || attack == BREATH) {
            victim.addEffect(new MobEffectInstance(MobEffects.POISON, POISON, 1), this);
        } else if (attack != SNAP) {
            toss(victim, victim.position().subtract(position()), 0.5);
        }
    }

    /** A circle of particles on the ground that shows how far something reaches. */
    static void ring(ServerLevel level, Vec3 middle, double radius, DustParticleOptions colour) {
        int points = (int) (radius * 9);
        for (int i = 0; i < points; i++) {
            float angle = Mth.TWO_PI * i / points;
            WarningParticles.send(level, colour, middle.x + Mth.cos(angle) * radius, middle.y + 0.15, middle.z + Mth.sin(angle) * radius,
                    1, 0, 0, 0, 0);
        }
    }

    // The tail

    /** How much of its tail there is, 0 to 1. Works on both sides. */
    public float tail() {
        return entityData.get(DATA_TAIL);
    }

    /** Whether the tail is whole: then it heals, and can use it. */
    public boolean hasTail() {
        return tail() >= 1;
    }

    private boolean isBehind(Vec3 place) {
        Vec3 to = place.subtract(position()).multiply(1, 0, 1);
        return to.normalize().dot(Vec3.directionFromRotation(0, yBodyRot)) < BEHIND;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        // Asked first: a blow may turn it round or end its open state.
        Vec3 from = source.getSourcePosition();
        boolean isAtTail = from != null && hasTail() && !isOpen() && isBehind(from);
        float before = getHealth();
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && isAtTail && isAlive()) {
            tailWounds += before - getHealth();
            // Sparks of its light, so that one sees where a blow counts.
            Vec3 tail = tailPlace(1.6);
            level.sendParticles(GREEN, tail.x, tail.y, tail.z, 12, 0.2, 0.2, 0.2, 0);
            if (tailWounds >= getMaxHealth() * TAIL_HEALTH) {
                loseTail(level);
            }
        }
        return hurt;
    }

    /** A place in its tail, this many blocks behind its middle. */
    private Vec3 tailPlace(double behind) {
        return position().add(Vec3.directionFromRotation(0, yBodyRot).scale(-behind)).add(0, 0.5, 0);
    }

    private void loseTail(ServerLevel level) {
        tailWounds = 0;
        ticksWithoutTail = 0;
        entityData.set(DATA_TAIL, 0F);
        playSound(NewtModule.TAIL_OFF);
        for (int i = 0; i < (isRare() ? 3 : 1); i++) {
            NewtTail.drop(level, this, tailPlace(1.8));
        }
        open(OPEN);
    }

    private void tickTail(ServerLevel level) {
        if (hasTail()) {
            // Little by little, but only where a wound is, so that it shows.
            if (tickCount % 20 == 0 && getHealth() < getMaxHealth()) {
                heal(getMaxHealth() * HEALS);
                Vec3 tail = tailPlace(1.4);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, tail.x, tail.y, tail.z, 4, 0.4, 0.3, 0.4, 0);
            }
            return;
        }
        ticksWithoutTail++;
        int growing = ticksWithoutTail - (WITHOUT_TAIL - GROWS_FOR);
        if (growing == 1) {
            playSound(NewtModule.REGROW);
        }
        // Not every tick, because each time all clients are told.
        if (growing > 0 && growing % 4 == 0) {
            entityData.set(DATA_TAIL, Math.min((float) growing / GROWS_FOR, 1));
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel level && isAlive()) {
            tickTail(level);
        }
    }
}
