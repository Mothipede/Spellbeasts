package dev.spellbeasts.beast.emberwolf;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.util.Abyss;
import dev.spellbeasts.util.WarningParticles;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.PotionTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A burning wolf that hunts in a pack. The wolves run round their prey and take turns to lunge.
 *
 * <p>No wolf commands the others. Each one looks at who hunts the same prey and works out its own place in the circle and
 * whether somebody else is attacking, so nothing goes wrong when a wolf dies or its chunk is unloaded. Only two things
 * are saved: which pack a wolf belongs to, and whether it is the leader, who carries the power.
 */
public final class Emberwolf extends BeastEntity {
    static final Attack LUNGE = new Attack("lunge", 14, 8, 18, 6, 12);
    static final Attack SNAP = new Attack("snap", 12, 3, 10, 2, 7);
    /** Hurts nobody: at its end two wolves lunge from opposite sides. */
    static final Attack HOWL = new Attack("howl", 24, 10, 20, 0, 0);
    /**
     * Rare: runs a whole ring round its prey, as a pack does, and its tail leaves a wall of low fire behind. Then it lunges
     * through the middle. Get out before the ring is closed, or jump over the fire.
     */
    static final Attack ENCIRCLE = new Attack("encircle", 20, 44, 18, 8, 6);
    /** Three leaps through its prey, each from where the last one ended. Then it stands and pants for a while. */
    static final Attack HARRY = new Attack("harry", 16, 50, 30, 7, 7);
    /** It shakes itself, and embers fly out of its coat to all sides. */
    static final Attack SHAKE = new Attack("shake", 20, 16, 16, 4.5F, 8);

    /** Ticks from the start of one wolf's attack to that of the next. */
    static final int TURN = 32;
    /** How long a new prey is circled before the first lunge, so that a player sees the pack before it bites. */
    static final int SIZING_UP = 60;
    static final int SOAKED = 120;
    /** A lunge that hits a shield bounces off and leaves the wolf open for this long. */
    static final int BOUNCE = 30;
    private static final int HOWL_EVERY = 14 * 20;
    private static final int FIRST_HOWL = 7 * 20;
    private static final int FLEE = 15 * 20;
    /** Ticks between two of the attacks that only the wolf with the power has. A rare one uses them more often. */
    private static final int GREAT_EVERY = 9 * 20;
    private static final int RARE_EVERY = 6 * 20;
    /** So many ticks of the shake pass until the embers are as far away as they fly. */
    private static final int EMBERS_FLY = 9;

    /** The ring it runs: how wide, how fast in blocks a tick, and how far ahead on it the wolf looks, in radians. */
    private static final double RING = 3.6;
    private static final double RING_SPEED = 0.66;
    private static final double RING_AHEAD = 0.55;
    private static final int RING_BURNS = 6 * 20;
    /** Blocks between two flames of the ring. */
    private static final double FLAME_EVERY = 0.6;
    private static final double FLAME_RADIUS = 0.6;
    /** Whoever is this high above the ground jumps over the flames. */
    private static final double FLAME_HEIGHT = 0.5;

    /** From one of the three leaps to the next, and how much of that it flies. */
    private static final int LEAP_EVERY = 20;
    private static final int LEAP = 7;
    /** Degrees a tick while it turns round between two leaps. It stops turning {@link #AIM_LOCK} ticks before the next. */
    private static final float SPINS_ROUND = 30;

    /** Blocks a tick. */
    private static final double LUNGE_SPEED = 0.8;
    private static final double CIRCLE = 6;
    /** How fast the places in the circle move round, in radians a tick. A wolf can just keep up. */
    private static final double CIRCLE_SPEED = 0.03;
    /** How far ahead on the circle a wolf aims, in radians. Small, so that it runs round the prey and not through it. */
    private static final double CIRCLE_STEP = 0.7;
    private static final double PACK_RANGE = 32;
    private static final double GIVE_UP = 48;
    /** A prey found again within this time is still the same hunt. */
    private static final int REMEMBER_PREY = 10 * 20;

