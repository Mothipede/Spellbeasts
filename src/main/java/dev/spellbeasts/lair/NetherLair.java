package dev.spellbeasts.lair;

import dev.spellbeasts.beast.BeastGroup;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * A horned face of blackstone in the wall of a cave, with its mouth open. One walks in over its tongue, down its throat and round a
 * corner into a hall that is lit red by the lava behind the bars in its walls.
 */
final class NetherLair extends LairDesign {
    private static final StructurePieceType PIECE = Lairs.piece("lair_nether", Piece::new);
    /** Over the sea of lava, and below the bedrock. */
    private static final int LOWEST = 40;
    private static final int HIGHEST = 98;

    NetherLair() {
        super("nether", BeastGroup.NETHER);
    }

    @Override
    protected OptionalInt height(Site site) {
        OptionalInt floor = site.caveFloor(0, 0, LOWEST, HIGHEST, 9);
        return floor.isPresent() && site.leadsIntoRock(floor.getAsInt(), Piece.GATE - Piece.DOOR, 13, Piece.LENGTH - Piece.DOOR) ? floor : OptionalInt.empty();
    }

    /** Most of them end after one or two columns. */
    @Override
    protected int tries() {
        return 40;
    }

    @Override
    public List<LairPiece> pieces(BlockPos door, Direction ahead, Holder<Biome> biome) {
        return List.of(new Piece(door, ahead, biome.is(Biomes.BASALT_DELTAS) ? 2 : biome.is(Biomes.SOUL_SAND_VALLEY) ? 1 : 0));
    }

    static final class Piece extends UndergroundPiece {
        static final int BELOW = 9;
        static final int ABOVE = 22;
        /** The middle, across. */
        private static final int C = 23;
        static final int DOOR = 11;
        /** The wall that the face looks out of. */
        static final int GATE = 25;
        static final int LENGTH = 72;
        /** The way turns to the left here and goes down. */
        private static final int THROAT = 30;
        private static final int HALL = 37;
        private static final int HALL_END = 65;
        private static final int HALF = 13;
        /** The height of one's feet in the hall. */
        private static final int FLOOR = -4;
        /** The highest free block. */
        private static final int CEILING = 7;
        /** The left end of the corridor, across. */
        private static final int TURN = C - 11;

        private static final Hollow FRONT = new Hollow(C, 19, 18, 19, 13, GATE);

        /** Of the land around it, by {@link #land}. */
        private static final Mix[] LAND = {Mix.of(Blocks.NETHERRACK, Blocks.NETHERRACK, Blocks.BLACKSTONE), Mix.of(Blocks.SOUL_SOIL, Blocks.NETHERRACK, Blocks.BASALT),
                Mix.of(Blocks.BLACKSTONE, Blocks.BASALT, Blocks.SMOOTH_BASALT)};
        private static final Mix FACE = Mix.of(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.BLACKSTONE);
        private static final Mix FOOT = Mix.of(Blocks.BLACKSTONE, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.BASALT, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS);
        private static final Mix WALL = Mix.of(Blocks.NETHER_BRICKS, Blocks.CRACKED_NETHER_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_NETHER_BRICKS);
        private static final Mix PAVING = Mix.of(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT);
        private static final Mix TONGUE = Mix.of(Blocks.RED_NETHER_BRICKS, Blocks.NETHER_BRICKS, Blocks.CRACKED_NETHER_BRICKS);
        private static final Block SMOOTH = Blocks.POLISHED_BLACKSTONE;
        private static final Block CHISELED = Blocks.CHISELED_POLISHED_BLACKSTONE;
        private static final Block STAIR = Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS;
        private static final Block SPIKE = Blocks.POLISHED_BLACKSTONE_BRICK_WALL;
        private static final Block COLUMN = Blocks.POLISHED_BASALT;

        /** 0 for netherrack, 1 for the valleys of soul sand and 2 for basalt. */
        private final int land;

