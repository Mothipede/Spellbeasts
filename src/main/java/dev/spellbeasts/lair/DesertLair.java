package dev.spellbeasts.lair;

import dev.spellbeasts.beast.BeastGroup;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * The skeleton of something huge, half in the sand. Past the skull and in under the ribs one comes to the stairs of a buried
 * temple. They end at a wall; the hall is round the corner, with a beam of light on the altar and the desert coming in through a
 * broken corner of the roof.
 */
final class DesertLair extends LairDesign {
    /** Here and not in the piece, because this class is loaded while the game starts, and later it is too late. */
    private static final StructurePieceType PIECE = Lairs.piece("lair_desert", Piece::new);

    DesertLair() {
        super("desert", BeastGroup.DESERT);
    }

    @Override
    protected OptionalInt height(Site site) {
        return site.level(-11, -Piece.STAIRS, 11, Piece.LENGTH - Piece.STAIRS, 5);
    }

    @Override
    protected int tries() {
        return 8;
    }

    @Override
    public List<LairPiece> pieces(BlockPos door, Direction ahead, Holder<Biome> biome) {
        return List.of(new Piece(door, ahead, biome.is(BiomeTags.IS_BADLANDS)));
    }

    /** What it is built of. Everything has the colour of the land around it, and one colour stands out: green copper. */
    private record Stone(LairPiece.Mix wall, LairPiece.Mix foot, LairPiece.Mix trodden, Block cut, Block chiseled, Block smooth, Block stairs, Block slab,
                         Block post, Block sand) {
        static final Stone YELLOW = new Stone(LairPiece.Mix.of(Blocks.SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE),
                LairPiece.Mix.of(Blocks.CUT_SANDSTONE, Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE),
                LairPiece.Mix.of(Blocks.SMOOTH_SANDSTONE, Blocks.SAND, Blocks.CUT_SANDSTONE, Blocks.SANDSTONE),
                Blocks.CUT_SANDSTONE, Blocks.CHISELED_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE_STAIRS, Blocks.SANDSTONE_SLAB,
                Blocks.SANDSTONE_WALL, Blocks.SAND);
        static final Stone RED = new Stone(LairPiece.Mix.of(Blocks.RED_SANDSTONE, Blocks.CUT_RED_SANDSTONE, Blocks.SMOOTH_RED_SANDSTONE, Blocks.TERRACOTTA),
                LairPiece.Mix.of(Blocks.CUT_RED_SANDSTONE, Blocks.TERRACOTTA, Blocks.RED_SANDSTONE, Blocks.TERRACOTTA),
                LairPiece.Mix.of(Blocks.SMOOTH_RED_SANDSTONE, Blocks.RED_SAND, Blocks.CUT_RED_SANDSTONE, Blocks.TERRACOTTA),
                Blocks.CUT_RED_SANDSTONE, Blocks.CHISELED_RED_SANDSTONE, Blocks.SMOOTH_RED_SANDSTONE, Blocks.RED_SANDSTONE_STAIRS, Blocks.RED_SANDSTONE_SLAB,
                Blocks.RED_SANDSTONE_WALL, Blocks.RED_SAND);
    }

    static final class Piece extends LairPiece {
        /** The middle, across. */
        private static final int C = 14;
        /** Where the stairs begin, and the door is. */
        private static final int STAIRS = 18;
        private static final int LENGTH = 62;
        private static final int STEPS = 13;
        /** From here on the stairs have a roof. */
        private static final int GATE = STAIRS + 6;
        /** The height of one's feet down there. */
        private static final int FLOOR = -STEPS;
        private static final int LANDING = STAIRS + STEPS;
        private static final int HALL = 39;
        private static final int HALL_END = 59;
        private static final int HALL_LEFT = 4;
        private static final int HALL_RIGHT = 24;
        private static final int CEILING = FLOOR + 8;
        /** Height of the backbone at some places along the way. */
        private static final int[][] SPINE = {{10, 5}, {14, 8}, {20, 11}, {27, 13}, {36, 12}, {44, 9}, {50, 5}, {56, 1}, {61, -1}};

