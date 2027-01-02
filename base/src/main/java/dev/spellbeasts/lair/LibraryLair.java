package dev.spellbeasts.lair;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * The library that the Hushmoth has eaten its way through. Behind a front with a moth in its gable, stairs lead down and round a
 * corner into a round reading room under a painted sky, with books up to the roof. The shelves only look full: they hold nothing
 * that one could take, and the holes in the carpet are the moth's.
 */
final class LibraryLair extends LairDesign {
    private static final StructurePieceType PIECE = Lairs.piece("lair_library", Piece::new);

    LibraryLair() {
        super("library", BeastGroup.CAVES);
    }

    @Override
    protected OptionalInt height(Site site) {
        OptionalInt floor = site.caveFloor(0, 0, 1 + Piece.BELOW, 40 - Piece.ABOVE, 5);
        return floor.isPresent() && site.leadsIntoRock(floor.getAsInt(), Piece.GATE - Piece.DOOR, 15, Piece.LENGTH - Piece.DOOR) ? floor : OptionalInt.empty();
    }

    @Override
    protected List<BeastType<?>> beasts() {
        return List.of(HushmothModule.TYPE);
    }

    @Override
    protected int tries() {
        return 120;
    }

    @Override
    protected int reach() {
        return 24;
    }

    @Override
    public List<LairPiece> pieces(BlockPos door, Direction ahead, Holder<Biome> biome) {
        return List.of(new Piece(door, ahead));
    }

    static final class Piece extends UndergroundPiece {
        static final int BELOW = 12;
        static final int ABOVE = 14;
        /** The middle, across. */
        private static final int C = 20;
        static final int DOOR = 11;
        static final int GATE = 23;
        static final int LENGTH = 76;
        /** The height of one's feet in the reading room, and its middle, ahead. */
        private static final int FLOOR = -8;
        private static final int MIDDLE = 54;
        private static final double RADIUS = 13.4;
        /** So much stone lies around everything that burns, or lava in a cave next to it would set it on fire. */
        private static final int SHELL = 3;
        /** Heights above the floor: the gallery that runs round it, and where the dome begins. */
        private static final int GALLERY = 6;
        private static final int DOME = 12;
        private static final int LANDING = GATE + 11;
        private static final int APSE = MIDDLE + 14;

        private static final Hollow FRONT = new Hollow(C, 18, 12, 12, 12, GATE);
        private static final Mix STONE = Mix.of(Blocks.STONE, Blocks.ANDESITE, Blocks.STONE, Blocks.TUFF);
        /** Indoors nothing is worn: every line there runs all the way round, the same on both sides. */
        private static final Mix WALL = Mix.of(Blocks.TUFF_BRICKS);
        private static final Mix PAVING = Mix.of(Blocks.POLISHED_TUFF);
        /** Outside, damp and age. */
        private static final Mix OLD_WALL = Mix.of(Blocks.TUFF_BRICKS, Blocks.TUFF);
        private static final Mix FOOT = Mix.of(Blocks.POLISHED_TUFF, Blocks.TUFF);
        private static final Mix TRODDEN = Mix.of(Blocks.GRAVEL, Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.TUFF);
        private static final Block POST = Blocks.STRIPPED_DARK_OAK_LOG;
        private static final Block STAIR = Blocks.TUFF_BRICK_STAIRS;
        private static final Block SHELF_STAIR = Blocks.DARK_OAK_STAIRS;
        /** The posts that stand on the gallery and carry the roof, from the middle. All sides are alike. */
        private static final int[][] POSTS = {{13, 0}, {11, 7}, {7, 11}, {0, 13}, {-7, 11}, {-11, 7}, {-13, 0}, {-11, -7}, {-7, -11}, {0, -13}, {7, -11}, {11, -7}};
        /** The moth in the carpet. */
        private static final String[] CARPET = {
                "...X...X...",
                "XXX.XBX.XXX",
                "XXOXXBXXOXX",
                ".XXXXBXXXX.",
                "..XXXBXXX..",
                ".XXOXBXOXX.",
                "..XX.B.XX.."};

        private static final Layout LAYOUT = new Layout(C, C, BELOW, ABOVE, DOOR, LENGTH - DOOR,
                new BlockPos(C, 0, DOOR), new BlockPos(C, FLOOR, MIDDLE), 14);

