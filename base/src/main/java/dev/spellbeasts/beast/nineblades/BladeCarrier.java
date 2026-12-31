package dev.spellbeasts.beast.nineblades;

/** What has the nine blades in its hide: 0 to 3 in the left flank, 4 to 7 in the right one, and the last in the neck. */
public interface BladeCarrier {
    int BLADES = 9;

    /** Whether this one can be pulled right now. Works on both sides. */
    boolean isLoose(int blade);

    /** Whether this one is no longer in its hide. Works on both sides. */
    boolean isPulled(int blade);
}
