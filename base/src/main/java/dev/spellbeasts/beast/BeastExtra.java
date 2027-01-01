package dev.spellbeasts.beast;

import dev.spellbeasts.rune.Rewards;
import java.util.function.Function;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * What a mod built on this one can change about every beast. Each beast has one of these for itself, made as it comes into the
 * world, so it can also remember something. The one here is what beasts are like by themselves.
 */
public class BeastExtra {
    /** How close a player may come before it attacks, in blocks. */
    private static final int ON_SIGHT = 24;
    private static Function<BeastEntity, BeastExtra> maker = BeastExtra::new;

    protected final BeastEntity beast;

    public BeastExtra(BeastEntity beast) {
        this.beast = beast;
    }

    /** From now on every beast gets one of these. Call it while the game starts. */
    public static void makeWith(Function<BeastEntity, BeastExtra> maker) {
        BeastExtra.maker = maker;
    }

    static BeastExtra of(BeastEntity beast) {
        return maker.apply(beast);
    }

    // Life in the wild

    /** Called while the beast is made. Its fight has priority 2, going home 4 and strolling 6. */
    protected void addGoals(GoalSelector goals) {
    }

    /** Every tick on the server while it lives. */
    protected void tick(ServerLevel level) {
    }

    /** How close a player may come before it attacks unprovoked, in blocks. */
    protected int noticeRange() {
        return ON_SIGHT;
    }

    /** How many others come with one that brings {@code usual} of them. */
    public int packmates(int usual) {
        return usual;
    }

    /** Whether it guards its lair, and doesn't roam and steal. */
    public boolean keepsToLair() {
        return true;
    }

    /** Whether it uses all its attacks at every level. */
    public boolean knowsEverything() {
        return true;
    }

    /** It lives in a lair or den from now on. */
    protected void onMovingIn() {
    }

    /** The food it is after, or null. */
    protected @Nullable ItemEntity bait() {
        return null;
    }

    /** Something has startled it: a blow, a splash or a fishing rod. */
    protected void disturb() {
    }

    /** Whether it stays when the game is set to Peaceful. */
    protected boolean staysInPeaceful() {
        return false;
    }

    /** A player has used their hand on it. @return whether that did something */
    protected boolean onTouch(Player player) {
        return false;
    }

    // Fighting

    /** The player it fights for, or null if it fights for itself. */
    protected @Nullable ServerPlayer owner() {
        return null;
    }

    /** Whether it is only here for a while; see {@link BeastEntity#isBorrowed}. */
    protected boolean isBorrowed() {
        return false;
    }

    /** Whether it fights as a boss, although it isn't one of them; see {@link Fighter#isBoss}. */
    protected boolean isBoss() {
        return false;
    }

    /** @param usual what a wild one has at this level */
    protected float maxHealthAt(int beastLevel, float usual) {
        return usual;
    }

    /** @param usual what this attack does to somebody when a wild one strikes */
    protected float damageOf(float usual) {
        return usual;
    }

    protected DamageSource strikeSource(DamageSource usual) {
        return usual;
    }

    /** What a hit does to it, before armour. */
    protected float damageBy(DamageSource source, float damage) {
        return damage;
    }

    // The end

    /** It has lost all its health. @return whether it is gone in another way and doesn't die */
    protected boolean onDying() {
        return false;
    }

    /** It dies. Here a win over it goes to whoever killed it. */
    protected void onDeath(ServerLevel level, DamageSource source) {
        // The last of a pack: what it carries goes to nobody else.
        if (beast.holdsPower() && !beast.onPowerLeaves(level, false)
                && beast.winner() instanceof ServerPlayer winner) {
            Rewards.beaten(winner, beast);
        }
    }

    /** It is taken out of the world for good, dead or not. */
    protected void onLost(ServerLevel level) {
    }

    /** It has turned out not to be the real one: that is this one of its pack. */
    protected void passOnTo(BeastEntity heir) {
    }

    /** It is dead, and this one leads its pack now. */
    public void followedBy(BeastEntity heir) {
    }

    /** This player has killed one of a pack, and not the one that counts. */
    public void onOneOfMany(ServerPlayer killer) {
    }

    /** Whether something else has told this player already why this win gives them nothing. */
    public boolean isTold(ServerPlayer killer) {
        return false;
    }

    // Saving

    protected void save(ValueOutput output) {
    }

    protected void read(ValueInput input) {
    }
}
