package dev.spellbeasts.beast.quarrymole;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.GroundRing;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.WarningParticles;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Hides in the rock, bursts out of it, fights for a moment in the open and digs back in. Bright light in its face opens it.
 *
 * <p>No block ever changes. While it is hidden, nothing can see, touch or hurt it, and it simply moves in a straight
 * line; dust on the walls shows the way it takes. {@link BurstSpot} decides where it comes out.
 */
public final class Quarrymole extends BeastEntity {
    static final Attack BURST = new Attack("burst", 20, 8, 40, 4, 16);
    static final Attack RAKE = new Attack("rake", 12, 4, 8, 2.5F, 11);
    /** The second blow of {@link #RAKE}, with the other paw. */
    static final Attack RAKE_LEFT = new Attack("rake_left", 12, 4, 8, 2.5F, 11);
    static final Attack MOUND_RUN = new Attack("mound_run", 24, 30, 20, 12, 15);
    /** Going into the ground and coming out of it are no attacks, but they are shown and interrupted like one. */
    static final Attack DIG_IN = new Attack("dig_in", 16, 0, 0, 0, 0);
    static final Attack DIG_OUT = new Attack("dig_out", 20, 0, 0, 0, 0);
    /** It splits the ground in three lines that run away from it. There is room between them. */
    static final Attack FISSURE = new Attack("fissure", 22, 28, 18, 10, 14);
    /** Both paws on the ground, and a ring runs out from them. */
    static final Attack POUND = new Attack("pound", 18, 14, 18, 7, 10);
    /** Rare: it dives under its target and throws up all the ground there. The reach is the radius of that. */
    static final Attack UPHEAVAL = new Attack("upheaval", 16, 40, 22, 2.2F, 12);

    /** At one time, by one mole: the three spots of a burst, and three for each tick of a fissure. */
    private static final int MOST_CRACKS = 3 + 3 * FISSURE.active();

    /** How long it is blinded by a light, and how long you have to shine it. */
    static final int BLINDED = 60;
    static final int SHINE = 10;
    /** Only full light counts in a hand. A torch gives 14, and most miners hold one without meaning anything by it. */
    static final int BRIGHT_ITEM = 15;
    /** Placing a lamp where it comes out is a choice, so there a torch next to it is enough. */
    static final int BRIGHT_PLACE = 13;
    private static final double SHINE_RANGE = 6;

    /** The scratching that warns a player before its very first attack. */
    static final int WARNING = 100;
    private static final int STAYS_OUT = 60;
    private static final int STAYS_HIDDEN = 40;
    private static final int STAYS_HIDDEN_WEAK = 20;
    /** Short, so that a helper bursts about every 5 seconds. */
    private static final int STAYS_HIDDEN_HELPER = 5;
    /** When it can't come out in front of the player for this long, it takes any place the player could see. */
    private static final int PATIENCE = 60;
    private static final int LONGEST_WAIT = 120;
    /** With no place to come out for this long it starts to heal. That is 5 seconds after it began to take any place. */
    private static final int HEALS_AFTER = 200;
    /** With nobody to fight it comes back up after this long. */
    private static final int BORED_AFTER = 100;
    private static final int BORED_HELPER_AFTER = 10;

    /** Blocks a tick inside the rock, during the leap, and as a mound. */
    private static final double DIG_SPEED = 0.5;
    private static final double LEAP_SPEED = 0.5;
    /** How far one leap goes, and how near its body has to come to hit. */
    static final double LEAP = LEAP_SPEED * BURST.active();
    static final double TOUCH = 0.3;
    private static final double MOUND_SPEED = 0.4;
    /** How far the mound bends after its target, in degrees a tick. */
    private static final float MOUND_TURNS = 3;
    private static final int POUND_PAUSE = 7 * 20;
    private static final double POUND_WITHIN = 4.5;
    // Fissure
    private static final int FISSURE_PAUSE = 8 * 20;
    private static final double FISSURE_WITHIN = 9;
    /** Degrees between two of the three lines, and blocks that each of them grows in a tick. */
    private static final float FISSURE_ANGLE = 40;
    private static final double FISSURE_SPEED = 0.5;
    /** The ground cracks this many ticks before it bursts, so nobody is hit by what they couldn't see. */
    static final int CRACKS_FOR = 8;
    private static final double FISSURE_HALF_WIDTH = 0.5;

