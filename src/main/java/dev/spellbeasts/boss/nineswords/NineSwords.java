package dev.spellbeasts.boss.nineswords;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.boss.Boss;
import dev.spellbeasts.boss.FloorLine;
import dev.spellbeasts.boss.FloorRing;
import dev.spellbeasts.boss.MarkLook;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** An old aurochs with nine blades in its hide. Now and then one works loose: whoever pulls it out has it open. */
public final class NineSwords extends Boss {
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

    // The blades: 0 to 3 in the left flank, 4 to 7 in the right one, and the last in the neck.
    public static final int BLADES = 9;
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

    // Gallop
    private static final double SPEED = 0.6;
    /** How far it turns while it runs, in degrees a tick. Somebody who crosses its nose late is faster. */
    private static final float GALLOP_TURN = 2;
    /** Its middle never gets further from the middle of the room than this, or its head would be in the wall. */
    private static final double EDGE = NineSwordsArena.RADIUS - 1.6;
    /** So far its horns reach ahead of its body. */
    private static final double HORNS = 0.5;

    // Clod rain
    static final float[] RINGS = {9, 6.5F, 4};
    static final int RING_EVERY = 20;
    private static final int RINGS_SHOW = 2;
    /** How long the clods lie on the floor. */
    private static final int CLODS_STAY = 12;
    private static final int RAIN_PAUSE = 9 * 20;

    // Old iron
    static final double BLADE_SPEED = 0.7;
    /** With the width of a body it is as broad as the line on the floor. */
    private static final double BLADE_WIDTH = FloorLine.HALF_WIDTH - 0.3;
    private static final int IRON_PAUSE = 12 * 20;

    // Choosing
    /** Within this distance it uses its horns or rolls over whoever is beside it. */
    private static final double CLOSE = 4.5;

    private static final EntityDataAccessor<Integer> DATA_LOOSE = SynchedEntityData.defineId(NineSwords.class, EntityDataSerializers.INT);
    /** One bit for each blade that has been pulled out. */
    private static final EntityDataAccessor<Integer> DATA_PULLED = SynchedEntityData.defineId(NineSwords.class, EntityDataSerializers.INT);

    private int looseFor;
    /** Those that stick in the ground. */
    private final List<OldBlade> blades = new ArrayList<>();
    /** The way of each of them, in the same order, while old iron goes on. */
    private final List<FloorLine> lines = new ArrayList<>();
    private final List<FloorRing> rings = new ArrayList<>();
    /** Whether this phase still has to begin with what is new in it. */
    private boolean isNewPhase;
    /** Whether the rain that goes on now has begun a phase. Then a gallop follows. */
    private boolean gallopsNext;
    private int nextRain;
    private int nextIron;

