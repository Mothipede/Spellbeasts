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
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * The skeleton of something huge, half in the sand. The stairs of a buried temple go down under its neck and end at a wall; the hall is
 * round the corner. It is round, because it was built into the chest: the ribs that stand in the sand outside come down through
 * its roof and along its wall to the floor, and through the glass in the roof one sees where they meet.
 */
final class DesertLair extends LairDesign {
    /** Here and not in the piece, because this class is loaded while the game starts, and later it is too late. */
    private static final StructurePieceType PIECE = Lairs.piece("lair_desert", Piece::new);

    DesertLair() {
        super("desert", BeastGroup.DESERT);
    }

    @Override
    protected OptionalInt height(Site site) {
        return site.level(-13, -Piece.STAIRS, 13, Piece.HALL.z() + 15 - Piece.STAIRS, 5);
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
                         Block post, Block sand, Block dark) {
        static final Stone YELLOW = new Stone(LairPiece.Mix.of(Blocks.SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE),
                LairPiece.Mix.of(Blocks.CUT_SANDSTONE, Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE),
                LairPiece.Mix.of(Blocks.SMOOTH_SANDSTONE, Blocks.SAND, Blocks.CUT_SANDSTONE, Blocks.SANDSTONE),
                Blocks.CUT_SANDSTONE, Blocks.CHISELED_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE_STAIRS, Blocks.SANDSTONE_SLAB,
                Blocks.SANDSTONE_WALL, Blocks.SAND, Blocks.MUD_BRICKS);
        static final Stone RED = new Stone(LairPiece.Mix.of(Blocks.RED_SANDSTONE, Blocks.CUT_RED_SANDSTONE, Blocks.SMOOTH_RED_SANDSTONE, Blocks.TERRACOTTA),
                LairPiece.Mix.of(Blocks.CUT_RED_SANDSTONE, Blocks.TERRACOTTA, Blocks.RED_SANDSTONE, Blocks.TERRACOTTA),
                LairPiece.Mix.of(Blocks.SMOOTH_RED_SANDSTONE, Blocks.RED_SAND, Blocks.CUT_RED_SANDSTONE, Blocks.TERRACOTTA),
                Blocks.CUT_RED_SANDSTONE, Blocks.CHISELED_RED_SANDSTONE, Blocks.SMOOTH_RED_SANDSTONE, Blocks.RED_SANDSTONE_STAIRS, Blocks.RED_SANDSTONE_SLAB,
                Blocks.RED_SANDSTONE_WALL, Blocks.RED_SAND, Blocks.TERRACOTTA);
    }

    static final class Piece extends LairPiece {
        /** The middle, across. */
        private static final int C = 20;
        /** Where the stairs begin, and the door is. */
        private static final int STAIRS = 18;
        private static final int LENGTH = 82;
        private static final int STEPS = 13;
        /** From here on the stairs have a roof. */
        private static final int GATE = STAIRS + 6;
        /** The height of one's feet down there. */
        private static final int FLOOR = -STEPS;
        private static final int LANDING = STAIRS + STEPS;
        /** The room in front of the hall ends here. */
        private static final int FRONT = 39;
        private static final int ALTAR = 64;
        private static final Arena HALL = new Arena(C, FLOOR, 53, 13, 13, 7, 11, ALTAR);
        /** How far the glass in the middle of the roof reaches. The top of the roof is level with the sand. */
        private static final double EYE = 4.6;
        private static final int RIGHT = C + 10;
        /** Where the skeleton ends. */
        private static final int TAIL = 80;
        /** Height of the backbone at some places along the way. */
        private static final int[][] SPINE = {{10, 5}, {14, 7}, {20, 9}, {30, 9}, {38, 10}, {46, 11}, {56, 11}, {64, 9}, {70, 6}, {75, 2}, {80, -1}};

        private static final Layout LAYOUT = new Layout(C, C, STEPS + 4, 18, STAIRS, LENGTH - STAIRS,
                new BlockPos(C, 0, STAIRS - 2), new BlockPos(C, FLOOR, HALL.z()), 15);

        private final boolean isRed;
        private final Stone stone;

        Piece(BlockPos door, Direction ahead, boolean isRed) {
            super(PIECE, LAYOUT, door, ahead);
            this.isRed = isRed;
            stone = isRed ? Stone.RED : Stone.YELLOW;
        }

