package dev.spellbeasts.beast.mockmonkey;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Where a troop of Mockmonkeys can come. */
public final class TroopTrees {
    /** Whether there are trees for a whole troop around this spot on the ground. */
    public static boolean standAround(Level level, BlockPos ground) {
        return Perches.above(level, ground).size() >= Mockmonkey.TROOP;
    }

    private TroopTrees() {
    }
}
