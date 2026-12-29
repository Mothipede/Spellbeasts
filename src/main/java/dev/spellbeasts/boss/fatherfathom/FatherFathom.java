package dev.spellbeasts.boss.fatherfathom;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.GroundRing;
import dev.spellbeasts.boss.Boss;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * An old giant squid that glides on its arms through a cistern with four basins. It aims at where its target will be, so
 * running straight on is no way out. Every few attacks it drinks, and the water becomes a flood, unless its own ink is in it.
 */
public final class FatherFathom extends Boss {
    /** Goes as far as the wall, so it has no reach. */
    static final Attack INK_JET = new Attack("ink_jet", 24, 14, 18, 0, 9);
    /** The arm begins on its left and comes round to its right. */
    static final Attack SWEEP_LEFT = new Attack("sweep_left", 18, 12, 14, 6.5F, 9);
    static final Attack SWEEP_RIGHT = new Attack("sweep_right", 18, 12, 14, 6.5F, 9);
    static final Attack SHOT = new Attack("shot", 22, 12, 18, 13, 12);
    static final Attack GRASP = new Attack("grasp", 26, 20, 0, 8, 6);
    /** Always follows the grasp. */
    static final Attack CRUSH = new Attack("crush", 14, 4, 24, 4, 12);
    static final Attack INK_RAIN = new Attack("ink_rain", 24, 61, 14, 0, 7);
    /** Hurts nobody. At its end comes the flood, if the water was clear. */
    static final Attack DRINK_UP = new Attack("drink", 36, 24, 6, 0, 0);
    static final Attack FLOOD = new Attack("flood", 26, 40, 16, 0, 10);

    // Gliding, in blocks a tick
    private static final double SPEED = 0.23;
    private static final double CREEP = 0.15;
    /** Fast enough to be at the nearest basin before the wind-up ends, wherever it is. */
    private static final double TO_BASIN = 0.35;
    private static final double RISE = 0.2;
    /** This near its target it stays where it is. */
    private static final double NEAR = 3.5;
    /** More than two steps of a sprinter, which can arrive in one tick. What is faster was carried or teleported. */
    private static final double FASTEST = 1;

    // Ink jet
    private static final double JET_SPEED = 3.5;
    private static final double JET_HALF_WIDTH = 0.9;
    private static final float JET_SPREAD = 24;
    /** The ink flies this high over the floor, just over the lectern. */
    private static final double JET_HEIGHT = 1.3;
    private static final int BLIND_FOR = 40;

    // Sweep
    /** So many degrees to each side of its aim the arm reaches. */
    private static final double SWEEP_SIDE = 120;
    /** Whoever has their feet higher than this has jumped the arm. */
    private static final double ARM_HEIGHT = 0.35;

    private static final double SHOT_WIDTH = 1.5;

    // Ink rain
    private static final int DROPS = 6;
    private static final int DROP_EVERY = 12;
    private static final int DROP_FALLS = 18;
    private static final double DROP_RADIUS = 1.7;

    // Drinking
    /** So many attacks after a drink it is thirsty again, in each phase. */
    private static final int[] THIRSTY_AFTER = {0, 2, 3, 3};
    /** How long a basin stays black, in each phase. */
    static final int[] BLACK_FOR = {0, 600, 400, 300};
    private static final double DRINKS_FROM = 3;
    /** So many ticks of drinking it takes to taste the ink. */
    private static final int TASTES_AFTER = 8;

    // Flood
    private static final double WAVE_SPEED = 0.65;
    /** It rises this far behind him, or whoever fights him at close range would only have to step past him. */
    private static final double WAVE_FROM = -4;
    private static final double WAVE_DEPTH = 1.2;
    private static final double WAVE_HEIGHT = 2;
    static final double GAP_HALF = 2;
    /** Until then it turns to its target; then the gaps show and it stands still. */
    private static final int GAPS_SHOW = 6;
    /** The gaps lie this far apart, and never nearer to the wall than this many blocks from the middle. */
    private static final double GAPS_APART = 10;
    private static final double GAP_EDGE = 9.5;

    private static final ParticleOptions INK = new DustParticleOptions(0x1D111F, 2);
    private static final ParticleOptions FOAM = new DustParticleOptions(0x8FF0EA, 1.4F);
    private static final ParticleOptions WAVE = new DustParticleOptions(0x2C6F78, 2.5F);