        Piece(CompoundTag tag) {
            super(PIECE, LAYOUT, tag);
            isRed = tag.getBooleanOr("Red", false);
            stone = isRed ? Stone.RED : Stone.YELLOW;
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putBoolean("Red", isRed);
        }

        @Override
        Arena arena() {
            return HALL;
        }

        @Override
        protected void build(WorldGenLevel level, BoundingBox chunk) {
            dunes(level, chunk);
            path(level, chunk, stone.trodden, 7, 1, 13, 9, 2.6);
            path(level, chunk, stone.trodden, 13, 9, C, STAIRS - 1, 3.2);
            masonry(level, chunk);
            stairs(level, chunk);
            landing(level, chunk);
            hall(level, chunk);
            eye(level, chunk);
            gate(level, chunk);
            backbone(level, chunk);
            ribs(level, chunk);
            skull(level, chunk);
            camp(level, chunk);
        }

        // The land

        /** Moves the sand off the stairs and the glass, and heaps it over the roof of the hall. */
        private void dunes(WorldGenLevel level, BoundingBox chunk) {
            for (int x = 0; x <= 2 * C; x++) {
                for (int z = 0; z <= LENGTH; z++) {
                    int ground = ground(x, z);
                    if (ground == ELSEWHERE) {
                        continue;
                    }
                    int away = Math.min(stepsAway(x, z, C - 3, STAIRS - 3, C + 3, GATE + 1), Math.min(Math.max(0, (int) Math.round(fromEye(x, z) - EYE - 1.5)), stepsAway(x, z, C - 4, 0, C + 4, 12)));
                    int highest = Math.max(0, away - 1);
                    for (int y = highest; y < ground; y++) {
                        put(level, chunk, Blocks.AIR, x, y, z);
                    }
                    // Low, uneven hills over the roof of the hall and around the skull. A little higher than the roof everywhere.
                    double wave = 0.8 * Math.sin(x * 0.55 + z * 0.2) + 0.7 * Math.sin(z * 0.42 - x * 0.25 + 1);
                    int overHall = stepsAway(x, z, C - 13, LANDING, C + 13, HALL.z() + 13);
                    int overSkull = stepsAway(x, z, C - 3, 1, C + 3, 12);
                    double least = Math.max(overHall < 3 ? Math.max(-3, -2 + wave) : -2 + wave - 0.7 * (overHall - 2), overSkull < 2 ? 0 : wave / 2 - 0.6 * overSkull);
                    if (HALL.isIn(x, z)) {
                        // The roof is never bare.
                        least = Math.max(least, HALL.ceiling(x, z) + 2);
                    }
                    if (away <= 3) {
                        least = Math.max(least, -away);
                    }
                    // Of whatever lies here already, so that it doesn't show where the heap ends.
                    BlockState top = getBlock(level, x, ground - 1, z, chunk);
                    BlockState heap = top.isSolid() && !top.is(Blocks.BEDROCK) ? top : stone.sand.defaultBlockState();
                    for (int y = Math.max(ground, HALL.ceiling(C + 13, HALL.z())); y < Math.min(0, Math.round(least)); y++) {
                        put(level, chunk, heap, x, y, z);
                    }
                }
            }
        }

        /** Steps from this place to the rectangle. */
        private static int stepsAway(int x, int z, int x0, int z0, int x1, int z1) {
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
            mix(level, chunk, stone.wall, C - 3, FLOOR - 2, LANDING - 1, RIGHT - 1, FLOOR + 5, FRONT + 1);
            HALL.shell(this, level, chunk, stone.wall, 3, null);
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
            generateAirBox(level, chunk, C - 2, FLOOR, LANDING, RIGHT - 2, FLOOR + 3, FRONT - 4);
            generateAirBox(level, chunk, RIGHT - 6, FLOOR, FRONT - 3, RIGHT - 2, FLOOR + 3, FRONT + 4);
            floor(level, chunk, C - 2, LANDING, RIGHT - 2, FRONT - 4);
            floor(level, chunk, RIGHT - 6, FRONT - 3, RIGHT - 2, FRONT + 4);
            int wall = FRONT - 3;
            for (int x = C - 2; x <= C + 2; x++) {
                put(level, chunk, Math.abs(x - C) == 2 ? stone.cut : stone.chiseled, x, FLOOR + 1, wall);
                put(level, chunk, x == C ? stone.chiseled : stone.smooth, x, FLOOR + 2, wall);
            }
            put(level, chunk, copper(), C - 1, FLOOR + 2, wall);
            put(level, chunk, copper(), C + 1, FLOOR + 2, wall);
            hang(level, chunk, C - 2, FLOOR + 3, LANDING + 1);
            // The doorway into the hall.
            for (int x : new int[] {RIGHT - 6, RIGHT - 2}) {
                fill(level, chunk, stone.cut, x, FLOOR, FRONT - 2, x, FLOOR + 2, FRONT - 2);
                put(level, chunk, stone.chiseled, x, FLOOR + 3, FRONT - 2);
            }
            skullOn(level, chunk, RIGHT - 2, FLOOR, LANDING, 3);
            put(level, chunk, Blocks.COBWEB, RIGHT - 2, FLOOR + 3, LANDING);
            put(level, chunk, Blocks.DECORATED_POT, RIGHT - 2, FLOOR, LANDING + 1);
        }

