package dev.spellbeasts.lair;

import dev.spellbeasts.beast.BeastGroup;
import java.util.List;
import java.util.Map;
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
        return site.level(-13, -8, 13, 58, 9);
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
        /** The throat leads through the rock up to here. */
        private static final int FRONT = F + 9;
        private static final int ALTAR = F + 34;
        private static final Arena HALL = new Arena(C, FLOOR, F + 23, 13, 15, 5, 9, ALTAR);
        private static final int HALL_END = F + 38;
        private static final int CEILING = FLOOR + 9;
        private static final int LENGTH = 90;
        /** The middle of the pyramid, ahead. */
        private static final int TOP = F + 20;
        /** Where the tree has broken in. */
        private static final int TX = C + 5;
        private static final int TZ = F + 23;
        /** The way down ends after so much of a turn, as an angle. */
        private static final double TURN = 2.5;
        private static final int LEDGE = 8;

        private static final Mix ROCK = Mix.of(Blocks.STONE, Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE, Blocks.ANDESITE, Blocks.MOSS_BLOCK);
        private static final Mix WALL = Mix.of(Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE,
                Blocks.MOSSY_STONE_BRICKS);
        private static final Mix FLOORING = Mix.of(Blocks.MOSSY_STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.PACKED_MUD, Blocks.MOSSY_COBBLESTONE, Blocks.CRACKED_STONE_BRICKS);
        /** Nothing that a tree or bamboo would grow on, because the sky can be seen from there. */
        private static final Mix STONES = Mix.of(Blocks.MOSSY_COBBLESTONE, Blocks.PACKED_MUD, Blocks.COBBLESTONE, Blocks.MOSSY_STONE_BRICKS, Blocks.PACKED_MUD);
        private static final Mix TRODDEN = Mix.of(Blocks.PACKED_MUD, Blocks.DIRT_PATH, Blocks.MOSSY_COBBLESTONE, Blocks.DIRT_PATH);
        private static final Way THROAT = new Way(2.5, 4, new double[][] {{C, FLOOR, F - 4}, {C, FLOOR, F + 3.5}, {C + 7, FLOOR, F + 4}, {C + 6, FLOOR, FRONT + 3}});
        /** Begins further in, so that it doesn't reach out into the open. */
        private static final Way THROAT_WALLS = new Way(2.5, 4, new double[][] {{C, FLOOR, F + 3}, {C, FLOOR, F + 3.5}, {C + 7, FLOOR, F + 4}, {C + 6, FLOOR, FRONT + 3}});
        private static final Way TRAIL = new Way(1.8, 0, new double[][] {{C - 11, 0, 0}, {C - 8, 0, 6}, {C - 1, 0, 11}, {C, 0, D}});

        private static final Layout LAYOUT = new Layout(C, C, -FLOOR + 4, 28, D, LENGTH - D,
                new BlockPos(C, 0, D - 3), new BlockPos(C, FLOOR, F + 21), 15);

        Piece(BlockPos door, Direction ahead) {
            super(PIECE, LAYOUT, door, ahead);
        }

        Piece(CompoundTag tag) {
            super(PIECE, LAYOUT, tag);
        }

        @Override
        Arena arena() {
            return HALL;
        }

        @Override
        protected void build(WorldGenLevel level, BoundingBox chunk) {
            for (int x = 0; x <= 2 * C; x++) {
                for (int z = 0; z <= LENGTH; z++) {
                    shape(level, chunk, x, z, ground(x, z), top(x, z), Blocks.GRASS_BLOCK, Blocks.DIRT);
                }
            }
            trail(level, chunk, TRODDEN, TRAIL);
            HALL.shell(this, level, chunk, WALL, 3, null);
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
            double fromRim = Math.min(Math.max(0, Math.hypot(x - C, z - P) - 16), away(x, z, C - 13, F, C + 13, HALL_END));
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
            return Math.abs(x - C) <= 8 && z >= P && z < F || Math.abs(x - C) <= 11 && y >= FLOOR + 5 && z >= P + 6 && z < F || Math.hypot(x - C, z - P) < wall(angle(x, z), y);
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
                        } else if (away < wall(angle, y) + 2.7 && z < FRONT - 2) {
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

        /** Four steps with a small house on top. Everything is even, but one corner, where a tree has grown through it. */
        private void pyramid(WorldGenLevel level, BoundingBox chunk) {
            for (int step = 0; step < 4; step++) {
                int half = 13 - 3 * step;
                for (int across = -half; across <= half; across++) {
                    for (int ahead = -half; ahead <= half; ahead++) {
                        boolean isEdge = Math.max(Math.abs(across), Math.abs(ahead)) == half;
                        // A sunken red band runs around each step, between short pillars.
                        int along = Math.min(Math.abs(across), Math.abs(ahead));
                        boolean isPillar = isEdge && (along == half || along % 4 == 0);
                        boolean isBand = Math.max(Math.abs(across), Math.abs(ahead)) == half - 1;
                        int x = C + across;
                        int z = TOP + ahead;
                        for (int y = step == 0 ? -4 : 3 * step; y <= 3 * step + 2; y++) {
                            boolean isMiddle = y == 3 * step + 1;
                            if (!isEdge || !isMiddle) {
                                temple(level, chunk, isBand && isMiddle ? Blocks.DYED_TERRACOTTA.red() : Blocks.STONE_BRICKS, x, y, z);
                            } else if (isPillar) {
                                temple(level, chunk, Blocks.CHISELED_STONE_BRICKS, x, y, z);
                            }
                        }
                    }
                }
            }
            // Steep stairs up the front, between two walls.
            for (int i = 0; i <= 12; i++) {
                int z = TOP - 16 + i;
                for (int side : new int[] {-2, 2}) {
                    fill(level, chunk, Blocks.STONE_BRICKS, C + side, -3, z, C + side, i, z);
                    put(level, chunk, Blocks.STONE_BRICK_SLAB, C + side, i + 1, z);
                }
                fill(level, chunk, Blocks.STONE_BRICKS, C - 1, -3, z, C + 1, i - 1, z);
                generateAirBox(level, chunk, C - 1, i + 1, z, C + 1, i + 3, z);
                for (int x = C - 1; x <= C + 1; x++) {
                    stair(level, chunk, Blocks.STONE_BRICK_STAIRS, AHEAD, Half.BOTTOM, x, i, z);
                }
            }
            house(level, chunk);
        }

        /** It has a door on each side but the back, and the wall above it stands up like a comb. */
        private void house(WorldGenLevel level, BoundingBox chunk) {
            int y0 = 12;
            for (int across = -4; across <= 4; across++) {
                for (int ahead = -4; ahead <= 4; ahead++) {
                    int x = C + across;
                    int z = TOP + ahead;
                    int ring = Math.max(Math.abs(across), Math.abs(ahead));
                    int along = Math.min(Math.abs(across), Math.abs(ahead));
                    if (ring == 3 && (along >= 2 || ahead == 3)) {
                        for (int y = y0; y <= y0 + 2; y++) {
                            temple(level, chunk, along == 3 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICKS, x, y, z);
                        }
                    }
                    if (ring == 3) {
                        temple(level, chunk, along == 3 ? Blocks.STONE_BRICKS : Blocks.DYED_TERRACOTTA.red(), x, y0 + 3, z);
                    }
                    if (broken(x, z) >= 1) {
                        put(level, chunk, ring == 4 ? Blocks.STONE_BRICK_SLAB : Blocks.STONE_BRICKS, x, y0 + 4, z);
                        if (ring <= 2) {
                            put(level, chunk, ring == 2 ? Blocks.STONE_BRICK_SLAB : Blocks.STONE_BRICKS, x, y0 + 5, z);
                        }
                    }
                }
            }
            int[] comb = {7, 6, 6, 4};
            for (int across = -3; across <= 3; across++) {
                int side = Math.abs(across);
                for (int y = 1; y <= comb[side]; y++) {
                    boolean isWindow = side == 1 && (y == 3 || y == 4) || side == 3 && y == 2;
                    if (!isWindow) {
                        temple(level, chunk, side == 0 && (y == 3 || y == 4) || side == 2 && y == 3 ? Blocks.DYED_TERRACOTTA.red() : Blocks.STONE_BRICKS, C + across, y0 + 4 + y, TOP - 2);
                    }
                }
                int top = y0 + 5 + comb[side];
                if (broken(C + across, TOP - 2) - 0.03 * top >= 1) {
                    put(level, chunk, Blocks.STONE_BRICK_SLAB, C + across, top, TOP - 2);
                }
            }
        }

        /** A block of the temple. Around the hole of the tree there is none, and next to it moss has got into the stone. */
        private void temple(WorldGenLevel level, BoundingBox chunk, Block block, int x, int y, int z) {
            double broken = broken(x, z) - 0.03 * y;
            if (broken >= 1) {
                boolean isMossy = block == Blocks.STONE_BRICKS && (broken < 1.9 || y <= 0);
                put(level, chunk, isMossy ? Blocks.MOSSY_STONE_BRICKS : block, x, y, z);
            }
        }

        /** Less than 1 is inside the hole that the tree has made. */
        private double broken(int x, int z) {
            return Math.hypot(x - TX, z - TZ) / 4.2 + 0.35 * noise(x, z, 3, 102);
        }

        // The face, as its right half from the middle outwards. The other half is the same.

        private static final Relief FACE = new Relief(Map.of(
                // Fur, and skin: darker, and what stands out the most lighter
                'f', Relief.Stone.of(Blocks.BASALT), 's', new Relief.Stone(Blocks.TUFF, Blocks.TUFF_STAIRS), 'b', new Relief.Stone(Blocks.ANDESITE, Blocks.ANDESITE_STAIRS),
                'd', Relief.Stone.of(Blocks.DEEPSLATE_TILES), 'e', Relief.Stone.of(Blocks.SHROOMLIGHT), 'r', Relief.Stone.of(Blocks.DYED_TERRACOTTA.red())),
                new String[] {
                    "ffffff",
                    "ffffffff",
                    "fffffffff",
                    "bbbbbbffff",
                    "bbbbbbbffff",
                    "ssdddddffff",
                    "ssdeedsffff",
                    "sssssssffff",
                    "bbbssrrffff",
                    "bbdbsssffff",
                    "bbbbbrrffff",
                    "    bbsffff",
                    "    bbsffff",
                    "    bbsffff",
                    "    bbsffff",
                    "    bbsffff",
                }, new String[] {
                    "222221",
                    "44443332",
                    "555554432",
                    "6777765432",
                    "78888875432",
                    "66444455432",
                    "66455455432",
                    "77666665432",
                    "99876665432",
                    "99798765432",
                    "99999876432",
                    "    9876432",
                    "    9876432",
                    "    9876432",
                    "    9876432",
                    "    9876432",
                });

        private void face(WorldGenLevel level, BoundingBox chunk) {
            // The wall behind it.
            fill(level, chunk, Blocks.STONE_BRICKS, C - 11, FLOOR - 1, F + 1, C + 11, 1, F + 2);
            FACE.build(this, level, chunk, C, FLOOR, F);
            headdress(level, chunk);
            // Upper teeth.
            for (int across = -2; across <= 2; across++) {
                fill(level, chunk, Blocks.DEEPSLATE_TILES, C + across, FLOOR + 4, F - 7, C + across, FLOOR + 4, F);
                put(level, chunk, upperSlab(Blocks.POLISHED_DIORITE_SLAB), C + across, FLOOR + 4, F - 8);
            }
            for (int side : new int[] {-1, 1}) {
                fill(level, chunk, Blocks.DEEPSLATE_TILES, C + side * 3, FLOOR, F - 6, C + side * 3, FLOOR + 4, F);
                fill(level, chunk, Blocks.CALCITE, C + side * 3, FLOOR + 2, F - 8, C + side * 3, FLOOR + 4, F - 8);
                // The lower jaw lies on the ground.
                fill(level, chunk, Blocks.ANDESITE, C + side * 4, FLOOR, F - 11, C + side * 4, FLOOR, F - 9);
                fill(level, chunk, Blocks.CALCITE, C + side * 3, FLOOR, F - 11, C + side * 3, FLOOR + 1, F - 11);
            }
            fill(level, chunk, Blocks.ANDESITE, C - 4, FLOOR - 1, F - 11, C + 4, FLOOR - 1, F - 8);
        }

        /** A band with a stone in the middle, and carved feathers that stand up from it. */
        private void headdress(WorldGenLevel level, BoundingBox chunk) {
            int y0 = FLOOR + 14;
            for (int across = -9; across <= 9; across++) {
                int side = Math.abs(across);
                int front = F - 6 + (side + 1) / 3;
                fill(level, chunk, Blocks.STONE_BRICKS, C + across, y0, front, C + across, y0 + 2, F + 2);
                put(level, chunk, side % 3 == 0 ? Blocks.CHISELED_STONE_BRICKS : Blocks.DYED_TERRACOTTA.red(), C + across, y0 + 1, front);
            }
            int[] tall = {9, 7, 5, 3};
            for (int across = -10; across <= 10; across++) {
                int feather = (Math.abs(across) + 1) / 3;
                boolean isShaft = Math.abs(across) % 3 == 0;
                int top = y0 + 2 + tall[feather] - (isShaft ? 0 : 1);
                int front = F - 4 + feather;
                fill(level, chunk, Blocks.STONE_BRICKS, C + across, y0 + 3, front, C + across, top, front + 2);
                if (!isShaft) {
                    stair(level, chunk, Blocks.STONE_BRICK_STAIRS, (Math.abs(across) % 3 == 1) == across > 0 ? Direction.WEST : Direction.EAST, Half.BOTTOM, C + across, top + 1, front + 1);
                } else {
                    fill(level, chunk, Blocks.POLISHED_ANDESITE, C + across, y0 + 3, front - 1, C + across, top - 3, front - 1);
                    put(level, chunk, Blocks.DYED_TERRACOTTA.red(), C + across, top - 1, front);
                    put(level, chunk, Blocks.DYED_TERRACOTTA.red(), C + across, top - 2, front);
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
            HALL.hollow(this, level, chunk, FLOORING, Blocks.STONE_BRICK_SLAB);
            HALL.rim(this, level, chunk, (x, z, out) -> {
                boolean isRed = HALL.fromRib(x, z, 12, 0) < 1.6;
                put(level, chunk, isRed ? Blocks.CHISELED_STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS, x, FLOOR + 2, z);
                put(level, chunk, isRed ? Blocks.DYED_TERRACOTTA.red() : Blocks.STONE_BRICKS, x, FLOOR + 3, z);
            });
            HALL.ribs(this, level, chunk, Blocks.STONE_BRICKS.defaultBlockState(), Blocks.MOSSY_STONE_BRICK_STAIRS, 12, 0.5, 5);
            for (int x = C - 13; x <= C + 13; x++) {
                for (int z = HALL.z() - 15; z < ALTAR; z++) {
                    if (!isHere(chunk, x, z) || !HALL.isIn(x, z)) {
                        continue;
                    }
                    int kind = chance(x, 104, z, 20);
                    if (x < C - 6 && HALL.out(x, z) > 0.86) {
                        // Water along the left wall.
                        put(level, chunk, Blocks.WATER, x, FLOOR - 1, z);
                        if (kind < 4) {
                            put(level, chunk, Blocks.LILY_PAD, x, FLOOR, z);
                        }
                    } else if (kind < 3 && !isHome(x, z)) {
                        put(level, chunk, Blocks.MOSS_CARPET, x, FLOOR, z);
                    } else if (kind < 5) {
                        put(level, chunk, Blocks.HANGING_ROOTS, x, HALL.ceiling(x, z) - 1, z);
                    }
                }
            }
            // Things to sit on, over one's head: what lives here likes to look down.
            limb(chunk, logs(level, chunk, Blocks.JUNGLE_LOG), new double[] {C - 12, FLOOR + 5.5, HALL.z() - 7, 1.1}, new double[] {C - 4, FLOOR + 7, HALL.z() - 5, 1});
            limb(chunk, logs(level, chunk, Blocks.JUNGLE_LOG), new double[] {C - 12, FLOOR + 5.5, HALL.z() + 7, 1.1}, new double[] {C - 5, FLOOR + 7, HALL.z() + 6, 1});
            for (int[] at : new int[][] {{-5, -6}, {-10, -5}, {-6, 7}, {-11, 5}, {7, -11}}) {
                clump(level, chunk, Blocks.JUNGLE_LEAVES, C + at[0], FLOOR + 6, HALL.z() + at[1], 2, 1.2);
            }
            for (int[] at : new int[][] {{-6, 0}, {0, -9}, {4, 9}}) {
                int x = C + at[0];
                int z = HALL.z() + at[1];
                hang(level, chunk, x, FLOOR + 6, z, HALL.ceiling(x, z) - FLOOR - 7);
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
            // The trunk stands on the edge of the hole, over one's head, and one root runs down in the wall.
            limb(chunk, log, new double[] {TX + 4, FLOOR + 8.5, TZ + 3, 1.7}, new double[] {TX + 2.5, 2, TZ + 1.5, 1.4}, new double[] {TX + 0.5, 6, TZ, 1.3},
                    new double[] {TX + 1, 12, TZ - 1, 1.1}, new double[] {TX + 3, 19, TZ - 1, 0.9});
            limb(chunk, log, new double[] {TX + 4, FLOOR + 8, TZ + 3, 1.2}, new double[] {TX + 7.5, FLOOR + 6.2, TZ + 3, 1}, new double[] {TX + 10, FLOOR + 4, TZ + 2, 0.9},
                    new double[] {TX + 10, FLOOR - 1, TZ + 1, 0.9});
            // Roots over the edges of the hole, on the roof and under the vault.
            limb(chunk, log, new double[] {TX + 0.5, 4, TZ, 1}, new double[] {TX + 4, 6, TZ + 3, 0.7}, new double[] {TX + 7, 1, TZ + 6, 0.6});
            limb(chunk, log, new double[] {TX + 0.5, 6, TZ, 1}, new double[] {TX - 3, 7, TZ + 4, 0.7}, new double[] {TX - 4, 2, TZ + 9, 0.6});
            limb(chunk, log, new double[] {TX + 0.5, 6, TZ, 1}, new double[] {TX + 5, 8, TZ - 3, 0.6}, new double[] {TX + 8, 2, TZ - 5, 0.6});
            limb(chunk, log, new double[] {TX + 3, FLOOR + 8, TZ + 2, 0.9}, new double[] {TX - 4, FLOOR + 7, TZ + 1, 0.7}, new double[] {TX - 8, FLOOR + 8, TZ + 3, 0.6});
            limb(chunk, log, new double[] {TX + 4, FLOOR + 8, TZ + 2, 0.9}, new double[] {TX + 3, FLOOR + 7, TZ - 4, 0.7}, new double[] {TX + 6, FLOOR + 5.5, TZ - 7, 0.6});
            clump(level, chunk, Blocks.JUNGLE_LEAVES, TX - 5, FLOOR + 7, TZ + 3, 2.2, 1.2);
            clump(level, chunk, Blocks.JUNGLE_LEAVES, TX + 4, FLOOR + 6, TZ - 6, 2, 1.2);
            // The crown.
            limb(chunk, log, new double[] {TX + 1, 12, TZ - 1, 0.7}, new double[] {TX - 4, 16, TZ + 2, 0.6});
            limb(chunk, log, new double[] {TX + 2, 15, TZ - 1, 0.7}, new double[] {TX + 6, 18, TZ - 5, 0.6});
            clump(level, chunk, Blocks.JUNGLE_LEAVES, TX + 3, 20, TZ - 1, 5, 2.4);
            clump(level, chunk, Blocks.JUNGLE_LEAVES, TX - 4, 17, TZ + 2, 3.6, 1.8);
            clump(level, chunk, Blocks.JUNGLE_LEAVES, TX + 6, 19, TZ - 5, 3.4, 1.8);
            // What fell in with it has sunk into the floor.
            for (int[] at : new int[][] {{-1, 3}, {-2, 4}, {0, 4}, {4, -1}, {5, 0}, {5, 1}, {4, 4}, {-3, 0}}) {
                put(level, chunk, Blocks.MOSS_BLOCK, TX + at[0], FLOOR - 1, TZ + at[1]);
            }
        }

        /** An idol in the wall: the same face, small. */
        private void altar(WorldGenLevel level, BoundingBox chunk) {
            int y = HALL.sill();
            int z = ALTAR + 2;
            HALL.sill(this, level, chunk, WALL, Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), Blocks.STONE_BRICK_STAIRS);
            fill(level, chunk, Blocks.STONE_BRICKS, C - 1, y, z, C + 1, y + 3, z);
            for (int side : new int[] {-1, 1}) {
                put(level, chunk, Blocks.DYED_TERRACOTTA.red(), C + side, y + 2, z);
                put(level, chunk, Blocks.CHISELED_STONE_BRICKS, C + side, y, z);
                mix(level, chunk, WALL, C + side * 2, y, z, C + side * 2, y + 2, z);
                candles(level, chunk, Blocks.DYED_CANDLE.red(), C + side * 2, y, ALTAR, 3);
                candles(level, chunk, Blocks.DYED_CANDLE.red(), C + side * 4, y, ALTAR + 1, 2);
                put(level, chunk, Blocks.DECORATED_POT, C + side * 6, y, ALTAR + 1);
            }
            put(level, chunk, Blocks.CALCITE, C, y + 1, z);
            put(level, chunk, Blocks.CHISELED_STONE_BRICKS, C, y + 3, z);
            put(level, chunk, skull(15), C + 3, y, ALTAR);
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
