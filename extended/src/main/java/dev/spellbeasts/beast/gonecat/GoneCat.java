package dev.spellbeasts.beast.gonecat;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.util.WarningParticles;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Stalks its prey unseen and pounces. While it is unseen the client draws nothing of it but its eyes just before a pounce,
 * and it always gives itself away: prints on the ground, plants that move, water that drips off it.
 */
public final class GoneCat extends BeastEntity {
    static final Attack POUNCE = new Attack("pounce", 16, 9, 40, 8, 14);
    static final Attack RAKE = new Attack("rake", 12, 8, 12, 2, 9);
    /** Black smoke out of its mouth, in which it is gone again. */
    static final Attack HISS = new Attack("hiss", 18, 24, 10, 5, 4);

    private static final float HISS_DEGREES = 50;
    /** How far it turns after its target in a tick while it hisses, in degrees. */
    private static final float HISS_TURN = 2;
    private static final int HISS_HURTS_EVERY = 10;
    private static final double HISSES_WITHIN = 4.5;

    private static final double CIRCLE = 8;
    /** Blocks a tick. */
    private static final double POUNCE_SPEED = 0.95;
    /** It creeps after its swipes at this speed. Whoever moves would be out of its short reach otherwise. */
    private static final double RAKE_STEP = 0.35;
    /** How long it stands still before a pounce, so that prints that stop are a warning. */
    private static final int STAND_STILL = 20;
    /** The eyes begin to open here. */
    private static final int HISS_AT = 4;
    private static final int OPEN = 60;
    /** How long it can be seen after a shield has stopped its pounce. */
    private static final int SEEN_AFTER_SHIELD = 80;
    /** It takes this long to vanish once it could, which leaves time for a rake. */
    private static final int VANISHING = 10;
    /** Before it vanishes, its tail goes up in more and more smoke for this long: the last chance to hit it. */
    private static final int SMOKES = 16;
    private static final int FRENZY_POUNCES = 3;
    private static final int DARKNESS = 60;
    /** In its frenzy it gets up this many ticks after landing instead of staying down. */
    private static final int FRENZY_RECOVERY = 12;
    private static final double STEP = 0.45;

    private static final EntityDataAccessor<Boolean> DATA_UNSEEN =
            SynchedEntityData.defineId(GoneCat.class, EntityDataSerializers.BOOLEAN);

    /** How long it can still be seen. */
    private int seenTicks;
    /** How long it keeps circling before it stops for the next pounce. */
    private int circleTicks;
    private int stillTicks;
    /** Pounces left in the frenzy of a weak cat; 0 outside of one. */
    private int frenzy;

    /** Client: how far it has walked since the last print, and whether the next one is a left paw. */
    private double sinceStep;
    private boolean leftPaw;

