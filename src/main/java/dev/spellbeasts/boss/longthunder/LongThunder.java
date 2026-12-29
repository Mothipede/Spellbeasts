package dev.spellbeasts.boss.longthunder;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.boss.Arena;
import dev.spellbeasts.boss.Boss;
import dev.spellbeasts.boss.FloorLine;
import dev.spellbeasts.boss.MarkLook;
import dev.spellbeasts.lightning.BoltRing;
import dev.spellbeasts.lightning.Lightning;
import dev.spellbeasts.lightning.LightningModule;
import dev.spellbeasts.util.WarningParticles;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** An old storm heron on an open roof. Its own song, played back on the rods, turns its lightning on it: see {@link Song}. */
public final class LongThunder extends Boss {
    static final Attack VOLLEY = anywhere("volley", 30, 1, 16, 11);
    static final Attack DIVE = new Attack("spear_dive", 24, 10, 40, 12, 13);
    static final Attack GALE = anywhere("gale", 20, 30, 16, 3);
    static final Attack SPOKES = anywhere("spokes", 28, 40, 20, 10);
    static final Attack BALLS = anywhere("ball_lightning", 24, 120, 20, 8);
    /** How many of these it knows in phase 1. Every new phase adds the next one. */
    private static final List<Attack> REPERTOIRE = List.of(VOLLEY, DIVE, GALE, SPOKES, BALLS);
    private static final int KNOWN_AT_FIRST = 3;

    private static final EntityDataAccessor<Boolean> DATA_FLYING = SynchedEntityData.defineId(LongThunder.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SINGING = SynchedEntityData.defineId(LongThunder.class, EntityDataSerializers.BOOLEAN);

    // Flight
    /** How high its feet are. */
    static final double FLIGHT = 5;
    /** Then it comes down, wherever it is, so that a sword always gets its turn. */
    static final int LONGEST_FLIGHT = 80;
    private static final double FLY_SPEED = 6.5 / 20;
    private static final double CLIMB = 0.3;
    /** It flies to anyone who is further away than this. */
    private static final double TOO_FAR_TO_WALK = 10;
    /** How far from the middle it goes at most, along both axes. */
    private static final double EDGE = LongThunderArena.RADIUS - 1;
    /** Whoever stands on top of the wall is closer to the middle than this. */
    private static final double OUTER_EDGE = LongThunderArena.RADIUS + 1.8;

    // Volley
    static final float RING_RADIUS = 1.8F;
    /** Close enough together that nobody can slip out sideways. */
    private static final double RING_SPACING = 3.4;

    // Spear dive
    /** It sticks in the floor this far behind the place where its victim stood. */
    private static final double DIVE_PAST = 2;
    private static final int DIVE_DROP = 5;
    /** It flies this high above the floor until the end, so that nobody is safe on or behind a rod or the lectern. */
    private static final double DIVE_CLEARS = 1.1;
    private static final double SPEAR_WIDTH = 0.5;
    /** Its beak hits this far ahead of its body, so that nobody is safe with the back to a wall. */
    private static final double BEAK_AHEAD = 1.2;

    // Gale
    private static final int STROKE_EVERY = 8;
    /** Someone who walks against it holds their place. */
    private static final double STROKE = 0.8;
    /** This far from the middle, a player touches the wall. */
    private static final double AT_THE_WALL = LongThunderArena.RADIUS;
    /** From one crackling lane to the next. The way between two of them is a little wider than a player needs. */
    private static final double LANE_SPACING = 4;
    /** Drawn when the wind no longer turns, and struck with the last push of its wings. */
    private static final int LANES_SHOW = GALE.windUp() - AIM_LOCK;
    private static final int LANES_STRIKE = GALE.windUp() + 3 * STROKE_EVERY;

    // Spokes
    private static final int SPOKE_COUNT = 6;
    private static final int SPOKES_SHOW = 4;
    /** Where it stands, so that its beak reaches the middle. */
    private static final double BEAK = 2.4;

    // Ball lightning
    /** The second is slower, so that they come one after the other. A player walks 0.22. */
    private static final double[] BALL_SPEED = {0.17, 0.13};
    private static final double BALL_TOUCH = 0.9;
    private static final double ROD_CATCHES = 1.6;

    private final Song song = new Song(this);
    /** What it has done since its last song. */
    private final Set<Attack> used = new HashSet<>();
    private final List<BoltRing> rings = new ArrayList<>();
    private final List<FloorLine> lines = new ArrayList<>();
    private final List<BallLightning> balls = new ArrayList<>();
    /** Where the dive began and where it ends, both on the floor. */
    private Vec3 diveFrom = Vec3.ZERO;
    private Vec3 diveTo = Vec3.ZERO;
    private int flownFor;

    /** Client: how much it is flying, 0 to 1, now and a tick ago. */
    private float flight;
    private float flightBefore;

    LongThunder(EntityType<? extends LongThunder> entityType, Level level) {
        super(entityType, level);
    }

    /** An attack that hits by its own marks, wherever they are, so it has no reach. */
    private static Attack anywhere(String name, int windUp, int active, int recovery, float damage) {
        return new Attack(name, windUp, active, recovery, 0, damage);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_FLYING, false);
        builder.define(DATA_SINGING, false);
    }

