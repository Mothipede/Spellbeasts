package dev.spellbeasts.beast;

import com.mojang.serialization.Codec;
import dev.spellbeasts.item.BeastBook;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.power.PowerDamage;
import dev.spellbeasts.power.Weapon;
import dev.spellbeasts.shapeshifter.Shapeshifter;
import dev.spellbeasts.util.ByLevel;
import dev.spellbeasts.util.Daytime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * What Extended adds to every beast: it can be caught, helps from a book, remembers whom it has killed, eats, sleeps and breaks
 * out of a player's gear.
 */
public final class ExtendedBeast extends BeastExtra {
    // The table for beasts that help from a book, docs/POWERS.md.
    private static final ByLevel HELPER_HEALTH = new ByLevel(20, 25, 30, 36, 43, 52, 64);
    private static final ByLevel HELPER_DAMAGE = new ByLevel(3, 3.5F, 4.5F, 5.5F, 6.5F, 8, 10);

    private static final double HELPER_RANGE = 16;
    private static final double HELPER_LEASH = 24;

    /** Not known until its first tick. */
    private @Nullable Boolean cameByNight;
    private final CalmGoal calmGoal;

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
    /** The mark of the item that the Keymaster has pulled it out of, or 0. */
    private long pulledFrom;
    /** The shapeshifter that has turned into it, or null. */
    private @Nullable Shapeshifter shapeOf;

    public ExtendedBeast(BeastEntity beast) {
        super(beast);
        calmGoal = new CalmGoal(beast, this);
    }

    public static ExtendedBeast of(BeastEntity beast) {
        return (ExtendedBeast) beast.extra();
    }

    private BeastTraits traits() {
        return BeastTraits.of(beast.beastType());
    }

    // Life in the wild

    @Override
    protected void addGoals(GoalSelector goals) {
        goals.addGoal(3, calmGoal);
    }

    @Override
    protected void tick(ServerLevel level) {
        if (cameByNight == null) {
            cameByNight = Daytime.hasDays(level) && SpawnRule.isNight(level);
        }
        if (owner != null) {
            tickHelper(level);
        }
    }

    /** Some only want to be left alone in the wild. */
    @Override
    protected int noticeRange() {
        return traits().noticeRange();
    }

    /** One of the sure beasts for a new player comes with a smaller pack. */
    @Override
    public int packmates(int usual) {
        return Hunts.isFirst(beast) ? 1 : usual;
    }

    @Override
    public boolean keepsToLair() {
        return beast.hasHome();
    }

    /** Some learn an attack only at a higher level. */
    @Override
    public boolean knowsEverything() {
        return false;
    }

    /** It sleeps every morning, whenever somebody first comes near its den. */
    @Override
    protected void onMovingIn() {
        cameByNight = true;
    }

    // Eating and sleeping

    /** Its bait lies here. It comes if it is hungry and at peace. */
    void smell(ItemEntity food) {
        calmGoal.smell(food);
    }

    @Override
    protected @Nullable ItemEntity bait() {
        return calmGoal.bait();
    }

    @Override
    protected void disturb() {
        calmGoal.disturb();
    }

    /** In the morning, if it came by night. One that has a home goes back there first. */
    boolean isTimeToSleep() {
        return traits().sleeps() && Boolean.TRUE.equals(cameByNight) && beast.onGround() && beast.isWithinHome()
                && beast.level() instanceof ServerLevel level && Daytime.hasDays(level) && Daytime.isBetween(level, 23000, 6100);
    }

    // An old foe

    /** Gives it a name that is seen over its head and goes into an item with it. */
    private void giveName(String name) {
        givenName = name;
        beast.setCustomName(Component.literal(name));
        beast.setCustomNameVisible(true);
    }

    /** From now on this player has something to settle with it. See {@link OldFoes}. */
    void nameFoe(String name, UUID player) {
        giveName(name);
        foeOf = player;
    }

    @Nullable UUID foeOf() {
        return foeOf;
    }

    /** With the power go the name and what a player has to settle. */
    @Override
    protected void passOnTo(BeastEntity heir) {
        givenName().ifPresent(of(heir)::giveName);
        of(heir).foeOf = foeOf;
        foeOf = null;
    }

    @Override
    public void followedBy(BeastEntity heir) {
        Tracks.passOn(beast, heir);
    }

    /** The name it got when it killed a player. On the server only; clients see it as its custom name. */
    public Optional<String> givenName() {
        return Optional.ofNullable(givenName);
    }

    // Being caught

