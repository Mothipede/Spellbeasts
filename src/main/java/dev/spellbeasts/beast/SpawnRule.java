package dev.spellbeasts.beast;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Decides whether a beast can appear at a spot, on top of the biome tag {@code spellbeasts:spawns/<id>}.
 * For example {@code (level, pos, hunter) -> SpawnRule.isNight(level) && !level.isRaining()}.
 */
@FunctionalInterface
public interface SpawnRule {
    /**
     * @param pos    a free spot with solid ground below
     * @param hunter the player the beast would appear for
     */
    boolean fits(ServerLevel level, BlockPos pos, ServerPlayer hunter);

    /** From nightfall to sunrise. */
    static boolean isNight(ServerLevel level) {
        return isBetween(level, 13000, 23000);
    }

    /** Whether the sun rises here. It doesn't in the Nether, the End and the Bookwild. */
    static boolean hasDays(ServerLevel level) {
        return !level.dimensionType().hasFixedTime();
    }

    /**
     * Whether the time of day is in this span, in ticks since sunrise (6000 is noon). The span may run past midnight.
     * Always true where there are no days.
     */
    static boolean isBetween(ServerLevel level, int from, int to) {
        if (!hasDays(level)) {
            return true;
        }
        long time = level.getDefaultClockTime() % 24000;
        return from <= to ? time >= from && time < to : time >= from || time < to;
    }
}
