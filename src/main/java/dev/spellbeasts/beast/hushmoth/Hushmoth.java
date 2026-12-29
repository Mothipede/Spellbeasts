package dev.spellbeasts.beast.hushmoth;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.WarningParticles;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Sneaks up behind a player and freezes the moment somebody looks at it. Not for long: whoever stares at it to the end gets its
 * needle or a cloud of scales. Then it falls to dust, and comes back out of sight behind someone. As dust it can't be seen, hit
 * or bumped into.
 */
public final class Hushmoth extends BeastEntity {
    static final Attack DUST_KISS = new Attack("dust_kiss", 20, 3, 16, 2.5F, 18);
    /** The active ticks are those of the cloud. The moth itself is gone as soon as they begin. */
    static final Attack SCALE_CLOUD = new Attack("scale_cloud", 14, 40, 0, 2.5F, 5);
    /** Straight at whoever stares at it. */
    static final Attack NEEDLE = new Attack("needle", 14, 8, 12, 7.5F, 14);
    /** Rare: a beat of its wings that throws back everyone before it and takes their light. */
    static final Attack GALE = new Attack("gale", 18, 6, 18, 7, 11);
    /** Rare: lets two false moths out of its wings. Theirs bite. */
    static final Attack BROOD = new Attack("brood", 20, 2, 14, 0, 0);

    /** In blocks a tick. Much faster than a walking player, and only just slower than a sprinting one. */
    static final double SPEED = 0.255;
    /** How long it freezes at most, and how much of its health it can lose in that time before it tears itself away. */
    static final int FREEZE = 36;
    static final float FREEZE_LOSS = 1 / 3F;
    /** How long it is dust before it looks for a way back. */
    static final int DUST_TIME = 50;
    /** The collapse is over after this many ticks, and there is nothing left to see. */
    private static final int COLLAPSE = 10;
    /** So long nothing stops a new false moth, or both would freeze on the spot where they came from. */
    private static final int FLIT = 10;
    /** Below this level it leaves no cloud. */
    private static final int CLOUD_FROM_LEVEL = 3;

    /** How fast it shoots at someone, in blocks a tick. */
    private static final double NEEDLE_SPEED = 0.9;
    private static final double GALE_DEGREES = 80;
    /** What the kiss of a false moth of a rare one does, as a part of a real one. */
    private static final float FALSE_BITE = 1 / 3F;

    private static final double SEEN_RANGE = 24;
    private static final double SEEN_COS = Math.cos(Math.toRadians(35));
    /** The look may slip off it for this long, for example when a blow shakes it, before that counts as looking away. */
    private static final int GLANCE = 3;
    /** It comes back up to 12 blocks away. At the least distance there is still its rest and the wind-up before the kiss. */
    private static final double FAR = 13;
    private static final double NEAR = 2.5;
    /** Too far to fly after someone; it is quicker as dust. */
    private static final double TOO_FAR = 16;
    /** Directions from the target's face to try for a place behind it, best first. The last ones are for a back to a wall. */
    private static final float[] BEHIND = {180, 150, -150, 120, -120, 95, -95};
    private static final int NEVER = Integer.MAX_VALUE;