    /** Leaves a packmate 42 of the leader's 70 health. */
    private static final AttributeModifier PACKMATE_HEALTH = new AttributeModifier(Spellbeasts.id("emberwolf_packmate"),
            -0.4, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private static final Identifier SOAKED_ID = Spellbeasts.id("emberwolf_soaked");
    /** Half speed. The game squares the attribute, so this leaves the root of a half. */
    private static final AttributeModifier SOAKED_SPEED = new AttributeModifier(SOAKED_ID, Math.sqrt(0.5) - 1,
            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    private static final EntityDataAccessor<Boolean> DATA_LEADER =
            SynchedEntityData.defineId(Emberwolf.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SOAKED =
            SynchedEntityData.defineId(Emberwolf.class, EntityDataSerializers.BOOLEAN);

    /** Shared by the wolves that appeared together. Null for a wolf that was always alone. */
    private @Nullable UUID pack;
    /** Everyone hunting the same prey, looked up now and then by {@link #hunters}. */
    private List<Emberwolf> hunters = List.of();
    private int huntersFoundAt;

    /** Game time until which no wolf of the hunt may start another attack. */
    private long busyUntil;
    private long nextHowl;
    private long nextGreatAttack;

    /** A flame that its tail has left on the ground. The wolf remembers it, so no block changes, and it goes out with the wolf. */
    private record Flame(Vec3 at, long until) {
    }

    private final List<Flame> flames = new ArrayList<>();
    /** The middle of the ring that it runs, and how much of it is left, in radians. */
    private Vec3 ringMiddle = Vec3.ZERO;
    private double ringLeft;
    private double ringAngle;
    /** Whether its howl hasn't been answered yet. Ask {@link #isCalling} instead, because a howl can end early. */
    private boolean calling;
    /** Game time at which a wounded leader follows one lunge up with another. */
    private long secondLungeAt;
    /** Whom it hunted before it last had no prey, and since when that is. */
    private @Nullable LivingEntity lastPrey;
    private long preyLostAt;
    private int soakedTicks;
    /** Counts down while it runs from the player who took its leader; 0 if it doesn't. */
    private int fleeTicks;

    public Emberwolf(EntityType<? extends Emberwolf> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        // A wolf from an egg, a book or broken gear is alone, so it carries the power itself.
        builder.define(DATA_LEADER, true);
        builder.define(DATA_SOAKED, false);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // Before the fight, which would otherwise bring it back.
        goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Player.class, (float) PACK_RANGE, 1.2, 1.4, EntitySelector.NO_SPECTATORS) {
            @Override
            public boolean canUse() {
                // Asked first, because looking for players costs time.
                return fleeTicks > 0 && super.canUse();
            }
        });
    }

    // The pack

    /** Whether it leads the pack and carries the power. Its mane is white. Works on both sides. */
    public boolean isLeader() {
        return entityData.get(DATA_LEADER);
    }

    @Override
    public boolean holdsPower() {
        return isLeader();
    }

    @Override
    protected void onAppear(ServerLevel level) {
        pack = getUUID();
        int others = extra().packmates(beastLevel() >= 3 ? 3 : 2);
        for (int i = 0; i < others; i++) {
            Emberwolf mate = EmberwolfModule.TYPE.entity().create(level, EntitySpawnReason.REINFORCEMENT);
            // The one place that surely has room. They push each other apart from there.
            mate.snapTo(getX() + 0.1 * (i - 1), getY(), getZ() + 0.1, random.nextFloat() * 360, 0);
            mate.setBeastLevel(beastLevel());
            mate.finalizeSpawn(level, level.getCurrentDifficultyAt(blockPosition()), EntitySpawnReason.REINFORCEMENT, null);
            mate.follow(pack);
            if (isPersistenceRequired()) {
                // Somebody put the leader here on purpose, so the others stay as well.
                mate.setPersistenceRequired();
            }
            level.addFreshEntity(mate);
        }
    }

    /** Makes it an ordinary member of this pack. Set the level first. */
    public void follow(UUID pack) {
        this.pack = pack;
        entityData.set(DATA_LEADER, false);
        getAttribute(Attributes.MAX_HEALTH).addPermanentModifier(PACKMATE_HEALTH);
        setHealth(getMaxHealth());
    }

    /** The others of its pack that are near, whatever they are doing. */
    private List<Emberwolf> packmates() {
        return pack == null ? List.of() : level().getEntitiesOfClass(Emberwolf.class, getBoundingBox().inflate(PACK_RANGE),
                wolf -> wolf != this && wolf.isAlive() && wolf.fleeTicks == 0 && pack.equals(wolf.pack));
    }

    /**
     * All wolves after the same prey, itself included, in an order that is the same for each of them. Wolves that didn't
     * appear together also take turns this way. Up to 10 ticks old, so a wolf in it may have died.
     */
    private List<Emberwolf> hunters() {
        if (hunters.isEmpty() || tickCount - huntersFoundAt >= 10) {
            huntersFoundAt = tickCount;
            hunters = level().getEntitiesOfClass(Emberwolf.class, getBoundingBox().inflate(PACK_RANGE),
                            wolf -> wolf.isAlive() && !wolf.isHelper() && wolf.getTarget() == getTarget()).stream()
                    .sorted(Comparator.comparingInt(Emberwolf::getId)).toList();
        }
        return hunters;
    }

    /** The two wolves that lunge when this one howls. They run to opposite sides of the prey meanwhile. */
    private List<Emberwolf> answering() {
        return hunters().stream().filter(wolf -> wolf != this && wolf.isAlive() && !wolf.isSoaked() && !wolf.isOpen())
                .limit(2).toList();
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        LivingEntity before = getTarget();
        super.setTarget(fleeTicks > 0 ? null : target);
        LivingEntity prey = getTarget();
        if (prey == before) {
            return;
        }
        hunters = List.of();
        long now = level().getGameTime();
        if (prey == null) {
            lastPrey = before;
            preyLostAt = now;
        } else if (before == null && !isHelper()) {
            // The game drops the prey for a moment when it is hurt or loses sight. That must not begin the hunt again.
            if (prey != lastPrey || now - preyLostAt > REMEMBER_PREY) {
                startHunt(now);
            }
            // Hurt one and all of them come.
            packmates().stream().filter(mate -> mate.getTarget() == null).forEach(mate -> mate.setTarget(prey));
        }
    }

    /** Circles for a while before the first attack, unless others are hunting this prey already. */
    private void startHunt(long now) {
        nextHowl = now + FIRST_HOWL;
        if (hunters().stream().allMatch(wolf -> wolf == this)) {
            busyUntil = now + SIZING_UP;
        }
    }

    @Override
    protected boolean onPowerLeaves(ServerLevel level, boolean taken) {
        List<Emberwolf> mates = packmates();
        if (taken) {
            mates.forEach(Emberwolf::flee);
            return false;
        }
        Emberwolf heir = mates.stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (heir == null) {
            return false;
        }
        passWorthTo(heir);
        heir.succeed(level, this);
        if (getLastHurtByPlayer() instanceof ServerPlayer killer && !extra().isTold(killer)) {
            killer.sendOverlayMessage(Component.translatable("spellbeasts.emberwolf.passed_on"));
        }
        return true;
    }

    /** Takes the power over from a leader that died. It keeps its wounds, so nothing the players did was for nothing. */
    private void succeed(ServerLevel level, Emberwolf old) {
        entityData.set(DATA_LEADER, true);
        old.extra().followedBy(this);
        getAttribute(Attributes.MAX_HEALTH).removeModifier(PACKMATE_HEALTH);
        // It howls as soon as it can, so that everyone sees who leads now.
        nextHowl = 0;
        Vec3 way = position().subtract(old.position());
        for (int i = 0; i < 20; i++) {
            Vec3 spot = old.position().add(way.scale(i / 20.0));
            level.sendParticles(ParticleTypes.FLAME, spot.x, spot.y + 0.9, spot.z, 1, 0.05, 0.05, 0.05, 0.01);
        }
        playSound(EmberwolfModule.FLARE_SOUND, 1.2F, getVoicePitch());
    }

    /** Its leader was caught: the fire goes out and it runs. Soon it is gone, because there is nothing left to win from it. */
    private void flee() {
        fleeTicks = FLEE;
        setTarget(null);
        stopAttack();
        soak();
        getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(SOAKED_ID);
        playSound(EmberwolfModule.YELP_SOUND, 1, getVoicePitch());
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!isLeader() && fleeTicks == 0 && getLastHurtByPlayer() instanceof ServerPlayer killer) {
            extra().onOneOfMany(killer);
        }
    }

