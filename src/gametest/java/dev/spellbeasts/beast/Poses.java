package dev.spellbeasts.beast;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Lets the tests start what only a beast itself may start in the game. */
public final class Poses {
    /** Shows this attack from its first tick. The beast should have no AI, or it will also carry the attack out. */
    public static void attack(BeastEntity beast, Attack attack) {
        beast.startAttack(attack);
    }

    /** Ends whatever it shows, so that it stands idle again. */
    public static void idle(BeastEntity beast) {
        beast.stopAttack();
        beast.close();
    }

    /** Lets it bring its pack, as when it appears in the wild. */
    public static void appear(BeastEntity beast) {
        beast.onAppear((ServerLevel) beast.level());
    }

    /** Catches it as a chained book does, whatever that was thrown by. Null if it can't be caught. */
    public static @Nullable ItemStack catchInBook(BeastEntity beast) {
        return beast.catchInBook();
    }

    /** Lays its tracks for this player. */
    public static void tracks(BeastEntity beast, ServerPlayer hunter) {
        Tracks.lay(beast, hunter);
    }

    private Poses() {
    }
}