        Piece(BlockPos door, Direction ahead, int land) {
            super(PIECE, door, ahead, C, C, BELOW, ABOVE, DOOR, LENGTH - DOOR);
            this.land = land;
        }

        Piece(CompoundTag tag) {
            super(PIECE, tag);
            land = Math.clamp(tag.getIntOr("Land", 0), 0, LAND.length - 1);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putInt("Land", land);
        }

        @Override
        public BlockPos entrance() {
            return new BlockPos(C, 0, DOOR);
        }

        @Override
        public BlockPos home() {
            return new BlockPos(C, FLOOR, 53);
        }

        @Override
        public int homeRadius() {
            return 15;
        }

        @Override
        protected void build(WorldGenLevel level, BoundingBox chunk) {
            hollow(level, chunk, LAND[land], FRONT, BELOW);
            lump(level, chunk, LAND[land], C - 9, -1, GATE + 3, C + 9, 15, GATE + 5);
            lump(level, chunk, LAND[land], TURN - 2, FLOOR - 2, THROAT, C + 6, 6, HALL - 1);
            lump(level, chunk, LAND[land], C - HALF - 4, FLOOR - 2, HALL - 1, C + HALF + 4, CEILING + 2, HALL_END + 4);
            path(level, chunk);
            face(level, chunk);
            horns(level, chunk);
            towers(level, chunk);
            throat(level, chunk);
            hall(level, chunk);
            walls(level, chunk);
            vault(level, chunk);
            columns(level, chunk);
            throne(level, chunk);
            traces(level, chunk);
        }

        // Outside

        private void path(WorldGenLevel level, BoundingBox chunk) {
            way(level, chunk, FRONT, PAVING, C + 3, 5, C, 17, 5);
            way(level, chunk, FRONT, FOOT, C, 15, C, GATE - 1, 9);
            for (int[] at : new int[][] {{-7, 14}, {8, 12}}) {
                // Pillars along it, broken off at different heights.
                mix(level, chunk, FOOT, C + at[0], 0, at[1], C + at[0], at[0] < 0 ? 3 : 1, at[1]);
                fire(level, chunk, CHISELED, false, C + at[0], at[0] < 0 ? 4 : 2, at[1]);
                ledge(level, chunk, STAIR, Half.BOTTOM, false, 0, C + at[0] - 1, at[1] - 1, C + at[0] + 1, at[1] + 1);
            }
            for (int[] at : new int[][] {{6, 15, 9}}) {
                lie(level, chunk, FRONT, skull(Blocks.WITHER_SKELETON_SKULL, at[2]), C + at[0], at[1]);
            }
            lie(level, chunk, FRONT, along(Blocks.BONE_BLOCK, Direction.Axis.X), C + 7, 16);
            lie(level, chunk, FRONT, along(Blocks.BONE_BLOCK, Direction.Axis.Z), C - 8, 17);
        }

        /** How wide the face is at this height, to one side. */
        private static final int[] WIDTH = {5, 5, 6, 6, 7, 7, 8, 8, 8, 8, 8, 8, 7, 6, 4};

        /** How far it stands out of the wall here. Less than 0 are holes. */
        private static int out(int side, int y) {
            int half = WIDTH[y];
            if (y >= 8 && y <= 10 && side >= 3 && side <= 6 && !(side == 3 && y == 10) && !(side == 6 && y == 8)) {
                return -2;
            }
            if (y >= 7 && y <= 8 && side == 1 || y == 8 && side == 0) {
                return -1;
            }
            // The brow comes down towards the nose, so it looks angry.
            int brow = side <= 2 ? 10 : side <= 4 ? 11 : 12;
            if (side <= 7 && (y == brow || y == brow + 1)) {
                return 4;
            }
            if (y >= 9 && y <= 10 && side <= 1) {
                return 3;
            }
            if (y >= 6 && y <= 7 && side >= 3 && side <= 7) {
                return 3;
            }
            if (y >= 5 && y <= 6 && side <= 4) {
                return 3;
            }
            return side == half ? 1 : 2;
        }

