package dev.spellbeasts.boss.quietone;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.boss.Arena;
import dev.spellbeasts.boss.Boss;
import dev.spellbeasts.boss.quietone.Bells.Bell;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.TrailParticleOption;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * An old moth in a dark, silent room. It can't be seen unless it attacks: only the dust that falls from it, the candle flames
 * that lean away from it and the hum of the bell above it tell where it is. A bell rung in time brings it down.
 */
public final class TheQuietOne extends Boss {
    static final Attack DUST_LINE = new Attack("dust_line", 22, 14, 24, 14, 14);
    public static final Attack KISS = new Attack("kiss", 24, 3, 20, 2.5F, 13);
    /** The active ticks are those of the darkness. */
    static final Attack SNUFF = new Attack("snuff", 30, 200, 16, 0, 2);
    /** Wraps a bell at the end of its active ticks. */
    static final Attack SILK = new Attack("silk", 40, 20, 20, 0, 0);
    /** The damage is that of each false moth. */
    static final Attack FALSE_MOTHS = new Attack("false_moths", 20, 0, 16, 0, 6);

    /** From then on a dust line stays where it is, also that of a false moth. */
    static final int LINE_SETTLES = DUST_LINE.windUp() - AIM_LOCK;

    /** The heartbeats before the kiss, counted from its start. Clients pale the edge of the screen with them. */
    public static final int FIRST_BEAT = 6;
    public static final int SECOND_BEAT = 14;
    /** From then on it can be seen. A little after it has come, so that nobody sees it slide there. */
    private static final int KISS_SHOWS = 10;
    /** From then on it doesn't go round with someone who turns. That is how they catch it. */
    private static final int KISS_SETTLES = 12;

    /** Blocks a tick. A little slower than a sprinting player. */
    private static final double SPEED = 0.275;
    /** How high it flies over the floor. Its animations add a little. */
    private static final double HEIGHT = 0.5;
    /** It hovers on this circle, where every place is in reach of a bell. */
    private static final double HOVER_AT = 6.5;
    /** For so many ticks it hovers before it attacks, in each phase. That is the time to find it. */
    private static final int[] HOVERS = {0, 70, 60, 50};
    /** If something is in its way for this long, it stays where it is. */
    private static final int LONGEST_FLIGHT = 100;
    /**
     * Directions from a player's face to try for a place behind them, best first. The last ones are at the very edge of their
     * view, so that nobody is safe with their back to the wall.
     */
    private static final float[] BEHIND = {180, 150, -150, 120, -120, 90, -90, 66, -66};
    /** Cosine of the angle from which on the player doesn't look its way, 60 degrees. */
    private static final double UNSEEN = 0.5;

    /** For so many ticks after it got up no bell brings it down again. That is its turn. */
    static final int FEARLESS = 200;
    /** Health it gets back from a bell rung in the wrong place, most of what an opening costs it. */
    private static final float NOISE_FEEDS = 75;

    private static final int SNUFF_EVERY = 30 * 20;
    private static final int SILK_EVERY = 20 * 20;
    /** So much health lost makes it drop the thread. */
    private static final float SILK_BREAKS = 10;
    private static final int BITE_EVERY = 20;
    /** The snuffed half bites where the light of candles and lamps is below this. */
    static final int DARK = 3;

    private static final int DANCE_EVERY = 25 * 20;
    /** The dance: for so long everything is only dust, then four moths circle, then it is over. */
    static final int DANCE_SHOWS = 10;
    static final int DANCE_ENDS = 250;
    /** When the false moths leave the circle, one after another, each for a dust line. */
    static final int[] FALSE_LINES = {70, 120, 170};
    private static final double DANCE_RADIUS = 6;
    private static final double DANCE_TURN = Math.toRadians(1.5);