    public GoneCat(EntityType<? extends GoneCat> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_UNSEEN, false);
    }

    // Being unseen

    /** Whether nobody can see it right now. Works on both sides. */
    public boolean isUnseen() {
        return entityData.get(DATA_UNSEEN);
    }

    /** Not the vanilla effect, because that one would still show particles, outlines and a ghost for spectators. */
    @Override
    public boolean isInvisible() {
        return isUnseen() || super.isInvisible();
    }

    @Override
    protected void updateInvisibilityStatus() {
        super.updateInvisibilityStatus();
        if (isUnseen()) {
            // The swirls of a potion would show where it is.
            removeEffectParticles();
        }
    }

    private void setUnseen(boolean unseen) {
        if (unseen != isUnseen() && level() instanceof ServerLevel level) {
            entityData.set(DATA_UNSEEN, unseen);
            updateInvisibilityStatus();
            level.sendParticles(ParticleTypes.SMOKE, getX(), getY(0.5), getZ(), 12, 0.3, 0.25, 0.3, 0.01);
        }
    }

    private void vanish() {
        setUnseen(true);
        stillTicks = 0;
        circleTicks = frenzy > 0 ? 15 : 40 + random.nextInt(40);
    }

    private void appear(int ticks) {
        setUnseen(false);
        seenTicks = Math.max(seenTicks, ticks);
        stillTicks = 0;
    }

    // Striking first

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean wasUnseen = isUnseen();
        boolean hurt = super.hurtServer(level, source, damage);
        // Not only when it was hurt: a snowball does no damage, but it finds the cat.
        if (wasUnseen && source.getEntity() instanceof LivingEntity) {
            getFound();
        }
        return hurt;
    }

    @Override
    public void onSplash(PotionContents potion) {
        if (isUnseen()) {
            getFound();
        }
    }

    private void getFound() {
        appear(2 * VANISHING);
        open(OPEN);
    }

    @Override
    protected boolean loseFooting(int ticks) {
        if (!super.loseFooting(ticks)) {
            return false;
        }
        frenzy = 0;
        // That long after it has got up again, because nothing of it runs while it lies there.
        appear(ticks + VANISHING);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        setUnseen(false);
        super.die(source);
    }

    // Fighting

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (seenTicks > 0) {
            seenTicks--;
            if (seenTicks < SMOKES) {
                smoke(level);
            }
        } else if (!isUnseen() && currentAttack() == null) {
            vanish();
        }
    }

    /** The tail dissolves first. */
    private void smoke(ServerLevel level) {
        Vec3 tail = position().subtract(Vec3.directionFromRotation(0, yBodyRot).scale(0.8 * getScale()));
        int count = 1 + (SMOKES - seenTicks) / 5;
        WarningParticles.send(level, ParticleTypes.SMOKE, tail.x, getY(0.8), tail.z, count, 0.08, 0.08, 0.08, 0.01);
    }

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (!isUnseen()) {
            if (!hasLineOfSight(target)) {
                return null;
            }
            return choose()
                    .add(distance < RAKE.reach() + 0.5, RAKE, 3)
                    .add(distance < HISSES_WITHIN && hasRested(HISS, 120), HISS, 4)
                    .pick();
        }
        if (isWeak() && frenzy == 0 && distance < 2 * CIRCLE && hasLineOfSight(target)) {
            frenzy = FRENZY_POUNCES;
            circleTicks = 0;
            target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, DARKNESS, 0, false, false), this);
        }
        if (stillTicks > 0) {
            if (++stillTicks <= STAND_STILL) {
                return null;
            }
            stillTicks = 0;
            if (distance < POUNCE.reach() + 1.5 && hasLineOfSight(target)) {
                return POUNCE;
            }
        } else if (--circleTicks <= 0 && distance < CIRCLE + 1 && hasLineOfSight(target)) {
            stillTicks = 1;
            getNavigation().stop();
        }
        return null;
    }

    @Override
    protected int restAfter(Attack attack) {
        // Circling is its rest. Only between two rakes does it have to wait.
        return attack == RAKE ? 40 : 0;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == POUNCE ? AIM_LOCK + distance / POUNCE_SPEED : AIM_LOCK;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == POUNCE) {
            tickPounce(level, tick);
        } else if (attack == HISS) {
            tickHiss(level, tick);
        } else if (attack.isActive(tick)) {
            if (tick == attack.windUp() + attack.active() / 2) {
                // The other paw. The game protects whom the first one hit, so this one is for those who walked into it.
                nextStrike();
            }
            strikeInFront(attack, 90);
            dash(RAKE_STEP);
        }
    }

    /** A cone of smoke that turns after its target, slower than one walks round it. */
    private void tickHiss(ServerLevel level, int tick) {
        if (tick == 0) {
            // It can't fade in the middle of it.
            seenTicks = Math.max(seenTicks, HISS.length() + SMOKES);
            playSound(GoneCatModule.HISS, 1.2F, 0.7F);
        } else if (tick == HISS.windUp()) {
            playSound(GoneCatModule.HISS, 1.4F, 1.1F);
        } else if (tick == HISS.windUp() + HISS.active()) {
            seenTicks = 0;
        }
        if (!HISS.isActive(tick)) {
            return;
        }
        if (getTarget() != null) {
            turnAim(getTarget().position(), HISS_TURN);
        }
        if ((tick - HISS.windUp()) % HISS_HURTS_EVERY == 0) {
            nextStrike();
            strikeInFront(HISS, HISS_DEGREES);
        }
        Vec3 mouth = position().add(aim().scale(0.8 * getScale())).add(0, 0.7 * getScale(), 0);
        for (int i = 0; i < 6; i++) {
            // Without a count the three offsets are a direction.
            Vec3 way = aim().yRot((random.nextFloat() - 0.5F) * HISS_DEGREES * Mth.DEG_TO_RAD).add(0, -0.12 * random.nextFloat(), 0);
            WarningParticles.send(level, ParticleTypes.LARGE_SMOKE, mouth.x, mouth.y, mouth.z, 0, way.x, way.y, way.z, 0.2 + random.nextFloat() * 0.1);
        }
    }

    private void tickPounce(ServerLevel level, int tick) {
        if (tick == HISS_AT) {
            playSound(GoneCatModule.HISS, 1.2F, 1);
        } else if (tick == POUNCE.windUp()) {
            appear(POUNCE.active() + POUNCE.recovery() + VANISHING);
            // High enough for a target on a ledge.
            double up = getTarget() == null ? 0 : Math.clamp(getTarget().getY() - getY(), 0, 2);
            setDeltaMovement(getDeltaMovement().add(0, 0.28 + up * 0.16, 0));
        }
        if (POUNCE.isActive(tick)) {
            dash(POUNCE_SPEED);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.4))) {
                strike(victim, POUNCE);
            }
        } else if (frenzy > 0 && tick == POUNCE.windUp() + POUNCE.active() + FRENZY_RECOVERY) {
            stopAttack();
            if (--frenzy == 0) {
                // Worn out, it stands there panting. That isn't its trick.
                openByChance(OPEN);
            } else {
                seenTicks = 0;
            }
        }
    }

    @Override
    protected void blockedByItem(LivingEntity defender, DamageSource source, float damage, boolean fullyBlocked) {
        super.blockedByItem(defender, source, damage, fullyBlocked);
        if (currentAttack() == POUNCE) {
            setDeltaMovement(aim().scale(-0.4).add(0, 0.2, 0));
            appear(SEEN_AFTER_SHIELD);
        }
    }

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (stillTicks > 0 || tickCount % 10 != 0) {
            return;
        }
        if (!isUnseen()) {
            Vec3 away = DefaultRandomPos.getPosAway(this, 12, 5, target.position());
            if (away != null) {
                getNavigation().moveTo(away.x, away.y, away.z, 1.4);
            }
            return;
        }
        // The next point on a circle, always the same way round for this cat. The middle is where the target will be when it
        // pounces, so it lies in wait on the way of whoever runs instead of falling behind.
        Vec3 middle = ahead(target, STAND_STILL + POUNCE.windUp());
        Vec3 out = position().subtract(middle).multiply(1, 0, 1);
        Vec3 next = middle.add(out.normalize().yRot(getId() % 2 == 0 ? 0.6F : -0.6F).scale(CIRCLE));
        boolean hurries = out.length() > CIRCLE + 3 || frenzy > 0;
        getNavigation().moveTo(next.x, next.y, next.z, hurries ? 1.6 : 1);
    }

    // What gives it away

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide() && isAlive()) {
            leaveTraces();
        }
    }

    /** Runs on the client, which sees it move anyway, so the traces cost no packets. */
    private void leaveTraces() {
        double dx = getX() - xo;
        double dz = getZ() - zo;
        double moved = Math.sqrt(dx * dx + dz * dz);
        if (isInWater()) {
            if (moved > 0.02) {
                show(ParticleTypes.SPLASH, getRandomX(0.6), getY() + 0.4, getRandomZ(0.6), 0, 0.1, 0);
                show(ParticleTypes.BUBBLE, getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0, 0.05, 0);
            }
            return;
        }
        if (isInWaterOrRain()) {
            show(ParticleTypes.FALLING_WATER, getRandomX(0.6), getY(0.3 + 0.5 * random.nextDouble()), getRandomZ(0.6), 0, 0, 0);
        }
        // A teleport is not a walk.
        sinceStep += moved < 2 ? moved : 0;
        if (onGround() && sinceStep >= STEP) {
            sinceStep = 0;
            leftPaw = !leftPaw;
            float yaw = (float) Mth.atan2(-dx, dz);
            printPaw(yaw);
            rustle();
        }
    }

    /** @param yaw which way the toes point, in radians */
    private void printPaw(float yaw) {
        double side = (leftPaw ? 0.12 : -0.12) * getScale();
        int ground = getBlockStateOn().getMapColor(level(), getOnPos()).col;
        // Dark on snow and sand, pale on dark ground.
        double brightness = (ARGB.red(ground) + ARGB.green(ground) + ARGB.blue(ground)) / 3.0 / 255;
        show(GoneCatModule.PRINT, getX() + Mth.cos(yaw) * side, getY() + 0.02, getZ() + Mth.sin(yaw) * side,
                yaw, brightness > 0.35 ? 0 : 1, 0);
    }

    /** Moves the grass or flower it walks through. */
    private void rustle() {
        BlockState plant = getInBlockState();
        if (plant.getBlock() instanceof VegetationBlock) {
            for (int i = 0; i < 5; i++) {
                show(new BlockParticleOption(ParticleTypes.BLOCK, plant), getRandomX(0.8), getY() + 0.2 + random.nextDouble() * 0.5,
                        getRandomZ(0.8), 0, 0.05, 0);
            }
            plant.getSounds(level()).stepSound().ifPresent(sound ->
                    level().playLocalSound(this, sound, getSoundSource(), 0.35F, 1.2F));
        }
    }

    /** A player must have something to go by. */
    private void show(ParticleOptions particle, double x, double y, double z, double xd, double yd, double zd) {
        WarningParticles.add(level(), particle, x, y, z, xd, yd, zd);
    }
}
