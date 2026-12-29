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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * A sinkhole with a pool and a waterfall. Worn steps go down along its wall, to a temple whose front is the face of a huge ape
 * with its mouth open. The hall behind it lies under a stepped pyramid, and a tree has grown down through both.
 */
final class JungleLair extends LairDesign {
    private static final StructurePieceType PIECE = Lairs.piece("lair_jungle", Piece::new);

    JungleLair() {
        super("jungle", BeastGroup.JUNGLE);
    }

    @Override
    protected OptionalInt height(Site site) {
        return site.level(-13, -8, 13, 50, 9);
    }

    @Override
    protected int tries() {
        return 10;
    }

    @Override
    public List<LairPiece> pieces(BlockPos door, Direction ahead, Holder<Biome> biome) {
        return List.of(new Piece(door, ahead));
    }

    static final class Piece extends LandPiece {
        private static final int C = 20;
        /** The first step. */
        private static final int D = 16;
        /** The middle of the sinkhole, ahead. */
        private static final int P = D + 13;
        private static final int FLOOR = -12;
        /** The front of the temple. */
        private static final int F = P + 11;
        private static final int HALL = F + 9;
        private static final int HALL_END = HALL + 20;
        private static final int WIDE = 10;
        private static final int CEILING = FLOOR + 9;
        private static final int LENGTH = 74;
        /** The middle of the pyramid, ahead. */
        private static final int TOP = HALL + 10;
        /** Where the tree comes down. */
        private static final int TX = C + 5;
        private static final int TZ = HALL + 14;
        /** The way down ends after so much of a turn, as an angle. */
        private static final double TURN = 2.5;
        private static final int LEDGE = 8;

        private static final Mix ROCK = Mix.of(Blocks.STONE, Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE, Blocks.ANDESITE, Blocks.MOSS_BLOCK);
        private static final Mix WALL = Mix.of(Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE,
                Blocks.MOSSY_STONE_BRICKS);
        private static final Mix SKIN = Mix.of(Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE, Blocks.MOSSY_STONE_BRICKS, Blocks.STONE_BRICKS);
        private static final Mix RED = Mix.of(Blocks.DYED_TERRACOTTA.red(), Blocks.MOSSY_COBBLESTONE, Blocks.DYED_TERRACOTTA.red(), Blocks.TERRACOTTA);
        private static final Mix FLOORING = Mix.of(Blocks.MOSSY_STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.PACKED_MUD, Blocks.MOSSY_COBBLESTONE, Blocks.CRACKED_STONE_BRICKS);
        /** Nothing that a tree or bamboo would grow on, because the sky can be seen from there. */
        private static final Mix STONES = Mix.of(Blocks.MOSSY_COBBLESTONE, Blocks.PACKED_MUD, Blocks.COBBLESTONE, Blocks.MOSSY_STONE_BRICKS, Blocks.PACKED_MUD);
        private static final Mix TRODDEN = Mix.of(Blocks.PACKED_MUD, Blocks.DIRT_PATH, Blocks.MOSSY_COBBLESTONE, Blocks.DIRT_PATH);
        private static final Way THROAT = new Way(2.5, 4, new double[][] {{C, FLOOR, F - 4}, {C, FLOOR, F + 3.5}, {C + 7, FLOOR, F + 4}, {C + 7, FLOOR, HALL + 1}});
        /** Begins further in, so that it doesn't reach out into the open. */
        private static final Way THROAT_WALLS = new Way(2.5, 4, new double[][] {{C, FLOOR, F + 3}, {C, FLOOR, F + 3.5}, {C + 7, FLOOR, F + 4}, {C + 7, FLOOR, HALL + 1}});
        private static final Way TRAIL = new Way(1.8, 0, new double[][] {{C - 11, 0, 0}, {C - 8, 0, 6}, {C - 1, 0, 11}, {C, 0, D}});

        private static final int CROWN = 3;
        private static final List<String> FACE = List.of(
                "r2 s1 s2 s1 s1",
                "r2 s2 s2 s3 s2 s1",
                "r3 s2 s2 s2 s2 s2 s1 s0",
                "r3 s3 s3 s3 s3 s2 s2 s1 s0",
                "s3 s4 s4 s4 s4 s3 s2 s2 s2",
                "s3 s4 d0 d0 d0 s3 s2 d1 s2",
                "s3 s3 d0 d0 d0 s3 s2 d1 s2",
                "s4 s3 s2 s2 s2 r3 r2 s2 s1",
                "s5 s4 s3 s3 r3 r3 s2 s1 s0",
                "s5 d5 s4 s4 s4 s3 s2 s1 s0",
                "s5 s5 s5 s5 s5 s4 s2 s1 s0",
                ".. .. t4 s5 s5 s4 s3 s1 s0",
                ".. .. .. t4 s5 s4 s3 s1 s0",
                ".. .. .. s4 s5 s4 s3 s1 s0",
                ".. .. .. t4 s5 s4 s3 s1 s0",
                ".. .. .. s4 s5 s4 s3 s2 s0");
        private static final int EYES = -3;

