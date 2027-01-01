package dev.spellbeasts.beast.hushmoth;

import dev.spellbeasts.beast.GroundMark;
import java.util.ArrayList;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.util.WarningParticles;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Sneaks up behind a player and freezes the moment somebody looks at it. Not for long: whoever stares at it to the end gets its
 * needle, a cloud of scales, or a mirage: its dust takes its shape, and a ring of moths closes round you. Then it falls to dust,
 * and comes back out of sight behind someone. As dust it can't be seen, hit or bumped into.
 *
 * <p>A rare one has flown into too many flames. Its wings still smoulder, so what falls from them is embers, and they burn.
 */
public final class Hushmoth extends BeastEntity {
    static final Attack DUST_KISS = new Attack("dust_kiss", 20, 3, 16, 2.5F, 18);
    /** The active ticks are those of the cloud. The moth itself is gone as soon as they begin. */
    static final Attack SCALE_CLOUD = new Attack("scale_cloud", 14, 40, 0, 2.5F, 5);
    /** Straight at whoever stares at it. */
    static final Attack NEEDLE = new Attack("needle", 14, 8, 12, 7.5F, 14);
    /** It whirls up its dust, which takes its shape. {@link #CIRCLE} follows. */
    static final Attack MIRAGE = new Attack("mirage", 16, 0, 0, 10, 0);
    /**
     * It and its images fly round their prey, and at the end all of them shoot at it with {@link #NEEDLE}. The wind-up is the
     * time to find the real one. The recovery is only for one that was struck: it sags.
     */
    static final Attack CIRCLE = new Attack("circle", 44, 0, 22, 0, 0);
    /** A beat of its wings that throws back everyone before it. Those of a rare one smoulder, and set them on fire. */
    static final Attack GALE = new Attack("gale", 18, 6, 18, 7, 11);
    /** It beats its wings high up, and clouds of scales come down where its target will be. */
    static final Attack SCALE_RAIN = new Attack("scale_rain", 20, 42, 12, 14, 7);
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

    // Mirage
    private static final int IMAGES = 3;
    /** So near that a step is enough to strike one of them. */
    private static final double RING = 3.4;
    /** Degrees they fly round in a tick, and blocks the ring follows its prey: slower than a walk, so that nobody is stuck in it. */
    private static final float CIRCLING = 4;
    private static final double RING_FOLLOWS = 0.1;
    /** How fast each of them flies to its place in the ring, in blocks a tick. */
    private static final double TO_ITS_PLACE = 0.5;
    /** An image that is struck bursts in the face of whoever stands this near. */
    private static final double IN_THE_FACE = 4;

    // Scale rain
    private static final int FALLS = 4;
    private static final int FALLS_EVERY = 9;
    /** From the mark on the ground until the scales are down. */
    private static final int FALLS_IN = 14;
    private static final double FALL_RADIUS = 1.6;
    private static final double FALLS_FROM = 4;

