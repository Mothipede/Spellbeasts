package dev.spellbeasts.beast.nineblades;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.GroundMark;
import dev.spellbeasts.beast.SpellBoss;
import dev.spellbeasts.boss.FloorLine;
import dev.spellbeasts.boss.FloorRing;
import dev.spellbeasts.boss.MarkLook;
import dev.spellbeasts.boss.Show;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Nine Swords, the spell boss of the grasslands and the cold lands: an old aurochs with nine blades in its hide. Now and then one
 * works loose, and whoever pulls it out has it open. But it calls the blades that lie on the ground back to it.
 */
public final class NineBlades extends SpellBoss implements BladeCarrier {
    // The three hooks with its horns always follow each other.
    static final Attack HORN_LEFT = new Attack("horn_left", 16, 4, 4, 3, 7);
    static final Attack HORN_RIGHT = new Attack("horn_right", 12, 4, 6, 3, 7);
    /** Held long, for whoever comes back too early. */
    static final Attack HORN_HIGH = new Attack("horn_high", 22, 5, 26, 3, 11);
    static final Attack GALLOP = new Attack("gallop", 24, 30, 16, 18, 11);
    /** Always follows the gallop. */
    static final Attack GALLOP_BACK = new Attack("gallop_back", 16, 24, 26, 14, 11);
    static final Attack WALLOW_LEFT = new Attack("wallow_left", 14, 8, 22, 3, 9);
    static final Attack WALLOW_RIGHT = new Attack("wallow_right", 14, 8, 22, 3, 9);
    // These two hit by their own marks, wherever they are, so they have no reach.
    static final Attack CLOD_RAIN = new Attack("clod_rain", 22, 42, 14, 0, 7);
    static final Attack OLD_IRON = new Attack("old_iron", 30, 34, 16, 0, 8);

    // Where the blades of each flank begin, and the one in the neck.
    static final int LEFT = 0;
    static final int RIGHT = 4;
    private static final int IN_A_FLANK = 4;
    static final int NECK = 8;
    /** No blade is loose. */
    private static final int NONE = -1;
    /** How long a blade stays loose, and how long the bull is open after it has been pulled. */
    static final int LOOSE_FOR = 36;
    static final int OPEN_FOR = 80;
    private static final int CLINK_EVERY = 8;

    // Horns
    /** How far it steps forward with each of them. */
    private static final double STEP = 1.5;
    /** It doesn't step into somebody who is as close as this. */
    private static final double CLOSE_ENOUGH = 1.8;

    private static final double CUT_FLIES = 6;
    /** The last one tears the ground open in front of it. */
    private static final int FURROW = 9;
    private static final float FURROW_WIDTH = 1;
    private static final int FURROW_WARNS = 14;

    // Gallop
    /** Blades shoot up out of its tracks, one every so many ticks, and this long after it has been there. */
    private static final int TRACK_EVERY = 5;
    private static final int TRACK_AFTER = 14;
    private static final float TRACK_RADIUS = 1.1F;
    private static final double BRAKE_WAVE = 7;

    // Roll
    private static final int ROLLED_UP = 5;
    private static final double ROLLED_AT = 4.6;
    private static final int ROLLED_AFTER = 5;
    private static final double ROLL_WAVE = 7;

    private static final double SPEED = 0.6;
    /** How far it turns while it runs, in degrees a tick. Somebody who crosses its nose late is faster. */
    private static final float GALLOP_TURN = 2;
    /** So far ahead of its nose it looks for a wall. */
    private static final double BRAKES = 1.2;
    private static final int DEEPEST_DROP = 3;
    private static final double STEP_HEIGHT = 1.1;
    /** So far its horns reach ahead of its body. */
    private static final double HORNS = 0.5;

    // Clod rain
    static final float[] RINGS = {9, 6.5F, 4};
    /** All three lie further out for whoever keeps away, but by no more than this. */
    private static final double RINGS_WIDER = 4;
    static final int RING_EVERY = 20;
    private static final int RINGS_SHOW = 2;
    /** How long the clods lie on the floor. */
    private static final int CLODS_STAY = 12;
    private static final int RAIN_PAUSE = 14 * 20;

    // Old iron
    static final double BLADE_SPEED = 0.7;
    /** With the width of a body it is as broad as the line on the floor. */
    private static final double BLADE_WIDTH = FloorLine.HALF_WIDTH - 0.3;
    private static final int IRON_PAUSE = 12 * 20;