    private static final ParticleOptions DUST = new DustParticleOptions(0xC9C3D1, 1.4F);
    private static final EntityDataAccessor<Boolean> DATA_DUST =
            SynchedEntityData.defineId(Hushmoth.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_FALSE =
            SynchedEntityData.defineId(Hushmoth.class, EntityDataSerializers.BOOLEAN);

    /** The number of the player it hunts, or 0. The client can't tell otherwise. */
    private static final EntityDataAccessor<Integer> DATA_PREY =
            SynchedEntityData.defineId(Hushmoth.class, EntityDataSerializers.INT);

    /** How long it has been dust, on both sides. */
    private int dustTicks;
    /** The value of {@link #dustTicks} at which it takes shape again. */
    private int returnsAt;
    /** Whether a scale cloud hangs where it turned to dust. */
    private boolean leftCloud;
    /** Whether it was frozen a tick ago, to notice when that ends, whatever ended it. */
    private boolean wasFrozen;
    private int unseenTicks;
    private float healthWhenFrozen;
    /** Where it was in the last ticks, by tick number. A player's screen is always a little behind. */
    private final Vec3[] trail = new Vec3[16];
    private boolean leftFalseMoths;
    /** How often it has torn itself loose. It answers in turn, so that a player learns what comes. */
    private int outbursts;
    /** Where its needle points, up and down too. */
    private Vec3 needleWay = Vec3.ZERO;
    /** The real moth, if this is a false one. */
    private @Nullable Hushmoth original;

    public Hushmoth(EntityType<? extends Hushmoth> type, Level level) {
        super(type, level);
        moveControl = new FlyingMoveControl<>(this, 20, true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_DUST, false);
        builder.define(DATA_FALSE, false);
        builder.define(DATA_PREY, 0);
    }

    /** Whether it is dust right now. Works on both sides. */
    public boolean isDust() {
        return entityData.get(DATA_DUST);
    }

    /** How long it has been dust, in ticks. Works on both sides. */
    public int dustTicks() {
        return dustTicks;
    }

    /** Whether it is one of the copies that a weak or a rare moth leaves behind: one hit is enough, and it does no damage or little. */
    public boolean isFalseMoth() {
        return entityData.get(DATA_FALSE);
    }

    /** Whether the world falls silent for this player, because it hunts them right now. Works on both sides. */
    public boolean bringsSilenceTo(Player player) {
        return isAlive() && !isDust() && entityData.get(DATA_PREY) == player.getId();
    }

    // Flying

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
        navigation.setCanOpenDoors(false);
        navigation.setCanFloat(true);
        return navigation;
    }

    @Override
    public void travel(Vec3 input) {
        if (isAlive()) {
            travelFlying(input, getSpeed());
        } else {
            // It drops out of the air when it dies.
            super.travel(input);
        }
    }

    @Override
    protected void checkFallDamage(boolean onGround, BlockState state, BlockPos pos) {
    }

    @Override
    protected boolean omnidirectionalAirMover() {
        // Flying straight up counts as moving, for the animation.
        return true;
    }

    // Every tick

    @Override
    public void tick() {
        super.tick();
        dustTicks = isDust() ? dustTicks + 1 : 0;
        blocksBuilding = !isDust();
        trail[tickCount % trail.length] = centre();
        if (level().isClientSide() && !isDust() && tickCount % 4 == 0) {
            level().addParticle(ParticleTypes.WHITE_ASH, getRandomX(1.5), getY(0.7), getRandomZ(1.5), 0, 0, 0);
        }
    }

    @Override
    public void aiStep() {
        if (level() instanceof ServerLevel level && isAlive()) {
            if (isFalseMoth() && (original == null || !original.isAlive() || original.isRemoved())) {
                fallApart(level);
                discard();
                return;
            }
            entityData.set(DATA_PREY, getTarget() instanceof Player prey && !isHelper() ? prey.getId() : 0);
            // Before the attack goes on, so that a player who has turned round in time is safe.
            if (isDust()) {
                tickDust(level);
            } else if (!isHelper() && !isDistracted() && !(isFalseMoth() && tickCount < FLIT)) {
                tickWatched(level);
            }
        }
        super.aiStep();
    }

    // Being looked at

    /** Not while it eats, or nobody could ever watch it come to its bait. */
    private void tickWatched(ServerLevel level) {
        boolean seen = isSeen(level);
        if (wasFrozen && isOpen()) {
            unseenTicks = seen ? 0 : unseenTicks + 1;
            if (unseenTicks > GLANCE || getHealth() <= healthWhenFrozen - getMaxHealth() * FREEZE_LOSS) {
                close();
            }
        } else if (seen && open(FREEZE)) {
            wasFrozen = true;
            unseenTicks = 0;
            healthWhenFrozen = getHealth();
            setDeltaMovement(Vec3.ZERO);
        }
        if (wasFrozen && !isOpen()) {
            wasFrozen = false;
            Attack answer = isFalseMoth() ? null : outburst(seen);
            if (answer != null) {
                startAttack(answer);
            } else {
                turnToDust(level, false);
            }
        }
    }

