package dev.spellbeasts.bookwild;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import dev.spellbeasts.places.BuiltPiece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;

/** The small sights that make a walk worth it: a fallen book, a pile, a corner to read in, a chest under the ink. */
public record SmallFindFeature(Find find) implements Feature {
    public static final MapCodec<SmallFindFeature> CODEC = Find.CODEC.fieldOf("find").xmap(SmallFindFeature::new, SmallFindFeature::find);

    /** Drawings on the Blank Page, seen from above: a wolf, a bird and a key. {@code E} is the eye. */
    private static final String[][] DRAWINGS = {{
        "#.........#",
        "##.......##",
        "#.#.....#.#",
        "#..#####..#",
        "#.........#",
        "#..E...#..#",
        ".#.......#.",
        "..#.###.#..",
        "...#.#.#...",
        "....###...."}, {
        "....###....",
        "...#...#...",
        "...#.E..###",
        "...#....##.",
        ".###...#...",
        "#......#...",
        "#.....#....",
        ".#####.....",
        "..#..#.....",
        ".##.##....."}, {
        ".####......",
        "#....#.....",
        "#.E..######",
        "#....#..#.#",
        ".####...#.#"}};

    /** How uneven the ground under a sight may be. */
    private static final int MAX_SLOPE = 2;

    @Override
    public MapCodec<SmallFindFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        Site site = new Site(level, origin, facing, random);
        if (find != Find.INK_CHEST && find != Find.PAPER_BOAT && !site.isLevelGround()) {
            return false;
        }
        switch (find) {
            case FALLEN_BOOK -> site.fallenBook();
            case OPEN_BOOK -> site.openBook();
            case BOOK_PILE -> site.bookPile();
            case READING_NOOK -> site.readingNook();
            case QUILL -> site.quill();
            case PAPER_BOAT -> {
                return site.paperBoat();
            }
            case INK_CHEST -> {
                return site.inkChest();
            }
            case DRAWING -> {
                return site.drawing();
            }
            case WAY_OUT -> Doorways.buildPermanentPage(level, origin, facing);
        }
        return true;
    }

    /** What to build. The names are used in {@code worldgen/feature}. */
    public enum Find implements StringRepresentable {
        FALLEN_BOOK("fallen_book"), OPEN_BOOK("open_book"), BOOK_PILE("book_pile"), READING_NOOK("reading_nook"),
        QUILL("quill"), PAPER_BOAT("paper_boat"), INK_CHEST("ink_chest"), WAY_OUT("way_out"), DRAWING("drawing");

        static final Codec<Find> CODEC = StringRepresentable.fromEnum(Find::values);
        private final String name;

        Find(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /** Where a sight stands and which way it faces. Builders use {@link #at} so they don't care about compass directions. */
    private record Site(WorldGenLevel level, BlockPos origin, Direction facing, RandomSource random) {
        private BlockPos at(int right, int up, int forward) {
            return origin.relative(facing, forward).relative(facing.getClockWise(), right).above(up);
        }

        private void set(int right, int up, int forward, BlockState state) {
            level.setBlock(at(right, up, forward), state, Block.UPDATE_CLIENTS);
        }

        /** Checks the four corners: dry, and close enough in height that nothing floats or drowns in the hill. */
        boolean isLevelGround() {
            for (int right = -2; right <= 2; right += 4) {
                for (int forward = -2; forward <= 2; forward += 4) {
                    BlockPos corner = at(right, 0, forward);
                    int height = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, corner.getX(), corner.getZ());
                    if (Math.abs(height - origin.getY()) > MAX_SLOPE || !level.getFluidState(corner.atY(height - 1)).isEmpty()) {
                        return false;
                    }
                }
            }
            return true;
        }

        private BlockState randomCover() {
            return BookcaseFeature.lying(BookwildBlocks.BOOKS.get(random.nextInt(BookwildBlocks.BOOKS.size())));
        }

        private BlockState pages(Direction.Axis axis) {
            return BookwildBlocks.PAGE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
        }

        /** A shut book on its side, sunk a little into the ground, sometimes with a barrel left on top. */
        void fallenBook() {
            BlockState cover = randomCover();
            for (int right = -1; right <= 2; right++) {
                for (int forward = -2; forward <= 3; forward++) {
                    set(right, -1, forward, cover);
                    // The spine runs along one long side; the pages are set back from the other three.
                    boolean edge = right == 2 || forward == -2 || forward == 3;
                    set(right, 0, forward, right == -1 ? cover : edge ? Blocks.AIR.defaultBlockState() : pages(Direction.Axis.Y));
                    set(right, 1, forward, cover);
                }
            }
            if (random.nextInt(3) == 0) {
                Finds.container(level, at(0, 2, 1), Blocks.BARREL.defaultBlockState(), Finds.SMALL_LOOT, random);
            }
        }

        /** An open book standing like a tent, with something kept dry inside. */
        void openBook() {
            BlockState cover = randomCover();
            for (int forward = -2; forward <= 2; forward++) {
                for (int step = 0; step <= 3; step++) {
                    for (int right : new int[] {step - 3, 3 - step}) {
                        set(right, step, forward, cover);
                        // The ground may fall away on one side.
                        if (step == 0 && level.isEmptyBlock(at(right, -1, forward))) {
                            set(right, -1, forward, cover);
                        }
                    }
                    for (int right = step - 2; right <= 2 - step; right++) {
                        set(right, step, forward, Blocks.AIR.defaultBlockState());
                    }
                }
            }
            Finds.container(level, at(1, 0, -1), Blocks.BARREL.defaultBlockState(), Finds.SMALL_LOOT, random);
            set(-1, 0, -1, BuiltPiece.candles(2));
        }

        /** A crooked stack of books with a candle on top. */
        void bookPile() {
            int height = 3 + random.nextInt(4);
            for (int up = -1; up < height; up++) {
                BlockState cover = randomCover();
                // Each book is two by three, turned and pushed a little differently from the one below.
                boolean turned = random.nextBoolean();
                int shift = random.nextInt(2);
                for (int right = 0; right < (turned ? 3 : 2); right++) {
                    for (int forward = 0; forward < (turned ? 2 : 3); forward++) {
                        set(right + (turned ? 0 : shift), up, forward + (turned ? shift : 0), cover);
                    }
                }
            }
            // Every book covers this spot, however it is turned.
            set(1, height, 1, BuiltPiece.candles(3));
        }

        /** Two seats by a lectern, with a corner of ordinary bookshelves behind them. */
        void readingNook() {
            for (int right = -2; right <= 2; right++) {
                for (int forward = -2; forward <= 1; forward++) {
                    set(right, -1, forward, BookwildBlocks.SHELF_PLANKS.defaultBlockState());
                    for (int up = 0; up < 3; up++) {
                        set(right, up, forward, Blocks.AIR.defaultBlockState());
                    }
                }
                set(right, 0, -2, Blocks.BOOKSHELF.defaultBlockState());
                if (right != 2) {
                    set(right, 1, -2, right == 1 ? BuiltPiece.candles(2) : Blocks.BOOKSHELF.defaultBlockState());
                }
            }
            set(-2, 0, -1, Blocks.BOOKSHELF.defaultBlockState());
            set(-2, 1, -1, Blocks.LANTERN.defaultBlockState());
            BlockState seat = BookwildBlocks.SHELF_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing.getOpposite());
            set(-1, 0, -1, seat);
            set(1, 0, -1, seat);
            Finds.lectern(level, at(0, 0, 1), facing.getOpposite(), random);
        }

        /** A dropped quill, point down in the ground and leaning, with a black nib. Half of them have their ink pot, a barrel, beside them. */
        void quill() {
            int height = 6 + random.nextInt(3);
            BlockState barb = BookwildBlocks.PAGE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            for (int up = -1; up < height; up++) {
                int lean = Math.max(up, 0) / 2;
                set(lean, up, 0, up < 1 ? Blocks.COAL_BLOCK.defaultBlockState() : pages(Direction.Axis.Y));
                if (up >= 3) {
                    // The barbs are widest in the middle and swept back.
                    set(lean - 1, up, 0, barb);
                    if (up < height - 2) {
                        set(lean + 1, up, 0, barb);
                    }
                }
            }
            set(height / 2, height, 0, barb);
            if (random.nextBoolean()) {
                BlockPos pot = at(-2, 0, 1);
                level.setBlock(pot.below(), Blocks.COAL_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                Finds.container(level, pot, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), Finds.SMALL_LOOT, random);
            }
        }

        /** A folded paper boat on the ink. */
        boolean paperBoat() {
            if (level.getFluidState(at(0, -1, -2)).isEmpty() || level.getFluidState(at(0, -1, 2)).isEmpty()) {
                return false;
            }
            for (int forward = -2; forward <= 2; forward++) {
                set(0, -1, forward, pages(facing.getAxis()));
                boolean end = Math.abs(forward) == 2;
                for (int right = -1; right <= 1; right += 2) {
                    if (!end) {
                        set(right, 0, forward, pages(facing.getAxis()));
                    }
                }
                if (end) {
                    set(0, 0, forward, pages(facing.getAxis()));
                }
            }
            // The two folded points and the sail in the middle.
            set(0, 1, -2, pages(Direction.Axis.Y));
            set(0, 1, 2, pages(Direction.Axis.Y));
            Finds.container(level, at(0, 0, -1), Blocks.BARREL.defaultBlockState(), Finds.SMALL_LOOT, random);
            return true;
        }

        /** Ink lines drawn into the Blank Page, as if someone had begun to fill it. The eye is a barrel. */
        boolean drawing() {
            String[] rows = DRAWINGS[random.nextInt(DRAWINGS.length)];
            int width = rows[0].length();
            for (int right = 0; right < width; right++) {
                for (int forward = 0; forward < rows.length; forward++) {
                    // Only on the page itself, and only where nothing else stands.
                    if (!level.getBlockState(at(right, -1, forward)).is(BookwildBlocks.PAGE_BLOCK) || !level.isEmptyBlock(at(right, 0, forward))) {
                        return false;
                    }
                }
            }
            for (int right = 0; right < width; right++) {
                for (int forward = 0; forward < rows.length; forward++) {
                    // The first row is the far edge, so you see it the right way up from the origin.
                    char mark = rows[rows.length - 1 - forward].charAt(right);
                    if (mark == '#') {
                        set(right, -1, forward, Blocks.CONCRETE.black().defaultBlockState());
                    } else if (mark == 'E') {
                        Finds.container(level, at(right, -1, forward), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), Finds.SMALL_LOOT, random);
                    }
                }
            }
            return true;
        }

        /** A chest on the lake bed beside a mooring post with a lantern: the light is all you can see of it from above. */
        boolean inkChest() {
            int depth = 0;
            while (depth < 12 && !level.getFluidState(at(0, depth, 0)).isEmpty()) {
                depth++;
            }
            if (depth < 3) {
                return false;
            }
            Finds.container(level, origin, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), Finds.INK_LOOT, random);
            for (int up = -1; up <= depth; up++) {
                set(1, up, 0, BookwildBlocks.PAPER_LOG.defaultBlockState());
            }
            set(1, depth + 1, 0, Blocks.LANTERN.defaultBlockState());
            return true;
        }
    }
}
