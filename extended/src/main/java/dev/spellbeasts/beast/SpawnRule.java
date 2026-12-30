package dev.spellbeasts.beast;

import dev.spellbeasts.util.Daytime;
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
        return Daytime.isBetween(level, 12000, 23000);
    }
}
