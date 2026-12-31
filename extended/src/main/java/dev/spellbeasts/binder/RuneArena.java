package dev.spellbeasts.binder;

import dev.spellbeasts.bookwild.RuinBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** What all arenas of the people who made the runes have in common: the round floor for the fight, and tall stones with runes that still glow. */
abstract class RuneArena extends SitePiece {
    /** The floor for the fight, from its middle. */
    static final double FLOOR = 22;
    /** The wall around it is higher than a jump. */
    static final int WALL = 3;
    static final Mix STONE = Mix.of(RuinBlocks.PALE_STONE);

    RuneArena(StructurePieceType type, BlockPos corner, int size, int below, int above, Direction ahead) {
        super(type, corner, size, below, above, ahead, 0);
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

    /**
     * One upright stone, 7 wide and 3 thick, with a glowing rune on both sides.
     *
     * @param isAcross whether its broad side is along x
     * @param slant    how much its top falls for each block to the right
     */
    final void slab(WorldGenLevel level, BoundingBox chunk, int x, int z, boolean isAcross, int tall, int rune, double slant) {
        for (int side = -3; side <= 3; side++) {
            for (int deep = -1; deep <= 1; deep++) {
                int atX = isAcross ? x + side : x + deep;
                int atZ = isAcross ? z + deep : z + side;
                if (!isHere(chunk, atX, atZ)) {
                    continue;
                }
                int top = (int) Math.round(tall - 1 - slant * (side + 3));
                mix(level, chunk, STONE, atX, -4, atZ, atX, top, atZ);
                for (int y = 4; y <= top && deep != 0; y++) {
                    if (tall > 9 && OldRunes.isCarved(rune, side, y - 4)) {
                        put(level, chunk, RuinBlocks.OLD_RUNE, atX, y, atZ);
                    }
                }
            }
        }
    }
}
