package dev.spellbeasts.lair;

import dev.spellbeasts.lair.Rooms.Room;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** Three ways to rebuild the hall under the desert, to choose from. Only for pictures: none of it is in the mod. */
final class DesertHalls extends LairPiece {
    enum Look { TEMPLE, ROTUNDA, RIBS }

    /** The middle across and ahead, and the size of the box. */
    static final int C = 17;
    static final int M = 19;
    private static final int HALF = 11;
    private static final double RADIUS = 13.4;
    private static final Block CUT = Blocks.CUT_SANDSTONE;
    private static final Block SMOOTH = Blocks.SMOOTH_SANDSTONE;
    private static final Block CHISELED = Blocks.CHISELED_SANDSTONE;
    private static final Block STAIR = Blocks.SANDSTONE_STAIRS;
    private static final Block SMOOTH_STAIR = Blocks.SMOOTH_SANDSTONE_STAIRS;
    private static final Mix WALL = Mix.of(Blocks.SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE);
    private static final Mix FOOT = Mix.of(Blocks.CUT_SANDSTONE, Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE);
    private static final Mix TRODDEN = Mix.of(Blocks.SMOOTH_SANDSTONE, Blocks.SAND, Blocks.CUT_SANDSTONE, Blocks.SANDSTONE);
    private static final Block COPPER = Blocks.CUT_COPPER.waxed().oxidized();

    private final Look look;

    DesertHalls(BlockPos door, Direction ahead, Look look) {
        super(StructurePieceType.DESERT_PYRAMID_PIECE, new Layout(C, C, 4, 16, 0, 40, new BlockPos(C, 0, 2), new BlockPos(C, 0, M), 14), door, ahead);
        this.look = look;
    }

    @Override
    protected void build(WorldGenLevel level, BoundingBox chunk) {
        mix(level, chunk, WALL, 0, -3, 0, 2 * C, 15, 39);
        switch (look) {
            case TEMPLE -> temple(level, chunk);
            case ROTUNDA -> rotunda(level, chunk);
            case RIBS -> ribs(level, chunk);
        }
        // The way in, from the right as it is today.
        generateAirBox(level, chunk, C + 4, 0, 1, C + 8, 3, look == Look.TEMPLE ? M - HALF : M - 9);
        mix(level, chunk, TRODDEN, C + 4, -1, 1, C + 8, -1, M - 8);
        for (int z = 1; z < (look == Look.TEMPLE ? M - HALF : M - 10); z++) {
            stair(level, chunk, STAIR, Direction.WEST, Half.TOP, C + 4, 3, z);
            stair(level, chunk, STAIR, Direction.EAST, Half.TOP, C + 8, 3, z);
        }
    }

    // 1: the hall of today, put right

    private void temple(WorldGenLevel level, BoundingBox chunk) {
        int top = 8;
        for (int x = C - HALF; x <= C + HALF; x++) {
            for (int z = M - HALF; z <= M + HALF; z++) {
                int across = Math.abs(x - C);
                int along = Math.abs(z - M);
                // The corners are cut off.
                if (across + along > 2 * HALF - 3) {
                    continue;
                }
                boolean isBeam = across % 5 == 0 && across > 0 || along % 5 == 0 && along > 0 || across == 0 && along > 4 || along == 0 && across > 4;
                boolean isEye = across < 5 && along < 5;
                generateAirBox(level, chunk, x, 0, z, x, top - 1, z);
                if (isEye) {
                    // A raised middle in two steps instead of one flat ceiling.
                    int high = Math.max(across, along) <= 3 ? top + 2 : top + 1;
                    generateAirBox(level, chunk, x, top, z, x, high, z);
                    put(level, chunk, SMOOTH, x, high + 1, z);
                } else if (!isBeam) {
                    put(level, chunk, Blocks.AIR, x, top, z);
                    put(level, chunk, SMOOTH, x, top + 1, z);
                } else {
                    put(level, chunk, CUT, x, top, z);
                }
                boolean isBorder = Math.max(across, along) == HALF - 2;
                if (isBorder) {
                    put(level, chunk, across % 4 == 0 && along % 4 == 0 || across == along ? CHISELED : CUT, x, -1, z);
                } else {
                    mix(level, chunk, TRODDEN, x, -1, z);
                }
            }
        }
        ledge(level, chunk, STAIR, Half.TOP, true, top + 1, C - 4, M - 4, C + 4, M + 4);
        ledge(level, chunk, SMOOTH_STAIR, Half.TOP, true, top + 2, C - 3, M - 3, C + 3, M + 3);
        for (Direction out : Direction.Plane.HORIZONTAL) {
            for (int at = -HALF + 1; at <= HALF - 1; at++) {
                bay(level, chunk, out, at, top);
            }
        }
        altar(level, chunk, M + HALF, 0);
        drift(level, chunk, C - HALF, M + HALF, 7.5);
        drift(level, chunk, C + HALF, M + HALF - 2, 3.5);
        for (int x : new int[] {C - 5, C + 5}) {
            lantern(level, chunk, x, top - 1, M - 5);
            lantern(level, chunk, x, top - 1, M + 5);
        }
        light(level, chunk, 14, C, top + 1, M);
        light(level, chunk, 9, C - 8, 6, M);
        light(level, chunk, 9, C + 8, 6, M);
    }