        private final boolean isRed;
        private final Stone stone;

        Piece(BlockPos door, Direction ahead, boolean isRed) {
            super(PIECE, door, ahead, C, C, STEPS + 4, 18, STAIRS, LENGTH - STAIRS);
            this.isRed = isRed;
            stone = isRed ? Stone.RED : Stone.YELLOW;
        }

        Piece(CompoundTag tag) {
            super(PIECE, tag);
            isRed = tag.getBooleanOr("Red", false);
            stone = isRed ? Stone.RED : Stone.YELLOW;
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putBoolean("Red", isRed);
        }

        @Override
        public BlockPos entrance() {
            return new BlockPos(C, 0, STAIRS - 2);
        }

        @Override
        public BlockPos home() {
            return new BlockPos(C, FLOOR, 50);
        }

        @Override
        public int homeRadius() {
            return 14;
        }

        @Override
        protected void build(WorldGenLevel level, BoundingBox chunk) {
            dunes(level, chunk);
            path(level, chunk, stone.trodden, 1, 1, 7, 9, 2.6);
            path(level, chunk, stone.trodden, 7, 9, C, STAIRS - 1, 3.2);
            masonry(level, chunk);
            stairs(level, chunk);
            landing(level, chunk);
            hall(level, chunk);
            well(level, chunk);
            gate(level, chunk);
            backbone(level, chunk);
            ribs(level, chunk);
            skull(level, chunk);
            camp(level, chunk);
        }

        // The land

        /** Moves the sand off the stairs and the well, and heaps it over the roof of the hall. */
        private void dunes(WorldGenLevel level, BoundingBox chunk) {
            for (int x = 0; x <= 2 * C; x++) {
                for (int z = 0; z <= LENGTH; z++) {
                    int ground = ground(x, z);
                    if (ground == ELSEWHERE) {
                        continue;
                    }
                    int away = Math.min(away(x, z, C - 3, STAIRS - 3, C + 3, GATE + 1), Math.min(away(x, z, C - 2, 55, C + 2, 59), away(x, z, C - 4, 0, C + 4, 12)));
                    int highest = Math.max(0, away - 1);
                    for (int y = highest; y < ground; y++) {
                        put(level, chunk, Blocks.AIR, x, y, z);
                    }
                    // Low, uneven hills over the roof of the hall and around the skull. A little higher than the roof everywhere.
                    double wave = 0.8 * Math.sin(x * 0.55 + z * 0.2) + 0.7 * Math.sin(z * 0.42 - x * 0.25 + 1);
                    int overHall = away(x, z, HALL_LEFT, LANDING, HALL_RIGHT, HALL_END);
                    int overSkull = away(x, z, C - 3, 1, C + 3, 12);
                    double least = Math.max(overHall < 3 ? Math.max(-3, -2 + wave) : -2 + wave - 0.7 * (overHall - 2), overSkull < 2 ? 0 : wave / 2 - 0.6 * overSkull);
                    if (away <= 3) {
                        least = Math.max(least, -away);
                    }
                    // Of whatever lies here already, so that it doesn't show where the heap ends.
                    BlockState top = getBlock(level, x, ground - 1, z, chunk);
                    BlockState heap = top.isSolid() && !top.is(Blocks.BEDROCK) ? top : stone.sand.defaultBlockState();
                    for (int y = Math.max(ground, CEILING); y < Math.min(0, Math.round(least)); y++) {
                        put(level, chunk, heap, x, y, z);
                    }
                }
            }
        }

        /** Steps from this place to the rectangle. */
        private static int away(int x, int z, int x0, int z0, int x1, int z1) {
            int across = Math.max(0, Math.max(x0 - x, x - x1));
            int along = Math.max(0, Math.max(z0 - z, z - z1));
            return (int) Math.round(Math.hypot(across, along));
        }

        // The temple