        private void floor(WorldGenLevel level, BoundingBox chunk, int x0, int z0, int x1, int z1) {
            mix(level, chunk, stone.trodden, x0, FLOOR - 1, z0, x1, FLOOR - 1, z1);
        }

        private void hall(WorldGenLevel level, BoundingBox chunk) {
            HALL.hollow(this, level, chunk, stone.trodden, stone.slab);
            for (int x = C - 13; x <= C + 13; x++) {
                for (int z = HALL.z() - 13; z <= HALL.z() + 13; z++) {
                    if (HALL.isIn(x, z) && isHere(chunk, x, z)) {
                        // Rings and rays in the roof, and a ring in the floor below the glass.
                        double out = fromEye(x, z);
                        boolean isLine = out > 8.4 && out < 9.5 || HALL.fromRib(x, z, 12, 0.5) < 0.55;
                        put(level, chunk, isLine ? stone.cut : stone.smooth, x, HALL.ceiling(x, z), z);
                        if (out > EYE + 1 && out < EYE + 2) {
                            put(level, chunk, HALL.fromRib(x, z, 12, 0.5) < 0.55 ? stone.chiseled : stone.cut, x, FLOOR - 1, z);
                        }
                    }
                }
            }
            // Darker at the foot, with a band of pictures at the height of the eyes.
            HALL.rim(this, level, chunk, (x, z, out) -> {
                mix(level, chunk, stone.foot, x, FLOOR, z);
                // Darker than bone, so that the ribs stand out.
                fill(level, chunk, stone.dark, x, FLOOR + 1, z, x, HALL.ceiling(x, z) - 1, z);
                put(level, chunk, HALL.fromRib(x, z, 12, 0) < 0.6 ? copper() : stone.chiseled, x, FLOOR + 3, z);
            });
            altar(level, chunk);
            // Someone came this far.
            skullOn(level, chunk, C + 9, FLOOR, 60, 11);
            for (int[] at : new int[][] {{-9, -3}, {9, -3}, {-9, 3}, {9, 3}, {-4, -9}, {4, -9}, {-4, 9}, {4, 9}}) {
                int z = HALL.z() + at[1];
                int top = HALL.ceiling(C + at[0], z) - 1;
                put(level, chunk, Blocks.IRON_CHAIN, C + at[0], top, z);
                hang(level, chunk, C + at[0], top - 1, z);
            }
        }

        /** In the wall at the far end, between the last two ribs. */
        private void altar(WorldGenLevel level, BoundingBox chunk) {
            int top = HALL.sill();
            HALL.sill(this, level, chunk, stone.foot, stone.cut.defaultBlockState(), stone.stairs);
            put(level, chunk, copper(), C - 1, FLOOR + 1, ALTAR);
            put(level, chunk, copper(), C + 1, FLOOR + 1, ALTAR);
            fill(level, chunk, stone.chiseled, C - 1, top, ALTAR + 2, C + 1, top, ALTAR + 2);
            put(level, chunk, copper(), C, top, ALTAR + 2);
            skullOn(level, chunk, C, top + 1, ALTAR + 2, 0);
            for (int side : new int[] {-1, 1}) {
                candles(level, chunk, C + side, top + 1, ALTAR + 2, 2 + chance(C + side, 9, ALTAR + 2, 3));
                fill(level, chunk, stone.cut, C + side * 3, top, ALTAR + 1, C + side * 3, top + 1, ALTAR + 1);
                put(level, chunk, stone.chiseled, C + side * 3, top + 2, ALTAR + 1);
                put(level, chunk, Blocks.DECORATED_POT, C + side * 5, top, ALTAR + 1);
            }
        }

