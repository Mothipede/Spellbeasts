package dev.spellbeasts.beast;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Decides whether a beast can appear at a spot, on top of the biome tag {@code spellbeasts:spawns/<id>}.
 * For example {@code (level, pos, hunter) -> SpawnRule.isNight(level) && !level.isRaining()}.
 */
@FunctionalInterface
public interface SpawnRule {
    /**
     * @param pos    a free spot with solid ground below, or water for a beast that swims
     * @param hunter the player the beast would appear for, or null if they have put out bait for it
     */
    boolean fits(ServerLevel level, BlockPos pos, @Nullable ServerPlayer hunter);

    /**
     * From dusk to sunrise. The dark itself only comes at 13000, but beds work from 12542, so whoever goes to bed as soon as
     * possible would never meet a beast of the night.
     */
    static boolean isNight(ServerLevel level) {
        return isBetween(level, 12000, 23000);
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
