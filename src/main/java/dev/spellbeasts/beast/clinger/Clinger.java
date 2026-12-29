package dev.spellbeasts.beast.clinger;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.util.WarningParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * An empty coat that jumps on people's backs and squeezes. The one it holds can't hit it, but can knock it off by jumping
 * against a wall or into water, and everyone else can hit it.
 *
 * <p>It doesn't ride its host the way mobs ride horses, because the game can't let anything ride a player. Both sides put
 * it on the host's back every tick instead.
 */
public final class Clinger extends BeastEntity {
    static final Attack DROP = new Attack("drop", 16, 15, 20, 3, 2.5F);
    static final Attack LEAP = new Attack("leap", 18, 12, 20, 9, 2.5F);
    static final Attack ARM_LASH = new Attack("arm_lash", 12, 4, 14, 3.5F, 5);
    /** Holding on. As long as it lasts at most; the first squeeze comes at the end of the wind-up. */
    static final Attack CLING = new Attack("cling", 27, 173, 0, 0, 2.5F);

    /** Blocks a tick. */
    private static final double LEAP_SPEED = 0.9;
    private static final double CLIMB_SPEED = 0.6;
    /** Along the ceiling. A little faster than someone who sprints below. */
    private static final double HANGING_SPEED = 0.35;
    /** On average, from letting go to the head of its target. */
    private static final double FALL_SPEED = 0.8;

    private static final int SQUEEZE_EVERY = 30;
    /** Too short for the jump that brought the host into its arms to count as an escape. */
    private static final int FIRM_GRIP = 5;
    private static final int OPEN = 60;
    private static final int REST_AFTER_CLING = 60;

    /** How far over the target's feet a ceiling has to be: room for both of them, and near enough to be seen. */
    private static final double LOWEST_CEILING = 4;
    private static final double HIGHEST_CEILING = 9;
    /** It gives up if it isn't at the ceiling after this long. */
    private static final int CLIMB = 30;

    /** The entity id of the creature it holds; 0 for none. Not saved, so it never comes back from disk holding someone. */
    private static final EntityDataAccessor<Integer> DATA_HOST =
            SynchedEntityData.defineId(Clinger.class, EntityDataSerializers.INT);

    /** The place at the ceiling that it jumps up to or hangs from, or null. */
    private @Nullable Vec3 perch;
    private int climbTicks;
    /** Whether its last attack was a lash. Then it jumps next, however close the target is. */
    private boolean lashed;

