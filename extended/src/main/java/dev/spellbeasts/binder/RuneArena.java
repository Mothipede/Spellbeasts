package dev.spellbeasts.binder;

import dev.spellbeasts.bookwild.RuinBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** What all arenas of the people who made the runes have in common: the round floor for the fight. */
abstract class RuneArena extends RuneSite {
    /** The floor for the fight, from its middle. */
    static final double FLOOR = 22;
    /** The wall around it is higher than a jump. */
    static final int WALL = 3;

    RuneArena(StructurePieceType type, BlockPos corner, int size, int below, int above, Direction ahead) {
        super(type, corner, size, below, above, ahead);
    }

    RuneArena(StructurePieceType type, int size, int below, int above, CompoundTag tag) {
        super(type, size, below, above, tag);
    }

    /** The floor, dark with a circle of runes in white and red. Both numbers count from its middle. */
    static Block pattern(int across, int along) {
        double out = Math.hypot(across, along);
        if (out > 20 && out <= 21 || out > 9.5 && out <= 10.5) {
            return RuinBlocks.PALE_STONE;
        }
        if (out < 9.5 && OldRunes.isCarved(0, Math.floorDiv(across + 1, 2), Math.floorDiv(along + 7, 2))) {
            return RuinBlocks.OLD_RUNE;
        }
        if (out > 10.5 && out <= 20) {
            // Four lines and four runes between the two circles.
            if (across == 0 || along == 0) {
                return RuinBlocks.PALE_STONE;
            }
            int side = (across > 0 ? 1 : 0) + (along > 0 ? 2 : 0);
            if (OldRunes.isCarved(side + 1, Math.abs(across) - 11, Math.abs(along) - 8)) {
                return RuinBlocks.OLD_RUNE;
            }
        }
        return RuinBlocks.SMOOTH_BLACK_STONE;
    }
}