        Piece(BlockPos door, Direction ahead) {
            super(PIECE, door, ahead, C, C, -FLOOR + 4, 28, D, LENGTH - D);
        }

        Piece(CompoundTag tag) {
            super(PIECE, tag);
        }

        @Override
        public BlockPos entrance() {
            return new BlockPos(C, 0, D - 3);
        }

        @Override
        public BlockPos home() {
            return new BlockPos(C - 2, FLOOR, HALL + 13);
        }

        @Override
        public int homeRadius() {
            return 14;
        }

        @Override
        protected void build(WorldGenLevel level, BoundingBox chunk) {
            for (int x = 0; x <= 2 * C; x++) {
                for (int z = 0; z <= LENGTH; z++) {
                    shape(level, chunk, x, z, ground(x, z), top(x, z), Blocks.GRASS_BLOCK, Blocks.DIRT);
                }
            }
            trail(level, chunk, TRODDEN, TRAIL);
            mix(level, chunk, WALL, C - WIDE - 2, FLOOR - 2, HALL - 2, C + WIDE + 2, CEILING + 1, HALL_END + 2);
            sinkhole(level, chunk);
            // After the rock of the sinkhole. Stone may still turn to dirt or ore when the land is made, bricks don't.
            wayShell(level, chunk, WALL, THROAT_WALLS, 2);
            pyramid(level, chunk);
            face(level, chunk);
            wayHollow(level, chunk, FLOORING, Blocks.STONE_BRICK_SLAB, THROAT, null);
            throat(level, chunk);
            hall(level, chunk);
            tree(level, chunk);
            altar(level, chunk);
            waterfall(level, chunk);
            gate(level, chunk);
            camp(level, chunk);
        }

        // The land

        @Override
        protected int top(int x, int z) {
            int ground = ground(x, z);
            if (ground == ELSEWHERE) {
                return ELSEWHERE;
            }
            double away = away(x, z, C - 4, 6, C + 4, D);
            int top = z <= D + 4 ? (int) Math.clamp(ground, -away * 0.6, away * 0.8) : ground;
            // The rim is never lower than the first step, and the temple has to be covered.
            double fromRim = Math.min(Math.max(0, Math.hypot(x - C, z - P) - 16), away(x, z, C - 13, F, C + 13, HALL_END + 3));
            return Math.max(top, (int) Math.round(-0.7 * fromRim));
        }

        /** 0 is where the steps begin, and it grows along the way down, to the left. */
        private static double angle(int x, int z) {
            return Math.atan2(C - x, P - z);
        }

        private double wall(double angle, int y) {
            return 12.2 + 1.8 * noise(Mth.floor(angle * 12), y, 4, 81);
        }

        private boolean isOpen(int x, int y, int z) {
            return Math.abs(x - C) <= 8 && z >= P && z < F || Math.hypot(x - C, z - P) < wall(angle(x, z), y);
        }

