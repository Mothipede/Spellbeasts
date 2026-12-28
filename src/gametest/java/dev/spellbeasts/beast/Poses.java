package dev.spellbeasts.beast;

/** Lets the picture test start attacks, which only a beast itself may do in the game. Tests only. */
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

    private Poses() {
    }
}
