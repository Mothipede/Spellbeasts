package dev.spellbeasts.lair;

import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/**
 * A face that stands out of a wall, the same on both sides. It is drawn as the right half of what one sees: each row is a height, from
 * above, and each letter a block, from the middle outwards. Where a row stands out further than the one above or below it, the edge is
 * rounded with stairs.
 *
 * @param look which stone, or a space for nothing
 * @param out how far it stands out: 0 to 9 and then a, b, c
 */
record Relief(Map<Character, Stone> stones, String[] look, String[] out) {
    /** @param stairs null if its edges stay sharp */
    record Stone(Block block, @Nullable Block stairs) {
        static Stone of(Block block) {
            return new Stone(block, null);
        }
    }

    /**
     * @param middle x of the middle
     * @param below y of the lowest row
     * @param wall z of the wall, which it stands out of
     */
    void build(LairPiece piece, WorldGenLevel level, BoundingBox chunk, int middle, int below, int wall) {
        for (int row = 0; row < look.length; row++) {
            int y = below + look.length - 1 - row;
            for (int across = 0; across < look[row].length(); across++) {
                Stone stone = stones.get(look[row].charAt(across));
                if (stone == null) {
                    continue;
                }
                int far = far(row, across);
                boolean isAbove = far(row - 1, across) < far;
                boolean isBelow = row + 1 < out.length && far(row + 1, across) < far;
                BlockState front = stone.stairs == null || !isAbove && !isBelow ? stone.block.defaultBlockState()
                        : stone.stairs.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH).setValue(StairBlock.HALF, isAbove ? Half.BOTTOM : Half.TOP);
                for (int x = middle - across; x <= middle + across; x += Math.max(1, 2 * across)) {
                    for (int z = wall - far + 1; z <= wall; z++) {
                        piece.put(level, chunk, stone.block.defaultBlockState(), x, y, z);
                    }
                    piece.put(level, chunk, front, x, y, wall - far);
                }
            }
        }
    }

    private int far(int row, int across) {
        return row < 0 || row >= out.length || across >= out[row].length() ? -1 : Character.digit(out[row].charAt(across), 36);
    }
}
