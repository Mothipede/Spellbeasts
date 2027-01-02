package dev.spellbeasts.beast.clinger;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.util.WarningParticles;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * An empty coat that crawls after its prey on its hands, faster than anyone runs, and hardly ever rests. From the ground it jumps
 * at a face, flies right through whom it hits and blinds them, and comes back out of a black mist where it jumped from. Then it
 * goes round behind whoever can't see it. If it meets nobody in its flight, it skids over the ground and can be hit.
 */
public final class Clinger extends BeastEntity {
    static final Attack CLAW = new Attack("claw", 12, 4, 10, 1.9F, 9);
    /** Three in a row. Each of them hurts on its own. */
    static final Attack CLAWS = new Attack("claws", 14, 26, 14, 1.9F, 4.5F);
    static final Attack THROUGH = new Attack("through", 16, 12, 24, 8, 11);

    /** Blocks a tick. */
    private static final double FLIGHT = 1;
    /** It doesn't jump from nearer than this. */
    private static final double NEAREST_JUMP = 3;
    private static final int JUMPS_EVERY = 110;
    /** So long it flies on after it has hit somebody, out of their back. */
    private static final int FLIES_ON = 5;
    private static final int GONE = 12;
    private static final int BLIND = 80;
    /** From one of the three rakes to the next. Any faster, and the game would protect whoever the last one hit. */
    private static final int RAKE_EVERY = 11;
    private static final int RAKE_HURTS = 4;
    private static final double RAKE_STEP = 0.15;
    /** How far it turns between two rakes, in degrees a tick. */
    private static final float RAKE_TURN = 3;

    private static final DustParticleOptions MIST = new DustParticleOptions(0x0B0A10, 3);

    private static final EntityDataAccessor<Boolean> DATA_GONE = SynchedEntityData.defineId(Clinger.class, EntityDataSerializers.BOOLEAN);

    /** Where its jump began. */
    private Vec3 jumpedFrom = Vec3.ZERO;
    private Vec3 flight = Vec3.ZERO;
    private boolean isFlying;
    /** Ticks until it vanishes after a hit in its jump, or 0. */
    private int vanishesIn;
    /** Ticks until it comes out of the mist again. */
    private int goneFor;
    private boolean hasHit;