        private static double fromEye(int x, int z) {
            return Math.hypot(x - C, z - HALL.z());
        }

        /** Glass in the roof, right under the backbone. From outside it is a ring of old stone in the sand. */
        private void eye(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 6; x <= C + 6; x++) {
                for (int z = HALL.z() - 6; z <= HALL.z() + 6; z++) {
                    double out = fromEye(x, z);
                    if (out <= EYE) {
                        for (int y = HALL.ceiling(x, z) - 1; y < -1; y++) {
                            put(level, chunk, Blocks.AIR, x, y, z);
                        }
                        put(level, chunk, Blocks.GLASS, x, -1, z);
                    } else if (out <= EYE + 1.1) {
                        fill(level, chunk, stone.cut, x, HALL.ceiling(x, z), z, x, -1, z);
                        if (chance(x, 10, z, 3) > 0) {
                            put(level, chunk, stone.slab, x, 0, z);
                        }
                    }
                }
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

        private void bone(WorldGenLevel level, BoundingBox chunk, Direction.Axis axis, int x, int y, int z) {
            put(level, chunk, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis), x, y, z);
        }

        private void backbone(WorldGenLevel level, BoundingBox chunk) {
            int before = (int) Math.round(back(10));
            for (int z = 10; z < TAIL; z++) {
                int y = (int) Math.round(back(z));
                boolean isBody = z > 36 && z < 72;
                // Steps are filled up, so that it never falls apart into single blocks.
                for (int between = Math.min(y, before); between <= Math.max(y, before); between++) {
                    bone(level, chunk, Direction.Axis.Z, C, between, z);
                }
                before = y;
                if (z < 74) {
                    bone(level, chunk, Direction.Axis.Z, C, y - 1, z);
                }
                if (isBody || z % 2 == 0 && z < 76) {
                    bone(level, chunk, Direction.Axis.X, C - 1, y, z);
                    bone(level, chunk, Direction.Axis.X, C + 1, y, z);
                }
                if (z % 2 == 0) {
                    bone(level, chunk, Direction.Axis.Y, C, y + 1, z);
                    if (isBody && z % 4 == 0) {
                        bone(level, chunk, Direction.Axis.Y, C, y + 2, z);
                    }
                }
            }
            // The hips.
            for (int side : new int[] {-1, 1}) {
                for (int i = 1; i <= 5; i++) {
                    int y = (int) Math.round(back(72)) + 1 - i;
                    bone(level, chunk, Direction.Axis.X, C + side * i, y, 72);
                    bone(level, chunk, Direction.Axis.X, C + side * i, y, 73);
                    bone(level, chunk, Direction.Axis.X, C + side * i, y - 1, 72);
                }
            }
        }

        /** Five pairs hold the hall, and a short one before and behind them ends in the sand. Some have broken off outside. */
        private void ribs(WorldGenLevel level, BoundingBox chunk) {
            for (int i = -3; i <= 3; i++) {
                for (int side : new int[] {-1, 1}) {
                    // 0 is whole, 1 has a gap, 2 ends in the air.
                    int broken = side < 0 && i == 1 ? 1 : side > 0 && i == -1 ? 2 : 0;
                    for (int z : new int[] {HALL.z() + 5 * i, HALL.z() + 5 * i + (i > 0 ? -1 : 1)}) {
                        boolean isInHall = Math.abs(i) < 3;
                        int foot = isInHall ? HALL.side(z, side) : C + side * 8;
                        arch(level, chunk, z, side, Math.abs(foot - C), broken);
                        if (isInHall) {
                            wall(level, chunk, z, side, foot);
                        }
                    }
                }
            }
        }

        /** From the backbone out to the sand. */
        private void arch(WorldGenLevel level, BoundingBox chunk, int z, int side, int wide, int broken) {
            for (double angle = 4; angle <= 90; angle++) {
                if (broken == 1 && angle > 48 && angle < 68 || broken == 2 && angle > 52) {
                    continue;
                }
                double cos = Math.cos(Math.toRadians(angle));
                // They sweep back a little on their way down.
                int at = z - (int) Math.round(2 * cos);
                double high = back(at);
                int x = C + side * (int) Math.round(wide * Math.pow(Math.sin(Math.toRadians(angle)), 0.85));
                int y = (int) Math.round((high + 1) * Math.pow(cos, 0.85)) - 1;
                boolean isFlat = angle < 45;
                bone(level, chunk, isFlat ? Direction.Axis.X : Direction.Axis.Y, x, y, at);
                bone(level, chunk, isFlat ? Direction.Axis.X : Direction.Axis.Y, isFlat ? x : x + side, isFlat ? y - 1 : y, at);
            }
            if (broken != 2) {
                foot(level, chunk, Blocks.BONE_BLOCK, C + side * wide, -2, z);
            }
        }