        Piece(BlockPos door, Direction ahead) {
            super(PIECE, LAYOUT, door, ahead);
        }

        Piece(CompoundTag tag) {
            super(PIECE, LAYOUT, tag);
        }

        @Override
        Arena arena() {
            return new Arena(C, FLOOR, MIDDLE, 13, 13, 5, 12);
        }

        @Override
        protected void build(WorldGenLevel level, BoundingBox chunk) {
            hollow(level, chunk, STONE, FRONT, BELOW);
            stairs(level, chunk);
            room(level, chunk);
            doorway(level, chunk);
            apse(level, chunk);
            front(level, chunk);
            yard(level, chunk);
            chandelier(level, chunk);
            lightAbove(level, chunk);
            traces(level, chunk);
        }

        // The reading room

        /** How far the room reaches at this height above its floor. */
        private static double radius(int up) {
            return up < DOME ? RADIUS : up > DOME + 6 ? -1 : RADIUS * Math.sqrt(1 - Math.pow((up - DOME) / 6.6, 2));
        }

        private static boolean isInside(int x, int up, int z) {
            return up >= 0 && Math.hypot(x - C, z - MIDDLE) <= radius(up);
        }

        /** Whether it is the floor, a bookcase or the painted sky, or could be. */
        private static boolean isLining(int x, int up, int z) {
            return up >= -1 && (Math.hypot(x - C, z - MIDDLE) <= radius(Math.max(0, up)) + 1.4 || isInside(x, up - 1, z));
        }

        /** Whether the lining comes this close, also across a corner. */
        private static boolean isShell(int x, int up, int z) {
            return isLining(x - Math.clamp(x - C, -SHELL, SHELL), Math.max(-1, up - SHELL), z - Math.clamp(z - MIDDLE, -SHELL, SHELL));
        }

        /** Towards the middle of the room, along the straighter of the two ways, or null if that side is not open. */
        private static Direction inwards(int x, int z) {
            int across = C - x;
            int along = MIDDLE - z;
            Direction one = across > 0 ? Direction.EAST : Direction.WEST;
            Direction other = along > 0 ? AHEAD : BACK;
            boolean isOne = across != 0 && isInside(x + Integer.signum(across), 0, z);
            boolean isOther = along != 0 && isInside(x, 0, z + Integer.signum(along));
            return isOne && (!isOther || Math.abs(across) > Math.abs(along)) ? one : isOther ? other : null;
        }

        /** Blocks along the wall from here to the nearest of the twelve posts. */
        private static double fromPost(int x, int z) {
            double angle = Math.toDegrees(Math.atan2(z - MIDDLE, x - C));
            double off = Math.abs(((angle + 15) % 30 + 30) % 30 - 15);
            return Math.toRadians(off) * Math.hypot(x - C, z - MIDDLE);
        }

