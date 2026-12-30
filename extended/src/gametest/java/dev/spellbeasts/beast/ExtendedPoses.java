package dev.spellbeasts.beast;

import dev.spellbeasts.item.BoundBeast;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Lets the tests start what only Extended itself may start in the game. */
public final class ExtendedPoses {
    /** Catches it as a chained book does. Null if it can't be caught. */
    public static @Nullable ItemStack catchInBook(BeastEntity beast) {
        return ExtendedBeast.of(beast).catchInBook();
    }

    /** Lays its tracks for this player. */
    public static void tracks(BeastEntity beast, ServerPlayer hunter) {
        Tracks.lay(beast, hunter);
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

    private ExtendedPoses() {
    }
}