    /** Where the gaps in the flood are: blocks to its left. */
    private static final EntityDataAccessor<Float> DATA_GAP_1 = SynchedEntityData.defineId(FatherFathom.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_GAP_2 = SynchedEntityData.defineId(FatherFathom.class, EntityDataSerializers.FLOAT);

    private final GroundRing ring = GroundRing.closingIn(this, GRASP);
    /** Null before its first tick, after its end, and in a test without an arena. */
    private @Nullable Basins basins;

    /** How its target moves, in blocks a tick, a little smoothed so that one sidestep doesn't turn the aim about. */
    private Vec3 pace = Vec3.ZERO;
    private @Nullable LivingEntity watched;
    private Vec3 watchedAt = Vec3.ZERO;

    private int sinceDrink;
    private boolean hasSprayed;
    /** Whether this phase still has to begin with what is new in it. */
    private boolean isNewPhase;
    /** Whether the current attack only continues the one before. */
    private boolean isFollowUp;
    private int basin;
    /** Where the drops of the rain fall, in their order. */
    private final List<Vec3> drops = new ArrayList<>();

    FatherFathom(EntityType<? extends FatherFathom> entityType, Level level) {
        super(entityType, level);
        // It glides at the height of the floor, also over the basins. Its animations hold it up.
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_GAP_1, 0F);
        builder.define(DATA_GAP_2, 0F);
    }

    @Override
    protected float share(DamageSource source) {
        return isOpen() ? 1.5F : 0.35F;
    }

    // Every tick

    @Override
    public void aiStep() {
        if (level() instanceof ServerLevel level && isAlive()) {
            tickBasins(level);
        }
        super.aiStep();
        if (level().isClientSide()) {
            ring.show();
            showFlood();
        }
    }

