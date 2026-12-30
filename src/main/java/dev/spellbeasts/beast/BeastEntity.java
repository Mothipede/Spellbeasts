package dev.spellbeasts.beast;

import com.mojang.serialization.Codec;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.item.BeastBook;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.power.PowerDamage;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.power.Weapon;
import dev.spellbeasts.util.Abyss;
import dev.spellbeasts.util.ByLevel;
import dev.spellbeasts.util.Later;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.BinaryAnimator;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What all beasts share on top of the fight: living in the wild, being caught, and helping from a book.
 *
 * <p>See {@link Fighter} for what a beast's own class usually overrides.
 */
public abstract class BeastEntity extends Fighter {
    // The table for beasts that help from a book, docs/POWERS.md.
    private static final ByLevel HELPER_HEALTH = new ByLevel(20, 25, 30, 36, 43, 52, 64);
    private static final ByLevel HELPER_DAMAGE = new ByLevel(3, 3.5F, 4.5F, 5.5F, 6.5F, 8, 10);

    /** Of all the health it lost, the part that players have to take with blows of their own for a win. */
    private static final float FAIR_SHARE = 0.75F;
    private static final int LEAVE_AFTER = 60 * 20;
    private static final double LONELY_RANGE = 128;
    private static final double HELPER_RANGE = 16;
    private static final double HELPER_LEASH = 24;
    private static final int CALM_DOWN_TICKS = 12;
    private static final int ON_SIGHT = 24;

    private static final EntityDataAccessor<Integer> DATA_CALM =
            SynchedEntityData.defineId(BeastEntity.class, EntityDataSerializers.INT);

    private static final EntityDataAccessor<Boolean> DATA_RARE =
            SynchedEntityData.defineId(BeastEntity.class, EntityDataSerializers.BOOLEAN);
    /** What a rare one has more of than others of its level. */
    private static final float RARE_HEALTH = 1.5F;
    private static final float RARE_DAMAGE = 1.15F;

    /** Client: how far it has settled down to eat or to sleep. */
    public final BinaryAnimator eating = new BinaryAnimator(CALM_DOWN_TICKS);
    public final BinaryAnimator sleeping = new BinaryAnimator(CALM_DOWN_TICKS);

    private @Nullable BlockPos appearedAt;
    private int lonelyTicks;
    /** Not known until its first tick. */
    private @Nullable Boolean cameByNight;
    private final CalmGoal calmGoal = new CalmGoal(this);
    /** The name it got when it killed a player, and the player it comes back for. */
    private @Nullable String givenName;
    private @Nullable UUID foeOf;
    /** The player whose gear it broke out of, and whether it was an Elder there. */
    private @Nullable UUID escapedFrom;
    private boolean elder;
    /** What else was in the item that broke. The next one breaks out when this one has been killed or caught. */
    private List<BoundBeast> waiting = List.of();

    private @Nullable ServerPlayer owner;
    private int helperTicks;

    /** The middle of the Binders' cage it sits in, or null. */
    private @Nullable BlockPos cage;
    /** Whether that cage stays shut until somebody comes with its key. */
    private boolean isLockedIn;
    /** Its pack lies in its den, and comes out when the fight begins. */
    private boolean hasPackInDen;
    /** The health that players took with blows of their own, and all that it lost otherwise. */
    private float foughtDamage;
    private float otherDamage;
    /** Whether the last blow was a player's own, and whose the last one of those was. */
    private boolean wasFought;
    private @Nullable UUID foughtBy;
    /** The mark of the item that the Keymaster has pulled it out of, or 0. */
    private long pulledFrom;

    /** Whether it has taken over from a rare one, so that beating it is worth as much. */
    private boolean heirOfRare;

    /** Where its loot goes if it would be lost where the beast dies. Null otherwise, and as long as it lives. */
    private @Nullable Vec3 lootGoesTo;

    protected BeastEntity(EntityType<? extends BeastEntity> entityType, Level level) {
        super(entityType, level);
        // Not in registerGoals, because that runs before this class has any fields.
        goalSelector.addGoal(3, calmGoal);
    }

    public final BeastType<?> beastType() {
        return BeastTypes.of(getType());
    }

    @Override
    protected final FighterSounds sounds() {
        return beastType().sounds();
    }

