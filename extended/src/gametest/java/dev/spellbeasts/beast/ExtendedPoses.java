package dev.spellbeasts.beast;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/** Lets the tests start what only Extended itself may start in the game. */
public final class ExtendedPoses {
    /** Lays its tracks for this player. */
    public static void tracks(BeastEntity beast, ServerPlayer hunter) {
        Tracks.lay(beast, hunter);
    }

    /** The beasts that got away from this player and will come back, as strong as they will be then. */
    public static List<Foe> oldFoes(ServerPlayer player) {
        return OldFoes.of(player);
    }

    /** What happens to a beast that has just appeared for this player: it may be one of their old foes. */
    public static void appearFor(BeastEntity beast, ServerPlayer player) {
        OldFoes.mayBe(beast, player);
    }

    private ExtendedPoses() {
    }
}
