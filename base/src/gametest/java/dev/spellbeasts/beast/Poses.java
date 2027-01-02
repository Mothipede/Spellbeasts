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
        if (fighter instanceof BeastEntity beast) {
            beast.setCalm(Calm.NONE);
        }
    }

    /** Makes it lie open for so long, or stagger if it is a boss. */
    public static void open(Fighter fighter, int ticks) {
        fighter.loseFooting(ticks);
    }

    /** How many ticks its attack has been going. */
    public static int attackTicks(Fighter fighter) {
        return fighter.attackTicks();
    }

    /** Lets it bring its pack, as when it appears in the wild. */
    public static void appear(BeastEntity beast) {
        beast.onAppear((ServerLevel) beast.level());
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

    private Poses() {
    }
}
