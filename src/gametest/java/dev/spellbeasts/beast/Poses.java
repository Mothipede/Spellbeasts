package dev.spellbeasts.beast;

/** Lets the picture test start attacks, which only a fighter itself may do in the game. Tests only. */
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

    private Poses() {
    }
}