    /** One column of blocks of a wall. The posts are half columns, whose heads carry the beams, with an arched panel between two. */
    private void bay(WorldGenLevel level, BoundingBox chunk, Direction out, int at, int top) {
        int step = Math.floorMod(at, 5);
        boolean isPost = step == 0;
        boolean isDoor = out == BACK && at >= 3 && at <= 9;
        for (int y = 0; y < top; y++) {
            for (int deep = 0; deep <= 2; deep++) {
                int[] pos = wall(out, at, deep);
                if (isDoor && y < 5) {
                    continue;
                }
                if (isPost && deep == 0) {
                    if (y == 0 || y == top - 1) {
                        // Foot and head are full blocks against the wall with stairs around them.
                        put(level, chunk, CUT, pos[0], y, pos[1]);
                        int[] front = wall(out, at, -1);
                        stair(level, chunk, STAIR, out, y == 0 ? Half.BOTTOM : Half.TOP, front[0], y, front[1]);
                    } else {
                        put(level, chunk, y == 4 ? CHISELED : CUT, pos[0], y, pos[1]);
                    }
                } else if (deep == 0 && y == 0) {
                    stair(level, chunk, STAIR, out, Half.BOTTOM, pos[0], y, pos[1]);
                } else if (deep == 0 && y == top - 1) {
                    stair(level, chunk, STAIR, out, Half.TOP, pos[0], y, pos[1]);
                } else if (deep == 1 && !isPost && y >= 1 && y <= 5) {
                    boolean isCorner = y == 5 && (step == 1 || step == 4);
                    Direction side = step == 1 ? before(out) : before(out).getOpposite();
                    if (isCorner) {
                        stair(level, chunk, STAIR, side, Half.TOP, pos[0], y, pos[1]);
                    } else {
                        put(level, chunk, Blocks.AIR, pos[0], y, pos[1]);
                    }
                } else if (deep == 2 && !isPost && y >= 1 && y <= 5) {
                    boolean isMiddle = step == 2 || step == 3;
                    put(level, chunk, y == 3 && isMiddle ? COPPER : y == 1 || y == 5 ? CUT : isMiddle ? CHISELED : SMOOTH, pos[0], y, pos[1]);
                } else if (deep == 1) {
                    mix(level, chunk, y < 2 ? FOOT : WALL, pos[0], y, pos[1]);
                }
            }
        }
    }

    /** The place in a wall of the square hall, so many blocks from its middle and so deep in it. */
    private static int[] wall(Direction out, int at, int deep) {
        int far = HALF + deep;
        return switch (out) {
            case NORTH -> new int[] {C + at, M + far};
            case SOUTH -> new int[] {C + at, M - far};
            case EAST -> new int[] {C + far, M + at};
            default -> new int[] {C - far, M + at};
        };
    }

    /** The side on which {@code at} is lower. */
    private static Direction before(Direction out) {
        return out.getAxis() == Direction.Axis.Z ? Direction.WEST : BACK;
    }