        private void room(WorldGenLevel level, BoundingBox chunk) {
            for (int x = 0; x <= 2 * C; x++) {
                for (int z = MIDDLE - 18; z <= MIDDLE + 18; z++) {
                    double out = Math.hypot(x - C, z - MIDDLE);
                    if (!isHere(chunk, x, z)) {
                        continue;
                    }
                    Direction in = out > RADIUS ? inwards(x, z) : null;
                    for (int up = -1 - SHELL; up <= DOME + 7 + SHELL; up++) {
                        int y = FLOOR + up;
                        if (isInside(x, up, z)) {
                            put(level, chunk, Blocks.AIR, x, y, z);
                        } else if (!isLining(x, up, z)) {
                            if (isShell(x, up, z)) {
                                mix(level, chunk, WALL, x, y, z);
                            }
                        } else if (up < 0) {
                            floor(level, chunk, x, y, z, out);
                        } else if (up >= DOME) {
                            sky(level, chunk, x, y, z, out);
                        } else if (in != null) {
                            bookcase(level, chunk, x, up, z, in);
                        } else {
                            mix(level, chunk, WALL, x, y, z);
                        }
                    }
                }
            }
            for (int x = 0; x <= 2 * C; x++) {
                for (int z = MIDDLE - 14; z <= MIDDLE + 14; z++) {
                    if (isHere(chunk, x, z)) {
                        gallery(level, chunk, x, z);
                    }
                }
            }
            for (int[] at : POSTS) {
                if (!isWayOut(C + at[0], GALLERY, MIDDLE + at[1])) {
                    fill(level, chunk, POST, C + at[0], FLOOR + GALLERY, MIDDLE + at[1], C + at[0], FLOOR + DOME - 1, MIDDLE + at[1]);
                }
            }
            // One edge of wood all the way round under the gallery, which it carries, and one under the roof.
            Rooms.soften(this, level, chunk, new int[] {C - 14, FLOOR + GALLERY - 2, MIDDLE - 14, C + 14, FLOOR + GALLERY - 2, MIDDLE + 14},
                    (x, y, z) -> isWayOut(x, y - FLOOR, z) || isInside(x, y - FLOOR, z) && y < FLOOR + GALLERY - 1 ? 0 : 1, (x, y, z) -> false, SHELF_STAIR);
            Rooms.soften(this, level, chunk, new int[] {C - 14, FLOOR + DOME - 1, MIDDLE - 14, C + 14, FLOOR + DOME - 1, MIDDLE + 14},
                    (x, y, z) -> isInside(x, y - FLOOR, z) && y < FLOOR + DOME ? 0 : 1, (x, y, z) -> isPost(x, z), SHELF_STAIR);
            Rooms.soften(this, level, chunk, new int[] {C - 14, FLOOR + DOME, MIDDLE - 14, C + 14, FLOOR + DOME + 6, MIDDLE + 14},
                    (x, y, z) -> isInside(x, y - FLOOR, z) ? 0 : 1, (x, y, z) -> false, Blocks.DEEPSLATE_TILE_STAIRS);
        }

        private static boolean isPost(int x, int z) {
            return Arrays.stream(POSTS).anyMatch(at -> x == C + at[0] && z == MIDDLE + at[1]);
        }

        /** Whether the way in or the place of the librarian opens here. */
        private static boolean isWayOut(int x, int up, int z) {
            return isPassage(x, z) && up <= 4 || Math.hypot(x - C, z - APSE) <= apse(up);
        }

        /** Parquet in line with the posts, and a round carpet with a moth in it. It lies in the floor, so that nobody trips. */
        private void floor(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, double out) {
            if (out <= 7.4) {
                int row = 3 - (z - MIDDLE);
                int i = x - C + 5;
                char sign = row >= 0 && row < CARPET.length && i >= 0 && i < 11 ? CARPET[row].charAt(i) : '.';
                put(level, chunk, sign == 'X' ? Blocks.WOOL.lightGray() : sign != '.' || out > 6.4 ? Blocks.WOOL.gray() : Blocks.WOOL.purple(), x, y, z);
            } else if (out > 10.4) {
                mix(level, chunk, PAVING, x, y, z);
            } else {
                put(level, chunk, out > 9.4 || fromPost(x, z) < 0.6 ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS, x, y, z);
            }
        }

        /** The dome: ribs that rise from the posts, and between them a night sky with stars. */
        private void sky(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, double out) {
            if (out > 3 && fromPost(x, z) < 0.6) {
                put(level, chunk, Blocks.DARK_OAK_PLANKS, x, y, z);
            } else if (out <= 3.2) {
                put(level, chunk, Blocks.POLISHED_TUFF, x, y, z);
            } else if (chance(C + Math.abs(x - C), y, MIDDLE + Math.abs(z - MIDDLE), 13) == 0) {
                put(level, chunk, Blocks.CALCITE, x, y, z);
            } else {
                put(level, chunk, Blocks.DYED_TERRACOTTA.blue(), x, y, z);
            }
        }

        private void bookcase(WorldGenLevel level, BoundingBox chunk, int x, int up, int z, Direction in) {
            int y = FLOOR + up;
            boolean isPost = fromPost(x, z) < 0.75;
            boolean isBoard = up == 0 || up == GALLERY - 1 || up == GALLERY || up == DOME - 1;
            if (isPost) {
                put(level, chunk, up == 0 ? Blocks.POLISHED_TUFF : POST, x, y, z);
            } else if (isBoard) {
                put(level, chunk, up == 0 ? Blocks.POLISHED_TUFF : Blocks.DARK_OAK_PLANKS, x, y, z);
            } else {
                put(level, chunk, books(x, y, z, in), x, y, z);
            }
        }