    NineSwords(EntityType<? extends NineSwords> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LOOSE, NONE);
        builder.define(DATA_PULLED, 0);
    }

    // The blades

    /** Whether this one can be pulled right now. Works on both sides. */
    public boolean isLoose(int blade) {
        return entityData.get(DATA_LOOSE) == blade;
    }

    /** Whether this one is no longer in its hide. Works on both sides. */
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
            playSound(NineSwordsModule.CLINK, 1.5F, 1);
        }
        if (--looseFor == 0 || isOpen() || currentAttack() == PHASE_CHANGE) {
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
        playSound(NineSwordsModule.PULL, 2, 1);
        blades.add(OldBlade.fling(this, position().add(0, 1.6, 0), landing(puller)));
    }

    /** Where a blade comes down: behind whoever pulled it, or further round where there is no room for it. */
    private Vec3 landing(ServerPlayer puller) {
        Vec3 out = puller.position().subtract(position()).multiply(1, 0, 1);
        out = out.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, yBodyRot + 90) : out.normalize();
        Vec3 place = floor();
        for (int i = 0; i < 24; i++) {
            float turn = (random.nextFloat() - 0.5F) * i * 0.27F;
            place = floor().add(out.yRot(turn).scale(5 + 3 * random.nextDouble()));
            if (isFree(place)) {
                return place;
            }
        }
        return inside(place);
    }

    /** Whether a blade can be seen here and has a line of its own: not in the wall, the lectern or beside another blade. */
    private boolean isFree(Vec3 place) {
        return inside(place).equals(place) && (arena() == null || place.subtract(middle()).horizontalDistance() > 2)
                && blades.stream().allMatch(blade -> blade.home().subtract(place).horizontalDistance() > 2.5);
    }

    @Override
    protected float share(DamageSource source) {
        // Without its iron it has nothing left that stops a sword.
        return isOpen() ? 1.5F : entityData.get(DATA_PULLED) == (1 << BLADES) - 1 ? 0.7F : 0.4F;
    }

    // The arena

    private Vec3 middle() {
        return arena().standAt(0, 1, 0);
    }

    /** Where it stands, but on the floor, even while it steps over the lectern. */
    private Vec3 floor() {
        return arena() == null ? position() : new Vec3(getX(), middle().y, getZ());
    }

    /** The nearest place that isn't too close to the wall. */
    private Vec3 inside(Vec3 place) {
        if (arena() == null) {
            return place;
        }
        Vec3 out = place.subtract(middle()).multiply(1, 0, 1);
        return out.length() <= EDGE ? place : middle().add(out.normalize().scale(EDGE));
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

    @Override
    protected void onPhase(ServerLevel level, int phase) {
        isNewPhase = phase > 1;
    }

    @Override
    protected List<Attack> options(LivingEntity target, double distance) {
        boolean hasIron = phase() == LAST_PHASE && !blades.isEmpty();
        if (isNewPhase) {
            return List.of(hasIron ? OLD_IRON : CLOD_RAIN);
        }
        List<Attack> options = new ArrayList<>();
        if (distance < CLOSE) {
            // The horns loosen a blade, so they come more often than the rest.
            options.add(HORN_LEFT);
            options.add(HORN_LEFT);
            Vec3 to = target.position().subtract(position()).multiply(1, 0, 1).normalize();
            Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot);
            if (Math.abs(to.dot(ahead)) < 0.75) {
                options.add(to.dot(ahead.yRot(Mth.HALF_PI)) > 0 ? WALLOW_LEFT : WALLOW_RIGHT);
            }
        }
        if (distance < GALLOP.reach()) {
            options.add(GALLOP);
        }
        if (phase() > 1 && tickCount >= nextRain) {
            options.add(CLOD_RAIN);
        }
        if (hasIron && tickCount >= nextIron) {
            options.add(OLD_IRON);
        }
        return options;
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
        super.tickAttack(level, attack, tick);
        if (isGallop(attack)) {
            tickGallop(level, attack, tick);
        } else if (isWallow(attack)) {
            tickWallow(level, attack, tick);
        } else if (attack == CLOD_RAIN) {
            tickRain(level, tick);
        } else if (attack == OLD_IRON) {
            tickIron(level, tick);
        } else if (attack != PHASE_CHANGE) {
            tickHorns(attack, tick);
        } else if (tick == attack.windUp() / 2) {
            // The peak of the change from one phase to the next.
            playSound(NineSwordsModule.BELLOW, 3, 1);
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
            playSound(hook == HORN_HIGH ? NineSwordsModule.SNORT : NineSwordsModule.GRUNT, 1.5F, 1);
        } else if (tick == hook.windUp()) {
            playSound(NineSwordsModule.SWING, 1.5F, hook == HORN_HIGH ? 0.8F : 1);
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

    private void tickGallop(ServerLevel level, Attack gallop, int tick) {
        int left = gallop.windUp() - tick;
        if (left > 0) {
            // The hoof touches the ground at these moments, see the animations.
            if (left == 20 || left == 12) {
                playSound(NineSwordsModule.SCRAPE, 1.5F, 1);
                kickUpDust(level, 10);
            } else if (left == 8) {
                playSound(NineSwordsModule.ROAR, 2, 1);
            }
        } else if (gallop.isActive(tick)) {
            run(level, gallop);
        } else {
            if (tick == gallop.windUp() + gallop.active()) {
                playSound(NineSwordsModule.BRAKE, 2, 1);
                kickUpDust(level, 40);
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

    /** One tick of the gallop. It ends in front of the wall. */
    private void run(ServerLevel level, Attack gallop) {
        if (getTarget() != null) {
            turnAim(getTarget().position(), GALLOP_TURN);
        }
        AABB lane = getBoundingBox().move(aim().scale(HORNS)).inflate(0.15, 0, 0.15);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, lane)) {
            strike(victim, gallop);
        }
        Vec3 next = position().add(aim().scale(SPEED));
        if (!inside(next).equals(next) && aim().dot(next.subtract(middle())) > 0) {
            endEarly();
            return;
        }
        dash(SPEED);
        if (tickCount % 3 == 0) {
            playSound(NineSwordsModule.HOOVES, 1.5F, 1);
            kickUpDust(level, 5);
        }
    }

    /** Rolls onto one side, and over whoever stands there. */
    private void tickWallow(ServerLevel level, Attack wallow, int tick) {
        if (tick == 0) {
            playSound(NineSwordsModule.GRUNT, 1.5F, 0.8F);
        } else if (tick == wallow.windUp()) {
            playSound(NineSwordsModule.THUD, 2, 1);
            kickUpDust(level, 30);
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
            gallopsNext = isNewPhase;
            isNewPhase = false;
            nextRain = tickCount + RAIN_PAUSE;
            playSound(NineSwordsModule.DIG, 2, 1);
        } else if (tick == RINGS_SHOW) {
            // Cleared here and not at the end, which never comes if something stops the attack.
            rings.clear();
            for (int i = 0; i < RINGS.length; i++) {
                rings.add(FloorRing.draw(this, MarkLook.IRON, floor(), RINGS[i], CLOD_RAIN.windUp() - RINGS_SHOW + i * RING_EVERY));
            }
        }
        for (int i = 0; i < rings.size(); i++) {
            int since = tick - CLOD_RAIN.windUp() - i * RING_EVERY;
            if (since == 0) {
                playSound(NineSwordsModule.RAIN, 2, 1);
                fall(level, rings.get(i));
            } else if (since == CLODS_STAY) {
                rings.get(i).discard();
            }
        }
        if (gallopsNext) {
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
    private void tickIron(ServerLevel level, int tick) {
        if (tick == 0) {
            isNewPhase = false;
            nextIron = tickCount + IRON_PAUSE;
            playSound(NineSwordsModule.BELLOW, 3, 1.2F);
            lines.clear();
            for (OldBlade blade : blades) {
                blade.shake();
                lines.add(FloorLine.draw(this, MarkLook.IRON, blade.home(), floor(), OLD_IRON.windUp()));
            }
        } else if (tick == OLD_IRON.windUp()) {
            playSound(NineSwordsModule.BLADES_FLY, 2, 1);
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
                blades.get(i).playSound(NineSwordsModule.CLANG, 1, 1);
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

    // Sounds

    @Override
    protected SoundEvent getAmbientSound() {
        return NineSwordsModule.GRUNT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return NineSwordsModule.HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return NineSwordsModule.DEATH;
    }
}