package dev.spellbeasts.util;

import net.minecraft.server.level.ServerLevel;

/** What time of day it is, where there is one. */
public final class Daytime {
    /** Whether the sun rises here. It doesn't in the Nether and the End. */
    public static boolean hasDays(ServerLevel level) {
        return !level.dimensionType().hasFixedTime();
    }

    /**
     * Whether the time of day is in this span, in ticks since sunrise (6000 is noon). The span may run past midnight.
     * Always true where there are no days.
     */
    public static boolean isBetween(ServerLevel level, int from, int to) {
        if (!hasDays(level)) {
            return true;
        }
        long time = level.getDefaultClockTime() % 24000;
        return from <= to ? time >= from && time < to : time >= from || time < to;
    }

    private Daytime() {
    }
}
