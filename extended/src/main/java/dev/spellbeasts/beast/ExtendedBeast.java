package dev.spellbeasts.beast;

import com.mojang.serialization.Codec;
import dev.spellbeasts.shapeshifter.Shapeshifter;
import dev.spellbeasts.util.Daytime;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * What Extended adds to every beast: it roams, eats, sleeps and remembers whom it has killed.
 */
public final class ExtendedBeast extends BeastExtra {
    /** Not known until its first tick. */
    private @Nullable Boolean cameByNight;
    private final CalmGoal calmGoal;

    /** The name it got when it killed a player, and the player it comes back for. */
    private @Nullable String givenName;
    private @Nullable UUID foeOf;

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

    /** Gives it a name that is seen over its head. */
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

    /** With the lead go the name and what a player has to settle. */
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

    // The end

    @Override
    protected boolean onDying() {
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
        super.onDeath(level, source);
    }

    // Here only for a while

    /**
     * Makes this one of the shapes of a shapeshifter. It exists only for that fight, and leaves nothing. Called before it gets its
     * level.
     */
    public void standFor(Shapeshifter shapeshifter) {
        shapeOf = shapeshifter;
    }

    /** A shape isn't a beast of its own, so beating it gives nothing. */
    @Override
    protected boolean isBorrowed() {
        return shapeOf != null;
    }

    /** A shape fights like the boss it stands for. */
    @Override
    protected boolean isBoss() {
        return shapeOf != null;
    }

    @Override
    protected float maxHealthAt(int beastLevel, float usual) {
        return shapeOf != null ? usual * shapeOf.shapeHealth() : usual;
    }

    /** Whoever hits a shape is in the fight with the shapeshifter. */
    @Override
    protected float damageBy(DamageSource source, float damage) {
        if (shapeOf != null && source.getEntity() instanceof ServerPlayer player) {
            shapeOf.bar().hitBy(player);
        }
        return super.damageBy(source, damage);
    }

    @Override
    protected float damageOf(float usual) {
        return shapeOf != null ? usual * shapeOf.shapeDamage() : usual;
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
    }

    @Override
    protected void read(ValueInput input) {
        cameByNight = input.read("CameByNight", Codec.BOOL).orElse(null);
        givenName = input.read("GivenName", Codec.STRING).orElse(null);
        foeOf = input.read("FoeOf", UUIDUtil.CODEC).orElse(null);
    }
}
