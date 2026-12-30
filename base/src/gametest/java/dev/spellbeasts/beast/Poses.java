package dev.spellbeasts.beast;

import dev.spellbeasts.item.BoundBeast;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Lets the tests start what only a fighter itself may start in the game. */
public final class Poses {
    /** Shows this attack from its first tick. It should have no AI, or it will also carry the attack out. */
    public static void attack(Fighter fighter, Attack attack) {
        fighter.startAttack(attack);
    }

    /** Ends whatever it shows, so that it stands idle again. */
    public static void idle(Fighter fighter) {
        fighter.stopAttack();
        fighter.close();
        if (fighter instanceof BeastEntity beast) {
            beast.setCalm(Calm.NONE);
        }
    }

    /** How many ticks its attack has been going. */
    public static int attackTicks(Fighter fighter) {
        return fighter.attackTicks();
    }

    /** Lets it bring its pack, as when it appears in the wild. */
    public static void appear(BeastEntity beast) {
        beast.onAppear((ServerLevel) beast.level());
    }

    /** Catches it as a chained book does. Null if it can't be caught. */
    public static @Nullable ItemStack catchInBook(BeastEntity beast) {
        return beast.catchInBook();
    }

    /** Lays its tracks for this player. */
    public static void tracks(BeastEntity beast, ServerPlayer hunter) {
        Tracks.lay(beast, hunter);
    }

    /** Whether it has its head down at its bait right now. */
    public static boolean isEating(BeastEntity beast) {
        return beast.calm() == Calm.EATING;
    }

    /** Shows it eating, without bait. It should have no AI. */
    public static void eat(Fighter fighter) {
        ((BeastEntity) fighter).setCalm(Calm.EATING);
    }

    /** Shows it asleep, at any time of day. It should have no AI. */
    public static void sleep(Fighter fighter) {
        ((BeastEntity) fighter).setCalm(Calm.ASLEEP);
    }

    /** The beasts that got away from this player and will come back, as strong as they will be then. */
    public static List<BoundBeast> oldFoes(ServerPlayer player) {
        return OldFoes.of(player);
    }

    /** What happens to a beast that has just appeared for this player: it may be one of their old foes. */
    public static void appearFor(BeastEntity beast, ServerPlayer player) {
        OldFoes.mayBe(beast, player);
    }

    /** Whether a night hunter may come for this player tonight. */
    public static boolean mayBeHunted(ServerPlayer player) {
        return CursedNight.isDue(player);
    }

    private Poses() {
    }
}
