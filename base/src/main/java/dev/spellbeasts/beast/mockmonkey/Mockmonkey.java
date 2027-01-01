package dev.spellbeasts.beast.mockmonkey;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.WarningParticles;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One of three mandrills that sit in the trees, throw stones, come down at the player with a leap or on a liana, and copy them.
 * Whoever jumps just after one has landed on a new perch makes it jump too, miss the branch and fall.
 *
 * <p>No monkey commands the others, as with the Emberwolf: each one looks at who fights the same player and works out
 * whose turn it is. What it does besides attacking, such as a hop to the next perch, is an {@link Attack} that hurts nobody,
 * because that brings the animation and the timing with it.
 */
public final class Mockmonkey extends BeastEntity {
    static final Attack STONE = new Attack("stone", 14, 30, 12, 20, 8);
    /** All monkeys at once: one stone at the player and one to each side. */
    static final Attack THREE = new Attack("three", 20, 30, 20, 20, 8);
    /** Hangs under its branch and lets go. */
    static final Attack DROP = new Attack("drop", 14, 10, 24, 1, 13);
    /** From one perch to another. It wobbles afterwards. */
    static final Attack HOP = new Attack("hop", 12, 0, 4, 0, 0);
    /** The moment to jump. */
    static final Attack WOBBLE = new Attack("wobble", 12, 0, 12, 0, 0);
    /** Copies a jump while it wobbles, misses the branch and falls. */
    static final Attack SLIP = new Attack("slip", 12, 0, 4, 0, 0);
    /** Copies a jump at any other time, and lets you know that this was a mistake. */
    static final Attack JUMP = new Attack("jump", 12, 0, 4, 0, 0);
    static final Attack RAGE = new Attack("rage", 12, 0, 28, 0, 0);
    /** Has caught an arrow and throws it back. */
    static final Attack CATCH = new Attack("catch", 14, 2, 12, 0, 0);

    /** Out of the tree at whoever stands further away. It then fights on the ground for a while. A shield throws it on its back. */
    static final Attack POUNCE = new Attack("pounce", 14, 10, 20, 11, 12);
    /** Its claws, on the ground. */
    static final Attack RAKE = new Attack("rake", 12, 3, 12, 2.4F, 9);
    /**
     * Tears a liana loose and flies down on it, feet first, through where the player will be and up on the other side. Only
     * under something it can hang from. A shield stops it, and so does a blow from whoever stands their ground.
     */
    static final Attack SWING = new Attack("swing", 14, 20, 18, 12, 11);
    /** Rare: three arrows out of its own back, one after the other, each to where the player is running by then. */
    static final Attack BARRAGE = new Attack("barrage", 20, 30, 16, 20, 7);
    /** Rare: a leap that ends with both fists on the ground, which everyone near feels. */
    static final Attack SLAM = new Attack("slam", 20, 12, 24, 11, 14);
    /** Three times its claws, with a step forward each time. */
    static final Attack FRENZY = new Attack("frenzy", 14, 24, 16, 2.6F, 8);

    static final int TROOP = 3;
    static final int OPEN = 70;
    /** How long a shield knocks it over. */
    static final int THROWN_BACK = 40;
    /** How long a blow knocks it down that hits it on its liana. */
    static final int KNOCKED_OFF = 50;
    /** How far from the fists of a rare one the ground still hurts. */
    static final double SLAM_RADIUS = 3.5;
    /** Between two throws of the three of a barrage, and between two blows of a frenzy. */
    private static final int AGAIN = 10;
    private static final int BLOW = 10;
    /** Nearer than this it doesn't leap. */
    private static final double POUNCE_FROM = 3;
    /** Between two leaps of the whole troop, and how long the one that leapt stays on the ground. */
    private static final int POUNCE_EVERY = 90;
    private static final int STAYS_DOWN = 100;
    /** Before the first leap, so that a player has seen where they sit. */
    private static final int FIRST_POUNCE = 80;
    /** Of the way down to the other side, how much is left of its swing after the lowest point. */
    private static final double SPENT = 0.6;
    /** The highest and lowest place to swing from: its height over the player, for each block of distance. */
    private static final double STEEPEST = 0.9;
    private static final double FLATTEST = 0.33;
    /** The first part of a swing, in which it pulls itself up on its liana. */
    private static final double JUMPS_OFF = 0.36;
    /** From where its feet are to where the liana hangs from, on a hop. */
    private static final double HOP_VINE = 6;
    /** A rare one has this many arrows in its back, and a new one works its way out of its fur every so often. */
    static final int ARROWS = 4;
    private static final int ARROW_EVERY = 120;
    /** When it pulls the first arrow out, in ticks since the start. The others follow 15 and 25 ticks later. */
    private static final int GRAB = 10;
    /** The part of a hop, slip or jump that it is in the air, in ticks since its start. */
    static final int LIFT_OFF = 5;
    static final int LANDING = 13;
    /** A thrown stone leaves the hand this long after the wind-up, when the arm is at the front. */
    static final int RELEASE = 2;
    /** How far the outer two of three stones come down from the middle one, in blocks. */
    static final double SPREAD = 1.8;

    /** Between the hops of two monkeys, and at least between two of the same one. */
    static final int HOP_EVERY = 40;
    private static final int OWN_HOP_EVERY = 80;
    /** For the last one when it is weak. A hop, its wobble and the rest take 48, and it needs some time to throw as well. */
    private static final int WEAK_HOP_EVERY = 65;
    private static final int MOST_BLIND_HOPS = 2;
    private static final int LOOK_AGAIN = 20;
    /** From the start of one monkey's stone to that of the next. */
    private static final int TURN = 40;
    private static final int THREE_EVERY = 200;
    /** Before the first three together, so that a player has seen a single one. */
    private static final int FIRST_THREE = 140;