    // Choosing
    /** Within this distance it uses its horns or rolls over whoever is beside it. */
    private static final double CLOSE = 4.5;
    private static final double GALLOP_FROM = 3;
    /** It tears up the ground once it has lost some of its health. */
    private static final float RAINS_BELOW = 0.75F;
    /** So many blades have to lie on the ground before it calls them. */
    private static final int ENOUGH_BLADES = 2;

    private static final EntityDataAccessor<Integer> DATA_LOOSE = SynchedEntityData.defineId(NineBlades.class, EntityDataSerializers.INT);
    /** One bit for each blade that has been pulled out. */
    private static final EntityDataAccessor<Integer> DATA_PULLED = SynchedEntityData.defineId(NineBlades.class, EntityDataSerializers.INT);

    private int looseFor;
    /** Those that stick in the ground. */
    private final List<OldBlade> blades = new ArrayList<>();
    /** The way of each of them, in the same order, while old iron goes on. */
    private final List<FloorLine> lines = new ArrayList<>();
    private final List<FloorRing> rings = new ArrayList<>();
    private int nextRain;
    private int nextIron;

    NineBlades(EntityType<? extends NineBlades> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LOOSE, NONE);
        builder.define(DATA_PULLED, 0);
    }

    // The blades

    @Override
    public boolean isLoose(int blade) {
        return entityData.get(DATA_LOOSE) == blade;
    }

    @Override
    public boolean isPulled(int blade) {
        return (entityData.get(DATA_PULLED) >> blade & 1) == 1;
    }

    /** The blades that stick in the ground, for the tests. */
    List<OldBlade> bladesInTheGround() {
        return blades;
    }

    /** One blade of this flank works loose, or one of the other flank once this one is empty. The neck comes last. */
    void loosen(int flank) {
        for (int first : new int[] {flank, LEFT + RIGHT - flank}) {
            int[] left = IntStream.range(first, first + IN_A_FLANK).filter(blade -> !isPulled(blade)).toArray();
            if (left.length > 0) {
                loosenBlade(left[random.nextInt(left.length)]);
                return;
            }
        }
        loosenBlade(NECK);
    }

    private void loosenBlade(int blade) {
        if (!isPulled(blade)) {
            entityData.set(DATA_LOOSE, blade);
            looseFor = LOOSE_FOR;
        }
    }

    private void tickLoose() {
        if (looseFor == 0) {
            return;
        }
        if (looseFor % CLINK_EVERY == 0) {
            playSound(NineBladesModule.CLINK, 1.5F, 1);
        }
        if (--looseFor == 0 || isOpen() ) {
            looseFor = 0;
            entityData.set(DATA_LOOSE, NONE);
        }
    }

    /** A hand on its body, wherever it is and whatever is in it, pulls the loose blade. Nobody has time to look for the hilt. */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        int blade = entityData.get(DATA_LOOSE);
        if (blade == NONE) {
            return super.mobInteract(player, hand);
        }
        if (player instanceof ServerPlayer puller) {
            pull(puller, blade);
        }
        // Also on the client, so that the shield or bow in the hand isn't used as well.
        return InteractionResult.SUCCESS;
    }

    private void pull(ServerPlayer puller, int blade) {
        if (!open(OPEN_FOR)) {
            return;
        }
        // Otherwise a blow from just before would swallow the first good one.
        damageCooldownTime = 0;
        entityData.set(DATA_PULLED, entityData.get(DATA_PULLED) | 1 << blade);
        entityData.set(DATA_LOOSE, NONE);
        looseFor = 0;
        playSound(NineBladesModule.PULL, 2, 1);
        blades.add(OldBlade.fling(this, OLD_IRON, position().add(0, 1.6, 0), landing(puller)));
    }

    /** Where a blade comes down: behind whoever pulled it, or further round where there is no room for it. */
    private Vec3 landing(ServerPlayer puller) {
        Vec3 out = puller.position().subtract(position()).multiply(1, 0, 1);
        out = out.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, yBodyRot + 90) : out.normalize();
        for (int i = 0; i < 24; i++) {
            float turn = (random.nextFloat() - 0.5F) * i * 0.27F;
            Vec3 place = position().add(out.yRot(turn).scale(5 + 3 * random.nextDouble()));
            if (isFree(place)) {
                return place;
            }
        }
        return puller.position();
    }

    /** Whether a blade can be seen here and has a line of its own: on the ground, not behind a wall or beside another blade. */
    private boolean isFree(Vec3 place) {
        return level().noCollision(AABB.ofSize(place.add(0, 1.05, 0), 1, 2, 1)) && !level().noCollision(AABB.ofSize(place, 0.5, 1, 0.5))
                && level().clip(new ClipContext(position().add(0, 1, 0), place.add(0, 1, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS
                && blades.stream().allMatch(blade -> blade.home().subtract(place).horizontalDistance() > 2.5);
    }

    /** Its hide is thick, and the iron in it stops many a blow. */
    @Override
    protected float damageTaken(DamageSource source, float amount) {
        return super.damageTaken(source, amount) * (isOpen() || entityData.get(DATA_PULLED) == (1 << BLADES) - 1 ? 0.9F : 0.7F);
    }

    // Every tick

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel && isAlive()) {
            tickLoose();
        }
    }

    // Choosing

    /** Up close it hooks with its horns, which loosens a blade, and rolls over whoever is beside it. From afar it comes at a gallop. */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (!hasLineOfSight(target)) {
            return null;
        }
        boolean isNear = distance < CLOSE;
        Vec3 to = target.position().subtract(position()).multiply(1, 0, 1).normalize();
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot);
        boolean isBeside = isNear && Math.abs(to.dot(ahead)) < 0.75;
        return choose()
                .add(isNear, HORN_LEFT, 5)
                .add(isBeside, to.dot(ahead.yRot(Mth.HALF_PI)) > 0 ? WALLOW_LEFT : WALLOW_RIGHT, 3)
                .add(distance > GALLOP_FROM && distance < GALLOP.reach(), GALLOP, isKeptAway() ? 8 : 4)
                .add(getHealth() < getMaxHealth() * RAINS_BELOW && tickCount >= nextRain, CLOD_RAIN, isCrowded() ? 6 : 3)
                .add(blades.size() >= ENOUGH_BLADES && tickCount >= nextIron, OLD_IRON, 6)
                .pick();
    }

    /** It wears itself out in the gallop. */
    @Override
    protected int restAfter(Attack attack) {
        return isWeak() ? 15 : 30;
    }

    /** It neither turns to roll over nor while its clods or blades fly. */
    @Override
    protected float turnSpeed() {
        Attack attack = currentAttack();
        return isWallow(attack) || attack == CLOD_RAIN || attack == OLD_IRON ? 0 : super.turnSpeed();
    }

    private static boolean isWallow(Attack attack) {
        return attack == WALLOW_LEFT || attack == WALLOW_RIGHT;
    }

    private static boolean isGallop(Attack attack) {
        return attack == GALLOP || attack == GALLOP_BACK;
    }

    /** Nobody gets away from it by running on. */
    @Override
    protected double aimsAhead(Attack attack, double distance) {
        // Those that don't turn at all never ask for it.
        return isGallop(attack) ? AIM_LOCK + distance / SPEED : AIM_LOCK;
    }

    // Attacking

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (isGallop(attack)) {
            tickGallop(level, attack, tick);
        } else if (isWallow(attack)) {
            tickWallow(level, attack, tick);
        } else if (attack == CLOD_RAIN) {
            tickRain(level, tick);
        } else if (attack == OLD_IRON) {
            tickIron(tick);
        } else {
            tickHorns(attack, tick);
        }
    }

    /** Goes on with another attack at the last tick of this one, without a rest, if there still is somebody. */
    private void followWith(Attack attack, int tick, Attack next) {
        if (tick == attack.length() - 1 && getTarget() != null) {
            startAttack(next);
        }
    }

    private void tickHorns(Attack hook, int tick) {
        if (tick == 0) {
            playSound(hook == HORN_HIGH ? NineBladesModule.SNORT : NineBladesModule.GRUNT, 1.5F, 1);
        } else if (tick == hook.windUp()) {
            playSound(NineBladesModule.SWING, 1.5F, hook == HORN_HIGH ? 0.8F : 1);
            if (hook != HORN_HIGH) {
                Show.of(this, Show.Kind.SLASH, position().add(0, 0.4, 0), yawOf(aim()), 9).size(CUT_FLIES).wide(1.8).hits(victim -> strike(victim, hook)).appear();
            }
        }
        if (hook == HORN_HIGH && tick == hook.windUp() - FURROW_WARNS) {
            tearOpen(aim());
        }
        int end = hook.windUp() + hook.active();
        if (hook.isActive(tick)) {
            LivingEntity target = getTarget();
            boolean isThere = target != null && target.position().subtract(position()).horizontalDistance() < CLOSE_ENOUGH;
            dash(isThere ? 0 : STEP / hook.active());
            strikeInFront(hook, 180);
        } else if (tick == end) {
            dash(0);
            if (hook == HORN_HIGH) {
                loosen(LEFT);
            }
        }
        if (hook == HORN_LEFT) {
            followWith(hook, tick, HORN_RIGHT);
        } else if (hook == HORN_RIGHT) {
            followWith(hook, tick, HORN_HIGH);
        }
    }

    /** A furrow runs away from it, with blades and earth standing up out of it. */
    private void tearOpen(Vec3 way) {
        Vec3 from = position();
        double length = wayTo(from, way, FURROW).distanceTo(from);
        FloorLine.draw(this, MarkLook.IRON, from, from.add(way.scale(length)), FURROW_WIDTH, FURROW_WARNS + (int) length);
        for (int i = 2; i <= length; i++) {
            Vec3 at = from.add(way.scale(i));
            double height = 1.4 + 0.22 * i;
            boolean isBlade = i % 3 == 0;
            later(FURROW_WARNS + i / 2, () -> {
                if (isBlade) {
                    blade(at, yawOf(way), height + 1, 30);
                } else {
                    spike(at, yawOf(way), height, 26);
                }
                strikeAround(floor(at), FURROW_WIDTH, HORN_HIGH);
            });
        }
    }

    /** One old blade that shoots up out of the ground, point first. */
    private void blade(Vec3 at, float yaw, double height, int life) {
        Show.of(this, Show.Kind.BLADE, floor(at), yaw, life).size(height).wide(8 + random.nextFloat() * 18).appear();
        level().playSound(null, BlockPos.containing(at), NineBladesModule.STUCK, getSoundSource(), 1.5F, 0.8F);
    }

    /** A blade that shoots up at a mark after a while. */
    private void bladeAt(Attack attack, Vec3 place, float yaw, int after) {
        Vec3 at = floor(place);
        GroundMark.place(this, attack, GroundMark.Style.EARTH, at, TRACK_RADIUS, after);
        later(after, () -> {
            blade(at, yaw, 3 + random.nextFloat(), 34);
            strikeAround(at, TRACK_RADIUS, attack);
        });
    }

    private void tickGallop(ServerLevel level, Attack gallop, int tick) {
        int left = gallop.windUp() - tick;
        if (left > 0) {
            // The hoof touches the ground at these moments, see the animations.
            if (left == 20 || left == 12) {
                playSound(NineBladesModule.SCRAPE, 1.5F, 1);
                kickUpDust(level, 10);
            } else if (left == 8) {
                playSound(NineBladesModule.ROAR, 2, 1);
            }
        } else if (gallop.isActive(tick)) {
            run(level, gallop);
        } else {
            if (tick == gallop.windUp() + gallop.active()) {
                playSound(NineBladesModule.BRAKE, 2, 1);
                kickUpDust(level, 40);
                // It stops, but the ground in front of it doesn't.
                wave(position().add(aim()), yawOf(aim()), 65, BRAKE_WAVE, 11, gallop).appear();
                if (gallop == GALLOP_BACK) {
                    loosen(RIGHT);
                }
            }
            dash(0);
            if (gallop == GALLOP) {
                followWith(gallop, tick, GALLOP_BACK);
            }
        }
    }

    /** One tick of the gallop. It ends in front of a wall or an edge. */
    private void run(ServerLevel level, Attack gallop) {
        if (getTarget() != null) {
            turnAim(getTarget().position(), GALLOP_TURN);
        }
        AABB lane = getBoundingBox().move(aim().scale(HORNS)).inflate(0.15, 0, 0.15);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, lane)) {
            strike(victim, gallop);
        }
        // What it runs over is only a step high. Anything more is a wall.
        AABB nose = getBoundingBox().move(aim().scale(BRAKES)).deflate(0.3, 0, 0.3).move(0, STEP_HEIGHT, 0);
        if (!level.noCollision(this, nose) || isEdgeAhead(SPEED, 1, DEEPEST_DROP)) {
            endEarly();
            return;
        }
        dash(SPEED);
        if ((attackTicks() - gallop.windUp()) % TRACK_EVERY == 2) {
            bladeAt(gallop, position(), random.nextInt(360), TRACK_AFTER);
        }
        if (tickCount % 2 == 0) {
            for (int side = -1; side <= 1; side += 2) {
                Vec3 out = aim().yRot(side * Mth.HALF_PI);
                spike(position().add(out.scale(1.6)), yawOf(out), 0.9 + random.nextFloat() * 0.6, 18);
            }
        }
        if (tickCount % 3 == 0) {
            playSound(NineBladesModule.HOOVES, 1.5F, 1);
            kickUpDust(level, 5);
        }
    }

    /** Rolls onto one side, and over whoever stands there. */
    private void tickWallow(ServerLevel level, Attack wallow, int tick) {
        if (tick == 0) {
            playSound(NineBladesModule.GRUNT, 1.5F, 0.8F);
            // The weight of its body drives the blades through the ground, and they come up again beside it.
            for (int i = 0; i < ROLLED_UP; i++) {
                Vec3 out = side(wallow).yRot((i - (ROLLED_UP - 1) / 2F) * 0.5F);
                bladeAt(wallow, position().add(out.scale(ROLLED_AT)), yawOf(out), wallow.windUp() + ROLLED_AFTER);
            }
        } else if (tick == wallow.windUp()) {
            playSound(NineBladesModule.THUD, 2, 1);
            kickUpDust(level, 30);
            wave(position(), yawOf(side(wallow)), 80, ROLL_WAVE, 11, wallow).appear();
        }
        if (wallow.isActive(tick)) {
            strikeToward(side(wallow), wallow, 170);
        }
    }

    /** The way it rolls. */
    private Vec3 side(Attack wallow) {
        return aim().yRot(wallow == WALLOW_LEFT ? Mth.HALF_PI : -Mth.HALF_PI);
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (isGallop(attack)) {
            toss(victim, aim(), 0.8);
        } else if (isWallow(attack)) {
            toss(victim, side(attack), 0.4);
        }
    }

    /** The earth that it has torn up comes down in three rings, the widest first. Close to it nothing falls. */
    private void tickRain(ServerLevel level, int tick) {
        if (tick == 0) {
            nextRain = tickCount + RAIN_PAUSE;
            playSound(NineBladesModule.DIG, 2, 1);
        } else if (tick == RINGS_SHOW) {
            // Cleared here and not at the end, which never comes if something stops the attack.
            rings.clear();
            float wider = getTarget() == null ? 0 : (float) Math.clamp(distanceTo(getTarget()) - RINGS[0], 0, RINGS_WIDER);
            for (int i = 0; i < RINGS.length; i++) {
                rings.add(FloorRing.draw(this, MarkLook.IRON, position(), RINGS[i] + wider, CLOD_RAIN.windUp() - RINGS_SHOW + i * RING_EVERY));
            }
        }
        for (int i = 0; i < rings.size(); i++) {
            int since = tick - CLOD_RAIN.windUp() - i * RING_EVERY;
            if (since == 0) {
                playSound(NineBladesModule.RAIN, 2, 1);
                fall(level, rings.get(i));
            } else if (since == CLODS_STAY) {
                rings.get(i).discard();
            }
        }
        // Whoever has run out of the rings gets the horns.
        if (getTarget() != null && distanceTo(getTarget()) > CLOSE) {
            followWith(CLOD_RAIN, tick, GALLOP);
        }
    }

    private void fall(ServerLevel level, FloorRing ring) {
        // Each ring counts for itself.
        nextStrike();
        double size = 2 * (ring.radius() + 2);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(ring.position(), size, 6, size))) {
            if (ring.covers(victim.position())) {
                strike(victim, CLOD_RAIN, strikeSource());
            }
        }
    }

    /** Calls its blades. Each flies to it along a straight line and glances off, back to where it was. */
    private void tickIron(int tick) {
        if (tick == 0) {
            nextIron = tickCount + IRON_PAUSE;
            playSound(NineBladesModule.BELLOW, 3, 1.2F);
            lines.clear();
            for (OldBlade blade : blades) {
                blade.shake();
                lines.add(FloorLine.draw(this, MarkLook.IRON, blade.home(), position(), OLD_IRON.windUp()));
            }
        } else if (tick == OLD_IRON.windUp()) {
            playSound(NineBladesModule.BLADES_FLY, 2, 1);
        } else if (tick == OLD_IRON.windUp() + OLD_IRON.active()) {
            loosenBlade(NECK);
        }
        if (!OLD_IRON.isActive(tick)) {
            return;
        }
        double flown = (tick - OLD_IRON.windUp() + 1) * BLADE_SPEED;
        for (int i = 0; i < lines.size(); i++) {
            FloorLine line = lines.get(i);
            if (line.isRemoved()) {
                continue;
            }
            Vec3 place = line.position().add(Vec3.directionFromRotation(0, line.getYRot()).scale(Math.min(flown, line.length())));
            blades.get(i).flyAt(place, line.getYRot());
            strikeAround(place, BLADE_WIDTH, OLD_IRON);
            if (flown >= line.length()) {
                blades.get(i).playSound(NineBladesModule.CLANG, 1, 1);
                blades.get(i).goHome();
                line.discard();
            }
        }
    }

    private void kickUpDust(ServerLevel level, int amount) {
        BlockState ground = getBlockStateOn();
        if (!ground.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.1, getZ(), amount, 0.7, 0.1, 0.7, 0.1);
        }
    }
}
