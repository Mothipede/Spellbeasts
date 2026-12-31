package dev.spellbeasts.beast.stormheron;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.GroundMark;
import dev.spellbeasts.beast.SpellBoss;
import dev.spellbeasts.lightning.Lightning;
import dev.spellbeasts.lightning.LightningModule;
import dev.spellbeasts.util.Later;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The spell boss of the water, the wetlands and the mountains. It keeps its distance and calls lightning on its prey, fences it in
 * with bolts, lets them march across the land, and comes down from above with its beak first. A lightning rod sends the bolt back
 * into it.
 */
public final class Stormheron extends SpellBoss {
    static final Attack CALL = new Attack("call", 30, 1, 20, 24, 19);
    static final Attack THREE_STEPS = new Attack("call_triple", 24, 25, 24, 24, 14);
    static final Attack SPEAR = new Attack("spear", 14, 4, 20, 4, 15);
    /** Bolts all round its prey, and then one in their middle. */
    static final Attack CAGE = new Attack("call_cage", 30, 21, 20, 24, 16);
    /** A row of bolts that walks from the bird through its prey and on. */
    static final Attack MARCH = new Attack("call_march", 30, 29, 16, 24, 16);
    /** Up into the air and down where its prey will be. */
    static final Attack DIVE = new Attack("dive", 22, 14, 26, 16, 18);

    /** The rings of the three steps appear with the three jerks of the crest, and strike with the three stabs of the beak. */
    private static final int FIRST_STEP = 4;
    private static final int BETWEEN_STEPS = 8;
    private static final int BETWEEN_BOLTS = 12;

    private static final int CAGE_RINGS = 6;
    /** When the cage is drawn, so that there is little time to run through it, and when the bolt in its middle falls. */
    private static final int CAGE_SHOWS = 10;
    private static final int CAGE_CLOSES = 50;

    private static final int MARCH_RINGS = 8;
    private static final double MARCH_STEP = 3;
    /** From one ring to the next. Each fills at once, and the first shows when the aim is fixed. */
    private static final int MARCH_EVERY = 4;

    private static final double DIVE_NEAREST = 5;
    /** How wide the beak and the wings hit where it comes down. */
    private static final double DIVE_WIDTH = 2;
    private static final int DIVE_ARCS = 6;
    /** Blocks a tick, straight up at first and straight down in the end. */
    private static final double DIVE_LEAP = 0.75;

    /** When its quills catch the charge for its call, as in the animation. */
    private static final int CHARGED_AT = 4;
    /** From how high it comes. */
    private static final double CHARGE_FALLS = 9;

    /** Of a ring. Whoever stands with the middle of the body inside is hit. */
    private static final float RADIUS = 1.8F;
    /** When it calls the bolt down on its own feet. */
    private static final float SLAM_RADIUS = 4;
    private static final double SLAM_THROW = 1.1;

    private static final int CALL_EVERY = 70;
    private static final int WEAK_CALL_EVERY = 45;
    private static final int HELPER_CALL_EVERY = 60;

    private static final double NEAREST = 10;
    private static final double FURTHEST = 14;

    /** How far the floor of a room may rise or fall from one place to the next. */
    private static final int STEP_UP = 3;

    private static final int ROD_RANGE = 6;
    /** How close to the rod the bird must be for the charge to jump back. */
    private static final double JUMP_BACK_RANGE = 12;
    private static final int ROD_PAUSE = 10 * 20;
    private static final int STRUCK_DOWN = 80;

    private final List<GroundMark> rings = new ArrayList<>();
    /** Whether the ring of the current {@link #CALL} has stopped following the target. */
    private boolean ringStands;
    /** When each rod that caught a bolt works again, in game time. */
    private final Map<BlockPos, Long> restingRods = new HashMap<>();
    private int calls;
    /** Whether its {@link #CALL} comes down on its own feet. */
    private boolean isSlam;
    private Vec3 cageMiddle = Vec3.ZERO;
    /** How far it goes in each tick of the dive. */
    private Vec3 diveStep = Vec3.ZERO;