    /** A jump only counts if the player hasn't jumped for this long. So it takes good timing, not a held key. */
    static final int FRESH_JUMP = 30;
    /** After copying a jump they leave the next ones alone, or jumping would keep them from attacking. */
    private static final int COPY_PAUSE = 100;
    private static final int SNEAK_DELAY = 5;

    private static final double RANGE = 32;
    private static final double GIVE_UP = 48;
    /** How far it hops, and how many places it looks at. */
    private static final int HOP_RANGE = 7;
    private static final int PLACES = 24;
    /** The most that a caught arrow does when it comes back, whatever bow it came from. */
    private static final float MOST_ARROW_DAMAGE = 20;
    /** The height of what it hangs from over its feet, as the animation has it. */
    private static final double HANGS = 1.8;
    private static final double DROP_SPEED = 0.9;

    /** From its feet to where its liana hangs from, in blocks. 0 without one. */
    private static final EntityDataAccessor<Float> DATA_VINE = SynchedEntityData.defineId(Mockmonkey.class, EntityDataSerializers.FLOAT);
    /** How far its liana hangs to the side at the start of a swing, in radians. */
    private static final EntityDataAccessor<Float> DATA_ANGLE = SynchedEntityData.defineId(Mockmonkey.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_ARROWS = SynchedEntityData.defineId(Mockmonkey.class, EntityDataSerializers.INT);

    /** Shared by the three that appeared together. Null for one that was always alone. */
    private @Nullable UUID troop;
    /** One of the troop carries the power, and hands it on when it dies. It only comes out with the last one. */
    private boolean carriesPower = true;
    /** Each monkey catches one arrow in its life. */
    private boolean hasCaught;

    /** Everyone fighting the same player, looked up now and then by {@link #fellows}. */
    private List<Mockmonkey> fellows = List.of();
    private int fellowsFoundAt;
    // Game times.

    /** Until then no monkey of the fight may start another attack. */
    private long busyUntil;
    private long nextThree;
    private long lastHop;
    private long nextHop;
    private long nextCopy;
    private long nextPounce;
    /** Until then it fights on the ground. */
    private long downUntil;

    private Vec3 leapFrom = Vec3.ZERO;
    private Vec3 leapTo = Vec3.ZERO;
    /** The lowest point of its swing. */
    private Vec3 lowest = Vec3.ZERO;
    /** Whether its leap or swing has a place to end. Known when its aim is fixed. */
    private boolean canLand;
    /** Whether no perch was in reach when it last looked, so that it has to walk. */
    private boolean isStranded;
    /** How often in a row it has looked for a perch and found none with a view of its target. */
    private int blindHops;

    // The player it copies.

    private boolean targetWasOnGround;
    private long lastJump = -FRESH_JUMP;
    /** Whether the player has just jumped, in this very tick, after a while without a jump. */
    private boolean sawJump;
    private int otherStance;

    /** Which of the three stones it throws: -1 for the left one, 0 for the middle, 1 for the right. */
    private List<Integer> stones = List.of(0);
    /** The line on which three stones come down. */
    private Vec3 across = Vec3.ZERO;
    /** The arrow in its hand. It is still the one that was shot, so nothing the player owns is ever gone. */
    private @Nullable AbstractArrow arrow;

    public Mockmonkey(EntityType<? extends Mockmonkey> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VINE, 0F);
        builder.define(DATA_ANGLE, 0F);
        builder.define(DATA_ARROWS, ARROWS);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // It would stroll out of its tree.
        goalSelector.removeAllGoals(goal -> goal instanceof WaterAvoidingRandomStrollGoal);
    }

    // The troop

    @Override
    protected void onAppear(ServerLevel level) {
        List<BlockPos> perches = Perches.above(level, blockPosition());
        Collections.shuffle(perches);
        troop = getUUID();
        sitOn(perches);
        for (int i = 1; i < TROOP; i++) {
            Mockmonkey mate = MockmonkeyModule.TYPE.entity().create(level, EntitySpawnReason.REINFORCEMENT);
            // The one place that surely has room. They push each other apart from there.
            mate.snapTo(getX() + 0.1 * i, getY(), getZ() + 0.1, random.nextFloat() * 360, 0);
            mate.setBeastLevel(beastLevel());
            mate.setRare(isRare());
            mate.finalizeSpawn(level, level.getCurrentDifficultyAt(blockPosition()), EntitySpawnReason.REINFORCEMENT, null);
            mate.troop = troop;
            mate.carriesPower = false;
            if (isPersistenceRequired()) {
                // Somebody put the first one here on purpose, so the others stay as well.
                mate.setPersistenceRequired();
            }
            mate.sitOn(perches);
            level.addFreshEntity(mate);
        }
    }

    /** Goes to the first of these perches, and leaves only those that aren't close to it. Stays here if there is none. */
    private void sitOn(List<BlockPos> perches) {
        if (!perches.isEmpty()) {
            BlockPos perch = perches.getFirst();
            snapTo(Vec3.atBottomCenterOf(perch), random.nextFloat() * 360, 0);
            perches.removeIf(other -> other.closerThan(perch, 2.5));
        }
    }

    /** The others of its troop that are near, whatever they are doing. */
    private List<Mockmonkey> mates() {
        return troop == null ? List.of() : level().getEntitiesOfClass(Mockmonkey.class, getBoundingBox().inflate(RANGE),
                monkey -> monkey != this && monkey.isAlive() && troop.equals(monkey.troop));
    }