        /** All the walls as solid blocks, which the rooms are then cut out of. */
        private void masonry(WorldGenLevel level, BoundingBox chunk) {
            for (int step = 0; step < STEPS; step++) {
                int z = STAIRS + step;
                mix(level, chunk, stone.wall, C - 3, -3 - step, z, C + 3, z < GATE ? -1 : Math.min(-1, 4 - step), z);
            }
            mix(level, chunk, stone.wall, C - 3, FLOOR - 2, LANDING - 1, HALL_RIGHT - 1, FLOOR + 5, HALL - 1);
            mix(level, chunk, stone.wall, HALL_LEFT - 2, FLOOR - 2, HALL - 2, HALL_RIGHT + 2, CEILING + 1, HALL_END + 2);
        }

        private void stairs(WorldGenLevel level, BoundingBox chunk) {
            for (int step = 0; step < STEPS; step++) {
                int z = STAIRS + step;
                generateAirBox(level, chunk, C - 2, -step, z, C + 2, z < GATE ? 0 : 3 - step, z);
                for (int x = C - 2; x <= C + 2; x++) {
                    boolean isBuried = chance(x / 2, 3, z, 9) == 0 || Math.abs(x - C) == 2 && chance(x, 4, z, 3) == 0;
                    if (isBuried) {
                        put(level, chunk, stone.sand, x, -1 - step, z);
                    } else {
                        stair(level, chunk, stone.stairs, BACK, Half.BOTTOM, x, -1 - step, z);
                    }
                }
                // A step in the ceiling as well.
                if (z > GATE && step < STEPS) {
                    for (int x = C - 2; x <= C + 2; x++) {
                        stair(level, chunk, stone.stairs, BACK, Half.TOP, x, 4 - step, z);
                    }
                }
            }
            // A band of darker stone along both walls, broken here and there.
            for (int step = 0; step < STEPS; step++) {
                for (int side : new int[] {-3, 3}) {
                    if (chance(C + side, 5, STAIRS + step, 6) > 0) {
                        put(level, chunk, step % 4 == 2 ? stone.chiseled : stone.cut, C + side, 1 - step, STAIRS + step);
                    }
                }
            }
        }

        /** The stairs end at a wall with a picture of what lived here. The way on is to the right, and then left. */
        private void landing(WorldGenLevel level, BoundingBox chunk) {
            generateAirBox(level, chunk, C - 2, FLOOR, LANDING, HALL_RIGHT - 2, FLOOR + 3, HALL - 4);
            generateAirBox(level, chunk, HALL_RIGHT - 6, FLOOR, HALL - 3, HALL_RIGHT - 2, FLOOR + 3, HALL - 1);
            floor(level, chunk, C - 2, LANDING, HALL_RIGHT - 2, HALL - 4);
            floor(level, chunk, HALL_RIGHT - 6, HALL - 3, HALL_RIGHT - 2, HALL - 1);
            int wall = HALL - 3;
            for (int x = C - 2; x <= C + 2; x++) {
                put(level, chunk, Math.abs(x - C) == 2 ? stone.cut : stone.chiseled, x, FLOOR + 1, wall);
                put(level, chunk, x == C ? stone.chiseled : stone.smooth, x, FLOOR + 2, wall);
            }
            put(level, chunk, copper(), C - 1, FLOOR + 2, wall);
            put(level, chunk, copper(), C + 1, FLOOR + 2, wall);
            hang(level, chunk, C - 2, FLOOR + 3, LANDING + 1);
            // The doorway into the hall.
            for (int x : new int[] {HALL_RIGHT - 6, HALL_RIGHT - 2}) {
                fill(level, chunk, stone.cut, x, FLOOR, HALL - 2, x, FLOOR + 2, HALL - 2);
                put(level, chunk, stone.chiseled, x, FLOOR + 3, HALL - 2);
            }
            skullOn(level, chunk, HALL_RIGHT - 2, FLOOR, LANDING, 3);
            put(level, chunk, Blocks.COBWEB, HALL_RIGHT - 2, FLOOR + 3, LANDING);
            put(level, chunk, Blocks.DECORATED_POT, HALL_RIGHT - 2, FLOOR, LANDING + 1);
        }