    @Override
    public final List<Attack> attacks() {
        return beastType().attacks();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_CALM, Calm.NONE.ordinal());
        builder.define(DATA_RARE, false);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 1));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 12));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, BeastEntity.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true,
                (target, level) -> !isHelper() && !isDistracted() && target.distanceToSqr(this) < Mth.square(noticeRange())).setUnseenMemoryTicks(REMEMBERS));
    }

    /** In the base mod every beast attacks on sight, also those that only want to be left alone in the wild. */
    private int noticeRange() {
        int range = beastType().noticeRange();
        return SpellbeastsConfig.isExtended() ? range : Math.max(range, ON_SIGHT);
    }

    // Level

    @Override
    protected final float maxHealthAt(int beastLevel) {
        return isHelper() ? HELPER_HEALTH.at(beastLevel) : super.maxHealthAt(beastLevel) * (isRare() ? RARE_HEALTH : 1);
    }

    @Override
    protected final float sizeAt(int beastLevel) {
        return super.sizeAt(beastLevel) * beastType().scale() * (isRare() ? beastType().rareScale() : 1);
    }

    /** Whether it is one of the scarier few. Its fight may only use {@link BeastType#rareAttacks} if so. Works on both sides. */
    public final boolean isRare() {
        return entityData.get(DATA_RARE);
    }

    /** How many levels a win over it gives. */
    public final int worth() {
        return isRare() || heirOfRare ? 2 : 1;
    }

    /** The last of a pack stands for all of it: killing the rare one first must not cost the winner anything. */
    protected final void passWorthTo(BeastEntity heir) {
        heir.heirOfRare |= worth() > 1;
    }

    /** Makes it rare, or not, with full health and the size that goes with it. For when it comes into the world. */
    public final void setRare(boolean rare) {
        entityData.set(DATA_RARE, rare);
        // Its health and its size depend on it.
        setBeastLevel(beastLevel());
    }

    /**
     * The level a wild beast has here: higher far from spawn and where the local difficulty is high. The Nether counts as
     * far as the places in the Overworld that its portals lead to. The End and the Bookwild are only for strong ones.
     */
    public static int wildLevel(ServerLevelAccessor level, BlockPos pos) {
        SpellbeastsConfig config = SpellbeastsConfig.get();
        ResourceKey<Level> dimension = level.getLevel().dimension();
        if (dimension == Level.END || dimension == BookwildModule.DIMENSION) {
            return Math.min(3 + level.getRandom().nextInt(3), config.maxWildLevel);
        }
        double scale = level.dimensionType().coordinateScale();
        BlockPos inOverworld = BlockPos.containing(pos.getX() * scale, pos.getY(), pos.getZ() * scale);
        double distance = Math.sqrt(inOverworld.distSqr(level.getLevel().getRespawnData().pos()));
        double wild = 1 + Math.min(3, distance / config.blocksPerLevel)
                + 1.5 * level.getCurrentDifficultyAt(pos).getSpecialMultiplier() + level.getRandom().nextDouble() - 0.5;
        return Math.clamp((int) Math.round(wild), 1, config.maxWildLevel);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                                  EntitySpawnReason reason, @Nullable SpawnGroupData group) {
        if (hasNoLevel()) {
            setBeastLevel(wildLevel(level, blockPosition()));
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
        if (appearedAt == null) {
            // It came without finalizeSpawn, for example from /summon with data. Then the first question counts.
            appearedAt = blockPosition();
        }
        return appearedAt;
    }

    /**
     * Called once when it appears in the wild, by itself, from an egg or by a command. A pack brings its other members
     * here. Spawn those with {@link EntitySpawnReason#REINFORCEMENT}, or each would bring its own pack, and give them the
     * same level with {@link #setBeastLevel}.
     */
    protected void onAppear(ServerLevel level) {
    }

    /** What it sounds like when it isn't fighting. Null if it makes no sound. */
    final @Nullable SoundEvent voice() {
        return getAmbientSound();
    }

    /** A player pulled it in with a fishing rod, with or without a beast in it. Wild beasts only. */
    public void onReeled(ServerPlayer player) {
        calmGoal.disturb();
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable("spellbeasts.beast_with_level", super.getTypeName(),
                Component.translatable("enchantment.level." + beastLevel()));
    }

    // Fighting

    @Override
    protected float damageOf(Attack attack) {
        return isHelper() ? HELPER_DAMAGE.at(beastLevel()) : super.damageOf(attack) * (isRare() ? RARE_DAMAGE : 1);
    }

    @Override
    protected final DamageSource strikeSource() {
        return isHelper() ? PowerDamage.source(owner, this) : super.strikeSource();
    }

    @Override
    protected final boolean canStrike(LivingEntity victim) {
        // Wild beasts leave each other alone; a helper only touches what threatens players.
        return isHelper() ? Targets.isHostile(victim) : !(victim instanceof BeastEntity other) || other.isHelper();
    }

    /** So that the owner's sweeping blows spare a helper, like a pet. */
    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return isHelper() && other == owner || super.considersEntityAsAlly(other);
    }

    /** At a quarter of its health it limps, fights differently, and can be caught in a chained book. */
    public final boolean isWeak() {
        return isAlive() && getHealth() <= getMaxHealth() / 4;
    }

    @Override
    public void onSplash(PotionContents potion) {
        calmGoal.disturb();
    }

    // An old foe

    /** Gives it a name that is seen over its head and goes into an item with it. */
    private void giveName(String name) {
        givenName = name;
        setCustomName(Component.literal(name));
        setCustomNameVisible(true);
    }

    /** From now on this player has something to settle with it. See {@link OldFoes}. */
    final void nameFoe(String name, UUID player) {
        giveName(name);
        foeOf = player;
    }

    final @Nullable UUID foeOf() {
        return foeOf;
    }

    /** Another one takes over the power of this one, and with it the name and what a player has to settle. */
    protected final void passNameTo(BeastEntity heir) {
        passWorthTo(heir);
        givenName().ifPresent(heir::giveName);
        heir.foeOf = foeOf;
        foeOf = null;
    }

    /** The name it got when it killed a player. On the server only; clients see it as its custom name. */
    public final Optional<String> givenName() {
        return Optional.ofNullable(givenName);
    }

    // Eating and sleeping

    /** Its bait lies here. It comes if it is hungry and at peace. */
    final void smell(ItemEntity food) {
        calmGoal.smell(food);
    }

    /** The bait it is after, or null. */
    protected final @Nullable ItemEntity bait() {
        return calmGoal.bait();
    }

    /** Whether it has only its bait or its sleep in mind, and nobody has disturbed it yet. */
    protected final boolean isDistracted() {
        return getTarget() == null && (calm() != Calm.NONE || bait() != null);
    }

    /** Whether it sleeps right now. Works on both sides. */
    public final boolean isAsleep() {
        return calm() == Calm.ASLEEP;
    }

    final Calm calm() {
        return Calm.values()[entityData.get(DATA_CALM)];
    }

    final void setCalm(Calm calm) {
        entityData.set(DATA_CALM, calm.ordinal());
    }

    /** In the morning, if it came by night. One that has a home goes back there first. */
    protected boolean isTimeToSleep() {
        return SpellbeastsConfig.isExtended() && beastType().sleeps() && Boolean.TRUE.equals(cameByNight) && onGround() && isWithinHome() && level() instanceof ServerLevel level
                && SpawnRule.hasDays(level) && SpawnRule.isBetween(level, 23000, 6100);
    }

    /** The first blow by a player, while it eats or sleeps, does double damage. */
    @Override
    protected float damageTaken(DamageSource source, float amount) {
        boolean surprised = calm() != Calm.NONE && !isOpen() && source.getEntity() instanceof Player;
        // But never more than a quarter of its health on top, or a good sword would win a small beast without a fight.
        return super.damageTaken(source, surprised ? amount + Math.min(amount, getMaxHealth() / 4) : amount);
    }

    @Override
    protected void actuallyHurt(ServerLevel level, DamageSource source, float amount) {
        if (getHealth() >= getMaxHealth()) {
            // It has healed, so what was done to it before no longer matters.
            foughtDamage = 0;
            otherDamage = 0;
        }
        float before = getHealth();
        super.actuallyHurt(level, source, amount);
        count(source, before - getHealth());
        // Here and not after the whole hit, because what a power adds in the end is no first blow any more.
        calmGoal.disturb();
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
        } else {
            otherDamage += lost;
        }
    }

    /** The player who beat it, once it is dead. Null if too much of its health was lost to anything but the blows of players. */
    public final @Nullable ServerPlayer winner() {
        return foughtBy != null && foughtDamage >= FAIR_SHARE * (foughtDamage + otherDamage)
                && level().getPlayerByUUID(foughtBy) instanceof ServerPlayer player ? player : null;
    }

    /** What died without a fight leaves nothing, or lava in a lair would be a farm. */
    @Override
    protected boolean shouldDropLoot(ServerLevel level) {
        return super.shouldDropLoot(level) && winner() != null;
    }

    @Override
    public boolean shouldDropExperience() {
        return super.shouldDropExperience() && winner() != null;
    }

    /** It keeps quiet in its sleep. */
    @Override
    public void playAmbientSound() {
        if (!isAsleep()) {
            super.playAmbientSound();
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) {
            eating.tick(calm() == Calm.EATING);
            sleeping.tick(isAsleep());
        }
        if (level() instanceof ServerLevel level && isAlive()) {
            if (cameByNight == null) {
                cameByNight = SpawnRule.hasDays(level) && SpawnRule.isNight(level);
            }
            if (isWeak() && tickCount % 10 == 0) {
                level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.PAPER),
                        getX(), getY(0.6), getZ(), 2, 0.2, 0.2, 0.2, 0.02);
            }
            if (isHelper()) {
                tickHelper(level);
            }
            if (cage != null && tickCount % 10 == 0) {
                // Without AI it never notices the floor by itself, and one with wings would beat them all the time.
                setOnGround(true);
                // In Peaceful it would vanish the moment it is out, so the cage holds until that is over.
                if (!isLockedIn && level.getDifficulty() != Difficulty.PEACEFUL && Cage.breakOpen(level, cage)) {
                    comeOut(level);
                }
            }
            if (hasPackInDen && getTarget() != null) {
                hasPackInDen = false;
                onAppear(level);
            }
        }
    }

    // Leaving

    @Override
    public void checkDespawn() {
        // A caged one waits for whoever opens the cage, in Peaceful too, like the Binders around it.
        if (isBorrowed() || cage != null) {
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
        boolean lonely = level().getNearestPlayer(this, LONELY_RANGE) == null;
        if (!lonely) {
            // As the game does it for its own mobs. Without this it would stroll only for the first five seconds.
            noActionTime = 0;
        }
        if (isPersistenceRequired() || requiresCustomPersistence() || getTarget() != null) {
            return;
        }
        lonelyTicks = lonely ? lonelyTicks + 1 : 0;
        if (lonelyTicks > LEAVE_AFTER || level() instanceof ServerLevel level && isTimeToLeave(level)) {
            discard();
        }
    }

    /** At noon. Where the sun never rises, after 10 minutes. */
    private boolean isTimeToLeave(ServerLevel level) {
        return SpawnRule.hasDays(level) ? SpawnRule.isBetween(level, 6000, 6100) : tickCount > 10 * 60 * 20;
    }

    /**
     * Makes this the owner of a den, who doesn't stray far from it. Its pack comes with its first target, not at
     * once: this is called while the world is being made. Without a pack some beasts have no trick to beat them by.
     *
     * @param within how far it goes, in blocks
     */
    public final void liveInDen(BlockPos den, int within) {
        setHomeTo(den, within);
        hasPackInDen = true;
        // It sleeps every morning, whenever somebody first comes near its den.
        cameByNight = true;
    }

    // Prisoner of the Binders

    /**
     * Shuts it in a {@link Cage}: it waits there, and nothing can hurt it, until somebody opens the cage. Called while the
     * world is being made, so nothing in here may ask the world for a block: the game would wait for that for ever.
     *
     * @param middle the middle of the room, at the height of its feet
     */
    public final void shutIn(BlockPos middle) {
        cage = middle;
        setNoAi(true);
        setPermanentlyInvulnerable(true);
        setPersistenceRequired();
    }

    /** As {@link #shutIn}, but neither the door nor a hole lets it out, only {@link #unlock}. */
    public final void lockIn(BlockPos middle) {
        shutIn(middle);
        isLockedIn = true;
    }

    /** Opens the lock and the door. */
    public final void unlock(ServerLevel level) {
        isLockedIn = false;
        Cage.openDoor(level, cage);
    }

    /** The beast whose locked cage this block belongs to, or null. */
    public static @Nullable BeastEntity lockedBehind(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(BeastEntity.class, new AABB(pos).inflate(4), beast -> beast.isLockedIn && Cage.holds(beast.cage, pos))
                .stream().findFirst().orElse(null);
    }

    /** It is free, and goes for the nearest Binder first. */
    private void comeOut(ServerLevel level) {
        cage = null;
        setNoAi(false);
        setPermanentlyInvulnerable(false);
        // As if he had hurt it: that goal comes before the one for the nearest player, who is the one at the door.
        level.getEntitiesOfClass(Fighter.class, getBoundingBox().inflate(24), other -> !(other instanceof BeastEntity)).stream()
                .min(Comparator.comparingDouble(this::distanceToSqr)).ifPresent(this::setLastHurtByMob);
    }

    /**
     * Makes this a beast that the Keymaster has pulled out of an item. It exists only for that fight, and only the marked
     * item hurts it fully. He looks after what becomes of the beast in the end.
     *
     * @param mark see {@link BeastItems#mark}
     */
    public final void pullOut(BoundBeast beast, long mark) {
        setBeastLevel(beast.elder() ? BoundBeast.MAX_LEVEL : beast.level());
        pulledFrom = mark;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (pulledFrom != 0) {
            Weapon weapon = Weapon.of(source);
            if (weapon == null || !BeastItems.hasMark(weapon.stack(), pulledFrom)) {
                return super.hurtServer(level, source, damage / 4);
            }
        }
        return super.hurtServer(level, source, damage);
    }

    /**
     * Whether it is only here for a while and has its real place in an item. It is never saved, and whatever catches beasts
     * must leave it alone, or there would be two of it.
     */
    public final boolean isBorrowed() {
        return isHelper() || pulledFrom != 0;
    }

    // Being caught

    /** Whether it carries the power. Packmates that are only there for the fight return false. */
    public boolean holdsPower() {
        return true;
    }

    /**
     * Called once when it dies or is caught while it holds the power. A pack reacts here.
     *
     * @param taken whether an item or book has the power now; false if it dies with this beast
     * @return whether another beast took the power over, so that this one leaves no essence
     */
    protected boolean onPowerLeaves(ServerLevel level, boolean taken) {
        return false;
    }

    /** What goes into an item or book when it is caught. */
    public final BoundBeast asBound() {
        return new BoundBeast(beastType().id(), beastLevel(), elder, givenName());
    }

    /** Moves it into a book and takes it out of the world. Null if it is too strong, borrowed, an Elder, or holds no power. */
    final @Nullable ItemStack catchInBook() {
        if (isBorrowed() || elder || !isWeak() || !holdsPower()) {
            return null;
        }
        ItemStack book = BeastBook.of(asBound());
        if (level() instanceof ServerLevel level) {
            settle(level);
            OldFoes.settle(this);
            onPowerLeaves(level, true);
        }
        discard();
        return book;
    }

    /**
     * Makes this the beast that broke out of a player's gear: it stays near this spot and never leaves by itself.
     *
     * @param next those that come out after it, one by one
     */
    public final void escapeFrom(UUID player, BoundBeast beast, List<BoundBeast> next) {
        release(beast);
        escapedFrom = player;
        waiting = next;
        setHomeTo(blockPosition(), 16);
    }

    /** A player has decided what becomes of it, so it is no longer owed to anyone, and the next one may come out. */
    private void settle(ServerLevel level) {
        if (escapedFrom != null) {
            Breakout.letOut(level, position(), escapedFrom, waiting, Breakout.ITEM_BROKE);
        }
        escapedFrom = null;
        waiting = List.of();
    }

    /** Makes this the wild beast that was in an item or book until now. It doesn't leave by itself. */
    public final void release(BoundBeast beast) {
        elder = beast.elder();
        setBeastLevel(beast.level());
        beast.name().ifPresent(this::giveName);
        appearedAt = blockPosition();
        setPersistenceRequired();
    }

    /** Whether it broke out of this player's gear and hasn't been caught since. */
    final boolean isOwedTo(ServerPlayer player) {
        return player.getUUID().equals(escapedFrom);
    }

    @Override
    protected final @Nullable BoundBeast powerToTake() {
        return holdsPower() ? asBound() : null;
    }

    /** Whether it broke out of a player's gear and goes back to them unless a player kills or catches it. */
    final boolean isOwed() {
        return escapedFrom != null;
    }

    @Override
    public void die(DamageSource source) {
        if (isHelper()) {
            stopHelping(true);
            return;
        }
        if (pulledFrom != 0) {
            vanish((ServerLevel) level());
            return;
        }
        if (level() instanceof ServerLevel level && !dead && !isRemoved()) {
            OldFoes.settle(this);
            // Whoever has gone through a portal since stands at a place that means nothing here.
            if (getKillCredit() instanceof ServerPlayer killer && killer.level() == level && Abyss.isBelow(level, position())) {
                lootGoesTo = killer.position();
            }
            if (Capture.onDeath(level, this, source)) {
                settle(level);
            }
        }
        super.die(source);
    }

    /** Everything it leaves comes through here. Over lava or the void it appears at the feet of its killer instead. */
    @Override
    public @Nullable ItemEntity spawnAtLocation(ServerLevel level, ItemStack stack, Vec3 offset) {
        if (lootGoesTo == null) {
            return super.spawnAtLocation(level, stack, offset);
        }
        ItemEntity item = super.spawnAtLocation(level, stack, lootGoesTo.subtract(position()));
        if (item != null) {
            // The killer may be standing on a narrow ledge, from where it would slide off.
            item.setNoPickUpDelay();
        }
        return item;
    }

    @Override
    public void remove(RemovalReason reason) {
        // Lost to lava, the void or a command: it goes back to the player it broke out of, with those that were still to come.
        if (escapedFrom != null && reason.shouldDestroy() && level() instanceof ServerLevel level && !isRemoved()) {
            LostBeasts.giveBack(level.getServer(), escapedFrom, asBound());
            for (BoundBeast next : waiting) {
                LostBeasts.giveBack(level.getServer(), escapedFrom, next);
            }
            escapedFrom = null;
            waiting = List.of();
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
        setSecondSkin(getRandom().nextBoolean());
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
            BeastBook.startRest(player, beastLevel(), beaten);
            vanish((ServerLevel) level());
        }
    }

    private void vanish(ServerLevel level) {
        level.sendParticles(ParticleTypes.POOF, getX(), getY(0.5), getZ(), 10, 0.3, 0.3, 0.3, 0.02);
        discard();
    }

    @Override
    public boolean shouldBeSaved() {
        return !isBorrowed() && super.shouldBeSaved();
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return !isBorrowed() && super.canUsePortal(ignorePassenger);
    }

    // Saving

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.store("AppearedAt", BlockPos.CODEC, appearedAt());
        output.storeNullable("CameByNight", Codec.BOOL, cameByNight);
        output.storeNullable("GivenName", Codec.STRING, givenName);
        output.storeNullable("FoeOf", UUIDUtil.CODEC, foeOf);
        output.storeNullable("EscapedFrom", UUIDUtil.CODEC, escapedFrom);
        output.putBoolean("Rare", isRare());
        output.putBoolean("HeirOfRare", heirOfRare);
        output.putBoolean("Elder", elder);
        output.store("Waiting", BoundBeast.CODEC.listOf(), waiting);
        output.storeNullable("Cage", BlockPos.CODEC, cage);
        output.putBoolean("LockedIn", isLockedIn);
        output.putBoolean("PackInDen", hasPackInDen);
        output.putFloat("FoughtDamage", foughtDamage);
        output.putFloat("OtherDamage", otherDamage);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        appearedAt = input.read("AppearedAt", BlockPos.CODEC).orElse(null);
        cameByNight = input.read("CameByNight", Codec.BOOL).orElse(null);
        givenName = input.read("GivenName", Codec.STRING).orElse(null);
        foeOf = input.read("FoeOf", UUIDUtil.CODEC).orElse(null);
        escapedFrom = input.read("EscapedFrom", UUIDUtil.CODEC).orElse(null);
        // Its health and its size were saved with the attributes.
        entityData.set(DATA_RARE, input.getBooleanOr("Rare", false));
        heirOfRare = input.getBooleanOr("HeirOfRare", false);
        elder = input.getBooleanOr("Elder", false);
        waiting = input.read("Waiting", BoundBeast.CODEC.listOf()).orElse(List.of());
        cage = input.read("Cage", BlockPos.CODEC).orElse(null);
        isLockedIn = input.getBooleanOr("LockedIn", false);
        hasPackInDen = input.getBooleanOr("PackInDen", false);
        foughtDamage = input.getFloatOr("FoughtDamage", 0);
        otherDamage = input.getFloatOr("OtherDamage", 0);
    }
}