    /**
     * All monkeys after the same player, itself included. Those that didn't appear together take turns as well. Up to 10
     * ticks old, so a monkey in it may have died.
     */
    private List<Mockmonkey> fellows() {
        if (fellows.isEmpty() || tickCount - fellowsFoundAt >= 10) {
            fellowsFoundAt = tickCount;
            fellows = level().getEntitiesOfClass(Mockmonkey.class, getBoundingBox().inflate(RANGE),
                    monkey -> monkey.isAlive() && !monkey.isHelper() && monkey.getTarget() == getTarget());
        }
        return fellows;
    }

    private boolean isAlone() {
        return fellows().stream().noneMatch(monkey -> monkey != this && monkey.isAlive());
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        LivingEntity before = getTarget();
        super.setTarget(target);
        LivingEntity now = getTarget();
        if (now == before) {
            return;
        }
        fellows = List.of();
        targetWasOnGround = false;
        if (before == null && !isHelper()) {
            if (nextThree == 0) {
                nextThree = level().getGameTime() + FIRST_THREE;
                nextPounce = level().getGameTime() + FIRST_POUNCE;
            }
            // Anger one and all three come.
            mates().stream().filter(mate -> mate.getTarget() == null).forEach(mate -> mate.setTarget(now));
        }
    }

    /** All three are equal, so the one that would be worth something in the end stands for them from the beginning. */
    @Override
    protected boolean hasBar() {
        return carriesPower && rank() != null && !isHelper() && !isBorrowed();
    }

    @Override
    protected List<Mockmonkey> wholePack() {
        List<Mockmonkey> all = new ArrayList<>(mates());
        all.addFirst(this);
        return all;
    }

    @Override
    public boolean holdsPower() {
        return carriesPower && mates().isEmpty();
    }

    @Override
    public void die(DamageSource source) {
        if (level() instanceof ServerLevel level && !dead && !isBorrowed()) {
            letGo();
            passOnPower();
            if (!holdsPower() && getLastHurtByPlayer() instanceof ServerPlayer killer) {
                extra().onOneOfMany(killer);
            }
        }
        super.die(source);
    }

    /** Gives the power, if it has it, to the nearest of its troop. Keeps it if nobody is left. */
    private void passOnPower() {
        mates().stream().min(Comparator.comparingDouble(this::distanceToSqr)).ifPresent(heir -> {
            if (carriesPower) {
                heir.carriesPower = true;
                passOnTo(heir);
                carriesPower = false;
            }
        });
    }