    private static final int GALE_BURNS = 3;
    private static final int CLOUD_BURNS = 2;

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
    /** What falls from singed wings glows for a moment and goes out. */
    private static final ParticleOptions EMBERS = new DustColorTransitionOptions(0xF08A2C, 0x3A302C, 1.4F);
    /** The same, but it drops to the ground. */
    private static final ParticleOptions FALLING = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.DIORITE.defaultBlockState());
    private static final ParticleOptions FALLING_EMBERS =
            new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.CONCRETE_POWDER.orange().defaultBlockState());
    private static final EntityDataAccessor<Boolean> DATA_DUST =
            SynchedEntityData.defineId(Hushmoth.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_FALSE =
            SynchedEntityData.defineId(Hushmoth.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_IMAGE =
            SynchedEntityData.defineId(Hushmoth.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDataAccessor<Boolean> DATA_COPY_OF_RARE =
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
    /** Where its needle points, up and down too. */
    private Vec3 needleWay = Vec3.ZERO;
    /** Where the scales of {@link #SCALE_RAIN} come down, one after the other. */
    private final List<Vec3> falls = new ArrayList<>();
    /** The middle of the ring of a mirage, and its own place in it in degrees. */
    private Vec3 ring = Vec3.ZERO;
    private float ringAngle;
    private float healthInMirage;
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
        builder.define(DATA_IMAGE, false);
        builder.define(DATA_COPY_OF_RARE, false);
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

    /**
     * Whether it is only dust in the shape of a moth, in a ring of others: a false moth that looks like the real one. No dust
     * falls from it, and it throws no shadow. Works on both sides.
     */
    public boolean isImage() {
        return entityData.get(DATA_IMAGE);
    }

    /** Whether a rare one made this copy, so that it has to look like that. It isn't rare itself. Works on both sides. */
    public boolean isCopyOfRare() {
        return entityData.get(DATA_COPY_OF_RARE);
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
        if (level().isClientSide() && isAlive() && !isDust() && !isFalseMoth()) {
            shedDust();
        }
    }

    /** Dust falls from its wings with every beat, and pours off them when it attacks. It tells the real one from its images. */
    private void shedDust() {
        Attack attack = shownAttack();
        if (tickCount % (attack == null ? 3 : 1) == 0) {
            ParticleOptions dust = isRare() ? FALLING_EMBERS : FALLING;
            WarningParticles.add(level(), dust, getRandomX(1.4), getY(0.3 + 0.5 * random.nextDouble()), getRandomZ(1.4), 0, 0, 0);
            if (isRare() && attack != null && tickCount % 3 == 0) {
                WarningParticles.add(level(), ParticleTypes.SMALL_FLAME, getRandomX(1.4), getY(0.5), getRandomZ(1.4), 0, 0.02, 0);
            }
        }
    }

    /** The dust of its wings, as a cloud that hangs in the air. */
    private ParticleOptions dust() {
        return isRare() || original != null && original.isRare() ? EMBERS : DUST;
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
            } else if (!isHelper() && !isDistracted() && !(isFalseMoth() && tickCount < FLIT) && isOnTheProwl()) {
                tickWatched(level);
            }
        }
        super.aiStep();
    }

    // Being looked at

    /** Once it has torn itself loose, no look stops what it does then. It only gets caught out on the prowl. */
    private boolean isOnTheProwl() {
        return !isImage() && (currentAttack() == null || currentAttack() == DUST_KISS);
    }

    /** Not while it eats, or nobody could ever watch it come to its bait. */
    private void tickWatched(ServerLevel level) {
        boolean seen = isSeen(level);
        if (wasFrozen && isOpen()) {
            unseenTicks = seen ? 0 : unseenTicks + 1;
            if (unseenTicks > GLANCE || getHealth() <= healthWhenFrozen - getMaxHealth() * FREEZE_LOSS) {
                close();
            }
        } else if (seen && isBoss()) {
            if (hasRested() && !isOpen()) {
                tearLoose(level, true);
            }
        } else if (seen && open(FREEZE)) {
            wasFrozen = true;
            unseenTicks = 0;
            healthWhenFrozen = getHealth();
            setDeltaMovement(Vec3.ZERO);
        }
        if (wasFrozen && !isOpen()) {
            wasFrozen = false;
            tearLoose(level, seen);
        }
    }

    /** It answers whoever has looked at it. A boss does so as soon as it has rested, because no look freezes it. */
    private void tearLoose(ServerLevel level, boolean seen) {
        Attack answer = isFalseMoth() ? null : outburst(seen);
        if (answer != null) {
            startAttack(answer);
        } else {
            turnToDust(level, false);
        }
    }

    /**
     * What it does as it tears itself loose, or null to be gone at once.
     *
     * @param seen whether somebody still stares at it. Who has looked away in time is spared the needle
     */
    private @Nullable Attack outburst(boolean seen) {
        if (seen && getTarget() == null && level() instanceof ServerLevel level) {
            // It may have lost sight of whoever it hunted. Whoever stares at it now gets the answer.
            level.players().stream()
                    .filter(player -> isWatcher(player) && !player.isCreative() && canAttack(player) && sees(level, player, centre()))
                    .min(Comparator.comparingDouble(this::distanceToSqr))
                    .ifPresent(this::setTarget);
        }
        LivingEntity target = getTarget();
        boolean canHit = seen && target != null && distanceTo(target) < NEEDLE.reach() && hasLineOfSight(target);
        boolean leavesCloud = beastLevel() >= CLOUD_FROM_LEVEL;
        boolean canCircle = leavesCloud && target != null && distanceTo(target) < MIRAGE.reach() && hasLineOfSight(target);
        // The cloud comes first, and the mirage only once one has met the real one.
        return choose()
                .add(canHit && (lastAttack() != null || !leavesCloud), NEEDLE, 4)
                .add(leavesCloud, SCALE_CLOUD, canHit ? 3 : 2)
                .add(canCircle && lastAttack() != null && lastAttack() != NEEDLE, MIRAGE, 4)
                .add(canHit && lastAttack() != null, GALE, 4)
                .add(leavesCloud && target != null && lastAttack() != null && distanceTo(target) < SCALE_RAIN.reach(), SCALE_RAIN, 4)
                .add(isRare() && lastAttack() != null, BROOD, 4)
                .pick();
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
        level.sendParticles(dust(), getX(), getY(0.6), getZ(), 25, 0.5, 0.3, 0.5, 0.05);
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
            double wide = SCALE_CLOUD.reach() * 0.45;
            WarningParticles.send(level, dust(), getX(), getY(0.5), getZ(), 8, wide, 0.5, wide, 0);
            if (isRare()) {
                WarningParticles.send(level, ParticleTypes.SMALL_FLAME, getX(), getY(0.5), getZ(), 3, wide, 0.5, wide, 0.005);
            }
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
        Hushmoth moth = falseMoth(level);
        if (moth != null) {
            moth.setDeltaMovement(Vec3.directionFromRotation(0, getYRot() + side * 90).scale(0.3));
            level.addFreshEntity(moth);
        }
    }

    /** A copy of it with one health, in the same place. */
    private @Nullable Hushmoth falseMoth(ServerLevel level) {
        Hushmoth moth = HushmothModule.TYPE.entity().create(level, EntitySpawnReason.REINFORCEMENT);
        if (moth != null) {
            moth.original = this;
            moth.entityData.set(DATA_FALSE, true);
            moth.snapTo(getX(), getY(), getZ(), getYRot(), 0);
            moth.setBeastLevel(beastLevel());
            moth.setSecondSkin(showsSecondSkin());
            moth.entityData.set(DATA_COPY_OF_RARE, isRare());
            moth.getAttribute(Attributes.SCALE).setBaseValue(getAttributeBaseValue(Attributes.SCALE));
            moth.setTarget(getTarget());
            moth.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1);
            moth.setHealth(1);
        }
        return moth;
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
            if (isImage() && source.getEntity() instanceof Player player && distanceTo(player) < IN_THE_FACE) {
                // Who strikes at all of them at once loses sight of the real one.
                blind(player, 30);
            }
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
        } else if (attack == SCALE_RAIN) {
            tickRain(level, target, tick);
        } else if (attack == MIRAGE) {
            tickMirage(level, tick);
        } else if (attack == CIRCLE) {
            tickCircle(level, target, tick);
        } else if (attack == BROOD) {
            WarningParticles.send(level, dust(), getX(), getY(0.5), getZ(), 3, 0.4, 0.4, 0.4, 0);
            if (tick == BROOD.windUp()) {
                playSound(HushmothModule.BURST, 1, 0.8F);
                addFalseMoth(level, 1);
                addFalseMoth(level, -1);
            }
        } else if (attack == SCALE_CLOUD) {
            WarningParticles.send(level, dust(), getX(), getY(0.4), getZ(), 3, 0.6, 0.1, 0.6, 0);
            if (tick == attack.windUp()) {
                turnToDust(level, true);
            }
        } else if (target != null) {
            tickKiss(target, tick);
        }
        boolean isAnswer = attack == NEEDLE || attack == GALE || attack == SCALE_RAIN || attack == BROOD || attack == CIRCLE;
        // Not if it has just gone on to another one.
        if (isAnswer && currentAttack() == attack && tick == attack.length() - 1) {
            if (isImage()) {
                fallApart(level);
                discard();
            } else {
                turnToDust(level, false);
            }
        }
    }

    // The mirage

    /** It spins, and its dust whirls round it, wider and wider, until nobody can see which of the moths in it is the real one. */
    private void tickMirage(ServerLevel level, int tick) {
        setDeltaMovement(Vec3.ZERO);
        for (int arm = 0; arm < 3; arm++) {
            Vec3 way = Vec3.directionFromRotation(0, tick * 35 + arm * 120).scale(0.4 + tick * 0.08);
            WarningParticles.send(level, dust(), getX() + way.x, getY(0.2 + 0.04 * tick), getZ() + way.z, 2, 0.1, 0.2, 0.1, 0);
        }
        if (tick % 5 == 0) {
            playSound(HushmothModule.GALE, 0.5F, 1.4F);
        }
        LivingEntity target = getTarget();
        if (tick < MIRAGE.windUp() - 1 || target == null) {
            return;
        }
        fallApart(level);
        float first = getRandom().nextInt(IMAGES + 1) * 360F / (IMAGES + 1);
        joinRing(target, first);
        for (int i = 1; i <= IMAGES; i++) {
            Hushmoth image = falseMoth(level);
            if (image != null) {
                image.entityData.set(DATA_IMAGE, true);
                level.addFreshEntity(image);
                image.joinRing(target, first + i * 360F / (IMAGES + 1));
            }
        }
    }

    private void joinRing(LivingEntity target, float angle) {
        ring = target.position();
        ringAngle = angle;
        // As a part of all it has, because more players coming near give it more.
        healthInMirage = getHealth() / getMaxHealth();
        startAttack(CIRCLE);
    }

    /** Round and round, then all at once they stop and point their needles. Strike the real one, and all of it falls apart. */
    private void tickCircle(ServerLevel level, @Nullable LivingEntity target, int tick) {
        if (tick >= CIRCLE.windUp()) {
            setDeltaMovement(getDeltaMovement().multiply(0.5, 0, 0.5).add(0, -0.03, 0));
            return;
        }
        if (target == null) {
            stopAttack();
            turnToDust(level, false);
            return;
        }
        if (getHealth() / getMaxHealth() < healthInMirage) {
            playSound(HushmothModule.HURT, 1.2F, 0.7F);
            level.getEntitiesOfClass(Hushmoth.class, getBoundingBox().inflate(4 * RING), moth -> moth.original == this && moth.isImage())
                    .forEach(image -> {
                        image.fallApart(level);
                        image.discard();
                    });
            endEarly();
            return;
        }
        Vec3 lag = target.position().subtract(ring);
        ring = ring.add(lag.length() > RING_FOLLOWS ? lag.normalize().scale(RING_FOLLOWS) : lag);
        ringAngle += CIRCLING;
        Vec3 place = ring.add(Vec3.directionFromRotation(0, ringAngle).scale(RING)).add(0, Math.max(0, target.getEyeHeight() - 0.9), 0);
        Vec3 to = place.subtract(position());
        setDeltaMovement(to.length() > TO_ITS_PLACE ? to.normalize().scale(TO_ITS_PLACE) : to);
        if (tick % 10 == 0) {
            playSound(HushmothModule.GALE, 0.3F, 1.5F);
        }
        if (tick == CIRCLE.windUp() - 1) {
            startAttack(NEEDLE);
        }
    }

    /** Dust in the eyes. */
    private void blind(LivingEntity victim, int ticks) {
        if (level() instanceof ServerLevel level && victim instanceof Player) {
            victim.addEffect(new MobEffectInstance(MobEffects.DARKNESS, ticks), this);
            Vec3 face = victim.getEyePosition().add(victim.getLookAngle().scale(0.6));
            level.sendParticles(dust(), face.x, face.y, face.z, 12, 0.25, 0.2, 0.25, 0);
        }
    }

    /** One that was struck in its mirage is as helpless as one that has been caught. */
    @Override
    protected float damageTaken(DamageSource source, float amount) {
        boolean sags = currentAttack() == CIRCLE && attackTicks() > CIRCLE.windUp();
        return super.damageTaken(source, amount) * (sags ? 2 : 1);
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
                if (!isHarmless()) {
                    strike(victim, NEEDLE);
                } else if (mayStrike(victim)) {
                    blind(victim, 20);
                }
            }
        } else {
            setDeltaMovement(getDeltaMovement().scale(0.5));
        }
    }

    /** Each mark lies where its target will be if it just goes on, so whoever turns at every mark stays clean. */
    private void tickRain(ServerLevel level, @Nullable LivingEntity target, int tick) {
        setDeltaMovement(Vec3.ZERO);
        WarningParticles.send(level, dust(), getX(), getY(1), getZ(), 3, 0.6, 0.2, 0.6, 0.02);
        int since = tick - SCALE_RAIN.windUp();
        if (tick == 0) {
            falls.clear();
        }
        if (since >= 0 && since % FALLS_EVERY == 0 && falls.size() < FALLS && target != null) {
            playSound(HushmothModule.GALE, 1, 1.2F);
            Vec3 at = ahead(target, FALLS_IN);
            falls.add(at);
            GroundMark.place(this, SCALE_RAIN, GroundMark.Style.DUST, at, (float) FALL_RADIUS, FALLS_IN);
        }
        for (int i = 0; i < falls.size(); i++) {
            Vec3 at = falls.get(i);
            int age = since - i * FALLS_EVERY;
            if (age <= FALLS_IN) {
                double height = FALLS_FROM * (1 - (double) age / FALLS_IN);
                WarningParticles.send(level, dust(), at.x, at.y + height, at.z, 10, FALL_RADIUS * 0.4, 0.3, FALL_RADIUS * 0.4, 0);
            }
            if (age == FALLS_IN) {
                level.playSound(null, at.x, at.y, at.z, HushmothModule.BURST, getSoundSource(), 1, 1.2F);
                WarningParticles.send(level, dust(), at.x, at.y + 0.3, at.z, 40, FALL_RADIUS * 0.5, 0.2, FALL_RADIUS * 0.5, 0.02);
                nextStrike();
                strikeAround(at, FALL_RADIUS, SCALE_RAIN);
            }
        }
    }

    private void tickGale(ServerLevel level, int tick) {
        setDeltaMovement(Vec3.ZERO);
        if (tick == 4 || tick == 11) {
            playSound(HushmothModule.GALE, 0.6F, 1.3F);
        }
        if (tick == GALE.windUp()) {
            playSound(HushmothModule.GALE, 1.5F, 0.8F);
            Vec3 middle = getBoundingBox().getCenter();
            for (int i = 0; i < 40; i++) {
                float side = Mth.randomBetween(getRandom(), -0.5F, 0.5F) * (float) Math.toRadians(GALE_DEGREES);
                Vec3 way = aim().yRot(side).add(0, Mth.randomBetween(getRandom(), -0.1F, 0.15F), 0);
                Vec3 at = middle.add(way.scale(getRandom().nextDouble() * GALE.reach() * 0.7));
                // With a count of 0 the spread is the way it flies.
                WarningParticles.send(level, i % 2 == 0 && isRare() ? ParticleTypes.FLAME : dust(), at.x, at.y, at.z, 0, way.x, way.y, way.z, 0.25);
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
            if (isRare()) {
                victim.igniteForSeconds(GALE_BURNS);
            }
        } else if (attack == SCALE_CLOUD && isRare()) {
            victim.igniteForSeconds(CLOUD_BURNS);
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
    private boolean isHarmless() {
        return isFalseMoth() && (original == null || !original.isRare());
    }

    private void kiss(LivingEntity target) {
        if (isHarmless() || strike(target, DUST_KISS)) {
            blind(target, 40);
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

}