    // Upheaval
    /** It follows its target below the ground for so long. Then the place is fixed, and the ground cracks there. */
    static final int FOLLOWS_BELOW = 20;
    /** In blocks a tick, faster than anyone runs. */
    private static final double FOLLOW_SPEED = 0.6;

    /** So near to its target it starts to look for a place to come out. */
    private static final double NEAR = 10;
    /** How far it hears miners, and how far it follows someone from where it went into the ground. */
    private static final double HEARS = 24;
    private static final double FOLLOWS = 96;
    private static final double FOLLOWS_FROM_HOME = 32;
    /** How long its burst holds what it hits when it fights for a player. */
    private static final int HELPER_HOLD = 20;

    private static final EntityDataAccessor<Boolean> DATA_HIDDEN =
            SynchedEntityData.defineId(Quarrymole.class, EntityDataSerializers.BOOLEAN);
    /** The side of the rock it is coming out of, so that the renderer can put it behind that. */
    private static final EntityDataAccessor<Direction> DATA_FACE =
            SynchedEntityData.defineId(Quarrymole.class, EntityDataSerializers.DIRECTION);

    /** Where it went into the ground. It comes up there again when it has nobody to fight. */
    private Vec3 wayDown = Vec3.ZERO;
    /** Where it wants to come out next. During a burst the first one is the real one, the others only crack. */
    final List<BurstSpot> spots = new ArrayList<>();
    /**
     * Counts down to the next burst and on below 0 while it can't find a good place. Not saved: after loading it scratches
     * first again, so nobody is hit right after joining.
     */
    private int untilBurst = WARNING;
    private int ticksWithoutSpot;
    private int ticksWithoutTarget;
    private int digsAt;
    private int shineTicks;
    /** Ground that it has cracked and that hasn't burst yet, by the tick of the attack in which it does. */
    private final List<Crack> cracks = new ArrayList<>();
    /** How many of these the current attack has made. */
    private int cracksMade;
    private final GroundRing poundRing = new GroundRing(this, POUND);
    /** The ground above it while it dives. */
    private @Nullable BlockPos above;

    /** @param number tells it from the others of the same attack */
    private record Crack(BlockPos ground, int burstsAt, int number) {
    }