        private void face(WorldGenLevel level, BoundingBox chunk) {
            for (int y = 0; y < WIDTH.length; y++) {
                for (int side = -WIDTH[y]; side <= WIDTH[y]; side++) {
                    int across = Math.abs(side);
                    int out = out(across, y);
                    for (int z = GATE + 3; z >= GATE - out; z--) {
                        boolean isFront = z == GATE - out;
                        boolean isSmooth = isFront && out >= 3 && y >= 5;
                        if (isSmooth) {
                            put(level, chunk, chance(side, y, 1, 14) == 0 ? Blocks.GILDED_BLACKSTONE : SMOOTH, C + side, y, z);
                        } else {
                            mix(level, chunk, y < 5 ? FOOT : FACE, C + side, y, z);
                        }
                    }
                    if (out < 0) {
                        generateAirBox(level, chunk, C + side, y, GATE - 3, C + side, y, GATE - out - 1);
                        put(level, chunk, out == -2 ? Blocks.SHROOMLIGHT : Blocks.CONCRETE.black(), C + side, y, GATE - out);
                    }
                }
            }
            // Sharp edges to the brow and the cheekbones.
            for (int side : new int[] {-1, 1}) {
                for (int across = 0; across <= 7; across++) {
                    int brow = across <= 2 ? 10 : across <= 4 ? 11 : 12;
                    stair(level, chunk, STAIR, AHEAD, Half.TOP, C + side * across, brow, GATE - 4);
                    stair(level, chunk, STAIR, AHEAD, Half.BOTTOM, C + side * across, brow + 1, GATE - 4);
                }
                for (int across = 3; across <= 7; across++) {
                    stair(level, chunk, STAIR, AHEAD, Half.BOTTOM, C + side * across, 7, GATE - 3);
                }
                // A slit in the middle of each eye.
                put(level, chunk, SMOOTH, C + side * 5, 9, GATE + 1);
            }
            mouth(level, chunk);
        }

        private void mouth(WorldGenLevel level, BoundingBox chunk) {
            generateAirBox(level, chunk, C - 2, 0, GATE - 3, C + 2, 4, GATE + 3);
            mix(level, chunk, FOOT, C - 4, -2, GATE, C + 4, -1, GATE + 3);
            // The lower jaw lies on the ground.
            for (int z = GATE - 7; z < GATE; z++) {
                int half = z < GATE - 5 ? 3 : 4;
                mix(level, chunk, FOOT, C - half, -1, z, C + half, -1, z);
                for (int side : new int[] {-1, 1}) {
                    put(level, chunk, SMOOTH, C + side * half, 0, z);
                    if (Math.floorMod(z, 2) == 0) {
                        put(level, chunk, Blocks.BONE_BLOCK, C + side * half, 1, z);
                        if (z >= GATE - 5) {
                            put(level, chunk, Blocks.QUARTZ_SLAB, C + side * half, 2, z);
                        }
                    }
                }
            }
            mix(level, chunk, TONGUE, C - 1, -1, GATE - 8, C + 1, -1, GATE + 4);
            // Fangs, two long ones and short ones between them.
            for (int side : new int[] {-2, 2}) {
                fill(level, chunk, Blocks.BONE_BLOCK, C + side, 3, GATE - 3, C + side, 4, GATE - 3);
                put(level, chunk, Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(
                        BlockStateProperties.VERTICAL_DIRECTION, Direction.DOWN), C + side, 2, GATE - 3);
            }
            put(level, chunk, Blocks.BONE_BLOCK, C, 4, GATE - 3);
            stair(level, chunk, Blocks.QUARTZ_STAIRS, AHEAD, Half.TOP, C - 1, 4, GATE - 3);
            stair(level, chunk, Blocks.QUARTZ_STAIRS, AHEAD, Half.TOP, C + 1, 4, GATE - 3);
        }

