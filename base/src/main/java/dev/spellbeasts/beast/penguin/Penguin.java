package dev.spellbeasts.beast.penguin;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.GroundMark;
import dev.spellbeasts.util.Abyss;
import dev.spellbeasts.util.WarningParticles;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Circles its target on its belly, then shoots through it beak first, or leaps up and comes down like a spear. Up close it stabs,
 * and claps its flippers to throw its target away and slide after them. A blow on the flank while it slides sends it spinning
 * like a curling stone, and it lies on its back.
 */
public final class Penguin extends BeastEntity {
    static final Attack SLIDE = new Attack("slide", 20, 26, 16, 16, 13);
    static final Attack PLUNGE = new Attack("plunge", 18, 18, 24, 11, 12);
    static final Attack JABS = new Attack("jabs", 14, 24, 14, 3.2F, 5);
    static final Attack SLAP = new Attack("slap", 13, 4, 15, 2.6F, 8);
    static final Attack RIFT = new Attack("rift", 20, 16, 20, 12, 11);
    /** On its belly, round and round with its flippers out, after its target. */
    static final Attack TWIRL = new Attack("twirl", 16, 32, 18, 2, 7);
    // Only a rare one has these.
    static final Attack REBOUND = new Attack("rebound", 14, 24, 16, 18, 11);
    /** One crack that turns after its target. Whoever leads it back to the penguin makes it fall into its own crack. */
    static final Attack HUNT = new Attack("hunt", 20, 80, 20, 14, 12);
    static final Attack BRAY = new Attack("bray", 24, 16, 20, 9, 4);

    private static final int BETWEEN_ATTACKS = 30;
    /** After the clap has thrown its target, and when it is weak and has missed: hardly time to breathe. */
    private static final int SHORT_REST = 8;

    // The slide. Blocks and blocks a tick.

    private static final double SLIDE_SPEED = 0.8;
    /** Any closer and nobody could step aside in time. */
    private static final double SLIDE_FROM = 4.5;
    /** It slides this far past the place where its target was. */
    private static final double PAST = 6;
    /** How far the beak reaches out in front of its hitbox. */
    private static final double BEAK = 0.8;
    /** On its belly it is no higher than this, so one can jump over it. */
    private static final double LYING_HEIGHT = 0.9;
    private static final int DEEPEST_DROP = 3;
    private static final int REBOUNDS = 2;

    /** Blows that come from further forward than this only meet its beak: the cosine of 50 degrees. */
    private static final double FLANK = 0.64;
    private static final int ON_ITS_BACK = 70;
    /** For so long it spins on over the ground, slower and slower. */
    private static final int SPIN = 16;
    private static final double SPIN_SPEED = 0.45;

    // The leap

    private static final int AIRTIME = 16;
    /** The speed upwards that brings it back to the same height after that time, and what each block higher takes on top. */
    private static final double LEAP_RISE = 0.62;
    private static final double RISE_PER_BLOCK = 1 / 13.8;
    private static final double PLUNGE_FROM = 3.5;
    private static final double IMPACT = 1.8;

    /** From one stab to the next. The game protects whoever was hurt for 10 ticks. */
    private static final int STAB_EVERY = 11;
    private static final double CLOSE = 3.3;

    // On its belly like a curling stone

    private static final int TWIRL_EVERY = 160;
    private static final double TWIRL_FROM = 6;
    /** A little slower than somebody who sprints. */
    private static final double TWIRL_SPEED = 0.24;
    private static final float TWIRL_TURNS = 8;

    // The cracks, and the rest of what only a rare one has

    private static final float[] CRACKS = {-24, 0, 24};
    private static final double CRACK_WIDTH = 0.9;
    private static final int RIFT_EVERY = 160;
    private static final int BRAY_EVERY = 320;
    private static final int HUNT_EVERY = 280;
    /** Faster than somebody who sprints, but it turns in a wide curve. */
    private static final double HUNT_SPEED = 0.33;
    private static final float HUNT_TURNS = 7;
    private static final double HUNT_RADIUS = 0.7;
    /** After so many ticks the crack can come back to it. */
    private static final int HUNT_LEFT_IT = 20;
    private static final int FELL_IN = 60;

    private static final double CIRCLE = 8;
    private static final double GLIDE = 1.37;

    private Vec3 slideStart = Vec3.ZERO;
    private double slideLength;
    private boolean hasHit;
    private int reboundsLeft;
    /** Whether it slides next if it can, after a short rest. */
    private boolean isPressing;

