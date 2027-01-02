package dev.spellbeasts.beast;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Decides whether a curse beast can appear at a spot, on top of the biome tag {@code spellbeasts:spawns/<id>}. */
@FunctionalInterface
public interface SpawnRule {
    /** For those that can appear anywhere in their land. */
    SpawnRule ANYWHERE = (level, pos) -> true;

    /** @param pos a free spot with solid ground below, or water for a beast that swims */
    boolean fits(ServerLevel level, BlockPos pos);
}
