package dev.spellbeasts.beast.emberwolf;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.GroundRing;
import dev.spellbeasts.beast.Hunts;
import dev.spellbeasts.beast.Tracks;
import dev.spellbeasts.item.BeastItems;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.PotionTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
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
    /** Rare: both paws come down and a ring of fire runs out. Whoever jumps it isn't burnt. */
    static final Attack STAMP = new Attack("stamp", 24, 14, 18, 9, 14);
    /** Rare: a long breath of fire that follows its prey slowly. Run round it, not away. */
    static final Attack BREATH = new Attack("breath", 20, 32, 20, 7, 7);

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
    /** Ticks between two rare attacks. */
    private static final int RARE_EVERY = 6 * 20;
    /** Every how many ticks its breath burns whoever is still in it. */
    private static final int BREATH_BURNS = 10;
    private static final float BREATH_WIDTH = 50;
    /** Degrees a tick. Someone who runs round it close by is faster. */
    private static final float BREATH_TURNS = 3;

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
    private long nextRareAttack;
    private final GroundRing ring = new GroundRing(this, STAMP);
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
        int others = Hunts.isFirst(this) ? 1 : beastLevel() >= 3 ? 3 : 2;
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
        // Somebody whose weapon is hot but full has been told so already.
        if (getLastHurtByPlayer() instanceof ServerPlayer killer && !BeastItems.isHot(killer.getMainHandItem(), level)) {
            killer.sendOverlayMessage(Component.translatable("spellbeasts.emberwolf.passed_on"));
        }
        return true;
    }

    /** Takes the power over from a leader that died. It keeps its wounds, so nothing the players did was for nothing. */
    private void succeed(ServerLevel level, Emberwolf old) {
        entityData.set(DATA_LEADER, true);
        Tracks.passOn(old, this);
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
        // Somewhere a new player with a hot sword has to learn why this wolf gave nothing.
        if (!isLeader() && fleeTicks == 0 && getLastHurtByPlayer() instanceof ServerPlayer killer
                && BeastItems.isHot(killer.getMainHandItem(), level())) {
            killer.sendOverlayMessage(Component.translatable("spellbeasts.emberwolf.not_the_leader"));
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
        if (isRare() && !isSoaked() && now >= nextRareAttack && distance < BREATH.reach() && hasLineOfSight(target)) {
            return distance < 4 || random.nextBoolean() ? STAMP : BREATH;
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
        // Chance decides whose turn it is. A wolf that the prey is looking at goes sooner, so most lunges can be seen coming.
        Vec3 fromTarget = position().subtract(target.position()).normalize();
        boolean seen = target.getLookAngle().dot(fromTarget) > 0.3;
        return random.nextInt(seen ? 4 : 20) == 0 ? LUNGE : null;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == LUNGE ? AIM_LOCK + distance / LUNGE_SPEED : 0;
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
        } else if (attack == STAMP || attack == BREATH) {
            tickRareAttack(level, attack, tick);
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

    private void tickRareAttack(ServerLevel level, Attack attack, int tick) {
        if (tick == 0) {
            // The pack keeps out of the fire.
            busyUntil = level.getGameTime() + attack.length();
            nextRareAttack = busyUntil + RARE_EVERY;
            playSound(EmberwolfModule.GROWL_SOUND, 2, getVoicePitch() * 0.8F);
        } else if (tick == attack.windUp()) {
            playSound(EmberwolfModule.FLARE_SOUND, 2, getVoicePitch() * 0.7F);
        }
        if (attack == STAMP) {
            ring.tick(level, tick);
        } else if (attack.isActive(tick)) {
            breathe(level, tick - attack.windUp());
        }
    }

    private void breathe(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (target != null) {
            turnAim(target.position(), BREATH_TURNS);
        }
        if (tick % BREATH_BURNS == 0) {
            nextStrike();
        }
        strikeInFront(BREATH, BREATH_WIDTH);
        Vec3 mouth = position().add(aim().scale(1.1)).add(0, getBbHeight() * 0.7, 0);
        for (int i = 0; i < 7; i++) {
            Vec3 way = aim().yRot((random.nextFloat() - 0.5F) * BREATH_WIDTH * Mth.DEG_TO_RAD);
            // With a count of 0 the numbers are its speed.
            level.sendParticles(random.nextInt(3) == 0 ? ParticleTypes.FLAME : ParticleTypes.SOUL_FIRE_FLAME,
                    mouth.x, mouth.y, mouth.z, 0, way.x, -0.06, way.z, 0.35 + random.nextDouble() * 0.15);
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == STAMP || attack == BREATH) {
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
        if (currentAttack() == LUNGE) {
            setDeltaMovement(aim().scale(-0.4).add(0, 0.2, 0));
            openByChance(BOUNCE);
        }
    }

    /** Runs to its own place in the circle, which moves round the prey. */
    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (isHelper() || isSoaked()) {
            // Without its fire a wolf can only walk up and bite.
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
            ring.show();
            showRing();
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
        if (fleeTicks > 0) {
            if (--fleeTicks == 0 || level.getNearestPlayer(this, PACK_RANGE) == null) {
                discard();
            }
        } else if (tickCount % 40 == 0) {
            keepUpWithPack();
        }
    }

    /** Client: flames on the ring of its stamp. */
    private void showRing() {
        int ticks = shownAttack() == STAMP ? attackTicks() - STAMP.windUp() : -1;
        if (ticks < 0 || ticks >= STAMP.active()) {
            return;
        }
        double radius = STAMP.reach() * (ticks + 1) / STAMP.active();
        for (int i = 0; i < 8 + radius * 5; i++) {
            double angle = random.nextDouble() * Math.TAU;
            level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, getX() + Math.cos(angle) * radius, getY() + 0.15,
                    getZ() + Math.sin(angle) * radius, 0, 0.05, 0);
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
    protected SoundEvent getAmbientSound() {
        return EmberwolfModule.AMBIENT_SOUND;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return EmberwolfModule.HURT_SOUND;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return EmberwolfModule.DEATH_SOUND;
    }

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
