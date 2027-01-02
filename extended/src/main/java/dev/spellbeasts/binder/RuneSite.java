package dev.spellbeasts.binder;

import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.RuinBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** A place of the people who made the runes. All of them have tall stones with runes that still glow. */
abstract class RuneSite extends SitePiece {
    static final Mix STONE = Mix.of(RuinBlocks.PALE_STONE);

    RuneSite(StructurePieceType type, BlockPos corner, int size, int below, int above, Direction ahead) {
        super(type, corner, size, below, above, ahead, 0);
    }

    RuneSite(StructurePieceType type, int size, int below, int above, CompoundTag tag) {
        super(type, size, below, above, tag);
    }

    /** Nothing else grows where they have built. */
    @Override
    final Block soil(Block turf) {
        return BookwildBlocks.PAPER_SOIL;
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