    // 2: round, with a dome

    private void rotunda(WorldGenLevel level, BoundingBox chunk) {
        for (int x = C - 15; x <= C + 15; x++) {
            for (int z = M - 15; z <= M + 15; z++) {
                double out = Math.hypot(x - C, z - M);
                if (out > RADIUS + 1.6 || !isHere(chunk, x, z)) {
                    continue;
                }
                double post = fromPost(x, z);
                boolean isIn = out <= RADIUS;
                for (int y = 0; y <= 14; y++) {
                    double wide = y < 8 ? RADIUS : y == 8 ? RADIUS - 1 : (RADIUS - 1) * Math.sqrt(Math.max(0, 1 - Math.pow((y - 8) / 6.6, 2)));
                    if (out <= wide) {
                        put(level, chunk, Blocks.AIR, x, y, z);
                    } else if (y >= 8) {
                        // Rings of light and dark stone, with ribs that go on from the columns.
                        put(level, chunk, post < 0.7 && out > 3 ? CUT : y == 8 ? CHISELED : y % 2 == 0 ? SMOOTH : Blocks.SANDSTONE, x, y, z);
                    } else if (!isIn) {
                        boolean isNiche = post > 1.7 && y > 0 && y < 6;
                        put(level, chunk, isNiche ? y == 3 ? post > 2.6 ? COPPER : CHISELED : SMOOTH : y == 0 || y == 6 ? CUT : Blocks.SANDSTONE, x, y, z);
                    }
                }
                if (isIn) {
                    boolean isStar = out > 8.4 && out < 9.5;
                    if (isStar) {
                        put(level, chunk, post < 0.9 ? CHISELED : CUT, x, -1, z);
                    } else {
                        mix(level, chunk, TRODDEN, x, -1, z);
                    }
                }
            }
        }
        for (int x = C - 14; x <= C + 14; x++) {
            for (int z = M - 14; z <= M + 14; z++) {
                double out = Math.hypot(x - C, z - M);
                if (out > RADIUS || out <= RADIUS - 1.02) {
                    continue;
                }
                Direction wall = Math.abs(x - C) > Math.abs(z - M) ? x > C ? Direction.EAST : Direction.WEST : z > M ? AHEAD : BACK;
                double post = fromPost(x, z);
                boolean isDoor = x > C + 3 && x < C + 9 && z < M;
                if (post < 0.75) {
                    fill(level, chunk, CUT, x, 0, z, x, 7, z);
                    put(level, chunk, CHISELED, x, 4, z);
                    int frontX = x - wall.getStepX();
                    int frontZ = z + wall.getStepZ();
                    stair(level, chunk, STAIR, wall, Half.BOTTOM, frontX, 0, frontZ);
                    // The head: it touches the column behind it and the ring above it.
                    stair(level, chunk, STAIR, wall, Half.TOP, frontX, 7, frontZ);
                } else if (!isDoor) {
                    put(level, chunk, CUT, x, 7, z);
                    if (post < 1.8) {
                        // The spring of the arch.
                        put(level, chunk, CUT, x, 6, z);
                    }
                    stair(level, chunk, STAIR, wall, Half.BOTTOM, x, 0, z);
                }
            }
        }
        Rooms.soften(this, level, chunk, new int[] {C - 14, 8, M - 14, C + 14, 14, M + 14}, (x, y, z) -> Math.hypot(x - C, z - M)
                <= (y == 8 ? RADIUS - 1 : y > 14 ? -1 : (RADIUS - 1) * Math.sqrt(1 - Math.pow((y - 8) / 6.6, 2))) ? 0 : 1, SMOOTH_STAIR);
        altar(level, chunk, M + 12, 1);
        // Through the eye of the dome.
        generateAirBox(level, chunk, C - 1, 13, M - 1, C + 1, 15, M + 1);
        for (int x = C - 1; x <= C + 1; x++) {
            for (int z = M - 1; z <= M + 1; z++) {
                put(level, chunk, Blocks.COPPER_GRATE.waxed().oxidized(), x, 15, z);
            }
        }
        light(level, chunk, 15, C, 9, M);
        for (int step = 0; step < 8; step++) {
            double angle = Math.toRadians(45 * step + 15);
            light(level, chunk, 14, C + (int) Math.round(11.6 * Math.cos(angle)), 7, M + (int) Math.round(11.6 * Math.sin(angle)));
        }
        for (int[] at : new int[][] {{-9, 0}, {9, 0}}) {
            light(level, chunk, 9, C + at[0], 5, M + at[1]);
        }
        drift(level, chunk, C - 9, M + 9, 5);
        drift(level, chunk, C - 10, M - 9, 3);
    }

