package dev.spellbeasts.colosseum;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Turns a shape into full blocks, stairs and slabs, whichever comes closest. A block is asked for at the middles of its eight
 * eighths, and the answers are the bits of a number: 1 for x, 2 for z and 4 for y.
 */
final class Masonry {
    static final int FULL = 0xFF;

    private final Block stairs;
    private final Block slab;
    /** For each of the 256 shapes. Null is air, and a full block where {@link #isFull} says so. */
    private final @Nullable BlockState[] closest = new BlockState[256];
    private final boolean[] isFull = new boolean[256];

    Masonry(Block stairs, Block slab) {
        this.stairs = stairs;
        this.slab = slab;
        List<BlockState> partial = partialBlocks();
        int[] shapes = partial.stream().mapToInt(Masonry::eighths).toArray();
        for (int wanted = 0; wanted < 256; wanted++) {
            int upper = wanted >> 4, lower = wanted & 0xF;
            if (upper == lower) {
                // An upright face. Neither stairs nor slabs can stand upright.
                isFull[wanted] = Integer.bitCount(upper) >= 2;
                continue;
            }
            int best = Integer.bitCount(wanted);
            isFull[wanted] = 8 - best < best;
            best = Math.min(best, 8 - best);
            for (int i = 0; i < shapes.length; i++) {
                int wrong = Integer.bitCount(shapes[i] ^ wanted);
                if (wrong < best) {
                    best = wrong;
                    closest[wanted] = partial.get(i);
                    isFull[wanted] = false;
                }
            }
        }
    }

    boolean isFull(int eighths) {
        return isFull[eighths];
    }

    @Nullable BlockState closest(int eighths) {
        return closest[eighths];
    }

    private List<BlockState> partialBlocks() {
        List<BlockState> blocks = new java.util.ArrayList<>();
        blocks.add(slab.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        blocks.add(slab.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        for (StairsShape shape : StairsShape.values()) {
            for (Half half : Half.values()) {
                for (Direction facing : Direction.Plane.HORIZONTAL) {
                    blocks.add(stairs.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, half).setValue(StairBlock.SHAPE, shape));
                }
            }
        }
        return blocks;
    }

    private static int eighths(BlockState state) {
        VoxelShape shape = state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        int eighths = 0;
        for (int i = 0; i < 8; i++) {
            double x = 0.25 + (i & 1) * 0.5, z = 0.25 + (i >> 1 & 1) * 0.5, y = 0.25 + (i >> 2) * 0.5;
            if (shape.toAabbs().stream().anyMatch(box -> box.contains(x, y, z))) {
                eighths |= 1 << i;
            }
        }
        return eighths;
    }
}