    /** Also while it is open, so that ink always clears after the same time. */
    private void tickBasins(ServerLevel level) {
        if (basins == null && arena() != null) {
            basins = new Basins(level, arena());
        }
        if (basins != null) {
            basins.tick();
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        watchTarget();
        super.customServerAiStep(level);
    }

    /** Remembers how its target moves. Measured from its places, because a player's speed is only known to their own game. */
    private void watchTarget() {
        LivingEntity target = getTarget();
        if (target == null || target != watched) {
            pace = Vec3.ZERO;
        } else {
            Vec3 step = target.position().subtract(watchedAt).multiply(1, 0, 1);
            pace = pace.lerp(step.length() > FASTEST ? Vec3.ZERO : step, 0.3);
        }
        watched = target;
        watchedAt = target == null ? Vec3.ZERO : target.position();
    }

    /** Where its target will be in so many ticks if they just run on, but not beyond the walls. */
    private Vec3 ahead(LivingEntity target, double ticks) {
        Vec3 middle = middle();
        Vec3 out = target.position().add(pace.scale(ticks)).subtract(middle).multiply(1, 0, 1);
        return middle.add(out.length() > FatherFathomArena.RADIUS ? out.normalize().scale(FatherFathomArena.RADIUS) : out);
    }

    private Vec3 middle() {
        return arena().standAt(0, 1, 0);
    }

    // Gliding

    /** Glides along the floor for one tick, and over the lectern when that is in the way. */
    private void glide(Vec3 way) {
        double up = horizontalCollision ? RISE * 2 : Math.clamp(middle().y - getY(), -RISE, RISE);
        setDeltaMovement(way.x, up, way.z);
    }

    /** Glides towards a place and stops this far from it. */
    private void glideTo(Vec3 place, double stopAt, double speed) {
        Vec3 way = place.subtract(position()).multiply(1, 0, 1);
        double left = way.length() - stopAt;
        glide(left <= 0 ? Vec3.ZERO : way.normalize().scale(Math.min(left, speed)));
    }

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (arena() == null) {
            return;
        }
        glideTo(target.position(), NEAR, SPEED);
        Vec3 to = target.position().subtract(position());
        // The game turns a body only along its path, and this one also faces those who come round it.
        setYRot(Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Mth.atan2(-to.x, to.z)), 9));
        yBodyRot = getYRot();
    }

    @Override
    public boolean open(int ticks) {
        if (!super.open(ticks)) {
            return false;
        }
        isFollowUp = false;
        setDeltaMovement(Vec3.ZERO);
        return true;
    }

    // Attacks

    @Override
    protected void onPhase(ServerLevel level, int phase) {
        super.onPhase(level, phase);
        isNewPhase = phase > 1;
        // The change may have stopped a jet before any ink flew, so it counts from the start again.
        sinceDrink = 0;
        hasSprayed = false;
    }

    @Override
    protected List<Attack> options(LivingEntity target, double distance) {
        if (basins == null) {
            return List.of();
        }
        if (isNewPhase) {
            return List.of(phase() == LAST_PHASE ? SHOT : INK_RAIN);
        }
        int left = THIRSTY_AFTER[phase()] - sinceDrink;
        if (left <= 0) {
            return List.of(DRINK_UP);
        }
        if (left == 1 && !hasSprayed) {
            // There is always ink before it drinks, so that nobody waits for it in vain.
            return List.of(INK_JET);
        }
        List<Attack> options = new ArrayList<>();
        if (!hasSprayed) {
            options.add(INK_JET);
        }
        if (distance < SWEEP_LEFT.reach() + 1) {
            options.add(sweepAgainst());
        }
        if (distance < GRASP.reach()) {
            options.add(GRASP);
        }
        if (distance > 4) {
            options.add(SHOT);
        }
        if (phase() > 1) {
            options.add(INK_RAIN);
        }
        return options;
    }

    /** The sweep that begins on the side its target runs to, and so meets them. */
    private Attack sweepAgainst() {
        double toItsLeft = pace.dot(left(Vec3.directionFromRotation(0, yBodyRot)));
        boolean fromLeft = Math.abs(toItsLeft) < 0.03 ? random.nextBoolean() : toItsLeft > 0;
        return fromLeft ? SWEEP_LEFT : SWEEP_RIGHT;
    }

    private static Vec3 left(Vec3 ahead) {
        return new Vec3(ahead.z, 0, -ahead.x);
    }

    /** Goes on with another attack at the end of this one, without a rest. */
    private void followWith(Attack next) {
        isFollowUp = true;
        startAttack(next);
    }

    /** Most of its attacks aim ahead of the target, and turn by themselves. */
    @Override
    protected float turnSpeed() {
        Attack attack = currentAttack();
        return attack == SWEEP_LEFT || attack == SWEEP_RIGHT || attack == INK_RAIN ? 12 : 0;
    }

    @Override
    protected float facing(Attack attack) {
        // Squids shoot off backwards.
        return attack == SHOT ? 180 : 0;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        super.tickAttack(level, attack, tick);
        if (basins == null) {
            return;
        }
        if (tick == 0) {
            begin(attack);
        }
        if (attack != SHOT && attack != DRINK_UP) {
            glide(Vec3.ZERO);
        }
        if (attack == INK_JET) {
            tickJet(level, tick);
        } else if (attack == SWEEP_LEFT || attack == SWEEP_RIGHT) {
            tickSweep(level, attack, tick);
        } else if (attack == SHOT) {
            tickShot(level, tick);
        } else if (attack == GRASP) {
            tickGrasp(level, tick);
        } else if (attack == CRUSH) {
            tickCrush(level, tick);
        } else if (attack == INK_RAIN) {
            tickRain(level, tick);
        } else if (attack == DRINK_UP) {
            tickDrink(level, tick);
        } else if (attack == FLOOD) {
            tickFlood(level, tick);
        }
    }

    private void begin(Attack attack) {
        if (attack == PHASE_CHANGE) {
            isFollowUp = false;
            playSound(FatherFathomModule.VOICE, 3, 0.8F);
            return;
        }
        if (attack == DRINK_UP) {
            sinceDrink = 0;
            hasSprayed = false;
        } else if (!isFollowUp) {
            sinceDrink++;
            hasSprayed |= attack == INK_JET;
            isNewPhase = false;
        }
        playSound(attack == INK_JET || attack == INK_RAIN || attack == FLOOD ? FatherFathomModule.SWELL : FatherFathomModule.VOICE, 2, 1);
    }

    /** Whether the current attack has gone on from another. Asked at its end, and forgotten then. */
    private boolean wasFollowUp() {
        boolean was = isFollowUp;
        isFollowUp = false;
        return was;
    }

    /** Everyone in the arena that it may hurt. */
    private List<LivingEntity> victims(ServerLevel level) {
        return level.getEntitiesOfClass(LivingEntity.class, AABB.of(arena().bounds()), this::mayStrike);
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == INK_JET) {
            victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLIND_FOR), this);
        } else if (attack == GRASP) {
            toss(victim, position().subtract(victim.position()).multiply(1, 0, 1), 0.45);
        } else if (attack == FLOOD) {
            toss(victim, aim(), 0.6);
        }
    }

    // Warnings on the floor. Dark ink is where it hurts, bright foam is where it doesn't.

    private void showInk(ServerLevel level, Vec3 at) {
        level.sendParticles(INK, true, false, at.x, middle().y + 0.1, at.z, 1, 0.1, 0, 0.1, 0);
    }

    private void showCircle(ServerLevel level, Vec3 centre, double radius, int points) {
        double turn = random.nextDouble();
        for (int i = 0; i < points; i++) {
            showInk(level, centre.add(new Vec3(radius, 0, 0).yRot((float) ((i + turn) * Math.TAU / points))));
        }
    }

    private void showLine(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 way = to.subtract(from);
        int points = (int) (way.length() * 1.5);
        for (int i = 0; i <= points; i++) {
            showInk(level, from.add(way.scale((i + random.nextDouble()) / (points + 1))));
        }
    }

    // Ink jet

    /** One jet, and from phase 2 on one more to each side, with room to stand between them. */
    private List<Vec3> jets() {
        Vec3 aim = aim();
        float spread = JET_SPREAD * Mth.DEG_TO_RAD;
        return phase() == 1 ? List.of(aim) : List.of(aim, aim.yRot(spread), aim.yRot(-spread));
    }

    private Vec3 jetFrom() {
        return new Vec3(getX(), middle().y + JET_HEIGHT, getZ());
    }

    /** Where a jet in this direction hits the wall. */
    private Vec3 jetEnd(Vec3 way) {
        Vec3 from = jetFrom();
        return level().clip(new ClipContext(from, from.add(way.scale(40)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
    }

    private void tickJet(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        int left = INK_JET.windUp() - tick;
        if (left > AIM_LOCK && target != null) {
            turnAim(ahead(target, left + distanceTo(target) / JET_SPEED), 14);
        }
        if (left > 0) {
            if (tick >= 4 && tick % 2 == 0) {
                jets().forEach(way -> showLine(level, position().add(way.scale(1.5)), jetEnd(way)));
            }
            return;
        }
        if (left == 0) {
            playSound(FatherFathomModule.JET, 3, 1);
        }
        if (!INK_JET.isActive(tick)) {
            return;
        }
        Vec3 from = jetFrom();
        for (Vec3 way : jets()) {
            double length = Math.min(from.distanceTo(jetEnd(way)), JET_SPEED * (1 - left));
            Vec3 head = from.add(way.scale(length));
            basins.foul(from, head, BLACK_FOR[phase()]);
            for (LivingEntity victim : victims(level)) {
                if (isOnLine(victim, from, way, length)) {
                    strike(victim, INK_JET);
                }
            }
            for (double at = 1.5; at < length; at += 0.6) {
                Vec3 point = from.add(way.scale(at));
                level.sendParticles(INK, true, false, point.x, point.y - 0.2, point.z, 1, 0.25, 0.25, 0.25, 0);
            }
            level.sendParticles(ParticleTypes.SQUID_INK, head.x, head.y, head.z, 3, 0.2, 0.2, 0.2, 0.1);
        }
    }

    private static boolean isOnLine(LivingEntity victim, Vec3 from, Vec3 way, double length) {
        Vec3 to = victim.position().subtract(from).multiply(1, 0, 1);
        double along = to.dot(way);
        return along > 0 && along < length + 0.5 && to.subtract(way.scale(along)).length() < JET_HALF_WIDTH + victim.getBbWidth() / 2;
    }

    // Sweep

    /** Where the arm is, in degrees to its left, after so many ticks of sweeping. */
    private static double armAt(Attack sweep, int ticks) {
        double turned = SWEEP_SIDE - 2 * SWEEP_SIDE * ticks / sweep.active();
        return sweep == SWEEP_LEFT ? turned : -turned;
    }

    private void tickSweep(ServerLevel level, Attack sweep, int tick) {
        LivingEntity target = getTarget();
        if (tick < sweep.windUp()) {
            if (target != null) {
                glideTo(target.position(), NEAR, CREEP);
            }
            if (tick % 3 == 0) {
                // The whole floor it goes over: its edge, and the arm where it begins.
                for (int i = 0; i <= 20; i++) {
                    showInk(level, alongArm(armAt(sweep, 0) * (1 - i / 10.0), sweep.reach()));
                }
                showLine(level, alongArm(armAt(sweep, 0), 2), alongArm(armAt(sweep, 0), sweep.reach()));
            }
        } else if (sweep.isActive(tick)) {
            int swept = tick - sweep.windUp();
            if (swept == 0) {
                playSound(FatherFathomModule.SWING, 2, 1);
            }
            double before = armAt(sweep, swept);
            double now = armAt(sweep, swept + 1);
            for (LivingEntity victim : victims(level)) {
                Vec3 to = victim.position().subtract(position()).multiply(1, 0, 1);
                double angle = Math.toDegrees(Math.atan2(to.dot(left(aim())), to.dot(aim())));
                // Their own width counts, or someone running against the arm would be past it between two ticks.
                double width = Math.toDegrees(Math.atan2(victim.getBbWidth() / 2, to.length()));
                boolean isPassed = angle <= Math.max(before, now) + width && angle >= Math.min(before, now) - width;
                if (isPassed && to.length() < sweep.reach() + victim.getBbWidth() / 2 && victim.getY() < middle().y + ARM_HEIGHT) {
                    strike(victim, sweep);
                }
            }
            for (double at = 1.5; at < sweep.reach(); at += 0.5) {
                Vec3 point = alongArm(now, at);
                level.sendParticles(ParticleTypes.SPLASH, point.x, middle().y + 0.2, point.z, 2, 0.1, 0.1, 0.1, 0);
            }
        } else if (tick == sweep.length() - 1 && !wasFollowUp() && phase() > 1) {
            // And back again, for those who have just landed.
            followWith(sweep == SWEEP_LEFT ? SWEEP_RIGHT : SWEEP_LEFT);
        }
    }

    private Vec3 alongArm(double degreesToItsLeft, double distance) {
        return position().add(aim().yRot((float) Math.toRadians(degreesToItsLeft)).scale(distance));
    }

    // Shot backwards

    private void tickShot(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        int left = SHOT.windUp() - tick;
        double speed = SHOT.reach() / SHOT.active();
        if (left > 0) {
            glide(Vec3.ZERO);
            if (left > AIM_LOCK && target != null) {
                turnAim(ahead(target, left + distanceTo(target) / speed), 20);
            }
            if (tick >= 8 && tick % 2 == 0) {
                Vec3 side = left(aim()).scale(SHOT_WIDTH);
                Vec3 end = position().add(aim().scale(SHOT.reach()));
                showLine(level, position().add(side), end.add(side));
                showLine(level, position().subtract(side), end.subtract(side));
            }
        } else if (SHOT.isActive(tick)) {
            if (left == 0) {
                playSound(FatherFathomModule.JET, 2, 1.3F);
            }
            boolean isAtWall = horizontalCollision && position().subtract(middle()).horizontalDistance() > 5;
            if (isAtWall && left < 0) {
                playSound(FatherFathomModule.SLAM, 2, 1.2F);
                setDeltaMovement(Vec3.ZERO);
                endEarly();
                return;
            }
            glide(aim().scale(speed));
            strikeAround(position(), SHOT_WIDTH, SHOT);
            // The water it shoots itself off with.
            Vec3 behind = position().subtract(aim().scale(1.5));
            level.sendParticles(ParticleTypes.SPLASH, behind.x, behind.y + 1, behind.z, 12, 0.4, 0.4, 0.4, 0.1);
        } else {
            glide(Vec3.ZERO);
            if (tick == SHOT.length() - 1 && phase() == LAST_PHASE) {
                followWith(GRASP);
            }
        }
    }

    // Grasp and crush

    private void tickGrasp(ServerLevel level, int tick) {
        ring.tick(level, tick);
        if (tick < GRASP.windUp()) {
            if (getTarget() != null && tick < GRASP.windUp() - AIM_LOCK) {
                glideTo(getTarget().position(), NEAR, CREEP);
            }
            if (tick % 3 == 0) {
                showCircle(level, position(), GRASP.reach(), 40);
            }
        } else if (tick == GRASP.windUp()) {
            playSound(FatherFathomModule.SWING, 2, 0.7F);
        }
        if (tick == GRASP.length() - 1) {
            followWith(CRUSH);
        }
    }

    private void tickCrush(ServerLevel level, int tick) {
        if (tick < CRUSH.windUp()) {
            if (tick % 3 == 0) {
                showCircle(level, position(), CRUSH.reach(), 24);
                showCircle(level, position(), CRUSH.reach() * 0.6, 12);
            }
        } else if (tick == CRUSH.windUp()) {
            playSound(FatherFathomModule.SLAM, 3, 1);
            strikeAround(position(), CRUSH.reach(), CRUSH);
            level.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 0.2, getZ(), 120, 2, 0.1, 2, 0.2);
        } else if (tick == CRUSH.length() - 1) {
            wasFollowUp();
        }
    }

    // Ink rain

    /** Each drop is aimed when it shows, at the place its target runs to. */
    private void tickRain(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick == 0) {
            drops.clear();
        }
        int next = drops.size();
        if (target != null && next < DROPS && tick >= landsAt(next) - DROP_FALLS) {
            drops.add(ahead(target, DROP_FALLS));
            playSound(FatherFathomModule.JET, 1, 1.5F);
        }
        for (int i = 0; i < drops.size(); i++) {
            Vec3 at = drops.get(i);
            int left = landsAt(i) - tick;
            if (left > 0) {
                if (left % 3 == 0) {
                    showCircle(level, at, DROP_RADIUS, 14);
                }
                double high = 8.0 * left / DROP_FALLS;
                level.sendParticles(INK, true, false, at.x, at.y + high, at.z, 6, 0.25, 0.25, 0.25, 0);
            } else if (left == 0) {
                nextStrike();
                strikeAround(at, DROP_RADIUS, INK_RAIN);
                basins.foul(at, at.add(0, 1, 0), BLACK_FOR[phase()]);
                level.playSound(null, at.x, at.y, at.z, FatherFathomModule.SPLAT, getSoundSource(), 1.5F, 1);
                level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 0.2, at.z, 25, 0.8, 0.1, 0.8, 0.05);
            }
        }
    }

    private static int landsAt(int drop) {
        return INK_RAIN.windUp() + drop * DROP_EVERY;
    }

    // Drinking, and the flood

    private void tickDrink(ServerLevel level, int tick) {
        if (tick == 0) {
            basin = basins.nearest(position());
        }
        Vec3 water = basins.middle(basin);
        glideTo(water, DRINKS_FROM, TO_BASIN);
        turnAim(water, 15);
        Vec3 mouth = position().add(aim().scale(1)).add(0, 0.8, 0);
        if (tick < DRINK_UP.windUp()) {
            // The water stirs, so that everyone sees where it is going.
            level.sendParticles(ParticleTypes.SPLASH, water.x, water.y + 0.1, water.z, 5, 0.8, 0, 0.8, 0);
        } else if (DRINK_UP.isActive(tick)) {
            boolean isBlack = basins.isBlack(basin);
            if ((tick - DRINK_UP.windUp()) % 6 == 0) {
                playSound(FatherFathomModule.DRINK, 2, 1);
            }
            for (int i = 0; i < 6; i++) {
                Vec3 at = water.lerp(mouth, random.nextDouble()).add(0, 0.2, 0);
                level.sendParticles(isBlack ? INK : FOAM, true, false, at.x, at.y, at.z, 1, 0.1, 0.1, 0.1, 0);
            }
            if (isBlack && tick >= DRINK_UP.windUp() + TASTES_AFTER) {
                choke(level, mouth);
            }
        } else if (tick == DRINK_UP.length() - 1) {
            followWith(FLOOD);
        }
    }

    private void choke(ServerLevel level, Vec3 mouth) {
        basins.clear(basin);
        playSound(FatherFathomModule.CHOKE, 3, 1);
        level.sendParticles(ParticleTypes.SQUID_INK, mouth.x, mouth.y, mouth.z, 50, 0.5, 0.4, 0.5, 0.15);
        open(OPEN);
    }

    private void tickFlood(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick < GAPS_SHOW && target != null) {
            turnAim(target.position(), 45);
        } else if (tick == GAPS_SHOW) {
            chooseGaps(target);
        } else if (tick == FLOOD.windUp()) {
            playSound(FatherFathomModule.FLOOD, 4, 1);
        } else if (tick == FLOOD.length() - 1) {
            wasFollowUp();
        }
        if (!FLOOD.isActive(tick)) {
            return;
        }
        double front = waveFront(tick);
        for (LivingEntity victim : victims(level)) {
            Vec3 to = victim.position().subtract(position());
            double along = to.dot(aim());
            boolean isReached = along > front - WAVE_DEPTH && along <= front;
            // A shoulder in the wave is forgiven.
            if (isReached && !isInGap(to.dot(left(aim())), GAP_HALF + 0.2) && victim.getY() < middle().y + WAVE_HEIGHT) {
                strike(victim, FLOOD);
            }
        }
    }

    private static double waveFront(int tick) {
        return WAVE_FROM + WAVE_SPEED * Math.max(0, tick - FLOOD.windUp() + 1);
    }

    /** One gap is a short run to one side of its target, the other far on the other side, where a friend may be. */
    private void chooseGaps(@Nullable LivingEntity target) {
        Vec3 left = left(aim());
        double room = middle().subtract(position()).dot(left);
        double from = target == null ? 0 : target.position().subtract(position()).dot(left) - room;
        // To the side with more space.
        double side = from > 0 ? -1 : 1;
        double near = Math.clamp(from + side * (4 + 2 * random.nextDouble()), -GAP_EDGE, GAP_EDGE);
        double far = near + (near > 0 ? -GAPS_APART : GAPS_APART);
        entityData.set(DATA_GAP_1, (float) (room + near));
        entityData.set(DATA_GAP_2, (float) (room + far));
    }

    /** Whether a place this far to its left stays dry. Works on both sides. */
    boolean isInGap(double toItsLeft, double half) {
        return Math.abs(toItsLeft - entityData.get(DATA_GAP_1)) < half || Math.abs(toItsLeft - entityData.get(DATA_GAP_2)) < half;
    }

    /** Client: the edges of the gaps, and the wave. Done by each client, because it would be a lot of network traffic. */
    private void showFlood() {
        int tick = shownAttack() == FLOOD ? attackTicks() : -1;
        // A little later than on the server, so that the news about the gaps has arrived.
        if (tick < GAPS_SHOW + 2 || tick >= FLOOD.windUp() + FLOOD.active()) {
            return;
        }
        // Not the body's turn: clients work that out by themselves, and here it would lag behind the server's aim.
        Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
        Vec3 left = left(ahead);
        double front = waveFront(tick);
        if (tick % 2 == 0) {
            for (float gap : new float[] {entityData.get(DATA_GAP_1), entityData.get(DATA_GAP_2)}) {
                for (double along = front + 1; along < 24; along += 0.8) {
                    showInRoom(FOAM, position().add(ahead.scale(along + random.nextDouble() * 0.5)).add(left.scale(gap - GAP_HALF)), 0.1);
                    showInRoom(FOAM, position().add(ahead.scale(along + random.nextDouble() * 0.5)).add(left.scale(gap + GAP_HALF)), 0.1);
                }
            }
        }
        if (tick < FLOOD.windUp()) {
            return;
        }
        for (double across = -24; across <= 24; across += 0.4) {
            if (!isInGap(across, GAP_HALF)) {
                Vec3 at = position().add(ahead.scale(front)).add(left.scale(across));
                for (double high = 0.2; high < WAVE_HEIGHT; high += 0.6) {
                    showInRoom(WAVE, at.subtract(ahead.scale(random.nextDouble() * 0.8)), high);
                }
                showInRoom(FOAM, at, WAVE_HEIGHT);
            }
        }
    }

    /** Client: a particle that isn't in a wall or behind it. Clients don't know the arena, but see its blocks. */
    private void showInRoom(ParticleOptions particle, Vec3 at, double high) {
        boolean isInside = at.subtract(position()).horizontalDistance() < 27
                && level().getBlockState(BlockPos.containing(at.x, getY() + 1.5, at.z)).isAir();
        if (isInside) {
            level().addAlwaysVisibleParticle(particle, true, at.x, getY() + high, at.z, 0, 0, 0);
        }
    }

    // The end

    @Override
    public void die(DamageSource source) {
        super.die(source);
        tidyUp();
    }

    @Override
    public void onRemoval(RemovalReason reason) {
        super.onRemoval(reason);
        tidyUp();
    }

    /** Leaves clear water behind. What is unloaded already, the arena mends before the next fight. */
    private void tidyUp() {
        if (basins != null) {
            basins.reset();
            basins = null;
        }
    }

    // Sounds

    @Override
    protected SoundEvent getAmbientSound() {
        return FatherFathomModule.VOICE;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return FatherFathomModule.HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return FatherFathomModule.DEATH;
    }
}
