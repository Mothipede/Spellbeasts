package dev.spellbeasts.beast.rimehare;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.Abyss;
import dev.spellbeasts.util.WarningParticles;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Runs past its target and leaves a track of {@link RimePlate ice}, thumps three times, and races back along the same line.
 * Where the ice is broken by then, it goes head over heels and lies open. Where its target has only stepped off the ice, it
 * leaps after them. Up close it kicks, and then stands up and boxes. A rare one also gores with its antlers of ice in three leaps,
 * which get stuck in any wall, and drives them into the ground, where they come up as a star of thorns.
 */
public final class Rimehare extends BeastEntity {
    static final Attack TRACK = new Attack("track", 24, 50, 20, 24, 14);
    static final Attack KICK = new Attack("kick", 12, 3, 12, 2, 11);
    static final Attack BLOOM = new Attack("bloom", 24, 8, 12, 1, 12);
    /** Out of the race, at whoever has left the ice. Often from close by, so there has to be more time to step aside than usual. */
    static final Attack LEAP = new Attack("leap", 16, 9, 14, 8, 12);
    /** After a kick, at whoever has stepped back from it. It hops along on its hind legs, so one step more isn't enough. */
    static final Attack BOX = new Attack("box", 12, 8, 10, 3, 9);
    // Only a rare one has these.
    /** One leap of three. Each has its own wind-up, and only the last its long recovery. */
    static final Attack FRENZY = new Attack("frenzy", 13, 8, 24, 7, 11);
    /** The reach is that of one thorn. */
    static final Attack THORNS = new Attack("thorns", 26, 8, 16, 1, 13);

    // The track. Speeds are blocks a tick, angles degrees.

    static final int MOST_PLATES = 24;
    /** With fewer it isn't worth the run: it gives up and tries again elsewhere. */
    private static final int FEWEST_PLATES = 6;
    /** From the middle of one plate to the next, in blocks. */
    private static final double SPACING = 1;
    /** The same across the edge of a step, where there is no room for its body on either side. */
    private static final double STEP_SPACING = 1.5;
    private static final double LAY_SPEED = 0.35;
    private static final double RACE_SPEED = 0.7;
    private static final double LAY_RANGE = 11;
    /** At low health the track has a loop in it, which leaves less ice for the way there. */
    private static final double LOOP_RANGE = 8;
    /** It sets off this far to one side of its target and then bends back towards it. */
    private static final float START_ANGLE = 40;
    /** It aims this far beside its target: near enough to run over whoever just stands there. */
    private static final double BESIDE = 0.6;
    private static final float BEND = 15;
    private static final float SHARP_BEND = 30;
    /** So many plates follow after it has passed its target for the last time. */
    private static final int RUN_OUT = 6;
    /** Where it looks for ground if there is none straight ahead. */
    private static final float[] DETOURS = {0, 30, -30, 60, -60};
    /** It needs 3 ticks from plate to plate. After this many something is in its way. */
    private static final int STUCK_AFTER = 10;

    private static final double LEAP_SPEED = LEAP.reach() / LEAP.active();
    private static final double LEAP_RISE = 0.3;
    /** Nearer to the line of the track than this, the race itself hits its target. */
    private static final double OFF_THE_ICE = 0.8;
    /** It runs past so many plates before it may leap, so that there always is a race to see first. */
    private static final int PLATES_BEFORE_LEAP = 4;

    /** When its foot comes down in the animation. */
    private static final List<Integer> THUMPS = List.of(5, 12, 19);
    private static final int TUMBLED = 70;

    private static final int BLOOM_LEVEL = 3;
    private static final int BLOOM_INTERVAL = 240;
    private static final int BLOOM_PLATES = 4;

    private static final double KICK_RANGE = 2.4;
    private static final double BOX_RANGE = 3.6;
    private static final double BOX_SPEED = (double) BOX.reach() / BOX.active();
    private static final int REST = 28;