    // What to do next

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        boolean inRange = distance <= STONE.reach() && hasLineOfSight(target);
        if (isHelper()) {
            return inRange ? throwing(STONE, List.of(0), Vec3.ZERO) : null;
        }
        long now = level().getGameTime();
        boolean isBusy = fellows().stream().anyMatch(monkey -> monkey.isAlive() && now < monkey.busyUntil);
        Vec3 hanging = isBusy ? null : hangingOver(target);
        if (hanging != null) {
            leapTo = hanging;
            return DROP;
        }
        if (now >= nextHop) {
            if (fellows().stream().anyMatch(monkey -> now - monkey.lastHop < HOP_EVERY)) {
                // It doesn't throw instead, or it would miss its turn again and again.
                return null;
            }
            BlockPos perch = nextPerch(target);
            isStranded = perch == null;
            nextHop = now + (perch == null ? LOOK_AGAIN : hopInterval());
            if (perch != null) {
                lastHop = now;
                return leaping(HOP, Vec3.atBottomCenterOf(perch));
            }
        }
        // First, because those who leap and climb would hardly ever all be ready otherwise.
        if (!isBusy && inRange && now >= nextThree && random.nextInt(4) == 0 && callThree(target, now)) {
            return THREE;
        }
        Attack close = isBusy ? null : upClose(target, distance, now);
        if (close != null || isDown(now)) {
            return close;
        }
        // Chance decides whose turn it is.
        if (isBusy || !inRange || random.nextInt(8) != 0) {
            return null;
        }
        return throwing(isRare() && arrows() >= 3 && random.nextInt(3) > 0 ? BARRAGE : STONE, List.of(0), Vec3.ZERO);
    }

    /** Whether it has leapt down and isn't done there yet. */
    private boolean isDown(long now) {
        return now < downUntil;
    }

    /** Fights on the ground from now on. Another leap from there doesn't make it stay longer, or it would never climb again. */
    private void stayDown(long now) {
        if (!isDown(now)) {
            downUntil = now + STAYS_DOWN;
            nextHop = downUntil;
        }
    }

    /** What it does with its claws: strikes who is in reach, or leaps down at who isn't. Null if it is no time for either. */
    private @Nullable Attack upClose(LivingEntity target, double distance, long now) {
        if (distance < RAKE.reach() && Math.abs(target.getY() - getY()) < 1.5) {
            return choose().add(true, RAKE, 3).add(lastAttack() != FRENZY, FRENZY, isCrowded() ? 5 : 2).pick();
        }
        double away = target.position().subtract(position()).horizontalDistance();
        boolean itsTurn = fellows().stream().noneMatch(monkey -> now < monkey.nextPounce);
        if (!itsTurn || away < POUNCE_FROM || distance > SWING.reach() || !target.onGround() || !hasLineOfSight(target)
                || random.nextInt(8) != 0) {
            return null;
        }
        boolean canSwing = planSwing(target.position());
        if (!canSwing && distance > POUNCE.reach()) {
            return null;
        }
        nextPounce = now + POUNCE_EVERY;
        return choose().add(canSwing, SWING, 4).add(isRare(), SLAM, 3).add(true, POUNCE, 3).pick();
    }

    /** From one of its hops to its next: long enough that each of the others has its turn in between. */
    private int hopInterval() {
        return isAlone() && isWeak() ? WEAK_HOP_EVERY : Math.max(OWN_HOP_EVERY, HOP_EVERY * fellows().size());
    }

    @Override
    protected int restAfter(Attack attack) {
        if (isHelper()) {
            // One stone every 1.5 s, because it has only a short time to be useful in.
            return 1;
        }
        return attack.damage() > 0 || attack == CATCH ? super.restAfter(attack) : 10;
    }

    @Override
    protected float turnSpeed() {
        // It looks where it leaps, and while it wobbles it has other worries.
        return currentAttack() == HOP || currentAttack() == SLIP || currentAttack() == WOBBLE ? 0 : super.turnSpeed();
    }

    /** Waits for its turn on the perch, and copies the player. Only walks if there is nothing to hop to. */
    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        long now = level().getGameTime();
        if (isHelper() ? distance > 8 || !hasLineOfSight(target) : isStranded || isDown(now)) {
            super.moveInFight(target, distance);
        } else if (tickCount % 10 == 0) {
            getNavigation().stop();
        }
        if (sawJump && now >= nextCopy && !isHelper() && onGround()) {
            nextCopy = now + COPY_PAUSE;
            startAttack(leaping(JUMP, position()));
        }
    }

    @Override
    protected boolean canReach(LivingEntity target) {
        return distanceTo(target) <= STONE.reach() && hasLineOfSight(target) || super.canReach(target);
    }

    // Copying

    @Override
    public void aiStep() {
        // Only on for the ticks of a leap, whatever ends it.
        noPhysics = false;
        sawJump = false;
        LivingEntity model = isHelper() ? owner() : getTarget();
        if (level() instanceof ServerLevel && isAlive()) {
            if (model != null) {
                watch(model);
            } else {
                setShiftKeyDown(false);
            }
        }
        super.aiStep();
        if (level() instanceof ServerLevel) {
            if (arrow != null && currentAttack() != CATCH) {
                letGo();
            }
            if (tickCount % ARROW_EVERY == 0 && currentAttack() != BARRAGE) {
                setArrows(arrows() + 1);
            }
            if (tickCount % 40 == 0 && getTarget() != null && !isHelper()
                    && (getTarget().level() != level() || distanceTo(getTarget()) > GIVE_UP)) {
                // The game does this only for one that found the player itself, not for one that another called.
                setTarget(null);
            }
        }
    }

    /** Notes when the player jumps, and sneaks shortly after the player does. */
    private void watch(LivingEntity model) {
        boolean onGround = model.onGround();
        // Asks for the key as well, because walking off an edge is no jump.
        if (targetWasOnGround && !onGround && model instanceof ServerPlayer player && player.getLastClientInput().jump()) {
            long now = level().getGameTime();
            sawJump = now - lastJump >= FRESH_JUMP;
            lastJump = now;
        }
        targetWasOnGround = onGround;
        otherStance = model.isShiftKeyDown() == isShiftKeyDown() ? 0 : otherStance + 1;
        if (otherStance >= SNEAK_DELAY) {
            otherStance = 0;
            setShiftKeyDown(model.isShiftKeyDown());
        }
    }

    // Attacks

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == HOP || attack == SLIP || attack == JUMP) {
            tickLeap(attack, tick);
        } else if (attack == POUNCE || attack == SLAM) {
            tickPounce(level, attack, tick);
        } else if (attack == SWING) {
            tickSwing(level, tick);
        } else if (attack == RAKE || attack == FRENZY) {
            tickClaws(level, attack, tick);
        } else if (attack == STONE || attack == THREE || attack == BARRAGE) {
            tickThrow(level, attack, tick);
        } else if (attack == DROP) {
            tickDrop(level, tick);
        } else if (attack == CATCH) {
            tickCatch(tick);
        } else if (attack == RAGE && (tick == 8 || tick == 19)) {
            // As its fists come down.
            playSound(MockmonkeyModule.SLAM, 0.7F, 1.2F);
            if (tick == 8) {
                playSound(MockmonkeyModule.SCREAM, 1, getVoicePitch());
            }
        } else if (attack == WOBBLE && sawJump) {
            startAttack(leaping(SLIP, besideThePerch()));
        }
    }

    // Leaps

    /** Prepares a leap to this place. */
    private Attack leaping(Attack leap, Vec3 to) {
        leapFrom = position();
        leapTo = to;
        Vec3 way = to.subtract(leapFrom);
        if (way.horizontalDistanceSqr() > 0.01) {
            // An attack begins in the direction of the body.
            yBodyRot = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        }
        boolean hangs = leap == HOP && way.horizontalDistance() >= 2.5 && Perches.hasHold(level(), leapFrom.lerp(to, 0.5), HOP_VINE)
                && Perches.isClear(level(), p -> Perches.onVine(leapFrom, leapTo, p), leapFrom.distanceTo(to));
        entityData.set(DATA_VINE, hangs ? (float) HOP_VINE : 0);
        return leap;
    }

    /** How long its liana is while it hops or swings on one, in blocks from its feet, for drawing. 0 without one. */
    public float vine() {
        return entityData.get(DATA_VINE);
    }

    /** How far its liana hangs to the side this many ticks after the start of its swing, in radians: at first behind it. */
    public float swingAngle(float ticks) {
        double progress = Math.clamp((ticks - SWING.windUp()) / SWING.active(), 0, 1);
        return (float) (entityData.get(DATA_ANGLE) * Math.cos(progress * Math.PI) * (progress > 0.5 ? SPENT : 1));
    }

    private void tickLeap(Attack attack, int tick) {
        if (tick == 0 && attack != JUMP) {
            playSound(MockmonkeyModule.RUSTLE, 1, getVoicePitch());
        }
        if (tick >= LIFT_OFF && tick < LANDING) {
            double progress = (tick - LIFT_OFF + 1.0) / (LANDING - LIFT_OFF);
            fly(attack == HOP && vine() > 0 ? Perches.onVine(leapFrom, leapTo, progress) : Perches.onLeap(leapFrom, leapTo, progress));
        } else if (tick == LANDING) {
            setDeltaMovement(Vec3.ZERO);
            if (attack == HOP) {
                playSound(MockmonkeyModule.RUSTLE, 1, getVoicePitch() * 1.2F);
                startAttack(WOBBLE);
            } else if (attack == JUMP || !open(OPEN)) {
                // It fell a moment ago and knows the trick by now.
                startAttack(RAGE);
            }
        }
    }

    /** Is at this place after the tick, whatever leaves are in the way. */
    private void fly(Vec3 to) {
        noPhysics = true;
        setDeltaMovement(to.subtract(position()));
    }

    /**
     * The next place to sit: a perch at the right height, with a clear view, if there is one. If it already has the only
     * one, it hops on the spot, so that it wobbles there too and can be brought down. Null if it can't get anywhere.
     */
    private @Nullable BlockPos nextPerch(LivingEntity target) {
        Level level = level();
        // On the ground anything is better, and so it is where it can't see the player.
        boolean hasPerch = Perches.isPerch(level, blockPosition());
        boolean sees = hasLineOfSight(target);
        List<BlockPos> spots = new ArrayList<>();
        for (int i = 0; i < PLACES; i++) {
            BlockPos column = blockPosition().offset(random.nextIntBetweenInclusive(-HOP_RANGE, HOP_RANGE), 0,
                    random.nextIntBetweenInclusive(-HOP_RANGE, HOP_RANGE));
            if (!level.isLoaded(column) || column.closerThan(blockPosition(), 2)) {
                continue;
            }
            for (BlockPos pos = column.above(5); pos.getY() >= column.getY() - 6; pos = pos.below()) {
                if (hasPerch && sees ? Perches.isPerch(level, pos) : Perches.isSpot(level, pos)) {
                    spots.add(pos);
                }
            }
        }
        spots.sort(Comparator.comparingDouble(pos -> drawback(pos, target)));
        BlockPos blind = null;
        for (BlockPos pos : spots) {
            Vec3 feet = Vec3.atBottomCenterOf(pos);
            if (!Perches.canLeap(level, position(), feet) || !level.getEntitiesOfClass(Mockmonkey.class, new AABB(pos)).isEmpty()) {
                continue;
            }
            Vec3 eyes = feet.add(0, getEyeHeight(), 0);
            if (level.clip(new ClipContext(eyes, target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
                    .getType() == HitResult.Type.MISS) {
                return pos;
            }
            blind = blind == null ? pos : blind;
        }
        // After a few hops from one place without a view to the next it climbs down and comes for its target on foot.
        blindHops = sees ? 0 : blindHops + 1;
        return sees && hasPerch ? blockPosition() : sees || blindHops > MOST_BLIND_HOPS ? null : blind;
    }

    /** How bad a place is to throw stone from. */
    private double drawback(BlockPos pos, LivingEntity target) {
        double height = pos.getY() - target.getY();
        double distance = Math.sqrt(target.distanceToSqr(pos.getX() + 0.5, target.getY(), pos.getZ() + 0.5));
        return (Perches.isPerch(level(), pos) ? 0 : 20)
                + Math.max(0, Perches.LOWEST - height) + Math.max(0, height - Perches.HIGHEST)
                + Math.max(0, 4 - distance) + Math.max(0, distance - 12);
    }

    /** Where it comes down when it misses the branch: the ground below, a step or a few to one side, or else the water. */
    private Vec3 besideThePerch() {
        List<BlockPos> columns = new ArrayList<>();
        for (BlockPos column : BlockPos.betweenClosed(blockPosition().offset(-4, 0, -4), blockPosition().offset(4, 0, 4))) {
            if (!column.equals(blockPosition())) {
                columns.add(column.immutable());
            }
        }
        Collections.shuffle(columns);
        // Any of the near ones first.
        columns.sort(Comparator.comparing(column -> !column.closerThan(blockPosition(), 3)));
        Vec3 water = null;
        for (BlockPos column : columns) {
            for (BlockPos pos = column; pos.getY() > column.getY() - 20 && level().isLoaded(pos); pos = pos.below()) {
                boolean onGround = Perches.isSpot(level(), pos) && !Perches.isPerch(level(), pos);
                boolean onWater = Perches.isFree(level(), pos) && level().getFluidState(pos.below()).is(FluidTags.WATER);
                if (onGround || onWater) {
                    Vec3 feet = Vec3.atBottomCenterOf(pos);
                    if (Perches.canLeap(level(), position(), feet)) {
                        if (onGround) {
                            return feet;
                        }
                        water = feet;
                    }
                    break;
                }
            }
        }
        // Over a chasm or lava it only falls on its back.
        return water == null ? position() : water;
    }

    // Throwing

    private Attack throwing(Attack attack, List<Integer> which, Vec3 line) {
        stones = which;
        across = line;
        return attack;
    }

    /** Lets all that can see the player throw at once. Returns false if it takes more monkeys. */
    private boolean callThree(LivingEntity target, long now) {
        boolean lastStand = isAlone() && isWeak();
        if (beastLevel() < 3 && !lastStand) {
            return false;
        }
        List<Mockmonkey> throwers = new ArrayList<>(List.of(this));
        for (Mockmonkey monkey : fellows()) {
            if (monkey != this && monkey.isAlive() && !monkey.isOpen() && monkey.currentAttack() == null
                    && monkey.distanceTo(target) <= THREE.reach() && monkey.hasLineOfSight(target)) {
                throwers.add(monkey);
            }
        }
        if (throwers.size() < 2 && !lastStand) {
            return false;
        }
        Vec3 line = target.position().subtract(position()).multiply(1, 0, 1).normalize().yRot((float) Math.PI / 2);
        List<List<Integer>> shares = new ArrayList<>();
        throwers.forEach(monkey -> shares.add(new ArrayList<>()));
        for (int i = 0; i < 3; i++) {
            shares.get(i % throwers.size()).add(i - 1);
        }
        for (int i = 0; i < throwers.size(); i++) {
            throwers.get(i).throwing(THREE, shares.get(i), line);
            if (throwers.get(i) != this) {
                throwers.get(i).startAttack(THREE);
            }
        }
        fellows().forEach(monkey -> monkey.nextThree = now + THREE_EVERY);
        return true;
    }

    private void tickThrow(ServerLevel level, Attack attack, int tick) {
        LivingEntity target = getTarget();
        if (tick == 0) {
            busyUntil = level.getGameTime() + (attack == STONE ? TURN : attack.windUp() + attack.active());
            playSound(MockmonkeyModule.CHATTER, attack == THREE ? 2 : 1.5F, getVoicePitch());
        }
        if (attack == BARRAGE && (tick == GRAB || tick == GRAB + 15 || tick == GRAB + 25)) {
            // Its hand is on the next arrow.
            setArrows(arrows() - 1);
            playSound(MockmonkeyModule.CATCH, 1, 0.8F);
        }
        if (tick == attack.windUp() + RELEASE
                || attack == BARRAGE && (tick == BARRAGE.windUp() + RELEASE + AGAIN || tick == BARRAGE.windUp() + RELEASE + 2 * AGAIN)) {
            if (attack == BARRAGE && target != null) {
                turnAim(target.position(), 180);
                nextStrike();
            }
            if (target != null) {
                // Where the player will be if they just run on. The stone is slow enough to stop or turn meanwhile.
                Vec3 at = ahead(target, MonkeyStone.flightTicks(target.position().subtract(hand())));
                for (int side : stones) {
                    MonkeyStone.fling(level, this, hand(), at.add(across.scale(side * SPREAD)).add(0, target.getBbHeight() / 2, 0), attack == BARRAGE);
                }
                playSound(MockmonkeyModule.THROW, 1, getVoicePitch());
            }
            if (isHelper()) {
                endEarly();
            }
        }
    }

    /** How many arrows still stick in the back of a rare one. */
    public int arrows() {
        return entityData.get(DATA_ARROWS);
    }

    private void setArrows(int count) {
        entityData.set(DATA_ARROWS, Math.clamp(count, 0, ARROWS));
    }

    /** Where it lets go of what it throws: in front of its head, outside its own hitbox. */
    private Vec3 hand() {
        return getEyePosition().add(aim().scale(0.7)).add(0, 0.2, 0);
    }

    /** Whether its stone hits this creature instead of flying past. */
    boolean canPelt(Entity entity) {
        return entity instanceof LivingEntity creature && canStrike(creature);
    }

    void onStoneHit(MonkeyStone stone, LivingEntity victim) {
        if (isAlive()) {
            strike(victim, stone.isArrow() ? BARRAGE : STONE, isHelper() ? strikeSource() : damageSources().mobProjectile(stone, this));
        }
    }

    // Its claws

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == SWING ? AIM_LOCK + SWING.active() / 2.0 : attack == POUNCE || attack == SLAM ? AIM_LOCK + attack.active() : 0;
    }

    /**
     * Works out how it swings through this place on the ground. False if it sits too low or too far away for that, if there
     * is nothing up there that a liana could hang from, or if something is in the way.
     */
    private boolean planSwing(Vec3 place) {
        Vec3 low = place.add(0, 0.2, 0);
        double height = getY() - low.y;
        double away = low.subtract(position()).horizontalDistance();
        if (height < 2 || height > away * STEEPEST || height < away * FLATTEST) {
            return false;
        }
        leapFrom = position();
        lowest = low;
        double length = (away * away + height * height) / (2 * height);
        entityData.set(DATA_VINE, (float) length);
        entityData.set(DATA_ANGLE, (float) (2 * Math.atan(height / away)));
        // Up to a little past the player. What is behind them makes it let go earlier.
        return Perches.hasHold(level(), low, length) && Perches.isClear(level(), p -> onSwing(p * 0.6), away * 1.3);
    }

    /** Where its feet are on its swing, from 0 at the start to 1 at the highest point on the other side. */
    private Vec3 onSwing(double progress) {
        double angle = swingAngle((float) (SWING.windUp() + progress * SWING.active()));
        Vec3 way = lowest.subtract(leapFrom).multiply(1, 0, 1).normalize();
        // It jumps off, or it would go down through its own branch.
        double jump = progress < JUMPS_OFF ? 1.1 * Math.sin(Math.PI * progress / JUMPS_OFF) : 0;
        return lowest.add(way.scale(-vine() * Math.sin(angle))).add(0, vine() * (1 - Math.cos(angle)) + jump, 0);
    }

    private void tickSwing(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick == 0) {
            busyUntil = level.getGameTime() + SWING.length();
            canLand = false;
            playSound(MockmonkeyModule.CHATTER, 2, getVoicePitch());
            playSound(MockmonkeyModule.RUSTLE, 1.5F, 0.7F);
        }
        if (tick == SWING.windUp() - AIM_LOCK && target != null) {
            canLand = planSwing(landing(aimedPlace(SWING, target)));
        }
        if (tick == SWING.windUp() && !canLand) {
            stopAttack();
        } else if (SWING.isActive(tick)) {
            if (tick == SWING.windUp()) {
                playSound(MockmonkeyModule.SCREAM, 1.5F, getVoicePitch() * 1.2F);
            }
            double progress = (tick - SWING.windUp() + 1.0) / SWING.active();
            Vec3 next = onSwing(progress);
            if (progress > 0.5 && !Perches.isOpenAt(level, next)) {
                // Against a trunk or a wall: it lets go here.
                endEarly();
                return;
            }
            fly(next);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
                    getBoundingBox().inflate(0.35, 0.2, 0.35).expandTowards(getDeltaMovement()))) {
                strike(victim, SWING);
                if (currentAttack() != SWING) {
                    // A shield threw it off.
                    return;
                }
            }
        } else if (tick == SWING.windUp() + SWING.active()) {
            setDeltaMovement(aim().scale(0.25));
            stayDown(level.getGameTime());
        }
    }

    /** Whoever hits it on its liana knocks it off, and an arrow that hits a rare one stays in its back. */
    @Override
    protected void actuallyHurt(ServerLevel level, DamageSource source, float amount) {
        super.actuallyHurt(level, source, amount);
        if (source.getDirectEntity() instanceof AbstractArrow) {
            setArrows(arrows() + 1);
        } else if (currentAttack() == SWING && SWING.isActive(attackTicks()) && isAlive() && source.getDirectEntity() instanceof LivingEntity) {
            fallOff();
            openByChance(KNOCKED_OFF);
        }
    }

    private void fallOff() {
        setDeltaMovement(aim().scale(-0.3).add(0, 0.1, 0));
        stayDown(level().getGameTime());
        playSound(MockmonkeyModule.RUSTLE, 1.5F, 0.6F);
    }

    /** Flies to where the player will be if they just run on, and hurts whoever it touches or, with its fists, all around. */
    private void tickPounce(ServerLevel level, Attack attack, int tick) {
        LivingEntity target = getTarget();
        if (tick == 0) {
            busyUntil = level.getGameTime() + attack.length();
            canLand = false;
            playSound(attack == SLAM ? MockmonkeyModule.SCREAM : MockmonkeyModule.CHATTER, 2, getVoicePitch());
        }
        if (tick == attack.windUp() - AIM_LOCK && target != null) {
            leapFrom = position();
            leapTo = landing(aimedPlace(attack, target));
            canLand = Perches.canLeap(level, leapFrom, leapTo) && level.noCollision(this, getDimensions(getPose()).makeBoundingBox(leapTo));
        }
        if (tick == attack.windUp() && !canLand) {
            stopAttack();
        } else if (attack.isActive(tick)) {
            fly(Perches.onLeap(leapFrom, leapTo, (tick - attack.windUp() + 1.0) / attack.active()));
            if (attack == POUNCE) {
                // As far as it gets in this tick, or a player could stand between two steps.
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
                        getBoundingBox().inflate(0.3, 0, 0.3).expandTowards(getDeltaMovement()))) {
                    strike(victim, POUNCE);
                    if (currentAttack() != POUNCE) {
                        // A shield threw it back.
                        return;
                    }
                }
            }
        } else if (tick == attack.windUp() + attack.active()) {
            setDeltaMovement(Vec3.ZERO);
            stayDown(level.getGameTime());
            if (attack == SLAM) {
                playSound(MockmonkeyModule.SLAM, 1.5F, 0.8F);
                WarningParticles.send(level, new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(getBlockPosBelowThatAffectsMyMovement())),
                        getX(), getY() + 0.2, getZ(), 60, SLAM_RADIUS / 2, 0.1, SLAM_RADIUS / 2, 0.2);
                strikeAround(position(), SLAM_RADIUS, SLAM);
            }
        }
    }

    /** The ground at or a little below this place. */
    private Vec3 landing(Vec3 place) {
        BlockPos pos = BlockPos.containing(place.add(0, 0.1, 0));
        for (int i = 0; i < 4 && Perches.isFree(level(), pos.below()); i++) {
            pos = pos.below();
        }
        return new Vec3(place.x, pos.getY() == Mth.floor(place.y + 0.1) ? place.y : pos.getY(), place.z);
    }

    private void tickClaws(ServerLevel level, Attack attack, int tick) {
        if (tick == 0) {
            busyUntil = level.getGameTime() + attack.windUp() + attack.active();
            playSound(MockmonkeyModule.CHATTER, 1.5F, getVoicePitch());
        }
        if (!attack.isActive(tick)) {
            return;
        }
        int sinceBlow = (tick - attack.windUp()) % BLOW;
        if (sinceBlow == 0) {
            nextStrike();
            playSound(MockmonkeyModule.CLAWS, 1, 1);
        }
        if (attack == FRENZY) {
            LivingEntity target = getTarget();
            if (target != null) {
                // Slowly enough that a step to the side still gets out of its way.
                turnAim(target.position(), 5);
            }
            dash(sinceBlow < 4 && target != null && distanceTo(target) > 1.3 ? 0.28 : 0);
        }
        if (sinceBlow < RAKE.active()) {
            strikeInFront(attack, 110);
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == SWING) {
            toss(victim, aim(), 1);
            Targets.lift(victim, 0.35);
        } else if (attack == POUNCE) {
            toss(victim, aim(), 0.5);
        } else if (attack == SLAM) {
            Targets.lift(victim, 1.2);
        }
    }

    /** Whoever holds a shield against its leap or its feet knocks it on its back. */
    @Override
    protected void blockedByItem(LivingEntity defender, DamageSource source, float damage, boolean fullyBlocked) {
        super.blockedByItem(defender, source, damage, fullyBlocked);
        if (currentAttack() == SWING) {
            fallOff();
            openByChance(THROWN_BACK);
        } else if (currentAttack() == POUNCE) {
            setDeltaMovement(aim().scale(-0.4).add(0, 0.2, 0));
            stayDown(level().getGameTime());
            openByChance(THROWN_BACK);
        }
    }

    // The drop

    /** The place under its branch from which it can fall on the player, or null. */
    private @Nullable Vec3 hangingOver(LivingEntity target) {
        if (target.position().subtract(position()).horizontalDistance() > DROP.reach() || getY() < target.getY() + Perches.LOWEST) {
            return null;
        }
        BlockPos below = blockPosition().below();
        for (int i = 0; i < 4 && !Perches.isFree(level(), below); i++) {
            below = below.below();
        }
        double hangs = HANGS * getScale();
        Vec3 feet = new Vec3(getX(), below.getY() + 1 - hangs, getZ());
        // High enough to be seen hanging there.
        boolean overHead = feet.y >= target.getY() + target.getBbHeight();
        // It needs room up to its tail, which is just below the branch.
        AABB room = getDimensions(getPose()).makeBoundingBox(feet).expandTowards(0, hangs - getBbHeight() - 0.05, 0);
        return overHead && level().noCollision(this, room) ? feet : null;
    }

    private void tickDrop(ServerLevel level, int tick) {
        if (tick == 0) {
            busyUntil = level.getGameTime() + DROP.length();
            playSound(MockmonkeyModule.CHATTER, 1.5F, getVoicePitch());
        }
        if (tick < DROP.windUp()) {
            fly(leapTo);
        } else if (DROP.isActive(tick)) {
            if (tick > DROP.windUp() && onGround()) {
                endEarly();
                return;
            }
            setDeltaMovement(0, -DROP_SPEED, 0);
            // As far as it falls in this tick, or a player could stand between two steps.
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
                    getBoundingBox().inflate(0.2, 0, 0.2).expandTowards(0, -DROP_SPEED, 0))) {
                strike(victim, DROP);
            }
        }
    }

    // The caught arrow

    /** It plucks the first arrow out of the air, if it has a hand free. */
    @Override
    public ProjectileDeflection deflection(Projectile projectile) {
        if (projectile instanceof AbstractArrow shot && shot.is(EntityTypeTags.ARROWS) && shot.getOwner() instanceof Player
                && level() instanceof ServerLevel && isAlive() && !hasCaught && !isBorrowed() && !isNoAi() && !isOpen() && currentAttack() == null) {
            return (caught, by, random, power) -> catchArrow(shot);
        }
        return super.deflection(projectile);
    }

    private void catchArrow(AbstractArrow shot) {
        hasCaught = true;
        arrow = shot;
        if (getTarget() == null && shot.getOwner() instanceof Player shooter && canAttack(shooter)) {
            setTarget(shooter);
        }
        startAttack(CATCH);
        holdArrow();
        playSound(MockmonkeyModule.CATCH, 1, getVoicePitch());
    }

    private void tickCatch(int tick) {
        if (arrow == null) {
            return;
        }
        LivingEntity target = getTarget();
        if (arrow.isRemoved()) {
            // Somebody took it out of the hand.
            arrow = null;
        } else if (tick < CATCH.windUp()) {
            holdArrow();
        } else if (target == null) {
            letGo();
        } else {
            AbstractArrow shot = arrow;
            letGo();
            shot.setOwner(this);
            Vec3 speed = MonkeyStone.throwTo(target.position().add(0, target.getBbHeight() / 2, 0).subtract(shot.position()), false);
            shot.shoot(speed.x, speed.y, speed.z, (float) speed.length(), 0);
            weaken(shot, target);
            playSound(MockmonkeyModule.THROW, 1, getVoicePitch());
        }
    }

    /** Gives the arrow the damage of an ordinary one. The enchantments of its bow still count, but only up to the limit. */
    private void weaken(AbstractArrow shot, LivingEntity target) {
        float usual = 2;
        ItemStack bow = shot.getWeaponItem();
        float enchanted = bow == null || !(level() instanceof ServerLevel level) ? usual
                : EnchantmentHelper.modifyDamage(level, bow, target, damageSources().arrow(shot, this), usual);
        // The game multiplies by the speed at the hit and rounds up. On the way down the arrow gets faster.
        double fastest = Math.sqrt(shot.getDeltaMovement().lengthSqr() + 0.1 * Math.max(0, shot.getY() - target.getY()));
        shot.setBaseDamage(usual - Math.max(0, enchanted - (MOST_ARROW_DAMAGE - 0.1) / fastest));
    }

    private void holdArrow() {
        // Without this it would fall, or stick in a block.
        arrow.setNoPhysics(true);
        arrow.setCritArrow(false);
        // In the right hand, which the animation holds out to the side.
        Vec3 right = aim().yRot((float) -Math.PI / 2);
        arrow.setPos(position().add(right.scale(0.5).subtract(aim().scale(0.15)).add(0, 0.5, 0).scale(getScale())));
        // Hardly any movement, but the game turns such an arrow against it, so this points it at the player.
        arrow.setDeltaMovement(aim().scale(-0.01));
        arrow.needsSync = true;
    }

    /**
     * Makes the arrow an ordinary one again, however this came about. It leaves from the front, like the stone: beside the
     * monkey there may be a wall, and straight down it would stay lying on the perch.
     */
    private void letGo() {
        if (arrow != null) {
            arrow.setNoPhysics(false);
            arrow.setPos(hand());
            arrow = null;
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (level() instanceof ServerLevel) {
            letGo();
            if (reason == RemovalReason.DISCARDED && !isBorrowed()) {
                // It despawned, and the others may still be there.
                passOnPower();
            }
        }
        super.remove(reason);
    }

    // Falling

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public int getMaxFallDistance() {
        return 16;
    }

    // Saving

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("Troop", UUIDUtil.CODEC, troop);
        output.putBoolean("CarriesPower", carriesPower);
        output.putBoolean("HasCaught", hasCaught);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        troop = input.read("Troop", UUIDUtil.CODEC).orElse(null);
        carriesPower = input.getBooleanOr("CarriesPower", true);
        hasCaught = input.getBooleanOr("HasCaught", false);
    }
}
