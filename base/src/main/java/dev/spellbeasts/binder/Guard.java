package dev.spellbeasts.binder;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.FighterSounds;
import dev.spellbeasts.power.Swing;
import dev.spellbeasts.util.WarningParticles;
import java.util.List;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Hides behind a shield that nothing gets through. He turns slowly, an axe jams it, and after a leap he hangs on his mace. */
public final class Guard extends Binder {
    public static final Attack SHOVE = new Attack("shove", 14, 4, 12, 2.5F, 4);
    public static final Attack SMASH = new Attack("smash", 22, 10, 34, 8, 10.5F);
    public static final List<Attack> ATTACKS = List.of(SHOVE, SMASH);

    /** Blocks a tick that he pushes forward behind his shield, because nobody stands still in front of it. */
    private static final double SHOVE_STEP = 0.6;
    /** About 5 blocks far. */
    private static final double SHOVE_THROW = 0.75;
    private static final double SMASH_RADIUS = 2.5;
    private static final int SMASH_EVERY = 120;
    /** High enough to jump over somebody's head. */
    private static final double SMASH_HEIGHT = 2.2;
    private static final int JAMMED = 100;
    /** Degrees a tick. Someone who runs round him gets behind him in about two seconds. */
    private static final float TURN = 4;
    /** Without the shield, which is down during a smash, he is quicker. Slower than this he could not aim ahead of anybody. */
    private static final float TURN_FOR_SMASH = 12;
    /** The shield covers 70 degrees to either side. */
    private static final double COVER = Math.cos(Math.toRadians(70));

    private static final EntityDataAccessor<Boolean> DATA_JAMMED =
            SynchedEntityData.defineId(Guard.class, EntityDataSerializers.BOOLEAN);

    /** Client: how long the shield has been hanging down. */
    public final AnimationState jammedAnimation = new AnimationState();

    private int jammedTicks;
    private int untilSmash;
    /** How far the current leap goes in one tick. */
    private double leapSpeed;
    private boolean hasLanded;

    public Guard(EntityType<? extends Guard> type, Level level) {
        super(type, level);
    }