    // Fighting

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        long now = level().getGameTime();
        if (!isHelper() && hunters().stream().anyMatch(wolf -> wolf.isAlive() && now < wolf.busyUntil)) {
            return null;
        }
        boolean canLunge = !isSoaked() && distance <= LUNGE.reach() + 1 && hasLineOfSight(target);
        if (isHelper() && canLunge) {
            // Also from close by, because its fire is what it is there for.
            return LUNGE;
        }
        if (isLeader() && !isHelper() && !isSoaked() && now >= nextGreatAttack && distance < ENCIRCLE.reach() && hasLineOfSight(target)
                && Math.abs(target.getY() - getY()) < 2) {
            Attack great = choose()
                    .add(true, HARRY, isKeptAway() ? 6 : 3)
                    .add(distance < SHAKE.reach() - 1, SHAKE, isCrowded() ? 8 : 4)
                    .add(isRare(), ENCIRCLE, isCrowded() ? 6 : 4)
                    .pick();
            if (great != null) {
                return great;
            }
        }
        if (distance < SNAP.reach()) {
            return SNAP;
        }
        if (!canLunge) {
            return null;
        }
        if (isLeader() && now >= nextHowl && answering().size() == 2) {
            return HOWL;
        }
        if (isBusy(target)) {
            // Nobody eats in the middle of a pack.
            return LUNGE;
        }
        // Chance decides whose turn it is. A wolf that the prey is looking at goes sooner, so most lunges can be seen coming.
        Vec3 fromTarget = position().subtract(target.position()).normalize();
        boolean seen = target.getLookAngle().dot(fromTarget) > 0.3;
        return random.nextInt(seen ? 4 : 20) == 0 ? LUNGE : null;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == LUNGE || attack == HARRY ? AIM_LOCK + distance / LUNGE_SPEED : 0;
    }

    @Override
    protected int restAfter(Attack attack) {
        // A helper from a book has only a short time to be useful in.
        return isHelper() ? 0 : super.restAfter(attack);
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == LUNGE) {
            tickLunge(level, tick);
        } else if (attack == HOWL) {
            tickHowl(level, tick);
        } else if (attack == ENCIRCLE) {
            tickEncircle(level, tick);
        } else if (attack == HARRY) {
            tickHarry(level, tick);
        } else if (attack == SHAKE) {
            tickShake(level, tick);
        } else if (tick == 0) {
            busyUntil = level.getGameTime() + TURN;
            playSound(EmberwolfModule.GROWL_SOUND, 0.8F, getVoicePitch() * 1.3F);
        } else if (attack.isActive(tick)) {
            if (tick == attack.windUp()) {
                playSound(EmberwolfModule.SNAP_SOUND, 1, getVoicePitch());
            }
            strikeInFront(attack, 90);
        }
    }

    private void tickLunge(ServerLevel level, int tick) {
        long now = level.getGameTime();
        if (tick == 0) {
            busyUntil = now + TURN;
            if (now != secondLungeAt && isLeader() && isWeak() && !isHelper()) {
                // Two lunges in a row. The others have to wait for both.
                secondLungeAt = now + LUNGE.length();
                busyUntil = secondLungeAt + TURN;
            }
            playSound(EmberwolfModule.GROWL_SOUND, 1.5F, getVoicePitch());
        } else if (tick == LUNGE.windUp()) {
            // A hop that clears a step, or a whole block when the prey stands higher.
            boolean uphill = getTarget() != null && getTarget().getY() > getY() + 0.5;
            setDeltaMovement(getDeltaMovement().with(Direction.Axis.Y, uphill ? 0.42 : 0.25));
            playSound(EmberwolfModule.FLARE_SOUND, 1, getVoicePitch());
        }
        if (LUNGE.isActive(tick)) {
            dash(LUNGE_SPEED);
            level.sendParticles(ParticleTypes.FLAME, getX(), getY(0.6), getZ(), 3, 0.2, 0.2, 0.2, 0.01);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.4))) {
                if (strike(victim, LUNGE)) {
                    victim.igniteForSeconds(3);
                }
            }
        } else if (now + 1 == secondLungeAt && getTarget() != null && canReach(getTarget())) {
            // Not at a prey it can't reach, or the second lunge would put off its retreat.
            startAttack(LUNGE);
        }
    }

    private void startGreatAttack(ServerLevel level, Attack attack) {
        // The pack keeps out of its way.
        busyUntil = level.getGameTime() + attack.length();
        nextGreatAttack = busyUntil + (isRare() ? RARE_EVERY : GREAT_EVERY);
        playSound(EmberwolfModule.GROWL_SOUND, 2, getVoicePitch() * 0.8F);
    }

    private void tickEncircle(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick == 0) {
            startGreatAttack(level, ENCIRCLE);
        } else if (tick == ENCIRCLE.windUp()) {
            // The ring stays where its prey is now.
            ringMiddle = target == null ? position().add(aim().scale(RING)) : target.position();
            ringAngle = angleOnRing();
            ringLeft = Math.TAU;
            playSound(EmberwolfModule.FLARE_SOUND, 2, getVoicePitch() * 0.7F);
        }
        if (!ENCIRCLE.isActive(tick)) {
            return;
        }
        double angle = angleOnRing();
        ringLeft -= Math.max(0, Math.toRadians(Mth.wrapDegrees(Math.toDegrees(angle - ringAngle))));
        ringAngle = angle;
        Vec3 ahead = onRing(angle + RING_AHEAD);
        turnAim(ahead, 180);
        if (horizontalCollision && tick > ENCIRCLE.windUp() + 2 || Abyss.isBelow(level, position().add(aim()))) {
            // A wall or a lake of lava is in the way.
            endEarly();
            return;
        }
        dash(RING_SPEED);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.3))) {
            strike(victim, ENCIRCLE);
        }
        Vec3 tail = position().subtract(aim().scale(0.8));
        if (onGround() && Math.abs(tail.subtract(ringMiddle).horizontalDistance() - RING) < 1.2
                && (flames.isEmpty() || flames.getLast().at().distanceTo(tail) >= FLAME_EVERY)) {
            flames.add(new Flame(tail, level.getGameTime() + RING_BURNS));
        }
        if (ringLeft <= 0) {
            if (target != null && distanceTo(target) < LUNGE.reach() + 2) {
                startAttack(LUNGE);
            } else {
                endEarly();
            }
        }
    }

    /** Where on the ring it is, in radians. */
    private double angleOnRing() {
        return Math.atan2(getZ() - ringMiddle.z, getX() - ringMiddle.x);
    }

    private Vec3 onRing(double angle) {
        return ringMiddle.add(Math.cos(angle) * RING, 0, Math.sin(angle) * RING);
    }

    private void tickHarry(ServerLevel level, int tick) {
        if (tick == 0) {
            startGreatAttack(level, HARRY);
        }
        if (!HARRY.isActive(tick)) {
            return;
        }
        LivingEntity target = getTarget();
        int leapTick = (tick - HARRY.windUp()) % LEAP_EVERY;
        if (leapTick == 0) {
            // Each leap can hit again.
            nextStrike();
            setDeltaMovement(getDeltaMovement().with(Direction.Axis.Y, 0.25));
            playSound(EmberwolfModule.FLARE_SOUND, 1, getVoicePitch());
        }
        if (leapTick < LEAP) {
            dash(LUNGE_SPEED);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.4))) {
                strike(victim, HARRY);
            }
        } else {
            if (leapTick == LEAP) {
                playSound(EmberwolfModule.SNAP_SOUND, 1, getVoicePitch());
            }
            // Slides to a stop, and turns only as long as the next leap can still be read.
            if (onGround()) {
                setDeltaMovement(getDeltaMovement().multiply(0.5, 1, 0.5));
            }
            if (target != null && leapTick < LEAP_EVERY - AIM_LOCK) {
                turnAim(aimedPlace(HARRY, target), SPINS_ROUND);
            }
        }
    }

    /** The embers fly out in rays, and hurt whoever they reach. */
    private void tickShake(ServerLevel level, int tick) {
        if (tick == 0) {
            startGreatAttack(level, SHAKE);
        } else if (tick == SHAKE.windUp()) {
            playSound(EmberwolfModule.FLARE_SOUND, 2, getVoicePitch() * 0.8F);
        }
        ParticleOptions ember = isRare() ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME;
        if (tick < SHAKE.windUp()) {
            // Its coat glows up first.
            WarningParticles.send(level, ember, getX(), getY(0.8), getZ(), 2, 0.3, 0.2, 0.3, 0.02);
            return;
        }
        int since = tick - SHAKE.windUp();
        if (since >= EMBERS_FLY) {
            return;
        }
        double out = SHAKE.reach() * (since + 1) / EMBERS_FLY;
        for (int i = 0; i < 20; i++) {
            Vec3 at = position().add(Vec3.directionFromRotation(0, i * 18).scale(out));
            // In a low arc, down to the ground at the end.
            WarningParticles.send(level, ember, at.x, getY() + 0.2 + 1.1 * (1 - out / SHAKE.reach()), at.z, 1, 0.05, 0.05, 0.05, 0.01);
        }
        strikeAround(position(), out, SHAKE);
    }

    /** The flames that its ring has left burn whoever walks through them. */
    private void tickFlames(ServerLevel level) {
        flames.removeIf(flame -> level.getGameTime() >= flame.until());
        // Not its own body: a shield held against the flames must not throw the wolf back.
        DamageSource burning = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DamageTypes.IN_FIRE), null, this);
        for (int i = 0; i < flames.size(); i++) {
            Vec3 at = flames.get(i).at();
            if ((tickCount + i) % 4 == 0) {
                WarningParticles.send(level, ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 0.2, at.z, 2, 0.2, 0.1, 0.2, 0.01);
            }
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, FLAME_RADIUS * 2, 2, FLAME_RADIUS * 2), this::mayStrike)) {
                if (Math.abs(victim.getY() - at.y) < FLAME_HEIGHT && victim.position().subtract(at).horizontalDistance() < FLAME_RADIUS
                        && victim.hurtServer(level, burning, damageOf(ENCIRCLE))) {
                    victim.igniteForSeconds(4);
                }
            }
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == ENCIRCLE || attack == HARRY || attack == SHAKE) {
            victim.igniteForSeconds(4);
        }
    }

    /** Whether it is howling and can still be interrupted. */
    private boolean isCalling() {
        return calling && currentAttack() == HOWL;
    }

    private void tickHowl(ServerLevel level, int tick) {
        int end = HOWL.windUp() + HOWL.active();
        if (tick == 0) {
            calling = true;
            // A little longer than the howl, so that nobody gets in before the two that answer.
            busyUntil = level.getGameTime() + end + 2;
            nextHowl = level.getGameTime() + HOWL_EVERY;
        } else if (tick == HOWL.windUp() / 2) {
            // The head is on its way up.
            playSound(EmberwolfModule.HOWL_SOUND, 2, getVoicePitch());
        } else if (tick == end) {
            calling = false;
            for (Emberwolf wolf : answering()) {
                if (wolf.getTarget() != null && wolf.distanceTo(wolf.getTarget()) < LUNGE.reach() + 2) {
                    wolf.startAttack(LUNGE);
                }
            }
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (source.getDirectEntity() instanceof Snowball && isAlive()) {
            // Where it lives there is no water, but snow can be carried there.
            soak();
        }
        if (hurt && isCalling() && isAlive()) {
            // Nobody answers a howl that breaks off, so the whole pack loses its turn.
            stopAttack();
            playSound(EmberwolfModule.YELP_SOUND, 1, getVoicePitch());
        }
        return hurt;
    }

    @Override
    protected void blockedByItem(LivingEntity defender, DamageSource source, float damage, boolean fullyBlocked) {
        super.blockedByItem(defender, source, damage, fullyBlocked);
        if (currentAttack() == LUNGE || currentAttack() == HARRY) {
            setDeltaMovement(aim().scale(-0.4).add(0, 0.2, 0));
            openByChance(BOUNCE);
        }
    }

    /** Runs to its own place in the circle, which moves round the prey. */
    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (isHelper() || isSoaked() || !getSensing().hasLineOfSight(target)) {
            // Without its fire a wolf can only walk up and bite. It also comes straight for whoever hides from it.
            super.moveInFight(target, distance);
            return;
        }
        if (tickCount % 5 != 0) {
            return;
        }
        List<Emberwolf> hunters = hunters();
        double place = Math.TAU * hunters.indexOf(this) / hunters.size() + level().getGameTime() * CIRCLE_SPEED;
        double speed = 1;
        for (Emberwolf wolf : hunters) {
            List<Emberwolf> answering = wolf.isCalling() ? wolf.answering() : List.of();
            if (answering.size() == 2 && answering.contains(this)) {
                // Away from the other one. Both do this, so they end up on opposite sides.
                place = angleFrom(target, answering.get(answering.getFirst() == this ? 1 : 0)) + Math.PI;
                speed = 1.2;
            }
        }
        double here = angleFrom(target, this);
        double turn = Math.toRadians(Mth.wrapDegrees(Math.toDegrees(place - here)));
        double next = here + Math.clamp(turn, -CIRCLE_STEP, CIRCLE_STEP);
        getNavigation().moveTo(target.getX() + Math.cos(next) * CIRCLE, target.getY(), target.getZ() + Math.sin(next) * CIRCLE, speed);
    }

    /** Where on the circle round the prey a wolf is, in radians. */
    private static double angleFrom(LivingEntity prey, Emberwolf wolf) {
        return Math.atan2(wolf.getZ() - prey.getZ(), wolf.getX() - prey.getX());
    }

    // Fire and water

    /** Whether water has put its fire out. Works on both sides. */
    public boolean isSoaked() {
        return entityData.get(DATA_SOAKED);
    }

    @Override
    public void onSplash(PotionContents potion) {
        super.onSplash(potion);
        if (potion.is(PotionTags.EXTINGUISHES_ENTITIES)) {
            soak();
        }
    }

    /** Puts the fire out for a while, and ends a lunge or howl that has begun. */
    public void soak() {
        soakedTicks = SOAKED;
        // What it has set alight goes out with it.
        flames.clear();
        if (isSoaked() || !(level() instanceof ServerLevel level)) {
            return;
        }
        entityData.set(DATA_SOAKED, true);
        getAttribute(Attributes.MOVEMENT_SPEED).addOrUpdateTransientModifier(SOAKED_SPEED);
        playEntityOnFireExtinguishedSound();
        level.sendParticles(ParticleTypes.CLOUD, getX(), getY(0.7), getZ(), 15, 0.3, 0.3, 0.3, 0.03);
        if (fleeTicks == 0) {
            trickWorked();
        }
        if (currentAttack() != SNAP) {
            stopAttack();
        }
    }

    private void flareUp(ServerLevel level) {
        entityData.set(DATA_SOAKED, false);
        getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(SOAKED_ID);
        playSound(EmberwolfModule.FLARE_SOUND, 0.8F, getVoicePitch());
        level.sendParticles(ParticleTypes.FLAME, getX(), getY(0.8), getZ(), 12, 0.3, 0.2, 0.3, 0.03);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!isAlive()) {
            return;
        }
        if (!(level() instanceof ServerLevel level)) {
            if (random.nextInt(5) == 0) {
                // Sparks off its mane, or drops off its belly.
                level().addParticle(isSoaked() ? ParticleTypes.FALLING_WATER : isRare() ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SMALL_FLAME,
                        getRandomX(0.4), getY(isSoaked() ? 0.5 : 0.95), getRandomZ(0.4), 0, 0.02, 0);
            }
            return;
        }
        if (isInWaterOrRain()) {
            soak();
        } else if (isSoaked() && fleeTicks == 0 && --soakedTicks <= 0) {
            flareUp(level);
        }
        tickFlames(level);
        if (fleeTicks > 0) {
            if (--fleeTicks == 0 || level.getNearestPlayer(this, PACK_RANGE) == null) {
                discard();
            }
        } else if (tickCount % 40 == 0) {
            keepUpWithPack();
        }
    }

    /** Gives up on prey that got away. Between fights the pack trots about together, unless it eats or sleeps. */
    private void keepUpWithPack() {
        LivingEntity prey = getTarget();
        if (isDistracted()) {
            return;
        }
        if (prey == null) {
            packmates().stream().filter(wolf -> wolf.isLeader() && !isLeader() && distanceTo(wolf) > 6).findFirst()
                    .ifPresent(leader -> getNavigation().moveTo(leader, 0.8));
        } else if (!prey.isAlive() || prey.level() != level() || distanceTo(prey) > GIVE_UP) {
            // The game does this only for a wolf that found the prey itself, not for one that a packmate called.
            setTarget(null);
        }
    }

    // Sounds

    @Override
    public float getVoicePitch() {
        // The leader can be told by ear.
        return super.getVoicePitch() * (isLeader() ? 0.85F : 1);
    }

    // Saving

    @Override
    public boolean shouldBeSaved() {
        // A wolf that is running away is as good as gone.
        return fleeTicks == 0 && super.shouldBeSaved();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("Pack", UUIDUtil.CODEC, pack);
        output.putBoolean("Leader", isLeader());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        pack = input.read("Pack", UUIDUtil.CODEC).orElse(null);
        entityData.set(DATA_LEADER, input.getBooleanOr("Leader", true));
    }
}