    private static double fromPost(int x, int z) {
        double off = Math.abs(((Math.toDegrees(Math.atan2(z - M, x - C)) + 15) % 30 + 30) % 30 - 15);
        return Math.toRadians(off) * Math.hypot(x - C, z - M);
    }

    // 3: under the skeleton itself

    private void ribs(WorldGenLevel level, BoundingBox chunk) {
        Room cave = Rooms.dome(C, 0, M, 14, 11.5, 14, 2.5);
        Rooms.carve(this, level, chunk, new int[] {0, -1, 2, 2 * C, 13, 38}, Rooms.bumpy(cave, (x, y, z) -> 1.5 * noise(x + y, z - y, 6, 6, 70)), 3, Blocks.AIR.defaultBlockState(), (x, y, z) -> {
            // Sandstone in the layers in which the wind laid it down.
            double layer = y + 1.8 * noise(x, z, 11, 11, 71);
            int band = Math.floorMod((int) Math.floor(layer), 5);
            put(level, chunk, band == 0 ? SMOOTH : band == 2 ? CUT : band == 3 && chance(x, y, z, 3) == 0 ? SMOOTH : Blocks.SANDSTONE, x, y, z);
        });
        for (int x = C - 14; x <= C + 14; x++) {
            for (int z = M - 14; z <= M + 14; z++) {
                if (cave.isOpen(x, 0, z)) {
                    double out = Math.hypot(x - C, z - M);
                    mix(level, chunk, TRODDEN, x, -1, z);
                    // Sand piles up at the foot of the walls.
                    int high = (int) Math.round(Math.max(0, (out - 11.6) * 1.1 + 1.4 * noise(x, z, 5, 5, 72) - 0.5));
                    if (out > 11 && !(x > C + 2 && x < C + 10 && z < M) && !(Math.abs(x - C) < 6 && z > M)) {
                        fill(level, chunk, Blocks.SAND, x, 0, z, x, Math.max(-1, high - 1), z);
                    }
                }
            }
        }
        // The backbone runs along the roof, and seven pairs of ribs come down to the floor along the walls.
        for (int z = M - 13; z <= M + 13; z++) {
            int y = spine(z);
            for (int x = C - 1; x <= C + 1; x++) {
                bone(level, chunk, Direction.Axis.Z, x, y + 1, z);
            }
            bone(level, chunk, Direction.Axis.Z, C, y, z);
            if (z % 2 == 0) {
                bone(level, chunk, Direction.Axis.Y, C, y - 1, z);
                bone(level, chunk, Direction.Axis.X, C - 2, y + 1, z);
                bone(level, chunk, Direction.Axis.X, C + 2, y + 1, z);
            }
        }
        for (int i = -3; i <= 3; i++) {
            int z = M + 4 * i;
            double wide = 13.6 * Math.pow(1 - Math.pow(Math.abs(4 * i) / 14.0, 2.5), 0.4);
            double high = spine(z);
            for (int side : new int[] {-1, 1}) {
                boolean isBroken = side > 0 && i == 1;
                for (double angle = 0; angle <= 90; angle += 1.5) {
                    if (isBroken && angle > 40 && angle < 66 || side > 0 && i == -2 && angle > 45) {
                        continue;
                    }
                    double sin = Math.sin(Math.toRadians(angle));
                    double cos = Math.cos(Math.toRadians(angle));
                    int x = C + side * (int) Math.round(wide * Math.pow(sin, 0.8));
                    int y = (int) Math.round(high * Math.pow(cos, 0.8));
                    int at = z + (int) Math.round(1.4 * (1 - cos));
                    Direction.Axis axis = angle < 42 ? Direction.Axis.X : Direction.Axis.Y;
                    bone(level, chunk, axis, x, y, at);
                    // Thicker towards the back, and its outer side is in the rock.
                    bone(level, chunk, axis, x + (angle < 42 ? 0 : side), y + (angle < 42 ? 1 : 0), at);
                }
            }
        }
        altar(level, chunk, M + 12, 0);
        // What is left of the temple stands behind the altar.
        for (int side : new int[] {-1, 1}) {
            int x = C + side * 5;
            fill(level, chunk, CUT, x, 0, M + 12, x, side < 0 ? 5 : 3, M + 12);
            put(level, chunk, CHISELED, x, 2, M + 12);
            stair(level, chunk, STAIR, AHEAD, Half.BOTTOM, x, 0, M + 11);
            if (side < 0) {
                stair(level, chunk, STAIR, AHEAD, Half.TOP, x, 5, M + 11);
                fill(level, chunk, CUT, x, 6, M + 11, x + 3, 6, M + 13);
            }
        }
        light(level, chunk, 14, C, 7, M);
        light(level, chunk, 13, C - 9, 4, M - 5);
        light(level, chunk, 13, C + 9, 4, M - 5);
        light(level, chunk, 13, C + 9, 4, M + 5);
        light(level, chunk, 13, C - 9, 4, M + 5);
        light(level, chunk, 11, C, 5, M + 9);
    }