    public Stormheron(EntityType<? extends Stormheron> type, Level level) {
        super(type, level);
        // A wader: shallow water is as good as land.
        setPathfindingMalus(PathType.WATER, 0);
        setPathfindingMalus(PathType.WATER_BORDER, 0);
    }

    @Override
    public double getFluidJumpThreshold() {
        // It stands in water up to its belly instead of floating.
        return getBbHeight() * 0.45;
    }

    /**
     * From afar it calls lightning or dives. Whoever comes close gets its beak, and if they stay there, the
     * thunder comes down on its own feet and throws them away from it.
     */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        boolean canCall = canCallOn(target) && distance <= CALL.reach();
        // A helper stays back and calls wherever it can.
        if (isHelper()) {
            return canCall ? CALL : distance < SPEAR.reach() && hasLineOfSight(target) ? SPEAR : null;
        }
        boolean isNear = distance < SPEAR.reach() && hasLineOfSight(target);
        // Nobody can wade out of the first steps of these in time.
        boolean isOnLand = canCall && !isNear && calls > 0 && !target.isInWater();
        Attack next = choose()
                .add(isNear, SPEAR, 3)
                // Once it has used its beak, whoever is still there gets the thunder.
                .add(canCall && (!isNear || canCallOn(this)), CALL, !isNear ? 3 : isCrowded() || lastAttack() == SPEAR ? 6 : 1)
                .add(isOnLand, THREE_STEPS, 3)
                .add(isOnLand, CAGE, 4)
                .add(canCall && !isNear && calls > 0, MARCH, isKeptAway() ? 6 : 4)
                .add(calls > 0 && lastAttack() != DIVE && distance > DIVE_NEAREST && distance < DIVE.reach() && hasLineOfSight(target), DIVE, 5)
                .pick();
        isSlam = isNear && next == CALL;
        return next;
    }

    /** The first ring of the march shows long before the bolt falls, and from then on the row must not turn. */
    @Override
    protected float turnSpeed() {
        return currentAttack() == MARCH && attackTicks() >= MARCH.windUp() - GroundMark.FILL ? 0 : super.turnSpeed();
    }

    /** The dive takes its time, and the bird comes down where its prey is by then. */
    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == DIVE ? AIM_LOCK + DIVE.active() : 0;
    }

    @Override
    protected int restAfter(Attack attack) {
        if (attack == SPEAR || attack == DIVE) {
            return super.restAfter(attack);
        }
        if (isHelper()) {
            return HELPER_CALL_EVERY - CALL.length();
        }
        return isWeak() ? 0 : CALL_EVERY - CALL.length();
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == SPEAR) {
            tickSpear(tick);
            return;
        }
        if (attack == DIVE) {
            tickDive(level, tick);
            return;
        }
        if (tick == 0) {
            calls++;
            rings.clear();
            playSound(StormheronModule.CALL_SOUND, 2, 1);
            playSound(StormheronModule.RUMBLE_SOUND, 0.6F, 1);
        }
        gatherCharge(level, attack, tick);
        if (attack == CALL) {
            tickCall(level, tick);
        } else if (attack == CAGE) {
            tickCage(level, tick);
        } else if (attack == MARCH) {
            tickMarch(level, tick);
        } else {
            tickThreeSteps(level, tick);
        }
    }

    /** Where the quills on its head are. They stand up while it calls. */
    private Vec3 crest() {
        return getEyePosition().add(0, 0.45 * getScale(), 0);
    }

    /** What one sees of its call: sparks climb its quills, more and more of them, after a charge has come down into them. */
    private void gatherCharge(ServerLevel level, Attack attack, int tick) {
        if (tick == CHARGED_AT && !isHelper()) {
            Vec3 quills = position().add(0, getBbHeight() * 0.8, 0).subtract(aim().scale(0.3));
            if (attack == CAGE || attack == MARCH) {
                Lightning.strike(level, quills);
            } else {
                Lightning.arc(level, quills.add(0, CHARGE_FALLS, 0), quills);
            }
        }
        if (tick > CHARGED_AT && tick < attack.windUp() && tick % 2 == 0) {
            Vec3 crest = crest();
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, crest.x, crest.y, crest.z, 1 + 5 * tick / attack.windUp(), 0.12, 0.25, 0.12, 0.02);
        }
    }

    private void tickSpear(int tick) {
        if (tick == SPEAR.windUp()) {
            playSound(StormheronModule.SPEAR_SOUND, 1, 1);
        }
        if (SPEAR.isActive(tick)) {
            strikeInFront(SPEAR, 35);
        }
    }

    /** One ring that follows the target, then stops, fills and is struck. */
    private void tickCall(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick == 0) {
            if (target == null) {
                stopAttack();
                return;
            }
            rings.add(GroundMark.place(this, CALL, GroundMark.Style.BOLT, onGround(level, isSlam ? position() : target.position()), isSlam ? SLAM_RADIUS : RADIUS, CALL.windUp()));
            ringStands = false;
        }
        GroundMark ring = rings.getFirst();
        int left = CALL.windUp() - tick;
        if (left == 0) {
            land(level, ring, CALL);
        } else if (left > 0) {
            // In water it stops at once, because wading is half as fast as walking.
            boolean stops = isSlam || left <= GroundMark.FILL || !isHelper() && target != null && target.isInWater();
            if (stops && !ringStands) {
                ringStands = true;
                ring.fillFor(left);
                warn(level, ring);
            }
            // Mobs don't step aside for a helper's bolt, but they walk, so its ring follows them to the end.
            if (target != null && (isHelper() || !ringStands)) {
                // A little behind the target, so running always helps.
                ring.setPos(onGround(level, ring.position().lerp(target.position(), 0.4)));
            }
        } else if (isWeak() && !isHelper() && tick == WEAK_CALL_EVERY - 1) {
            stopAttack();
        }
    }

    /** Three rings, each where the target will be if it just keeps going. */
    private void tickThreeSteps(ServerLevel level, int tick) {
        for (int step = 0; step < 3; step++) {
            int strikesAt = THREE_STEPS.windUp() + step * BETWEEN_BOLTS;
            if (tick == FIRST_STEP + step * BETWEEN_STEPS) {
                LivingEntity target = getTarget();
                if (target == null) {
                    // The rings that are there already go away with the attack.
                    stopAttack();
                    return;
                }
                int life = strikesAt - tick;
                GroundMark ring = GroundMark.place(this, THREE_STEPS, GroundMark.Style.BOLT, onGround(level, ahead(target, life)), RADIUS, life);
                rings.add(ring);
                warn(level, ring);
            } else if (tick == strikesAt) {
                nextStrike();
                land(level, rings.get(step), THREE_STEPS);
            }
        }
    }

    /** Six rings in a circle round the target. Inside it is safe until the last bolt falls there. */
    private void tickCage(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick == CAGE_SHOWS) {
            if (target == null) {
                stopAttack();
                return;
            }
            for (int i = 0; i < CAGE_RINGS; i++) {
                // They touch, so nobody finds a way between them.
                Vec3 out = Vec3.directionFromRotation(0, 360F * i / CAGE_RINGS).scale(2 * RADIUS);
                addRing(level, CAGE, target.position().add(out), CAGE.windUp() - tick);
            }
            // The place in the middle is kept for the last one.
            cageMiddle = target.position();
        } else if (tick == CAGE.windUp()) {
            rings.forEach(ring -> land(level, ring, CAGE));
            rings.clear();
            addRing(level, CAGE, cageMiddle, CAGE_CLOSES - tick);
        } else if (tick == CAGE_CLOSES) {
            nextStrike();
            land(level, rings.getFirst(), CAGE);
        }
    }

    /** A row of rings along the aim, each a little later than the one before. */
    private void tickMarch(ServerLevel level, int tick) {
        for (int step = 0; step < MARCH_RINGS; step++) {
            int strikesAt = MARCH.windUp() + step * MARCH_EVERY;
            if (tick == strikesAt - GroundMark.FILL) {
                addRing(level, MARCH, position().add(aim().scale((step + 1) * MARCH_STEP)), GroundMark.FILL);
            } else if (tick == strikesAt) {
                nextStrike();
                land(level, rings.get(step), MARCH);
            }
        }
    }

    private void addRing(ServerLevel level, Attack attack, Vec3 at, int life) {
        GroundMark ring = GroundMark.place(this, attack, GroundMark.Style.BOLT, onGround(level, at), RADIUS, life);
        rings.add(ring);
        warn(level, ring);
    }

    /** Up, over and down in a bow, and then its beak sticks in the ground for a while. */
    private void tickDive(ServerLevel level, int tick) {
        int ticks = tick - DIVE.windUp();
        if (tick == 0) {
            playSound(StormheronModule.WING_BEAT_SOUND, 2, 0.8F);
        } else if (ticks == 0) {
            LivingEntity target = getTarget();
            double way = target == null ? DIVE_NEAREST : Math.min(aimedPlace(DIVE, target).subtract(position()).horizontalDistance(), DIVE.reach());
            diveStep = aim().scale(way / DIVE.active());
            playSound(StormheronModule.WING_BEAT_SOUND, 2, 1);
        }
        if (DIVE.isActive(tick)) {
            setDeltaMovement(diveStep.x, DIVE_LEAP * Math.cos(Math.PI * ticks / (DIVE.active() - 1)), diveStep.z);
            fallDistance = 0;
        } else if (ticks == DIVE.active()) {
            setDeltaMovement(Vec3.ZERO);
            playSound(StormheronModule.SPEAR_SOUND, 2, 0.8F);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.3, getZ(), 40, 1, 0.2, 1, 0.2);
            strikeAround(position(), DIVE_WIDTH, DIVE);
            // What was left in its quills goes into the ground round it.
            for (int i = 0; i < DIVE_ARCS; i++) {
                Vec3 out = Vec3.directionFromRotation(0, 360F * i / DIVE_ARCS).scale(DIVE_WIDTH);
                Lightning.arc(level, position().add(0, 1.4, 0), position().add(out).add(0, 0.1, 0));
            }
        }
    }

    /**
     * What its lightning would hit in this column: ground, roof or water. Leaves let it through. Under a roof, such as that of a
     * lair, it doesn't need the sky, and its bolts come down on the floor of the room.
     */
    private Vec3 onGround(ServerLevel level, Vec3 at) {
        if (!isUnderARoof()) {
            return new Vec3(at.x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z)), at.z);
        }
        BlockPos.MutableBlockPos pos = BlockPos.containing(at.x, Math.max(at.y, getY()) + STEP_UP, at.z).mutable();
        for (int down = 0; down < 2 * STEP_UP + 2; down++) {
            BlockState below = level.getBlockState(pos.move(Direction.DOWN));
            if (!below.getCollisionShape(level, pos).isEmpty() && !below.is(BlockTags.LEAVES) || !below.getFluidState().isEmpty()) {
                return new Vec3(at.x, pos.getY() + 1, at.z);
            }
        }
        return at;
    }

    /** One that helps a player can't do that: they could use it anywhere. */
    private boolean isUnderARoof() {
        return !isHelper() && level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, getBlockX(), getBlockZ()) > getY() + getBbHeight();
    }

    /** A click when a ring stands still, and sparks to the rod if one is going to catch the bolt. */
    private void warn(ServerLevel level, GroundMark ring) {
        ring.playSound(LightningModule.RING_SOUND, 1, 1);
        BlockPos rod = findRod(level, ring.position());
        if (rod != null) {
            Lightning.arc(level, ring.position(), Vec3.atCenterOf(rod));
        }
    }

    // The bolt

    private void land(ServerLevel level, GroundMark ring, Attack attack) {
        Vec3 at = ring.position();
        // The quills shoot off what they have gathered, and it comes down there.
        Lightning.arc(level, crest(), crest().add(0, 5, 0));
        BlockPos rod = findRod(level, at);
        if (rod != null) {
            strikeRod(level, rod);
        } else {
            Lightning.strike(level, at);
            // A helper strikes in its owner's name.
            DamageSource source = isHelper() ? strikeSource() : Lightning.damage(ring, this);
            float radius = ring.radius();
            AABB box = AABB.ofSize(at, radius * 2, 6, radius * 2);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, this::canCallOn)) {
                if (Mth.square(victim.getX() - at.x) + Mth.square(victim.getZ() - at.z) < Mth.square(radius)
                        && strike(victim, attack, source) && radius > RADIUS) {
                    toss(victim, victim.position().subtract(at), SLAM_THROW);
                }
            }
        }
        ring.discard();
    }

    /** The bolt goes into the rod instead, and from there into the bird if it stands too close. */
    private void strikeRod(ServerLevel level, BlockPos rod) {
        Vec3 tip = Vec3.atCenterOf(rod);
        Lightning.strike(level, tip);
        BlockState state = level.getBlockState(rod);
        if (state.getBlock() instanceof LightningRodBlock block) {
            // A redstone pulse, as from real lightning.
            block.onLightningStrike(state, level, rod);
        }
        restingRods.put(rod, level.getGameTime() + ROD_PAUSE);
        Later.run(ROD_PAUSE, () -> level.sendParticles(ParticleTypes.ELECTRIC_SPARK, tip.x, tip.y, tip.z, 12, 0.2, 0.4, 0.2, 0.05));
        if (position().distanceTo(tip) <= JUMP_BACK_RANGE) {
            Lightning.arc(level, tip, getEyePosition());
            open(STRUCK_DOWN);
        }
    }

    /** The nearest rod that would catch a bolt falling here, or null. */
    private @Nullable BlockPos findRod(ServerLevel level, Vec3 at) {
        if (isHelper()) {
            return null;
        }
        for (BlockPos pos : BlockPos.withinBoxByManhattanDistance(BlockPos.containing(at), ROD_RANGE, ROD_RANGE, ROD_RANGE)) {
            if (level.getBlockState(pos).is(BlockTags.LIGHTNING_RODS)
                    && Vec3.atCenterOf(pos).distanceTo(at) <= ROD_RANGE
                    && restingRods.getOrDefault(pos, 0L) <= level.getGameTime()
                    && (isUnderARoof() || level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) <= pos.getY() + 1)) {
                return pos.immutable();
            }
        }
        return null;
    }

    /**
     * Whether a bolt would reach it. Leaves and up to three blocks of water don't help. High on a ladder or over
     * the edge of a pillar the bolt would land far below, so there it is out of reach like for any other beast.
     */
    private boolean canCallOn(LivingEntity target) {
        BlockPos ground = BlockPos.containing(onGround((ServerLevel) level(), target.position()));
        double above = ground.getY() - target.getY();
        return above >= -2 && (above <= 1 || above <= 3 && !level().getFluidState(ground.below()).isEmpty());
    }

    @Override
    protected boolean canReach(LivingEntity target) {
        return canCallOn(target) && distanceTo(target) <= CALL.reach() || super.canReach(target);
    }

    // Moving

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (tickCount % 10 != 0) {
            return;
        }
        if (!canCallOn(target) || distance > CALL.reach()) {
            walkTo(target, 1);
        } else if (!isWeak() || distance > FURTHEST) {
            // Wades along a circle around the target, and hurries when the target comes closer.
            Vec3 out = position().subtract(target.position()).multiply(1, 0, 1).normalize();
            Vec3 next = target.position().add(out.yRot(getId() % 2 == 0 ? 0.35F : -0.35F).scale((NEAREST + FURTHEST) / 2));
            getNavigation().moveTo(next.x, next.y, next.z, distance < NEAREST || distance > FURTHEST ? 1 : 0.6);
        } else {
            // Weak: it stands its ground.
            getNavigation().stop();
        }
    }

    // Sounds

    @Override
    public int getAmbientSoundInterval() {
        return 160;
    }
}