    /** Where it comes down. */
    private Vec3 landing = Vec3.ZERO;
    private boolean isDiving;

    /** Where the crack that hunts is, which way it runs, and whether it still does. */
    Vec3 crack = Vec3.ZERO;
    private Vec3 crackWay = Vec3.ZERO;
    private boolean isHunting;

    private int spinTicks;
    private int circleSide = 1;

    public Penguin(EntityType<? extends Penguin> type, Level level) {
        super(type, level);
    }

    // Choosing

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        Attack next = pickFor(target, distance);
        if (next != null) {
            isPressing = false;
        }
        return next;
    }

    /** Up close it stabs, or claps whoever crowds it away and slides after them. Farther off it slides, leaps or splits the ice. */
    private @Nullable Attack pickFor(LivingEntity target, double distance) {
        if (!hasLineOfSight(target)) {
            return null;
        }
        boolean canSlide = canSlideAt(target, distance);
        if (isHelper()) {
            return distance < CLOSE ? JABS : canSlide ? SLIDE : null;
        }
        if (isPressing && canSlide) {
            return SLIDE;
        }
        boolean canPlunge = distance >= PLUNGE_FROM && distance <= PLUNGE.reach() && onGround() && Math.abs(target.getY() - getY()) < 3;
        return choose()
                .add(distance < CLOSE, JABS, 3)
                .add(distance < CLOSE, SLAP, isCrowded() ? 7 : 2)
                .add(canPlunge, PLUNGE, 2)
                .add(canSlide, SLIDE, isKeptAway() ? 5 : 4)
                .add(isRare() && distance < BRAY.reach() - 2 && hasRested(BRAY, BRAY_EVERY), BRAY, isCrowded() ? 5 : 3)
                .add(lastAttack() != null && distance > 3 && distance < RIFT.reach() - 1 && onGround() && hasRested(RIFT, RIFT_EVERY), RIFT, 4)
                .add(lastAttack() != null && distance < TWIRL_FROM && onGround() && hasRested(TWIRL, TWIRL_EVERY), TWIRL, isCrowded() ? 6 : 3)
                .add(isRare() && distance > 3 && distance < HUNT.reach() && onGround() && hasRested(HUNT, HUNT_EVERY), HUNT, 5)
                .pick();
    }

    private boolean canSlideAt(LivingEntity target, double distance) {
        return distance >= SLIDE_FROM && distance <= SLIDE.reach() && Math.abs(target.getY() - getY()) < DEEPEST_DROP
                && (onGround() || isInWater());
    }

    @Override
    protected int restAfter(Attack attack) {
        return isHelper() ? super.restAfter(attack) : isPressing ? SHORT_REST : BETWEEN_ATTACKS;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        if (attack == SLIDE || attack == REBOUND) {
            return AIM_LOCK + distance / SLIDE_SPEED;
        }
        return attack == PLUNGE ? AIM_LOCK + AIRTIME : attack == RIFT ? AIM_LOCK : 0;
    }

    /** Comes closer on its belly and circles its target there like a shark. */
    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (isHelper() || distance > CIRCLE + 3 || !hasLineOfSight(target)) {
            walkTo(target, GLIDE);
            return;
        }
        if (tickCount % 5 != 0) {
            return;
        }
        if (random.nextInt(12) == 0) {
            circleSide = -circleSide;
        }
        Vec3 out = position().subtract(target.position()).multiply(1, 0, 1).normalize();
        Vec3 next = target.position().add(out.yRot(circleSide * Mth.PI / 4).scale(CIRCLE));
        if (!getNavigation().moveTo(next.x, next.y, next.z, GLIDE)) {
            // A wall is in the way: round the other side, and meanwhile straight on.
            circleSide = -circleSide;
            getNavigation().moveTo(target, 1);
        }
    }

    // Attacking

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == SLIDE || attack == REBOUND) {
            tickSlide(level, attack, tick);
        } else if (attack == PLUNGE) {
            tickPlunge(level, tick);
        } else if (attack == JABS) {
            tickJabs(tick);
        } else if (attack == SLAP) {
            if (tick == SLAP.windUp()) {
                playSound(PenguinModule.SLAP, 1, 1);
            }
            if (SLAP.isActive(tick)) {
                strikeInFront(SLAP, 200);
            }
        } else if (attack == RIFT) {
            tickRift(level, tick);
        } else if (attack == TWIRL) {
            tickTwirl(level, tick);
        } else if (attack == HUNT) {
            tickHunt(level, tick);
        } else {
            tickBray(level, tick);
        }
    }

    private void tickSlide(ServerLevel level, Attack attack, int tick) {
        if (tick == 0) {
            playSound(PenguinModule.WARN, 1.5F, getVoicePitch());
            if (attack == SLIDE) {
                reboundsLeft = isRare() && !isHelper() ? REBOUNDS : 0;
            }
        }
        if (tick < attack.windUp()) {
            if (tick > 8 && tick % 2 == 0) {
                spray(level, 4);
            }
            return;
        }
        if (!attack.isActive(tick)) {
            return;
        }
        if (tick == attack.windUp()) {
            slideStart = position();
            LivingEntity target = getTarget();
            slideLength = (target == null ? SLIDE_FROM : target.position().subtract(position()).horizontalDistance()) + PAST;
            hasHit = false;
        }
        if (tick % 5 == 0) {
            playSound(PenguinModule.SLIDE, 1, 1);
        }
        spray(level, 5);
        // The body and the beak, as low as it lies.
        AABB lane = getBoundingBox().setMaxY(getY() + LYING_HEIGHT).inflate(0.15, 0, 0.15).expandTowards(aim().scale(BEAK));
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, lane)) {
            hasHit |= strike(victim, attack);
        }
        boolean isBlocked = tick > attack.windUp() && horizontalCollision;
        boolean isFarEnough = position().subtract(slideStart).horizontalDistance() >= slideLength;
        if (isBlocked || isFarEnough || isEdgeAhead(SLIDE_SPEED, 0, DEEPEST_DROP) || hasHit && isHelper()) {
            finishSlide();
        } else {
            dash(SLIDE_SPEED);
            if (!isInWater()) {
                // Pressed to the ground, or it would sail off every slope.
                setDeltaMovement(getDeltaMovement().with(Direction.Axis.Y, Math.min(getDeltaMovement().y, -SLIDE_SPEED)));
            }
            if (tick == attack.windUp() + attack.active() - 1) {
                finishSlide();
            }
        }
    }

    /** The end of the way. A rare one comes back at once, twice. Another one hurries only when it is weak and has missed. */
    private void finishSlide() {
        setDeltaMovement(0, getDeltaMovement().y, 0);
        LivingEntity target = getTarget();
        if (reboundsLeft > 0 && target != null && target.isAlive() && hasLineOfSight(target) && distanceTo(target) > 3
                && distanceTo(target) <= REBOUND.reach()) {
            reboundsLeft--;
            startAttack(REBOUND);
            return;
        }
        isPressing = isWeak() && !hasHit;
        endEarly();
    }

    /** Crouches, leaps to where its target will be, and comes down there beak first. */
    private void tickPlunge(ServerLevel level, int tick) {
        if (tick == PLUNGE.windUp() - AIM_LOCK) {
            landing = findLanding();
            GroundMark.place(this, PLUNGE, GroundMark.Style.FROST, landing, (float) IMPACT, AIM_LOCK + AIRTIME);
        }
        if (tick == PLUNGE.windUp()) {
            playSound(PenguinModule.LEAP, 1.5F, 1);
            isDiving = true;
            setDeltaMovement(0, LEAP_RISE + (landing.y - getY()) * RISE_PER_BLOCK, 0);
        }
        if (!isDiving) {
            return;
        }
        int inTheAir = tick - PLUNGE.windUp();
        if (inTheAir > 3 && (onGround() || isInWater())) {
            isDiving = false;
            setDeltaMovement(0, getDeltaMovement().y, 0);
            playSound(PenguinModule.LAND, 1, 1);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, groundBelow()), getX(), getY() + 0.1, getZ(), 50, 0.8, 0.1, 0.8, 0.2);
            strikeAround(position(), IMPACT, PLUNGE);
            if (PLUNGE.isActive(tick)) {
                endEarly();
            }
            return;
        }
        // Only as fast as it still has to go.
        Vec3 way = landing.subtract(position()).multiply(1, 0, 1).scale(1.0 / Math.max(1, AIRTIME - inTheAir));
        setDeltaMovement(way.x, getDeltaMovement().y, way.z);
    }

    /** In the direction it has aimed, but nowhere above lava or the void. */
    private Vec3 findLanding() {
        LivingEntity target = getTarget();
        Vec3 place = target == null ? position().add(aim().scale(PLUNGE_FROM)) : aimedPlace(PLUNGE, target);
        double height = Math.clamp(place.y - getY(), -4, 4);
        double distance = Math.clamp(place.subtract(position()).horizontalDistance(), 2, PLUNGE.reach());
        while (distance > 0 && Abyss.isBelow(level(), position().add(aim().scale(distance)).add(0, Math.max(height, 0) + 0.5, 0))) {
            distance--;
        }
        return position().add(aim().scale(Math.max(distance, 0))).add(0, height, 0);
    }

    /** Three stabs, each with a step forward. In between it turns to its target again. */
    private void tickJabs(int tick) {
        if (!JABS.isActive(tick)) {
            return;
        }
        int sinceStab = (tick - JABS.windUp()) % STAB_EVERY;
        if (sinceStab == 0) {
            nextStrike();
            playSound(PenguinModule.JAB, 1, getVoicePitch());
        }
        if (sinceStab < 2) {
            strikeInFront(JABS, 50);
            if (!isEdgeAhead(SLIDE_SPEED, 0, DEEPEST_DROP)) {
                dash(0.35);
            }
        } else if (sinceStab < STAB_EVERY - AIM_LOCK + 1 && getTarget() != null) {
            turnAim(getTarget().position(), 15);
        }
    }

    /** Drives its beak into the ground. Three cracks run from there. */
    private void tickRift(ServerLevel level, int tick) {
        if (tick == RIFT.windUp()) {
            playSound(PenguinModule.LAND, 1, 0.8F);
        }
        // They can be seen before they open.
        boolean isWarning = tick >= RIFT.windUp() - AIM_LOCK && tick < RIFT.windUp();
        if (!isWarning && !RIFT.isActive(tick)) {
            return;
        }
        double step = RIFT.reach() / RIFT.active();
        double front = (tick - RIFT.windUp() + 1) * step;
        for (float angle : CRACKS) {
            Vec3 way = aim().yRot(angle * Mth.DEG_TO_RAD);
            if (isWarning) {
                for (double at = 1.5; at < RIFT.reach(); at++) {
                    Vec3 place = position().add(way.scale(at));
                    WarningParticles.send(level, ParticleTypes.SNOWFLAKE, place.x, place.y + 0.15, place.z, 1, 0.1, 0, 0.1, 0);
                }
                continue;
            }
            Vec3 place = position().add(way.scale(front));
            strikeAround(place, CRACK_WIDTH - 0.3, RIFT);
            WarningParticles.send(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState()),
                    place.x, place.y + 0.4, place.z, 14, 0.25, 0.5, 0.25, 0.15);
        }
        if (RIFT.isActive(tick) && tick % 4 == 0) {
            playSound(PenguinModule.RIFT, 1.5F, 1);
        }
    }

    private void tickTwirl(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(PenguinModule.WARN, 1.5F, getVoicePitch() * 1.2F);
        }
        if (!TWIRL.isActive(tick)) {
            return;
        }
        if (tick == TWIRL.windUp() + TWIRL.active() / 2) {
            nextStrike();
        }
        if (tick % 5 == 0) {
            playSound(PenguinModule.SLIDE, 1, 1.3F);
        }
        spray(level, 5);
        if (getTarget() != null) {
            turnAim(getTarget().position(), TWIRL_TURNS);
        }
        dash(isEdgeAhead(SLIDE_SPEED, 0, DEEPEST_DROP) ? 0 : TWIRL_SPEED);
        strikeAround(position(), TWIRL.reach(), TWIRL);
    }

    /** Its beak stays in the ice while the crack runs. */
    private void tickHunt(ServerLevel level, int tick) {
        int since = tick - HUNT.windUp();
        if (since == 0) {
            playSound(PenguinModule.LAND, 1.5F, 0.6F);
            isHunting = true;
            crackWay = aim();
            crack = position().add(crackWay.scale(1.5));
        }
        if (!HUNT.isActive(tick) || !isHunting) {
            return;
        }
        if (getTarget() != null) {
            float turn = Mth.wrapDegrees(yawOf(getTarget().position().subtract(crack)) - yawOf(crackWay));
            crackWay = Vec3.directionFromRotation(0, yawOf(crackWay) + Math.clamp(turn, -HUNT_TURNS, HUNT_TURNS));
        }
        crack = crack.add(crackWay.scale(HUNT_SPEED));
        ParticleOptions ice = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState());
        WarningParticles.send(level, ice, crack.x, crack.y + 0.3, crack.z, 12, 0.25, 0.35, 0.25, 0.1);
        WarningParticles.send(level, ParticleTypes.SNOWFLAKE, crack.x, crack.y + 0.2, crack.z, 3, 0.3, 0.2, 0.3, 0.02);
        if (since % 6 == 0) {
            level.playSound(null, crack.x, crack.y, crack.z, PenguinModule.RIFT, getSoundSource(), 1.5F, 1 + since * 0.005F);
        }
        if (since > HUNT_LEFT_IT && crack.distanceTo(position()) < 1.2 * getBbWidth()) {
            isHunting = false;
            open(FELL_IN);
        } else if (strikeAround(crack, HUNT_RADIUS, HUNT) || level.noCollision(AABB.ofSize(crack.subtract(0, 0.6, 0), 0.5, 0.5, 0.5))) {
            // It has caught someone, or there is no ground to split.
            isHunting = false;
            level.sendParticles(ice, crack.x, crack.y + 0.5, crack.z, 50, 0.5, 0.7, 0.5, 0.2);
            endEarly();
        }
    }

    /** A call so loud that it carries the snow with it. Behind a wall one only hears it. */
    private void tickBray(ServerLevel level, int tick) {
        if (tick != BRAY.windUp()) {
            return;
        }
        playSound(PenguinModule.BRAY, 2, 1);
        strikeAround(position(), BRAY.reach(), BRAY);
        for (int i = 0; i < 48; i++) {
            double angle = i * Mth.TWO_PI / 48;
            // A count of 0 makes the spread a direction, and the last number its speed.
            WarningParticles.send(level, ParticleTypes.CLOUD, getX(), getY(0.5), getZ(), 0, Math.cos(angle), 0.02, Math.sin(angle), 0.7);
        }
        isPressing = true;
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        // A helper keeps the monster near, or its player would have to run after it.
        if (isHelper()) {
            return;
        }
        Vec3 away = victim.position().subtract(position());
        if (attack == SLAP) {
            toss(victim, aim(), 1.1);
            isPressing |= victim == getTarget();
        } else if (attack == SLIDE || attack == REBOUND) {
            // Off the line, so that it goes on.
            Vec3 left = aim().yRot(Mth.HALF_PI);
            toss(victim, aim().add(left.scale(away.dot(left) >= 0 ? 0.8 : -0.8)), 0.7);
        } else if (attack == BRAY) {
            toss(victim, away, 0.6);
            victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0));
        } else if (attack == TWIRL) {
            toss(victim, away, 0.6);
        } else if ((attack == RIFT || attack == HUNT) && victim.canFreeze()) {
            victim.setTicksFrozen(Math.max(victim.getTicksFrozen(), victim.getTicksRequiredToFreeze() + 60));
        }
    }

    // The trick

    /** On its belly it can't turn: whoever hits it from the side then knocks it over. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean isKnockedOver = isSliding() && source.getEntity() instanceof Player player && isAtItsFlank(
                source.getDirectEntity() == null ? player.position() : source.getDirectEntity().position());
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && isKnockedOver && isAlive()) {
            reboundsLeft = 0;
            isPressing = false;
            if (open(ON_ITS_BACK)) {
                spinTicks = Abyss.isOnTheWay(level, position(), aim(), SPIN * SPIN_SPEED / 2) ? 0 : SPIN;
            }
        }
        return hurt;
    }

    private boolean isSliding() {
        Attack attack = currentAttack();
        return (attack == SLIDE || attack == REBOUND) && attack.isActive(attackTicks());
    }

    private boolean isAtItsFlank(Vec3 from) {
        return from.subtract(position()).multiply(1, 0, 1).normalize().dot(aim()) < FLANK;
    }

    @Override
    public void aiStep() {
        if (!level().isClientSide()) {
            if (currentAttack() != PLUNGE) {
                isDiving = false;
            }
            if (isOpen() && spinTicks > 0) {
                Vec3 way = aim().scale(SPIN_SPEED * --spinTicks / SPIN);
                setDeltaMovement(way.x, getDeltaMovement().y, way.z);
            }
        }
        super.aiStep();
    }

    // Snow and ground

    private void spray(ServerLevel level, int amount) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, groundBelow()), getX(), getY() + 0.1, getZ(), amount, 0.4, 0.05, 0.4, 0.1);
        level.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + 0.2, getZ(), amount / 2, 0.4, 0.1, 0.4, 0.05);
    }

    private BlockState groundBelow() {
        BlockState ground = getBlockStateOn();
        return ground.isAir() ? Blocks.SNOW_BLOCK.defaultBlockState() : ground;
    }
}