    static final int FRENZY_LEAPS = 3;
    private static final double FRENZY_SPEED = (double) FRENZY.reach() / FRENZY.active();
    private static final double FRENZY_RANGE = 9;
    /** So long it pulls at its antlers when they are stuck in a wall. */
    private static final int STUCK_IN_WALL = 50;
    private static final double THORNS_RANGE = 8;
    /** Between two of its rare attacks, so that it still lays its track in between. */
    private static final int RARE_INTERVAL = 160;
    /** The rays of the star. Between two of them there is room to stand. */
    static final int RAYS = 6;
    static final int THORNS_ON_A_RAY = 7;
    private static final double FIRST_THORN = 1.4;
    private static final double THORN_SPACING = 1.1;
    /** Its first ring comes this late, when it has turned to its target. */
    private static final int THORNS_FROM = 7;
    /** Ticks from one ring of plates to the next. */
    private static final int THORNS_SPREAD = 2;
    private static final ParticleOptions THORN = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState());
    private static final int CHILL_INTERVAL = 4;

    /** The plates it has laid, in this order, also those that are broken by now. Server only, like everything below. */
    private final List<RimePlate> track = new ArrayList<>();
    private boolean isLaying;
    /** Where the next plate goes, or null if the track ends here. */
    private @Nullable Vec3 nextSpot;
    private int ticksToSpot;
    /** The way the track is going. */
    private float heading;
    /** On which side it goes past its target: 1 or -1. Changes with every track. */
    private int side = 1;
    /** How often it still has to pass its target. */
    private int passesLeft;
    private boolean isApproaching;
    private int platesSincePass;
    private long layAgainAt;

    /** Whether the track is ready for the race. */
    private boolean isTrackReady;
    /** The plate it is racing to, as its place in the track. */
    private int racingTo;

    private long bloomAgainAt;
    /** What it did last to someone close by, or null. First it kicks, then it boxes, then it makes room for a track. */
    private @Nullable Attack lastUpClose;

    private long rareAgainAt;
    private boolean isThornsNext;
    private int leapsLeft;
    /** The way of the first ray. */
    private float thornsYaw;
    /** The ice that is about to grow into thorns. */
    private final List<RimePlate> thorns = new ArrayList<>();

    public Rimehare(EntityType<? extends Rimehare> type, Level level) {
        super(type, level);
    }

    // Choosing

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (isHelper()) {
            return distance < KICK_RANGE ? KICK : null;
        }
        if (isLaying) {
            return null;
        }
        if (isTrackReady) {
            isTrackReady = false;
            lastUpClose = null;
            return TRACK;
        }
        if (canBloom(target)) {
            return BLOOM;
        }
        if (distance < KICK_RANGE && lastUpClose == null) {
            lastUpClose = KICK;
            return KICK;
        }
        if (distance < BOX_RANGE && lastUpClose == KICK) {
            lastUpClose = BOX;
            return BOX;
        }
        Attack rare = pickRareAttack(target, distance);
        if (rare != null) {
            return rare;
        }
        if (distance < (isWeak() ? LOOP_RANGE : LAY_RANGE) && onGround() && level().getGameTime() >= layAgainAt
                && getSensing().hasLineOfSight(target)) {
            startTrack(target);
        }
        return null;
    }

    /** By turns, and only now and then. */
    private @Nullable Attack pickRareAttack(LivingEntity target, double distance) {
        if (!isRare() || level().getGameTime() < rareAgainAt || !onGround() || !getSensing().hasLineOfSight(target)
                || distance > (isThornsNext ? THORNS_RANGE : FRENZY_RANGE)) {
            return null;
        }
        rareAgainAt = level().getGameTime() + RARE_INTERVAL;
        isThornsNext = !isThornsNext;
        if (isThornsNext) {
            leapsLeft = FRENZY_LEAPS;
            return FRENZY;
        }
        return THORNS;
    }

    @Override
    protected int restAfter(Attack attack) {
        return REST;
    }

    private boolean canBloom(LivingEntity target) {
        return beastLevel() >= BLOOM_LEVEL && level().getGameTime() >= bloomAgainAt
                && track.stream().filter(RimePlate::isWhole).count() >= BLOOM_PLATES
                && track.stream().anyMatch(plate -> plate.isWhole() && plate.distanceTo(target) < 1.5);
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == TRACK) {
            tickTrack(level, tick);
        } else if (attack == KICK) {
            tickKick(tick);
        } else if (attack == LEAP) {
            tickLeap(level, tick);
        } else if (attack == BOX) {
            tickBox(level, tick);
        } else if (attack == FRENZY) {
            tickFrenzy(level, tick);
        } else if (attack == THORNS) {
            tickThorns(level, tick);
        } else {
            tickBloom(level, tick);
        }
    }

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (isHelper()) {
            circle(target);
        } else if (isLaying) {
            layTrack((ServerLevel) level(), target);
        } else if (distance < 4) {
            makeRoom(target);
        } else if (distance > 9 || !getSensing().hasLineOfSight(target)) {
            super.moveInFight(target, distance);
        } else {
            getNavigation().stop();
        }
    }

    /** Hops off a little way: it needs a run-up. */
    private void makeRoom(LivingEntity target) {
        if (getNavigation().isDone()) {
            Vec3 away = LandRandomPos.getPosAway(this, 8, 4, target.position());
            if (away != null) {
                getNavigation().moveTo(away.x, away.y, away.z, 1.2);
            }
        }
    }

    // Laying the track

    private void startTrack(LivingEntity target) {
        dropTrack();
        getNavigation().stop();
        side = -side;
        heading = yawOf(target.position().subtract(position())) + side * START_ANGLE;
        passesLeft = isWeak() ? 2 : 1;
        isApproaching = true;
        platesSincePass = 0;
        isLaying = true;
        nextSpot = onSnow(position());
        ticksToSpot = 0;
    }

    /** One tick of its run. It moves by itself and not on a path, or it would cut the corners. */
    private void layTrack(ServerLevel level, LivingEntity target) {
        if (horizontalCollision || ++ticksToSpot > STUCK_AFTER) {
            // The way back would end here too.
            giveUpTrack();
            return;
        }
        if (flatTo(nextSpot).length() <= LAY_SPEED) {
            track.add(RimePlate.lay(level, this, nextSpot, heading));
            nextSpot = findNextSpot(target);
            ticksToSpot = 0;
        }
        if (nextSpot != null) {
            Vec3 way = flatTo(nextSpot).normalize();
            face(way);
            moveAlongGround(way.scale(LAY_SPEED));
        } else if (track.size() < FEWEST_PLATES) {
            giveUpTrack();
        } else {
            isLaying = false;
            isTrackReady = true;
            moveAlongGround(Vec3.ZERO);
        }
    }

    /** Where the track goes on, or null if it is long enough or can't. */
    private @Nullable Vec3 findNextSpot(LivingEntity target) {
        Vec3 from = track.getLast().position();
        if (track.size() >= MOST_PLATES || !steer(target.position().subtract(from))) {
            return null;
        }
        for (float detour : DETOURS) {
            Vec3 spot = nextTo(from, heading + detour);
            if (spot != null) {
                heading += detour;
                return spot;
            }
        }
        return null;
    }

    /** The next place in this direction, or null if there is none. */
    private @Nullable Vec3 nextTo(Vec3 from, float yaw) {
        Vec3 way = Vec3.directionFromRotation(0, yaw);
        Vec3 spot = groundAt(from.add(way.scale(SPACING)));
        if (spot != null) {
            return spot;
        }
        // Only if it really goes up or down there, or the track would lead through a fence.
        spot = groundAt(from.add(way.scale(STEP_SPACING)));
        return spot != null && Math.abs(spot.y - from.y) > 0.5 ? spot : null;
    }

    /**
     * Turns the track for its next plate: in a curve towards its target, past it, and round behind it. At low health it
     * turns back there and passes once more, across the ice it has just laid.
     *
     * @param toTarget from the last plate
     * @return whether there should be a next plate
     */
    private boolean steer(Vec3 toTarget) {
        platesSincePass++;
        if (isApproaching && toTarget.dot(Vec3.directionFromRotation(0, heading)) <= 0) {
            isApproaching = false;
            passesLeft--;
            platesSincePass = 0;
        }
        float toItsMiddle = yawOf(toTarget);
        if (isApproaching) {
            Vec3 beside = toTarget.add(Vec3.directionFromRotation(0, toItsMiddle + 90 * side).scale(BESIDE));
            turnTowards(yawOf(beside), BEND);
        } else if (passesLeft == 0) {
            heading -= side * BEND;
            return platesSincePass <= RUN_OUT;
        } else if (platesSincePass >= 3) {
            turnTowards(toItsMiddle, SHARP_BEND);
            isApproaching = Mth.degreesDifferenceAbs(heading, toItsMiddle) < 45;
        }
        return true;
    }

    private void turnTowards(float yaw, float most) {
        heading += Math.clamp(Mth.wrapDegrees(yaw - heading), -most, most);
    }

    /** The place for a plate here, at most one step up or down. Null if there is a wall, a drop or a liquid. */
    private @Nullable Vec3 groundAt(Vec3 at) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(at.x, at.y + 1, at.z).mutable();
        // From above its head down to a step below its feet.
        for (int i = 0; i < 4; i++) {
            BlockState state = level().getBlockState(pos);
            // It walks on powder snow, so the answer depends on who asks.
            VoxelShape shape = state.getCollisionShape(level(), pos, CollisionContext.of(this));
            if (!state.getFluidState().isEmpty()) {
                return null;
            }
            if (!shape.isEmpty()) {
                Vec3 ground = new Vec3(at.x, pos.getY() + shape.max(Direction.Axis.Y), at.z);
                AABB body = getBoundingBox().move(ground.subtract(position()));
                // A plate on snow lies a little higher than the feet, so a full step down is a little more than 1.
                return Math.abs(ground.y - at.y) < 1.2 && level().noCollision(this, body) ? onSnow(ground) : null;
            }
            pos.move(Direction.DOWN);
        }
        return null;
    }

    /** On top of the snow here. Its layers look higher than what one stands on, and would hide a plate. */
    private Vec3 onSnow(Vec3 ground) {
        BlockPos pos = BlockPos.containing(ground.add(0, 0.01, 0));
        BlockState state = level().getBlockState(pos);
        return state.is(Blocks.SNOW) ? new Vec3(ground.x, pos.getY() + state.getValue(SnowLayerBlock.LAYERS) / 8.0, ground.z) : ground;
    }

    private void giveUpTrack() {
        dropTrack();
        layAgainAt = level().getGameTime() + 40;
        // Where there is no room for a track, it still has its hind legs.
        lastUpClose = null;
    }

    private void dropTrack() {
        track.forEach(RimePlate::shatter);
        track.clear();
        isLaying = false;
        isTrackReady = false;
    }

    // Moving on the ice

    private Vec3 flatTo(Vec3 place) {
        return place.subtract(position()).multiply(1, 0, 1);
    }

    private static float yawOf(Vec3 way) {
        return (float) Math.toDegrees(Mth.atan2(-way.x, way.z));
    }

    private void face(Vec3 way) {
        float yaw = yawOf(way);
        setYRot(yaw);
        setYHeadRot(yaw);
        yBodyRot = yaw;
    }

    private void moveAlongGround(Vec3 motion) {
        // Pressed down as hard as it runs, or it would sail off every step.
        setDeltaMovement(motion.x, onGround() ? -motion.length() : getDeltaMovement().y, motion.z);
    }

    // The race

    private void tickTrack(ServerLevel level, int tick) {
        int thump = THUMPS.indexOf(tick);
        if (thump == 0) {
            mendTrack(level);
            racingTo = track.size() - 1;
        }
        if (thump >= 0) {
            playSound(RimehareModule.THUMP, 1.5F, 1 + thump * 0.15F);
            WarningParticles.send(level, ParticleTypes.SNOWFLAKE, getX(), getY(), getZ(), 8, 0.3, 0.05, 0.3, 0.05);
        }
        if (tick < TRACK.windUp()) {
            face(track.get(track.size() - 2).position().subtract(track.getLast().position()));
            lightTrack(tick);
        } else if (TRACK.isActive(tick)) {
            race(level);
        } else if (tick == TRACK.windUp() + TRACK.active()) {
            track.forEach(plate -> plate.setLit(false));
        }
    }

    /** Fills the gaps that were made before the first thump. Later ones stay. */
    private void mendTrack(ServerLevel level) {
        track.replaceAll(plate -> {
            if (plate.isWhole()) {
                plate.renew();
                return plate;
            }
            // Not where someone has put a block in the meantime.
            boolean isFree = level.noCollision(AABB.ofSize(plate.position().add(0, 0.5, 0), 0.2, 0.2, 0.2));
            return isFree ? RimePlate.lay(level, this, plate.position(), plate.getYRot()) : plate;
        });
    }

    /** Lights the plates one by one between the first thump and the last, from its own end. */
    private void lightTrack(int tick) {
        int from = THUMPS.getFirst();
        int lit = track.size() * (tick - from) / (THUMPS.getLast() - from);
        for (int i = 0; i < Math.min(lit, track.size()); i++) {
            track.get(track.size() - 1 - i).setLit(true);
        }
    }

    private void race(ServerLevel level) {
        if (tickCount % 4 == 0) {
            playSound(RimehareModule.RUN, 1, 1);
        }
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.1))) {
            strike(victim, TRACK);
        }
        if (leavesTheIce(getTarget())) {
            track.forEach(plate -> plate.setLit(false));
            startAttack(LEAP);
            return;
        }
        // Along the plates, round every bend, as far as it gets in this tick.
        Vec3 way = Vec3.ZERO;
        double left = RACE_SPEED;
        while (racingTo >= 0 && left > 0) {
            RimePlate plate = track.get(racingTo);
            if (!plate.isWhole()) {
                tumble();
                return;
            }
            Vec3 toPlate = flatTo(plate.position()).subtract(way);
            double length = toPlate.length();
            if (length > left) {
                way = way.add(toPlate.scale(left / length));
                left = 0;
            } else {
                way = way.add(toPlate);
                left -= length;
                racingTo--;
            }
        }
        if (way.lengthSqr() > 0) {
            face(way);
        }
        moveAlongGround(way);
        if (racingTo < 0) {
            endEarly();
        } else if (horizontalCollision) {
            // It has run along here before, so somebody has put this in its way. That is as good as a gap.
            tumble();
        }
    }

    /**
     * Whether it leaps at its target now: from the place on the track where it comes nearest to someone who isn't on the
     * ice any more.
     */
    private boolean leavesTheIce(@Nullable LivingEntity target) {
        // Never with a gap ahead: whoever has cut the ice has earned the fall.
        if (target == null || racingTo < 0 || racingTo > track.size() - PLATES_BEFORE_LEAP || !hasLineOfSight(target)
                || !track.subList(0, racingTo + 1).stream().allMatch(RimePlate::isWhole)) {
            return false;
        }
        Vec3 way = flatTo(target.position());
        // After the last plate it comes no nearer, so there it leaps after whoever has run off beyond the ice.
        boolean comesNearer = racingTo > 0
                && track.get(racingTo - 1).position().subtract(target.position()).horizontalDistance() < way.length();
        return way.length() < LEAP.reach() && !comesNearer && !isOnTheIce(target.position())
                && !Abyss.isOnTheWay(level(), position(), way.normalize(), LEAP.reach());
    }

    /** Whether the race goes over this place, on a plate or between two. */
    private boolean isOnTheIce(Vec3 place) {
        for (int i = 1; i < track.size(); i++) {
            Vec3 from = track.get(i - 1).position();
            Vec3 along = track.get(i).position().subtract(from).multiply(1, 0, 1);
            Vec3 to = place.subtract(from).multiply(1, 0, 1);
            double share = Math.clamp(to.dot(along) / along.lengthSqr(), 0, 1);
            if (to.distanceTo(along.scale(share)) < OFF_THE_ICE) {
                return true;
            }
        }
        return false;
    }

    /** Digs its feet in, turns to its target and springs. It lands off the ice, so the race is over. */
    private void tickLeap(ServerLevel level, int tick) {
        if (tick < LEAP.windUp()) {
            moveAlongGround(Vec3.ZERO);
            if (tick == 0) {
                playSound(RimehareModule.THUMP, 1.5F, 1.5F);
                WarningParticles.send(level, ParticleTypes.SNOWFLAKE, getX(), getY(), getZ(), 12, 0.4, 0.1, 0.4, 0.08);
            }
        } else if (LEAP.isActive(tick)) {
            if (tick == LEAP.windUp()) {
                playSound(RimehareModule.KICK, 1, 1.2F);
                setDeltaMovement(0, LEAP_RISE, 0);
            }
            dash(LEAP_SPEED);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.3))) {
                strike(victim, LEAP);
            }
        }
    }

    /** Where its target will be when it gets there. The other attacks stay on the ice or near it. */
    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == LEAP ? AIM_LOCK + distance / LEAP_SPEED : attack == FRENZY ? AIM_LOCK + distance / FRENZY_SPEED : 0;
    }

    /** Head over heels. The rest of the ice stays where it is. */
    private void tumble() {
        track.forEach(plate -> plate.setLit(false));
        moveAlongGround(getDeltaMovement().scale(0.5));
        playSound(RimehareModule.HURT, 1.5F, 0.8F);
        if (!open(TUMBLED)) {
            // It was open a moment ago. The run is over all the same.
            stopAttack();
        }
    }

    // The other attacks

    private void tickKick(int tick) {
        if (tick == KICK.windUp()) {
            playSound(RimehareModule.KICK, 1, 1);
        }
        if (KICK.isActive(tick)) {
            strikeInFront(KICK, 100);
        }
    }

    /** Hops forward on its hind legs and drums on whoever is in front of it with both fists. */
    private void tickBox(ServerLevel level, int tick) {
        // Each fist as it lands in the animation.
        if (BOX.isActive(tick) && (tick - BOX.windUp()) % 3 == 0) {
            playSound(RimehareModule.BOX, 1, 1);
        }
        if (BOX.isActive(tick)) {
            // On the ground like everything it does near its target, so it never sails over an edge by itself.
            moveAlongGround(Abyss.isOnTheWay(level, position(), aim(), 1) ? Vec3.ZERO : aim().scale(BOX_SPEED));
            strikeWhatItTouches(level, BOX, 0.35);
        } else if (tick == BOX.windUp() + BOX.active()) {
            moveAlongGround(Vec3.ZERO);
        }
    }

    private void strikeWhatItTouches(ServerLevel level, Attack attack, double around) {
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(around))) {
            strike(victim, attack);
        }
    }

    /** Three leaps with its antlers down, each at where its target is by then. */
    private void tickFrenzy(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(RimehareModule.SNARL, 1.5F, 1 + 0.12F * (FRENZY_LEAPS - leapsLeft));
            WarningParticles.send(level, ParticleTypes.SNOWFLAKE, getX(), getY(), getZ(), 12, 0.4, 0.1, 0.4, 0.08);
        }
        if (tick < FRENZY.windUp()) {
            moveAlongGround(Vec3.ZERO);
        } else if (FRENZY.isActive(tick)) {
            if (tick == FRENZY.windUp()) {
                playSound(RimehareModule.KICK, 1, 1.2F);
                if (Abyss.isOnTheWay(level, position(), aim(), FRENZY.reach())) {
                    leapsLeft = 0;
                    stopAttack();
                    return;
                }
                setDeltaMovement(0, LEAP_RISE, 0);
            }
            if (tick > FRENZY.windUp() && horizontalCollision) {
                hitWall(level);
                return;
            }
            dash(FRENZY_SPEED);
            strikeWhatItTouches(level, FRENZY, 0.3);
        } else if (tick == FRENZY.windUp() + FRENZY.active() + 2 && --leapsLeft > 0 && getTarget() != null) {
            startAttack(FRENZY);
        }
    }

    /** Its antlers are stuck: whoever had the wall behind them and stepped aside has earned a free blow. */
    private void hitWall(ServerLevel level) {
        leapsLeft = 0;
        setDeltaMovement(0, Math.min(getDeltaMovement().y, 0), 0);
        playSound(RimehareModule.BREAK_PLATE, 1.5F, 0.7F);
        Vec3 antlers = getEyePosition().add(aim().scale(0.8));
        WarningParticles.send(level, THORN, antlers.x, antlers.y, antlers.z, 20, 0.2, 0.2, 0.2, 0.05);
        if (!openByChance(STUCK_IN_WALL)) {
            stopAttack();
        }
    }

    /**
     * It drives its antlers into the ground. Ice runs out from there in six rays, and thorns grow out of all of it at once. Between two rays nothing grows, and a plate
     * that is broken by then stays harmless.
     */
    private void tickThorns(ServerLevel level, int tick) {
        if (tick == 0) {
            thorns.clear();
            playSound(RimehareModule.HUM, 1.5F, 0.7F);
        }
        if (tick < THORNS.windUp()) {
            int since = tick - THORNS_FROM;
            if (since == 0) {
                // It may still turn after its target. The rays stay straight.
                thornsYaw = getYRot();
            }
            if (since >= 0 && since % THORNS_SPREAD == 0 && since / THORNS_SPREAD < THORNS_ON_A_RAY) {
                layRing(level, since / THORNS_SPREAD);
            }
            if (tick == THORNS.windUp() - 6) {
                thorns.forEach(plate -> plate.setLit(true));
            }
        } else if (tick == THORNS.windUp()) {
            playSound(RimehareModule.BLOOM, 1.5F, 0.7F);
            thorns.stream().filter(RimePlate::isWhole).forEach(plate -> {
                strikeAround(plate.position(), THORNS.reach(), THORNS);
                plate.growThorns();
                WarningParticles.send(level, THORN, plate.getX(), plate.getY() + 0.8, plate.getZ(), 12, 0.15, 0.5, 0.15, 0.02);
            });
        } else if (tick == THORNS.windUp() + THORNS.active()) {
            dropThorns();
        }
    }

    /** One plate for each ray, where there is ground at about the same height. */
    private void layRing(ServerLevel level, int ring) {
        for (int ray = 0; ray < RAYS; ray++) {
            float yaw = thornsYaw + ray * 360F / RAYS;
            Vec3 at = position().add(Vec3.directionFromRotation(0, yaw).scale(FIRST_THORN + ring * THORN_SPACING));
            Vec3 ground = groundAt(at);
            if (ground != null) {
                thorns.add(RimePlate.lay(level, this, ground, yaw));
            }
        }
    }

    private void dropThorns() {
        thorns.forEach(RimePlate::shatter);
        thorns.clear();
    }

    /** Fast enough to turn right round before a kick, or it would miss whoever stands in front of it. */
    @Override
    protected float turnSpeed() {
        return 30;
    }

    /** It kicks with its hind legs. */
    @Override
    protected float facing(Attack attack) {
        return attack == KICK ? 180 : 0;
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        // A helper keeps the monster near, or its player would have to run after it.
        if (attack == KICK && !isHelper()) {
            toss(victim, aim(), 0.9);
        }
    }

    private void tickBloom(ServerLevel level, int tick) {
        if (tick == 0) {
            bloomAgainAt = level.getGameTime() + BLOOM_INTERVAL;
            playSound(RimehareModule.HUM, 1.5F, 1);
            track.stream().filter(RimePlate::isWhole).forEach(plate -> {
                plate.renew();
                plate.setLit(true);
            });
        } else if (tick == BLOOM.windUp()) {
            playSound(RimehareModule.BLOOM, 1.5F, 1);
            track.stream().filter(RimePlate::isWhole).forEach(plate -> {
                strikeAround(plate.position(), BLOOM.reach(), BLOOM);
                plate.growThorns();
                level.sendParticles(ParticleTypes.SNOWFLAKE, plate.getX(), plate.getY(0.5), plate.getZ(), 10, 0.4, 0.5, 0.4, 0.02);
            });
        } else if (tick == BLOOM.windUp() + BLOOM.active()) {
            // The frost has used up the ice.
            dropTrack();
        }
    }

    // Every tick

    @Override
    public void aiStep() {
        super.aiStep();
        if (!thorns.isEmpty() && currentAttack() != THORNS) {
            // It was knocked over in the middle of it.
            dropThorns();
        }
        if (level() instanceof ServerLevel level && !track.isEmpty()) {
            if (tickCount % CHILL_INTERVAL == 0) {
                chillWhoeverStandsOnIt(level);
            }
            if (getTarget() == null && currentAttack() == null) {
                dropTrack();
            }
        }
    }

    /** Freezes them slowly, like powder snow. Leather keeps it off in the same way. */
    private void chillWhoeverStandsOnIt(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            boolean isOnIce = track.stream().anyMatch(plate -> plate.isWhole() && plate.getBoundingBox().intersects(player.getBoundingBox()));
            if (isOnIce && player.canFreeze() && !player.isCreative() && !player.isSpectator()) {
                // They thaw by 2 a tick, so half of this is lost again. The last bit lets the frost bite, as in powder snow.
                int most = player.getTicksRequiredToFreeze() + 2 * CHILL_INTERVAL;
                player.setTicksFrozen(Math.min(player.getTicksFrozen() + 4 * CHILL_INTERVAL, most));
            }
        }
    }

    // Helping from a book

    /** Runs round the monster. */
    private void circle(LivingEntity target) {
        if (tickCount % 5 == 0) {
            Vec3 out = target.position().vectorTo(position()).multiply(1, 0, 1).normalize();
            // A sixth of the way round from where it is now.
            Vec3 next = target.position().add(out.yRot(Mth.PI / 3).scale(2));
            getNavigation().moveTo(next.x, next.y, next.z, 1.4);
        }
    }

    @Override
    protected void tickHelping(ServerLevel level, ServerPlayer owner) {
        LivingEntity target = getTarget();
        if (tickCount % 10 == 0 && target != null && distanceTo(target) < 4 && Targets.canControl(target)) {
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 1, false, false));
            level.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY(0.3), target.getZ(), 4, 0.3, 0.2, 0.3, 0.02);
        }
    }

    // Sounds

    @Override
    protected SoundEvent getAmbientSound() {
        return RimehareModule.AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return RimehareModule.HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return RimehareModule.DEATH;
    }
}