        private void floor(WorldGenLevel level, BoundingBox chunk, int x0, int z0, int x1, int z1) {
            mix(level, chunk, stone.trodden, x0, FLOOR - 1, z0, x1, FLOOR - 1, z1);
        }

        private void hall(WorldGenLevel level, BoundingBox chunk) {
            generateAirBox(level, chunk, HALL_LEFT, FLOOR, HALL, HALL_RIGHT, CEILING - 1, HALL_END);
            floor(level, chunk, HALL_LEFT, HALL, HALL_RIGHT, HALL_END);
            walls(level, chunk);
            ledge(level, chunk, stone.stairs, Half.TOP, true, CEILING - 1, HALL_LEFT, HALL, HALL_RIGHT, HALL_END);
            // Beams under the ceiling, from pillar to pillar.
            for (int x : new int[] {C - 6, C + 6}) {
                fill(level, chunk, stone.cut, x, CEILING - 1, HALL + 1, x, CEILING - 1, HALL_END - 1);
            }
            for (int z : new int[] {44, 54}) {
                fill(level, chunk, stone.cut, HALL_LEFT + 1, CEILING - 1, z, HALL_RIGHT - 1, CEILING - 1, z);
                pillar(level, chunk, C - 6, z);
                pillar(level, chunk, C + 6, z);
            }
            stump(level, chunk, C - 7, 49, 2);
            stump(level, chunk, C + 7, 49, 1);
            // What fell off the second one.
            for (int z = 46; z <= 47; z++) {
                BlockState drum = Blocks.BONE_BLOCK.defaultBlockState();
                put(level, chunk, chance(C, 1, z, 2) == 0 ? stone.smooth : stone.cut, C + 9, FLOOR, z);
                if (z == 47) {
                    put(level, chunk, drum.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), C + 8, FLOOR, z + 4);
                }
            }
            altar(level, chunk);
            // Someone came this far.
            skullOn(level, chunk, HALL_RIGHT - 1, FLOOR, 52, 11);
            bone(level, chunk, Direction.Axis.X, HALL_RIGHT - 2, FLOOR, 53);
            put(level, chunk, Blocks.COBWEB, HALL_RIGHT, FLOOR, 53);
            put(level, chunk, Blocks.COBWEB, HALL_RIGHT, CEILING - 2, HALL_END);
            put(level, chunk, Blocks.DECORATED_POT, HALL_RIGHT, FLOOR, 47);
            hang(level, chunk, C + 6, CEILING - 2, 49);
            collapse(level, chunk, HALL_LEFT, HALL_END, 9);
            collapse(level, chunk, HALL_LEFT, HALL, 3);
            hang(level, chunk, C + 6, CEILING - 2, HALL + 2);
            hang(level, chunk, C - 6, CEILING - 2, 49);
        }

        /** Pilasters with panels between them, darker at the foot, with a band of pictures at the height of the eyes. */
        private void walls(WorldGenLevel level, BoundingBox chunk) {
            for (int along = 0; along <= 20; along++) {
                boolean isPilaster = along % 5 == 0;
                for (int y = FLOOR; y < CEILING; y++) {
                    int up = y - FLOOR;
                    Mix mix = up < 2 ? stone.foot : stone.wall;
                    int z = HALL + along;
                    int x = HALL_LEFT + along;
                    boolean isDoor = x >= HALL_RIGHT - 6 && x <= HALL_RIGHT - 2 && up < 4;
                    if (!isPilaster && up >= 2 && up <= 4) {
                        // The panels lie a block deeper.
                        Block back = up == 3 && along % 5 == 2 ? copper() : up == 3 ? stone.chiseled : stone.smooth;
                        put(level, chunk, Blocks.AIR, HALL_LEFT - 1, y, z);
                        put(level, chunk, Blocks.AIR, HALL_RIGHT + 1, y, z);
                        put(level, chunk, back, HALL_LEFT - 2, y, z);
                        put(level, chunk, back, HALL_RIGHT + 2, y, z);
                        put(level, chunk, Blocks.AIR, x, y, HALL_END + 1);
                        put(level, chunk, back, x, y, HALL_END + 2);
                    } else {
                        mix(level, chunk, mix, HALL_LEFT - 1, y, z);
                        mix(level, chunk, mix, HALL_RIGHT + 1, y, z);
                        mix(level, chunk, mix, x, y, HALL_END + 1);
                        if (!isDoor) {
                            if (up == 3 || up == 5) {
                                // This wall is too thin for panels, so it has two bands instead.
                                put(level, chunk, up == 5 ? stone.cut : along % 5 == 2 ? copper() : stone.chiseled, x, y, HALL - 1);
                            } else {
                                mix(level, chunk, mix, x, y, HALL - 1);
                            }
                        }
                    }
                }
            }
        }