        /** Most of them are gone, and nothing is left near the two places where the moth ate. Only the picture of books: the game finds none in it. */
        private BlockState books(int x, int y, int z, Direction in) {
            BlockState state = Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(ChiseledBookShelfBlock.FACING, in);
            double eaten = Math.min(Math.hypot(Math.hypot(x - C + 12, y - FLOOR - 2), z - MIDDLE - 6), Math.hypot(Math.hypot(x - C - 13, y - FLOOR - 9), z - MIDDLE + 4));
            // Whole boards are empty, and on the others the books stand together.
            int left = eaten < 4 ? 0 : Math.max(0, chance(x, y, z, 7) - 3);
            int first = chance(x + 31, y, z, 6);
            for (int i = 0; i < left; i++) {
                state = state.setValue(ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.get((first + i) % 6), true);
            }
            return state;
        }

        private static boolean isGallery(int x, int z) {
            double out = Math.hypot(x - C, z - MIDDLE);
            return out <= RADIUS && out > RADIUS - 2;
        }

        /** The inner edge of the gallery, also across corners, so that the railing has no gap. */
        private static boolean isRail(int x, int z) {
            if (!isGallery(x, z) || isWayOut(x, GALLERY, z)) {
                return false;
            }
            for (int side = 0; side < 9; side++) {
                if (Math.hypot(x + side % 3 - 1 - C, z + side / 3 - 1 - MIDDLE) <= RADIUS - 2) {
                    return true;
                }
            }
            return false;
        }

        /** Two blocks wide, with a railing. There is no way up any more. */
        private void gallery(WorldGenLevel level, BoundingBox chunk, int x, int z) {
            if (isGallery(x, z)) {
                put(level, chunk, Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP), x, FLOOR + GALLERY - 1, z);
            }
            if (isRail(x, z)) {
                rail(level, chunk, Blocks.DARK_OAK_FENCE, (atX, atZ) -> isRail(atX, atZ) || isPost(atX, atZ) || !isInside(atX, GALLERY, atZ) && !isWayOut(atX, GALLERY, atZ),
                        x, FLOOR + GALLERY, z);
            }
        }

