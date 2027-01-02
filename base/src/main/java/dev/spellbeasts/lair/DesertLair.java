package dev.spellbeasts.lair;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.util.ModBlocks;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.material.MapColor;
import org.jspecify.annotations.Nullable;

/**
 * The skeleton of something huge that had spikes along its back. It lies flat on the sand as it died: from the skull its backbone
 * bends round the gate of a buried temple, runs over the hall below, and ends in a curved tail. The stairs end at a wall; the hall is
 * round the corner. It is round and was dug under the chest, so the bones in its roof are the ones that one walks past above: the
 * backbone sticks through the dome, and the ribs go from it through the sand and down the walls.
 */
final class DesertLair extends LairDesign {
    /** Here and not in the piece, because this class is loaded while the game starts, and later it is too late. */
    private static final StructurePieceType PIECE = Lairs.piece("lair_desert", Piece::new);
    /** Charred black, and mostly ash: it takes four bones to make one, but only two bone meal come out of it. {@code art/petrified_bone.py} paints it. */
    static final Block BONE = ModBlocks.register("petrified_bone", RotatedPillarBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.BONE_BLOCK).mapColor(MapColor.COLOR_BLACK));

    static {
        ModItems.register("petrified_bone", properties -> new BlockItem(BONE, properties), new Item.Properties().useBlockDescriptionPrefix());
    }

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
    private record Stone(LairPiece.Mix wall, LairPiece.Mix foot, LairPiece.Mix ruin, Block cut, Block chiseled, Block smooth, Block stairs, Block slab,
                         Block post, Block sand, Block dome) {
        // Smooth stone for whatever one sees from below: other sandstone has a rough side there, which looks like a mistake.
        static final Stone YELLOW = new Stone(LairPiece.Mix.of(Blocks.SMOOTH_SANDSTONE), LairPiece.Mix.of(Blocks.CUT_SANDSTONE),
                LairPiece.Mix.of(Blocks.SANDSTONE, Blocks.CUT_SANDSTONE),
                Blocks.CUT_SANDSTONE, Blocks.CHISELED_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE_STAIRS, Blocks.SANDSTONE_SLAB,
                Blocks.SANDSTONE_WALL, Blocks.SAND, Blocks.SMOOTH_SANDSTONE_STAIRS);
        static final Stone RED = new Stone(LairPiece.Mix.of(Blocks.SMOOTH_RED_SANDSTONE), LairPiece.Mix.of(Blocks.CUT_RED_SANDSTONE),
                LairPiece.Mix.of(Blocks.RED_SANDSTONE, Blocks.CUT_RED_SANDSTONE),
                Blocks.CUT_RED_SANDSTONE, Blocks.CHISELED_RED_SANDSTONE, Blocks.SMOOTH_RED_SANDSTONE, Blocks.RED_SANDSTONE_STAIRS, Blocks.RED_SANDSTONE_SLAB,
                Blocks.RED_SANDSTONE_WALL, Blocks.RED_SAND, Blocks.SMOOTH_RED_SANDSTONE_STAIRS);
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
        private static final Arena HALL = new Arena(C, FLOOR, 53, 13, 13, 5, 11, ALTAR);
        private static final int RIGHT = C + 10;
        /** The backbone as one looks down on it: across, its highest block, along. */
        private static final LandPiece.Way SPINE = new LandPiece.Way(1.6, 0, smooth(new double[][] {{C, 2, 11}, {C - 5, 2, 14}, {C - 10, 2, 19}, {C - 11, 2, 26}, {C - 8, 2, 33},
                {C - 2, 2, 39}, {C, 2, 46}, {C + 1, 2, 54}, {C, 2, 62}, {C + 2, 2, 68}, {C + 7, 1, 73}, {C + 13, 0, 74}, {C + 16, -2, 70}}));
        /** Its lowest block over the hall, where it sticks through the dome. */
        private static final int UNDERSIDE = -4;
        /** The middle of each pair of ribs. */
        private static final int[] RIBS = {44, 50, 56, 62};
        /** How far along the backbone the spikes stand, and how high they are. */
        private static final int[][] SPIKES = {{8, 3}, {15, 4}, {22, 4}, {29, 5}, {36, 5}, {43, 6}, {50, 6}, {57, 6}, {64, 5}, {71, 4}, {78, 3}};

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
            path(level, chunk, stone.wall, 33, 1, 27, 9, 2.6);
            path(level, chunk, stone.wall, 27, 9, C, STAIRS - 1, 3.2);
            masonry(level, chunk);
            stairs(level, chunk);
            landing(level, chunk);
            hall(level, chunk);
            gate(level, chunk);
            ribs(level, chunk);
            backbone(level, chunk);
            spikes(level, chunk);
            skull(level, chunk);
            camp(level, chunk);
        }

        // The land

        /** Moves the sand off the stairs and the backbone, and heaps it over the roof of the hall. */
        private void dunes(WorldGenLevel level, BoundingBox chunk) {
            for (int x = 0; x <= 2 * C; x++) {
                for (int z = 0; z <= LENGTH; z++) {
                    int ground = ground(x, z);
                    if (ground == ELSEWHERE) {
                        continue;
                    }
                    int away = Math.min(stepsAway(x, z, C - 3, STAIRS - 3, C + 3, GATE + 1), Math.min(fromSpine(x, z), stepsAway(x, z, C - 4, 0, C + 4, 12)));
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
                        // There is sand on all of the roof.
                        least = Math.max(least, HALL.ceiling(x, z) + 3);
                    }
                    if (away <= 3) {
                        least = Math.max(least, -away);
                    }
                    // Of whatever lies here already, so that it doesn't show where the heap ends.
                    BlockState top = getBlock(level, x, ground - 1, z, chunk);
                    BlockState heap = top.isSolid() && !top.is(Blocks.BEDROCK) ? top : stone.sand.defaultBlockState();
                    for (int y = Math.max(ground, HALL.ceiling(C + 13, HALL.z())); y < Math.min(1, Math.round(least)); y++) {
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
                    // Sand has blown in from above, less and less of it.
                    boolean isBuried = Math.abs(x - C) > step / 2;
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
            // A band of darker stone along both walls.
            for (int step = 0; step < STEPS; step++) {
                for (int side : new int[] {-3, 3}) {
                    put(level, chunk, step % 4 == 2 ? stone.chiseled : stone.cut, C + side, 1 - step, STAIRS + step);
                }
            }
        }

        /** The landing and the way from there to the hall. */
        private static boolean isWay(int x, int z) {
            return x <= RIGHT - 2 && (x >= C - 2 && z >= LANDING && z <= FRONT - 4 || x >= RIGHT - 6 && z > FRONT - 4 && z <= FRONT + 4);
        }

        /** The stairs end at a wall with a picture of what lived here. The way on is to the right, and then left. */
        private void landing(WorldGenLevel level, BoundingBox chunk) {
            generateAirBox(level, chunk, C - 2, FLOOR, LANDING, RIGHT - 2, FLOOR + 3, FRONT - 4);
            generateAirBox(level, chunk, RIGHT - 6, FLOOR, FRONT - 3, RIGHT - 2, FLOOR + 3, FRONT + 4);
            floor(level, chunk, C - 2, LANDING, RIGHT - 2, FRONT - 4);
            floor(level, chunk, RIGHT - 6, FRONT - 3, RIGHT - 2, FRONT + 4);
            // A foot and a band along all walls, which goes on from the one beside the stairs.
            for (int x = C - 3; x <= RIGHT - 1; x++) {
                for (int z = LANDING - 1; z <= FRONT; z++) {
                    boolean isBeside = !isWay(x, z) && (isWay(x - 1, z) || isWay(x + 1, z) || isWay(x, z - 1) || isWay(x, z + 1));
                    if (isBeside && (z >= LANDING || Math.abs(x - C) > 2)) {
                        put(level, chunk, stone.cut, x, FLOOR, z);
                        put(level, chunk, (x + z) % 4 == 0 ? stone.chiseled : stone.cut, x, FLOOR + 2, z);
                    }
                }
            }
            int wall = FRONT - 3;
            for (int x = C - 2; x <= C + 2; x++) {
                put(level, chunk, Math.abs(x - C) == 2 ? stone.cut : stone.chiseled, x, FLOOR + 1, wall);
                put(level, chunk, x == C ? stone.chiseled : stone.smooth, x, FLOOR + 2, wall);
            }
            put(level, chunk, copper(), C - 1, FLOOR + 2, wall);
            put(level, chunk, copper(), C + 1, FLOOR + 2, wall);
            hang(level, chunk, Blocks.LANTERN, C - 2, FLOOR + 3, LANDING + 1);
            // The doorway into the hall.
            for (int x : new int[] {RIGHT - 6, RIGHT - 2}) {
                fill(level, chunk, stone.cut, x, FLOOR, FRONT - 2, x, FLOOR + 2, FRONT - 2);
                put(level, chunk, stone.chiseled, x, FLOOR + 3, FRONT - 2);
            }
            skull(level, chunk, RIGHT - 2, FLOOR, LANDING, 3);
            put(level, chunk, Blocks.COBWEB, RIGHT - 2, FLOOR + 3, LANDING);
            put(level, chunk, Blocks.DECORATED_POT, RIGHT - 2, FLOOR, LANDING + 1);
        }

        private void floor(WorldGenLevel level, BoundingBox chunk, int x0, int z0, int x1, int z1) {
            mix(level, chunk, stone.wall, x0, FLOOR - 1, z0, x1, FLOOR - 1, z1);
        }

        private void hall(WorldGenLevel level, BoundingBox chunk) {
            HALL.hollow(this, level, chunk, stone.wall, null);
            for (int x = C - 13; x <= C + 13; x++) {
                for (int z = HALL.z() - 13; z <= HALL.z() + 13; z++) {
                    if (HALL.isIn(x, z) && isHere(chunk, x, z)) {
                        // Rings of light and dark stone.
                        double out = Math.hypot(x - C, z - HALL.z());
                        for (int y = HALL.ceiling(x, z); y < HALL.ceiling(x, z) + 3 && y < -1; y++) {
                            put(level, chunk, y == HALL.floor() + HALL.wall() ? stone.chiseled : y % 2 == 0 ? stone.smooth : stone.cut, x, y, z);
                        }
                        if (out < 10.5) {
                            put(level, chunk, stone.sand, x, FLOOR - 1, z);
                        }
                    }
                }
            }
            // Darker at the foot, with a band of pictures at the height of the eyes.
            HALL.rim(this, level, chunk, (x, z, out) -> {
                mix(level, chunk, stone.foot, x, FLOOR, z);
                fill(level, chunk, stone.smooth, x, FLOOR + 1, z, x, FLOOR + 2, z);
                put(level, chunk, stone.cut, x, FLOOR + 4, z);
                put(level, chunk, HALL.fromRib(x, z, 12, 0) < 0.6 ? copper() : stone.chiseled, x, FLOOR + 3, z);
            });
            Rooms.soften(this, level, chunk, new int[] {C - 13, FLOOR + HALL.wall() - 1, HALL.z() - 13, C + 13, FLOOR + HALL.height(), HALL.z() + 13},
                    (x, y, z) -> HALL.isIn(x, z) && y < HALL.ceiling(x, z) ? 0 : 1, (x, y, z) -> y >= lowest(x, z), stone.dome);
            altar(level, chunk);
            for (int[] at : new int[][] {{0, 0}, {-7, -5}, {7, -5}, {-7, 5}, {7, 5}}) {
                put(level, chunk, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 11), C + at[0], FLOOR, HALL.z() + at[1]);
            }
            // Someone came this far.
            skull(level, chunk, C + 9, FLOOR, 60, 11);
            for (int z : new int[] {47, 53, 59}) {
                hang(level, chunk, Blocks.LANTERN, C, lowest(C, z) - 1, z);
            }
            for (int z : RIBS) {
                for (int side : new int[] {-1, 1}) {
                    boolean isEnd = z == RIBS[0] || z == RIBS[3];
                    for (int x : isEnd ? new int[] {C + side * 5} : new int[] {C + side * 4, C + side * 9}) {
                        hang(level, chunk, Blocks.LANTERN, x, HALL.ceiling(x, z) - 3, z);
                    }
                }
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
            skull(level, chunk, C, top + 1, ALTAR + 2, 0);
            for (int side : new int[] {-1, 1}) {
                candles(level, chunk, C + side, top + 1, ALTAR + 2, 3);
                fill(level, chunk, stone.cut, C + side * 3, top, ALTAR + 1, C + side * 3, top + 1, ALTAR + 1);
                put(level, chunk, stone.chiseled, C + side * 3, top + 2, ALTAR + 1);
                put(level, chunk, Blocks.DECORATED_POT, C + side * 5, top, ALTAR + 1);
            }
        }

        /** What still stands of the front of the temple, in the middle of the ribs. */
        private void gate(WorldGenLevel level, BoundingBox chunk) {
            // Low walls along the open stairs, lower and lower towards the outside.
            for (int z = STAIRS - 1; z < GATE; z++) {
                for (int side : new int[] {-3, 3}) {
                    int height = (z - STAIRS + 2) / 3;
                    if (height > 0) {
                        mix(level, chunk, stone.ruin, C + side, 0, z, C + side, height - 1, z);
                    } else {
                        put(level, chunk, stone.slab, C + side, 0, z);
                    }
                }
            }
            mix(level, chunk, stone.ruin, C - 4, -2, GATE, C + 4, 1, GATE + 1);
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
                mix(level, chunk, stone.ruin, C - 4 + i, 2, GATE, C - 4 + i, heights[i], GATE);
                if (heights[i] >= 2) {
                    put(level, chunk, stone.slab, C - 4 + i, heights[i] + 1, GATE);
                }
            }
        }

        // The skeleton

        /** Goes through all points without a corner. */
        private static double[][] smooth(double[][] points) {
            double[][] line = new double[(points.length - 1) * 4 + 1][3];
            for (int i = 0; i < line.length; i++) {
                for (int k = 0; k < 3; k++) {
                    int at = i / 4;
                    line[i][k] = Mth.catmullrom(i % 4 / 4F, (float) points[Math.max(at - 1, 0)][k], (float) points[at][k],
                            (float) points[Math.min(at + 1, points.length - 1)][k], (float) points[Math.min(at + 2, points.length - 1)][k]);
                }
            }
            return line;
        }

        /** Steps from this place to the backbone, or many. */
        private static int fromSpine(int x, int z) {
            LandPiece.Step step = SPINE.at(x, z, 14);
            return step == null ? 99 : (int) Math.max(0, step.away() - 1);
        }

        /** The backbone in this column, or null beside it. Each of its bones is wider at one end, and the last ones are thin. */
        private static LandPiece.@Nullable Step spine(int x, int z) {
            LandPiece.Step step = SPINE.at(x, z, 1.4);
            return step != null && step.away() <= (isKnot(step) ? 2.9 : 1.7) - Math.max(0, step.along() - 72) * 0.09 ? step : null;
        }

        private static boolean isKnot(LandPiece.Step step) {
            return Mth.positiveModulo(step.along(), 3) < 1.2;
        }

        /** Where it crosses this row of the hall. */
        private static int spineX(int z) {
            int nearest = C;
            for (int x = C - 4; x <= C + 4; x++) {
                nearest = SPINE.at(x, z, 9).away() < SPINE.at(nearest, z, 9).away() ? x : nearest;
            }
            return nearest;
        }

        private void bone(WorldGenLevel level, BoundingBox chunk, Direction.Axis axis, int x, int y, int z) {
            put(level, chunk, BONE.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis), x, y, z);
        }

        /** Half in the sand all the way. Over the hall it is as thick as the roof, so that one sees the same bones from below. */
        private void backbone(WorldGenLevel level, BoundingBox chunk) {
            for (int x = 0; x <= 2 * C; x++) {
                for (int z = 11; z <= LENGTH; z++) {
                    LandPiece.Step step = isHere(chunk, x, z) ? spine(x, z) : null;
                    if (step == null) {
                        continue;
                    }
                    int top = step.floor() - (step.away() > 1.2 ? 1 : 0) - (step.away() > 2 ? 1 : 0);
                    int bottom = HALL.isIn(x, z) ? Math.min(-1, lowest(x, z)) : step.floor() - 3;
                    for (int y = bottom; y <= top; y++) {
                        bone(level, chunk, isKnot(step) ? Direction.Axis.Y : Direction.Axis.Z, x, y, z);
                    }
                }
            }
        }

        /** Leaning back, and thinner towards the top. Low, so that the backbone still reads as one line that lies flat. */
        private void spikes(WorldGenLevel level, BoundingBox chunk) {
            for (int[] spike : SPIKES) {
                double[][] line = SPINE.points();
                int i = 1;
                double left = spike[0];
                for (; i < line.length - 1 && left > Math.hypot(line[i][0] - line[i - 1][0], line[i][2] - line[i - 1][2]); i++) {
                    left -= Math.hypot(line[i][0] - line[i - 1][0], line[i][2] - line[i - 1][2]);
                }
                double alongX = line[i][0] - line[i - 1][0];
                double alongZ = line[i][2] - line[i - 1][2];
                double length = Math.hypot(alongX, alongZ);
                int high = spike[1];
                for (int up = 0; up < high; up++) {
                    double part = up / (double) high;
                    double half = 0.5 + (1 - part) * Math.min(1.5, high * 0.3);
                    double back = left + part * part * high * 0.5;
                    double midX = line[i - 1][0] + alongX / length * back;
                    double midZ = line[i - 1][2] + alongZ / length * back;
                    for (int x = Mth.floor(midX - 3); x <= Mth.ceil(midX + 3); x++) {
                        for (int z = Mth.floor(midZ - 3); z <= Mth.ceil(midZ + 3); z++) {
                            double along = Math.abs((x - midX) * alongX + (z - midZ) * alongZ) / length;
                            double across = Math.abs((x - midX) * alongZ - (z - midZ) * alongX) / length;
                            if (along <= half && across <= (0.6)) {
                                bone(level, chunk, Direction.Axis.Y, x, (int) Math.round(line[i][1]) + up, z);
                            }
                        }
                    }
                }
            }
        }

        /** The lowest bone under the roof of the hall in this column, or the roof itself where there is none. */
        private static int lowest(int x, int z) {
            int top = HALL.ceiling(x, z);
            LandPiece.Step step = spine(x, z);
            int lowest = step == null ? top : Math.min(top, UNDERSIDE - (isKnot(step) && step.away() < 1.2 ? 1 : 0));
            for (int middle : RIBS) {
                int side = x < C ? -1 : 1;
                int fromWall = Math.abs(z - middle) > 1 ? 0 : Math.abs(HALL.side(z, side) - x);
                if (fromWall > 0 && (fromWall < 4 || z == middle)) {
                    // Down to the roof of the next column towards the wall, so that it never falls apart into single blocks.
                    lowest = Math.min(lowest, Math.min(fromWall == 1 ? top : HALL.ceiling(x + side, z), top - (z == middle && top > FLOOR + 6 ? 2 : 1)));
                }
            }
            return lowest;
        }

        /**
         * Four pairs, three blocks thick at the wall and thinner towards the backbone. They end high up on the wall. Where they leave the
         * backbone they still lie above the sand.
         */
        private void ribs(WorldGenLevel level, BoundingBox chunk) {
            for (int middle : RIBS) {
                int spine = spineX(middle);
                for (int z = middle - 1; z <= middle + 1; z++) {
                    for (int side : new int[] {-1, 1}) {
                        int wall = HALL.side(z, side);
                        for (int y = FLOOR + (z == middle ? 3 : 4); y <= HALL.ceiling(wall - side, z); y++) {
                            bone(level, chunk, Direction.Axis.Y, wall, y, z);
                        }
                        for (int x = wall - side; x != spine; x -= side) {
                            int top = 2 - Math.max(0, Math.abs(x - spine) - 2) / 2 - (z == middle ? 0 : 1);
                            for (int y = lowest(x, z); y < Math.max(HALL.ceiling(x, z), Math.abs(x - spine) < 9 ? top + 1 : 0); y++) {
                                bone(level, chunk, Direction.Axis.X, x, y, z);
                            }
                        }
                    }
                }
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
            lie(level, chunk, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false), 30, 14);
            lie(level, chunk, Blocks.STRIPPED_ACACIA_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z), 32, 14);
            lie(level, chunk, Blocks.BARREL.defaultBlockState(), 31, 16);
            lie(level, chunk, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 11), 29, 12);
            lie(level, chunk, Blocks.DEAD_BUSH.defaultBlockState(), 5, 14);
            lie(level, chunk, Blocks.DEAD_BUSH.defaultBlockState(), 30, 26);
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

        private void candles(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, int count) {
            put(level, chunk, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, Math.min(4, count)).setValue(CandleBlock.LIT, true), x, y, z);
        }
    }
}