        /** They sweep out from the temples and up again. The tip of the right one has broken off. */
        private void horns(WorldGenLevel level, BoundingBox chunk) {
            double[][] points = {{7, 11.5, 0}, {9.5, 11.5, -1}, {11.5, 12.8, -2}, {12.6, 15, -2.6}, {12.2, 17.5, -3}};
            for (int side : new int[] {-1, 1}) {
                double end = side < 0 ? 4 : 2.9;
                for (double t = 0; t <= end; t += 0.05) {
                    int i = Math.min((int) t, 3);
                    double part = t - i;
                    double x = Mth.lerp(part, points[i][0], points[i + 1][0]);
                    double y = Mth.lerp(part, points[i][1], points[i + 1][1]);
                    double z = GATE - 1 + Mth.lerp(part, points[i][2], points[i + 1][2]);
                    double thick = 1.5 - 0.28 * t;
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dy = -1; dy <= 1; dy++) {
                            for (int dz = -1; dz <= 1; dz++) {
                                int blockX = (int) Math.round(x) + dx;
                                int blockY = (int) Math.round(y) + dy;
                                int blockZ = (int) Math.round(z) + dz;
                                if (Math.hypot(Math.hypot(blockX - x, blockY - y), blockZ - z) <= thick) {
                                    Block block = blockX < 10 ? SMOOTH : Blocks.BONE_BLOCK;
                                    if (block == SMOOTH) {
                                        put(level, chunk, block, C + side * blockX, blockY, blockZ);
                                    } else {
                                        put(level, chunk, along(block, t > 1.7 ? Direction.Axis.Y : Direction.Axis.X), C + side * blockX, blockY, blockZ);
                                    }
                                }
                            }
                        }
                    }
                }
            }
            for (int[] at : new int[][] {{-11, 7}, {10, 8}, {-9, 9}}) {
                chain(level, chunk, C + at[0], 11, at[1], GATE - 3);
                hang(level, chunk, Blocks.LANTERN, C + at[0], at[1] - 1, GATE - 3);
            }
        }

        /** On both sides, half in the rock, with spikes on them. */
        private void towers(WorldGenLevel level, BoundingBox chunk) {
            for (int side : new int[] {-1, 1}) {
                int top = side < 0 ? 7 : 4;
                int x0 = side < 0 ? C - 14 : C + 11;
                for (int x = x0; x <= x0 + 3; x++) {
                    for (int z = GATE - 4; z <= GATE; z++) {
                        int height = top - (side > 0 ? chance(x, 1, z, 3) : 0);
                        mix(level, chunk, FOOT, x, -2, z, x, Math.min(2, height), z);
                        mix(level, chunk, FACE, x, 3, z, x, height, z);
                    }
                }
                ledge(level, chunk, STAIR, Half.BOTTOM, false, 0, x0 - 1, GATE - 5, x0 + 4, GATE + 1);
                if (side < 0) {
                    ledge(level, chunk, STAIR, Half.TOP, false, top, x0 - 1, GATE - 5, x0 + 4, GATE + 1);
                    for (int[] at : new int[][] {{0, GATE - 4}, {3, GATE - 4}, {0, GATE - 1}, {3, GATE - 1}}) {
                        put(level, chunk, SMOOTH, x0 + at[0], top + 1, at[1]);
                        put(level, chunk, SPIKE, x0 + at[0], top + 2, at[1]);
                    }
                }
                // A window with fire behind it.
                for (int x = x0 + 1; x <= x0 + 2; x++) {
                    put(level, chunk, Blocks.IRON_BARS, x, 2, GATE - 4);
                    put(level, chunk, Blocks.SHROOMLIGHT, x, 2, GATE - 3);
                }
            }
        }

        // The way in

        private void throat(WorldGenLevel level, BoundingBox chunk) {
            mix(level, chunk, FACE, C - 4, -2, GATE + 3, C + 4, 5, THROAT + 5);
            mix(level, chunk, FACE, TURN - 1, FLOOR - 1, THROAT - 1, C + 4, 5, HALL - 1);
            generateAirBox(level, chunk, C - 2, 0, GATE, C + 2, 4, THROAT + 3);
            mix(level, chunk, TONGUE, C - 1, -1, GATE, C + 1, -1, THROAT + 1);
            // Ribs along it.
            for (int z = GATE + 1; z < THROAT; z += 2) {
                for (int side : new int[] {-1, 1}) {
                    put(level, chunk, Blocks.AIR, C + side * 3, 1, z + 1);
                    put(level, chunk, Blocks.AIR, C + side * 3, 2, z + 1);
                    beam(level, chunk, COLUMN, Direction.Axis.Y, C + side * 3, 0, z, C + side * 3, 4, z);
                    stair(level, chunk, STAIR, side < 0 ? Direction.WEST : Direction.EAST, Half.TOP, C + side * 2, 4, z);
                }
            }
            // Lava behind bars where it turns.
            for (int x = C - 1; x <= C + 1; x++) {
                for (int y = 1; y <= 3; y++) {
                    put(level, chunk, Blocks.IRON_BARS, x, y, THROAT + 4);
                    put(level, chunk, Blocks.LAVA, x, y, THROAT + 5);
                }
            }
            // Down to the left, five steps ahead of the hall.
            for (int x = TURN; x < C - 2; x++) {
                int step = Math.min(-FLOOR, C - 2 - x);
                generateAirBox(level, chunk, x, -step, THROAT, x, step > 3 ? 1 : 4 - step + 1, THROAT + 3);
                for (int z = THROAT; z <= THROAT + 3; z++) {
                    if (x >= C - 2 + FLOOR) {
                        stair(level, chunk, STAIR, Direction.EAST, Half.BOTTOM, x, -step, z);
                    } else {
                        mix(level, chunk, PAVING, x, FLOOR - 1, z);
                    }
                }
            }
            hang(level, chunk, Blocks.LANTERN, TURN, 1, THROAT);
            // Into the hall.
            generateAirBox(level, chunk, TURN, FLOOR, THROAT + 4, TURN + 3, FLOOR + 4, HALL - 1);
            mix(level, chunk, PAVING, TURN, FLOOR - 1, THROAT + 4, TURN + 3, FLOOR - 1, HALL - 1);
        }

        // The hall

        private void hall(WorldGenLevel level, BoundingBox chunk) {
            int left = C - HALF;
            int right = C + HALF;
            for (int x = left - 4; x <= right + 4; x++) {
                for (int z = HALL - 1; z <= HALL_END + 4; z++) {
                    if (!isHere(chunk, x, z)) {
                        continue;
                    }
                    boolean isInside = x >= left && x <= right && z >= HALL && z <= HALL_END;
                    if (z == HALL - 1 && x >= TURN && x <= TURN + 3) {
                        mix(level, chunk, WALL, x, FLOOR + 5, z, x, CEILING + 2, z);
                        continue;
                    }
                    mix(level, chunk, WALL, x, FLOOR - 2, z, x, isInside ? FLOOR - 1 : CEILING + 2, z);
                    if (isInside) {
                        generateAirBox(level, chunk, x, FLOOR, z, x, CEILING, z);
                        mix(level, chunk, WALL, x, CEILING + 1, z, x, CEILING + 2, z);
                        floor(level, chunk, x, z);
                    }
                }
            }
        }

        /** A worn strip of red down the middle, and soul sand that has come through the paving. */
        private void floor(WorldGenLevel level, BoundingBox chunk, int x, int z) {
            for (int[] island : new int[][] {{-5, 46, 3}, {7, 51, 3}, {-8, 58, 3}, {4, 60, 2}}) {
                double away = Math.hypot(x - C - island[0], z - island[1]) + 0.5 * chance(x, 1, z, 3);
                if (away <= island[2]) {
                    put(level, chunk, away < island[2] - 1.6 ? Blocks.SOUL_SAND : Blocks.SOUL_SOIL, x, FLOOR - 1, z);
                    return;
                }
            }
            int side = Math.abs(x - C);
            if (side <= 1 && chance(x, 2, z, 6) > 0) {
                mix(level, chunk, TONGUE, x, FLOOR - 1, z);
            } else if (side == 2) {
                put(level, chunk, chance(x, 3, z, 4) == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : SMOOTH, x, FLOOR - 1, z);
            } else {
                mix(level, chunk, PAVING, x, FLOOR - 1, z);
            }
        }

        /** Between every two pilasters of the long walls a window, with lava behind it. */
        private void walls(WorldGenLevel level, BoundingBox chunk) {
            for (int side : new int[] {-1, 1}) {
                int wall = C + side * (HALF + 1);
                Direction out = side < 0 ? Direction.WEST : Direction.EAST;
                for (int z = HALL; z <= HALL_END; z++) {
                    int along = (z - HALL + 2) % 6;
                    if (along == 0) {
                        continue;
                    }
                    if (along == 2 || along == 5 || along == 1) {
                        // The edges of the window and the pilaster.
                        mix(level, chunk, FACE, wall, FLOOR, z, wall, CEILING, z);
                    }
                }
                for (int middle = HALL + 5; middle < HALL_END; middle += 6) {
                    for (int z = middle - 1; z <= middle + 1; z++) {
                        for (int y = FLOOR + 1; y <= FLOOR + 5; y++) {
                            if (y == FLOOR + 5 && z != middle) {
                                continue;
                            }
                            put(level, chunk, Blocks.IRON_BARS, wall, y, z);
                            put(level, chunk, Blocks.LAVA, wall + side, y, z);
                        }
                        put(level, chunk, CHISELED, wall, FLOOR, z);
                    }
                    for (int z : new int[] {middle - 2, middle + 2}) {
                        fill(level, chunk, SMOOTH, wall, FLOOR, z, wall, FLOOR + 5, z);
                    }
                    put(level, chunk, CHISELED, wall, FLOOR + 6, middle);
                }
                for (int z = HALL + 2; z < HALL_END; z += 6) {
                    // Pilasters.
                    int x = wall - side;
                    beam(level, chunk, COLUMN, Direction.Axis.Y, x, FLOOR, z, x, CEILING - 1, z);
                    put(level, chunk, SMOOTH, x, FLOOR, z);
                    put(level, chunk, CHISELED, x, FLOOR + 3, z);
                    stair(level, chunk, STAIR, out, Half.BOTTOM, x - side, FLOOR, z);
                }
            }
            // The wall with the way in has two windows and a row of pillars as well.
            for (int middle : new int[] {C - 2, C + 7}) {
                for (int x = middle - 1; x <= middle + 1; x++) {
                    for (int y = FLOOR + 1; y <= (x == middle ? FLOOR + 5 : FLOOR + 4); y++) {
                        put(level, chunk, Blocks.IRON_BARS, x, y, HALL - 1);
                        put(level, chunk, Blocks.LAVA, x, y, HALL - 2);
                    }
                    put(level, chunk, CHISELED, x, FLOOR, HALL - 1);
                }
                for (int x : new int[] {middle - 3, middle + 3}) {
                    beam(level, chunk, COLUMN, Direction.Axis.Y, x, FLOOR, HALL, x, CEILING - 1, HALL);
                    put(level, chunk, SMOOTH, x, FLOOR, HALL);
                    put(level, chunk, CHISELED, x, FLOOR + 3, HALL);
                }
            }
            ledge(level, chunk, Blocks.NETHER_BRICK_STAIRS, Half.TOP, true, CEILING, C - HALF, HALL, C + HALF, HALL_END);
        }

        /** Ribs from wall to wall over the pilasters, with chains between them. */
        private void vault(WorldGenLevel level, BoundingBox chunk) {
            for (int z = HALL + 2; z < HALL_END; z += 6) {
                for (int x = C - HALF; x <= C + HALF; x++) {
                    put(level, chunk, along(COLUMN, Direction.Axis.X), x, CEILING, z);
                }
                for (int side : new int[] {-1, 1}) {
                    Direction out = side < 0 ? Direction.WEST : Direction.EAST;
                    fill(level, chunk, SMOOTH, C + side * (HALF - 1), CEILING - 1, z, C + side * (HALF - 1), CEILING - 1, z);
                    stair(level, chunk, STAIR, out, Half.TOP, C + side * (HALF - 1), CEILING - 2, z);
                    stair(level, chunk, STAIR, out, Half.TOP, C + side * (HALF - 2), CEILING - 1, z);
                }
            }
            for (int[] at : new int[][] {{5, 45, 4}, {-5, 57, 4}, {-10, 51, 2}, {2, 51, 2}, {-5, 45, 4}, {5, 57, 4}, {9, 39, 4}}) {
                chain(level, chunk, C + at[0], CEILING - 1, CEILING - at[2], at[1]);
            }
            // Fire baskets, and one with somebody in it.
            for (int[] at : new int[][] {{5, 45}, {-5, 57}, {-5, 45}, {5, 57}, {9, 39}}) {
                int y = CEILING - 5;
                put(level, chunk, SMOOTH, C + at[0], y, at[1]);
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    int x = C + at[0] + side.getStepX();
                    int z = at[1] - side.getStepZ();
                    stair(level, chunk, STAIR, side.getOpposite(), Half.BOTTOM, x, y, z);
                    fill(level, chunk, Blocks.IRON_BARS, x, y - 2, z, x, y - 1, z);
                    stair(level, chunk, STAIR, side.getOpposite(), Half.TOP, x, y - 3, z);
                }
                put(level, chunk, SMOOTH, C + at[0], y - 3, at[1]);
                put(level, chunk, at[0] == 9 ? skull(Blocks.WITHER_SKELETON_SKULL, 5) : Blocks.SHROOMLIGHT.defaultBlockState(), C + at[0], y - 2, at[1]);
            }
        }

        private void columns(WorldGenLevel level, BoundingBox chunk) {
            for (int[] at : new int[][] {{-8, 45, 11}, {8, 45, 2}, {-8, 57, 1}, {8, 57, 11}}) {
                int x = C + at[0];
                int z = at[1];
                boolean isWhole = at[2] > 10;
                beam(level, chunk, COLUMN, Direction.Axis.Y, x, FLOOR, z, x, isWhole ? CEILING : FLOOR + at[2], z);
                ledge(level, chunk, STAIR, Half.BOTTOM, false, FLOOR, x - 1, z - 1, x + 1, z + 1);
                if (isWhole) {
                    put(level, chunk, CHISELED, x, FLOOR + 3, z);
                    ledge(level, chunk, STAIR, Half.TOP, false, CEILING - 1, x - 1, z - 1, x + 1, z + 1);
                } else {
                    put(level, chunk, Blocks.POLISHED_BLACKSTONE_SLAB, x, FLOOR + at[2] + 1, z);
                }
            }
            // The upper half of the one on the right, where it fell.
            beam(level, chunk, COLUMN, Direction.Axis.Z, C + 9, FLOOR, 48, C + 9, FLOOR, 50);
            beam(level, chunk, COLUMN, Direction.Axis.X, C - 11, FLOOR, 55, C - 10, FLOOR, 55);
        }

        /** Two steps up, under a smaller face with the same horns, with fire on both sides. */
        private void throne(WorldGenLevel level, BoundingBox chunk) {
            int front = HALL_END - 4;
            fill(level, chunk, SMOOTH, C - 6, FLOOR, front + 1, C + 6, FLOOR, HALL_END);
            for (int x = C - 6; x <= C + 6; x++) {
                stair(level, chunk, STAIR, AHEAD, Half.BOTTOM, x, FLOOR, front);
            }
            mix(level, chunk, TONGUE, C - 1, FLOOR, front + 1, C + 1, FLOOR, HALL_END);
            // Lava runs down behind bars on both sides of the seat.
            for (int side : new int[] {-1, 1}) {
                for (int across = 4; across <= 5; across++) {
                    for (int y = FLOOR + 1; y <= FLOOR + 6; y++) {
                        put(level, chunk, Blocks.IRON_BARS, C + side * across, y, HALL_END + 1);
                        put(level, chunk, Blocks.LAVA, C + side * across, y, HALL_END + 2);
                    }
                }
                for (int across : new int[] {3, 6}) {
                    beam(level, chunk, COLUMN, Direction.Axis.Y, C + side * across, FLOOR + 1, HALL_END, C + side * across, CEILING - 1, HALL_END);
                    put(level, chunk, CHISELED, C + side * across, FLOOR + 1, HALL_END);
                }
                // A fire bowl.
                fire(level, chunk, SPIKE, false, C + side * 5, FLOOR + 1, front + 1);
            }
            mix(level, chunk, FACE, C - 2, FLOOR + 1, HALL_END, C + 2, CEILING - 1, HALL_END);
            for (int side : new int[] {-1, 1}) {
                put(level, chunk, Blocks.SHROOMLIGHT, C + side, FLOOR + 5, HALL_END);
                stair(level, chunk, STAIR, AHEAD, Half.TOP, C + side, FLOOR + 6, HALL_END - 1);
                stair(level, chunk, STAIR, side < 0 ? Direction.EAST : Direction.WEST, Half.BOTTOM, C + side * 2, FLOOR + 6, HALL_END - 1);
                put(level, chunk, along(Blocks.BONE_BLOCK, Direction.Axis.X), C + side * 3, FLOOR + 7, HALL_END - 1);
                put(level, chunk, along(Blocks.BONE_BLOCK, Direction.Axis.X), C + side * 4, FLOOR + 7, HALL_END - 1);
                put(level, chunk, along(Blocks.BONE_BLOCK, Direction.Axis.Y), C + side * 5, FLOOR + 8, HALL_END - 1);
                put(level, chunk, along(Blocks.BONE_BLOCK, Direction.Axis.Y), C + side * 5, FLOOR + 9, HALL_END - 1);
                put(level, chunk, Blocks.BONE_BLOCK, C + side, FLOOR + 3, HALL_END);
                // The arms of the seat.
                stair(level, chunk, Blocks.NETHER_BRICK_STAIRS, side < 0 ? Direction.EAST : Direction.WEST, Half.BOTTOM, C + side * 2, FLOOR + 1, HALL_END - 1);
            }
            put(level, chunk, SMOOTH, C, FLOOR + 6, HALL_END - 1);
            put(level, chunk, SMOOTH, C, FLOOR + 5, HALL_END - 1);
            put(level, chunk, Blocks.CONCRETE.black(), C, FLOOR + 3, HALL_END);
            loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, BACK), Lairs.LOOT, C, FLOOR + 1, HALL_END - 1);
        }

        private void traces(WorldGenLevel level, BoundingBox chunk) {
            put(level, chunk, skull(Blocks.SKELETON_SKULL, 6), C + 11, FLOOR, 60);
            put(level, chunk, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB, C + 10, FLOOR, 47);
            put(level, chunk, Blocks.BLACKSTONE_SLAB, C - 6, FLOOR, 41);
        }
    }
}