    /**
     * What it does as it tears itself loose, or null to be gone at once.
     *
     * @param seen whether somebody still stares at it. Who has looked away in time is spared the needle
     */
    private @Nullable Attack outburst(boolean seen) {
        LivingEntity target = getTarget();
        boolean canHit = seen && target != null && distanceTo(target) < NEEDLE.reach() && hasLineOfSight(target);
        int turn = outbursts++;
        if (isRare() && turn % 2 == 0) {
            return canHit && turn % 4 == 0 ? GALE : BROOD;
        }
        boolean leavesCloud = beastLevel() >= CLOUD_FROM_LEVEL;
        // A rare one has only every other turn left for these two.
        boolean needleNext = (isRare() ? turn / 2 : turn) % 2 == 1 || !leavesCloud;
        return canHit && needleNext ? NEEDLE : leavesCloud ? SCALE_CLOUD : null;
    }

    private boolean isSeen(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            if (isWatcher(player) && (sees(level, player, centre()) || sees(level, player, shownTo(player)))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Where this player saw it when they sent the view we know: their screen is 3 ticks behind because the game smooths
     * movement, and then there is the way there and back.
     */
    private Vec3 shownTo(ServerPlayer player) {
        int late = Math.min(trail.length - 1, 3 + player.connection.latency() / 50);
        Vec3 then = trail[Math.floorMod(tickCount - late, trail.length)];
        return then == null ? centre() : then;
    }

    /** Whether any player has this point in view. */
    private static boolean isInView(ServerLevel level, Vec3 point) {
        return level.players().stream().anyMatch(player -> isWatcher(player) && sees(level, player, point));
    }

    private static boolean isWatcher(Player player) {
        return player.isAlive() && !player.isSpectator();
    }

    private static boolean sees(ServerLevel level, Player player, Vec3 point) {
        Vec3 eye = player.getEyePosition();
        Vec3 to = point.subtract(eye);
        // The cheap tests first. Most of the time nobody looks its way, and no line has to be traced.
        return to.lengthSqr() < SEEN_RANGE * SEEN_RANGE && to.normalize().dot(player.getLookAngle()) > SEEN_COS
                && level.clip(new ClipContext(eye, point, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player))
                        .getType() == HitResult.Type.MISS;
    }

    private Vec3 centre() {
        return getBoundingBox().getCenter();
    }

    // Dust

    private void turnToDust(ServerLevel level, boolean leaveCloud) {
        stopAttack();
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        // Flames would show where the dust is.
        clearFire();
        fallApart(level);
        if (isWeak() && !leftFalseMoths && !isFalseMoth()) {
            leftFalseMoths = true;
            addFalseMoth(level, 1);
            addFalseMoth(level, -1);
        }
        leftCloud = leaveCloud;
        dustTicks = 0;
        returnsAt = NEVER;
        entityData.set(DATA_DUST, true);
    }

    private void fallApart(ServerLevel level) {
        playSound(HushmothModule.BURST, 1, 1);
        level.sendParticles(DUST, getX(), getY(0.6), getZ(), 25, 0.5, 0.3, 0.5, 0.05);
    }

    private void tickDust(ServerLevel level) {
        if (leftCloud && dustTicks <= SCALE_CLOUD.active()) {
            tickCloud(level);
        }
        if (dustTicks >= returnsAt) {
            entityData.set(DATA_DUST, false);
            // Nobody may have "seen" it at the place it came from.
            Arrays.fill(trail, null);
        } else if (returnsAt == NEVER && dustTicks >= DUST_TIME - 5 && (dustTicks - DUST_TIME + 5) % 20 == 0) {
            List<ServerPlayer> prey = prey(level);
            boolean found = prey.stream().anyMatch(player -> comeBackBehind(level, player));
            if (!found) {
                setTarget(null);
            }
            // With nobody to get at it takes shape where it is, but never in view: that would only be a free blow.
            if (found || (prey.isEmpty() || dustTicks > DUST_TIME * 5) && !isInView(level, centre())) {
                // Not at once: the clients need a moment to move it there, and nobody should see it slide.
                returnsAt = dustTicks + 5;
            }
        }
    }

    /** The scales it shook off, which hang in the air where it was. It doesn't move while they do. */
    private void tickCloud(ServerLevel level) {
        if (dustTicks % 2 == 0) {
            WarningParticles.send(level, DUST, getX(), getY(0.5), getZ(), 8,
                    SCALE_CLOUD.reach() * 0.45, 0.5, SCALE_CLOUD.reach() * 0.45, 0);
        }
        // After 10 ticks and 30, so there is time to step out.
        if (dustTicks % 20 == 10) {
            nextStrike();
            strikeAround(position(), SCALE_CLOUD.reach(), SCALE_CLOUD);
        }
    }

    /** Everyone near enough to hunt, the best first: those whose back nobody covers, then the nearest. */
    private List<ServerPlayer> prey(ServerLevel level) {
        return level.players().stream()
                .filter(player -> !player.isCreative() && canAttack(player) && distanceToSqr(player) < SEEN_RANGE * SEEN_RANGE)
                .sorted(Comparator.comparing((ServerPlayer player) -> isCovered(level, player)).thenComparing(this::distanceToSqr))
                .toList();
    }

    /** Moves out of sight behind this player and hunts them. Returns false if there is no way to do that. */
    private boolean comeBackBehind(ServerLevel level, ServerPlayer player) {
        Vec3 place = hiddenPlace(level, player);
        // It has to get there like anyone else, so a closed door keeps it out.
        if (place == null || !canReach(player)) {
            return false;
        }
        setTarget(player);
        snapTo(place.x, place.y, place.z, player.getYHeadRot(), 0);
        setYBodyRot(getYRot());
        setYHeadRot(getYRot());
        return true;
    }

    private boolean isCovered(ServerLevel level, LivingEntity target) {
        Vec3 place = placeBehind(target);
        return place != null && isInView(level, place);
    }

    /** Somewhere behind the target from where it can fly straight up to it, or null if a few guesses find nothing. */
    private @Nullable Vec3 hiddenPlace(ServerLevel level, LivingEntity target) {
        Vec3 eye = target.getEyePosition();
        for (int guess = 0; guess < 10; guess++) {
            Vec3 away = Vec3.directionFromRotation(Mth.randomBetween(getRandom(), -20, 5),
                    target.getYHeadRot() + 180 + Mth.randomBetween(getRandom(), -75, 75));
            // As far as the way is free, so that it finds a place in a narrow cave too.
            Vec3 end = level.clip(new ClipContext(eye, eye.add(away.scale(FAR)), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, this)).getLocation();
            double distance = end.distanceTo(eye) - 1;
            Vec3 centre = eye.add(away.scale(distance));
            Vec3 place = centre.subtract(0, getBbHeight() / 2, 0);
            if (distance >= NEAR && level.noCollision(this, boxAt(place)) && !level.containsAnyLiquid(boxAt(place))
                    && !isInView(level, centre)) {
                return place;
            }
        }
        return null;
    }

    private AABB boxAt(Vec3 place) {
        return getDimensions(getPose()).makeBoundingBox(place);
    }

    @Override
    public boolean isInvisible() {
        return isDust() && dustTicks >= COLLAPSE || super.isInvisible();
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || isDust();
    }

    @Override
    public boolean isPickable() {
        return !isDust() && super.isPickable();
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return isDust() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        // Golems and pets leave dust alone.
        return !isDust() && super.canBeSeenAsEnemy();
    }

    @Override
    public boolean isPushable() {
        // Nobody should be able to shove it out of their own view.
        return false;
    }

    @Override
    protected void pushEntities() {
        // A moth moves nobody, least of all as dust.
    }

    // False moths

    /** @param side 1 or -1, which way it flits off */
    private void addFalseMoth(ServerLevel level, int side) {
        Hushmoth moth = HushmothModule.TYPE.entity().create(level, EntitySpawnReason.REINFORCEMENT);
        if (moth != null) {
            moth.original = this;
            moth.entityData.set(DATA_FALSE, true);
            moth.snapTo(getX(), getY(), getZ(), getYRot(), 0);
            moth.setBeastLevel(beastLevel());
            moth.setTarget(getTarget());
            moth.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1);
            moth.setHealth(1);
            moth.setDeltaMovement(Vec3.directionFromRotation(0, getYRot() + side * 90).scale(0.3));
            level.addFreshEntity(moth);
        }
    }

    @Override
    public boolean holdsPower() {
        return !isFalseMoth();
    }

    @Override
    public boolean shouldBeSaved() {
        return !isFalseMoth() && super.shouldBeSaved();
    }

    @Override
    public void die(DamageSource source) {
        if (isFalseMoth() && level() instanceof ServerLevel level) {
            // Nothing of it is real, so nothing of it drops.
            fallApart(level);
            discard();
            return;
        }
        setNoGravity(false);
        super.die(source);
    }

    // The fight

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        return distance < DUST_KISS.reach() && isBehind(target) && hasLineOfSight(target) ? DUST_KISS : null;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        LivingEntity target = getTarget();
        if (attack == NEEDLE) {
            tickNeedle(level, target, tick);
        } else if (attack == GALE) {
            tickGale(level, tick);
        } else if (attack == BROOD) {
            WarningParticles.send(level, DUST, getX(), getY(0.5), getZ(), 3, 0.4, 0.4, 0.4, 0);
            if (tick == BROOD.windUp()) {
                playSound(HushmothModule.BURST, 1, 0.8F);
                addFalseMoth(level, 1);
                addFalseMoth(level, -1);
            }
        } else if (attack == SCALE_CLOUD) {
            WarningParticles.send(level, DUST, getX(), getY(0.4), getZ(), 3, 0.6, 0.1, 0.6, 0);
            if (tick == attack.windUp()) {
                turnToDust(level, true);
            }
        } else if (target != null) {
            tickKiss(target, tick);
        }
        if ((attack == NEEDLE || attack == GALE || attack == BROOD) && tick == attack.length() - 1) {
            turnToDust(level, false);
        }
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == NEEDLE ? AIM_LOCK + distance / NEEDLE_SPEED : 0;
    }