    private static int spine(int z) {
        return (int) Math.round(10.2 * Math.pow(1 - Math.pow(Math.abs(z - M) / 15.5, 2.5), 0.4));
    }

    private void bone(WorldGenLevel level, BoundingBox chunk, Direction.Axis axis, int x, int y, int z) {
        put(level, chunk, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis), x, y, z);
    }

    // For all of them

    /** @param end the last free block ahead */
    private void altar(WorldGenLevel level, BoundingBox chunk, int end, int narrower) {
        int half = 4 - narrower;
        fill(level, chunk, SMOOTH, C - half, 0, end - 2, C + half, 0, end);
        for (int x = C - half + 1; x < C + half; x++) {
            stair(level, chunk, STAIR, AHEAD, Half.BOTTOM, x, 0, end - 3);
        }
        for (int side : new int[] {-1, 1}) {
            put(level, chunk, CUT, C + side * half, 0, end - 3);
            put(level, chunk, Blocks.DECORATED_POT, C + side * half, 1, end - 3);
            put(level, chunk, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true), C + side, 2, end);
        }
        generateAirBox(level, chunk, C - 1, 1, end - 1, C + 1, 4, end);
        fill(level, chunk, CHISELED, C - 1, 1, end, C + 1, 1, end);
        put(level, chunk, COPPER, C, 1, end);
        put(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, BACK), C, 2, end);
        for (int side : new int[] {-1, 1}) {
            put(level, chunk, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true), C + side, 2, end);
        }
    }

    /** Sand that came in at a corner, in an even slope. */
    private void drift(WorldGenLevel level, BoundingBox chunk, int cornerX, int cornerZ, double high) {
        int reach = (int) high + 2;
        for (int x = cornerX - reach; x <= cornerX + reach; x++) {
            for (int z = cornerZ - reach; z <= cornerZ + reach; z++) {
                double top = high - 1.02 * Math.hypot(x - cornerX, z - cornerZ) + 0.7 * noise(x, z, 3, 3, 73);
                for (int y = 0; y < top; y++) {
                    if (isFree(level, chunk, x, y, z)) {
                        put(level, chunk, chance(x, y, z, 14) == 0 ? SMOOTH : Blocks.SAND, x, y, z);
                    }
                }
            }
        }
    }

    private void lantern(WorldGenLevel level, BoundingBox chunk, int x, int y, int z) {
        put(level, chunk, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), x, y, z);
    }

    private void light(WorldGenLevel level, BoundingBox chunk, int bright, int x, int y, int z) {
        if (isFree(level, chunk, x, y, z)) {
            put(level, chunk, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, bright), x, y, z);
        }
    }
}