        private void sinkhole(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 18; x <= C + 18; x++) {
                for (int z = P - 18; z <= P + 18; z++) {
                    int top = top(x, z);
                    if (top == ELSEWHERE) {
                        continue;
                    }
                    double away = Math.hypot(x - C, z - P);
                    double angle = angle(x, z);
                    boolean isWay = away >= LEDGE + 0.8 * noise(x, z, 2, 82) && angle > -0.3 && angle < TURN && !(Math.abs(x - C) <= 8 && z > P + 5);
                    int half = isWay ? (int) Math.round(2 * FLOOR * Math.clamp(angle / TURN, 0, 1)) : 2 * FLOOR;
                    int floor = Math.floorDiv(half, 2);
                    for (int y = FLOOR - 3; y < top; y++) {
                        if (isOpen(x, y, z)) {
                            if (y >= floor) {
                                put(level, chunk, Blocks.AIR, x, y, z);
                            } else if (y == floor - 1) {
                                mix(level, chunk, isWay ? WALL : STONES, x, y, z);
                            } else {
                                strata(level, chunk, x, y, z);
                            }
                        } else if (away < wall(angle, y) + 2.7 && z < HALL - 2) {
                            strata(level, chunk, x, y, z);
                        }
                    }
                    if (isWay && isOpen(x, floor, z)) {
                        if (Math.floorMod(half, 2) == 1) {
                            put(level, chunk, chance(x, 83, z, 3) == 0 ? Blocks.STONE_BRICK_SLAB : Blocks.MOSSY_STONE_BRICK_SLAB, x, floor, z);
                        } else if (away < LEDGE + 1.3 && chance(x, 84, z, 4) == 0 && angle > 0.3 && angle < TURN - 0.3) {
                            // What is left of a wall along the edge.
                            put(level, chunk, Blocks.MOSSY_COBBLESTONE, x, floor, z);
                        }
                    }
                }
            }
            pool(level, chunk);
            // Vines, and bushes in the cracks.
            for (int x = C - 14; x <= C + 14; x++) {
                for (int z = P - 14; z <= P + 14; z++) {
                    if (!isHere(chunk, x, z) || Math.abs(x - C) <= 8 && z > P) {
                        continue;
                    }
                    int from = -1 - chance(x, 85, z, 5);
                    if (!isOpen(x, from, z) || chance(x, 86, z, 5) > 2) {
                        continue;
                    }
                    for (Direction side : Direction.Plane.HORIZONTAL) {
                        // North is ahead, in the coordinates of a piece.
                        int dx = side.getStepX();
                        int dz = -side.getStepZ();
                        if (!isOpen(x + dx, from, z + dz)) {
                            vines(level, chunk, side, x, from, z, 2 + chance(x, 87, z, 7));
                            break;
                        }
                    }
                }
            }
            for (int[] at : new int[][] {{-90, -4}, {-130, -7}, {-40, -5}, {-60, -2}, {-115, -2}}) {
                double angle = Math.toRadians(at[0]);
                clump(level, chunk, Blocks.JUNGLE_LEAVES, C - 12 * Math.sin(angle), at[1], P - 12 * Math.cos(angle), 2.3, 1.5);
            }
        }

        private void strata(WorldGenLevel level, BoundingBox chunk, int x, int y, int z) {
            int layer = Math.floorMod(y + Mth.floor(1.6 * noise(x, z, 7, 88)), 6);
            if (layer == 0) {
                put(level, chunk, chance(x, y, z, 3) == 0 ? Blocks.COBBLESTONE : Blocks.TUFF, x, y, z);
            } else {
                mix(level, chunk, ROCK, x, y, z);
            }
        }

        private boolean isPool(int x, int z) {
            double away = Mth.square((x - C - 6) / 7.0) + Mth.square((z - P + 1) / 5.5) + 0.35 * noise(x, z, 3, 89);
            return away < 1 && (angle(x, z) < -0.3 || Math.hypot(x - C, z - P) < LEDGE - 0.5);
        }