        /** The same rib below the sand: through the roof, down along the wall and a little way into the floor. */
        private void wall(WorldGenLevel level, BoundingBox chunk, int z, int side, int x) {
            for (int y = FLOOR - 1; y < 0; y++) {
                bone(level, chunk, Direction.Axis.Y, x, y, z);
                bone(level, chunk, Direction.Axis.Y, x + side, y, z);
            }
            // Above everybody's heads it bends in under the roof, towards the glass.
            bone(level, chunk, Direction.Axis.Y, x - side, HALL.ceiling(x - side, z) - 2, z);
            for (int in = 1; fromEye(x - side * in, z) > EYE + 1.1 && in < Math.abs(x - C); in++) {
                bone(level, chunk, Direction.Axis.X, x - side * in, HALL.ceiling(x - side * in, z) - (in < 4 ? 1 : 0), z);
            }
            for (int in = 1; in <= 3; in++) {
                bone(level, chunk, Direction.Axis.X, x - side * in, FLOOR - 1, z);
            }
        }

        /** From the tip of the snout to the back of the head: half its width and its height above the teeth. */
        private static final int[][] SKULL = {{1, 1}, {1, 2}, {2, 2}, {2, 2}, {2, 3}, {3, 3}, {3, 3}, {4, 5}, {4, 6}, {4, 6}, {4, 6}, {3, 5}, {2, 4}};

        /** The highest bone of a column of the skull, rounded off at the edges and with a ridge along the middle, or -1 beside it. */
        private static int skullTop(int across, int z) {
            int side = Math.abs(across);
            if (z < 0 || z >= SKULL.length || side > SKULL[z][0]) {
                return -1;
            }
            int half = SKULL[z][0];
            return SKULL[z][1] - (side == half ? half > 3 ? 2 : half > 1 ? 1 : 0 : side == half - 1 && half > 3 ? 1 : 0);
        }

        /** It lies on the sand and looks out to the front, with its upper teeth in the ground. It is hollow. */
        private void skull(WorldGenLevel level, BoundingBox chunk) {
            for (int z = 0; z < SKULL.length; z++) {
                int half = SKULL[z][0];
                for (int across = -half; across <= half; across++) {
                    int x = C + across;
                    int top = skullTop(across, z);
                    int around = Math.min(Math.min(skullTop(across - 1, z), skullTop(across + 1, z)), Math.min(skullTop(across, z - 1), skullTop(across, z + 1)));
                    for (int y = 1; y <= top; y++) {
                        if (y < top && y <= around) {
                            put(level, chunk, Blocks.AIR, x, y, z);
                        } else {
                            bone(level, chunk, Direction.Axis.Y, x, y, z);
                        }
                    }
                    boolean isCheek = z >= 9;
                    if (isCheek && around < 0) {
                        bone(level, chunk, Direction.Axis.Y, x, 0, z);
                    } else if (Math.abs(across) == half && z % 2 == 0) {
                        put(level, chunk, Blocks.DIORITE_WALL, x, 0, z);
                        foot(level, chunk, stone.smooth, x, -1, z);
                    } else {
                        put(level, chunk, Blocks.AIR, x, 0, z);
                    }
                }
            }
            for (int side : new int[] {-1, 1}) {
                // Eyes, with a brow over them.
                for (int z = 7; z <= 8; z++) {
                    put(level, chunk, Blocks.AIR, C + side * 4, 3, z);
                    put(level, chunk, Blocks.AIR, C + side * 4, 2, z);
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
            lie(level, chunk, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false), 10, 14);
            lie(level, chunk, Blocks.STRIPPED_ACACIA_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z), 8, 14);
            lie(level, chunk, Blocks.BARREL.defaultBlockState(), 9, 16);
            lie(level, chunk, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 5), 11, 12);
            lie(level, chunk, Blocks.DEAD_BUSH.defaultBlockState(), 28, 12);
            lie(level, chunk, Blocks.DEAD_BUSH.defaultBlockState(), 12, 26);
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