        private void pillar(WorldGenLevel level, BoundingBox chunk, int x, int z) {
            for (int y = FLOOR; y < CEILING; y++) {
                put(level, chunk, y == FLOOR + 3 ? stone.chiseled : stone.cut, x, y, z);
            }
            ledge(level, chunk, stone.stairs, Half.BOTTOM, false, FLOOR, x - 1, z - 1, x + 1, z + 1);
            ledge(level, chunk, stone.stairs, Half.TOP, false, CEILING - 2, x - 1, z - 1, x + 1, z + 1);
        }

        private void stump(WorldGenLevel level, BoundingBox chunk, int x, int z, int height) {
            fill(level, chunk, stone.cut, x, FLOOR, z, x, FLOOR + height - 1, z);
            put(level, chunk, stone.slab, x, FLOOR + height, z);
            ledge(level, chunk, stone.stairs, Half.BOTTOM, false, FLOOR, x - 1, z - 1, x + 1, z + 1);
        }

        /** Two steps up at the far end, where the light falls. */
        private void altar(WorldGenLevel level, BoundingBox chunk) {
            fill(level, chunk, stone.smooth, C - 4, FLOOR, 56, C + 4, FLOOR, HALL_END);
            for (int x = C - 4; x <= C + 4; x++) {
                stair(level, chunk, stone.stairs, AHEAD, Half.BOTTOM, x, FLOOR, 55);
            }
            fill(level, chunk, stone.chiseled, C - 1, FLOOR + 1, HALL_END, C + 1, FLOOR + 1, HALL_END);
            put(level, chunk, copper(), C, FLOOR + 1, HALL_END);
            loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, BACK), Lairs.LOOT, C, FLOOR + 2, HALL_END);
            for (int side : new int[] {-1, 1}) {
                candles(level, chunk, C + side, FLOOR + 2, HALL_END, 2 + chance(C + side, 9, HALL_END, 3));
                fill(level, chunk, stone.cut, C + side * 3, FLOOR + 1, HALL_END, C + side * 3, FLOOR + 3, HALL_END);
                put(level, chunk, stone.post, C + side * 3, FLOOR + 4, HALL_END);
                put(level, chunk, Blocks.DECORATED_POT, C + side * 4, FLOOR + 1, HALL_END);
            }
            skullOn(level, chunk, C - 2, FLOOR + 1, 57, 7);
        }

        /** Sand that came in through a corner of the roof, and the stones that came with it. */
        private void collapse(WorldGenLevel level, BoundingBox chunk, int cornerX, int cornerZ, int height) {
            for (int x = cornerX; x < cornerX + height + 2; x++) {
                for (int in = 0; in < height + 2; in++) {
                    int z = cornerZ + (cornerZ == HALL ? in : -in);
                    double top = height - 1.05 * Math.hypot(x - cornerX, in) + 0.4 * chance(x, 2, z, 3);
                    for (int y = 0; y < top && FLOOR + y < CEILING; y++) {
                        boolean isStone = chance(x, y, z, 9) == 0;
                        put(level, chunk, isStone ? stone.smooth : stone.sand, x, FLOOR + y, z);
                    }
                }
            }
        }

        /** Through this the light falls on the altar. From outside it is a ring of old stone in the sand. */
        private void well(WorldGenLevel level, BoundingBox chunk) {
            mix(level, chunk, stone.wall, C - 2, CEILING, 55, C + 2, -1, 59);
            generateAirBox(level, chunk, C - 1, CEILING - 1, 56, C + 1, 1, 58);
            for (int x = C - 1; x <= C + 1; x++) {
                for (int z = 56; z <= 58; z++) {
                    put(level, chunk, Blocks.COPPER_GRATE.waxed().oxidized(), x, -1, z);
                }
            }
            for (int[] at : new int[][] {{-2, 55}, {2, 55}, {-2, 58}, {2, 57}, {0, 59}, {1, 59}, {-2, 59}}) {
                put(level, chunk, stone.slab, C + at[0], 0, at[1]);
            }
        }

        /** What still stands of the front of the temple, in the middle of the ribs. */
        private void gate(WorldGenLevel level, BoundingBox chunk) {
            // Low walls along the open stairs, lower and lower towards the outside.
            for (int z = STAIRS - 1; z < GATE; z++) {
                for (int side : new int[] {-3, 3}) {
                    int height = (z - STAIRS + 3) / 3 - chance(C + side, 6, z, 2);
                    if (height > 0) {
                        mix(level, chunk, stone.foot, C + side, 0, z, C + side, height - 1, z);
                    } else {
                        put(level, chunk, stone.slab, C + side, 0, z);
                    }
                }
            }
            mix(level, chunk, stone.wall, C - 4, -2, GATE, C + 4, 1, GATE + 1);
            generateAirBox(level, chunk, C - 2, -6, GATE, C + 2, -3, GATE);
            for (int side : new int[] {-1, 1}) {
                // Two pillars in front of it. The right one has lost its head.
                int top = side < 0 ? 4 : 2;
                fill(level, chunk, stone.cut, C + side * 4, 0, GATE - 1, C + side * 4, top, GATE - 1);
                put(level, chunk, stone.chiseled, C + side * 4, 1, GATE - 1);
                foot(level, chunk, stone.cut, C + side * 4, -1, GATE - 1);
                if (side < 0) {
                    ledge(level, chunk, stone.stairs, Half.TOP, false, top, C - 5, GATE - 2, C - 3, GATE);
                    put(level, chunk, stone.slab, C - 4, top + 1, GATE - 1);
                } else {
                    put(level, chunk, stone.slab, C + 4, top + 1, GATE - 1);
                }
            }
            for (int x = C - 2; x <= C + 2; x++) {
                stair(level, chunk, stone.stairs, AHEAD, Half.TOP, x, -2, GATE - 1);
                put(level, chunk, x == C ? copper() : Math.abs(x - C) == 1 ? stone.chiseled : stone.cut, x, 0, GATE);
            }
            // The gable, broken off to the right.
            int[] heights = {3, 4, 5, 5, 4, 3, 2, 1, 1};
            for (int i = 0; i < heights.length; i++) {
                mix(level, chunk, stone.wall, C - 4 + i, 2, GATE, C - 4 + i, heights[i], GATE);
                if (heights[i] >= 2) {
                    put(level, chunk, stone.slab, C - 4 + i, heights[i] + 1, GATE);
                }
            }
        }

        // The skeleton

        private static double back(double z) {
            for (int i = 1; i < SPINE.length; i++) {
                if (z <= SPINE[i][0]) {
                    double part = Math.max(0, (z - SPINE[i - 1][0]) / (SPINE[i][0] - SPINE[i - 1][0]));
                    // Smooth at the points in between.
                    part = part * part * (3 - 2 * part) * 0.5 + part * 0.5;
                    return Mth.lerp(part, SPINE[i - 1][1], SPINE[i][1]);
                }
            }
            return SPINE[SPINE.length - 1][1];
        }

        /** The tail lies in a bend, clear of the well. */
        private static int middle(int z) {
            return C - (int) Math.round(Math.max(0, z - 47) * 0.75);
        }

        private void bone(WorldGenLevel level, BoundingBox chunk, Direction.Axis axis, int x, int y, int z) {
            put(level, chunk, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis), x, y, z);
        }

        private void backbone(WorldGenLevel level, BoundingBox chunk) {
            int before = (int) Math.round(back(10));
            for (int z = 10; z < LENGTH; z++) {
                int y = (int) Math.round(back(z));
                int x = middle(z);
                // Steps are filled up, so that it never falls apart into single blocks.
                for (int between = Math.min(y, before); between <= Math.max(y, before); between++) {
                    bone(level, chunk, Direction.Axis.Z, x, between, z);
                }
                before = y;
                if (z < 48) {
                    bone(level, chunk, Direction.Axis.Z, x, y - 1, z);
                }
                if (z % 2 == 0) {
                    bone(level, chunk, Direction.Axis.Y, x, y + 1, z);
                    if (z > 16 && z < 42) {
                        if (z % 4 == 0) {
                            bone(level, chunk, Direction.Axis.Y, x, y + 2, z);
                        }
                    }
                    if (z < 52) {
                        bone(level, chunk, Direction.Axis.X, x - 1, y, z);
                        bone(level, chunk, Direction.Axis.X, x + 1, y, z);
                    }
                }
            }
            // The hips.
            for (int side : new int[] {-1, 1}) {
                for (int i = 1; i <= 4; i++) {
                    int y = (int) Math.round(back(47)) + 1 - i;
                    bone(level, chunk, Direction.Axis.X, C + side * i, y, 46);
                    bone(level, chunk, Direction.Axis.X, C + side * i, y, 47);
                }
            }
        }

        /** Eight pairs, four blocks apart. Some have broken off, and their lower halves stick out of the sand. */
        private void ribs(WorldGenLevel level, BoundingBox chunk) {
            for (int i = 0; i < 8; i++) {
                int z = 16 + 4 * i;
                double high = back(z);
                double wide = new double[] {7, 8.5, 10, 10.6, 10.6, 10, 8.6, 6.6}[i];
                for (int side : new int[] {-1, 1}) {
                    // 0 is whole, 1 has a gap, 2 ends in the air.
                    int broken = side < 0 && i == 5 || side > 0 && i == 2 ? 1 : side > 0 && i == 6 ? 2 : 0;
                    rib(level, chunk, z, side, high, wide, broken);
                }
            }
        }

        private void rib(WorldGenLevel level, BoundingBox chunk, int z, int side, double high, double wide, int broken) {
            double middle = high * 0.4;
            for (double angle = 4; angle <= 150; angle += 1.5) {
                if (broken == 1 && angle > 62 && angle < 92 || broken == 2 && angle > 80) {
                    continue;
                }
                double sin = Math.sin(Math.toRadians(angle));
                double cos = Math.cos(Math.toRadians(angle));
                int x = C + side * (int) Math.round(wide * sin);
                int y = (int) Math.round(middle + (high - middle) * cos);
                // They sweep back a little on their way down.
                int at = z + (int) Math.round(1.6 * (1 - cos) / 2);
                Direction.Axis axis = Math.abs(cos) > 0.7 ? Direction.Axis.X : Direction.Axis.Y;
                bone(level, chunk, axis, x, y, at);
                if (angle > 18 && angle < 115) {
                    // Thicker in the middle.
                    bone(level, chunk, axis, x - (axis == Direction.Axis.Y ? side : 0), y - (axis == Direction.Axis.X ? 1 : 0), at);
                }
                if (y < 0) {
                    foot(level, chunk, Blocks.BONE_BLOCK, x, y - 1, at);
                    break;
                }
            }
        }

        /** From the tip of the snout to the back of the head: half its width and its height above the teeth. */
        private static final int[][] SKULL = {{1, 1}, {1, 2}, {2, 2}, {2, 2}, {2, 3}, {3, 3}, {3, 3}, {4, 5}, {4, 6}, {4, 6}, {4, 6}, {3, 5}, {2, 4}};

        /** It lies on the sand and looks out to the front, with its upper teeth in the ground. */
        private void skull(WorldGenLevel level, BoundingBox chunk) {
            for (int z = 0; z < SKULL.length; z++) {
                int half = SKULL[z][0];
                int top = SKULL[z][1];
                for (int across = -half; across <= half; across++) {
                    int x = C + across;
                    int side = Math.abs(across);
                    // Rounded off at the edges, with a ridge along the middle.
                    int high = top - (side == half ? half > 3 ? 2 : half > 1 ? 1 : 0 : side == half - 1 && half > 3 ? 1 : 0);
                    for (int y = 1; y <= high; y++) {
                        bone(level, chunk, Direction.Axis.Y, x, y, z);
                    }
                    boolean isCheek = z >= 9;
                    if (side < half && !isCheek) {
                        // The dark of the mouth between the teeth.
                        put(level, chunk, Blocks.CONCRETE.black(), x, 0, z);
                    } else if (isCheek) {
                        bone(level, chunk, Direction.Axis.Y, x, 0, z);
                    } else if (z % 2 == 0) {
                        put(level, chunk, Blocks.DIORITE_WALL, x, 0, z);
                        foot(level, chunk, stone.smooth, x, -1, z);
                    } else {
                        put(level, chunk, Blocks.AIR, x, 0, z);
                    }
                }
            }
            for (int side : new int[] {-1, 1}) {
                // Eyes, with darkness behind them and a brow over them.
                for (int z = 7; z <= 8; z++) {
                    put(level, chunk, Blocks.AIR, C + side * 4, 3, z);
                    put(level, chunk, Blocks.AIR, C + side * 4, 2, z);
                    put(level, chunk, Blocks.CONCRETE.black(), C + side * 3, 3, z);
                    put(level, chunk, Blocks.CONCRETE.black(), C + side * 3, 2, z);
                    bone(level, chunk, Direction.Axis.Y, C + side * 4, 4, z);
                }
                put(level, chunk, Blocks.AIR, C + side, 2, 1);
            }
            // One horn is whole. The other is a stump.
            int[][] horn = {{3, 5, 9}, {4, 6, 10}, {5, 7, 10}, {6, 8, 11}, {6, 9, 11}, {7, 10, 11}, {7, 11, 10}};
            for (int i = 0; i < horn.length; i++) {
                bone(level, chunk, Direction.Axis.Y, C - horn[i][0], horn[i][1], horn[i][2]);
                bone(level, chunk, Direction.Axis.Y, C - horn[i][0], horn[i][1] - 1, horn[i][2]);
                if (i < 2) {
                    bone(level, chunk, Direction.Axis.Y, C + horn[i][0], horn[i][1], horn[i][2]);
                    bone(level, chunk, Direction.Axis.Y, C + horn[i][0], horn[i][1] - 1, horn[i][2]);
                }
            }
        }

        // Those who came before

        /** A cold fire beside the path, and what is left of the one who made it. */
        private void camp(WorldGenLevel level, BoundingBox chunk) {
            lie(level, chunk, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false), 4, 14);
            lie(level, chunk, Blocks.STRIPPED_ACACIA_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z), 2, 14);
            lie(level, chunk, Blocks.BARREL.defaultBlockState(), 3, 16);
            lie(level, chunk, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 5), 5, 12);
            lie(level, chunk, Blocks.DEAD_BUSH.defaultBlockState(), 22, 12);
            lie(level, chunk, Blocks.DEAD_BUSH.defaultBlockState(), 6, 26);
        }

        private void lie(WorldGenLevel level, BoundingBox chunk, BlockState state, int x, int z) {
            int y = ground(x, z);
            if (y != ELSEWHERE) {
                put(level, chunk, state, x, y, z);
            }
        }

        private static Block copper() {
            return Blocks.CUT_COPPER.waxed().oxidized();
        }

        private void hang(WorldGenLevel level, BoundingBox chunk, int x, int y, int z) {
            put(level, chunk, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), x, y, z);
        }

        private void candles(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, int count) {
            put(level, chunk, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, Math.min(4, count)).setValue(CandleBlock.LIT, true), x, y, z);
        }

        /** @param turn which way it looks, from 0 to 15 */
        private void skullOn(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, int turn) {
            put(level, chunk, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, turn), x, y, z);
        }
    }
}
