package dev.spellbeasts.beast;

/**
 * One attack, as in the tables of {@code docs/FIGHTS.md}. Times are ticks.
 *
 * @param name     lower case; the client plays the animation with this name, see {@code BeastAnimations}
 * @param windUp   how long the player can see it coming, at least {@link #SHORTEST_WIND_UP}
 * @param active   how long it can hurt
 * @param recovery how long the beast stands there afterwards
 * @param reach    blocks
 * @param damage   health points at level III, before armour
 */
public record Attack(String name, int windUp, int active, int recovery, float reach, float damage) {
    /** Anything faster can't be read by a player. */
    public static final int SHORTEST_WIND_UP = 12;

    public Attack {
        if (windUp < SHORTEST_WIND_UP) {
            throw new IllegalArgumentException("The wind-up of " + name + " is too short to react to: " + windUp);
        }
    }

    public int length() {
        return windUp + active + recovery;
    }

    /** Whether the attack can hurt at this tick, counted from its start. */
    public boolean isActive(int tick) {
        return tick >= windUp && tick < windUp + active;
    }
}
