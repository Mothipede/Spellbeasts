package dev.spellbeasts.beast;

import net.minecraft.server.level.ServerLevel;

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
    }

    /** Lets it bring its pack, as when it appears in the wild. */
    public static void appear(BeastEntity beast) {
        beast.onAppear((ServerLevel) beast.level());
    }

    private Poses() {
    }
}