    /** The one that is awake in the arena around this block, or null. */
    static @Nullable LongThunder awakeAround(ServerLevel level, BlockPos pos) {
        List<LongThunder> birds = level.getEntitiesOfClass(LongThunder.class, new AABB(pos).inflate(2 * LongThunderArena.RADIUS),
                bird -> bird.isAlive() && bird.arena() != null && bird.arena().bounds().isInside(pos));
        return birds.isEmpty() ? null : birds.getFirst();
    }

    /** For {@link Song}, which only runs in an arena. */
    Arena roof() {
        return arena();
    }

    Song song() {
        return song;
    }

    /** Whether the clouds play and it charges itself. Works on both sides. */
    public boolean isSinging() {
        return entityData.get(DATA_SINGING);
    }

    @Override
    protected float share(DamageSource source) {
        // So little while closed that the song pays off even with the best sword.
        return isOpen() ? 2 : 0.1F;
    }

    // The arena

    private Vec3 middle() {
        return arena().standAt(0, 1, 0);
    }

    /** The nearest place on the floor that isn't too close to a wall. */
    private Vec3 inside(Vec3 point) {
        Vec3 middle = middle();
        return new Vec3(Math.clamp(point.x, middle.x - EDGE, middle.x + EDGE), middle.y, Math.clamp(point.z, middle.z - EDGE, middle.z + EDGE));
    }

    /** Where a line from the middle in this direction reaches the wall. */
    private Vec3 wallAt(Vec3 way) {
        return middle().add(way.scale((AT_THE_WALL + 0.5) / Math.max(Math.abs(way.x), Math.abs(way.z))));
    }

    /** Everyone in the arena that it may hurt or push: no pets, no villagers, and no players who only look on. */
    private List<LivingEntity> victims(ServerLevel level) {
        double size = 2 * LongThunderArena.RADIUS + 1;
        AABB room = AABB.ofSize(middle().add(0, LongThunderArena.HEIGHT / 2.0, 0), size, LongThunderArena.HEIGHT, size);
        return level.getEntitiesOfClass(LivingEntity.class, room, victim -> mayStrike(victim)
                && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(victim));
    }