    @Override
    public List<Attack> attacks() {
        return ATTACKS;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_JAMMED, false);
    }

    // Attacks

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        // Someone behind him has to be turned to first.
        boolean canShove = distance < SHOVE.reach() + 1 && jammedTicks <= 0 && isInFront(target.position(), 0.5);
        // The smash is slow. First he makes room for it.
        boolean canSmash = untilSmash <= 0 && distance < SMASH.reach() + 1 && onGround() && hasLineOfSight(target);
        Attack next = choose().add(canShove, SHOVE, isCrowded() ? 6 : 2).add(canSmash, SMASH, 4).pick();
        if (next == SMASH) {
            untilSmash = SMASH_EVERY;
        }
        return next;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return AIM_LOCK + (attack == SMASH ? SMASH.active() : SHOVE.active() / 2.0);
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == SHOVE) {
            if (attack.isActive(tick)) {
                strikeInFront(attack, 70);
                dash(SHOVE_STEP);
            }
        } else {
            tickSmash(level, tick);
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == SHOVE) {
            playSound(BinderSounds.SHOVE, 1, 1);
            toss(victim, aim(), SHOVE_THROW);
        }
    }

    private void tickSmash(ServerLevel level, int tick) {
        int landing = SMASH.windUp() + SMASH.active();
        if (tick == SMASH.windUp() - AIM_LOCK) {
            // From here on it is fixed that he lands where his target would be by then. Dust jumps up there, so there is
            // time to turn round and run under him.
            LivingEntity target = getTarget();
            double distance = target == null ? SMASH.reach() / 2
                    : Math.min(aimedPlace(SMASH, target).subtract(position()).horizontalDistance(), SMASH.reach());
            leapSpeed = distance / SMASH.active();
            Vec3 place = position().add(aim().scale(distance));
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, getBlockStateOn()),
                    place.x, place.y + 0.1, place.z, 40, SMASH_RADIUS / 2, 0.05, SMASH_RADIUS / 2, 0.1);
        } else if (tick == SMASH.windUp()) {
            playSound(BinderSounds.LEAP, 1, 1);
        }
        if (SMASH.isActive(tick)) {
            // A clean arc: up and down again in exactly the active time, whatever gravity says.
            int step = tick - SMASH.windUp();
            double up = 4 * SMASH_HEIGHT / SMASH.active() * (1 - (2.0 * step + 1) / SMASH.active());
            setDeltaMovement(getDeltaMovement().x, up, getDeltaMovement().z);
            dash(leapSpeed);
            resetFallDistance();
        } else if (tick == landing) {
            setDeltaMovement(Vec3.ZERO);
            strikeAround(position(), SMASH_RADIUS, SMASH);
            playSound(BinderSounds.SMASH, 1.2F, 1);
            groan();
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, getBlockStateOn()),
                    getX(), getY(), getZ(), 60, SMASH_RADIUS / 2, 0.1, SMASH_RADIUS / 2, 0.15);
        } else if (tick > landing && tick % 5 == 0) {
            // The sign that he is open, as for every solved trick.
            WarningParticles.send(level, ParticleTypes.CRIT, getX(), getY(1.15), getZ(), 3, 0.25, 0.1, 0.25, 0.05);
        }
        hasLanded = tick >= landing;
    }

    /** Whether his mace sits fast in the ground after a smash. He is open then, in a pose of his own. */
    boolean isStuck() {
        return hasLanded && currentAttack() == SMASH;
    }

    @Override
    protected float damageTaken(DamageSource source, float amount) {
        return super.damageTaken(source, isStuck() ? amount * 2 : amount);
    }

    // The shield

    /** Whether the shield is in the way. He drops it for the whole of a smash, wind-up included. */
    private boolean isShieldUp() {
        return jammedTicks <= 0 && !isOpen() && currentAttack() != SMASH;
    }

    private boolean isInFront(Vec3 pos, double cosine) {
        Vec3 to = pos.subtract(position()).multiply(1, 0, 1).normalize();
        return to.dot(Vec3.directionFromRotation(0, getYRot())) > cosine;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        Vec3 from = source.getSourcePosition();
        if (from == null || !isShieldUp() || source.is(DamageTypeTags.BYPASSES_SHIELD) || !isInFront(from, COVER)) {
            // Someone got round the shield, or hit him while his mace was stuck.
            boolean isTrick = isStuck() || from != null && isShieldUp() && !isInFront(from, COVER);
            boolean hurt = super.hurtServer(level, source, damage);
            if (hurt && isTrick && source.getEntity() instanceof Player) {
                trickWorked();
            }
            return hurt;
        }
        if (source.getDirectEntity() instanceof Player player && player.getMainHandItem().is(ItemTags.AXES)
                && Swing.chargeNow() > 0.9F) {
            jam();
        } else {
            playSound(BinderSounds.SHIELD, 1, 0.9F + random.nextFloat() * 0.2F);
        }
        if (source.getEntity() instanceof LivingEntity attacker && getTarget() == null) {
            // The hit never lands, so the game wouldn't tell him who it was.
            setLastHurtByMob(attacker);
        }
        return false;
    }

    private void jam() {
        jammedTicks = JAMMED;
        entityData.set(DATA_JAMMED, true);
        playSound(BinderSounds.SHIELD_JAMMED, 1, 1);
        trickWorked();
        if (currentAttack() == SHOVE) {
            stopAttack();
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_JAMMED.equals(accessor)) {
            jammedAnimation.animateWhen(entityData.get(DATA_JAMMED), tickCount);
        }
    }

    // Moving

    @Override
    protected float turnSpeed() {
        return currentAttack() == SMASH ? TURN_FOR_SMASH : TURN;
    }

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (distance < 2) {
            getNavigation().stop();
        } else {
            super.moveInFight(target, distance);
        }
    }

    @Override
    public void aiStep() {
        float facing = getYRot();
        super.aiStep();
        if (level().isClientSide() || !isAlive()) {
            return;
        }
        untilSmash--;
        if (jammedTicks > 0 && --jammedTicks == 0) {
            entityData.set(DATA_JAMMED, false);
        }
        LivingEntity target = getTarget();
        if (target != null && currentAttack() == null && !isOpen()) {
            // He has walked wherever his feet took him; now the shield goes back towards his enemy, but slowly.
            Vec3 to = target.position().subtract(position());
            facing = Mth.approachDegrees(facing, (float) Math.toDegrees(Mth.atan2(-to.x, to.z)), TURN);
            setYRot(facing);
            setYHeadRot(facing);
            yBodyRot = facing;
        }
    }

    @Override
    protected FighterSounds sounds() {
        return BinderSounds.GUARD;
    }
}