    public Quarrymole(EntityType<? extends Quarrymole> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_HIDDEN, false);
        builder.define(DATA_FACE, Direction.UP);
    }

    // In the rock

    /** Whether it is inside the rock, where nothing can touch it. Works on both sides. */
    public boolean isHidden() {
        return entityData.get(DATA_HIDDEN);
    }

    /** The side of the rock it is coming out of during a burst. Works on both sides. */
    public Direction burstFace() {
        return entityData.get(DATA_FACE);
    }

    /** A wild one is never seen walking about: it starts in the rock, and you hear it before you meet it. */
    @Override
    protected void onAppear(ServerLevel level) {
        hide();
        untilBurst = WARNING;
        if (bait() != null) {
            // It comes for that, see tickHidden.
            return;
        }
        // It can appear farther away than it hears, but it comes for a player anyway.
        setTarget(level.getNearestPlayer(getX(), getY(), getZ(), FOLLOWS, player -> canAttack((LivingEntity) player)));
    }

    /** Goes into the rock where it stands and gets ready for the next burst. */
    void hide() {
        wayDown = position();
        entityData.set(DATA_HIDDEN, true);
        setDeltaMovement(Vec3.ZERO);
        spots.clear();
        untilBurst = isHelper() ? STAYS_HIDDEN_HELPER : isWeak() ? STAYS_HIDDEN_WEAK : STAYS_HIDDEN;
        ticksWithoutSpot = 0;
        ticksWithoutTarget = 0;
    }

    /** Makes it solid again and starts the time it stays in the open. */
    private void comeOut() {
        entityData.set(DATA_HIDDEN, false);
        resetFallDistance();
        shineTicks = 0;
        stayOut();
    }

    /** From now on it fights in the open for a while. */
    void stayOut() {
        digsAt = tickCount + STAYS_OUT;
    }

    /** Rock is no obstacle while it is hidden. Set on both sides, or the client would push it out. */
    @Override
    public void tick() {
        noPhysics = isHidden();
        super.tick();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) {
            poundRing.show();
        }
        if (level() instanceof ServerLevel level && isAlive() && isEffectiveAi() && isHidden() && currentAttack() == null) {
            tickHidden(level);
        }
        if (level() instanceof ServerLevel level && !cracks.isEmpty() && currentAttack() != FISSURE && currentAttack() != UPHEAVAL) {
            // Light or something else has stopped it.
            closeCracks(level);
        }
    }

    /** The normal AI stands still meanwhile, see {@link #isImmobile}. */
    private void tickHidden(ServerLevel level) {
        // Earth smothers flames.
        clearFire();
        ItemEntity bait = bait();
        if (bait != null && getTarget() == null) {
            // Comes up beside it, and eats like any other beast.
            wayDown = bait.position();
            comeUp(level);
            return;
        }
        LivingEntity target = hiddenTarget(level);
        if (target == null) {
            if (++ticksWithoutTarget >= (isHelper() ? BORED_HELPER_AFTER : BORED_AFTER)) {
                comeUp(level);
            }
            return;
        }
        ticksWithoutTarget = 0;
        if (distanceTo(target) > NEAR && spots.isEmpty()) {
            dig(level, target.position().add(0, -1.5, 0));
            return;
        }
        untilBurst--;
        // For a while it insists on a place the player is looking at.
        boolean patient = untilBurst > -PATIENCE;
        BurstSpot spot = spots.isEmpty() ? null : spots.getFirst();
        if (spot != null && untilBurst <= 0 && position().distanceTo(spot.surface()) < 1.5 && canUse(spot, target, patient)) {
            startBurst(target, spot, patient);
            return;
        }
        // It roams until it is time, then it makes for a place and stays with it as long as that is any good.
        if (tickCount % 10 == 0 && (spot == null || untilBurst > 0 || !canUse(spot, target, patient))) {
            spots.clear();
            spot = isHelper() ? BurstSpot.under(this, target) : BurstSpot.find(this, target, patient, List.of());
            if (spot != null) {
                spots.add(spot);
            }
        }
        if (spot != null && !isHelper() && untilBurst < -LONGEST_WAIT) {
            // Somebody who never stands still. It comes up and goes after them through the earth.
            comeUp(level);
        } else if (spot == null) {
            if (patient) {
                // It scratches where it is, so that you know it is there.
                dig(level, position());
            }
            waitWithoutSpot();
        } else {
            ticksWithoutSpot = 0;
            dig(level, spot.surface().subtract(spot.face().getUnitVec3().scale(0.5)));
        }
    }

    /** Whether the chosen place is still good. A helper only needs room, because nobody has to dodge it. */
    private boolean canUse(BurstSpot spot, LivingEntity target, boolean inView) {
        return isHelper() ? spot.hasRoom(this) : spot.fits(this, target, inView);
    }

    /** Where its target will be when it breaks out, if the target just keeps going. A helper follows its target anyway. */
    Vec3 meets(LivingEntity target) {
        return isHelper() ? target.position() : ahead(target, BURST.windUp());
    }

    /** Whom to go for from inside the rock, where it needs no line of sight. */
    private @Nullable LivingEntity hiddenTarget(ServerLevel level) {
        LivingEntity target = getTarget();
        if (target != null && target.isAlive() && target.level() == level && canAttack(target)
                && target.position().distanceTo(wayDown) < (hasHome() ? FOLLOWS_FROM_HOME : FOLLOWS)) {
            return target;
        }
        if (isHelper()) {
            return null;
        }
        setTarget(level.getNearestPlayer(getX(), getY(), getZ(), HEARS, player -> canAttack((LivingEntity) player)
                && player.position().distanceTo(wayDown) < (hasHome() ? FOLLOWS_FROM_HOME : FOLLOWS)));
        return getTarget();
    }

    /** The player is out of reach, for example on a pillar or behind planks: it rests until there is a place again. */
    private void waitWithoutSpot() {
        ticksWithoutSpot++;
        if (isHelper()) {
            if (ticksWithoutSpot >= BORED_HELPER_AFTER) {
                comeUp((ServerLevel) level());
            }
        } else if (hasHome() && ticksWithoutSpot >= PATIENCE) {
            // Built walls and floors are no place to burst out of. In its own lair it must not wait in there for ever.
            comeUp((ServerLevel) level());
        } else if (ticksWithoutSpot >= HEALS_AFTER && ticksWithoutSpot % 20 == 0) {
            heal(getMaxHealth() * 0.05F);
        }
    }

    /** One step inside the rock, with dust and scratching wherever the way touches a cave. */
    private void dig(ServerLevel level, Vec3 goal) {
        Vec3 way = goal.subtract(position());
        setPos(way.length() <= DIG_SPEED ? goal : position().add(way.normalize().scale(DIG_SPEED)));
        BlockPos here = blockPosition();
        if (tickCount % 4 != 0 || !level.getBlockState(here).isCollisionShapeFullBlock(level, here)) {
            return;
        }
        for (Direction side : Direction.values()) {
            BlockPos next = here.relative(side);
            if (level.getBlockState(next).getCollisionShape(level, next).isEmpty()) {
                dust(level, new BurstSpot(here, side), 3);
            }
        }
        if (tickCount % 12 == 0) {
            playSound(QuarrymoleModule.SCRATCH, 0.7F, 0.9F + random.nextFloat() * 0.2F);
        }
    }

    /**
     * Digs back to where it went down and comes up there in peace. Called every tick until it is there. If somebody has
     * built there, it tries again later.
     */
    private void comeUp(ServerLevel level) {
        boolean loaded = level.isLoaded(BlockPos.containing(wayDown));
        Vec3 below = wayDown.add(0, -1, 0);
        if (loaded && !position().equals(below)) {
            dig(level, below);
            return;
        }
        ticksWithoutTarget = 0;
        ticksWithoutSpot = 0;
        if (loaded && level.noCollision(this, getDimensions(getPose()).makeBoundingBox(wayDown))) {
            setPos(wayDown);
            comeOut();
            startAttack(DIG_OUT);
        }
    }

    @Override
    protected boolean isImmobile() {
        // Its usual goals would only send it walking. A burst needs the AI, though, because that runs the attacks.
        return super.isImmobile() || isHidden() && currentAttack() == null;
    }

    /** No gravity and no drifting inside the rock. */
    @Override
    public void travel(Vec3 input) {
        if (!isHidden()) {
            super.travel(input);
        }
    }

    @Override
    public boolean isPickable() {
        return !isHidden() && super.isPickable();
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return !isHidden() && super.canBeSeenAsEnemy();
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return isHidden() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || source.is(DamageTypes.IN_WALL) || super.isInvulnerableTo(level, source);
    }

    // The burst

    /** Cracks the place it comes out of, and when it is weak up to two more as decoys. Only the real one rumbles. */
    void startBurst(LivingEntity target, BurstSpot spot, boolean inView) {
        spots.clear();
        spots.add(spot);
        for (int i = 0; i < 2 && isWeak() && !isHelper(); i++) {
            BurstSpot decoy = BurstSpot.find(this, target, inView, spots);
            if (decoy != null) {
                spots.add(decoy);
            }
        }
        standBefore(spot);
        Vec3 to = target.position().subtract(position());
        setYBodyRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
        startAttack(BURST);
        playSound(QuarrymoleModule.RUMBLE, 1.5F, 1);
    }

    /**
     * During the wind-up it already is where it will come out, only hidden, so that it aims from there. The renderer
     * draws it inside the rock.
     */
    private void standBefore(BurstSpot spot) {
        entityData.set(DATA_FACE, spot.face());
        setPos(spot.exit());
    }

    /** Cracks and dust, then the leap, then the daze in which you can hit it. */
    private void tickBurst(ServerLevel level, int tick) {
        if (tick < BURST.windUp()) {
            LivingEntity target = getTarget();
            if (isHelper() && target != null && tick < BURST.windUp() - 6) {
                // A mob doesn't step aside for a helper, but walks on, so the cracks follow it.
                BurstSpot below = BurstSpot.under(this, target);
                if (below != null && !below.equals(spots.getFirst())) {
                    clearCracks(level);
                    spots.set(0, below);
                    standBefore(below);
                }
            }
            if (tick % 2 == 0) {
                for (int i = 0; i < spots.size(); i++) {
                    level.destroyBlockProgress(crackId(i), spots.get(i).rock(), tick / 2);
                    dust(level, spots.get(i), 6);
                }
            }
            if (tick % 5 == 4) {
                playSound(QuarrymoleModule.SCRATCH, 1.2F, 0.7F);
            }
        } else if (tick == BURST.windUp()) {
            breakOut(level);
        } else if (BURST.isActive(tick)) {
            leap(level);
        } else if (tick == BURST.length() - 1) {
            // The daze after the leap doesn't count as fighting in the open.
            stayOut();
        }
    }

    /** The moment it leaves the rock. A bright lamp there blinds it at once. */
    private void breakOut(ServerLevel level) {
        clearCracks(level);
        if (!level.noCollision(this)) {
            // Someone has just put a block there.
            stopAttack();
            spots.clear();
            untilBurst = STAYS_HIDDEN;
            return;
        }
        comeOut();
        noPhysics = false;
        dust(level, spots.getFirst(), 25);
        playSound(QuarrymoleModule.BURST_OUT, 1.2F, 1);
        if (!isHelper() && level.getBrightness(LightLayer.BLOCK, blockPosition()) >= BRIGHT_PLACE && open(BLINDED)) {
            return;
        }
        LivingEntity target = getTarget();
        double up = 0.25;
        if (target != null) {
            // The upward speed that brings it to the height of its target just when it gets there.
            Vec3 to = target.position().subtract(position());
            double ticks = Math.clamp(to.horizontalDistance() / LEAP_SPEED, 2, BURST.active());
            up = Math.clamp(to.y / ticks + getGravity() / 2 * ticks, -0.6, 0.6);
        }
        setDeltaMovement(0, up, 0);
        leap(level);
    }

    /** One tick of flight, hitting whatever it touches. */
    private void leap(ServerLevel level) {
        dash(LEAP_SPEED);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(TOUCH))) {
            // Its own source: it is still half in the rock, which must not protect anyone.
            strike(victim, BURST, strikeSource());
        }
    }

    /**
     * Cracks are kept by the id of whoever makes them, usually a player. These can't be anyone's.
     *
     * @param number 0 to 2 for the spots of a burst, and from there on for the ground that it cracks
     */
    private int crackId(int number) {
        return -1 - getId() * MOST_CRACKS - number;
    }

    /** The game would leave the cracks on the blocks for 20 seconds. */
    private void clearCracks(ServerLevel level) {
        for (int i = 0; i < spots.size(); i++) {
            level.destroyBlockProgress(crackId(i), spots.get(i).rock(), -1);
        }
    }

    /** Crumbs of the block fall from this side of it. */
    private static void dust(ServerLevel level, BurstSpot spot, int amount) {
        BlockState state = level.getBlockState(spot.rock());
        if (!state.isAir()) {
            Vec3 at = spot.surface().add(spot.face().getUnitVec3().scale(0.1));
            Vec3 flat = new Vec3(1, 1, 1).subtract(spot.face().getUnitVec3().multiply(spot.face().getUnitVec3())).scale(0.3);
            WarningParticles.send(level, new BlockParticleOption(ParticleTypes.BLOCK, state), at.x, at.y, at.z, amount,
                    flat.x, flat.y, flat.z, 0.05);
        }
    }

    /** Removed in the middle of a burst, for example by a command, it must not leave cracks behind. */
    @Override
    public void remove(RemovalReason reason) {
        if (level() instanceof ServerLevel level) {
            if (currentAttack() == BURST) {
                clearCracks(level);
            }
            closeCracks(level);
        }
        super.remove(reason);
    }

    // In the open

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        boolean canDig = canDigHere();
        if (canDig && (isHelper() || tickCount >= digsAt)) {
            boolean canHeave = isRare() && BurstSpot.groundNear((ServerLevel) level(), target.position()) != null;
            return choose().add(true, DIG_IN, 3).add(canHeave, UPHEAVAL, isCrowded() ? 2 : 4).pick();
        }
        if (isHelper()) {
            return null;
        }
        return choose()
                .add(distance < RAKE.reach(), RAKE, 3)
                // Whoever won't leave it alone loses sight of it a little sooner.
                .add(canDig && isCrowded() && tickCount >= digsAt - STAYS_OUT / 3, DIG_IN, 6)
                .add(canDig && distance <= FISSURE_WITHIN && hasRested(FISSURE, FISSURE_PAUSE), FISSURE, 5)
                .add(onGround() && distance <= POUND_WITHIN && hasRested(POUND, POUND_PAUSE), POUND, isCrowded() ? 6 : 3)
                .add(distance > 4 && distance <= MOUND_RUN.reach() && hasEarthUpTo(target), MOUND_RUN, 3)
                .pick();
    }

    /** Whether it can get into the ground here. A wild one needs two blocks of natural ground, a helper any ground. */
    private boolean canDigHere() {
        ServerLevel level = (ServerLevel) level();
        BlockPos ground = getOnPos();
        return onGround() && (isHelper() || BurstSpot.isDiggable(level, ground) && BurstSpot.isDiggable(level, ground.below()));
    }

    /** From the rock it gets everywhere, so where it can dig in it never backs off from someone on a pillar. */
    @Override
    protected boolean canReach(LivingEntity target) {
        return canDigHere() || super.canReach(target);
    }

    /** Whether a mound can run all the way to the target: natural ground, with single steps at most. */
    private boolean hasEarthUpTo(LivingEntity target) {
        ServerLevel level = (ServerLevel) level();
        Vec3 way = target.position().subtract(position()).multiply(1, 0, 1);
        Vec3 step = way.normalize();
        Vec3 at = position();
        for (int i = 0; i < way.length(); i++) {
            BlockPos ground = BurstSpot.groundNear(level, at);
            if (ground == null) {
                return false;
            }
            at = new Vec3(at.x + step.x, ground.getY() + 1, at.z + step.z);
        }
        return onGround();
    }

    /** The way of the leap or the mound. The rakes are for whoever stays. */
    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == BURST ? AIM_LOCK + Math.min(distance / LEAP_SPEED, BURST.active())
                : attack == MOUND_RUN ? AIM_LOCK + distance / MOUND_SPEED : 0;
    }

    @Override
    protected int restAfter(Attack attack) {
        // Short, because being hidden is its real rest.
        return attack == BURST || attack == DIG_OUT ? 10 : 20;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == BURST) {
            tickBurst(level, tick);
        } else if (attack == MOUND_RUN) {
            tickMound(level, tick);
        } else if (attack == DIG_IN) {
            digEarth(level, tick);
            if (tick == DIG_IN.length() - 1) {
                hide();
                setPos(position().add(0, -1, 0));
            }
        } else if (attack == DIG_OUT) {
            digEarth(level, tick);
        } else if (attack == FISSURE) {
            tickFissure(level, tick);
        } else if (attack == UPHEAVAL) {
            tickUpheaval(level, tick);
        } else if (attack == POUND) {
            tickPound(level, tick);
        } else {
            tickRake(attack, tick);
        }
    }

    /** The right paw, and right after it the left one. */
    private void tickRake(Attack rake, int tick) {
        if (tick == rake.windUp()) {
            playSound(QuarrymoleModule.RAKE, 0.8F, 1);
        }
        if (tick == rake.windUp() + 1 && level() instanceof ServerLevel level) {
            strikeSparks(level, position().add(aim().scale(1.3)), 6);
        }
        if (rake.isActive(tick)) {
            strikeInFront(rake, 120);
        } else if (rake == RAKE && tick == RAKE.length() - 1) {
            startAttack(RAKE_LEFT);
        }
    }

    /** Its claws, or its shovels, scrape over the stone: crumbs of it fly, and sparks of the ore that sticks to them. */
    private void strikeSparks(ServerLevel level, Vec3 at, int sparks) {
        BlockPos ground = BurstSpot.groundNear(level, at);
        if (ground != null) {
            dust(level, new BurstSpot(ground, Direction.UP), 10);
            level.sendParticles(isRare() ? DustParticleOptions.REDSTONE : ParticleTypes.SCRAPE, at.x, ground.getY() + 1.2, at.z, sparks,
                    0.4, 0.15, 0.4, isRare() ? 0 : 2);
        }
    }

    /** Runs straight on under the surface and stops where the natural ground ends. */
    private void tickMound(ServerLevel level, int tick) {
        if (tick < MOUND_RUN.windUp()) {
            digEarth(level, tick);
        } else if (MOUND_RUN.isActive(tick) && BurstSpot.groundNear(level, position().add(aim().scale(0.9))) != null) {
            bendAfterTarget(MOUND_TURNS);
            dash(MOUND_SPEED);
            digEarth(level, tick);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.2))) {
                strike(victim, MOUND_RUN);
            }
        }
    }

    private void tickPound(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(QuarrymoleModule.SCRATCH, 1.2F, 0.7F);
        } else if (tick == POUND.windUp()) {
            playSound(QuarrymoleModule.RUMBLE, 1.5F, 1.3F);
            strikeSparks(level, position().add(aim().scale(1.2)), 16);
        }
        poundRing.tick(level, tick);
    }

    // What it does to the ground

    /** It drives both paws into the ground, a rare one two of the shovels from its back, and three lines of cracks run out from there. Each piece of them bursts soon after. */
    private void tickFissure(ServerLevel level, int tick) {
        int run = tick - FISSURE.windUp();
        if (tick == 0) {
            cracksMade = 0;
            playSound(QuarrymoleModule.RUMBLE, 1.5F, 0.8F);
        }
        if (run == 0) {
            playSound(QuarrymoleModule.RAKE, 1.5F, 0.7F);
            strikeSparks(level, position().add(aim().scale(1.2)), 24);
        }
        if (run >= 0 && run < FISSURE.active() - CRACKS_FOR) {
            for (int side = -1; side <= 1; side++) {
                Vec3 way = aim().yRot((float) Math.toRadians(side * FISSURE_ANGLE));
                BlockPos ground = BurstSpot.groundNear(level, position().add(way.scale(1 + run * FISSURE_SPEED)));
                if (ground != null) {
                    crack(ground, tick + CRACKS_FOR);
                }
            }
        }
        tickCracks(level, tick, FISSURE);
    }

    /** Under the ground and after its target, with only the shafts in its back above it, then up again with all that lies there. */
    private void tickUpheaval(ServerLevel level, int tick) {
        int below = tick - UPHEAVAL.windUp();
        if (below < 0) {
            digEarth(level, tick);
        } else if (below == 0) {
            above = getOnPos();
            cracksMade = 0;
            hide();
        }
        if (below >= 0 && below < FOLLOWS_BELOW) {
            followBelow(level, tick);
        } else if (below == FOLLOWS_BELOW) {
            playSound(QuarrymoleModule.RUMBLE, 2, 1);
            int reach = Mth.floor(UPHEAVAL.reach());
            for (BlockPos pos : BlockPos.betweenClosed(above.offset(-reach, 0, -reach), above.offset(reach, 0, reach))) {
                BlockPos ground = pos.distSqr(above) > Mth.square(UPHEAVAL.reach()) ? null : BurstSpot.groundNear(level, Vec3.atBottomCenterOf(pos.above()));
                if (ground != null) {
                    crack(ground, UPHEAVAL.windUp() + UPHEAVAL.active());
                }
            }
        } else if (tick == UPHEAVAL.windUp() + UPHEAVAL.active()) {
            heaveUp(level);
        }
        if (below >= FOLLOWS_BELOW) {
            tickCracks(level, tick, null);
        }
    }

    /** The place that it makes for is where its target will be when the ground bursts, if the target just runs on. */
    private void followBelow(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (target == null) {
            return;
        }
        Vec3 now = position();
        Vec3 way = ahead(target, UPHEAVAL.active() - FOLLOWS_BELOW).subtract(now).multiply(1, 0, 1);
        if (way.lengthSqr() > 0.1) {
            // The shafts cut through the ground the way it goes.
            turnAim(now.add(way), 25);
        }
        Vec3 next = way.length() <= FOLLOW_SPEED ? now.add(way) : now.add(way.normalize().scale(FOLLOW_SPEED));
        BlockPos ground = BurstSpot.groundNear(level, new Vec3(next.x, target.getY(), next.z));
        // Where the ground isn't natural or lies at another height, it can't come up. The last good place has to do then.
        if (ground != null) {
            above = ground;
        }
        setPos(next.x, above.getY(), next.z);
        dust(level, new BurstSpot(above, Direction.UP), 8);
        if (tick % 4 == 0) {
            playSound(QuarrymoleModule.SCRATCH, 1.2F, 0.7F);
        }
    }

    private void heaveUp(ServerLevel level) {
        setPos(Vec3.atBottomCenterOf(above.above()));
        if (!level.noCollision(this, getDimensions(getPose()).makeBoundingBox(position()))) {
            // Someone has just put a block there.
            stopAttack();
            return;
        }
        comeOut();
        noPhysics = false;
        playSound(QuarrymoleModule.BURST_OUT, 2, 0.8F);
        strikeAround(position(), UPHEAVAL.reach(), UPHEAVAL);
    }

    private void crack(BlockPos ground, int burstsAt) {
        if (cracks.stream().noneMatch(other -> other.ground().equals(ground))) {
            cracks.add(new Crack(ground.immutable(), burstsAt, 3 + cracksMade++));
        }
    }

    /**
     * The cracks get deeper until the ground bursts.
     *
     * @param attack hits whoever stands on it then, or null if something else does that
     */
    private void tickCracks(ServerLevel level, int tick, @Nullable Attack attack) {
        for (Crack crack : List.copyOf(cracks)) {
            BurstSpot spot = new BurstSpot(crack.ground(), Direction.UP);
            int left = crack.burstsAt() - tick;
            if (left > 0) {
                level.destroyBlockProgress(crackId(crack.number()), crack.ground(), Math.max(2, 9 - left / 2));
                if (tick % 2 == 0) {
                    dust(level, spot, 2);
                }
                continue;
            }
            cracks.remove(crack);
            level.destroyBlockProgress(crackId(crack.number()), crack.ground(), -1);
            dust(level, spot, 20);
            if (attack != null) {
                playSound(QuarrymoleModule.SCRATCH, 1.2F, 0.6F);
                Vec3 top = spot.surface();
                AABB box = new AABB(top, top.add(0, 1, 0)).inflate(FISSURE_HALF_WIDTH, 0, FISSURE_HALF_WIDTH);
                // Its own source, because it is the ground that hits and not its body.
                level.getEntitiesOfClass(LivingEntity.class, box).forEach(victim -> strike(victim, attack, strikeSource()));
            }
        }
    }

    /** Takes back the cracks of an attack that has ended early. */
    private void closeCracks(ServerLevel level) {
        cracks.forEach(crack -> level.destroyBlockProgress(crackId(crack.number()), crack.ground(), -1));
        cracks.clear();
    }

    /** The mound throws you up into the air, and a helper's burst holds what it hits. */
    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == MOUND_RUN) {
            Targets.lift(victim, 3);
        } else if (attack == FISSURE || attack == UPHEAVAL) {
            Targets.lift(victim, 2);
        } else if (attack == BURST && isHelper()) {
            Targets.hold(victim, HELPER_HOLD);
        }
    }

    /** Earth flies up around its feet. */
    private void digEarth(ServerLevel level, int tick) {
        if (tick % 2 == 0) {
            dust(level, new BurstSpot(getOnPos(), Direction.UP), 6);
        }
        if (tick % 5 == 0) {
            playSound(QuarrymoleModule.SCRATCH, 1, 0.8F);
        }
    }

    // Light

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        Attack attack = currentAttack();
        if (!isHidden() && !isHelper() && attack != MOUND_RUN && attack != DIG_OUT) {
            shineTicks = isLitByPlayer(level) ? shineTicks + 1 : 0;
            if (shineTicks >= SHINE) {
                open(BLINDED);
            }
        }
    }

    /** Whether anyone near looks at its face with a bright item in either hand. */
    private boolean isLitByPlayer(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(this) <= SHINE_RANGE * SHINE_RANGE && !player.isSpectator()
                    && (lightOf(player.getItemInHand(InteractionHand.MAIN_HAND)) >= BRIGHT_ITEM
                            || lightOf(player.getItemInHand(InteractionHand.OFF_HAND)) >= BRIGHT_ITEM)
                    && isLookingAtMe(player, 0.25, true, false, getEyeY())) {
                return true;
            }
        }
        return false;
    }

    /** The light an item would give if it was placed, 0 to 15. Works for blocks and buckets of any mod. */
    static int lightOf(ItemStack stack) {
        if (stack.getItem() instanceof BucketItem bucket) {
            return bucket.getContent().defaultFluidState().createLegacyBlock().getLightEmission();
        }
        return stack.getItem() instanceof BlockItem item
                ? stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY)
                        .apply(item.getBlock().defaultBlockState()).getLightEmission()
                : 0;
    }

    // Sounds

    /** Its sniffing would give away where it is in the rock. */
    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return isHidden() ? null : super.getAmbientSound();
    }

    // Saving

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Hidden", isHidden());
        output.store("WayDown", Vec3.CODEC, wayDown);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        entityData.set(DATA_HIDDEN, input.getBooleanOr("Hidden", false));
        wayDown = input.read("WayDown", Vec3.CODEC).orElse(position());
    }
}
