package dev.spellbeasts.bookwild;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * Turns the plain wooden cliffs into bookcases: shelves of giant books with a ledge to walk on in front of them, ladders,
 * lit corners, fallen books as bridges, and now and then a room behind the books.
 *
 * <p>The terrain is made of 8x8 plots of {@link #SHELF_HEIGHT}-block shelves stacked from y {@link #BASE}, all solid
 * {@code shelf_planks}. This looks at which plots are filled, then changes only blocks of its own chunk. Every choice comes
 * from a hash of the world seed and the place, so shelves run on across chunk borders whatever order the chunks load in.
 */
public class BookcaseFeature implements Feature {
    public static final MapCodec<BookcaseFeature> CODEC = MapCodec.unit(new BookcaseFeature());

    // These three must match the case_top and shelves density functions.
    static final int BASE = 47;
    static final int SHELF_HEIGHT = 5;
    private static final int MAX_SHELVES = 5;

    /** Open space on a shelf. The fifth block is the board on top, which is the floor of the shelf above. */
    private static final int GAP = SHELF_HEIGHT - 1;
    private static final int PLOT = 8;

    /** Points checked to decide whether a plot is filled at some height. Wormholes can hit one or two, never most. */
    private static final int[][] PROBES = {{1, 1}, {6, 1}, {1, 6}, {6, 6}, {3, 4}};

    /** The faces of a plot, in the order the depths in {@link Shelf#dress} are listed. */
    private static final List<Direction> FACES = List.of(Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH);

    @Override
    public MapCodec<BookcaseFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        NoiseBiomeResolver biomes = generator.getBiomeSource().createUncachedResolver(level.getLevel().getChunkSource().randomState());
        // This chunk's 2x2 plots with a ring of neighbours. Bit s is set where shelf s is filled.
        int[][] plots = new int[4][4];
        boolean[][] cliffs = new boolean[4][4];
        for (int px = 0; px < 4; px++) {
            for (int pz = 0; pz < 4; pz++) {
                int plotX = origin.getX() + (px - 1) * PLOT, plotZ = origin.getZ() + (pz - 1) * PLOT;
                cliffs[px][pz] = biomes.getNoiseBiome(QuartPos.fromBlock(plotX), QuartPos.fromBlock(BASE), QuartPos.fromBlock(plotZ)).is(BookwildModule.SHELF_CLIFFS);
                plots[px][pz] = cliffs[px][pz] ? filledShelves(level, plotX, plotZ) : 0;
            }
        }
        for (int px = 1; px <= 2; px++) {
            for (int pz = 1; pz <= 2; pz++) {
                tidyBorder(level, origin.getX() + (px - 1) * PLOT, origin.getZ() + (pz - 1) * PLOT, cliffs[px][pz]);
                for (int s = 0; s < MAX_SHELVES; s++) {
                    Shelf shelf = new Shelf(level, origin.getX() + (px - 1) * PLOT, origin.getZ() + (pz - 1) * PLOT, s,
                        has(plots[px - 1][pz], s), has(plots[px + 1][pz], s), has(plots[px][pz - 1], s), has(plots[px][pz + 1], s));
                    if (has(plots[px][pz], s)) {
                        shelf.dress();
                        if (!has(plots[px][pz], s + 1)) {
                            shelf.top();
                        }
                    } else if (s > 0) {
                        shelf.bridge();
                    }
                }
            }
        }
        return true;
    }

    private static boolean has(int shelves, int shelf) {
        return (shelves >> shelf & 1) != 0;
    }

    /**
     * The surface rules see biomes with frayed borders, so near an edge some of a case is made of paper and some of the ground
     * next to it of shelf wood. This swaps them back, plot by plot. In the cliffs the ground itself stays below the cases, so all paper up there is wrong.
     */
    private static void tidyBorder(WorldGenLevel level, int plotX, int plotZ, boolean cliff) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = plotX; x < plotX + PLOT; x++) {
            for (int z = plotZ; z < plotZ + PLOT; z++) {
                for (int y = BASE + MAX_SHELVES * SHELF_HEIGHT - 1; y >= BASE; y--) {
                    BlockState state = level.getBlockState(pos.set(x, y, z));
                    if (cliff && isPaper(state)) {
                        level.setBlock(pos, BookwildBlocks.SHELF_PLANKS.defaultBlockState(), Block.UPDATE_CLIENTS);
                    } else if (!cliff && state.is(BookwildBlocks.SHELF_PLANKS)) {
                        boolean open = level.isEmptyBlock(pos.above());
                        level.setBlock(pos, (open ? BookwildBlocks.PAPER_TURF : BookwildBlocks.PAPER_SOIL).defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    private static boolean isPaper(BlockState state) {
        return state.is(BookwildBlocks.PRESSED_PAPER) || state.is(BookwildBlocks.PAPER_TURF) || state.is(BookwildBlocks.PAPER_SOIL)
            || state.is(BookwildBlocks.PAGE_BLOCK);
    }

    /** Looks at the board on top of each shelf. Dressing leaves boards alone, so chunks that are already done read the same. */
    private static int filledShelves(WorldGenLevel level, int plotX, int plotZ) {
        int filled = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int shelf = 0; shelf < MAX_SHELVES; shelf++) {
            int solid = 0;
            for (int[] probe : PROBES) {
                BlockState state = level.getBlockState(pos.set(plotX + probe[0], BASE + shelf * SHELF_HEIGHT + GAP, plotZ + probe[1]));
                // Finished neighbours already have ore in their boards, and unfinished ones still have paper at the borders.
                if (state.is(BookwildBlocks.SHELF_PLANKS) || state.is(BookwildBlocks.RUNESILVER_ORE) || isPaper(state)) {
                    solid++;
                }
            }
            if (solid >= 2) {
                filled |= 1 << shelf;
            }
        }
        return filled;
    }

    /** What stands in the seven blocks between two dividers. */
    private enum Bay {
        MIXED, SET, SPARSE, SCROLLS, NOOK, ROOM;

        static Bay pick(long roll, boolean deep) {
            long percent = Math.floorMod(roll, 100L);
            return percent < 6 && deep ? ROOM
                : percent < 15 ? NOOK
                : percent < 23 ? SCROLLS
                : percent < 40 ? SPARSE
                : percent < 56 ? SET
                : MIXED;
        }
    }

    /** One shelf of one plot, and which of its neighbours at the same height are filled. */
    private record Shelf(WorldGenLevel level, int plotX, int plotZ, int index, boolean west, boolean east, boolean north, boolean south) {
        private int floor() {
            return BASE + index * SHELF_HEIGHT;
        }

        /** Opens the sides that face an aisle and puts books there. Sides that touch another plot stay solid wood. */
        void dress() {
            int openSides = (west ? 0 : 1) + (east ? 0 : 1) + (north ? 0 : 1) + (south ? 0 : 1);
            if (openSides == 0) {
                return;
            }
            for (int x = 0; x < PLOT; x++) {
                for (int z = 0; z < PLOT; z++) {
                    // How far behind each open face this column is. It belongs to the nearest.
                    int[] depths = {west ? PLOT : x, east ? PLOT : PLOT - 1 - x, north ? PLOT : z, south ? PLOT : PLOT - 1 - z};
                    int nearest = 0;
                    for (int i = 1; i < depths.length; i++) {
                        nearest = depths[i] < depths[nearest] ? i : nearest;
                    }
                    int depth = depths[nearest];
                    int ties = 0;
                    for (int other : depths) {
                        ties += other == depth ? 1 : 0;
                    }
                    if (depth == PLOT) {
                        continue;
                    }
                    if (ties == 1) {
                        column(x, z, FACES.get(nearest), depth, openSides == 1);
                    } else if (depth == 0) {
                        // Where two faces meet, the ledge goes round the corner. Behind it the wood stays as a corner post.
                        clear(new BlockPos(plotX + x, floor(), plotZ + z));
                    }
                }
            }
        }

        /** One column of a face: ledge in front, then the books, then solid wood or a hidden room. */
        private void column(int x, int z, Direction out, int depth, boolean deep) {
            boolean alongX = out.getAxis() == Direction.Axis.Z;
            int slot = alongX ? x : z;
            BlockPos foot = new BlockPos(plotX + x, floor(), plotZ + z);
            if (depth == 0) {
                clear(foot);
                if (slot == 0 && Math.floorMod(hash(foot.getX(), foot.getZ(), out.ordinal(), 1), 3L) == 0) {
                    ladder(foot, out);
                }
                return;
            }
            // Slot 0 is the divider. Where a wormhole came through there is nothing to stand books on.
            if (slot == 0 || !level.getBlockState(foot).is(BookwildBlocks.SHELF_PLANKS) || level.isEmptyBlock(foot.below())) {
                return;
            }
            BlockPos bayStart = foot.relative(out, depth).relative(alongX ? Direction.WEST : Direction.NORTH, slot);
            long roll = hash(bayStart.getX(), bayStart.getZ(), index * 8 + out.ordinal(), 2);
            Bay bay = Bay.pick(roll, deep);
            if (depth == 1) {
                fill(bay, foot, out, slot, roll);
            } else if (bay == Bay.ROOM && depth <= 5 && slot >= 2 && slot <= 6) {
                room(foot, out, slot, depth);
            }
        }

        /** One shelf's worth of ladder on a divider. Its hash ignores the height, so ladders run all the way up. */
        private void ladder(BlockPos foot, Direction out) {
            BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, out);
            for (int up = 0; up < SHELF_HEIGHT; up++) {
                BlockPos pos = foot.above(up);
                // A wormhole may have eaten the wood it would hang on.
                if (!level.isEmptyBlock(pos.relative(out.getOpposite()))) {
                    set(pos, ladder);
                }
            }
        }

        private void fill(Bay bay, BlockPos foot, Direction out, int slot, long bayRoll) {
            long roll = hash(foot.getX(), foot.getY(), foot.getZ(), 3);
            Block mixed = bookAt(roll);
            // Two to four tall. Half of them fill the shelf, or it would look half empty.
            int height = 2 + (int) Math.min(roll >>> 8 & 3, 2);
            switch (bay) {
                case MIXED -> book(foot, out, mixed, height, false);
                case SET -> book(foot, out, bookAt(bayRoll >>> 16), (bayRoll >>> 24 & 1) == 0 ? 3 : 4, false);
                case SPARSE -> {
                    int kind = (int) (roll >>> 16 & 7);
                    if (kind < 4) {
                        book(foot, out, mixed, height, false);
                    } else {
                        // A gap, with up to two books lying in it.
                        clear(foot);
                        for (int i = 0; i < kind - 5; i++) {
                            set(foot.above(i), lying(bookAt(roll >>> 20 + i * 4)));
                        }
                    }
                }
                case SCROLLS -> {
                    clear(foot);
                    long rolls = 1 + (roll >>> 16) % 3;
                    for (int i = 0; i < rolls; i++) {
                        set(foot.above(i), BookwildBlocks.PAPER_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, out.getAxis()));
                    }
                }
                case NOOK -> nook(foot, out, slot, RandomSource.create(roll));
                // The loose books are three tall, so the hole they leave is easy to walk through.
                case ROOM -> book(foot, out, mixed, slot == 4 ? 3 : height, slot == 4);
            }
        }

        /** An empty bay with a lantern and a few things left on the shelf. */
        private void nook(BlockPos foot, Direction out, int slot, RandomSource random) {
            clear(foot);
            if (slot == 4) {
                set(foot.above(GAP - 1), Finds.HANGING_LANTERN);
                if (random.nextInt(3) == 0) {
                    Finds.lectern(level, foot, out, random);
                }
                return;
            }
            switch (random.nextInt(6)) {
                case 0 -> set(foot, Finds.candles(1 + random.nextInt(3)));
                case 1 -> set(foot, Blocks.DECORATED_POT.defaultBlockState());
                case 2 -> set(foot, lying(bookAt(random.nextInt(BookwildBlocks.BOOKS.size()))));
                case 3 -> {
                    if (slot == 2) {
                        Finds.container(level, foot, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, out), Finds.SMALL_LOOT, random);
                    }
                }
                default -> { }
            }
        }

        /** The hidden room: five wide and four deep, with a chest at the back, a lectern and lights. */
        private void room(BlockPos foot, Direction out, int slot, int depth) {
            clear(foot);
            RandomSource random = RandomSource.create(hash(foot.getX(), foot.getY(), foot.getZ(), 4));
            if (depth == 3 && slot == 4) {
                set(foot.above(GAP - 1), Finds.HANGING_LANTERN);
            }
            if (depth != 5) {
                return;
            }
            switch (slot) {
                case 2 -> Finds.lectern(level, foot, out, random);
                case 4 -> Finds.container(level, foot, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, out), Finds.ROOM_LOOT, random);
                default -> {
                    set(foot, Blocks.BOOKSHELF.defaultBlockState());
                    set(foot.above(), slot == 6 ? Finds.candles(3) : Blocks.BOOKSHELF.defaultBlockState());
                }
            }
        }

        /** Lays a fallen book across an aisle one plot wide, level with the ledges. One in three has a gap to jump. */
        void bridge() {
            boolean alongX = west && east && !north && !south;
            boolean alongZ = north && south && !west && !east;
            long roll = hash(plotX, plotZ, index, 5);
            if (!alongX && !alongZ || Math.floorMod(roll, 4L) != 0) {
                return;
            }
            boolean broken = (roll >>> 8) % 3 == 0;
            BlockState cover = lying(bookAt(roll >>> 16));
            for (int length = 0; length < PLOT; length++) {
                if (broken && (length == 3 || length == 4)) {
                    continue;
                }
                for (int width = 2; width <= 4; width++) {
                    BlockPos pos = new BlockPos(plotX + (alongX ? length : width), floor() - 1, plotZ + (alongX ? width : length));
                    if (level.isEmptyBlock(pos)) {
                        set(pos, cover);
                    }
                }
            }
        }

        /** What someone left on top of a case: a row of books, standing or lying, or a light. Half of the tops stay empty. */
        void top() {
            long roll = hash(plotX, plotZ, index, 6);
            int kind = (int) Math.floorMod(roll, 10L);
            if (kind >= 5) {
                return;
            }
            Direction out = Direction.from2DDataValue((int) (roll >>> 8 & 3));
            boolean alongX = out.getAxis() == Direction.Axis.Z;
            long length = kind == 4 ? 1 : 3 + (roll >>> 12) % 3;
            for (int i = 1; i <= length; i++) {
                BlockPos foot = new BlockPos(plotX + (alongX ? i : 3), floor() + SHELF_HEIGHT, plotZ + (alongX ? 3 : i));
                // A wormhole may have come out here.
                if (!level.getBlockState(foot.below()).is(BookwildBlocks.SHELF_PLANKS)) {
                    continue;
                }
                switch (kind) {
                    case 0, 1 -> book(foot, out, bookAt(roll >>> 16), 3 - (int) (roll >>> 20 + i & 1), false);
                    case 2, 3 -> set(foot, lying(bookAt(roll >>> 16 + i * 4)));
                    default -> set(foot, Finds.candles(3));
                }
            }
        }

        /** Stands one book on the shelf and clears the rest of the space above it. */
        private void book(BlockPos foot, Direction out, Block book, int height, boolean loose) {
            clear(foot);
            for (int i = 0; i < height; i++) {
                set(foot.above(i), BookBlock.piece(book, out, i, height).setValue(BookBlock.LOOSE, loose));
            }
        }

        private void clear(BlockPos foot) {
            for (int i = 0; i < GAP; i++) {
                set(foot.above(i), Blocks.AIR.defaultBlockState());
            }
        }

        private void set(BlockPos pos, BlockState state) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }

        private static Block bookAt(long roll) {
            return BookwildBlocks.BOOKS.get((int) Math.floorMod(roll, (long) BookwildBlocks.BOOKS.size()));
        }

        /** Mixes the world seed with a place. The salt keeps different questions about the same place apart. */
        private long hash(int a, int b, int c, int salt) {
            long h = level.getSeed() + salt * 0x9E3779B97F4A7C15L;
            h = (h ^ a) * 0xBF58476D1CE4E5B9L;
            h = (h ^ h >>> 29 ^ b) * 0x94D049BB133111EBL;
            h = (h ^ h >>> 31 ^ c) * 0xBF58476D1CE4E5B9L;
            return h ^ h >>> 32;
        }
    }

    /** A book lying flat with its cover up. */
    static BlockState lying(Block book) {
        return book.defaultBlockState().setValue(BookBlock.FACING, Direction.UP);
    }
}