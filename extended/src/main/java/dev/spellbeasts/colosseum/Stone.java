package dev.spellbeasts.colosseum;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** What the colosseum is made of. Each kind has one job, so that whoever looks at a block can say why it is there. */
enum Stone {
    /** The plain face of the walls. */
    WALL(Blocks.SMOOTH_SANDSTONE, Blocks.SMOOTH_SANDSTONE_STAIRS, Blocks.SMOOTH_SANDSTONE_SLAB),
    /** Pillars, in cut blocks. */
    PILLAR(Blocks.CUT_SANDSTONE, Blocks.SMOOTH_SANDSTONE_STAIRS, Blocks.CUT_SANDSTONE_SLAB),
    /** Edges that carry something: the rims of the arches, capitals and the ledges between the storeys. */
    TRIM(Blocks.SMOOTH_QUARTZ, Blocks.SMOOTH_QUARTZ_STAIRS, Blocks.SMOOTH_QUARTZ_SLAB),
    /** The bricks inside the wall. Only seen where it broke. */
    CORE(Blocks.MUD_BRICKS, Blocks.MUD_BRICK_STAIRS, Blocks.MUD_BRICK_SLAB),
    /** The shields in the attic. */
    METAL(Blocks.POLISHED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE_STAIRS, Blocks.POLISHED_BLACKSTONE_SLAB),
    /** The lowest blocks, worn rough by the sand. */
    FOOT(Blocks.SANDSTONE, Blocks.SANDSTONE_STAIRS, Blocks.SANDSTONE_SLAB);

    private final Block block;
    private final Masonry masonry;

    Stone(Block block, Block stairs, Block slab) {
        this.block = block;
        masonry = new Masonry(stairs, slab);
    }

    @Nullable BlockState shaped(int eighths) {
        return masonry.isFull(eighths) ? block.defaultBlockState() : masonry.closest(eighths);
    }
}
