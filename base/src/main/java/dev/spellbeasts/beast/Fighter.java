package dev.spellbeasts.beast;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.ByLevel;
import dev.spellbeasts.util.ModSounds;
import dev.spellbeasts.util.WarningParticles;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What everything that fights by the rules of {@code docs/FIGHTS.md} shares, beast or not: levels, the rhythm of attacks and
 * the open state.
 *
 * <p>Its own class usually overrides three methods: {@link #pickAttack} says what to do next, {@link #tickAttack} makes the
 * attack happen, and {@link #moveInFight} says how it moves in between.
 */
public abstract class Fighter extends Monster {
    public static final int MIN_LEVEL = 1;
    public static final int MAX_LEVEL = 7;
    /** Everything in the wild has this one, wherever it is: no beast is harder than another because of the place. */
    public static final int WILD_LEVEL = 3;
    /** Told when somebody has solved its trick. */
    public static final Event<Consumer<Fighter>> TRICK_WORKED = EventFactory.createArrayBacked(Consumer.class,
            listeners -> fighter -> List.of(listeners).forEach(listener -> listener.accept(fighter)));
    // The level tables of docs/FIGHTS.md. Level III is the one on the sheets.
    private static final ByLevel HEALTH = new ByLevel(0.65F, 0.8F, 1, 1.2F, 1.45F, 1.75F, 2.15F);
    private static final ByLevel DAMAGE = new ByLevel(0.75F, 0.85F, 1, 1.15F, 1.35F, 1.55F, 1.75F);
    private static final ByLevel SIZE = new ByLevel(0.95F, 0.97F, 1, 1.03F, 1.06F, 1.1F, 1.15F);

    /** The aim stops following the target this many ticks before the attack lands, so stepping aside always works. */
    protected static final int AIM_LOCK = 6;
    private static final int REST = 40;
    /** However fast its target rides or flies, it never aims further ahead of it than this. */
    private static final double FURTHEST_AHEAD = 10;
    /** How much the newest tick counts for {@link #targetPace}. It has forgotten a change of direction after about 5 ticks. */
    private static final double PACE_NEWEST = 0.4;
    /** How much deeper than its usual cry of pain it groans when it loses its footing. */
    private static final float GROAN = 0.8F;
    private static final int OPEN_IMMUNITY = 60;
    /** A boss staggers when players take this part of its health within a short time. */
    private static final float STAGGERS_AT = 0.2F;
    /** That time depends on how much health it has: they have to take this much of it a second, on average. */
    private static final float STAGGER_PACE = 7;
    private static final int STAGGERED_FOR = 50;
    private static final int HEAVY_STEP_EVERY = 4;

    // What it notices about its target

    /** So many blows it takes since its last attack began, and then its rest is over. Hit it, and then get away. */
    private static final int PATIENCE = 3;
    /** What is left of its rest then, and when its target eats or draws a bow in front of it. */
    private static final int STARTLED = 8;
    /** So near to its body somebody is at its side, so far from it they keep away, in blocks. */
    private static final double AT_ITS_SIDE = 2.6;
    private static final double AWAY = 8;
    /** For so many ticks at its side, somebody crowds it, and for so many ticks away they mean to stay there. */
    private static final int CROWDS_AFTER = 50;
    private static final int KEEPS_AWAY_AFTER = 60;
    private static final double SEES_EATING = 10;
    private static final int RETREAT_AFTER_SECONDS = 5;
    /** Of all the health it lost, the part that players have to take with blows of their own for a win. */
    private static final float FAIR_SHARE = 0.75F;
    /** So long it takes to heal fully after the death of somebody who fought it. */
    private static final int RECOVERS_IN = 3 * 60 * 20;
    public static final int BURN_CREDIT = 15 * 20;
    protected static final Identifier MANY_PLAYERS = Spellbeasts.id("many_players");

    private static final EntityDataAccessor<Integer> DATA_LEVEL =
            SynchedEntityData.defineId(Fighter.class, EntityDataSerializers.INT);
    /** What to play: a running number, times {@link #ANIMATION_CODES}, plus one of the codes below. */
    private static final EntityDataAccessor<Integer> DATA_ANIMATION =
            SynchedEntityData.defineId(Fighter.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SECOND_SKIN =
            SynchedEntityData.defineId(Fighter.class, EntityDataSerializers.BOOLEAN);
    private static final int ANIMATION_CODES = 64;
    private static final int CODE_NONE = 0;
    private static final int CODE_OPEN = 1;
    /** The first attack of {@link #attacks}; the others follow. */
    private static final int CODE_ATTACK = 2;
    /** The same attacks again, but shown from their recovery on. */
    private static final int CODE_RECOVERY = 33;

    /** Client: how long the current attack or open state has been going. */
    public final AnimationState actionAnimation = new AnimationState();

    private @Nullable Attack attack;
    private int lastHeavyStep;
    private int attackTick;
    private float aimYaw;
    /**
     * The way its target goes in a tick, along the ground, evened out over the last few. Over the internet a player's steps
     * arrive unevenly, and whoever darts from side to side can't be read so well either.
     */
    private Vec3 targetPace = Vec3.ZERO;
    private int rest;
    /** Its last attack and the one before, and in which of its ticks each of them began last. */
    private @Nullable Attack lastAttack;
    private @Nullable Attack beforeLast;
    private final Map<Attack, Integer> lastUsed = new HashMap<>();
    /** The blows of its target since its last attack began. */
    private int blows;
    /** What players took from a boss lately. */
    private final List<Blow> lately = new ArrayList<>();
    /** For how many ticks its target has been at its side, and far away. */
    private int besideFor;
    private int awayFor;
    private int openTicks;
    private int openImmunity;
    /** For how long it hasn't been able to get at its target in this fight. */
    private int secondsOutOfReach;
    /** Whether it is being opened by {@link #openByChance} right now. */
    private boolean byChance;
    /** Everyone the current strike has hit already. */
    private final Set<Entity> struck = new HashSet<>();
    /** The health that players took with blows of their own, and all that it lost otherwise. */
    private float foughtDamage;
    private float otherDamage;
    /** Whether the last blow was a player's own, and whose the last one of those was. */
    private boolean wasFought;
    private @Nullable UUID foughtBy;
    /** The game time up to which it has healed since somebody died in its fight, or 0 while it doesn't recover. */
    private long recoveredUntil;

    protected Fighter(EntityType<? extends Fighter> entityType, Level level) {
        super(entityType, level);
    }

    /** The attributes they all start from. Health and speed still have to be added. */
    public static AttributeSupplier.Builder baseAttributes() {
        return createMonsterAttributes().add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1);
    }

    /** The speed attribute for a walking speed in blocks a second, as in {@code docs/FIGHTS.md}. */
    public static double walkingSpeed(double blocksPerSecond) {
        // The game squares the attribute on its way to a speed; 43.2 was measured on a walking mob.
        return Math.sqrt(blocksPerSecond / 43.2);
    }

    /** All its attacks. The order must not depend on anything, because clients are sent the number. */
    public abstract List<Attack> attacks();

    /** Its voice. */
    protected FighterSounds sounds() {
        return FighterSounds.VANILLA;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return sounds().ambient();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return sounds().hurt();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return sounds().death();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LEVEL, 0);
        builder.define(DATA_ANIMATION, CODE_NONE);
        builder.define(DATA_SECOND_SKIN, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new FightGoal());
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    /**
     * For how many ticks it still comes after somebody it can't see any more, as long as after a blow. With the 3 seconds that
     * the game gives them, one only had to step behind a pillar to be forgotten.
     */
    protected static final int REMEMBERS = 300;

    /** Boats and minecarts would be a cage. */
    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    // Level

    /** I to VII as 1 to 7. */
    public final int beastLevel() {
        return Math.max(MIN_LEVEL, entityData.get(DATA_LEVEL));
    }

    /** Whether it still needs a level, because nothing has set one since it was created. */
    protected final boolean hasNoLevel() {
        return entityData.get(DATA_LEVEL) == 0;
    }

    /** Beasts and Binders have two skins, and each wears one of them all its life. Works on both sides. */
    public final boolean showsSecondSkin() {
        return entityData.get(DATA_SECOND_SKIN);
    }

    /** Chance decides when it comes into the world, so this is only for one that has to look like another. */
    public final void setSecondSkin(boolean second) {
        entityData.set(DATA_SECOND_SKIN, second);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                                  EntitySpawnReason reason, @Nullable SpawnGroupData group) {
        setSecondSkin(level.getRandom().nextBoolean());
        return super.finalizeSpawn(level, difficulty, reason, group);
    }

    /** Sets the level with the health and size that go with it, and heals it fully. */
    public final void setBeastLevel(int newLevel) {
        int beastLevel = Math.clamp(newLevel, MIN_LEVEL, MAX_LEVEL);
        entityData.set(DATA_LEVEL, beastLevel);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(maxHealthAt(beastLevel));
        getAttribute(Attributes.SCALE).setBaseValue(sizeAt(beastLevel));
        setHealth(getMaxHealth());
        xpReward = 5 * beastLevel;
    }

    /** How large it is, compared with its model and its hitbox at level III. */
    protected float sizeAt(int beastLevel) {
        return SIZE.at(beastLevel);
    }

    protected float maxHealthAt(int beastLevel) {
        return (float) DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) getType())
                .getBaseValue(Attributes.MAX_HEALTH) * HEALTH.at(beastLevel);
    }

    // Attacks

    /**
     * What to do now that it has rested, or null to keep moving. Called every tick until it returns something.
     *
     * @param distance blocks to the target
     */
    protected abstract @Nullable Attack pickAttack(LivingEntity target, double distance);

    /**
     * Makes the attack happen, once a tick on the server. Turning, animation and timing are done already.
     *
     * @param tick counted from the start of the attack; see {@link Attack#isActive}
     */
    protected abstract void tickAttack(ServerLevel level, Attack attack, int tick);

    // Reading its target. pickAttack goes by these, so that what it does is an answer to what the player does.

    /** Begins a choice among the attacks that make sense right now. */
    protected final Choice choose() {
        return new Choice(random, lastAttack, beforeLast, lastUsed.keySet());
    }

    /** Its last attack, also while that is still going on. Null before the first. */
    protected final @Nullable Attack lastAttack() {
        return lastAttack;
    }

    /** Whether this attack has not begun for so many ticks. */
    protected final boolean hasRested(Attack attack, int ticks) {
        return tickCount - lastUsed.getOrDefault(attack, -ticks) >= ticks;
    }

    /** Whether its target sticks to its side or has just hit it several times. Time to get them off. */
    protected final boolean isCrowded() {
        return blows >= PATIENCE || besideFor >= CROWDS_AFTER;
    }

    /** Whether its target has stayed out of its reach for a while. Time to go and get them. */
    protected final boolean isKeptAway() {
        return awayFor >= KEEPS_AWAY_AFTER;
    }

    /** Whether its target eats, drinks or draws a bow: whatever takes both hands, but not a raised shield. */
    protected static boolean isBusy(LivingEntity target) {
        return target.isUsingItem() && !target.isBlocking();
    }

    /** Whether this creature is behind it, or beside its hind legs. */
    protected final boolean isAtItsBack(LivingEntity target) {
        return target.position().subtract(position()).dot(Vec3.directionFromRotation(0, yBodyRot)) < 0;
    }

    /** Whether its last attack is long enough ago for the next one. */
    protected final boolean hasRested() {
        return rest <= 0;
    }

    /** Whether it cuts its rest short when somebody hits it again and again, or eats in front of it. Those with phases of their own don't. */
    protected boolean isImpatient() {
        return true;
    }

    /** Called every tick with its target. */
    private void readTarget(LivingEntity target) {
        double distance = distanceTo(target);
        besideFor = distance - getBbWidth() / 2 < AT_ITS_SIDE ? besideFor + 1 : Math.max(besideFor - 3, 0);
        awayFor = distance > AWAY ? awayFor + 1 : 0;
        if (rest > STARTLED && isImpatient() && distance < SEES_EATING && isBusy(target) && hasLineOfSight(target)) {
            rest = STARTLED;
        }
    }

    /** How it moves between attacks, every tick. Walks up to the target unless overridden. */
    protected void moveInFight(LivingEntity target, double distance) {
        walkTo(target, 1);
    }

    /**
     * Where to go to walk round someone: this far from them, and turned this many radians from where it is now. Next to
     * somebody on a pillar this is down here, because nothing leads to a place in the air.
     */
    protected final Vec3 placeRound(LivingEntity target, float turn, double radius) {
        Vec3 out = position().subtract(target.position()).multiply(1, 0, 1).normalize();
        // Right below or above them every way is as good.
        Vec3 way = out.equals(Vec3.ZERO) ? Vec3.directionFromRotation(0, getYRot()) : out.yRot(turn);
        Vec3 place = target.position().add(way.scale(radius));
        return new Vec3(place.x, Math.min(getY(), target.getY()), place.z);
    }

    /**
     * Keeps walking up to someone. Call it every tick, or every tenth. While there is no way to the target, looking for one
     * takes the game the longest, and it already stands as near as it gets. So it looks less often then.
     */
    protected final void walkTo(LivingEntity target, double speed) {
        if (tickCount % (secondsOutOfReach > 0 ? 40 : 10) == 0) {
            getNavigation().moveTo(target, speed);
        }
    }

    /** Ticks between the end of this attack and the next one. */
    protected int restAfter(Attack attack) {
        return REST;
    }

    /** Starts an attack at once, whatever it was doing. {@link #pickAttack} is the usual way. */
    protected final void startAttack(Attack next) {
        int index = attacks().indexOf(next);
        if (index < 0) {
            throw new IllegalArgumentException(next.name() + " is not in the attack list of " + getType());
        }
        attack = next;
        attackTick = 0;
        beforeLast = lastAttack;
        lastAttack = next;
        lastUsed.put(next, tickCount);
        blows = 0;
        // Adding 0 turns -0 into 0. The game's approachDegrees crashes when it turns from -0 to 0.
        aimYaw = yBodyRot - facing(next) + 0F;
        struck.clear();
        getNavigation().stop();
        play(CODE_ATTACK + index);
    }

    /** Ends the current attack early. It then rests as usual. */
    protected final void stopAttack() {
        if (attack != null) {
            rest = blows >= PATIENCE && isImpatient() ? Math.min(restAfter(attack), STARTLED) : restAfter(attack);
            attack = null;
            play(CODE_NONE);
        }
    }

    /** Skips what is left of the active part and goes on with the recovery, for a charge or leap that is over early. */
    protected final void endEarly() {
        if (attack != null) {
            attackTick = attack.windUp() + attack.active();
            play(CODE_RECOVERY + attacks().indexOf(attack));
        }
    }

    /** The attack that is going on, or null. Server only. */
    public final @Nullable Attack currentAttack() {
        return attack;
    }

    /** Whether an attack of its is still coming. Server only. */
    public final boolean isWindingUp() {
        return attack != null && attackTick < attack.windUp();
    }

    /** How many ticks {@link #shownAttack} has been going. Works on both sides. */
    protected final int attackTicks() {
        return level().isClientSide() ? (int) (actionAnimation.getTimeInMillis(tickCount) / 50) : attackTick;
    }

    /** In an attack its body faces where it aims. The game lets the body of whoever stands still trail behind the head, on clients too. */
    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                if (shownAttack() == null) {
                    super.clientTick();
                } else {
                    yBodyRot = getYRot();
                }
            }
        };
    }

    private void tickCurrentAttack(ServerLevel level) {
        LivingEntity target = getTarget();
        if (target != null && attackTick < attack.windUp() - AIM_LOCK) {
            turnAim(aimedPlace(attack, target), turnSpeed());
        }
        // Set every tick, or the game would turn the body back to where it walks.
        float yaw = aimYaw + facing(attack);
        setYRot(yaw);
        setYHeadRot(yaw);
        yBodyRot = yaw;
        Attack running = attack;
        tickAttack(level, running, attackTick++);
        // The attack may have ended itself or started another one.
        if (attack == running && attackTick >= attack.length()) {
            stopAttack();
        }
    }

    /**
     * How many ticks ahead of its target it aims, for an attack that takes time to get there: {@link #AIM_LOCK} and the way.
     * Without this nobody who keeps moving is ever hit. The answer to it is to turn or stop once the aim is fixed.
     *
     * @param distance blocks to the place where it aims
     */
    protected double aimsAhead(Attack attack, double distance) {
        return 0;
    }

    /** The place where this attack would meet a target that just keeps going. */
    protected Vec3 aimedPlace(Attack attack, LivingEntity target) {
        Vec3 now = target.position();
        Vec3 place = now;
        // The way there depends on the place, and the place on the way. Three rounds are exact enough.
        for (int i = 0; i < 3; i++) {
            place = ahead(target, aimsAhead(attack, place.distanceTo(position())));
        }
        // Someone who runs up to it must not make it turn its back on them.
        boolean isPast = place.subtract(position()).multiply(1, 0, 1).dot(now.subtract(position())) <= 0;
        return isPast ? now : place;
    }

    /** Where its target will be after this many ticks if it just keeps going. Nobody runs through a wall. */
    protected final Vec3 ahead(LivingEntity target, double ticks) {
        Vec3 way = targetPace.scale(ticks);
        if (way.lengthSqr() < 0.01) {
            return target.position();
        }
        if (way.length() > FURTHEST_AHEAD) {
            way = way.normalize().scale(FURTHEST_AHEAD);
        }
        // Above a step, which stops nobody.
        Vec3 from = target.position().add(0, 1.2, 0);
        return level().clip(new ClipContext(from, from.add(way), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target))
                .getLocation().subtract(0, 1.2, 0);
    }

    private void followPace() {
        LivingEntity target = getTarget();
        Vec3 now = target == null ? Vec3.ZERO : target.getKnownMovement().multiply(1, 0, 1);
        targetPace = targetPace.lerp(now, PACE_NEWEST);
    }

    /** The yaw of a flat direction. */
    protected static float yawOf(Vec3 way) {
        return (float) Math.toDegrees(Mth.atan2(-way.x, way.z));
    }

    /** How far it turns in a tick while it aims, in degrees. */
    protected float turnSpeed() {
        return 20;
    }

    /** Turns the aim towards a point, by no more than this many degrees. Also for attacks that go on turning while they hurt. */
    protected final void turnAim(Vec3 point, float degrees) {
        Vec3 to = point.subtract(position());
        aimYaw = Mth.approachDegrees(aimYaw, (float) Math.toDegrees(Mth.atan2(-to.x, to.z)), degrees);
    }

    /** From so near on a run goes straight on. */
    private static final double STOPS_BENDING = 3;

    /** Lets a run bend after its target, by a few degrees a tick. That catches whoever walks to and fro, but not who steps aside late. */
    protected final void bendAfterTarget(float degrees) {
        LivingEntity target = getTarget();
        if (target != null && target.position().subtract(position()).dot(aim()) > STOPS_BENDING) {
            turnAim(target.position(), degrees);
        }
    }

    /** How far the body is turned away from the aim in this attack, in degrees: 180 for a kick with the hind legs. */
    protected float facing(Attack attack) {
        return 0;
    }

    /** The direction of the current attack, flat along the ground. */
    protected final Vec3 aim() {
        return Vec3.directionFromRotation(0, aimYaw);
    }

    /** Moves along the aim at this speed in blocks a tick. Call it every active tick of a leap or charge. */
    protected final void dash(double speed) {
        Vec3 aim = aim();
        setDeltaMovement(aim.x * speed, getDeltaMovement().y, aim.z * speed);
    }

    /** What this attack does at its level. */
    protected float damageOf(Attack attack) {
        return attack.damage() * DAMAGE.at(beastLevel());
    }

    /** In whose name it strikes. */
    protected DamageSource strikeSource() {
        return damageSources().mobAttack(this);
    }

    /**
     * Hits one creature with its body: not through walls, and a raised shield ends up in {@link #blockedByItem}.
     *
     * @return whether it was hurt
     */
    protected final boolean strike(LivingEntity victim, Attack attack) {
        return isExposed(victim, getBoundingBox().getCenter()) && strike(victim, attack, strikeSource());
    }

    /**
     * Hits one creature with something else than its body, like a bolt or a stone, wherever the two are. Also for a blow
     * that goes through rock on purpose. Throws the victim out of a boat. Each creature is hit once in an attack, unless
     * {@link #nextStrike} was called.
     *
     * @param source what shields, armour and the death message go by. It should name this fighter as the cause, but not as
     *               what touches the victim
     * @return whether it was hurt
     */
    protected final boolean strike(LivingEntity victim, Attack attack, DamageSource source) {
        return mayStrike(victim) && struck.add(victim) && strikeLate(victim, attack, source);
    }

    /** For what stays behind when the attack is long over, like a spike in the ground. It has to know by itself whom it has hit. */
    protected final boolean strikeLate(LivingEntity victim, Attack attack, DamageSource source) {
        if (!mayStrike(victim) || !(level() instanceof ServerLevel level)) {
            return false;
        }
        victim.stopRiding();
        boolean hurt = victim.hurtServer(level, source, damageOf(attack));
        if (hurt) {
            onStrike(victim, attack);
        }
        return hurt;
    }

    /** What an attack does to a creature besides the damage it has just taken. */
    protected void onStrike(LivingEntity victim, Attack attack) {
    }

    /** Throws or pulls a creature, see {@link Targets#tossSafely}. */
    protected final void toss(LivingEntity victim, Vec3 direction, double speed) {
        Targets.tossSafely(victim, direction, speed);
    }

    /** Lets an attack with several blows hit the same creature again. */
    protected final void nextStrike() {
        struck.clear();
    }

    /** Hits everything within the reach of the attack and this angle to both sides of the aim taken together. */
    protected final boolean strikeInFront(Attack attack, float degrees) {
        return strikeToward(aim(), attack, degrees);
    }

    /** As {@link #strikeInFront}, for blows to the side or the back. The direction is flat and one block long. */
    protected final boolean strikeToward(Vec3 direction, Attack attack, float degrees) {
        double limit = Math.cos(Math.toRadians(degrees / 2));
        boolean hit = false;
        for (LivingEntity victim : near(position(), attack.reach() + getBbWidth() / 2)) {
            Vec3 to = victim.position().subtract(position()).multiply(1, 0, 1);
            if (to.lengthSqr() < 0.01 || to.normalize().dot(direction) >= limit) {
                hit |= strike(victim, attack);
            }
        }
        return hit;
    }

    /** Hits everything around a point on the ground that no wall hides from this point. */
    protected final boolean strikeAround(Vec3 centre, double radius, Attack attack) {
        boolean hit = false;
        // Half a block up, so that a step or a carpet hides nobody.
        Vec3 from = centre.add(0, 0.5, 0);
        for (LivingEntity victim : near(centre, radius)) {
            hit |= isExposed(victim, from) && strike(victim, attack, strikeSource());
        }
        return hit;
    }

    /** What the ground is made of under its feet flies up at this place, this far to all sides. */
    protected final void throwUpGround(Vec3 at, int amount, double wide) {
        BlockState ground = getBlockStateOn();
        if (!ground.isAir() && level() instanceof ServerLevel level) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.1, at.z, amount, wide, 0.1, wide, 0.1);
        }
    }

    /** Everyone it may hurt whose hitbox is within this distance along the ground, and 3 blocks up or down. */
    private List<LivingEntity> near(Vec3 centre, double radius) {
        AABB box = AABB.ofSize(centre, radius * 2, 6, radius * 2);
        return level().getEntitiesOfClass(LivingEntity.class, box, victim -> mayStrike(victim)
                && Math.sqrt(Mth.square(victim.getX() - centre.x) + Mth.square(victim.getZ() - centre.z))
                        <= radius + victim.getBbWidth() / 2);
    }

    /** Whether any part of the creature can be seen from this point. The game asks the same for explosions. */
    private static boolean isExposed(LivingEntity victim, Vec3 from) {
        return ServerExplosion.getSeenPercent(from, victim) > 0;
    }

    /** Whether its attacks may hurt this creature now. */
    protected final boolean mayStrike(LivingEntity victim) {
        return victim != this && victim.isAlive() && canStrike(victim) && !isBystander(victim);
    }

    /** Pets and villagers only get hurt when they are its target, and pets also when they attack it. */
    private boolean isBystander(LivingEntity victim) {
        boolean harmless = victim instanceof AbstractVillager
                || victim instanceof OwnableEntity pet && pet.getOwnerReference() != null;
        return harmless && victim != getTarget() && !(victim instanceof Mob mob && mob.getTarget() == this);
    }

    /** Whether its attacks hurt this creature, which is alive and not itself. */
    protected abstract boolean canStrike(LivingEntity victim);

    /** A splash bottle broke within 4 blocks, even one with only water in it. On the server, whatever it is doing. */
    public void onSplash(PotionContents potion) {
    }

    /** The game forgets after 5 seconds who hurt a mob, but the fire of a weapon can last longer. */
    @Override
    protected @Nullable Player resolvePlayerResponsibleForDamage(DamageSource source) {
        Player responsible = super.resolvePlayerResponsibleForDamage(source);
        if (source.getEntity() instanceof Player player) {
            setLastHurtByPlayer(player, BURN_CREDIT);
        }
        return responsible;
    }

    // Being beaten

    @Override
    protected void actuallyHurt(ServerLevel level, DamageSource source, float amount) {
        if (getHealth() >= getMaxHealth()) {
            // It has healed, so what was done to it before no longer matters.
            foughtDamage = 0;
            otherDamage = 0;
        }
        float before = getHealth();
        super.actuallyHurt(level, source, damageTaken(source, amount));
        count(source, before - getHealth());
        if (source.isDirect() && source.getEntity() != null && source.getEntity() == getTarget() && !isOpen()
                && ++blows == PATIENCE && isImpatient()) {
            rest = Math.min(rest, STARTLED);
        }
    }

    /** Remembers whether this was a blow of a player's own. Lava, traps, explosions and pets are none, whoever set them up. */
    private void count(DamageSource source, float lost) {
        if (source.getEntity() == this) {
            return;
        }
        // What a blow leaves behind goes on hurting for a while, and no longer says whose it was.
        boolean goesOn = source.is(DamageTypes.ON_FIRE) || source.is(DamageTypes.MAGIC) || source.is(DamageTypes.WITHER)
                || source.is(DamageTypes.LIGHTNING_BOLT);
        if (!goesOn) {
            wasFought = source.getEntity() instanceof Player
                    && (!source.is(DamageTypeTags.IS_EXPLOSION) || source.getDirectEntity() instanceof Projectile);
            if (wasFought) {
                foughtBy = source.getEntity().getUUID();
            }
        }
        if (wasFought) {
            foughtDamage += lost;
            if (isBoss()) {
                staggerAfter(lost);
            }
        } else {
            otherDamage += lost;
        }
    }

    private record Blow(int at, float lost) {
    }

    /** One more blow to a boss. Enough of them in a short time make it stagger. */
    private void staggerAfter(float lost) {
        if (isOpen()) {
            return;
        }
        float enough = STAGGERS_AT * getMaxHealth();
        lately.add(new Blow(tickCount, lost));
        lately.removeIf(blow -> tickCount - blow.at > enough / STAGGER_PACE * 20);
        if (lately.stream().mapToDouble(Blow::lost).sum() >= enough && loseFooting(STAGGERED_FOR)) {
            lately.clear();
        }
    }

    /** The player who beat it, once it is dead. Null if too much of its health was lost to anything but the blows of players. */
    public final @Nullable ServerPlayer winner() {
        return foughtBy != null && foughtDamage >= FAIR_SHARE * (foughtDamage + otherDamage)
                && level().getPlayerByUUID(foughtBy) instanceof ServerPlayer player ? player : null;
    }

    /** What died without a fight leaves nothing, or lava would win every lair and every camp. */
    @Override
    protected boolean shouldDropLoot(ServerLevel level) {
        return super.shouldDropLoot(level) && winner() != null;
    }

    @Override
    public boolean shouldDropExperience() {
        return super.shouldDropExperience() && winner() != null;
    }

    // Open

    /**
     * Whether its trick has been solved, or a boss staggers: it can't act, and all but bosses take more damage. Works on both
     * sides.
     */
    public final boolean isOpen() {
        return entityData.get(DATA_ANIMATION) % ANIMATION_CODES == CODE_OPEN;
    }

    /**
     * Whether it is a boss. None of them has a trick, so nothing opens it. It is beaten by fighting, and staggers under many hard
     * blows in a short time.
     */
    public boolean isBoss() {
        return false;
    }

    /**
     * Opens it for this many ticks and ends its attack. Does nothing while it is open or for 60 ticks afterwards, so a trick
     * can't be repeated without end. That is how its trick shows; if this wasn't the trick, use
     * {@link #openByChance}.
     *
     * @return whether it opened
     */
    public boolean open(int ticks) {
        if (isBoss() || !loseFooting(ticks)) {
            return false;
        }
        if (!byChance) {
            trickWorked();
        }
        return true;
    }

    /**
     * Ends its attack and leaves it helpless for this many ticks, whether by a trick or because it staggers. Override it to end
     * what else it was doing.
     *
     * @return whether it did
     */
    protected boolean loseFooting(int ticks) {
        if (isOpen() || openImmunity > 0 || !isAlive() || !(level() instanceof ServerLevel)) {
            return false;
        }
        stopAttack();
        getNavigation().stop();
        openTicks = ticks;
        play(CODE_OPEN);
        groan();
        return true;
    }

    /**
     * What it sounds like when it loses its footing: its weight comes down on the ground, its feet stumble, and it groans in
     * its own voice. The bigger it is, the deeper all of that.
     */
    protected final void groan() {
        float size = bulk();
        float pitch = Math.clamp(1.35F - 0.27F * size, 0.8F, 1.25F);
        playSound(ModSounds.BEAST_OPEN, 1.3F, pitch);
        SoundEvent voice = getHurtSound(damageSources().generic());
        if (voice != null) {
            playSound(voice, 1.3F, GROAN * getVoicePitch());
        }
    }

    /** How wide it would be as a cube, in blocks. */
    private float bulk() {
        return (float) Math.cbrt(getBbWidth() * getBbWidth() * getBbHeight());
    }

    /** The block it walks on, and the weight on its feet if it is big. */
    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        super.playStepSound(pos, state);
        float size = bulk();
        // An attack has sounds of its own, and at full speed it would be one long rumble.
        if (size > 1 && attack == null && tickCount - lastHeavyStep >= HEAVY_STEP_EVERY) {
            lastHeavyStep = tickCount;
            playSound(ModSounds.BEAST_STEP, 0.25F * (size - 0.7F), Math.clamp(1.4F - 0.28F * size, 0.8F, 1.2F));
        }
    }

    /** The same as {@link #open}, for a mistake that isn't the trick, like running into a shield. {@link #TRICK_WORKED} stays silent. */
    protected final boolean openByChance(int ticks) {
        byChance = true;
        try {
            return open(ticks);
        } finally {
            byChance = false;
        }
    }

    /** Tells whoever wants to know that its trick was solved. Call it if the trick does something else than open it. */
    protected final void trickWorked() {
        TRICK_WORKED.invoker().accept(this);
    }

    /** Ends the open state early. */
    protected final void close() {
        if (isOpen()) {
            openTicks = 0;
            openImmunity = OPEN_IMMUNITY;
            // Those were for solving its trick.
            blows = 0;
            play(CODE_NONE);
        }
    }

    private void tickOpen(ServerLevel level) {
        if (!isOpen()) {
            openImmunity--;
        } else if (--openTicks <= 0) {
            close();
        } else if (openTicks % 5 == 0) {
            WarningParticles.send(level, ParticleTypes.CRIT, getX(), getY(1.15), getZ(), 3, 0.25, 0.1, 0.25, 0.05);
        }
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || isOpen();
    }

    /**
     * How much of a hit gets through, before armour: double while open, unless it is a boss. One with a shell overrides this
     * and calls super.
     */
    protected float damageTaken(DamageSource source, float amount) {
        return isOpen() && !isBoss() ? amount * 2 : amount;
    }

    // Animation

    private void play(int code) {
        int serial = entityData.get(DATA_ANIMATION) / ANIMATION_CODES + 1;
        entityData.set(DATA_ANIMATION, serial % 1024 * ANIMATION_CODES + code);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_ANIMATION.equals(accessor) && level().isClientSide()) {
            int code = entityData.get(DATA_ANIMATION) % ANIMATION_CODES;
            if (code == CODE_NONE) {
                actionAnimation.stop();
            } else {
                Attack shown = shownAttack();
                actionAnimation.start(code < CODE_RECOVERY ? tickCount : tickCount - shown.windUp() - shown.active());
            }
        }
    }

    /** The attack to draw, or null. Unlike {@link #currentAttack} this works on the client. */
    public final @Nullable Attack shownAttack() {
        int code = entityData.get(DATA_ANIMATION) % ANIMATION_CODES;
        return code < CODE_ATTACK ? null : attacks().get(code - (code < CODE_RECOVERY ? CODE_ATTACK : CODE_RECOVERY));
    }

    /** For a figure that is only looked at: shows this attack from its beginning, or none. Works on the client. */
    public final void showAttack(@Nullable Attack attack) {
        play(attack == null ? CODE_NONE : CODE_ATTACK + attacks().indexOf(attack));
    }

    // Every tick

    @Override
    public void aiStep() {
        if (level() instanceof ServerLevel level && isAlive()) {
            // Before it can find a new target, or the time while nobody was near would be lost.
            recover(level);
        }
        super.aiStep();
        if (level() instanceof ServerLevel level && isAlive()) {
            tickOpen(level);
            followPace();
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (attack != null) {
            tickCurrentAttack(level);
        } else {
            rest--;
        }
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (target instanceof Player player && getTarget() == null && canStrike(player)) {
            growForCrowd(player);
        }
        super.setTarget(target);
    }

    /** Whether a player near the start of its first fight makes it stronger. */
    protected boolean isPartOfCrowd(Player player) {
        return !player.isSpectator() && !player.isCreative();
    }

    /**
     * Whether the ground ends just in front of it, with a deep drop or lava behind the edge. Water is no edge.
     *
     * @param step    how far it gets in the next tick
     * @param above   how many blocks above its feet a step may be
     * @param deepest the deepest drop it takes, in blocks
     */
    protected final boolean isEdgeAhead(double step, int above, int deepest) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(position().add(aim().scale(getBbWidth() / 2 + step))).above(above).mutable();
        // From there down to the ground below the deepest drop.
        for (int down = -above; down <= deepest + 1; down++) {
            BlockState state = level().getBlockState(pos);
            if (state.getFluidState().is(FluidTags.LAVA)) {
                return true;
            }
            if (!state.getFluidState().isEmpty() || !state.getCollisionShape(level(), pos).isEmpty()) {
                return false;
            }
            pos.move(Direction.DOWN);
        }
        return true;
    }

    /** The part of its health that it gains for each player after the first. */
    protected float healthPerExtraPlayer() {
        return 0.4F;
    }

    /** From now on those who fought this player heal, as soon as they have nobody left to fight. */
    static void onDeathOf(ServerPlayer player) {
        for (Entity entity : player.level().getAllEntities()) {
            if (entity instanceof Fighter fighter && fighter.isAlive() && fighter.getHealth() < fighter.getMaxHealth()
                    && (fighter.getTarget() == player || player.getUUID().equals(fighter.foughtBy)) && fighter.recoversAfterFight()) {
                fighter.recoveredUntil = player.level().getGameTime();
            }
        }
    }

    /** Whether the death of a player makes it heal slowly. Not one that starts its fight anew by itself. */
    protected boolean recoversAfterFight() {
        return true;
    }

    /** Once a second. The time while it wasn't loaded counts too, because a player often wakes up far away. */
    private void recover(ServerLevel level) {
        if (recoveredUntil == 0) {
            return;
        }
        long now = level.getGameTime();
        if (getTarget() != null && getTarget().isAlive()) {
            recoveredUntil = now;
        } else if (now - recoveredUntil >= 20) {
            heal(getMaxHealth() * (now - recoveredUntil) / RECOVERS_IN);
            recoveredUntil = getHealth() < getMaxHealth() ? now : 0;
        }
    }

    /** Adds health for each extra player nearby. Happens once, at the start of its first fight. */
    private void growForCrowd(Player first) {
        AttributeInstance maxHealth = getAttribute(Attributes.MAX_HEALTH);
        int others = level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(24),
                player -> player != first && isPartOfCrowd(player)).size();
        if (others > 0 && !maxHealth.hasModifier(MANY_PLAYERS)) {
            // The same share as before, because a shape that the Founder turns back into may have been hurt already.
            float share = getHealth() / getMaxHealth();
            maxHealth.addPermanentModifier(new AttributeModifier(MANY_PLAYERS, healthPerExtraPlayer() * others,
                    AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            setHealth(getMaxHealth() * share);
        }
    }

    /** Takes that away again, for one that can be fought more than once. */
    protected final void forgetCrowd() {
        getAttribute(Attributes.MAX_HEALTH).removeModifier(MANY_PLAYERS);
        setHealth(getMaxHealth());
    }

    /** Whether it can get at the target at all. Those that shoot or fly should say so here. Asked once a second. */
    protected boolean canReach(LivingEntity target) {
        if (distanceTo(target) < 3 && hasLineOfSight(target)) {
            return true;
        }
        Path path = getNavigation().createPath(target, 1);
        return path != null && path.canReach();
    }

    /** Moves and attacks while it has a target, and backs off to heal when it can't get at it. */
    private final class FightGoal extends Goal {
        private FightGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        /** An attack that has begun goes on without a target. Otherwise a stroll could start and carry it off meanwhile. */
        @Override
        public boolean canUse() {
            return attack != null || getTarget() != null && getTarget().isAlive();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            secondsOutOfReach = 0;
            besideFor = 0;
            awayFor = 0;
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (target != null && isNewSecond() && !wouldGetOldPath(target)) {
                // Also during an attack, or attacks that can't reach would put off the retreat.
                secondsOutOfReach = canReach(target) ? 0 : secondsOutOfReach + 1;
                if (secondsOutOfReach == RETREAT_AFTER_SECONDS) {
                    // Or it would first finish its walk to the target, and might get near enough to attack after all.
                    getNavigation().stop();
                }
            }
            if (target != null) {
                readTarget(target);
            }
            if (attack != null || target == null) {
                return;
            }
            getLookControl().setLookAt(target, 30, 30);
            if (secondsOutOfReach >= RETREAT_AFTER_SECONDS) {
                retreatFrom(target);
                return;
            }
            double distance = distanceTo(target);
            Attack next = rest <= 0 ? pickAttack(target, distance) : null;
            if (next != null) {
                startAttack(next);
            } else {
                moveInFight(target, distance);
            }
        }

        /** Its own second, so that a pack doesn't look for its paths all in the same tick. */
        private boolean isNewSecond() {
            return (tickCount + getId()) % 20 == 0;
        }

        /**
         * Whether {@link #canReach} can't be answered now. Asked twice about the same place while it walks somewhere else, the
         * game returns the path it is walking, as if that led to the target. A retreat would end because of itself.
         */
        private boolean wouldGetOldPath(LivingEntity target) {
            return !getNavigation().isDone() && isAt(target, getNavigation().getTargetPos())
                    && !isAt(target, getNavigation().getPath().getTarget());
        }

        /** Whatever the height, because the game looks for the ground below someone in the air. */
        private static boolean isAt(LivingEntity target, @Nullable BlockPos pos) {
            return pos != null && pos.getX() == target.getBlockX() && pos.getZ() == target.getBlockZ();
        }

        private void retreatFrom(LivingEntity target) {
            if (!isNewSecond()) {
                return;
            }
            heal(getMaxHealth() * 0.05F);
            // Once a second at most: in a corner there may be nowhere to go, and it would search in every tick.
            if (getNavigation().isDone()) {
                Vec3 away = DefaultRandomPos.getPosAway(Fighter.this, 16, 7, target.position());
                if (away != null) {
                    getNavigation().moveTo(away.x, away.y, away.z, 1);
                }
            }
        }
    }

    // Saving

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("BeastLevel", beastLevel());
        output.putBoolean("SecondSkin", showsSecondSkin());
        output.putFloat("FoughtDamage", foughtDamage);
        output.putFloat("OtherDamage", otherDamage);
        output.storeNullable("FoughtBy", UUIDUtil.CODEC, foughtBy);
        output.putLong("RecoveredUntil", recoveredUntil);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        setSecondSkin(input.getBooleanOr("SecondSkin", false));
        foughtDamage = input.getFloatOr("FoughtDamage", 0);
        otherDamage = input.getFloatOr("OtherDamage", 0);
        foughtBy = input.read("FoughtBy", UUIDUtil.CODEC).orElse(null);
        recoveredUntil = input.getLongOr("RecoveredUntil", 0);
        // Health and size were saved with the attributes, so only the number itself is missing.
        input.getInt("BeastLevel").ifPresent(saved -> {
            // Commands can write any number here, but the tables end at the highest level.
            int beastLevel = Math.clamp(saved, MIN_LEVEL, MAX_LEVEL);
            entityData.set(DATA_LEVEL, beastLevel);
            xpReward = 5 * beastLevel;
        });
    }
}