        private void chandelier(WorldGenLevel level, BoundingBox chunk) {
            int y = FLOOR + 10;
            chain(level, chunk, C, FLOOR + DOME + 6, y + 1, MIDDLE);
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    double out = Math.hypot(x, z);
                    if (out > 2.4 && out < 3.5) {
                        put(level, chunk, Blocks.DARK_OAK_PLANKS, C + x, y, MIDDLE + z);
                        if ((x + z) % 2 == 0) {
                            candles(level, chunk, Blocks.CANDLE, C + x, y + 1, MIDDLE + z, 3);
                        }
                    } else if (out <= 2.4 && (x == 0 || z == 0)) {
                        put(level, chunk, along(POST, x == 0 ? Direction.Axis.Z : Direction.Axis.X), C + x, y, MIDDLE + z);
                    }
                }
            }
            // More light than candles give, or nobody would see the books.
            for (int[] at : new int[][] {{-3, 0}, {3, 0}, {0, -3}, {0, 3}}) {
                light(level, chunk, 15, C + at[0], y - 1, MIDDLE + at[1]);
            }
            for (int step = 0; step < 8; step++) {
                // In front of the gallery, where the reading lamps were.
                double angle = Math.toRadians(45 * step + 22);
                light(level, chunk, 12, C + (int) Math.round(10.6 * Math.cos(angle)), FLOOR + GALLERY - 1, MIDDLE + (int) Math.round(10.6 * Math.sin(angle)));
            }
        }

        /** So that one sees the books upstairs and the sky. */
        private void lightAbove(WorldGenLevel level, BoundingBox chunk) {
            for (int step = 0; step < 12; step++) {
                double angle = Math.toRadians(30 * step + 15);
                int x = C + (int) Math.round(12 * Math.cos(angle));
                int z = MIDDLE + (int) Math.round(12 * Math.sin(angle));
                if (isGallery(x, z) && !isRail(x, z) && !isWayOut(x, GALLERY, z)) {
                    light(level, chunk, 11, x, FLOOR + GALLERY, z);
                }
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                light(level, chunk, 10, C + 6 * side.getStepX(), FLOOR + DOME + 5, MIDDLE + 6 * side.getStepZ());
            }
        }

        private void light(WorldGenLevel level, BoundingBox chunk, int bright, int x, int y, int z) {
            put(level, chunk, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, bright), x, y, z);
        }

        // The way in

        /** Down to a landing with a bookcase of stone at its end, and to the right into the room. Nothing here burns. */
        private void stairs(WorldGenLevel level, BoundingBox chunk) {
            int steps = -FLOOR;
            for (int step = -2; step <= steps; step++) {
                int z = GATE + 2 + step;
                int down = Math.max(0, step);
                mix(level, chunk, WALL, C - 4, -down - 3, z, C + 4, 7 - down, z);
            }
            mix(level, chunk, WALL, C - 4, FLOOR - 2, LANDING - 1, C + 11, FLOOR + 6, LANDING + 7);
            generateAirBox(level, chunk, C - 2, 0, GATE - 1, C + 2, 4, GATE + 2);
            for (int side : new int[] {-3, 3}) {
                for (int step = -1; step <= steps; step++) {
                    put(level, chunk, Blocks.POLISHED_TUFF, C + side, -Math.max(0, step), GATE + 2 + step);
                }
            }
            for (int step = 1; step <= steps; step++) {
                int z = GATE + 2 + step;
                generateAirBox(level, chunk, C - 2, -step, z, C + 2, 4 - step, z);
                for (int x = C - 2; x <= C + 2; x++) {
                    stair(level, chunk, STAIR, BACK, Half.BOTTOM, x, -step, z);
                    stair(level, chunk, STAIR, BACK, Half.TOP, x, 5 - step, z);
                }
                if (step % 3 == 0) {
                    // Candles in niches.
                    for (int side : new int[] {-3, 3}) {
                        put(level, chunk, Blocks.AIR, C + side, 2 - step, z);
                        candles(level, chunk, Blocks.CANDLE, C + side, 2 - step, z, 3);
                    }
                }
            }
        }

        private static boolean isPassage(int x, int z) {
            return x <= C + 9 && (x >= C - 2 && z >= LANDING && z <= LANDING + 4 || x >= C + 5 && z > LANDING + 4 && z <= MIDDLE - 9);
        }

        private void doorway(WorldGenLevel level, BoundingBox chunk) {
            int right = C + 9;
            generateAirBox(level, chunk, C - 2, FLOOR, LANDING, right, FLOOR + 4, LANDING + 4);
            generateAirBox(level, chunk, C + 5, FLOOR, LANDING + 4, right, FLOOR + 4, MIDDLE - 9);
            mix(level, chunk, PAVING, C - 2, FLOOR - 1, LANDING, right, FLOOR - 1, LANDING + 4);
            mix(level, chunk, PAVING, C + 5, FLOOR - 1, LANDING + 4, right, FLOOR - 1, MIDDLE - 10);
            for (int x = C - 3; x <= right + 1; x++) {
                for (int z = LANDING - 1; z < MIDDLE - 9; z++) {
                    boolean isFoot = !isPassage(x, z) && (isPassage(x - 1, z) || isPassage(x + 1, z) || isPassage(x, z - 1) || isPassage(x, z + 1));
                    if (isFoot && !isInside(x, 0, z) && (z >= LANDING || Math.abs(x - C) > 2)) {
                        put(level, chunk, Blocks.POLISHED_TUFF, x, FLOOR, z);
                    }
                }
            }
            hang(level, chunk, Blocks.LANTERN, C + 7, FLOOR + 4, LANDING + 3);
            hang(level, chunk, Blocks.LANTERN, C, FLOOR + 4, LANDING + 3);
            for (int x = C - 2; x <= C + 2; x++) {
                for (int up = 0; up <= 4; up++) {
                    boolean isFrame = Math.abs(x - C) == 2 || up == 0 || up == 4;
                    put(level, chunk, isFrame ? Blocks.POLISHED_TUFF : Blocks.CHISELED_TUFF_BRICKS, x, FLOOR + up, LANDING + 5);
                }
            }
            // The arch into the room. Each corner stone touches the jamb and the lintel.
            for (int z = LANDING + 5; z <= MIDDLE - 11; z++) {
                stair(level, chunk, STAIR, Direction.WEST, Half.TOP, C + 5, FLOOR + 4, z);
                stair(level, chunk, STAIR, Direction.EAST, Half.TOP, right, FLOOR + 4, z);
            }
        }

        /** The moth on the gable, from its feelers down. O are the eyes on its wings. */
        private static final String[] MOTH = {
                "X.....X.X.....X",
                "XXX....B....XXX",
                "XXOXX.XBX.XXOXX",
                ".XXXXXXBXXXXXX.",
                "...XXX.B.XXX..."};

        private void front(WorldGenLevel level, BoundingBox chunk) {
            // Room in front of the gable, whatever the cave is like.
            for (int x = -8; x <= 8; x++) {
                generateAirBox(level, chunk, C + x, 5, GATE - 5, C + x, 11 - Math.max(0, Math.abs(x) - 2) / 2, GATE - 2);
            }
            for (int x = -10; x <= 10; x++) {
                int side = Math.abs(x);
                int top = side <= 8 ? 12 - Math.max(0, side - 2) / 2 : 5;
                for (int y = -1; y <= top; y++) {
                    if (side > 2 || y > 4 || y < 0) {
                        mix(level, chunk, y < 2 ? FOOT : OLD_WALL, C + x, y, GATE - 1);
                        mix(level, chunk, WALL, C + x, y, GATE);
                    }
                }
                // Slabs and stairs along the slope of the gable.
                if (side <= 8 && top + 1 <= ABOVE) {
                    put(level, chunk, Blocks.TUFF_BRICK_SLAB, C + x, top + 1, GATE - 1);
                }
                if (side <= 9) {
                    // The cornice under the moth.
                    stair(level, chunk, STAIR, AHEAD, Half.TOP, C + x, 5, GATE - 2);
                }
            }
            for (int row = 0; row < MOTH.length; row++) {
                for (int i = 0; i < MOTH[row].length(); i++) {
                    char sign = MOTH[row].charAt(i);
                    if (sign != '.') {
                        put(level, chunk, sign == 'B' ? Blocks.POLISHED_DEEPSLATE : sign == 'O' ? Blocks.CONCRETE.purple() : Blocks.CALCITE, C - 7 + i, 10 - row, GATE - 2);
                    }
                }
            }
            for (int side : new int[] {-1, 1}) {
                stair(level, chunk, STAIR, side < 0 ? Direction.WEST : Direction.EAST, Half.TOP, C + side * 2, 4, GATE - 1);
                stair(level, chunk, STAIR, side < 0 ? Direction.WEST : Direction.EAST, Half.TOP, C + side * 2, 4, GATE);
                for (int at : new int[] {4, 8}) {
                    // Half columns: foot, shaft and head all touch the wall, and the head carries the cornice.
                    int x = C + side * at;
                    boolean isBroken = side > 0 && at == 8;
                    fill(level, chunk, Blocks.POLISHED_TUFF, x, -1, GATE - 2, x, 0, GATE - 2);
                    fill(level, chunk, Blocks.CHISELED_TUFF_BRICKS, x, 1, GATE - 2, x, isBroken ? 2 : 4, GATE - 2);
                    stair(level, chunk, STAIR, AHEAD, Half.BOTTOM, x, 0, GATE - 3);
                    if (!isBroken) {
                        stair(level, chunk, STAIR, AHEAD, Half.TOP, x, 4, GATE - 3);
                        put(level, chunk, Blocks.POLISHED_TUFF, x, 5, GATE - 2);
                    }
                }
                put(level, chunk, Blocks.POLISHED_TUFF, C + side * 6, 5, GATE - 2);
                hang(level, chunk, Blocks.LANTERN, C + side * 6, 4, GATE - 2);
            }
        }

        private void yard(WorldGenLevel level, BoundingBox chunk) {
            way(level, chunk, FRONT, TRODDEN, C + 1, 5, C, GATE - 2, 3.6);
            for (int x = C - 3; x <= C + 3; x++) {
                mix(level, chunk, PAVING, x, -1, GATE - 3, x, -1, GATE - 2);
            }
            // The column that fell, in drums.
            for (int[] drum : new int[][] {{7, 18}, {6, 16}, {7, 14}}) {
                lie(level, chunk, FRONT, Blocks.CHISELED_TUFF_BRICKS.defaultBlockState(), C + drum[0], drum[1]);
            }
            lie(level, chunk, FRONT, Blocks.TUFF_BRICK_SLAB.defaultBlockState(), C + 8, 17);
            lie(level, chunk, FRONT, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, BACK), C - 5, 17);
            lie(level, chunk, FRONT, Blocks.CANDLE.defaultBlockState(), C - 6, 17);
        }

        // Its place

        /** How far the place of the librarian reaches at this height above the floor. */
        private static double apse(int up) {
            return up <= 5 ? 4.4 : 4.4 * Math.sqrt(Math.max(0, 1 - Math.pow((up - 5) / 3.6, 2)));
        }

        /** Opposite the door: the desk of the librarian, and over it the cocoon that the moth came out of. */
        private void apse(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 8; x <= C + 8; x++) {
                for (int z = MIDDLE + 11; z <= LENGTH; z++) {
                    double out = Math.hypot(x - C, z - APSE);
                    if (!isHere(chunk, x, z) || out > 4.4 + SHELL + 1) {
                        continue;
                    }
                    for (int up = -1 - SHELL; up <= 9 + SHELL; up++) {
                        if (up >= 0 && out <= apse(up)) {
                            put(level, chunk, Blocks.AIR, x, FLOOR + up, z);
                        } else if (!isInside(x, Math.max(0, up), z) || up < 0) {
                            if (up == 0 || up == GALLERY - 1) {
                                put(level, chunk, up == 0 ? Blocks.POLISHED_TUFF : Blocks.CHISELED_TUFF_BRICKS, x, FLOOR + up, z);
                            } else {
                                mix(level, chunk, up < 0 ? PAVING : WALL, x, FLOOR + up, z);
                            }
                        }
                    }
                }
            }
            fill(level, chunk, Blocks.POLISHED_TUFF, C - 2, FLOOR, APSE + 1, C + 2, FLOOR, APSE + 3);
            for (int x = C - 2; x <= C + 2; x++) {
                stair(level, chunk, STAIR, AHEAD, Half.BOTTOM, x, FLOOR, APSE);
            }
            loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, BACK), Lairs.LOOT, C, FLOOR + 1, APSE + 2);
            for (int side : new int[] {-1, 1}) {
                put(level, chunk, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, BACK), C + side * 2, FLOOR + 1, APSE + 1);
                candles(level, chunk, Blocks.CANDLE, C + side, FLOOR + 1, APSE + 3, 4);
            }
            // Split open in front.
            int[] wide = {0, 1, 1, 1, 0};
            for (int i = 0; i < wide.length; i++) {
                for (int x = -wide[i]; x <= wide[i]; x++) {
                    for (int z = -wide[i]; z <= wide[i]; z++) {
                        boolean isSplit = x == 0 && z <= 0 && i > 0 && i < 4;
                        if (!isSplit && (Math.abs(x) + Math.abs(z) < 2 || i == 2)) {
                            put(level, chunk, i == 4 ? Blocks.COBWEB : Blocks.WOOL.white(), C + x, FLOOR + 4 + i, APSE + 1 + z);
                        }
                    }
                }
            }
            light(level, chunk, 10, C, FLOOR + 3, APSE + 1);
        }

        /** Candles in front of the posts, never in the way, and webs where the shelves are empty. */
        private void traces(WorldGenLevel level, BoundingBox chunk) {
            for (int[] at : POSTS) {
                if (at[0] != 0 && !isWayOut(C + at[0], 0, MIDDLE + at[1])) {
                    candles(level, chunk, Blocks.CANDLE, C + at[0], FLOOR, MIDDLE + at[1], 3);
                }
            }
            put(level, chunk, Blocks.COBWEB, C - 12, FLOOR, MIDDLE + 5);
        }
    }
}