        private void pool(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 4; x <= C + 13; x++) {
                for (int z = P - 8; z <= P + 6; z++) {
                    if (!isHere(chunk, x, z) || !isOpen(x, FLOOR - 1, z)) {
                        continue;
                    }
                    if (isPool(x, z)) {
                        int deep = Mth.square((x - C - 6) / 4.0) + Mth.square((z - P + 1) / 3.0) < 1 ? 2 : 1;
                        fill(level, chunk, Blocks.WATER, x, FLOOR - deep, z, x, FLOOR - 1, z);
                        put(level, chunk, chance(x, 90, z, 3) == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.CLAY, x, FLOOR - deep - 1, z);
                        if (chance(x, 91, z, 3) == 0 && x < C + 9 && !(isPool(x - 1, z) && isPool(x + 1, z) && isPool(x, z - 1) && isPool(x, z + 1))) {
                            put(level, chunk, Blocks.LILY_PAD, x, FLOOR, z);
                        }
                    } else if (chance(x, 92, z, 5) == 0 && isFree(level, chunk, x, FLOOR, z)) {
                        put(level, chunk, Blocks.MOSS_CARPET, x, FLOOR, z);
                    }
                }
            }
        }

        /** Every block of it is put as it would be after it has flowed for a while, so that it stays as it is. */
        private void waterfall(WorldGenLevel level, BoundingBox chunk) {
            int lip = -3;
            for (int z = P - 2; z <= P; z++) {
                fill(level, chunk, Blocks.MOSSY_COBBLESTONE, C + 12, FLOOR - 2, z, C + 15, lip - 1, z);
                put(level, chunk, Blocks.WATER, C + 13, lip, z);
                put(level, chunk, Blocks.WATER, C + 12, lip, z);
                fill(level, chunk, Blocks.MOSSY_COBBLESTONE, C + 14, lip, z, C + 15, lip + 1, z);
                fill(level, chunk, Blocks.MOSSY_COBBLESTONE, C + 12, lip + 2, z, C + 14, lip + 2, z);
                put(level, chunk, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 1), C + 11, lip, z);
                for (int y = FLOOR; y < lip; y++) {
                    put(level, chunk, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8), C + 11, y, z);
                }
                put(level, chunk, Blocks.WATER, C + 11, FLOOR - 1, z);
                put(level, chunk, Blocks.CLAY, C + 11, FLOOR - 2, z);
            }
            for (int z : new int[] {P - 3, P + 1}) {
                mix(level, chunk, ROCK, C + 11, FLOOR - 1, z, C + 15, lip + 2, z);
            }
        }

        // The temple from outside

        /** Four steps with a small house on top. One corner has broken in, and a tree grows out of it. */
        private void pyramid(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 13; x <= C + 13; x++) {
                for (int z = TOP - 13; z <= TOP + 13; z++) {
                    int ring = Math.max(Math.abs(x - C), Math.abs(z - TOP));
                    if (!isHere(chunk, x, z) || broken(x, z) < 1) {
                        continue;
                    }
                    int step = Math.min(3, (13 - ring) / 3);
                    int high = 3 * step + 2;
                    if (broken(x, z) < 1.7) {
                        high -= chance(x, 93, z, 4);
                    }
                    boolean isEdge = (13 - ring) % 3 == 0 && ring >= 4;
                    boolean isCorner = Math.abs(Math.abs(x - C) - Math.abs(z - TOP)) == 0;
                    if (isEdge && !isCorner && chance(x, 94, z, 6) == 0) {
                        high--;
                    }
                    mix(level, chunk, WALL, x, -4, z, x, high, z);
                    if (isEdge && high == 3 * step + 2) {
                        // A red band under each edge, mostly gone.
                        if (noise(x, z, 4, 95) > 0.45) {
                            put(level, chunk, chance(x, 96, z, 3) == 0 ? Blocks.TERRACOTTA : Blocks.DYED_TERRACOTTA.red(), x, high - 1, z);
                        }
                        put(level, chunk, Blocks.CHISELED_STONE_BRICKS, x, high, z);
                    } else if (chance(x, 97, z, 4) == 0) {
                        put(level, chunk, Blocks.MOSS_CARPET, x, high + 1, z);
                    }
                }
            }
            // Steep stairs up the front, worn to a slope in places.
            for (int i = 0; i <= 12; i++) {
                int z = TOP - 16 + i;
                for (int x = C - 2; x <= C + 2; x++) {
                    if (Math.abs(x - C) == 2) {
                        mix(level, chunk, WALL, x, -3, z, x, i, z);
                    } else {
                        mix(level, chunk, WALL, x, -3, z, x, i - 1, z);
                        if (chance(x, 98, z, 5) > 0) {
                            stair(level, chunk, chance(x, 99, z, 2) == 0 ? Blocks.STONE_BRICK_STAIRS : Blocks.MOSSY_STONE_BRICK_STAIRS, AHEAD, Half.BOTTOM, x, i, z);
                        }
                        generateAirBox(level, chunk, x, i + 1, z, x, i + 3, z);
                    }
                }
            }
            // The house. Its back wall rises above the roof like a comb.
            int y0 = 12;
            for (int x = C - 3; x <= C + 3; x++) {
                for (int z = TOP - 3; z <= TOP + 3; z++) {
                    boolean isWall = Math.abs(x - C) == 3 || Math.abs(z - TOP) == 3;
                    boolean isDoor = Math.abs(x - C) <= 1 && z == TOP - 3;
                    if (isWall) {
                        mix(level, chunk, WALL, x, y0, z, x, y0 + 3, z);
                        if (isDoor) {
                            generateAirBox(level, chunk, x, y0, z, x, y0 + 2, z);
                            put(level, chunk, Blocks.DYED_TERRACOTTA.red(), x, y0 + 3, z);
                        }
                    }
                    if (chance(x, 100, z, 5) > 0 || isWall) {
                        mix(level, chunk, WALL, x, y0 + 4, z);
                    }
                    if (isWall) {
                        put(level, chunk, chance(x, 101, z, 3) == 0 ? Blocks.MOSSY_STONE_BRICK_SLAB : Blocks.STONE_BRICK_SLAB, x, y0 + 5, z);
                    }
                }
                int comb = new int[] {1, 3, 5, 6, 4, 4, 1}[x - C + 3];
                mix(level, chunk, WALL, x, y0 + 5, TOP + 3, x, y0 + 4 + comb, TOP + 3);
                if (comb > 3) {
                    put(level, chunk, Blocks.DYED_TERRACOTTA.red(), x, y0 + 6, TOP + 3);
                }
            }
        }

        /** Less than 1 is inside the hole that the tree has made. */
        private double broken(int x, int z) {
            return Math.hypot(x - TX, z - TZ) / 4.2 + 0.35 * noise(x, z, 3, 102);
        }

        private void face(WorldGenLevel level, BoundingBox chunk) {
            // The wall behind it.
            for (int x = C - 8; x <= C + 8; x++) {
                mix(level, chunk, WALL, x, FLOOR - 1, F, x, CROWN - 1 - Math.abs(x - C) / 2, F + 1);
            }
            relief(chunk, FACE, C, CROWN, F, (stone, x, y, z) -> {
                switch (stone) {
                    case 'r' -> mix(level, chunk, RED, x, y, z);
                    case 'd' -> put(level, chunk, Blocks.COBBLED_DEEPSLATE, x, y, z);
                    case 't' -> put(level, chunk, Blocks.CALCITE, x, y, z);
                    default -> mix(level, chunk, SKIN, x, y, z);
                }
            });
            for (int side : new int[] {-1, 1}) {
                for (int across = 2; across <= 4; across++) {
                    int x = C + side * across;
                    generateAirBox(level, chunk, x, EYES, F - 1, x, EYES + 1, F);
                    fill(level, chunk, Blocks.COBBLED_DEEPSLATE, x, EYES, F + 1, x, EYES + 1, F + 1);
                }
                // The pupils glow.
                put(level, chunk, Blocks.SHROOMLIGHT, C + side * 3, EYES, F);
                clump(level, chunk, Blocks.JUNGLE_LEAVES, C + side * 7, 1, F - 1, 2.2, 1.3);
                // Bowls of fire beside the mouth.
                int x = C + side * 6;
                int z = F - 7;
                mix(level, chunk, WALL, x, FLOOR - 1, z, x, FLOOR + 1, z);
                put(level, chunk, Blocks.CHISELED_STONE_BRICKS, x, FLOOR + 1, z);
                if (side < 0) {
                    put(level, chunk, Blocks.CAMPFIRE, x, FLOOR + 2, z);
                } else {
                    put(level, chunk, Blocks.MOSSY_STONE_BRICK_SLAB, x, FLOOR + 2, z);
                }
            }
        }

        // The temple from inside

        /** The way in is blocked by a stone that shows what is waiting. */
        private void throat(WorldGenLevel level, BoundingBox chunk) {
            int z = F + 6;
            for (int x = C - 1; x <= C + 1; x++) {
                for (int y = FLOOR; y <= FLOOR + 3; y++) {
                    put(level, chunk, y == FLOOR + 2 && x != C ? Blocks.DYED_TERRACOTTA.red() : y == FLOOR || y == FLOOR + 3 ? Blocks.CHISELED_STONE_BRICKS
                            : Blocks.MOSSY_STONE_BRICKS, x, y, z);
                }
            }
            put(level, chunk, Blocks.CALCITE, C, FLOOR + 1, z);
            hang(level, chunk, C + 5, FLOOR + 3, F + 4);
            put(level, chunk, skull(2), C - 2, FLOOR, F + 4);
            put(level, chunk, Blocks.DECORATED_POT, C + 9, FLOOR, F + 3);
            put(level, chunk, Blocks.COBWEB, C + 9, FLOOR + 2, F + 3);
        }

        private void hall(WorldGenLevel level, BoundingBox chunk) {
            int left = C - WIDE;
            int right = C + WIDE;
            generateAirBox(level, chunk, left, FLOOR, HALL, right, CEILING - 1, HALL_END);
            mix(level, chunk, FLOORING, left, FLOOR - 1, HALL, right, FLOOR - 1, HALL_END);
            // Pilasters, with panels between them that lie a block deeper.
            for (int along = 0; along <= 20; along++) {
                if (along % 5 == 0) {
                    continue;
                }
                int z = HALL + along;
                int x = left + along;
                boolean isRed = along % 5 == 2 || along % 5 == 3;
                for (int y = FLOOR + 2; y <= FLOOR + 5; y++) {
                    Block back = y == FLOOR + 4 && isRed ? Blocks.DYED_TERRACOTTA.red() : y == FLOOR + 3 && isRed ? Blocks.CHISELED_STONE_BRICKS : null;
                    for (int side : new int[] {-1, 1}) {
                        put(level, chunk, Blocks.AIR, C + side * (WIDE + 1), y, z);
                        if (back != null) {
                            put(level, chunk, back, C + side * (WIDE + 2), y, z);
                        }
                    }
                    put(level, chunk, Blocks.AIR, x, y, HALL_END + 1);
                    if (back != null) {
                        put(level, chunk, back, x, y, HALL_END + 2);
                    }
                }
            }
            ledge(level, chunk, Blocks.STONE_BRICK_STAIRS, Half.TOP, true, CEILING - 1, left, HALL, right, HALL_END);
            // Water along the left wall.
            for (int z = HALL + 1; z < HALL_END; z++) {
                put(level, chunk, Blocks.WATER, left + 1, FLOOR - 1, z);
                put(level, chunk, Blocks.WATER, left, FLOOR - 1, z);
                if (chance(left, 103, z, 5) == 0) {
                    put(level, chunk, Blocks.LILY_PAD, left, FLOOR, z);
                }
            }
            // Beams between the pillars. The one at the back has come down with its pillar.
            for (int x : new int[] {C - 5, C + 5}) {
                pillar(level, chunk, x, HALL + 5, 9);
            }
            fill(level, chunk, Blocks.CHISELED_STONE_BRICKS, C - 4, CEILING - 1, HALL + 5, C + 4, CEILING - 1, HALL + 5);
            pillar(level, chunk, C - 6, HALL + 11, 4);
            pillar(level, chunk, C - 6, HALL + 17, 5);
            pillar(level, chunk, C + 7, HALL + 9, 3);
            Paint stone = stones(level, chunk, WALL);
            limb(chunk, stone, new double[] {C - 9, FLOOR + 0.3, HALL + 13, 1}, new double[] {C - 7, FLOOR + 0.3, HALL + 15, 1});
            // Things to sit on, over one's head: what lives here likes to look down.
            limb(chunk, logs(level, chunk, Blocks.JUNGLE_LOG), new double[] {C - 11, FLOOR + 5.5, HALL + 3, 1.1}, new double[] {C + 3, FLOOR + 4, HALL + 9, 1.1});
            for (int[] at : new int[][] {{-6, 5, 11}, {-6, 6, 17}, {7, 4, 9}, {-9, 5, 7}, {9, 5, 5}, {2, 5, 9}, {-9, 5, 14}}) {
                clump(level, chunk, Blocks.JUNGLE_LEAVES, C + at[0], FLOOR + at[1], HALL + at[2], 2, 1.2);
            }
            for (int x = left; x <= right; x++) {
                for (int z = HALL; z <= HALL_END; z++) {
                    if (!isHere(chunk, x, z) || !isFree(level, chunk, x, FLOOR, z)) {
                        continue;
                    }
                    int kind = chance(x, 104, z, 20);
                    if (kind < 3 && x > left + 1 && !isHome(x, z)) {
                        put(level, chunk, Blocks.MOSS_CARPET, x, FLOOR, z);
                    } else if (kind < 5) {
                        int ceiling = ceiling(level, chunk, x, FLOOR + 6, z, 3);
                        if (ceiling != ELSEWHERE) {
                            put(level, chunk, Blocks.HANGING_ROOTS, x, ceiling - 1, z);
                        }
                    }
                }
            }
            hang(level, chunk, C - 1, CEILING - 4, HALL + 5, 2);
            hang(level, chunk, C - 8, CEILING - 4, HALL + 12, 3);
            candles(level, chunk, Blocks.DYED_CANDLE.red(), C + 9, FLOOR, HALL + 8, 3);
        }

        private void pillar(WorldGenLevel level, BoundingBox chunk, int x, int z, int height) {
            for (int up = 0; up < height; up++) {
                put(level, chunk, up == 3 ? Blocks.DYED_TERRACOTTA.red() : up % 4 == 2 ? Blocks.CHISELED_STONE_BRICKS
                        : chance(x, up, z, 3) == 0 ? Blocks.STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS, x, FLOOR + up, z);
            }
            ledge(level, chunk, Blocks.MOSSY_STONE_BRICK_STAIRS, Half.BOTTOM, false, FLOOR, x - 1, z - 1, x + 1, z + 1);
            if (height >= CEILING - FLOOR) {
                ledge(level, chunk, Blocks.STONE_BRICK_STAIRS, Half.TOP, false, CEILING - 2, x - 1, z - 1, x + 1, z + 1);
                put(level, chunk, Blocks.CHISELED_STONE_BRICKS, x, CEILING - 1, z);
            }
        }

        /** It stands on the pyramid, and its roots have burst the roof of the hall. */
        private void tree(WorldGenLevel level, BoundingBox chunk) {
            for (int x = TX - 5; x <= TX + 5; x++) {
                for (int z = TZ - 5; z <= TZ + 5; z++) {
                    if (isHere(chunk, x, z) && broken(x, z) < 1) {
                        generateAirBox(level, chunk, x, CEILING - 1, z, x, 24, z);
                    }
                }
            }
            Paint log = logs(level, chunk, Blocks.JUNGLE_LOG);
            limb(chunk, log, new double[] {TX + 2, FLOOR - 1, TZ + 2, 1.7}, new double[] {TX + 1.5, FLOOR + 6, TZ + 1.5, 1.3}, new double[] {TX + 0.5, 3, TZ, 1.3},
                    new double[] {TX + 1, 12, TZ - 1, 1.1}, new double[] {TX + 3, 19, TZ - 1, 0.9});
            // Roots over the edges of the hole, on the roof and down into the hall.
            limb(chunk, log, new double[] {TX + 0.5, 4, TZ, 1}, new double[] {TX + 4, 6, TZ + 3, 0.7}, new double[] {TX + 7, 1, TZ + 6, 0.6});
            limb(chunk, log, new double[] {TX + 0.5, 6, TZ, 1}, new double[] {TX - 3, 7, TZ + 4, 0.7}, new double[] {TX - 4, 2, TZ + 9, 0.6});
            limb(chunk, log, new double[] {TX + 0.5, 6, TZ, 1}, new double[] {TX + 5, 8, TZ - 3, 0.6}, new double[] {TX + 8, 2, TZ - 5, 0.6});
            limb(chunk, log, new double[] {TX + 1, FLOOR + 6, TZ + 1, 0.9}, new double[] {TX - 4, FLOOR + 6, TZ + 1, 0.7}, new double[] {TX - 6, FLOOR + 5, TZ + 4, 0.6});
            limb(chunk, log, new double[] {TX + 1, FLOOR + 6, TZ + 1, 0.9}, new double[] {TX + 3, FLOOR + 5, TZ - 4, 0.7}, new double[] {TX + 5, FLOOR + 4, TZ - 7, 0.6});
            limb(chunk, log, new double[] {TX + 1, FLOOR + 2, TZ + 1, 0.9}, new double[] {TX - 2, FLOOR, TZ - 1, 0.7}, new double[] {TX - 4, FLOOR - 1, TZ - 2, 0.6});
            clump(level, chunk, Blocks.JUNGLE_LEAVES, TX - 5, FLOOR + 6, TZ + 3, 2.2, 1.2);
            clump(level, chunk, Blocks.JUNGLE_LEAVES, TX + 4, FLOOR + 5, TZ - 5, 2, 1.2);
            // The crown.
            limb(chunk, log, new double[] {TX + 1, 12, TZ - 1, 0.7}, new double[] {TX - 4, 16, TZ + 2, 0.6});
            limb(chunk, log, new double[] {TX + 2, 15, TZ - 1, 0.7}, new double[] {TX + 6, 18, TZ - 5, 0.6});
            clump(level, chunk, Blocks.JUNGLE_LEAVES, TX + 3, 20, TZ - 1, 5, 2.4);
            clump(level, chunk, Blocks.JUNGLE_LEAVES, TX - 4, 17, TZ + 2, 3.6, 1.8);
            clump(level, chunk, Blocks.JUNGLE_LEAVES, TX + 6, 19, TZ - 5, 3.4, 1.8);
            // Rubble under the hole.
            for (int[] at : new int[][] {{-1, 3, 1}, {-2, 4, 2}, {0, 4, 1}, {4, -1, 2}, {5, 0, 3}, {5, 1, 1}, {4, 4, 2}, {-3, 0, 1}}) {
                mix(level, chunk, WALL, TX + at[0], FLOOR, TZ + at[1], TX + at[0], FLOOR + at[2] - 1, TZ + at[1]);
                put(level, chunk, Blocks.MOSS_CARPET, TX + at[0], FLOOR + at[2], TZ + at[1]);
            }
        }

        private void altar(WorldGenLevel level, BoundingBox chunk) {
            int x0 = C - 2;
            mix(level, chunk, FLOORING, x0 - 3, FLOOR, HALL_END - 1, x0 + 3, FLOOR, HALL_END);
            for (int x = x0 - 3; x <= x0 + 3; x++) {
                stair(level, chunk, Blocks.MOSSY_STONE_BRICK_STAIRS, AHEAD, Half.BOTTOM, x, FLOOR, HALL_END - 2);
            }
            // An idol in the wall: the same face, small.
            fill(level, chunk, Blocks.MOSSY_STONE_BRICKS, x0 - 2, FLOOR + 1, HALL_END + 1, x0 + 2, FLOOR + 6, HALL_END + 1);
            fill(level, chunk, Blocks.STONE_BRICKS, x0 - 1, FLOOR + 2, HALL_END, x0 + 1, FLOOR + 5, HALL_END);
            for (int side : new int[] {-1, 1}) {
                put(level, chunk, Blocks.DYED_TERRACOTTA.red(), x0 + side, FLOOR + 4, HALL_END);
                put(level, chunk, Blocks.CHISELED_STONE_BRICKS, x0 + side * 2, FLOOR + 4, HALL_END + 1);
                stair(level, chunk, Blocks.STONE_BRICK_STAIRS, side < 0 ? Direction.EAST : Direction.WEST, Half.BOTTOM, x0 + side, FLOOR + 6, HALL_END);
                candles(level, chunk, Blocks.DYED_CANDLE.red(), x0 + side * 2, FLOOR + 1, HALL_END, 3);
                candles(level, chunk, Blocks.DYED_CANDLE.red(), x0 + side * 3, FLOOR + 1, HALL_END - 1, 2);
            }
            put(level, chunk, Blocks.CHISELED_STONE_BRICKS, x0, FLOOR + 6, HALL_END);
            put(level, chunk, Blocks.CALCITE, x0, FLOOR + 3, HALL_END);
            fill(level, chunk, Blocks.AIR, x0 - 1, FLOOR + 1, HALL_END, x0 + 1, FLOOR + 2, HALL_END);
            loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, BACK), Lairs.LOOT, x0, FLOOR + 1, HALL_END);
            put(level, chunk, skull(15), x0 + 2, FLOOR + 1, HALL_END - 1);
        }

        // Around it

        /** Two carved stones at the first step. One has lost its upper half, which lies next to it. */
        private void gate(WorldGenLevel level, BoundingBox chunk) {
            for (int side : new int[] {-1, 1}) {
                int x0 = side < 0 ? C - 5 : C + 4;
                int high = side < 0 ? 6 : 3;
                for (int x = x0; x <= x0 + 1; x++) {
                    for (int z = D - 3; z <= D - 2; z++) {
                        mix(level, chunk, WALL, x, -4, z, x, high - 1, z);
                        for (int y = 1; y < high; y += 2) {
                            put(level, chunk, y == 3 ? Blocks.DYED_TERRACOTTA.red() : Blocks.CHISELED_STONE_BRICKS, x, y, z);
                        }
                    }
                }
                if (side < 0) {
                    ledge(level, chunk, Blocks.STONE_BRICK_STAIRS, Half.TOP, false, 5, x0 - 1, D - 4, x0 + 2, D - 1);
                    fill(level, chunk, Blocks.MOSSY_STONE_BRICK_SLAB, x0, 6, D - 3, x0 + 1, 6, D - 2);
                } else {
                    put(level, chunk, Blocks.MOSSY_STONE_BRICK_SLAB, x0, 3, D - 3);
                    put(level, chunk, Blocks.MOSS_CARPET, x0 + 1, 3, D - 2);
                }
            }
            limb(chunk, stones(level, chunk, WALL), new double[] {C + 7.5, 0.2, D - 6.5, 1}, new double[] {C + 9.5, 0, D - 8, 1});
        }

        /** Somebody has let themselves down on a chain. The chain is still there. */
        private void camp(WorldGenLevel level, BoundingBox chunk) {
            Paint beam = logs(level, chunk, Blocks.STRIPPED_JUNGLE_LOG);
            limb(chunk, beam, new double[] {C + 9, -4, P - 12, 0.5}, new double[] {C + 9, 3, P - 12, 0.5}, new double[] {C + 5, 5, P - 7, 0.5});
            for (int y = 4; y > FLOOR + 5; y--) {
                put(level, chunk, Blocks.IRON_CHAIN, C + 5, y, P - 7);
            }
            hang(level, chunk, C + 5, FLOOR + 5, P - 7);
            BlockState fire = Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false);
            lie(level, chunk, fire, C - 3, 7);
            lie(level, chunk, log(Blocks.STRIPPED_JUNGLE_LOG, Direction.Axis.X), C - 3, 9);
            lie(level, chunk, Blocks.BARREL, C + 2, 8);
            lie(level, chunk, skull(4), C - 6, 9);
        }
    }
}