    // Every tick

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level) || !isAlive() || isRemoved()) {
            return;
        }
        boolean isStopped = isOpen() || currentAttack() == PHASE_CHANGE;
        if (isStopped) {
            // Whatever it was doing up there, it falls.
            setFlying(false);
        } else if (isFlying() && currentAttack() == null && getTarget() == null) {
            descend();
        }
        if (arena() == null) {
            // One that only stands there for a picture.
            return;
        }
        if (currentAttack() == PHASE_CHANGE) {
            song.stop(level);
            used.clear();
        } else if (!isStopped) {
            song.tick(level);
        }
        entityData.set(DATA_SINGING, song.isPlaying());
        if (song.isPlaying()) {
            used.clear();
        }
        if (tickCount % 5 == 0) {
            pressDown(level);
        }
    }

    /** Nobody can perch on the wall or glide about, out of reach of most attacks: the storm throws them down to the others. */
    private void pressDown(ServerLevel level) {
        for (ServerPlayer player : level.getPlayers(EntitySelector.NO_CREATIVE_OR_SPECTATOR)) {
            Vec3 at = player.position().subtract(middle());
            if (at.y > 3.5 && at.y <= LongThunderArena.HEIGHT && Math.max(Math.abs(at.x), Math.abs(at.z)) < OUTER_EDGE) {
                shove(player, at.multiply(-1, 0, -1).normalize().scale(0.8).add(0, -0.4, 0));
            }
        }
    }

    /** Adds to the speed of someone. Players move themselves, so they have to be told. */
    private static void shove(LivingEntity victim, Vec3 push) {
        Vec3 now = victim.getKnownMovement();
        victim.setDeltaMovement(now.x / 2 + push.x, now.y + push.y, now.z / 2 + push.z);
        victim.syncVelocity = true;
    }

    // Moving

    public boolean isFlying() {
        return entityData.get(DATA_FLYING);
    }

    private void setFlying(boolean flying) {
        if (flying != isFlying()) {
            entityData.set(DATA_FLYING, flying);
            setNoGravity(flying);
            flownFor = 0;
            if (flying) {
                getNavigation().stop();
                playSound(LongThunderModule.FLAP, 2, 1);
            }
        }
    }

    private double flatDistance(LivingEntity target) {
        return target.position().subtract(position()).horizontalDistance();
    }

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (song.isPlaying()) {
            // Round and round between the clouds, and down when they are done.
            Vec3 round = Vec3.directionFromRotation(0, tickCount * 3).scale(4);
            flyTo(middle().add(round));
            flownFor = LONGEST_FLIGHT;
        } else if (isFlying()) {
            if (flownFor < LONGEST_FLIGHT && flatDistance(target) > 4) {
                flyTo(target.position());
                flownFor++;
            } else {
                flownFor = LONGEST_FLIGHT;
                descend();
            }
        } else if (distance > TOO_FAR_TO_WALK) {
            flyTo(target.position());
        } else {
            super.moveInFight(target, distance);
        }
    }

    /** Flies towards a place above the arena, for one tick. */
    private void flyTo(Vec3 place) {
        setFlying(true);
        if (tickCount % 22 == 0) {
            // Once for each beat of the animation.
            playSound(LongThunderModule.FLAP, 1.5F, 1);
        }
        Vec3 way = moveTowards(inside(place).add(0, FLIGHT, 0), FLY_SPEED, CLIMB);
        if (way.horizontalDistance() > 0.5) {
            float turned = Mth.rotLerp(0.25F, getYRot(), (float) Math.toDegrees(Mth.atan2(-way.x, way.z)));
            setYRot(turned);
            yBodyRot = turned;
        }
    }

    private void descend() {
        if (onGround()) {
            setFlying(false);
        } else {
            // A little below the floor, so that it really touches it.
            moveTowards(inside(position()).add(0, -1, 0), 0, CLIMB);
        }
    }

    /** Sets its speed so that it gets closer to this point, but not faster than this. @return the way that was left */
    private Vec3 moveTowards(Vec3 point, double speed, double climb) {
        Vec3 way = point.subtract(position());
        double share = Math.min(1, speed / Math.max(0.001, way.horizontalDistance()));
        setDeltaMovement(way.x * share, Math.clamp(way.y, -climb, climb), way.z * share);
        return way;
    }

    @Override
    public boolean causeFallDamage(double distance, float modifier, DamageSource source) {
        return false;
    }

    /** Client: for the animation, so that it doesn't jump from walking to flying. */
    public float flight(float partialTicks) {
        return Mth.lerp(partialTicks, flightBefore, flight);
    }

    @Override
    public void tick() {
        super.tick();
        flightBefore = flight;
        flight = Mth.approach(flight, isFlying() ? 1 : 0, 0.15F);
    }

    // Attacks

    private List<Attack> repertoire() {
        return REPERTOIRE.subList(0, KNOWN_AT_FIRST - 1 + phase());
    }

    /** It sings when it has shown everything it knows. So nobody gets through a phase without having met all of it. */
    boolean isReadyToSing() {
        return currentAttack() == null && used.containsAll(repertoire());
    }

    @Override
    protected List<Attack> options(LivingEntity target, double distance) {
        if (song.isPlaying()) {
            return List.of();
        }
        boolean canDive = flatDistance(target) < DIVE.reach() - DIVE_PAST;
        if (song.isAnswering()) {
            // What still lets the players run from rod to rod.
            return isFlying() ? List.of() : List.of(VOLLEY, GALE);
        }
        if (used.isEmpty() && phase() > 1 && !isFlying()) {
            // The newest first, so that a new phase feels like one.
            return List.of(repertoire().getLast());
        }
        // Each once, in any order. Only a dive can begin in the air.
        return repertoire().stream().filter(attack -> !used.contains(attack)
                && (attack == DIVE ? canDive && flownFor < LONGEST_FLIGHT : !isFlying())).toList();
    }

    /** For the spokes it turns to the middle by itself. */
    @Override
    protected float turnSpeed() {
        return currentAttack() == SPOKES ? 0 : super.turnSpeed();
    }

    /** However far the dive goes, it takes the same time. It goes a little past its victim, so it is there before its end. */
    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == DIVE ? AIM_LOCK + DIVE.active() - 2 : 0;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        super.tickAttack(level, attack, tick);
        if (attack != PHASE_CHANGE && !song.isAnswering()) {
            used.add(attack);
        }
        if (attack == VOLLEY) {
            tickVolley(level, tick);
        } else if (attack == DIVE) {
            tickDive(level, tick);
        } else if (attack == GALE) {
            tickGale(level, tick);
        } else if (attack == SPOKES) {
            tickSpokes(level, tick);
        } else if (attack == BALLS) {
            tickBalls(level, tick);
        } else if (tick == attack.windUp() / 2) {
            // The peak of the change from one phase to the next.
            playSound(LongThunderModule.ROAR, 3, 1);
        }
    }

    /** Three rings side by side, across its view. They follow until they begin to fill. */
    private void tickVolley(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick == 0) {
            if (target == null) {
                stopAttack();
                return;
            }
            playSound(LongThunderModule.CALL, 2, 1);
            rings.clear();
            for (int i = 0; i < 3; i++) {
                rings.add(BoltRing.place(this, VOLLEY, ringAt(target, i), RING_RADIUS, VOLLEY.windUp()));
            }
        } else if (tick < VOLLEY.windUp() - BoltRing.FILL && target != null) {
            for (int i = 0; i < 3; i++) {
                rings.get(i).setPos(ringAt(target, i));
            }
        } else if (tick == VOLLEY.windUp() - BoltRing.FILL) {
            rings.get(1).playSound(LightningModule.RING_SOUND, 1.5F, 1);
        } else if (tick == VOLLEY.windUp()) {
            for (BoltRing ring : rings) {
                Lightning.strike(level, ring.position());
                for (LivingEntity victim : victims(level)) {
                    // Counted from the middle of the body, as the ring shows it.
                    if (victim.position().subtract(ring.position()).horizontalDistance() < RING_RADIUS) {
                        strike(victim, VOLLEY, ring.damage());
                    }
                }
                ring.discard();
            }
        }
    }

    private Vec3 ringAt(LivingEntity target, int index) {
        return inside(target.position().add(aim().yRot(Mth.HALF_PI).scale((index - 1) * RING_SPACING)));
    }

    /** Leaps up, folds its wings and comes down along the line on the floor. Then its beak is stuck. */
    private void tickDive(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        int left = DIVE.windUp() - tick;
        if (tick == 0) {
            setFlying(true);
            playSound(LongThunderModule.SCREECH, 2, 1);
            lines.clear();
        }
        if (left > 0) {
            if (left >= AIM_LOCK && target != null) {
                diveFrom = inside(position());
                double length = Math.clamp(aimedPlace(DIVE, target).subtract(position()).horizontalDistance() + DIVE_PAST, 4, DIVE.reach());
                diveTo = inside(diveFrom.add(aim().scale(length)));
                Vec3 end = diveTo.add(aim().scale(BEAK_AHEAD));
                if (lines.isEmpty()) {
                    lines.add(FloorLine.draw(this, MarkLook.STORM, diveFrom, end, left));
                }
                lines.getFirst().place(diveFrom, end);
            }
            if (lines.isEmpty()) {
                // Nobody to dive at.
                stopAttack();
                return;
            }
            moveTowards(diveFrom.add(0, FLIGHT - 0.5, 0), 0, 0.4);
        } else if (DIVE.isActive(tick)) {
            if (left == 0) {
                playSound(LongThunderModule.DIVE, 2, 1);
                lines.getFirst().discard();
            }
            int ticksLeft = DIVE.active() + left;
            boolean lands = ticksLeft <= 2;
            Vec3 way = diveTo.add(0, lands ? 0 : DIVE_CLEARS, 0).subtract(position());
            setDeltaMovement(way.x / ticksLeft, way.y / (lands ? ticksLeft : Math.max(1, DIVE_DROP + left)), way.z / ticksLeft);
            spear();
        } else if (tick == DIVE.windUp() + DIVE.active()) {
            // Where its last step has brought it.
            spear();
            setDeltaMovement(Vec3.ZERO);
            setFlying(false);
            playSound(LongThunderModule.STUCK, 2, 1);
            Vec3 beak = position().add(aim().scale(1.5));
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(BlockPos.containing(beak).below())),
                    beak.x, beak.y + 0.1, beak.z, 20, 0.3, 0.1, 0.3, 0.1);
        }
    }

    /** Hits whoever is at its body or its beak. */
    private void spear() {
        // Seen from near the floor, however high it is, so that no part of the line is a false alarm.
        Vec3 body = new Vec3(getX(), Math.min(getY(), diveTo.y + DIVE_CLEARS), getZ());
        strikeAround(body, SPEAR_WIDTH, DIVE);
        strikeAround(body.add(aim().scale(BEAK_AHEAD)), SPEAR_WIDTH, DIVE);
    }

    /** Four strokes of its wings push everyone the same way, and the wall behind them hurts. */
    private void tickGale(ServerLevel level, int tick) {
        Vec3 wind = aim();
        if (tick == 0) {
            playSound(LongThunderModule.INHALE, 2, 1);
            // Or it would strike along the lines of an earlier attack, if it draws none itself because of an answer.
            lines.clear();
        }
        if (tick % 2 == 0 && tick < GALE.windUp() + GALE.active()) {
            // A few wisps show where it will blow, and many when it does.
            for (int i = 0; i < (tick < GALE.windUp() ? 2 : 8); i++) {
                Vec3 at = position().add(wind.scale(random.nextDouble() * 12)).add(wind.yRot(Mth.HALF_PI).scale(random.nextDouble() * 16 - 8));
                WarningParticles.send(level, ParticleTypes.CLOUD, at.x, at.y + 0.3 + random.nextDouble() * 1.5, at.z,
                        0, wind.x, 0, wind.z, 0.6);
            }
        }
        if (phase() > 1 && !song.isAnswering()) {
            tickLanes(level, wind, tick);
        }
        if (!GALE.isActive(tick)) {
            return;
        }
        boolean isStroke = (tick - GALE.windUp()) % STROKE_EVERY == 0;
        if (isStroke) {
            playSound(LongThunderModule.GUST, 2, 1);
        }
        for (LivingEntity victim : victims(level)) {
            if (isStroke) {
                shove(victim, wind.scale(STROKE));
            }
            Vec3 from = victim.position().subtract(middle());
            if (hitsWall(from.x, wind.x) || hitsWall(from.z, wind.z)) {
                // The wall does it, so neither a shield nor armour helps.
                strike(victim, GALE, damageSources().flyIntoWall());
            }
        }
    }

    /**
     * From phase 2 on lightning runs along the wind, in lanes with gaps between them. The wind carries nobody out of a lane,
     * so whoever stands in one has to step sideways into a gap. Not during an answer, because the way to a rod may lie across.
     */
    private void tickLanes(ServerLevel level, Vec3 wind, int tick) {
        if (tick == LANES_SHOW) {
            Vec3 across = wind.yRot(Mth.HALF_PI);
            double first = random.nextDouble() * LANE_SPACING;
            for (int i = -5; i <= 5; i++) {
                Vec3 lane = middle().add(across.scale(first + i * LANE_SPACING));
                double back = toWall(lane, wind.scale(-1));
                double ahead = toWall(lane, wind);
                if (back + ahead > 0) {
                    lines.add(FloorLine.draw(this, MarkLook.STORM, lane.add(wind.scale(-back)), lane.add(wind.scale(ahead)), LANES_STRIKE - LANES_SHOW));
                }
            }
        } else if (tick == LANES_STRIKE) {
            for (FloorLine line : lines) {
                Vec3 end = line.position().add(wind.scale(line.length()));
                Lightning.arc(level, line.position().add(0, 0.3, 0), end.add(0, 0.3, 0));
                line.playSound(LongThunderModule.BURST, 1, 1);
                for (LivingEntity victim : victims(level)) {
                    // The wall may have hurt them already.
                    if (victim.getY() < middle().y + 1.2 && line.covers(victim.position())) {
                        // The same lightning as in the spokes, so it is as strong.
                        nextStrike();
                        strike(victim, SPOKES, Lightning.damage(line, this));
                    }
                }
                line.discard();
            }
        }
    }

    /** How far it is from here to the wall in this direction. Negative if the line has left the roof already. */
    private double toWall(Vec3 from, Vec3 way) {
        Vec3 at = from.subtract(middle());
        return Math.min(toSide(at.x, way.x), toSide(at.z, way.z));
    }

    private static double toSide(double at, double way) {
        double edge = AT_THE_WALL + 0.5;
        if (Math.abs(way) < 1.0E-4) {
            // Along this side it goes on for ever, unless it lies outside.
            return Math.abs(at) < edge ? 4 * edge : -4 * edge;
        }
        return (edge - at * Math.signum(way)) / Math.abs(way);
    }

    private static boolean hitsWall(double fromMiddle, double wind) {
        return fromMiddle * Math.signum(wind) > AT_THE_WALL && Math.abs(wind) > 0.3;
    }

    /** Hops to the middle and drives its beak in. Six lines run from there to the walls, and crackle for a while. */
    private void tickSpokes(ServerLevel level, int tick) {
        if (tick == 0) {
            setFlying(true);
            playSound(LongThunderModule.CALL, 2, 1);
        }
        if (tick < SPOKES.windUp()) {
            Vec3 out = position().subtract(middle()).multiply(1, 0, 1);
            Vec3 stand = middle().add((out.lengthSqr() < 0.01 ? aim().scale(-1) : out.normalize()).scale(BEAK));
            boolean lands = tick > SPOKES.windUp() - 8;
            // High enough to clear the rods.
            moveTowards(stand.add(0, lands ? 0 : 1.2, 0), 0.7, 0.3);
            turnAim(middle(), 25);
        }
        if (tick == SPOKES_SHOW) {
            lines.clear();
            float first = random.nextFloat() * 360;
            for (int i = 0; i < SPOKE_COUNT; i++) {
                Vec3 way = Vec3.directionFromRotation(0, first + i * 360F / SPOKE_COUNT);
                lines.add(FloorLine.draw(this, MarkLook.STORM, middle(), wallAt(way), SPOKES.windUp() - SPOKES_SHOW));
            }
        } else if (tick == SPOKES.windUp()) {
            setFlying(false);
            playSound(LongThunderModule.STUCK, 2, 1);
            // The bolt that runs out through the lines.
            Lightning.strike(level, middle());
        } else if (tick == SPOKES.windUp() + SPOKES.active()) {
            lines.forEach(FloorLine::discard);
        }
        if (SPOKES.isActive(tick)) {
            for (LivingEntity victim : victims(level)) {
                for (FloorLine line : lines) {
                    // As high as this, so that nobody is safe on a rod or the lectern.
                    if (victim.getY() < middle().y + 1.2 && line.covers(victim.position())) {
                        strike(victim, SPOKES, Lightning.damage(line, this));
                    }
                }
            }
        }
    }

    /** Two balls out of its comb. They follow until they touch someone, or a raised rod, or fade. */
    private void tickBalls(ServerLevel level, int tick) {
        Vec3 comb = position().add(aim().scale(0.8)).add(0, 3.4, 0);
        if (tick == 0) {
            playSound(LongThunderModule.CHARGE, 2, 1);
        }
        if (tick < BALLS.windUp()) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, comb.x, comb.y, comb.z, 4, 0.5, 0.4, 0.5, 0.05);
            return;
        }
        if (tick == BALLS.windUp()) {
            playSound(LongThunderModule.SCREECH, 2, 1);
            balls.clear();
            List<LivingEntity> prey = victims(level).stream().filter(victim -> victim instanceof ServerPlayer).toList();
            for (int i = 0; i < BALL_SPEED.length; i++) {
                BallLightning ball = new BallLightning(LongThunderModule.BALL, level);
                ball.prey = prey.isEmpty() ? getTarget() : prey.get((i + tickCount) % prey.size());
                ball.snapTo(comb.add(aim().yRot(Mth.HALF_PI).scale(i * 2 - 1)));
                ball.appear(this);
                balls.add(ball);
            }
        }
        if (!BALLS.isActive(tick)) {
            balls.forEach(BallLightning::discard);
            return;
        }
        for (int i = 0; i < balls.size(); i++) {
            if (!balls.get(i).isRemoved()) {
                moveBall(level, balls.get(i), BALL_SPEED[i]);
            }
        }
        if (balls.stream().allMatch(BallLightning::isRemoved)) {
            stopAttack();
        }
    }

    private void moveBall(ServerLevel level, BallLightning ball, double speed) {
        if (ball.prey == null || !ball.prey.isAlive() || ball.prey.isRemoved()) {
            ball.prey = getTarget();
        }
        if (ball.prey == null) {
            ball.discard();
            return;
        }
        Vec3 way = ball.prey.position().add(0, 1, 0).subtract(ball.position());
        ball.setPos(ball.position().add(way.normalize().scale(Math.min(speed, way.length()))));
        if (tickCount % 20 == 0) {
            ball.playSound(LongThunderModule.HUM, 1, 1);
        }
        for (int number = 1; number <= LongThunderArena.RODS; number++) {
            BlockPos rod = LongThunderArena.rod(arena(), number);
            Vec3 tip = Vec3.atCenterOf(rod.above());
            if (StormRodBlock.isRaised(level, rod) && tip.subtract(ball.position()).horizontalDistance() < ROD_CATCHES) {
                Lightning.arc(level, ball.position(), tip);
                StormRodBlock.setRaised(level, rod, false);
                burst(level, ball);
                return;
            }
        }
        if (way.length() < BALL_TOUCH) {
            // The other ball may have hit the same player.
            nextStrike();
            strike(ball.prey, BALLS, Lightning.damage(ball, this));
            burst(level, ball);
        }
    }

    private static void burst(ServerLevel level, BallLightning ball) {
        ball.playSound(LongThunderModule.BURST, 1.5F, 1);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, ball.getX(), ball.getY(), ball.getZ(), 30, 0.3, 0.3, 0.3, 0.3);
        ball.discard();
    }

    // The trick

    /** Its own bolt comes back out of the last rod. */
    void strikeDown(ServerLevel level) {
        Lightning.strike(level, position());
        open(OPEN);
        // Otherwise a blow from just before would swallow the first good one.
        damageCooldownTime = 0;
    }

    // The end

    @Override
    public void die(DamageSource source) {
        // It dies on the floor.
        setFlying(false);
        if (arena() != null && level() instanceof ServerLevel level) {
            song.stop(level);
        }
        super.die(source);
    }

    // Sounds

    @Override
    protected SoundEvent getAmbientSound() {
        return LongThunderModule.CROAK;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return LongThunderModule.HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return LongThunderModule.DEATH;
    }
}