package dev.spellbeasts.beast;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.item.BeastBook;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.power.PowerDamage;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.power.Weapon;
import dev.spellbeasts.util.ByLevel;
import dev.spellbeasts.util.Later;
import dev.spellbeasts.util.ModSounds;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What all beasts share: levels, the rhythm of attacks, the open state, being caught, and helping from a book.
 *
 * <p>A beast's own class usually overrides three methods: {@link #pickAttack} says what to do next,
 * {@link #tickAttack} makes the attack happen, and {@link #moveInFight} says how it moves in between.
 */
public abstract class BeastEntity extends Monster {
    // The level tables of docs/FIGHTS.md. Level III is the one on the sheets.
    private static final ByLevel HEALTH = new ByLevel(0.65F, 0.8F, 1, 1.2F, 1.45F, 1.75F, 2.15F);
    private static final ByLevel DAMAGE = new ByLevel(0.75F, 0.85F, 1, 1.15F, 1.35F, 1.55F, 1.75F);
    private static final ByLevel SIZE = new ByLevel(0.95F, 0.97F, 1, 1.03F, 1.06F, 1.1F, 1.15F);
    // The table for beasts that help from a book, docs/POWERS.md.
    private static final ByLevel HELPER_HEALTH = new ByLevel(20, 25, 30, 36, 43, 52, 64);
    private static final ByLevel HELPER_DAMAGE = new ByLevel(3, 3.5F, 4.5F, 5.5F, 6.5F, 8, 10);

    /** The aim stops following the target this many ticks before the attack lands, so stepping aside always works. */
    private static final int AIM_LOCK = 6;
    private static final int REST = 40;
    private static final int OPEN_IMMUNITY = 60;
    private static final int RETREAT_AFTER_SECONDS = 5;
    private static final int BURN_CREDIT = 15 * 20;
    private static final int LEAVE_AFTER = 60 * 20;
    private static final double LONELY_RANGE = 128;
    private static final double HELPER_RANGE = 16;
    private static final double HELPER_LEASH = 24;
    private static final Identifier MANY_PLAYERS = Spellbeasts.id("many_players");

    private static final EntityDataAccessor<Integer> DATA_LEVEL =
            SynchedEntityData.defineId(BeastEntity.class, EntityDataSerializers.INT);
    /** What to play: a running number, times {@link #ANIMATION_CODES}, plus one of the codes below. */
    private static final EntityDataAccessor<Integer> DATA_ANIMATION =
            SynchedEntityData.defineId(BeastEntity.class, EntityDataSerializers.INT);
    private static final int ANIMATION_CODES = 64;
    private static final int CODE_NONE = 0;
    private static final int CODE_OPEN = 1;
    /** The first attack of the type; the others follow. */
    private static final int CODE_ATTACK = 2;

    /** Client: how long the current attack or open state has been going. */
    public final AnimationState actionAnimation = new AnimationState();

    private @Nullable Attack attack;
    private int attackTick;
    private float aimYaw;
    private int rest;
    private int openTicks;
    private int openImmunity;
    /** Everyone the current strike has hit already. */
    private final Set<Entity> struck = new HashSet<>();

    private BlockPos appearedAt = BlockPos.ZERO;
    private int lonelyTicks;
    /** The player whose gear it broke out of, and whether it was an Elder there. */
    private @Nullable UUID escapedFrom;
    private boolean elder;

    private @Nullable ServerPlayer owner;
    private int helperTicks;

    /** The weapon that hit it last, and when. */
    private @Nullable Weapon lastWeapon;
    private long lastWeaponTime;

    protected BeastEntity(EntityType<? extends BeastEntity> entityType, Level level) {
        super(entityType, level);
    }

    public final BeastType<?> beastType() {
        return BeastTypes.of(getType());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LEVEL, 0);
        builder.define(DATA_ANIMATION, CODE_NONE);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new FightGoal());
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 1));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 12));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, BeastEntity.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true,
                (target, level) -> !isHelper() && target.distanceToSqr(this) < Mth.square(beastType().noticeRange())));
    }

    // Level

    /** I to VII as 1 to 7. */
    public final int beastLevel() {
        return Math.max(BoundBeast.MIN_LEVEL, entityData.get(DATA_LEVEL));
    }

    /** Sets the level with the health and size that go with it, and heals it fully. */
    public final void setBeastLevel(int newLevel) {
        int beastLevel = Math.clamp(newLevel, BoundBeast.MIN_LEVEL, BoundBeast.MAX_LEVEL);
        entityData.set(DATA_LEVEL, beastLevel);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(isHelper() ? HELPER_HEALTH.at(beastLevel)
                : DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) getType()).getBaseValue(Attributes.MAX_HEALTH) * HEALTH.at(beastLevel));
        getAttribute(Attributes.SCALE).setBaseValue(SIZE.at(beastLevel));
        setHealth(getMaxHealth());
        xpReward = 5 * beastLevel;
    }

    /** The level a wild beast has here: higher far from spawn and where the local difficulty is high. */
    public static int wildLevel(ServerLevel level, BlockPos pos) {
        SpellbeastsConfig config = SpellbeastsConfig.get();
        double distance = Math.sqrt(pos.distSqr(level.getRespawnData().pos()));
        double wild = 1 + Math.min(3, distance / config.blocksPerLevel)
                + 1.5 * level.getCurrentDifficultyAt(pos).getSpecialMultiplier() + level.getRandom().nextDouble() - 0.5;
        return Math.clamp((int) Math.round(wild), 1, config.maxWildLevel);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                                  EntitySpawnReason reason, @Nullable SpawnGroupData group) {
        if (entityData.get(DATA_LEVEL) == 0) {
            setBeastLevel(wildLevel(level.getLevel(), blockPosition()));
        }
        if (reason == EntitySpawnReason.SPAWN_ITEM_USE || reason == EntitySpawnReason.COMMAND) {
            // Someone put it here on purpose, so it doesn't leave at noon.
            setPersistenceRequired();
        }
        if (reason != EntitySpawnReason.REINFORCEMENT) {
            // It is only added to the world after this.
            ServerLevel world = level.getLevel();
            Later.run(1, () -> {
                if (isAlive()) {
                    onAppear(world);
                }
            });
        }
        appearedAt = blockPosition();
        return super.finalizeSpawn(level, difficulty, reason, group);
    }

    /** Where it came into the world. */
    public final BlockPos appearedAt() {
        return appearedAt;
    }

    /**
     * Called once when it appears in the wild, by itself, from an egg or by a command. A pack brings its other members
     * here. Spawn those with {@link EntitySpawnReason#REINFORCEMENT}, or each would bring its own pack, and give them the
     * same level with {@link #setBeastLevel}.
     */
    protected void onAppear(ServerLevel level) {
    }

    /** A player pulled it in with a fishing rod, with or without a beast in it. Wild beasts only. */
    public void onReeled(ServerPlayer player) {
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    /** Boats and minecarts would be a cage. */
    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable("spellbeasts.beast_with_level", super.getTypeName(),
                Component.translatable("enchantment.level." + beastLevel()));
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

    /** How it moves between attacks, every tick. Walks up to the target unless overridden. */
    protected void moveInFight(LivingEntity target, double distance) {
        if (tickCount % 10 == 0) {
            getNavigation().moveTo(target, 1);
        }
    }

    /** Ticks between the end of this attack and the next one. */
    protected int restAfter(Attack attack) {
        return REST;
    }

    /** Starts an attack at once, whatever it was doing. {@link #pickAttack} is the usual way. */
    protected final void startAttack(Attack next) {
        int index = beastType().attacks().indexOf(next);
        if (index < 0) {
            throw new IllegalArgumentException(next.name() + " is not in the attack list of " + beastType().id());
        }
        attack = next;
        attackTick = 0;
        aimYaw = yBodyRot;
        struck.clear();
        getNavigation().stop();
        play(CODE_ATTACK + index);
    }

    /** Ends the current attack early. It then rests as usual. */
    protected final void stopAttack() {
        if (attack != null) {
            rest = restAfter(attack);
            attack = null;
            play(CODE_NONE);
        }
    }

    /** The attack that is going on, or null. Server only. */
    public final @Nullable Attack currentAttack() {
        return attack;
    }

    private void tickCurrentAttack(ServerLevel level) {
        LivingEntity target = getTarget();
        if (target != null && attackTick < attack.windUp() - AIM_LOCK) {
            Vec3 to = target.position().subtract(position());
            aimYaw = Mth.approachDegrees(aimYaw, (float) Math.toDegrees(Mth.atan2(-to.x, to.z)), 20);
        }
        // Set every tick, or the game would turn the body back to where it walks.
        setYRot(aimYaw);
        setYHeadRot(aimYaw);
        yBodyRot = aimYaw;
        Attack running = attack;
        tickAttack(level, running, attackTick++);
        // The attack may have ended itself or started another one.
        if (attack == running && attackTick >= attack.length()) {
            stopAttack();
        }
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

    /** What this attack does at the beast's level. */
    protected final float damageOf(Attack attack) {
        return isHelper() ? HELPER_DAMAGE.at(beastLevel()) : attack.damage() * DAMAGE.at(beastLevel());
    }

    /**
     * Hits one creature with an attack, and throws it out of a boat. Each creature is hit once in an attack, unless
     * {@link #nextStrike} was called. A raised shield ends up in {@link #blockedByItem}.
     *
     * @return whether it was hurt
     */
    protected final boolean strike(LivingEntity victim, Attack attack) {
        if (!canStrike(victim) || !struck.add(victim) || !(level() instanceof ServerLevel level)) {
            return false;
        }
        victim.stopRiding();
        DamageSource source = isHelper() ? PowerDamage.source(owner, this) : damageSources().mobAttack(this);
        return victim.hurtServer(level, source, damageOf(attack));
    }

    /** Lets an attack with several blows hit the same creature again. */
    protected final void nextStrike() {
        struck.clear();
    }

    /** Hits everything within the reach of the attack and this angle to both sides of the aim taken together. */
    protected final boolean strikeInFront(Attack attack, float degrees) {
        double limit = Math.cos(Math.toRadians(degrees / 2));
        boolean hit = false;
        for (LivingEntity victim : near(position(), attack.reach() + getBbWidth() / 2)) {
            Vec3 to = victim.position().subtract(position()).multiply(1, 0, 1);
            if (to.lengthSqr() < 0.01 || to.normalize().dot(aim()) >= limit) {
                hit |= strike(victim, attack);
            }
        }
        return hit;
    }

    /** Hits everything around a point. */
    protected final boolean strikeAround(Vec3 centre, double radius, Attack attack) {
        boolean hit = false;
        for (LivingEntity victim : near(centre, radius)) {
            hit |= strike(victim, attack);
        }
        return hit;
    }

    /** Everyone it may hurt whose hitbox is within this distance along the ground, and 3 blocks up or down. */
    private List<LivingEntity> near(Vec3 centre, double radius) {
        AABB box = AABB.ofSize(centre, radius * 2, 6, radius * 2);
        return level().getEntitiesOfClass(LivingEntity.class, box, victim -> canStrike(victim)
                && Math.sqrt(Mth.square(victim.getX() - centre.x) + Mth.square(victim.getZ() - centre.z))
                        <= radius + victim.getBbWidth() / 2);
    }

    private boolean canStrike(LivingEntity victim) {
        if (victim == this || !victim.isAlive()) {
            return false;
        }
        // Wild beasts leave each other alone; a helper only touches what threatens players.
        return isHelper() ? Targets.isHostile(victim) : !(victim instanceof BeastEntity other) || other.isHelper();
    }

    // Open

    /**
     * Whether its trick has been solved: it can't act and takes double damage. Works on both sides.
     */
    public final boolean isOpen() {
        return entityData.get(DATA_ANIMATION) % ANIMATION_CODES == CODE_OPEN;
    }

    /**
     * Opens it for this many ticks and ends its attack. Does nothing while it is open or for 60 ticks afterwards, so a trick
     * can't be repeated without end.
     *
     * @return whether it opened
     */
    public boolean open(int ticks) {
        if (isOpen() || openImmunity > 0 || !isAlive() || !(level() instanceof ServerLevel)) {
            return false;
        }
        stopAttack();
        getNavigation().stop();
        openTicks = ticks;
        play(CODE_OPEN);
        playSound(ModSounds.BEAST_OPEN, 1, 1);
        return true;
    }

    /** Ends the open state early. */
    protected final void close() {
        if (isOpen()) {
            openTicks = 0;
            openImmunity = OPEN_IMMUNITY;
            play(CODE_NONE);
        }
    }

    private void tickOpen(ServerLevel level) {
        if (!isOpen()) {
            openImmunity--;
        } else if (--openTicks <= 0) {
            close();
        } else if (openTicks % 5 == 0) {
            level.sendParticles(ParticleTypes.CRIT, getX(), getY(1.15), getZ(), 3, 0.25, 0.1, 0.25, 0.05);
        }
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || isOpen();
    }

    /**
     * How much of a hit gets through, before armour: double while open. A beast with a shell overrides this and calls super.
     */
    protected float damageTaken(DamageSource source, float amount) {
        return isOpen() ? amount * 2 : amount;
    }

    @Override
    protected final void actuallyHurt(ServerLevel level, DamageSource source, float amount) {
        super.actuallyHurt(level, source, damageTaken(source, amount));
    }

    /** At a quarter of its health it limps, fights differently, and can be caught in a chained book. */
    public final boolean isWeak() {
        return isAlive() && getHealth() <= getMaxHealth() / 4;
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
            if (entityData.get(DATA_ANIMATION) % ANIMATION_CODES == CODE_NONE) {
                actionAnimation.stop();
            } else {
                actionAnimation.start(tickCount);
            }
        }
    }

    /** The attack to draw, or null. Unlike {@link #currentAttack} this works on the client. */
    public final @Nullable Attack shownAttack() {
        int index = entityData.get(DATA_ANIMATION) % ANIMATION_CODES - CODE_ATTACK;
        return index < 0 ? null : beastType().attacks().get(index);
    }

    // Every tick

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel level && isAlive()) {
            tickOpen(level);
            if (isWeak() && tickCount % 10 == 0) {
                level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.PAPER),
                        getX(), getY(0.6), getZ(), 2, 0.2, 0.2, 0.2, 0.02);
            }
            if (isHelper()) {
                tickHelper(level);
            }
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
        if (target instanceof Player player && getTarget() == null && !isHelper()) {
            growForCrowd(player);
        }
        super.setTarget(target);
    }

    /** Adds 40 % health for each extra player nearby. Happens once, at the start of its first fight. */
    private void growForCrowd(Player first) {
        AttributeInstance maxHealth = getAttribute(Attributes.MAX_HEALTH);
        int others = level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(24),
                player -> player != first && !player.isSpectator() && !player.isCreative()).size();
        if (others > 0 && !maxHealth.hasModifier(MANY_PLAYERS)) {
            float before = getMaxHealth();
            maxHealth.addPermanentModifier(new AttributeModifier(MANY_PLAYERS, 0.4 * others,
                    AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            heal(getMaxHealth() - before);
        }
    }

    /** Whether it can get at the target at all. Beasts that shoot or fly should say so here. Asked once a second. */
    protected boolean canReach(LivingEntity target) {
        if (distanceTo(target) < 3 && hasLineOfSight(target)) {
            return true;
        }
        Path path = getNavigation().createPath(target, 1);
        return path != null && path.canReach();
    }

    /** Moves and attacks while it has a target, and backs off to heal when it can't get at it. */
    private final class FightGoal extends Goal {
        private int secondsOutOfReach;

        private FightGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return getTarget() != null && getTarget().isAlive();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            secondsOutOfReach = 0;
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (attack != null || target == null) {
                return;
            }
            getLookControl().setLookAt(target, 30, 30);
            if (tickCount % 20 == 0) {
                secondsOutOfReach = canReach(target) ? 0 : secondsOutOfReach + 1;
            }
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

        private void retreatFrom(LivingEntity target) {
            if (tickCount % 20 == 0) {
                heal(getMaxHealth() * 0.05F);
            }
            if (getNavigation().isDone()) {
                Vec3 away = DefaultRandomPos.getPosAway(BeastEntity.this, 16, 7, target.position());
                if (away != null) {
                    getNavigation().moveTo(away.x, away.y, away.z, 1);
                }
            }
        }
    }

    // Leaving

    @Override
    public void checkDespawn() {
        if (isHelper()) {
            return;
        }
        if (level().getDifficulty() == Difficulty.PEACEFUL) {
            if (escapedFrom == null) {
                discard();
            } else {
                setTarget(null);
            }
            return;
        }
        if (isPersistenceRequired() || requiresCustomPersistence() || getTarget() != null) {
            return;
        }
        lonelyTicks = level().getNearestPlayer(this, LONELY_RANGE) == null ? lonelyTicks + 1 : 0;
        if (lonelyTicks > LEAVE_AFTER || level() instanceof ServerLevel level && SpawnRule.isBetween(level, 6000, 6100)) {
            discard();
        }
    }

    // Being caught

    /** Whether it carries the power. Packmates that are only there for the fight return false. */
    public boolean holdsPower() {
        return true;
    }

    /** What goes into an item or book when it is caught. */
    public final BoundBeast asBound() {
        return new BoundBeast(beastType().id(), beastLevel(), elder);
    }

    /**
     * Makes this the beast that broke out of a dead player's gear: it stays near this spot and never leaves by itself.
     */
    public final void escapeFrom(ServerPlayer player, BoundBeast beast) {
        release(beast);
        escapedFrom = player.getUUID();
        setHomeTo(blockPosition(), 16);
    }

    /** Makes this the wild beast that was in an item or book until now. It doesn't leave by itself. */
    public final void release(BoundBeast beast) {
        elder = beast.elder();
        setBeastLevel(beast.level());
        appearedAt = blockPosition();
        setPersistenceRequired();
    }

    /** Called for every hit by a player, just before it lands. */
    public final void rememberHit(Weapon weapon) {
        lastWeapon = weapon;
        lastWeaponTime = level().getGameTime();
    }

    /**
     * The weapon that set it alight. A hot weapon burns what it hits, so the beast often dies from the fire and not from
     * the blade; then this weapon gets it. Null if the last hit was too long ago.
     */
    final @Nullable Weapon recentHotWeapon() {
        return level().getGameTime() - lastWeaponTime < BURN_CREDIT ? lastWeapon : null;
    }

    @Override
    public void die(DamageSource source) {
        if (isHelper()) {
            stopHelping(true);
            return;
        }
        if (level() instanceof ServerLevel level && !dead && !isRemoved() && Capture.onDeath(level, this, source)) {
            // A player has decided what becomes of it, so it is no longer owed to anyone.
            escapedFrom = null;
        }
        super.die(source);
    }

    @Override
    public void remove(RemovalReason reason) {
        // Lost to lava, the void or a command: the beast goes back to the player it broke out of.
        if (escapedFrom != null && reason.shouldDestroy() && level() instanceof ServerLevel level && !isRemoved()) {
            LostBeasts.giveBack(level.getServer(), escapedFrom, asBound());
            escapedFrom = null;
        }
        super.remove(reason);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        // In Peaceful nobody can fight it, so it gives itself back at a touch.
        if (level().getDifficulty() == Difficulty.PEACEFUL && player.getUUID().equals(escapedFrom)) {
            if (level() instanceof ServerLevel) {
                discard();
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    // Helping from a book

    /** Whether it was called from a book to help its owner. Server only. */
    public final boolean isHelper() {
        return owner != null;
    }

    /** The player it helps, or null. Server only. */
    public final @Nullable ServerPlayer owner() {
        return owner;
    }

    /**
     * Turns it into a helper for a while. It then follows its owner, fights the owner's target, and hurts nobody else.
     * Called before it is added to the world, instead of {@link #finalizeSpawn}.
     */
    public final void startHelping(ServerPlayer player, int beastLevel, int ticks) {
        owner = player;
        helperTicks = ticks;
        setBeastLevel(beastLevel);
    }

    /** What it does for its owner besides fighting the owner's target. Every tick, helpers only. */
    protected void tickHelping(ServerLevel level, ServerPlayer owner) {
    }

    private void tickHelper(ServerLevel level) {
        if (--helperTicks <= 0 || !owner.isAlive() || owner.isRemoved() || owner.level() != level) {
            stopHelping(false);
            return;
        }
        setTarget(helperTarget());
        double distance = distanceTo(owner);
        if (distance > HELPER_LEASH) {
            teleportTo(owner.getX(), owner.getY(), owner.getZ());
        } else if (getTarget() == null && distance > 5 && tickCount % 10 == 0) {
            getNavigation().moveTo(owner, 1);
        }
        tickHelping(level, owner);
    }

    /** The mob its owner hit last, or that hit its owner last, whichever is newer. */
    private @Nullable LivingEntity helperTarget() {
        LivingEntity hitByOwner = owner.getLastHurtMob();
        LivingEntity hitOwner = owner.getLastHurtByMob();
        boolean attackerIsNewer = owner.getLastHurtByMobTimestamp() > owner.getLastHurtMobTimestamp();
        LivingEntity first = attackerIsNewer ? hitOwner : hitByOwner;
        LivingEntity second = attackerIsNewer ? hitByOwner : hitOwner;
        return isHelperTarget(first) ? first : isHelperTarget(second) ? second : null;
    }

    private boolean isHelperTarget(@Nullable LivingEntity target) {
        return target != null && target.isAlive() && canStrike(target) && target.distanceTo(owner) < HELPER_RANGE;
    }

    /** Sends it back into the book. @param beaten whether it lost all its health, so it has to rest twice as long */
    public final void stopHelping(boolean beaten) {
        ServerPlayer player = owner;
        if (player != null && !isRemoved()) {
            ((ServerLevel) level()).sendParticles(ParticleTypes.POOF, getX(), getY(0.5), getZ(), 10, 0.3, 0.3, 0.3, 0.02);
            BeastBook.startRest(player, beastLevel(), beaten);
            discard();
        }
    }

    @Override
    public boolean shouldBeSaved() {
        // The book still holds a helper, so saving it would make two of it.
        return !isHelper() && super.shouldBeSaved();
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return !isHelper() && super.canUsePortal(ignorePassenger);
    }

    // Saving

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("BeastLevel", beastLevel());
        output.store("AppearedAt", BlockPos.CODEC, appearedAt);
        output.storeNullable("EscapedFrom", UUIDUtil.CODEC, escapedFrom);
        output.putBoolean("Elder", elder);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        // Health and size were saved with the attributes, so only the number itself is missing.
        input.getInt("BeastLevel").ifPresent(saved -> {
            entityData.set(DATA_LEVEL, saved);
            xpReward = 5 * saved;
        });
        appearedAt = input.read("AppearedAt", BlockPos.CODEC).orElse(blockPosition());
        escapedFrom = input.read("EscapedFrom", UUIDUtil.CODEC).orElse(null);
        elder = input.getBooleanOr("Elder", false);
    }
}