    public Clinger(EntityType<? extends Clinger> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_GONE, false);
    }

    // In the mist

    /** Whether it is nowhere right now, between its jump and the place where it comes back. Works on both sides. */
    public boolean isGone() {
        return entityData.get(DATA_GONE);
    }

    @Override
    public boolean isInvisible() {
        return isGone() || super.isInvisible();
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return isGone() || super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean isPickable() {
        return !isGone() && super.isPickable();
    }

    @Override
    public boolean isPushable() {
        return !isGone() && super.isPushable();
    }

    private void vanish(ServerLevel level) {
        mist(level, 30);
        stopAttack();
        entityData.set(DATA_GONE, true);
        goneFor = GONE;
        playSound(ClingerModule.VANISH, 1, 1);
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        // It was there a moment ago, but somebody may have built something since.
        if (level.noCollision(this, getDimensions(getPose()).makeBoundingBox(jumpedFrom))) {
            snapTo(jumpedFrom);
        }
        playSound(ClingerModule.VANISH, 0.6F, 0.8F);
    }

    private void comeBack(ServerLevel level) {
        entityData.set(DATA_GONE, false);
        mist(level, 30);
        playSound(ClingerModule.RETURN, 1.2F, 1);
        if (getTarget() != null) {
            lookAt(getTarget(), 360, 360);
        }
    }

    private void mist(ServerLevel level, int amount) {
        WarningParticles.send(level, ParticleTypes.SQUID_INK, getX(), getY(0.6), getZ(), amount / 2, 0.35, 0.3, 0.35, 0.05);
        WarningParticles.send(level, MIST, getX(), getY(0.6), getZ(), amount, 0.5, 0.4, 0.5, 0);
        WarningParticles.send(level, ParticleTypes.LARGE_SMOKE, getX(), getY(0.5), getZ(), amount / 2, 0.4, 0.3, 0.4, 0.02);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (goneFor > 0) {
            if (--goneFor == 0) {
                comeBack(level);
            } else {
                // So that one can see where it will be.
                mist(level, 4);
            }
        }
    }

    // Fighting

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (isGone() || !hasLineOfSight(target)) {
            return null;
        }
        if (distance < CLAW.reach() + getBbWidth() / 2) {
            return choose().add(true, CLAW, 3).add(hasRested(CLAWS, 90), CLAWS, isBlind(target) ? 8 : 3).pick();
        }
        return distance > NEAREST_JUMP && distance < THROUGH.reach() && hasRested(THROUGH, JUMPS_EVERY) && onGround() ? THROUGH : null;
    }

    private static boolean isBlind(LivingEntity target) {
        return target.hasEffect(MobEffects.BLINDNESS);
    }

    /** It never lies still. */
    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (isGone()) {
            return;
        }
        if (isBlind(target) && distance > CLAW.reach()) {
            // Round to where nobody would hit it even by chance.
            crawlTo(target.position().subtract(Vec3.directionFromRotation(0, target.getYHeadRot()).scale(1.6)));
        } else if (distance < NEAREST_JUMP + 1 && hasRested(THROUGH, JUMPS_EVERY)) {
            crawlTo(placeRound(target, 0.6F, THROUGH.reach() - 2));
        } else if (distance < CLAW.reach()) {
            crawlTo(placeRound(target, 1.2F, CLAW.reach()));
        } else {
            walkTo(target, 1);
        }
    }

    private void crawlTo(Vec3 place) {
        if (tickCount % 5 == 0) {
            getNavigation().moveTo(place.x, place.y, place.z, 1);
        }
    }

    @Override
    protected int restAfter(Attack attack) {
        int rest = attack == THROUGH ? 4 : attack == CLAWS ? 30 : 12;
        return isWeak() ? rest / 2 : rest;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == THROUGH ? AIM_LOCK + distance / FLIGHT : AIM_LOCK;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == THROUGH) {
            tickThrough(level, tick);
        } else if (attack.isActive(tick)) {
            tickRake(attack, tick - attack.windUp());
        } else if (tick == 2) {
            playSound(ClingerModule.CREAK, 0.8F, 1.3F);
        }
    }

    private void tickRake(Attack attack, int tick) {
        int inRake = tick % RAKE_EVERY;
        if (inRake == 0) {
            nextStrike();
            playSound(ClingerModule.RAKE, 1, 1);
        }
        if (inRake < RAKE_HURTS) {
            strikeInFront(attack, 60);
            // Not past somebody who stands right in front of it.
            boolean isNear = getTarget() != null && distanceTo(getTarget()) < 1.5;
            dash(isNear || attack == CLAW ? 0 : RAKE_STEP);
        } else if (getTarget() != null) {
            turnAim(getTarget().position(), RAKE_TURN);
        }
    }

    private void tickThrough(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(ClingerModule.CROUCH, 1.3F, 1);
            jumpedFrom = position();
            hasHit = false;
        } else if (tick == THROUGH.windUp()) {
            playSound(ClingerModule.JUMP, 1.4F, 1);
            jump();
        }
        if (THROUGH.isActive(tick) && isFlying) {
            setDeltaMovement(flight);
            // Once is enough, and then nobody gets hurt behind them.
            for (LivingEntity victim : hasHit ? List.<LivingEntity>of()
                    : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().expandTowards(flight).inflate(0.15))) {
                strike(victim, THROUGH);
            }
            if (horizontalCollision && !hasHit) {
                land();
            }
        }
        if (hasHit && --vanishesIn <= 0) {
            isFlying = false;
            vanish(level);
        } else if (isFlying && tick >= THROUGH.windUp() + THROUGH.active() - 1) {
            land();
        }
    }

    /** Straight at the face, wherever that is. */
    private void jump() {
        LivingEntity target = getTarget();
        double rise = 0;
        if (target != null) {
            double away = target.position().subtract(position()).horizontalDistance();
            double up = target.getEyeY() - getY(0.5);
            rise = Math.clamp(up * FLIGHT / Math.max(away, 1), -0.8, 0.8);
        }
        flight = aim().scale(FLIGHT).add(0, rise, 0);
        isFlying = true;
    }

    private void land() {
        isFlying = false;
        setDeltaMovement(aim().scale(0.35));
        playSound(ClingerModule.SKID, 1, 1);
        endEarly();
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == THROUGH) {
            hasHit = true;
            vanishesIn = FLIES_ON;
            victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLIND, 0, false, false, true), this);
            playSound(ClingerModule.THROUGH, 1.3F, 1);
            if (level() instanceof ServerLevel level) {
                WarningParticles.send(level, MIST, victim.getX(), victim.getEyeY(), victim.getZ(), 20, 0.3, 0.25, 0.3, 0);
            }
        }
    }

    @Override
    protected void blockedByItem(LivingEntity defender, DamageSource source, float damage, boolean fullyBlocked) {
        super.blockedByItem(defender, source, damage, fullyBlocked);
        if (isFlying) {
            land();
            setDeltaMovement(aim().scale(-0.5).add(0, 0.2, 0));
        }
    }

    @Override
    public boolean isNoGravity() {
        return isFlying || super.isNoGravity();
    }

    @Override
    protected boolean loseFooting(int ticks) {
        isFlying = false;
        return super.loseFooting(ticks);
    }

    // Climbing

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WallClimberNavigation(this, level) {
            /** Vanilla's climbers crawl on to where they wanted to go even after they were told to stop. */
            @Override
            public void tick() {
                if (currentAttack() == null && !isGone()) {
                    super.tick();
                }
            }
        };
    }

    @Override
    public boolean onClimbable() {
        return horizontalCollision && currentAttack() == null || super.onClimbable();
    }

    /** It crawls up a wall with the same movements as along the ground. */
    @Override
    public void calculateEntityAnimation(boolean useY) {
        super.calculateEntityAnimation(true);
    }

    /** The path finder only knows the ground, but a wall is no obstacle for it. */
    @Override
    protected boolean canReach(LivingEntity target) {
        return super.canReach(target) || distanceTo(target) < 16 && hasLineOfSight(target);
    }

    @Override
    public boolean causeFallDamage(double distance, float modifier, DamageSource source) {
        return false;
    }

    // Sounds

    @Override
    protected void playStepSound(BlockPos pos, BlockState block) {
        playSound(ClingerModule.STEP, 0.5F, 1);
    }
}