    public Clinger(EntityType<? extends Clinger> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_HOST, 0);
    }

    // Holding on

    private boolean isClinging() {
        return entityData.get(DATA_HOST) != 0;
    }

    /** Whom it holds, or null. Works on both sides. Also null when the host has left this world or logged out. */
    public @Nullable LivingEntity host() {
        return isClinging() && level().getEntity(entityData.get(DATA_HOST)) instanceof LivingEntity host ? host : null;
    }

    /** Where it is on a host who stands here: against the back, with its arms at the shoulders. */
    public static Vec3 onBackOf(LivingEntity host, Vec3 hostPos, float hostYaw) {
        return hostPos.add(Vec3.directionFromRotation(0, hostYaw).scale(-host.getBbWidth() / 2 - 0.02))
                .add(0, Math.max(0, host.getBbHeight() - 1.55), 0);
    }

    private void stickTo(LivingEntity host) {
        setPos(onBackOf(host, host.position(), host.yBodyRot));
        setDeltaMovement(Vec3.ZERO);
        setYRot(host.yBodyRot);
        setYHeadRot(host.yBodyRot);
        yBodyRot = host.yBodyRot;
    }

    /** One on a back is enough. */
    private boolean canCling(LivingEntity victim) {
        return level().getEntitiesOfClass(Clinger.class, victim.getBoundingBox().inflate(1), other -> other.host() == victim).isEmpty();
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == CLING) {
            playSound(ClingerModule.CREAK, 0.8F, 0.8F);
        } else if (attack != ARM_LASH && victim.isAlive() && canCling(victim)) {
            entityData.set(DATA_HOST, victim.getId());
            startAttack(CLING);
            playSound(ClingerModule.CREAK, 1, 1.2F);
            if (victim instanceof ServerPlayer player) {
                player.sendOverlayMessage(Component.translatable("spellbeasts.clinger.on_your_back"));
            }
        }
    }

    private void tickCling(ServerLevel level, int tick) {
        LivingEntity host = host();
        if (host == null || !canAttack(host)) {
            stopAttack();
            return;
        }
        stickTo(host);
        boolean crushed = host.horizontalCollision && !host.onGround();
        if (tick >= FIRM_GRIP && (crushed || host.isInWater())) {
            level.sendParticles(ParticleTypes.POOF, getX(), getY(0.6), getZ(), 8, 0.3, 0.3, 0.3, 0.02);
            if (!open(OPEN)) {
                // It was open a moment ago. It still has to let go.
                stopAttack();
            }
        } else if (tick % SQUEEZE_EVERY == CLING.windUp()) {
            nextStrike();
            // Not with its body's centre, which can be in the wall that the host leans on.
            strike(host, CLING, strikeSource());
        }
    }

    /** Runs as soon as the hold is over, for whatever reason. */
    private void getOff() {
        LivingEntity host = host();
        entityData.set(DATA_HOST, 0);
        noPhysics = false;
        if (host != null && !level().noCollision(this)) {
            // The host's back was in a wall, but where the host stands there is room.
            setPos(host.position());
        }
        setDeltaMovement(Vec3.directionFromRotation(0, getYRot()).scale(-0.3).add(0, 0.2, 0));
    }

    @Override
    public void tick() {
        if (level() instanceof ServerLevel) {
            if (isClinging() && (!isAlive() || currentAttack() != CLING)) {
                getOff();
            }
            climbTicks--;
            if (!isGoingToDrop()) {
                perch = null;
            }
        }
        noPhysics = isClinging();
        super.tick();
        if (level().isClientSide() && host() instanceof LivingEntity host) {
            // The host moves smoothly here, so it must not wait for the next packet.
            stickTo(host);
        }
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return isClinging() && source.getEntity() == host() || super.isInvulnerableTo(level, source);
    }

    /** The host's eyes are inside its box. Without this they could aim at nothing else. */
    @Override
    public boolean canBePickedFromInside() {
        return !isClinging();
    }

    @Override
    public boolean isPushable() {
        return !isClinging() && super.isPushable();
    }

    @Override
    protected void pushEntities() {
        if (!isClinging()) {
            super.pushEntities();
        }
    }

    @Override
    public boolean isNoGravity() {
        return isClinging() || perch != null || super.isNoGravity();
    }

    // Fighting

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (perch != null) {
            return climbToPerch(perch) ? DROP : null;
        }
        if (!hasLineOfSight(target)) {
            return null;
        }
        boolean canCling = canCling(target);
        // Not at its full reach: someone who moves is a step further away by the time the arm comes down.
        if (distance < ARM_LASH.reach() - 1 && !isWeak() && !(lashed && canCling)) {
            lashed = true;
            return ARM_LASH;
        }
        if (distance > LEAP.reach() || !canCling || !onGround()) {
            return null;
        }
        lashed = false;
        perch = isWeak() ? null : findPerch(target);
        if (perch == null) {
            return LEAP;
        }
        climbTicks = CLIMB;
        getNavigation().stop();
        playSound(ClingerModule.CREAK, 0.8F, 1.2F);
        return null;
    }

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (perch == null) {
            super.moveInFight(target, distance);
        }
    }

    @Override
    protected int restAfter(Attack attack) {
        if (attack == CLING) {
            return REST_AFTER_CLING;
        }
        // When it is weak it does nothing but leap, and a leap takes 50 ticks as it is.
        return isWeak() ? 0 : super.restAfter(attack);
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == LEAP ? AIM_LOCK + distance / LEAP_SPEED : attack == ARM_LASH ? AIM_LOCK : 0;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == CLING) {
            tickCling(level, tick);
        } else if (attack == ARM_LASH) {
            if (attack.isActive(tick)) {
                strikeInFront(attack, 60);
            }
        } else if (attack == LEAP) {
            tickLeap(level, tick);
        } else {
            tickDrop(level, tick);
        }
    }

    private void tickLeap(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(ClingerModule.CREAK, 1, 0.9F);
        } else if (tick == LEAP.windUp()) {
            setDeltaMovement(getDeltaMovement().add(0, 0.42, 0));
        }
        if (LEAP.isActive(tick)) {
            dash(LEAP_SPEED);
            grab(level, LEAP);
        }
    }

    /** Strikes whom it touches in the air. {@link #onStrike} holds on to the first. */
    private void grab(ServerLevel level, Attack attack) {
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.3))) {
            strike(victim, attack);
            if (currentAttack() != attack) {
                return;
            }
        }
    }

    @Override
    protected void blockedByItem(LivingEntity defender, DamageSource source, float damage, boolean fullyBlocked) {
        super.blockedByItem(defender, source, damage, fullyBlocked);
        if (currentAttack() == LEAP) {
            stopAttack();
            setDeltaMovement(aim().scale(-0.4).add(0, 0.2, 0));
        }
    }

    // From above

    /** The place at the ceiling over where the target will be by then, or null if there is no ceiling, or no way up. */
    private @Nullable Vec3 findPerch(LivingEntity target) {
        Vec3 head = ahead(target, distanceTo(target) / CLIMB_SPEED).add(0, target.getEyeHeight(), 0);
        BlockHitResult ceiling = clip(head, new Vec3(head.x, target.getY() + HIGHEST_CEILING, head.z));
        double y = ceiling.getLocation().y;
        if (ceiling.getType() == HitResult.Type.MISS || y - target.getY() < LOWEST_CEILING) {
            return null;
        }
        Vec3 found = new Vec3(head.x, y - getBbHeight() - 0.05, head.z);
        boolean fits = level().noCollision(this, getDimensions(getPose()).makeBoundingBox(found));
        return fits && clip(getEyePosition(), found.add(0, getEyeHeight(), 0)).getType() == HitResult.Type.MISS ? found : null;
    }

    private BlockHitResult clip(Vec3 from, Vec3 to) {
        return level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
    }

    /** Moves it one tick closer. @return whether it has arrived */
    private boolean climbToPerch(Vec3 perch) {
        Vec3 to = perch.subtract(position());
        setDeltaMovement(to.normalize().scale(Math.min(CLIMB_SPEED, to.length())));
        return to.length() < 0.7;
    }

    /** Whether it is still on its way up, or hangs there. */
    private boolean isGoingToDrop() {
        return isAlive() && !isOpen() && getTarget() != null
                && (currentAttack() == DROP || currentAttack() == null && climbTicks > 0);
    }

    private void tickDrop(ServerLevel level, int tick) {
        if (tick < DROP.windUp()) {
            hang(level, tick);
            return;
        }
        if (tick == DROP.windUp()) {
            perch = null;
            setDeltaMovement(0, -0.6, 0);
        }
        // Once it has landed it is too late to walk into its arms.
        if (DROP.isActive(tick) && !onGround()) {
            grab(level, DROP);
        }
    }

    /** Keeps ahead of the target along the ceiling until shortly before it lets go. Dust and a creak give it away. */
    private void hang(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(ClingerModule.CREAK, 1.2F, 0.7F);
        }
        Vec3 step = Vec3.ZERO;
        LivingEntity target = getTarget();
        if (target != null && tick < DROP.windUp() - AIM_LOCK) {
            double fall = Math.max(0, getY() - target.getY() - target.getBbHeight()) / FALL_SPEED;
            Vec3 to = ahead(target, DROP.windUp() - tick + fall).subtract(position()).multiply(1, 0, 1);
            step = to.normalize().scale(Math.min(HANGING_SPEED, to.length()));
        }
        // It needs something to hold on to there as well.
        boolean hasCeiling = !level.noCollision(this, getBoundingBox().move(step.x, 0.3, step.z));
        setDeltaMovement(hasCeiling ? step : Vec3.ZERO);
        BlockPos above = BlockPos.containing(getX(), getBoundingBox().maxY + 0.3, getZ());
        BlockState ceiling = level.getBlockState(above);
        if (tick % 2 == 0 && !ceiling.isAir()) {
            WarningParticles.send(level, new BlockParticleOption(ParticleTypes.FALLING_DUST, ceiling),
                    getX(), getY(), getZ(), 6, 0.35, 0.1, 0.35, 0);
        }
    }

    // Climbing

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WallClimberNavigation(this, level);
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
        playSound(ClingerModule.STEP, 0.3F, 1);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ClingerModule.HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ClingerModule.DEATH;
    }
}
