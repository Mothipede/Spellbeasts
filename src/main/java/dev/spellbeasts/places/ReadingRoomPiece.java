package dev.spellbeasts.places;

import dev.spellbeasts.bookwild.BookBlock;
import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.Finds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * A reading room that has sunk into an ink lake. Its roof is a giant open book, face down. Inside, a gallery runs round a dark
 * basin just above the ink, and what is worth having lies at the bottom, right below the lamp: a chest with a map to a fortress.
 *
 * <p>Height 0 is the floor of the basin, {@link #DEPTH} blocks below the surface. The door is at low z.
 */
final class ReadingRoomPiece extends PlacePiece {
    /** The lowest free block above the ink, in the coordinates of the piece. */
    static final int DEPTH = 5;
    /** The lake has to be at least this deep. Where it is no deeper, the room is sunk into its bed. */
    static final int LEAST_DEPTH = 3;
    /** The bed of the lake may be this much deeper. The walls reach down to it. */
    static final int PILLARS = 8;
    private static final int HEIGHT = 20;
    private static final int MIDDLE = 6;
    /** The walls. */
    private static final int FIRST = 1;
    private static final int LAST = 11;
    /** Where the basin begins and ends. */
    private static final int EDGE = 4;
    private static final int EAVES = DEPTH + 4;
    /** The roof is whole, torn on one side, pierced by a quill, or has lost a corner. */
    private static final int TORN = 1;
    private static final int PIERCED = 2;
    private static final int NO_CORNER = 3;
    /** One for each look, in the colour of its roof. */
    private static final List<DyeColor> CARPETS = List.of(DyeColor.RED, DyeColor.BLUE, DyeColor.GREEN, DyeColor.YELLOW);

    ReadingRoomPiece(BlockPos corner, Direction facing, int look) {
        super(Places.READING_ROOM, corner, HEIGHT, facing, look);
    }

    ReadingRoomPiece(CompoundTag tag) {
        super(Places.READING_ROOM, tag);
    }

    /** It stands in a lake, whose bed is looked at before. */
    @Override
    protected boolean hasGround(WorldGenLevel level, BoundingBox chunk) {
        return true;
    }

    @Override
    protected void build(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        walls(level, chunk, random);
        colonnade(level, chunk);
        basin(level, chunk, random);
        roof(level, chunk, random);
        jetty(level, chunk);
        furniture(level, chunk, random);
    }

    private void walls(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        BlockState wood = BookwildBlocks.SHELF_PLANKS.defaultBlockState();
        fill(level, chunk, BookwildBlocks.SHELF_PLANKS, FIRST, 0, FIRST, LAST, DEPTH - 1, LAST);
        generateAirBox(level, chunk, FIRST, DEPTH, FIRST, LAST, EAVES, LAST);
        for (int i = FIRST; i <= LAST; i++) {
            // A post at every third block, shelves below the windows between them.
            boolean isPost = i == FIRST || i == LAST || i == EDGE || i == SIZE - 1 - EDGE;
            for (int wall : new int[] {FIRST, LAST}) {
                fillColumnDown(level, wood, i, -1, wall, chunk);
                fillColumnDown(level, wood, wall, -1, i, chunk);
                fill(level, chunk, BookwildBlocks.SHELF_PLANKS, i, EAVES - 1, wall, i, EAVES - 1, wall);
                fill(level, chunk, BookwildBlocks.SHELF_PLANKS, wall, EAVES - 1, i, wall, EAVES - 1, i);
                if (isPost) {
                    fill(level, chunk, BookwildBlocks.PAPER_LOG, i, DEPTH, wall, i, EAVES - 1, wall);
                    fill(level, chunk, BookwildBlocks.PAPER_LOG, wall, DEPTH, i, wall, EAVES - 1, i);
                } else {
                    put(level, chunk, books(random), i, DEPTH, wall);
                    put(level, chunk, books(random), wall, DEPTH, i);
                }
            }
        }
        generateAirBox(level, chunk, MIDDLE - 1, DEPTH, FIRST, MIDDLE + 1, EAVES - 2, FIRST);
        // Round heads for all windows and the door.
        Block stairs = BookwildBlocks.SHELF_STAIRS;
        for (int wall : new int[] {FIRST, LAST}) {
            arch(level, chunk, stairs, true, MIDDLE, EAVES - 2, wall);
            arch(level, chunk, stairs, false, wall, EAVES - 2, MIDDLE);
            for (int post : new int[] {FIRST, SIZE - 1 - EDGE}) {
                stair(level, chunk, stairs, Direction.WEST, Half.TOP, post + 1, EAVES - 2, wall);
                stair(level, chunk, stairs, Direction.EAST, Half.TOP, post + 2, EAVES - 2, wall);
                stair(level, chunk, stairs, BACK, Half.TOP, wall, EAVES - 2, post + 1);
                stair(level, chunk, stairs, AHEAD, Half.TOP, wall, EAVES - 2, post + 2);
            }
        }
        ledge(level, chunk, stairs, Half.TOP, true, EAVES - 1, FIRST + 1, FIRST + 1, LAST - 1, LAST - 1);
    }

    /** Four slim columns at the corners of the basin, and the beams that lie on them. */
    private void colonnade(WorldGenLevel level, BoundingBox chunk) {
        BlockState log = BookwildBlocks.PAPER_LOG.defaultBlockState();
        for (int beam : new int[] {EDGE - 1, SIZE - EDGE}) {
            BlockState across = log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
            BlockState along = log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
            generateBox(level, chunk, FIRST + 1, EAVES - 1, beam, LAST - 1, EAVES - 1, beam, across, across, false);
            generateBox(level, chunk, beam, EAVES - 1, FIRST + 1, beam, EAVES - 1, LAST - 1, along, along, false);
            for (int other : new int[] {EDGE - 1, SIZE - EDGE}) {
                fill(level, chunk, BookwildBlocks.PAPER_LOG, beam, DEPTH, other, beam, EAVES - 1, other);
            }
        }
    }
    private static Block books(RandomSource random) {
        return random.nextInt(4) == 0 ? BookwildBlocks.BOOKS.get(random.nextInt(BookwildBlocks.BOOKS.size())) : Blocks.BOOKSHELF;
    }

    /** The ink in it is level with the lake and with the gallery, so that one can climb out again. */
    private void basin(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        int far = SIZE - 1 - EDGE;
        for (int y = 1; y < DEPTH - 1; y++) {
            for (int i = EDGE - 1; i <= far + 1; i++) {
                for (int side : new int[] {EDGE - 1, far + 1}) {
                    put(level, chunk, books(random), i, y, side);
                    put(level, chunk, books(random), side, y, i);
                }
            }
        }
        fill(level, chunk, BookwildBlocks.INK, EDGE, 1, EDGE, far, DEPTH - 1, far);
        // A drowned desk.
        put(level, chunk, BookwildBlocks.SHELF_PLANKS, EDGE, 1, far);
        put(level, chunk, BookwildBlocks.SHELF_PLANKS, EDGE + 1, 1, far);
        // A shelf that has slid in, and books that have sunk, but none round the chest.
        fill(level, chunk, Blocks.BOOKSHELF, far, 1, EDGE, far, 2, EDGE);
        for (int x = EDGE; x <= far; x++) {
            for (int z = EDGE; z <= far; z++) {
                boolean isFree = Math.max(Math.abs(x - MIDDLE), Math.abs(z - MIDDLE)) == 2 && z != far && (x != far || z != EDGE);
                if (isFree && chance(x, 1, z, 3) == 0) {
                    put(level, chunk, BookwildBlocks.BOOKS.get(chance(x, 2, z, BookwildBlocks.BOOKS.size())), x, 1, z);
                }
            }
        }    }

    /** The two covers slope down from the spine, with the pages under them and showing at the ends. */
    private void roof(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        BlockState cover = BookwildBlocks.BOOKS.get(look).defaultBlockState().setValue(BookBlock.FACING, Direction.UP);
        BlockState pages = BookwildBlocks.PAGE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        for (int x = 0; x < SIZE; x++) {
            int y = EAVES + Math.min(x, SIZE - 1 - x) / 2;
            for (int z = 0; z < SIZE; z++) {
                boolean isGone = switch (look) {
                    // Frayed towards the hole.
                    case TORN -> x > MIDDLE + 1 && Math.abs(z - MIDDLE) < 3 + random.nextInt(2);
                    case NO_CORNER -> x + z < 8 + random.nextInt(2);
                    default -> false;
                };
                if (isGone) {
                    continue;
                }
                // Bound in leather, with a wooden edge.
                boolean isEdge = x == 0 || x == SIZE - 1 || z == 0 || z == SIZE - 1;
                placeBlock(level, isEdge ? BookwildBlocks.SHELF_PLANKS.defaultBlockState() : cover, x, y + 1, z, chunk);
                if (x == MIDDLE && z % 4 == 2) {
                    // The raised bands of the spine.
                    placeBlock(level, BookwildBlocks.SHELF_PLANKS.defaultBlockState(), x, y + 2, z, chunk);
                }
                if ((x == 0 || x == SIZE - 1) && chance(x, y, z, 3) == 0) {
                    // Loose pages hang from the eaves.
                    placeBlock(level, BookwildBlocks.PAGE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), x, y, z, chunk);
                }                if (x > 0 && x < SIZE - 1) {
                    placeBlock(level, pages, x, y, z, chunk);
                }
                boolean isGable = z == FIRST || z == LAST;
                if (isGable && x >= FIRST && x <= LAST) {
                    generateBox(level, chunk, x, EAVES, z, x, y, z, pages, pages, false);
                }
            }
        }
        if (look == PIERCED) {
            quill(level, chunk);
        } else if (look != NO_CORNER) {
            // A ribbon to keep the place, over the front end of the spine.
            fill(level, chunk, Blocks.WOOL.pick(DyeColor.RED), MIDDLE, EAVES + 1, 0, MIDDLE, EAVES + 4, 0);
        }
    }

    /** It has fallen point first through the roof and stuck in the gallery. */
    private void quill(WorldGenLevel level, BoundingBox chunk) {
        BlockState shaft = BookwildBlocks.PAGE_BLOCK.defaultBlockState();
        BlockState barb = BookwildBlocks.PAGE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int y = DEPTH; y < HEIGHT; y++) {
            int x = 9 + (y - DEPTH) / 5;
            placeBlock(level, y < DEPTH + 2 ? Blocks.COAL_BLOCK.defaultBlockState() : shaft, x, y, 9, chunk);
            if (y > EAVES + 3) {
                placeBlock(level, barb, x - 1, y, 9, chunk);
                if (y < HEIGHT - 2) {
                    placeBlock(level, barb, x, y, 10, chunk);
                }
            }
        }
    }

    /** A landing before the door with two lamps on posts, the only light that can be seen across the lake. */
    private void jetty(WorldGenLevel level, BoundingBox chunk) {
        fill(level, chunk, BookwildBlocks.SHELF_PLANKS, MIDDLE - 2, DEPTH - 1, 0, MIDDLE + 2, DEPTH - 1, 0);
        for (int x : new int[] {MIDDLE - 2, MIDDLE + 2}) {
            put(level, chunk, BookwildBlocks.PAPER_LOG, x, DEPTH, 0);
            put(level, chunk, Blocks.LANTERN, x, DEPTH + 1, 0);
            fillColumnDown(level, BookwildBlocks.PAPER_LOG.defaultBlockState(), x, DEPTH - 2, 0, chunk);
        }
        for (int x = MIDDLE - 1; x <= MIDDLE + 1; x++) {
            // A small canopy over the door.
            stair(level, chunk, BookwildBlocks.SHELF_STAIRS, AHEAD, Half.TOP, x, EAVES - 1, 0);
        }
    }

    private void furniture(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        // Right above the chest, so the light says where to dive.
        BlockState chain = Blocks.IRON_CHAIN.defaultBlockState();
        generateBox(level, chunk, MIDDLE, DEPTH + 3, MIDDLE, MIDDLE, EAVES + 2, MIDDLE, chain, chain, false);
        placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), MIDDLE, DEPTH + 2, MIDDLE, chunk);
        loot(level, chunk, random, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, BACK), Places.loot("drowned_reading_room"), MIDDLE, 1, MIDDLE);
        BlockPos desk = world(2, DEPTH, 8);
        if (chunk.isInside(desk)) {
            Finds.lectern(level, desk, getOrientation().getOpposite(), Component.translatable("book.spellbeasts.drowned_room.title"),
                    Component.translatable("book.spellbeasts.drowned_room.text"));
        }
        placeBlock(level, Finds.candles(3), 2, DEPTH, 9, chunk);
        placeBlock(level, Finds.candles(2), 10, DEPTH, 3, chunk);
        // Tall shelves in the far corners, lower ones beside them.
        for (int x : new int[] {FIRST + 1, LAST - 1}) {
            fill(level, chunk, Blocks.BOOKSHELF, x, DEPTH, LAST - 1, x, DEPTH + 1, LAST - 1);
        }
        put(level, chunk, Blocks.BOOKSHELF, 3, DEPTH, LAST - 1);
        fill(level, chunk, Blocks.CARPET.pick(CARPETS.get(look)), MIDDLE - 1, DEPTH, FIRST + 1, MIDDLE + 1, DEPTH, EDGE - 1);        put(level, chunk, BookwildBlocks.BOOKS.get((look + 2) % BookwildBlocks.BOOKS.size()), 10, DEPTH, 2);
    }
}