    /** What goes into an item or book when it is caught. */
    public BoundBeast asBound() {
        return new BoundBeast(beast.beastType().id(), beast.beastLevel(), elder, givenName());
    }

    /** Moves it into a book and takes it out of the world. Null if it is too strong, borrowed, an Elder, or holds no power. */
    @Nullable ItemStack catchInBook() {
        if (isBorrowed() || elder || !beast.isWeak() || !beast.holdsPower()) {
            return null;
        }
        ItemStack book = BeastBook.of(asBound());
        if (beast.level() instanceof ServerLevel level) {
            settle(level);
            OldFoes.settle(beast);
            beast.onPowerLeaves(level, true);
        }
        beast.discard();
        return book;
    }

    /**
     * Makes this the beast that broke out of a player's gear: it stays near this spot and never leaves by itself.
     *
     * @param next those that come out after it, one by one
     */
    public void escapeFrom(UUID player, BoundBeast bound, List<BoundBeast> next) {
        release(bound);
        escapedFrom = player;
        waiting = next;
        beast.setHomeTo(beast.blockPosition(), 16);
    }

    /** A player has decided what becomes of it, so it is no longer owed to anyone, and the next one may come out. */
    private void settle(ServerLevel level) {
        if (escapedFrom != null) {
            Breakout.letOut(level, beast.position(), escapedFrom, waiting, Breakout.ITEM_BROKE);
        }
        escapedFrom = null;
        waiting = List.of();
    }

    /** Makes this the wild beast that was in an item or book until now. It doesn't leave by itself. */
    public void release(BoundBeast bound) {
        elder = bound.elder();
        beast.setBeastLevel(bound.level());
        bound.name().ifPresent(this::giveName);
        beast.appearHere();
        beast.setPersistenceRequired();
    }

    /** Whether it broke out of this player's gear and hasn't been caught since. */
    boolean isOwedTo(ServerPlayer player) {
        return player.getUUID().equals(escapedFrom);
    }

    /** Whether it broke out of a player's gear and goes back to them unless a player kills or catches it. */
    boolean isOwed() {
        return escapedFrom != null;
    }

    @Override
    protected boolean staysInPeaceful() {
        return isOwed();
    }

    /** Lost to lava, the void or a command: it goes back to the player it broke out of, with those that were still to come. */
    @Override
    protected void onLost(ServerLevel level) {
        if (escapedFrom != null) {
            LostBeasts.giveBack(level.getServer(), escapedFrom, asBound());
            for (BoundBeast next : waiting) {
                LostBeasts.giveBack(level.getServer(), escapedFrom, next);
            }
            escapedFrom = null;
            waiting = List.of();
        }
    }

    @Override
    protected boolean onTouch(Player player) {
        // In Peaceful nobody can fight it, so it gives itself back at a touch.
        if (beast.level().getDifficulty() != Difficulty.PEACEFUL || !player.getUUID().equals(escapedFrom)) {
            return false;
        }
        if (beast.level() instanceof ServerLevel) {
            beast.discard();
        }
        return true;
    }

    // The end

    @Override
    protected boolean onDying() {
        if (owner != null) {
            stopHelping(true);
            return true;
        }
        if (pulledFrom != 0) {
            vanish();
            return true;
        }
        if (shapeOf != null) {
            shapeOf.onShapeBeaten(beast);
            vanish();
            return true;
        }
        return false;
    }

    @Override
    protected void onDeath(ServerLevel level, DamageSource source) {
        OldFoes.settle(beast);
        if (Capture.onDeath(level, beast, source)) {
            settle(level);
        }
    }

    /** Somewhere a new player with a hot sword has to learn why this one gave nothing, also far from its pack. */
    @Override
    public void onOneOfMany(ServerPlayer killer) {
        if (isTold(killer)) {
            killer.sendOverlayMessage(Component.translatable("spellbeasts." + beast.beastType().id().getPath() + ".not_the_last"));
        }
    }

    /** Somebody whose weapon is hot but full has been told so. */
    @Override
    public boolean isTold(ServerPlayer killer) {
        return BeastItems.isHot(killer.getMainHandItem(), beast.level());
    }

    // Pulled out of an item

    /**
     * Makes this a beast that the Keymaster has pulled out of an item. It exists only for that fight, and only the marked
     * item hurts it fully. He looks after what becomes of the beast in the end.
     *
     * @param mark see {@link BeastItems#mark}
     */
    public void pullOut(BoundBeast bound, long mark) {
        beast.setBeastLevel(bound.elder() ? BoundBeast.MAX_LEVEL : bound.level());
        pulledFrom = mark;
    }