    private static final ParticleOptions FALLING =
            new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.CONCRETE_POWDER.white().defaultBlockState());
    private static final int DUST_COLOR = 0xB8B2C4;

    /** Its lectern, so that clients know in which room it is silent. Empty in a test without an arena. */
    private static final EntityDataAccessor<Optional<BlockPos>> DATA_LECTERN =
            SynchedEntityData.defineId(TheQuietOne.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    /** Whether it circles in plain sight among its false moths. */
    private static final EntityDataAccessor<Boolean> DATA_DANCING =
            SynchedEntityData.defineId(TheQuietOne.class, EntityDataSerializers.BOOLEAN);
    /** The number of whoever it steals the last kiss from. Nobody else sees the heartbeats. */
    private static final EntityDataAccessor<Integer> DATA_KISSED =
            SynchedEntityData.defineId(TheQuietOne.class, EntityDataSerializers.INT);

    /** Null before its first tick, after its end, and in a test without an arena. */
    private @Nullable Bells bells;

    /** Where it flies to next, and how long it has been on the way and there. */
    private @Nullable Vec3 hover;
    private int flightTicks;
    private int hoverTicks;
    /** Until this tick no bell does anything to it. */
    private int bellsWorkFrom;

    /** Where the current dust line ends. */
    private Vec3 lineEnd = Vec3.ZERO;
    /** Which way the player looked when the kiss settled, in degrees, and whether they have turned round since. */
    private float kissYaw;
    private boolean kissFailed;
    /** From the middle of the room towards the half that is snuffed out, or null. */
    private @Nullable Vec3 darkSide;
    private Vec3 snuffsFrom = Vec3.ZERO;
    private int nextSnuff;
    private @Nullable Bell silkBell;
    private float healthBeforeSilk;
    private int nextSilk;

    /** Counts through the dance; negative if there is none. */
    private int danceTick = -1;
    private int danceSlot;
    private double danceFrom;
    private int nextDance;
    private final List<FalseMoth> falseMoths = new ArrayList<>();

    TheQuietOne(EntityType<? extends TheQuietOne> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LECTERN, Optional.empty());
        builder.define(DATA_DANCING, false);
        builder.define(DATA_KISSED, 0);
    }

    // Hidden or not

    /** Whether nothing but its dust can be seen. Works on both sides. */
    public boolean isHidden() {
        Attack shown = shownAttack();
        return entityData.get(DATA_LECTERN).isPresent() && isAlive() && !isOpen() && !isDancing()
                && (shown == null || shown == KISS && level().isClientSide() && ticksShown() < KISS_SHOWS);
    }

    /** Client: how long the current attack or open state has been shown, in ticks. */
    public float ticksShown() {
        return actionAnimation.getTimeInMillis(tickCount) / 50F;
    }

    /** Whether it circles among its false moths. Works on both sides. */
    public boolean isDancing() {
        return entityData.get(DATA_DANCING);
    }

    /** Whether its room is silent for this player: they are inside, and it hasn't been found. Works on both sides. */
    public boolean hushes(Player player) {
        return isAlive() && !isOpen() && entityData.get(DATA_LECTERN)
                // It doesn't matter here where the door is.
                .map(lectern -> new Arena(type(), lectern, Direction.SOUTH).contains(player.position())).orElse(false);
    }

    /** Whether it steals a kiss from this player right now. Works on both sides. */
    public boolean kisses(Player player) {
        return shownAttack() == KISS && entityData.get(DATA_KISSED) == player.getId();
    }

    @Override
    public boolean isInvisible() {
        return isHidden() || super.isInvisible();
    }

    @Override
    protected float share(DamageSource source) {
        return isOpen() ? 1.5F : 0.4F;
    }

    // Every tick

    @Override
    public void tick() {
        super.tick();
        // The dust that gives it away. Not while it darts to another place, which nobody should be able to follow.
        boolean darts = position().distanceToSqr(xo, yo, zo) > 0.7 * 0.7;
        if (level().isClientSide() && isAlive() && !isOpen() && !darts && tickCount % 2 == 0) {
            // Also shown to players who have set particles to "minimal".
            level().addAlwaysVisibleParticle(FALLING, true, getRandomX(0.6), getY(0.3), getRandomZ(0.6), 0, 0, 0);
            // Some of it shines, or nobody could find it in the darkest places.
            Vec3 from = new Vec3(getRandomX(0.6), getY(0.4), getRandomZ(0.6));
            level().addAlwaysVisibleParticle(new TrailParticleOption(from.subtract(0, 1, 0), DUST_COLOR, 20), true, from.x, from.y, from.z, 0, 0, 0);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        Arena arena = arena();
        if (!(level() instanceof ServerLevel level) || arena == null || !isAlive() || isRemoved()) {
            return;
        }
        if (bells == null) {
            bells = new Bells(level, arena);
            entityData.set(DATA_LECTERN, Optional.of(arena.lectern()));
        }
        // It falls when it is brought down, and hangs in the air otherwise.
        setNoGravity(!isOpen());
        if (isOpen()) {
            bellsWorkFrom = tickCount + FEARLESS;
        }
        bells.tick(bell -> !isBeyondBells()
                && (bell.reaches(position()) || falseMoths.stream().anyMatch(moth -> bell.reaches(moth.position()))));
        if (darkSide != null && currentAttack() != SNUFF) {
            // However the snuffing ended.
            lightCandles(level, arena);
        }
        if (tickCount % 5 == 0 && !isOpen()) {
            leanFlames(level, arena);
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (danceTick >= 0) {
            tickDance(level);
        }
    }

    @Override
    public boolean open(int ticks) {
        if (!super.open(ticks)) {
            return false;
        }
        // It drops where it is, and strikes back as soon as it has got up, wherever it then is.
        setDeltaMovement(Vec3.ZERO);
        hover = null;
        hoverTicks = HOVERS[1];
        return true;
    }

    /** It never falls hard, only when a bell brings it down. */
    @Override
    protected void checkFallDamage(boolean onGround, BlockState state, BlockPos pos) {
    }

    private Vec3 middle() {
        return arena().standAt(0, 1, 0).add(0, HEIGHT, 0);
    }

    // Flying

    /** Moves towards a point by no more than this many blocks in a tick. */
    private void flyTo(Vec3 point, double speed) {
        Vec3 way = point.subtract(position());
        double length = way.length();
        setDeltaMovement(length > speed ? way.scale(speed / length) : way);
    }

    /** Lifts it over the only thing in the middle of the room, when it has flown into that. */
    private void climbLectern() {
        if (horizontalCollision) {
            setDeltaMovement(getDeltaMovement().add(0, 0.5, 0));
        }
    }

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (arena() == null || danceTick >= 0) {
            return;
        }
        if (hover == null) {
            hover = chooseHover();
            flightTicks = 0;
        }
        flyTo(hover, SPEED);
        climbLectern();
        if (position().closerThan(hover, 0.7) || ++flightTicks > LONGEST_FLIGHT) {
            hoverTicks++;
        }
    }

    /** Some way off, and not where a player who already waits at a bell could ring it at once, if there is such a place. */
    private Vec3 chooseHover() {
        List<Bell> attended = bells.near(playersInside());
        List<Vec3> all = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            all.add(middle().add(new Vec3(HOVER_AT, 0, 0).yRot((float) (Math.PI / 4 * i))));
        }
        List<Vec3> good = all.stream().filter(place -> !place.closerThan(position(), 6)
                && attended.stream().noneMatch(bell -> bell.reaches(place))).toList();
        List<Vec3> places = good.isEmpty() ? all : good;
        return places.get(random.nextInt(places.size()));
    }

    private void leaveHover() {
        hover = null;
        hoverTicks = 0;
    }

    private List<ServerPlayer> playersInside() {
        Arena arena = arena();
        return ((ServerLevel) level()).getPlayers(player -> canAttack(player) && arena.contains(player.position()));
    }

    /** A flame leans away from the beat of its wings. False moths make no wind. */
    private void leanFlames(ServerLevel level, Arena arena) {
        for (BlockPos pos : candles(arena)) {
            Vec3 flame = Vec3.atBottomCenterOf(pos);
            Vec3 away = flame.subtract(position()).multiply(1, 0, 1);
            if (away.lengthSqr() < 5.5 * 5.5 && isLit(level, pos)) {
                blowFlame(level, flame, away.normalize());
            }
        }
    }

    private static void blowFlame(ServerLevel level, Vec3 candle, Vec3 way) {
        // Without a count the three offsets are a direction.
        level.sendParticles(ParticleTypes.SMALL_FLAME, true, false, candle.x, candle.y + 0.5, candle.z, 0, way.x, 0.15, way.z, 0.05);
        level.sendParticles(ParticleTypes.SMOKE, candle.x, candle.y + 0.55, candle.z, 0, way.x, 0.2, way.z, 0.06);
    }

    // Bells

    /**
     * Whether a bell can do nothing to it now. During a kiss, and just after it got up, everyone knows where it is, so ringing
     * then would bring it down without ever finding it.
     */
    boolean isBeyondBells() {
        return isOpen() || tickCount < bellsWorkFrom || currentAttack() == PHASE_CHANGE || currentAttack() == KISS;
    }

    boolean hasBell(BlockPos pos) {
        return bells != null && bells.at(pos) != null;
    }

    /**
     * Someone rings one of its bells.
     *
     * @return whether the bell swings
     */
    boolean onRung(ServerLevel level, BlockPos pos, @Nullable ServerPlayer ringer) {
        Bell bell = bells.at(pos);
        if (bells.isWrapped(bell)) {
            bells.tear(bell);
            return false;
        }
        if (!bells.isReady(bell)) {
            bells.play(bell, TheQuietOneModule.DULL, 1);
            return false;
        }
        bells.play(bell, TheQuietOneModule.BELL, 3);
        if (isBeyondBells()) {
            // Then it costs nothing either.
            return true;
        }
        endDance(level);
        if (isInDarkHalf(Vec3.atCenterOf(pos))) {
            stopAttack();
        }
        bells.startRest(bell);
        if (bell.reaches(position())) {
            open(OPEN);
            return true;
        }
        feed(bell);
        if (currentAttack() == null && ringer != null && canAttack(ringer)
                && placeBehind(ringer, ringer.getYHeadRot()) != null) {
            // Now it knows where the ringer stands.
            setTarget(ringer);
            startAttack(KISS);
        }
        return true;
    }

    /**
     * It lives on noise. That is what makes guessing worse than looking for its dust: whoever rings one bell after another
     * gives back what they win. Never more than what it has lost in this phase, so nobody has to do a phase twice.
     */
    private void feed(Bell bell) {
        float phaseStart = getMaxHealth() * (LAST_PHASE + 1 - phase()) / LAST_PHASE;
        setHealth(Math.max(getHealth(), Math.min(phaseStart, getHealth() + NOISE_FEEDS)));
        // From the bell, so that it doesn't give the place away.
        bells.play(bell, TheQuietOneModule.FED, 2);
    }

    // Attacks

    @Override
    protected List<Attack> options(LivingEntity target, double distance) {
        if (arena() == null || danceTick >= 0 || hoverTicks < HOVERS[phase()]) {
            return List.of();
        }
        if (isHighUp(target)) {
            // Nothing else reaches the top of a bell.
            return placeBehind(target, target.getYHeadRot()) == null ? List.of() : List.of(KISS);
        }
        if (phase() == LAST_PHASE && tickCount >= nextDance) {
            return List.of(FALSE_MOTHS);
        }
        // Never so many that no bell is left to ring.
        boolean mayWrap = tickCount >= nextSilk && bells.countWrapped() < phase() - 1 && !bells.ready().isEmpty();
        if (mayWrap && nextSilk == 0) {
            // The second phase begins with what is new in it, as the third does.
            return List.of(SILK);
        }
        List<Attack> options = new ArrayList<>();
        if (distance > 3 && distance < DUST_LINE.reach() + 1) {
            options.add(DUST_LINE);
        }
        if (placeBehind(target, target.getYHeadRot()) != null) {
            options.add(KISS);
        }
        if (tickCount >= nextSnuff) {
            options.add(SNUFF);
        }
        if (mayWrap) {
            options.add(SILK);
        }
        return options;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == DUST_LINE ? AIM_LOCK + distance / swoopSpeed() : 0;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        super.tickAttack(level, attack, tick);
        if (tick == 0) {
            // Whatever it does, it then looks for a new place.
            leaveHover();
            if (attack == DUST_LINE || attack == SILK) {
                // For whoever looks the other way.
                playSound(TheQuietOneModule.FLUTTER, 1, 1);
            }
        }
        if (attack == DUST_LINE) {
            tickDustLine(level, tick);
        } else if (attack == KISS && getTarget() != null) {
            tickKiss(getTarget(), tick);
        } else if (attack == SNUFF) {
            tickSnuff(level, tick);
        } else if (attack == SILK) {
            tickSilk(level, tick);
        } else if (attack == FALSE_MOTHS && tick == attack.windUp()) {
            startDance(level);
        }
    }

    // Dust line

    private void tickDustLine(ServerLevel level, int tick) {
        if (tick < DUST_LINE.windUp()) {
            setDeltaMovement(Vec3.ZERO);
            lineEnd = lineEnd(position(), aim());
            showLine(level, position(), lineEnd, tick);
        } else if (DUST_LINE.isActive(tick)) {
            if (tick == DUST_LINE.windUp()) {
                playSound(TheQuietOneModule.SWOOP, 1.5F, 1);
            }
            flyTo(lineEnd, swoopSpeed());
            climbLectern();
            strikeAround(position(), 1, DUST_LINE);
        }
    }

    static double swoopSpeed() {
        return DUST_LINE.reach() / DUST_LINE.active();
    }

    /** As far as the swoop goes, or up to a shelf: behind a pillar one is safe, but not on or behind the lectern. */
    Vec3 lineEnd(Vec3 from, Vec3 aim) {
        Vec3 overLectern = from.add(0, 1, 0);
        // Its nose is a block ahead of it.
        Vec3 nose = overLectern.add(aim.scale(DUST_LINE.reach() + 1));
        return level().clip(new ClipContext(overLectern, nose, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
                .getLocation().subtract(aim).subtract(0, 1, 0);
    }

    /** Dust settles on the floor where the swoop will go, as wide as it hits. */
    void showLine(ServerLevel level, Vec3 from, Vec3 to, int tick) {
        Vec3 way = to.subtract(from);
        int points = (int) (way.length() * 4);
        // A few new grains in every tick are enough for a whole line.
        for (int i = tick % 3; i <= points; i += 3) {
            Vec3 point = from.add(way.scale((double) i / Math.max(points, 1)));
            Vec3 floor = new Vec3(point.x + random.nextDouble() * 2 - 1, middle().y - HEIGHT + 0.1, point.z + random.nextDouble() * 2 - 1);
            showGrain(level, floor.add(0, 0.8, 0), floor, 9);
        }
    }

    /** A grain that shines by itself. The usual dust is as dark as the room, and a warning has to be seen. */
    private static void showGrain(ServerLevel level, Vec3 from, Vec3 to, int ticks) {
        level.sendParticles(new TrailParticleOption(to, DUST_COLOR, ticks), true, false, from.x, from.y, from.z, 1, 0, 0, 0, 0);
    }

    // Kiss

    private void tickKiss(LivingEntity target, int tick) {
        if (tick < FIRST_BEAT) {
            kissFailed = false;
            entityData.set(DATA_KISSED, target.getId());
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        if (tick <= KISS_SETTLES) {
            kissYaw = target.getYHeadRot();
        } else if (!kissFailed && tick < KISS.windUp() + KISS.active() && !isBehind(target)) {
            kissFailed = true;
            playSound(TheQuietOneModule.CAUGHT, 1.5F, 1);
        }
        Vec3 place = placeBehind(target, kissYaw);
        if (tick == FIRST_BEAT && place != null) {
            // All at once, so that a pillar on the way doesn't matter.
            teleportTo(place.x, place.y, place.z);
        }
        if (tick == FIRST_BEAT || tick == SECOND_BEAT) {
            playSound(TheQuietOneModule.HEARTBEAT, 1.5F, 1);
        }
        if (tick == KISS.length() - 1) {
            // Off and out of sight, or the ringer of a wrong bell would only have to ring the next one now.
            hover = chooseHover();
            teleportTo(hover.x, hover.y, hover.z);
            return;
        }
        if (kissFailed) {
            Vec3 away = position().subtract(target.position()).multiply(1, 0, 1).normalize();
            setDeltaMovement(tick < KISS.windUp() ? away.scale(0.12) : Vec3.ZERO);
        } else if (tick < KISS.windUp() - AIM_LOCK && place != null) {
            flyTo(place, 1);
        } else {
            // It keeps up with someone who just runs on. Turning round is the answer, not running.
            double runs = Math.clamp(target.getKnownMovement().dot(aim()), 0, SPEED);
            setDeltaMovement(aim().scale(KISS.isActive(tick) ? Math.max(runs, 0.35) : runs));
            // On the last tick: whoever turned round in time gets that long for the news to arrive.
            if (tick == KISS.windUp() + KISS.active() - 1 && distanceTo(target) < KISS.reach() + 0.5 && strike(target, KISS)) {
                target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40), this);
            }
        }
    }

    /** Whether the target isn't looking its way. */
    private boolean isBehind(LivingEntity target) {
        Vec3 to = position().subtract(target.position()).multiply(1, 0, 1).normalize();
        return to.dot(Vec3.directionFromRotation(0, target.getYHeadRot())) < UNSEEN;
    }

    /** The free place at someone's back if they look this way, or as near to that as walls allow; null if there is none. */
    private @Nullable Vec3 placeBehind(LivingEntity target, float yaw) {
        // Someone on top of a bell is no safer than on the floor, but it doesn't follow every jump.
        double height = isHighUp(target) ? target.getY() : middle().y;
        for (float turn : BEHIND) {
            Vec3 way = Vec3.directionFromRotation(0, yaw + turn).scale(1.9);
            Vec3 place = new Vec3(target.getX() + way.x, height, target.getZ() + way.z);
            if (arena().contains(place) && level().noBlockCollision(this, getDimensions(getPose()).makeBoundingBox(place))) {
                return place;
            }
        }
        return null;
    }

    /** Whether someone stands where it doesn't reach them in its usual flight. The lectern is lower than that. */
    private boolean isHighUp(LivingEntity target) {
        return target.getY() > middle().y + 1.5;
    }

    // Snuff

    private void tickSnuff(ServerLevel level, int tick) {
        Arena arena = arena();
        if (tick == 0) {
            nextSnuff = tickCount + SNUFF_EVERY;
            Vec3 to = getTarget() == null ? Vec3.ZERO : getTarget().position().subtract(middle());
            darkSide = Math.abs(to.x) > Math.abs(to.z) ? new Vec3(Math.signum(to.x), 0, 0) : new Vec3(0, 0, to.z < 0 ? -1 : 1);
            // Under one of the two bells there, so that this one is worth ringing.
            Vec3 across = darkSide.yRot((float) Math.PI / 2).scale(random.nextBoolean() ? 4 : -4);
            snuffsFrom = middle().add(darkSide.scale(5)).add(across);
        }
        // It bobs a little, so that it isn't pinned to the air.
        flyTo(snuffsFrom.add(0, Math.sin(tick * 0.12) * 0.2, 0), 0.6);
        if (tick < SNUFF.windUp()) {
            if (tick % 3 == 0) {
                candles(arena).stream().filter(pos -> isInDarkHalf(Vec3.atCenterOf(pos)) && isLit(level, pos))
                        .forEach(pos -> blowFlame(level, Vec3.atBottomCenterOf(pos), darkSide));
            }
        } else if (tick == SNUFF.windUp()) {
            playSound(TheQuietOneModule.SNUFFED, 2, 1);
            candles(arena).stream().filter(pos -> isInDarkHalf(Vec3.atCenterOf(pos))).forEach(pos -> setLit(level, pos, false));
        } else if (tick == SNUFF.windUp() + SNUFF.active()) {
            lightCandles(level, arena);
        } else if (SNUFF.isActive(tick) && (tick - SNUFF.windUp()) % BITE_EVERY == 0) {
            nextStrike();
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, AABB.of(arena.bounds()), this::isInTheDark)) {
                if (strike(victim, SNUFF)) {
                    level.sendParticles(ParticleTypes.SQUID_INK, victim.getX(), victim.getY(0.4), victim.getZ(), 6, 0.3, 0.4, 0.3, 0.01);
                }
            }
        }
    }

    /** The candles on the border between the halves belong to the dark one, or they would light most of it. */
    private boolean isInDarkHalf(Vec3 point) {
        return darkSide != null && point.subtract(middle()).dot(darkSide) > -0.6;
    }

    /** What the player sees is what counts: where a lamp or a candle still shines in, nothing bites. */
    private boolean isInTheDark(LivingEntity victim) {
        return isInDarkHalf(victim.position()) && arena().contains(victim.position())
                && level().getBrightness(LightLayer.BLOCK, victim.blockPosition()) < DARK;
    }

    private static List<BlockPos> candles(Arena arena) {
        return TheQuietOneArena.CANDLES.stream().map(plan -> arena.at(plan.getX(), plan.getY(), plan.getZ())).toList();
    }

    private static boolean isLit(Level level, BlockPos pos) {
        return CandleBlock.isLit(level.getBlockState(pos));
    }

    private static void setLit(ServerLevel level, BlockPos pos, boolean lit) {
        // What is unloaded is mended before the next fight. Loading it here could hold up the server.
        if (!level.isLoaded(pos)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (state.is(Blocks.CANDLE) && state.getValue(CandleBlock.LIT) != lit) {
            level.setBlock(pos, state.setValue(CandleBlock.LIT, lit), Block.UPDATE_CLIENTS);
        }
    }

    private void lightCandles(ServerLevel level, Arena arena) {
        darkSide = null;
        playSound(TheQuietOneModule.LIT, 1, 1);
        candles(arena).forEach(pos -> setLit(level, pos, true));
    }

    // Silk

    private void tickSilk(ServerLevel level, int tick) {
        if (tick == 0) {
            nextSilk = tickCount + SILK_EVERY;
            healthBeforeSilk = getHealth();
            List<Bell> ready = bells.ready();
            silkBell = ready.isEmpty() ? null : ready.get(random.nextInt(ready.size()));
        }
        if (!SILK.isActive(tick) && tick >= SILK.windUp()) {
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        if (silkBell == null || getHealth() <= healthBeforeSilk - SILK_BREAKS || !bells.isReady(silkBell)) {
            // The thread has snapped, or somebody was faster and rang the bell.
            playSound(TheQuietOneModule.TEAR, 1.5F, 1);
            stopAttack();
            return;
        }
        Vec3 bell = Vec3.atCenterOf(silkBell.pos);
        // Beside the bell as seen from the middle, or its wings would hide the thread.
        Vec3 place = bell.add(bell.subtract(middle()).multiply(1, 0, 1).normalize().yRot((float) Math.PI / 2).scale(3.5));
        flyTo(new Vec3(place.x, middle().y, place.z), 0.6);
        turnAim(bell, turnSpeed());
        if (tick >= SILK.windUp() / 2 && tick % 2 == 0) {
            Vec3 from = position().add(0, 0.7, 0);
            for (int i = 0; i <= 14; i++) {
                Vec3 point = from.lerp(bell, i / 14.0);
                showGrain(level, point, point.lerp(bell, 0.1), 5);
            }
        }
        if (tick == SILK.windUp() + SILK.active() - 1) {
            bells.wrap(silkBell);
        }
    }

    // False moths

    private void startDance(ServerLevel level) {
        stopAttack();
        level.sendParticles(ParticleTypes.CLOUD, getX(), getY(0.5), getZ(), 30, 0.8, 0.5, 0.8, 0.08);
        playSound(TheQuietOneModule.BURST, 1.5F, 1);
        danceTick = 0;
        danceFrom = random.nextDouble() * Math.TAU;
        danceSlot = random.nextInt(4);
    }

    /** How far round the circle the moth with this number, 0 to 3, is now. */
    private double angleOnCircle(int slot) {
        return danceFrom + slot * Math.PI / 2 + danceTick * DANCE_TURN;
    }

    Vec3 placeOnCircle(int slot) {
        double angle = angleOnCircle(slot);
        return middle().add(Math.cos(angle) * DANCE_RADIUS, 0, Math.sin(angle) * DANCE_RADIUS);
    }

    /** The way along the circle there, in degrees. */
    float yawOnCircle(int slot) {
        return (float) Math.toDegrees(angleOnCircle(slot));
    }

    private void tickDance(ServerLevel level) {
        danceTick++;
        Vec3 place = placeOnCircle(danceSlot);
        if (danceTick <= DANCE_SHOWS) {
            // Out of sight for a moment, so that nobody can follow it to its place among the others.
            teleportTo(place.x, place.y, place.z);
        }
        setDeltaMovement(place.subtract(position()));
        // Exactly like the false ones, which don't look at anybody either.
        setYRot(yawOnCircle(danceSlot));
        yBodyRot = getYRot();
        getLookControl().setLookAt(getEyePosition().add(Vec3.directionFromRotation(0, getYRot()).scale(4)));
        if (danceTick == DANCE_SHOWS) {
            entityData.set(DATA_DANCING, true);
            for (int slot = 0; slot < 4; slot++) {
                if (slot != danceSlot) {
                    FalseMoth moth = TheQuietOneModule.FALSE_MOTH.create(level, EntitySpawnReason.REINFORCEMENT);
                    moth.dance(this, slot);
                    falseMoths.add(moth);
                    level.addFreshEntity(moth);
                }
            }
        }
        falseMoths.removeIf(FalseMoth::isRemoved);
        for (int start : FALSE_LINES) {
            List<ServerPlayer> players = playersInside();
            if (danceTick == start && !falseMoths.isEmpty() && !players.isEmpty()) {
                falseMoths.getFirst().swoopAt(players.get(random.nextInt(players.size())));
            }
        }
        if (danceTick >= DANCE_ENDS) {
            endDance(level);
        }
    }

    /** Clears all false moths and hides the real one again. Does nothing if there is no dance. */
    private void endDance(ServerLevel level) {
        if (danceTick < 0) {
            return;
        }
        danceTick = -1;
        entityData.set(DATA_DANCING, false);
        nextDance = tickCount + DANCE_EVERY;
        leaveHover();
        falseMoths.forEach(moth -> moth.burst(level));
        falseMoths.clear();
    }

    /** Whether this false moth still belongs to a dance. One that doesn't has to go, whatever happened. */
    boolean dancesWith(FalseMoth moth) {
        return isAlive() && !isRemoved() && falseMoths.contains(moth);
    }

    /** A false moth sweeps past here. It has no strength of its own. */
    void strikeForFalseMoth(Vec3 at, boolean isNewSwoop) {
        if (isNewSwoop) {
            nextStrike();
        }
        strikeAround(at, 1, FALSE_MOTHS);
    }

    // The end

    @Override
    public void die(DamageSource source) {
        super.die(source);
        // It sinks to the floor.
        setNoGravity(false);
        tidyUp();
    }

    @Override
    public void onRemoval(RemovalReason reason) {
        super.onRemoval(reason);
        tidyUp();
    }

    /** Leaves the room as it was. What is unloaded already, the arena mends before the next fight. */
    private void tidyUp() {
        if (level() instanceof ServerLevel level && bells != null) {
            endDance(level);
            lightCandles(level, arena());
            bells.reset();
            bells = null;
        }
    }

    // Sounds. It has no voice, only what a soft body makes when it is hit.

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return TheQuietOneModule.HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return TheQuietOneModule.DEATH;
    }
}
