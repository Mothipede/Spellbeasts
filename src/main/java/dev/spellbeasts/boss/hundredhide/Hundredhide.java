package dev.spellbeasts.boss.hundredhide;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.GroundRing;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.boss.Boss;
import dev.spellbeasts.item.Essence;
import dev.spellbeasts.lightning.BoltRing;
import dev.spellbeasts.lightning.Lightning;
import dev.spellbeasts.lightning.LightningModule;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.PotionTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The first beast: one hide that folds itself into a wolf, a tortoise and a heron. Each shape has its own attacks and falls
 * to the trick of its own kind.
 *
 * <p>It never aims at somebody who stands still. {@link #ahead} says where its target will be, so that running straight on is
 * no answer to anything, and most attacks have a second part for those who only step aside.
 */
public final class Hundredhide extends Boss {
    /** When one shape is folded away and the next one begins to unfold, in ticks. */
    public static final int FOLDED_AT = 16;

    static final Attack FOLD = new Attack("fold", FOLDED_AT, 24, 0, 0, 0);
    static final Attack FOLD_LEAP = new Attack("fold_leap", 16, 12, 20, 9, 12);
    static final Attack RUN_THROUGH = new Attack("run_through", 20, 20, 18, 12, 10);
    static final Attack SWIPE = new Attack("swipe", 14, 4, 14, 3.5F, 9);
    static final Attack PAGE_STAMP = new Attack("page_stamp", 34, 20, 26, 10, 13);
    static final Attack SLAM_SHUT = new Attack("slam_shut", 20, 4, 24, 4, 12);
    static final Attack TORN_PAGES = new Attack("torn_pages", 20, 17, 11, 2 * HundredhideArena.RADIUS, 9);
    static final Attack QUILL_FAN = new Attack("quill_fan", 18, 10, 14, 13, 6);
    static final Attack INK_BOLT = new Attack("ink_bolt", 30, 21, 10, 0, 13);
    static final Attack LINED_PAPER = new Attack("lined_paper", 30, 17, 14, 0, 11);
    static final List<Attack> ATTACKS = List.of(PHASE_CHANGE, FOLD, FOLD_LEAP, RUN_THROUGH, SWIPE, PAGE_STAMP, SLAM_SHUT, TORN_PAGES,
            QUILL_FAN, INK_BOLT, LINED_PAPER);

    /** What it can be. Clients are sent the number. */
    public enum Shape {
        WOLF(2, 2.2F, 4.8, FOLD_LEAP, RUN_THROUGH, SWIPE),
        TORTOISE(2.4F, 2.1F, 1.7, PAGE_STAMP, SLAM_SHUT, TORN_PAGES),
        HERON(1.4F, 3.4F, 3.6, QUILL_FAN, INK_BOLT, LINED_PAPER);

        final float width;
        final float height;
        /** Blocks a second. */
        final double speed;
        private final List<Attack> attacks;

        Shape(float width, float height, double speed, Attack... attacks) {
            this.width = width;
            this.height = height;
            this.speed = speed;
            this.attacks = List.of(attacks);
        }

        /** The attacks that only this shape has. */
        public List<Attack> attacks() {
            return attacks;
        }
    }

    private static final EntityDataAccessor<Integer> DATA_SHAPE = SynchedEntityData.defineId(Hundredhide.class, EntityDataSerializers.INT);

    /** How long it keeps a shape in each of the three phases. */
    private static final int[] KEEPS_SHAPE = {30 * 20, 20 * 20, 12 * 20};
    /** Nothing is aimed closer to the rim than this. Someone who runs into it stops there. */
    private static final double KEEPS_FROM_RIM = 1;
    /** Nobody is out of reach on a stand or on the lectern. */
    private static final double MARKS_REACH_UP = 2.5;
    /** How much of a new step goes into {@link #pace}. Small enough that a dodge to and fro doesn't make it jump. */
    private static final double LEARNS = 0.3;
    /** Nobody walks this far in a tick. It was a pearl. */
    private static final double NOT_A_STEP = 1;
    /** How fast it turns while it follows somebody with {@link #ahead}, in degrees a tick. */
    private static final float FOLLOWS = 25;

    // Wolf
    private static final double LEAP_UP = 0.42;
    private static final double SHORTEST_LEAP = 3;
    private static final double LEAP_RADIUS = 2;
    /** Between coming down and crouching again, for the next leap in a row. */
    private static final int LEAPS_AGAIN_AFTER = 4;
    private static final double RUN_SPEED = 0.6;
    private static final double RUN_HALF_WIDTH = 1;
    private static final double PAGE_HALF_WIDTH = 1.2;
    /** After it has set off. By then it has left the start of its track, so that there is a place to step back to. */
    private static final int PAGES_SNAP_AFTER = 14;

    // Tortoise
    private static final int BELLY_SHOWS_FROM = 11;
    /** Two blows with a plain diamond sword. */
    private static final float BELLY_HEALTH = 14;
    /** Half the angle from which the belly can be reached, as a cosine: 60 degrees. */
    private static final double IN_FRONT = 0.5;
    private static final int SECOND_RING_AFTER = 14;
    private static final int TORN_STRIPS = 8;
    private static final double TORN_HALF_WIDTH = 0.8;
    private static final int TORN_SHOWS = 3;
    /** Between the first strips and those in the gaps, also for the lined paper. */
    private static final int SECOND_SNAP_AFTER = 16;

    // Heron
    private static final double KEEPS_AWAY = 6;
    private static final double CREST = 2.6;
    private static final int QUILL_FLIGHT = 8;
    private static final int BOLTS = 3;
    private static final int BOLT_EVERY = 10;
    private static final float RING_RADIUS = 2;
    /** A quill at the edge of a ring counts, because from above it is hard to tell. */
    private static final double QUILL_CATCHES = RING_RADIUS + 0.5;
    private static final int BANDS = 6;
    private static final double BAND_HALF_WIDTH = (HundredhideArena.RADIUS + 0.5) / BANDS;
    private static final int BANDS_SHOW = 2;

    private static final int ESSENCE_KINDS = 8;
    private static final int ESSENCE_OF_EACH = 4;

    private final GroundRing ring = new GroundRing(this, PAGE_STAMP);
    private final GroundRing secondRing = new GroundRing(this, PAGE_STAMP, SECOND_RING_AFTER);
    private final List<InkMark> marks = new ArrayList<>();
    private final List<BoltRing> rings = new ArrayList<>();
    private final List<Quill> quills = new ArrayList<>();
    /** How long it has had this shape. */
    private int inShape;
    /** Whether its trick worked in this shape. Then it is time for another. */
    private boolean wasOpened;
    /** Whom it watches, where they were a tick ago, and how far they go in a tick. */
    private @Nullable LivingEntity watched;
    private Vec3 seenAt = Vec3.ZERO;
    private Vec3 pace = Vec3.ZERO;
    /** How many times in a row it has leaped, and how far it goes this time. */
    private int leaps;
    private double leap;
    /** What the belly has taken in this stamp. */
    private float bellyDamage;

    /** Client: how far it lies on its back as a tortoise, 0 to 1, now and a tick ago. */
    private float rolled;
    private float rolledBefore;

    Hundredhide(EntityType<? extends Hundredhide> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SHAPE, Shape.WOLF.ordinal());
    }

    // Shapes

    /**
     * What it is now. Works on both sides. An attack belongs to one shape, so while it shows one, that alone decides: a
     * client could otherwise be told of the two in the wrong order.
     */
    public Shape shape() {
        Attack shown = shownAttack();
        for (Shape shape : Shape.values()) {
            if (shown != null && shape.attacks.contains(shown)) {
                return shape;
            }
        }
        return Shape.values()[entityData.get(DATA_SHAPE)];
    }

    /** Without the folding, which is only for show. */
    void turnInto(Shape shape) {
        entityData.set(DATA_SHAPE, shape.ordinal());
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(walkingSpeed(shape.speed));
        inShape = 0;
        wasOpened = false;
    }

    /** In the last phase nobody can know which one comes. */
    private Shape nextShape() {
        Shape[] all = Shape.values();
        return switch (phase()) {
            case 1 -> shape() == Shape.WOLF ? Shape.TORTOISE : Shape.WOLF;
            case 2 -> all[(shape().ordinal() + 1) % all.length];
            default -> all[(shape().ordinal() + 1 + random.nextInt(all.length - 1)) % all.length];
        };
    }

    /** The second phase begins with the shape that is new. */
    @Override
    protected void onPhase(ServerLevel level, int phase) {
        turnInto(phase == 1 ? Shape.WOLF : phase == 2 ? Shape.HERON : nextShape());
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        Shape shape = Shape.values()[entityData.get(DATA_SHAPE)];
        return EntityDimensions.scalable(shape.width, shape.height).withEyeHeight(shape.height * 0.85F);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_SHAPE.equals(accessor)) {
            refreshDimensions();
        }
    }

    /** The tortoise is only soft where it isn't stone. */
    @Override
    protected float share(DamageSource source) {
        if (isOpen()) {
            return 1.5F;
        }
        return switch (shape()) {
            case WOLF -> 0.5F;
            case TORTOISE -> hitsBelly(source) ? 1 : 0.2F;
            case HERON -> 0.4F;
        };
    }

    // The arena

    /** The middle of the floor. One that only stands there for a picture has its arena around itself. */
    private Vec3 middle() {
        return arena() == null ? position() : arena().standAt(0, 1, 0);
    }

    /** The nearest place on the floor that isn't too close to the rim. */
    private Vec3 inside(Vec3 point) {
        Vec3 out = point.subtract(middle()).multiply(1, 0, 1);
        double furthest = HundredhideArena.RADIUS - KEEPS_FROM_RIM;
        return middle().add(out.length() > furthest ? out.normalize().scale(furthest) : out);
    }

    /** How far it is from this place inside to the rim, in this direction. */
    private double toRim(Vec3 from, Vec3 way) {
        Vec3 out = from.subtract(middle()).multiply(1, 0, 1);
        double along = out.dot(way);
        return Math.sqrt(Math.max(0, along * along - out.lengthSqr() + Mth.square(HundredhideArena.RADIUS + 0.5))) - along;
    }

    /** Everyone in the arena that it may hurt: no pets, no villagers, and no players who only look on. */
    private List<LivingEntity> victims(ServerLevel level) {
        double size = 2 * HundredhideArena.RADIUS + 1;
        return level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(middle(), size, 12, size),
                victim -> mayStrike(victim) && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(victim));
    }

    // Reading its target

    private void watch(@Nullable LivingEntity target) {
        Vec3 step = target == null || target != watched ? Vec3.ZERO : target.position().subtract(seenAt).multiply(1, 0, 1);
        pace = target != watched || step.length() > NOT_A_STEP ? Vec3.ZERO : pace.lerp(step, LEARNS);
        watched = target;
        seenAt = target == null ? Vec3.ZERO : target.position();
    }

    /** Where its target will be in this many ticks, if it goes on as it does now. */
    private Vec3 ahead(LivingEntity target, double ticks) {
        return inside(target.position().add(pace.scale(ticks)));
    }

    // Every tick

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel)) {
            ring.show();
            if (phase() > 1) {
                secondRing.show();
            }
            rolledBefore = rolled;
            rolled = Mth.approach(rolled, isOpen() && shape() == Shape.TORTOISE ? 1 : 0, 0.125F);
            return;
        }
        inShape++;
        wasOpened |= isOpen();
        watch(getTarget());
        quills.removeIf(Quill::isRemoved);
    }

    /** How far it lies on its back, 0 to 1. Client only. */
    public float rolled(float partialTicks) {
        return Mth.lerp(partialTicks, rolledBefore, rolled);
    }

    /** The heron stays at a distance where its quills and bolts can be seen coming. */
    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (shape() == Shape.HERON && distance < KEEPS_AWAY) {
            getNavigation().stop();
        } else {
            super.moveInFight(target, distance);
        }
    }

    // Attacks

    @Override
    protected List<Attack> options(LivingEntity target, double distance) {
        if (wasOpened || inShape >= KEEPS_SHAPE[phase() - 1]) {
            return List.of(FOLD);
        }
        return switch (shape()) {
            // Also close by it may run or leap, so that nobody is safe at its feet.
            case WOLF -> distance < SWIPE.reach() ? List.of(SWIPE, RUN_THROUGH, FOLD_LEAP)
                    : distance < RUN_THROUGH.reach() ? List.of(FOLD_LEAP, RUN_THROUGH) : List.of();
            case TORTOISE -> distance < SLAM_SHUT.reach() + 1 ? List.of(PAGE_STAMP, SLAM_SHUT)
                    : distance < PAGE_STAMP.reach() - 1 ? List.of(PAGE_STAMP, TORN_PAGES) : List.of(TORN_PAGES);
            // Without a quill in the floor there would be nothing to catch its bolts with.
            case HERON -> quills.isEmpty() ? List.of(QUILL_FAN) : phase() == LAST_PHASE ? List.of(INK_BOLT, LINED_PAPER) : List.of(INK_BOLT, QUILL_FAN);
        };
    }

    /** It has just stood still for two seconds. */
    @Override
    protected int restAfter(Attack attack) {
        return attack == FOLD ? 10 : super.restAfter(attack);
    }

    /** The others aim at the place where their target will be, each in its own way. */
    @Override
    protected float turnSpeed() {
        Attack attack = currentAttack();
        return attack == FOLD || attack == FOLD_LEAP || attack == RUN_THROUGH || attack == QUILL_FAN ? 0 : super.turnSpeed();
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        super.tickAttack(level, attack, tick);
        if (tick == 0) {
            // What an attack that was cut short has left behind goes away by itself.
            marks.clear();
            rings.clear();
            leaps = attack == FOLD_LEAP ? leaps + 1 : 0;
        }
        if (attack == PHASE_CHANGE || attack == FOLD) {
            tickFold(level, attack, tick);
        } else if (attack == FOLD_LEAP) {
            tickLeap(level, tick);
        } else if (attack == RUN_THROUGH) {
            tickRun(level, tick);
        } else if (attack == PAGE_STAMP) {
            tickStamp(level, tick);
        } else if (attack == TORN_PAGES) {
            tickTornPages(level, tick);
        } else if (attack == QUILL_FAN) {
            tickQuillFan(tick);
        } else if (attack == INK_BOLT) {
            tickInkBolt(level, tick);
        } else if (attack == LINED_PAPER) {
            tickLinedPaper(level, tick);
        } else {
            tickBlow(attack, tick);
        }
    }

    /** Scraps of paper fly round it. For the change of phase, {@link #onPhase} says what it becomes. */
    private void tickFold(ServerLevel level, Attack attack, int tick) {
        if (tick == (attack == FOLD ? 0 : 10)) {
            playSound(HundredhideModule.FOLD, 2, 1);
        }
        if (attack == FOLD && tick == FOLDED_AT) {
            turnInto(nextShape());
        }
        level.sendParticles(BookwildModule.PAGE_SCRAP, getX(), getY(0.5), getZ(), 3, 1.2, 0.8, 1.2, 0.05);
    }

    /** The two blows without anything special: a paw in front, and the shell that slams shut. */
    private void tickBlow(Attack attack, int tick) {
        boolean isSlam = attack == SLAM_SHUT;
        if (tick == 0) {
            playSound(isSlam ? HundredhideModule.REAR : HundredhideModule.CROUCH, 1.5F, 1);
        } else if (tick == attack.windUp()) {
            playSound(isSlam ? HundredhideModule.SLAM : HundredhideModule.SWIPE, 1.5F, 1);
            strikeInFront(attack, isSlam ? 150 : 130);
        }
    }

    // Wolf

    /**
     * Comes down where its target runs to. If it misses, it leaps again in the later phases, now to the place where the target
     * is: that catches those who have turned round and wait.
     */
    private void tickLeap(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        int left = FOLD_LEAP.windUp() + FOLD_LEAP.active() - tick;
        if (tick == 0) {
            playSound(HundredhideModule.CROUCH, 1.5F, 1);
            leap = SHORTEST_LEAP;
        }
        if (tick < FOLD_LEAP.windUp() - AIM_LOCK && target != null) {
            Vec3 goal = leaps == 2 ? target.position() : ahead(target, left);
            turnAim(goal, FOLLOWS);
            leap = Math.clamp(goal.subtract(position()).horizontalDistance(), SHORTEST_LEAP, FOLD_LEAP.reach());
        } else if (tick == FOLD_LEAP.windUp()) {
            playSound(HundredhideModule.LEAP, 1.5F, 1);
            setDeltaMovement(getDeltaMovement().add(0, LEAP_UP, 0));
        }
        if (FOLD_LEAP.isActive(tick)) {
            dash(leap / FOLD_LEAP.active());
        } else if (left == 0) {
            comeDown(level);
        } else if (left == -LEAPS_AGAIN_AFTER && leaps > 0 && target != null) {
            startAttack(FOLD_LEAP);
        }
    }

    private void comeDown(ServerLevel level) {
        setDeltaMovement(0, getDeltaMovement().y, 0);
        playSound(HundredhideModule.LAND, 2, 1);
        level.sendParticles(BookwildModule.PAGE_SCRAP, getX(), getY() + 0.2, getZ(), 30, LEAP_RADIUS / 2, 0.1, LEAP_RADIUS / 2, 0.1);
        boolean hit = strikeAround(position(), LEAP_RADIUS, FOLD_LEAP);
        if (hit || leaps >= phase()) {
            leaps = 0;
        }
        if (isInInk(level)) {
            soak(level);
        }
    }

    /** Runs straight on, and then the paper on both sides of its track snaps shut. The track itself is safe behind it. */
    private void tickRun(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        int left = RUN_THROUGH.windUp() - tick;
        if (tick == 0) {
            playSound(HundredhideModule.CROUCH, 1.5F, 0.8F);
            marks.add(strip(position(), aim(), RUN_THROUGH.reach(), RUN_HALF_WIDTH, RUN_THROUGH.windUp()));
        }
        if (left > AIM_LOCK && target != null) {
            turnAim(ahead(target, left + distanceTo(target) / RUN_SPEED), FOLLOWS);
            marks.getFirst().place(onFloor(position()), aim(), inArena(position(), aim(), RUN_THROUGH.reach()));
        } else if (left == 0) {
            playSound(HundredhideModule.LEAP, 1.5F, 0.8F);
            clearMarks();
            Vec3 aside = aim().yRot(Mth.HALF_PI).scale(RUN_HALF_WIDTH + PAGE_HALF_WIDTH);
            marks.add(strip(position().add(aside), aim(), RUN_THROUGH.reach(), PAGE_HALF_WIDTH, PAGES_SNAP_AFTER));
            marks.add(strip(position().subtract(aside), aim(), RUN_THROUGH.reach(), PAGE_HALF_WIDTH, PAGES_SNAP_AFTER));
        } else if (left == -PAGES_SNAP_AFTER) {
            snap(level, RUN_THROUGH);
        }
        if (RUN_THROUGH.isActive(tick)) {
            dash(RUN_SPEED);
            strikeAround(position().add(aim()), RUN_HALF_WIDTH - 0.3, RUN_THROUGH);
            if (isInInk(level)) {
                soak(level);
            }
        } else if (left == -RUN_THROUGH.active()) {
            setDeltaMovement(0, getDeltaMovement().y, 0);
        }
    }

    /** Whether its feet are in one of the pools. Its toes alone don't count. */
    private boolean isInInk(ServerLevel level) {
        AABB body = getBoundingBox().deflate(0.4, 0, 0.4);
        return level.getBlockStates(new AABB(body.minX, body.minY - 0.3, body.minZ, body.maxX, body.minY + 0.1, body.maxZ))
                .anyMatch(state -> state.is(HundredhideModule.INK_POOL));
    }

    /** Wet paper doesn't hold a fold. */
    private void soak(ServerLevel level) {
        if (shape() == Shape.WOLF && open(OPEN)) {
            playSound(HundredhideModule.SOAK, 2, 1);
            level.sendParticles(ParticleTypes.SQUID_INK, getX(), getY(0.4), getZ(), 40, 0.8, 0.5, 0.8, 0.1);
            welcomeNextBlow();
        }
    }

    @Override
    public void onSplash(PotionContents potion) {
        if (potion.is(PotionTags.EXTINGUISHES_ENTITIES) && level() instanceof ServerLevel level) {
            soak(level);
        }
    }

    /** Otherwise a blow from just before it opened would swallow the first good one. */
    private void welcomeNextBlow() {
        damageCooldownTime = 0;
    }

    // Tortoise

    private void tickStamp(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(HundredhideModule.REAR, 2, 1);
            bellyDamage = 0;
        } else if (tick == PAGE_STAMP.windUp() || tick == PAGE_STAMP.windUp() + SECOND_RING_AFTER && phase() > 1) {
            playSound(HundredhideModule.STAMP, 2, 1);
        }
        ring.tick(level, tick);
        if (phase() > 1) {
            secondRing.tick(level, tick);
        }
    }

    /** Whether this comes from in front while it stands on its hind legs. */
    private boolean hitsBelly(DamageSource source) {
        Vec3 from = source.getSourcePosition();
        if (currentAttack() != PAGE_STAMP || !isWindingUp() || attackTicks() < BELLY_SHOWS_FROM || from == null) {
            return false;
        }
        return from.subtract(position()).multiply(1, 0, 1).normalize().dot(aim()) > IN_FRONT;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean atBelly = shape() == Shape.TORTOISE && hitsBelly(source);
        float before = getHealth();
        boolean hurt = super.hurtServer(level, source, damage);
        if (atBelly && hurt) {
            bellyDamage += before - getHealth();
            // The sum may be a hair off.
            if (bellyDamage > BELLY_HEALTH - 0.01F && open(OPEN)) {
                welcomeNextBlow();
            }
        }
        return hurt;
    }

    /** Eight strips out to the rim, and when they snap, eight more in the gaps. */
    private void tickTornPages(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick == 0) {
            playSound(HundredhideModule.REAR, 1.5F, 1.2F);
        } else if (tick == TORN_SHOWS) {
            int left = TORN_PAGES.windUp() - TORN_SHOWS;
            Vec3 way = target == null ? aim() : ahead(target, left).subtract(position()).multiply(1, 0, 1).normalize();
            tear(way.lengthSqr() < 0.5 ? aim() : way, left);
        } else if (tick == TORN_PAGES.windUp() && !marks.isEmpty()) {
            Vec3 between = marks.getFirst().way().yRot(Mth.PI / TORN_STRIPS);
            snap(level, TORN_PAGES);
            tear(between, SECOND_SNAP_AFTER);
        } else if (tick == TORN_PAGES.windUp() + SECOND_SNAP_AFTER) {
            snap(level, TORN_PAGES);
        }
    }

    private void tear(Vec3 first, int life) {
        playSound(HundredhideModule.DRAW, 1.5F, 1);
        for (int i = 0; i < TORN_STRIPS; i++) {
            marks.add(strip(position(), first.yRot(i * Mth.TWO_PI / TORN_STRIPS), TORN_PAGES.reach(), TORN_HALF_WIDTH, life));
        }
    }

    // Marks on the floor

    private InkMark strip(Vec3 from, Vec3 way, double length, double halfWidth, int life) {
        return InkMark.draw(this, onFloor(from), way, inArena(from, way, length), halfWidth, life);
    }

    /** It may stand a little lower itself, in a pool, and a strip down there would be hidden by the paper. */
    private Vec3 onFloor(Vec3 point) {
        return new Vec3(point.x, middle().y, point.z);
    }

    /** This length, or less if the rim is closer. */
    private double inArena(Vec3 from, Vec3 way, double length) {
        return Math.clamp(toRim(from, way), 0, length);
    }

    private void clearMarks() {
        marks.forEach(InkMark::discard);
        marks.clear();
    }

    /** All strips that are there snap shut at once. Someone in two of them is hurt once. */
    private void snap(ServerLevel level, Attack attack) {
        playSound(HundredhideModule.SNAP, 2, 1);
        nextStrike();
        for (LivingEntity victim : victims(level)) {
            if (victim.getY() < middle().y + MARKS_REACH_UP && marks.stream().anyMatch(mark -> mark.covers(victim.position()))) {
                strike(victim, attack, strikeSource());
            }
        }
        for (InkMark mark : marks) {
            for (double along = 0.5; along < mark.length(); along++) {
                Vec3 at = mark.position().add(mark.way().scale(along));
                level.sendParticles(BookwildModule.PAGE_SCRAP, at.x, at.y + 0.2, at.z, 2, mark.halfWidth() / 2, 0.1, mark.halfWidth() / 2, 0.1);
            }
        }
        clearMarks();
    }

    // Heron

    private void tickQuillFan(int tick) {
        LivingEntity target = getTarget();
        int left = QUILL_FAN.windUp() - tick;
        if (tick == 0) {
            playSound(HundredhideModule.RATTLE, 2, 1);
        }
        if (left > AIM_LOCK && target != null) {
            turnAim(ahead(target, left + QUILL_FLIGHT), FOLLOWS);
        } else if (left == 0) {
            playSound(HundredhideModule.THROW, 2, 1);
            // They come down around their target, and that is where its bolts will fall.
            double distance = target == null ? QUILL_FAN.reach() : Math.clamp(distanceTo(target), 4, QUILL_FAN.reach());
            int count = phase() == LAST_PHASE ? 5 : 3;
            for (int i = 0; i < count; i++) {
                Vec3 way = aim().yRot((i - (count - 1) / 2F) * 18 * Mth.DEG_TO_RAD);
                quills.add(Quill.launch(this, position().add(aim()).add(0, CREST, 0), inside(position().add(way.scale(distance)))));
            }
        }
    }

    /** A quill has flown from there to where it is now. */
    void pierce(ServerLevel level, Quill quill, Vec3 from) {
        for (LivingEntity victim : victims(level)) {
            AABB body = victim.getBoundingBox().inflate(0.25);
            if (body.contains(quill.position()) || body.clip(from, quill.position()).isPresent()) {
                strike(victim, QUILL_FAN, damageSources().mobProjectile(quill, this));
            }
        }
    }

    /** Three rings, one after another: on its target, ahead of it, and on it again. Each follows until it begins to fill. */
    private void tickInkBolt(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        for (int i = 0; i < BOLTS && currentAttack() == INK_BOLT; i++) {
            int left = INK_BOLT.windUp() + i * BOLT_EVERY - tick;
            if (left == INK_BOLT.windUp()) {
                if (target == null) {
                    stopAttack();
                    return;
                }
                rings.add(BoltRing.place(this, INK_BOLT, ringAt(target, i), RING_RADIUS, left));
            } else if (left > BoltRing.FILL && left < INK_BOLT.windUp() && target != null) {
                rings.get(i).setPos(ringAt(target, i));
            } else if (left == BoltRing.FILL) {
                rings.get(i).playSound(LightningModule.RING_SOUND, 1.5F, 1);
            } else if (left == 0) {
                fall(level, rings.get(i));
            }
        }
    }

    private Vec3 ringAt(LivingEntity target, int index) {
        return index == 1 ? ahead(target, BoltRing.FILL) : inside(target.position());
    }

    /** One bolt. If a quill stands in the ring, it takes all of it and hands it back. */
    private void fall(ServerLevel level, BoltRing ring) {
        Lightning.strike(level, ring.position());
        for (Quill quill : quills) {
            if (quill.isStuck() && !quill.isRemoved() && quill.position().subtract(ring.position()).horizontalDistance() < QUILL_CATCHES) {
                Lightning.arc(level, quill.position().add(0, 0.8, 0), position().add(0, CREST, 0));
                quill.discard();
                ring.discard();
                if (open(OPEN)) {
                    welcomeNextBlow();
                }
                return;
            }
        }
        nextStrike();
        for (LivingEntity victim : victims(level)) {
            // Counted from the middle of the body, as the ring shows it.
            if (victim.position().subtract(ring.position()).horizontalDistance() < RING_RADIUS) {
                strike(victim, INK_BOLT, ring.damage());
            }
        }
        ring.discard();
    }

    /** The whole floor in six bands. Every second one snaps, and then the others. */
    private void tickLinedPaper(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(HundredhideModule.RATTLE, 2, 0.8F);
        } else if (tick == BANDS_SHOW) {
            rule(Vec3.directionFromRotation(0, random.nextFloat() * 360), 0, LINED_PAPER.windUp() - BANDS_SHOW);
        } else if (tick == LINED_PAPER.windUp()) {
            Vec3 way = marks.getFirst().way();
            snap(level, LINED_PAPER);
            rule(way, 1, SECOND_SNAP_AFTER);
        } else if (tick == LINED_PAPER.windUp() + SECOND_SNAP_AFTER) {
            snap(level, LINED_PAPER);
        }
    }

    /** @param first the first band, 0 or 1. Every second one from there follows */
    private void rule(Vec3 way, int first, int life) {
        playSound(HundredhideModule.DRAW, 2, 0.8F);
        Vec3 aside = way.yRot(Mth.HALF_PI);
        for (int band = first; band < BANDS; band += 2) {
            Vec3 across = middle().add(aside.scale((2 * band + 1 - BANDS) * BAND_HALF_WIDTH));
            double back = toRim(across, way.scale(-1));
            marks.add(strip(across.subtract(way.scale(back)), way, 2 * back, BAND_HALF_WIDTH, life));
        }
    }

    // The end

    @Override
    public void die(DamageSource source) {
        boolean isFirstTime = !dead && !isRemoved();
        super.die(source);
        if (isFirstTime && level() instanceof ServerLevel level) {
            if (arena() != null) {
                // Only now are the keys used up.
                KeyStandBlock.setKeys(level, arena().lectern(), false);
            }
            EveryHide.give(level, this, source);
        }
    }

    /** A little of every hide in it. */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        List<BeastType<?>> kinds = new ArrayList<>(BeastTypes.all().stream().filter(type -> !type.curse()).toList());
        Collections.shuffle(kinds);
        for (BeastType<?> kind : kinds.subList(0, Math.min(ESSENCE_KINDS, kinds.size()))) {
            spawnAtLocation(level, Essence.of(kind, ESSENCE_OF_EACH));
        }
    }

    // Sounds

    @Override
    protected SoundEvent getAmbientSound() {
        return HundredhideModule.RUSTLE;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return HundredhideModule.HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return HundredhideModule.DEATH;
    }

    /** The same paper sounds heavier or lighter in each shape. */
    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * switch (shape()) {
            case WOLF -> 0.9F;
            case TORTOISE -> 0.6F;
            case HERON -> 1.2F;
        };
    }
}