    /**
     * Makes this one of the shapes of a shapeshifter. It exists only for that fight, and leaves nothing. Called before it gets its
     * level.
     */
    public void standFor(Shapeshifter shapeshifter) {
        shapeOf = shapeshifter;
    }

    @Override
    protected float damageBy(DamageSource source, float damage) {
        if (pulledFrom == 0) {
            return damage;
        }
        Weapon weapon = Weapon.of(source);
        return weapon == null || !BeastItems.hasMark(weapon.stack(), pulledFrom) ? damage / 4 : damage;
    }

    /**
     * Whether it has its real place in an item. Whatever catches beasts must leave it alone, or there would be two of it.
     */
    @Override
    protected boolean isBorrowed() {
        return owner != null || pulledFrom != 0 || shapeOf != null;
    }

    // Helping from a book

    @Override
    protected @Nullable ServerPlayer owner() {
        return owner;
    }

    /**
     * Turns it into a helper for a while. It then follows its owner, fights the owner's target, and hurts nobody else.
     * Called before it is added to the world, instead of {@link BeastEntity#finalizeSpawn}.
     */
    public void startHelping(ServerPlayer player, int beastLevel, int ticks) {
        owner = player;
        helperTicks = ticks;
        beast.setSecondSkin(beast.getRandom().nextBoolean());
        beast.setBeastLevel(beastLevel);
    }

    @Override
    protected float maxHealthAt(int beastLevel, float usual) {
        return owner != null ? HELPER_HEALTH.at(beastLevel) : shapeOf != null ? usual * shapeOf.shapeHealth() : usual;
    }

    @Override
    protected float damageOf(float usual) {
        return owner != null ? HELPER_DAMAGE.at(beast.beastLevel()) : shapeOf != null ? usual * shapeOf.shapeDamage() : usual;
    }

    @Override
    protected DamageSource strikeSource(DamageSource usual) {
        return owner != null ? PowerDamage.source(owner, beast) : usual;
    }

    private void tickHelper(ServerLevel level) {
        if (--helperTicks <= 0 || !owner.isAlive() || owner.isRemoved() || owner.level() != level) {
            stopHelping(false);
            return;
        }
        beast.setTarget(helperTarget());
        double distance = beast.distanceTo(owner);
        if (distance > HELPER_LEASH) {
            beast.teleportTo(owner.getX(), owner.getY(), owner.getZ());
        } else if (beast.getTarget() == null && distance > 5 && beast.tickCount % 10 == 0) {
            beast.getNavigation().moveTo(owner, 1);
        }
        traits().power().tickHelping(beast, level, owner);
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
        return target != null && target.isAlive() && beast.canStrike(target) && target.distanceTo(owner) < HELPER_RANGE;
    }

    /** Sends it back into the book. @param beaten whether it lost all its health, so it has to rest twice as long */
    public void stopHelping(boolean beaten) {
        ServerPlayer player = owner;
        if (player != null && !beast.isRemoved()) {
            BeastBook.startRest(player, beast.beastLevel(), beaten);
            vanish();
        }
    }

    private void vanish() {
        ((ServerLevel) beast.level()).sendParticles(ParticleTypes.POOF, beast.getX(), beast.getY(0.5), beast.getZ(), 10, 0.3, 0.3, 0.3, 0.02);
        beast.discard();
    }

    // Saving

    @Override
    protected void save(ValueOutput output) {
        output.storeNullable("CameByNight", Codec.BOOL, cameByNight);
        output.storeNullable("GivenName", Codec.STRING, givenName);
        output.storeNullable("FoeOf", UUIDUtil.CODEC, foeOf);
        output.storeNullable("EscapedFrom", UUIDUtil.CODEC, escapedFrom);
        output.putBoolean("Elder", elder);
        output.store("Waiting", BoundBeast.CODEC.listOf(), waiting);
    }

    @Override
    protected void read(ValueInput input) {
        cameByNight = input.read("CameByNight", Codec.BOOL).orElse(null);
        givenName = input.read("GivenName", Codec.STRING).orElse(null);
        foeOf = input.read("FoeOf", UUIDUtil.CODEC).orElse(null);
        escapedFrom = input.read("EscapedFrom", UUIDUtil.CODEC).orElse(null);
        elder = input.getBooleanOr("Elder", false);
        waiting = input.read("Waiting", BoundBeast.CODEC.listOf()).orElse(List.of());
    }
}