    private void tickNeedle(ServerLevel level, @Nullable LivingEntity target, int tick) {
        if (tick < NEEDLE.windUp()) {
            setDeltaMovement(Vec3.ZERO);
            if (tick == NEEDLE.windUp() - AIM_LOCK && target != null) {
                // Its chest at theirs.
                double rise = target.getY(0.6) - getY(0.5);
                double way = Math.max(1, target.position().subtract(position()).horizontalDistance());
                needleWay = aim().add(0, Math.clamp(rise / way, -1, 1), 0).normalize();
            }
            if (tick == NEEDLE.windUp() - 2) {
                playSound(HushmothModule.NEEDLE, 1.2F, 1);
            }
        } else if (NEEDLE.isActive(tick)) {
            setDeltaMovement(needleWay.scale(NEEDLE_SPEED));
            // As far as it gets in this tick, or a player could stand between two steps.
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
                    getBoundingBox().inflate(0.2, 0, 0.2).expandTowards(getDeltaMovement()))) {
                strike(victim, NEEDLE);
            }
        } else {
            setDeltaMovement(getDeltaMovement().scale(0.5));
        }
    }

    private void tickGale(ServerLevel level, int tick) {
        setDeltaMovement(Vec3.ZERO);
        if (tick == 4 || tick == 11) {
            playSound(HushmothModule.GALE, 0.6F, 1.3F);
        }
        if (tick == GALE.windUp()) {
            playSound(HushmothModule.GALE, 1.5F, 0.8F);
            for (int i = 1; i <= GALE.reach(); i++) {
                Vec3 at = getBoundingBox().getCenter().add(aim().scale(i));
                WarningParticles.send(level, DUST, at.x, at.y, at.z, 6 + 2 * i, i * 0.35, 0.5, i * 0.35, 0);
            }
        }
        if (GALE.isActive(tick)) {
            strikeInFront(GALE, (float) GALE_DEGREES);
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == GALE) {
            toss(victim, aim(), 1);
            if (victim instanceof Player) {
                victim.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60), this);
            }
        }
    }

    @Override
    protected float damageOf(Attack attack) {
        return super.damageOf(attack) * (isFalseMoth() ? FALSE_BITE : 1);
    }

    private void tickKiss(LivingEntity target, int tick) {
        if (tick == 2 || tick == 12) {
            playSound(HushmothModule.HEARTBEAT, 1, 1);
        }
        if (tick < DUST_KISS.windUp() - AIM_LOCK) {
            // It stays behind a walking player, until its aim is fixed.
            Vec3 place = placeBehind(target);
            if (place != null) {
                Vec3 to = place.subtract(position());
                setDeltaMovement(to.lengthSqr() > SPEED * SPEED ? to.normalize().scale(SPEED) : to);
            }
        } else if (DUST_KISS.isActive(tick)) {
            dash(0.3);
            // On the last of the three ticks: whoever turned round in time gets that long for the news to arrive.
            if (tick == DUST_KISS.windUp() + DUST_KISS.active() - 1 && canKiss(target)) {
                kiss(target);
            }
        }
    }

    private boolean canKiss(LivingEntity target) {
        Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
        return isBehind(target) && hasLineOfSight(target) && to.length() < DUST_KISS.reach() + target.getBbWidth() / 2
                && Math.abs(target.getEyeY() - getEyeY()) < 2 && to.normalize().dot(aim()) > SEEN_COS;
    }

    /** A false moth only takes the light away, unless it came from a rare one. */
    private void kiss(LivingEntity target) {
        boolean isHarmless = isFalseMoth() && (original == null || !original.isRare());
        if ((isHarmless || strike(target, DUST_KISS)) && target instanceof Player) {
            target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40), this);
        }
    }

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (distance > TOO_FAR && !isHelper() && level() instanceof ServerLevel level) {
            turnToDust(level, false);
            return;
        }
        Vec3 place = placeBehind(target);
        if (place == null) {
            return;
        }
        if (position().distanceToSqr(place) < 9 && hasLineOfSight(target)) {
            // Close by, straight there: a path is only as exact as the blocks.
            getNavigation().stop();
            getMoveControl().setWantedPosition(place.x, place.y, place.z, 1);
        } else if (tickCount % 5 == 0) {
            getNavigation().moveTo(place.x, place.y, place.z, 1);
        }
    }

    @Override
    protected boolean canReach(LivingEntity target) {
        return placeBehind(target) != null && super.canReach(target);
    }

    /** Whether it is out of the corner of the target's eye. */
    private boolean isBehind(LivingEntity target) {
        Vec3 to = position().subtract(target.position()).multiply(1, 0, 1).normalize();
        return to.dot(Vec3.directionFromRotation(0, target.getYHeadRot())) < 0.2;
    }

    /** The free place at the back of the target's head, or as near to that as walls allow; null if there is none. */
    private @Nullable Vec3 placeBehind(LivingEntity target) {
        for (float turn : BEHIND) {
            Vec3 place = target.position().add(Vec3.directionFromRotation(0, target.getYHeadRot() + turn).scale(1.6))
                    .add(0, Math.max(0, target.getEyeHeight() - 0.9), 0);
            if (level().noBlockCollision(this, boxAt(place))) {
                return place;
            }
        }
        return null;
    }

    /** From a book it hides its owner: every 4 seconds the nearest hostile mob forgets them. */
    @Override
    protected void tickHelping(ServerLevel level, ServerPlayer owner) {
        if (tickCount % 80 == 0) {
            Targets.hostilesNear(level, owner.position(), 12).stream()
                    .filter(mob -> mob instanceof Mob hostile && Forgetting.forget(hostile, owner, 60))
                    .findFirst().ifPresent(mob -> playSound(HushmothModule.BURST, 0.4F, 1.2F));
        }
    }

    // Sounds. It has no voice, only what a soft body makes when it is hit.

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return HushmothModule.HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return HushmothModule.DEATH;
    }
}
