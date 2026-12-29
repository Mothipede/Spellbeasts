package dev.spellbeasts.lair;

import dev.spellbeasts.beast.BeastGroup;
import java.util.Arrays;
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
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * A chapel that has sunk into the swamp up to its windows, with a tower that leans away from it and a graveyard beside it. From
 * the porch one looks at a wall; the stairs go down at its right end, into an aisle of the nave. The floor has given way there in
 * many places, and black water stands in the holes.
 */
final class SwampLair extends LairDesign {
    private static final StructurePieceType PIECE = Lairs.piece("lair_swamp", Piece::new);

    SwampLair() {
        super("swamp", BeastGroup.SWAMP);
    }

    @Override
    protected OptionalInt height(Site site) {
        int[] heights = new int[9];
        for (int i = 0; i < 9; i++) {
            int across = -16 + 16 * (i % 3);
            int in = -8 + 24 * (i / 3);
            heights[i] = site.surface(across, in);
            // The bed of a deep lake is too far down.
            if (heights[i] <= site.seaLevel() && site.ground(across, in) < site.seaLevel() - 7) {
                return OptionalInt.empty();
            }
        }
        Arrays.sort(heights);
        return heights[8] - heights[0] > 8 ? OptionalInt.empty() : OptionalInt.of(heights[4]);
    }

    @Override
    protected int tries() {
        return 8;
    }

    @Override
    public List<LairPiece> pieces(BlockPos door, Direction ahead, Holder<Biome> biome) {
        return List.of(new Piece(door, ahead, biome.is(Biomes.MANGROVE_SWAMP) ? 1 : biome.is(Biomes.MUSHROOM_FIELDS) ? 2 : 0));
    }

    /** What differs from swamp to swamp: the wood of the roof, and what grows over it all. */
    private record Look(LairPiece.Mix earth, Block turf, Block roof, Block roofStairs, Block roofSlab, Block log, Block plank, Block lid, Block fence) {
        static final Look[] ALL = {
                new Look(LairPiece.Mix.of(Blocks.MUD, Blocks.DIRT, Blocks.COARSE_DIRT), Blocks.GRASS_BLOCK, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_STAIRS,
                        Blocks.DARK_OAK_SLAB, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.DARK_OAK_PLANKS, Blocks.SPRUCE_TRAPDOOR, Blocks.DARK_OAK_FENCE),
                new Look(LairPiece.Mix.of(Blocks.MUD, Blocks.MUDDY_MANGROVE_ROOTS, Blocks.PACKED_MUD), Blocks.MUD, Blocks.MANGROVE_PLANKS, Blocks.MANGROVE_STAIRS,
                        Blocks.MANGROVE_SLAB, Blocks.STRIPPED_MANGROVE_LOG, Blocks.MANGROVE_PLANKS, Blocks.MANGROVE_TRAPDOOR, Blocks.SPRUCE_FENCE),
                new Look(LairPiece.Mix.of(Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.MUD), Blocks.MYCELIUM, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_STAIRS,
                        Blocks.DARK_OAK_SLAB, Blocks.STRIPPED_PALE_OAK_LOG, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_TRAPDOOR, Blocks.DARK_OAK_FENCE)};
    }

    static final class Piece extends WildPiece {
        private static final LairPiece.Mix WALL = LairPiece.Mix.of(Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.TUFF_BRICKS);
        /** Near the ground, where it is always wet. */
        private static final LairPiece.Mix FOOT = LairPiece.Mix.of(Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE, Blocks.TUFF_BRICKS, Blocks.STONE_BRICKS);
        private static final LairPiece.Mix FLOOR = LairPiece.Mix.of(Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.MUD_BRICKS, Blocks.PACKED_MUD, Blocks.CRACKED_STONE_BRICKS);
        private static final LairPiece.Mix BED = LairPiece.Mix.of(Blocks.MUD, Blocks.MOSSY_COBBLESTONE, Blocks.CLAY);
        private static final LairPiece.Mix TRODDEN = LairPiece.Mix.of(Blocks.PACKED_MUD, Blocks.COARSE_DIRT, Blocks.MUD, Blocks.ROOTED_DIRT, Blocks.GRAVEL);

        /** The middle, across. */
        private static final int C = 22;
        /** As far as the slope behind the graveyard reaches. */
        private static final int RIGHT = 50;
        /** The front of the chapel. */
        private static final int DOOR = 20;
        /** The height of one's feet in the nave. */
        private static final int FLOOR_Y = -5;
        /** The wall between the porch and the nave. */
        private static final int SCREEN = DOOR + 5;
        private static final int NAVE = SCREEN + 1;
        private static final int NAVE_END = NAVE + 26;
        private static final int APSE = NAVE_END + 1;
        private static final int LENGTH = 66;
        private static final int EAVES = 10;
        private static final int RIDGE = EAVES + 7;
        /** Where pillars stand on both sides of the nave. The last of a row lies in pieces if it is negative. */
        private static final int[] PILLARS = {NAVE + 3, NAVE + 8, NAVE + 13, NAVE + 18, NAVE + 23};
        /** The holes in the roof: how far from the middle, with the side, and along, and how wide. */
        private static final double[][] HOLES = {{4, NAVE + 10, 3.6}, {-9, NAVE + 20, 3.4}, {-3, NAVE + 3, 2.2}, {10, NAVE + 4, 2.4}, {1, NAVE_END - 3, 1.8}};
        private static final int TOWER_X = C - 14;
        private static final int TOWER_Z = DOOR + 3;
        private static final int BELFRY = 14;

        private final int kind;
        private final Look look;

        Piece(BlockPos door, Direction ahead, int kind) {
            super(PIECE, door, ahead, C, RIGHT - C, 10, 34, DOOR, LENGTH - DOOR);
            this.kind = kind;
            look = Look.ALL[kind];
        }

        Piece(CompoundTag tag) {
            super(PIECE, tag);
            kind = tag.getIntOr("Look", 0);
            look = Look.ALL[kind];
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putInt("Look", kind);
        }

        @Override
        public BlockPos entrance() {
            return new BlockPos(C, 0, DOOR - 3);
        }

        @Override
        public BlockPos home() {
            return new BlockPos(C, FLOOR_Y, NAVE + 16);
        }

        @Override
        public int homeRadius() {
            return 15;
        }

        @Override
        protected void build(WorldGenLevel level, BoundingBox chunk) {
            land(level, chunk);
            walls(level, chunk);
            roof(level, chunk);
            front(level, chunk);
            porch(level, chunk);
            nave(level, chunk);
            apse(level, chunk);
            tower(level, chunk);
            graveyard(level, chunk);
            posts(level, chunk);
            bareTree(level, chunk);
        }

        // The land

        /** Digs out the porch and the graves, and heaps mud round the walls where the swamp is deep. */
        private void land(WorldGenLevel level, BoundingBox chunk) {
            for (int x = 0; x <= RIGHT; x++) {
                for (int z = 0; z <= LENGTH; z++) {
                    int ground = ground(x, z);
                    if (ground == ELSEWHERE) {
                        continue;
                    }
                    double way = fromLine(new double[][] {{C - 9, 0}, {C - 2, 9}, {C, DOOR}}, x, z);
                    double yard = Math.min(way - 2.5, away(x, z, C + 14, NAVE - 3, 2 * C - 1, NAVE + 19));
                    double chapel = away(x, z, C - 13, DOOR, C + 13, NAVE_END + 2);
                    int highest = Math.max(0, (int) Math.round(Math.min(yard * 0.7, 1 + chapel)));
                    double rough = 1.4 * (noise(x, z, 4, 51) - 0.5);
                    int least = (int) Math.round(-Math.max(0, Math.min(yard * 0.8, chapel - 1)) + (Math.min(yard, chapel) > 0.5 ? rough : 0));
                    least = Math.min(least, 0);
                    for (int y = highest; y < ground; y++) {
                        put(level, chunk, Blocks.AIR, x, y, z);
                    }
                    if (highest < ground) {
                        put(level, chunk, look.turf, x, highest - 1, z);
                    } else if (least > ground && least > -4) {
                        mix(level, chunk, look.earth, x, ground, z, x, least - 1, z);
                        if (least == 0 && noise(x, z, 3, 52) > 0.35) {
                            put(level, chunk, look.turf, x, -1, z);
                        }
                    }
                    if (way < 1.6 + 0.7 * noise(x, z, 3, 53) && z < DOOR) {
                        int top = Math.min(highest, Math.max(ground, least));
                        // Where it is wettest somebody has laid logs across.
                        if (ground < 0 && z % 3 == 0 && way < 1.7) {
                            put(level, chunk, log(look.log, Direction.Axis.X), x, top - 1, z);
                        } else {
                            mix(level, chunk, TRODDEN, x, top - 1, z);
                        }
                    }
                }
            }
        }

        // The chapel

        /** Height of the roof over this column, for a chapel with a high nave and a low aisle on each side. */
        private static int roofAt(int side) {
            return side <= 7 ? RIDGE - side : 4 + (13 - side) / 2;
        }

        private void walls(WorldGenLevel level, BoundingBox chunk) {
            mix(level, chunk, FOOT, C - 12, FLOOR_Y - 4, DOOR, C + 12, 0, NAVE_END + 1);
            for (int side : new int[] {-1, 1}) {
                for (int z = DOOR; z <= NAVE_END + 1; z++) {
                    mix(level, chunk, WALL, C + side * 12, 1, z, C + side * 12, 3, z);
                    mix(level, chunk, WALL, C + side * 11, 1, z, C + side * 11, 4, z);
                }
            }
            generateAirBox(level, chunk, C - 10, FLOOR_Y, NAVE, C + 10, 4, NAVE_END);
            // The three walls across, up to the roof.
            for (int z : new int[] {DOOR, DOOR + 1, SCREEN, NAVE_END + 1}) {
                for (int x = C - 11; x <= C + 11; x++) {
                    int side = Math.abs(x - C);
                    mix(level, chunk, WALL, x, 1, z, x, roofAt(side) - (side > 7 ? 1 : 0), z);
                }
            }
            // The walls of the nave, which stand on the pillars, with a row of small windows.
            for (int side : new int[] {-6, 6}) {
                mix(level, chunk, WALL, C + side, 5, DOOR + 2, C + side, EAVES, NAVE_END);
                for (int z = NAVE + 1; z < NAVE_END; z++) {
                    int bay = Math.floorMod(z - PILLARS[0], 5);
                    if (bay == 2 || bay == 3) {
                        BlockState glass = chance(C + side, 54, z + 2 - bay, 3) == 0 ? Blocks.AIR.defaultBlockState() : pane(amber(z), false);
                        put(level, chunk, glass, C + side, 8, z);
                        put(level, chunk, glass, C + side, 9, z);
                    }
                }
            }
            for (int side : new int[] {-1, 1}) {
                for (int pillar : PILLARS) {
                    buttress(level, chunk, side, pillar);
                    window(level, chunk, side, pillar + 2);
                }
                buttress(level, chunk, side, DOOR + 1);
            }
        }

        private void buttress(WorldGenLevel level, BoundingBox chunk, int side, int z) {
            int x = C + side * 13;
            mix(level, chunk, FOOT, x, -4, z, x, 2, z);
            mix(level, chunk, FOOT, x + side, -4, z, x + side, 0, z);
            stair(level, chunk, Blocks.MOSSY_STONE_BRICK_STAIRS, side > 0 ? Direction.WEST : Direction.EAST, Half.BOTTOM, x, 3, z);
            stair(level, chunk, Blocks.MOSSY_STONE_BRICK_STAIRS, side > 0 ? Direction.WEST : Direction.EAST, Half.BOTTOM, x + side, 1, z);
        }

        /** Two panes wide, with a point at the top. Most of the glass is out. */
        private void window(WorldGenLevel level, BoundingBox chunk, int side, int z) {
            if (z + 1 > NAVE_END) {
                return;
            }
            for (int at = z; at <= z + 1; at++) {
                for (int y = -1; y <= 2; y++) {
                    put(level, chunk, Blocks.AIR, C + side * 11, y, at);
                    int kept = chance(C + side * 12, y, z, 5);
                    // Earth and water stay outside.
                    put(level, chunk, y < 0 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : kept < 3 ? pane(kept == 0 ? Blocks.IRON_BARS : amber(at + y), false)
                            : y == 0 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), C + side * 12, y, at);
                }
                stair(level, chunk, Blocks.STONE_BRICK_STAIRS, at == z ? BACK : AHEAD, Half.TOP, C + side * 11, 2, at);
                stair(level, chunk, Blocks.STONE_BRICK_STAIRS, at == z ? BACK : AHEAD, Half.TOP, C + side * 12, 3, at);
            }
        }

        private static Block amber(int at) {
            return Math.floorMod(at, 3) == 0 ? Blocks.STAINED_GLASS_PANE.yellow() : Blocks.STAINED_GLASS_PANE.orange();
        }

        private static boolean isHole(int across, double z) {
            for (double[] hole : HOLES) {
                if (Math.hypot((across - hole[0]) * 0.8, z - hole[1]) < hole[2]) {
                    return true;
                }
            }
            return false;
        }

        private void roof(WorldGenLevel level, BoundingBox chunk) {
            for (int z = DOOR - 1; z <= NAVE_END + 2; z++) {
                // Rafters hold it up, also where the boards are gone.
                boolean isRafter = Math.floorMod(z - PILLARS[0], 5) == 0;
                boolean isGable = z <= DOOR + 1 || z >= NAVE_END + 1;
                for (int across = -7; across <= 7; across++) {
                    int side = Math.abs(across);
                    int y = RIDGE - side;
                    int x = C + across;
                    boolean isHole = !isGable && isHole(across, z);
                    if (isRafter && !isGable && side < 7) {
                        put(level, chunk, log(look.log, Direction.Axis.X), x, y - 1, z);
                    }
                    if (side == 0) {
                        put(level, chunk, isHole ? log(look.log, Direction.Axis.Z) : look.roof.defaultBlockState(), x, y - 1, z);
                        if (!isHole) {
                            put(level, chunk, look.roofSlab, x, y, z);
                        }
                    } else if (!isHole) {
                        boolean isMossy = noise(x, z, 4, 55) > 0.72;
                        Block stairs = isGable && z != DOOR - 1 && z != NAVE_END + 2 ? Blocks.STONE_BRICK_STAIRS : isMossy ? Blocks.MOSSY_COBBLESTONE_STAIRS : look.roofStairs;
                        stair(level, chunk, stairs, across < 0 ? Direction.EAST : Direction.WEST, Half.BOTTOM, x, y, z);
                        if (!isGable && side < 7) {
                            stair(level, chunk, look.roofStairs, across < 0 ? Direction.WEST : Direction.EAST, Half.TOP, x, y - 1, z);
                        }
                    }
                }
                for (int side = 8; side <= 13; side++) {
                    for (int sign : new int[] {-1, 1}) {
                        boolean isHole = !isGable && side < 12 && isHole(sign * side, z);
                        int y = 4 + (13 - side) / 2;
                        int x = C + sign * side;
                        if (isRafter && side < 12 && !isGable) {
                            put(level, chunk, log(look.log, Direction.Axis.X), x, y - 1, z);
                        }
                        if (!isHole && !(side == 13 && chance(x, 56, z, 5) == 0)) {
                            Block slab = noise(x, z, 4, 57) > 0.7 ? Blocks.MOSSY_COBBLESTONE_SLAB : look.roofSlab;
                            put(level, chunk, side % 2 == 1 ? slab.defaultBlockState() : upperSlab(slab), x, y, z);
                        }
                    }
                }
            }
            // Moss on it, and what hangs from it.
            for (int across = -11; across <= 11; across++) {
                for (int z = NAVE; z < NAVE_END; z++) {
                    int x = C + across;
                    int side = Math.abs(across);
                    if (side > 7 && Math.floorMod(z - PILLARS[0], 5) == 0 && chance(x, 58, z, 3) == 0) {
                        put(level, chunk, Blocks.HANGING_ROOTS, x, 4 + (13 - side) / 2 - 2, z);
                    }
                }
            }
            // Beams across the nave, and lanterns that somebody still lights.
            for (int pillar : PILLARS) {
                fill(level, chunk, look.log, C, EAVES, pillar, C, EAVES, pillar);
                for (int x = C - 5; x <= C + 5; x++) {
                    put(level, chunk, log(look.log, Direction.Axis.X), x, EAVES, pillar);
                }
                for (int y = EAVES + 1; y < RIDGE - 1; y++) {
                    put(level, chunk, look.fence, C, y, pillar);
                }
            }
            for (int i : new int[] {1, 3}) {
                fill(level, chunk, Blocks.IRON_CHAIN, C + 2 * i - 4, EAVES - 4, PILLARS[i], C + 2 * i - 4, EAVES - 1, PILLARS[i]);
                hang(level, chunk, Blocks.LANTERN, C + 2 * i - 4, EAVES - 5, PILLARS[i]);
            }
        }

        // The front

        private void front(WorldGenLevel level, BoundingBox chunk) {
            // A porch that stands out from the wall, with a gable of its own.
            for (int across = -4; across <= 4; across++) {
                int side = Math.abs(across);
                mix(level, chunk, FOOT, C + across, -4, DOOR - 1, C + across, -1, DOOR - 1);
                mix(level, chunk, side >= 3 ? FOOT : WALL, C + across, 0, DOOR - 1, C + across, 8 - side, DOOR - 1);
                if (side > 0) {
                    stair(level, chunk, Blocks.MOSSY_STONE_BRICK_STAIRS, across < 0 ? Direction.EAST : Direction.WEST, Half.BOTTOM, C + across, 9 - side, DOOR - 1);
                } else {
                    put(level, chunk, Blocks.STONE_BRICK_WALL, C, 9, DOOR - 1);
                }
            }
            for (int z = DOOR - 1; z <= DOOR + 1; z++) {
                generateAirBox(level, chunk, C - 2, 0, z, C + 2, 3, z);
                generateAirBox(level, chunk, C - 1, 4, z, C + 1, 4, z);
                for (int side : new int[] {-1, 1}) {
                    stair(level, chunk, Blocks.STONE_BRICK_STAIRS, side < 0 ? Direction.WEST : Direction.EAST, Half.TOP, C + side * 2, 3, z);
                    stair(level, chunk, Blocks.STONE_BRICK_STAIRS, side < 0 ? Direction.WEST : Direction.EAST, Half.TOP, C + side, 4, z);
                }
                mix(level, chunk, FLOOR, C - 2, -1, z, C + 2, -1, z);
            }
            // Pillars beside it, and one half of the door, torn off its hinges.
            for (int side : new int[] {-1, 1}) {
                fill(level, chunk, Blocks.POLISHED_TUFF, C + side * 3, 0, DOOR - 2, C + side * 3, 3, DOOR - 2);
                put(level, chunk, Blocks.CHISELED_TUFF_BRICKS, C + side * 3, 4, DOOR - 2);
                put(level, chunk, Blocks.POLISHED_TUFF_SLAB, C + side * 3, 5, DOOR - 2);
                foot(level, chunk, Blocks.MOSSY_STONE_BRICKS, C + side * 3, -1, DOOR - 2);
                put(level, chunk, Blocks.LANTERN, C + side * 4, 0, DOOR - 2);
                foot(level, chunk, Blocks.MOSSY_COBBLESTONE, C + side * 4, -1, DOOR - 2);
                // Tall narrow windows on both sides, and what stands on the corners.
                for (int y = 2; y <= 4; y++) {
                    put(level, chunk, pane(y == 2 ? Blocks.IRON_BARS : amber(y), true), C + side * 9, y - 1, DOOR);
                    put(level, chunk, Blocks.AIR, C + side * 9, y - 1, DOOR + 1);
                }
                mix(level, chunk, WALL, C + side * 7, 0, DOOR - 1, C + side * 7, 8, DOOR - 1);
                stair(level, chunk, Blocks.STONE_BRICK_STAIRS, AHEAD, Half.BOTTOM, C + side * 7, 9, DOOR - 1);
                foot(level, chunk, Blocks.MOSSY_STONE_BRICKS, C + side * 7, -1, DOOR - 1);
            }
            for (int y = 0; y <= 2; y++) {
                put(level, chunk, look.plank, C - 2, y, DOOR + 1);
            }
            // The great round window. A third of it is still there.
            for (int across = -3; across <= 3; across++) {
                for (int up = -3; up <= 3; up++) {
                    int kind = rose(across, up);
                    if (kind > 0) {
                        BlockState state = kind == 1 ? Blocks.CHISELED_TUFF_BRICKS.defaultBlockState() : kind == 2 ? Blocks.AIR.defaultBlockState()
                                : pane(kind == 3 ? Blocks.STAINED_GLASS_PANE.yellow() : kind == 4 ? Blocks.STAINED_GLASS_PANE.orange() : Blocks.IRON_BARS, true,
                                rose(across - 1, up) != 2, rose(across + 1, up) != 2);
                        put(level, chunk, state, C + across, 12 + up, DOOR);
                        put(level, chunk, Blocks.AIR, C + across, 12 + up, DOOR + 1);
                    }
                }
            }
            // A cross of stone on the gable, crooked.
            put(level, chunk, Blocks.STONE_BRICK_WALL, C, RIDGE + 1, DOOR);
            put(level, chunk, Blocks.STONE_BRICK_WALL, C, RIDGE + 2, DOOR);
            put(level, chunk, Blocks.CHISELED_TUFF_BRICKS, C, RIDGE + 3, DOOR);
            put(level, chunk, Blocks.STONE_BRICK_WALL, C + 1, RIDGE + 3, DOOR);
            put(level, chunk, Blocks.STONE_BRICK_WALL, C, RIDGE + 4, DOOR);
        }

        /** What is there in the round window: 0 the wall around it, 1 stone, 2 nothing any more, 3 and 4 glass, 5 a bent bar. */
        private static int rose(int across, int up) {
            double from = Math.hypot(across, up);
            if (from > 3.3) {
                return 0;
            } else if (from > 2.4 || across == 0 && up == 0) {
                return 1;
            } else if (across + up < 1 || across == 0 && up == 1) {
                return from < 1.5 ? 3 : 4;
            }
            return across == 1 && up == 0 ? 5 : 2;
        }

        /** Behind the door: a wall ahead, a floor on the left, and stairs down at the right. */
        private void porch(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 10; x <= C + 10; x++) {
                int side = Math.abs(x - C);
                generateAirBox(level, chunk, x, 0, DOOR + 2, x, side <= 5 ? EAVES - 1 : 3, SCREEN - 1);
                mix(level, chunk, FLOOR, x, -1, DOOR + 2, x, -1, SCREEN - 1);
            }
            for (int step = 0; step < 5; step++) {
                int x = C + 4 + step;
                generateAirBox(level, chunk, x, -1 - step, DOOR + 2, x, 0, SCREEN - 1);
                for (int z = DOOR + 2; z < SCREEN; z++) {
                    if (chance(x, 59, z, 7) == 0) {
                        put(level, chunk, Blocks.MOSSY_COBBLESTONE_SLAB, x, -1 - step, z);
                    } else {
                        stair(level, chunk, step % 2 == 0 ? Blocks.STONE_BRICK_STAIRS : Blocks.MOSSY_STONE_BRICK_STAIRS, Direction.WEST, Half.BOTTOM, x, -1 - step, z);
                    }
                }
            }
            generateAirBox(level, chunk, C + 9, FLOOR_Y, DOOR + 2, C + 10, 0, SCREEN - 1);
            // Down there the way goes on through the wall.
            generateAirBox(level, chunk, C + 7, FLOOR_Y, SCREEN, C + 10, FLOOR_Y + 3, SCREEN);
            stair(level, chunk, Blocks.STONE_BRICK_STAIRS, Direction.WEST, Half.TOP, C + 7, FLOOR_Y + 3, SCREEN);
            stair(level, chunk, Blocks.STONE_BRICK_STAIRS, Direction.EAST, Half.TOP, C + 10, FLOOR_Y + 3, SCREEN);
            // A saint without a head in a niche, right where one looks when one comes in.
            for (int across = -1; across <= 1; across++) {
                fill(level, chunk, Blocks.TUFF_BRICKS, C + across, 0, SCREEN - 1, C + across, 0, SCREEN - 1);
                generateAirBox(level, chunk, C + across, 1, SCREEN, C + across, 4, SCREEN);
                mix(level, chunk, WALL, C + across, 1, SCREEN + 1, C + across, 5, SCREEN + 1);
            }
            stair(level, chunk, Blocks.STONE_BRICK_STAIRS, Direction.WEST, Half.TOP, C - 1, 4, SCREEN);
            stair(level, chunk, Blocks.STONE_BRICK_STAIRS, Direction.EAST, Half.TOP, C + 1, 4, SCREEN);
            put(level, chunk, Blocks.POLISHED_TUFF, C, 1, SCREEN);
            put(level, chunk, Blocks.POLISHED_TUFF_WALL, C, 2, SCREEN);
            put(level, chunk, Blocks.POLISHED_TUFF_SLAB, C, 3, SCREEN);
            candles(level, chunk, C - 1, 1, SCREEN, 3);
            candles(level, chunk, C + 1, 1, SCREEN - 1, 2);
            candles(level, chunk, C - 1, 1, SCREEN - 1, 4);
            // Benches, thrown on a heap.
            for (int i = 0; i < 3; i++) {
                stair(level, chunk, look.roofStairs, i == 1 ? AHEAD : Direction.WEST, i == 2 ? Half.TOP : Half.BOTTOM, C - 8 + i, i == 2 ? 1 : 0, SCREEN - 1);
            }
            put(level, chunk, look.plank, C - 6, 0, SCREEN - 1);
            put(level, chunk, Blocks.COBWEB, C - 10, 3, SCREEN - 1);
            put(level, chunk, Blocks.COBWEB, C + 10, 3, DOOR + 2);
        }

        // Inside

        private boolean isWet(int x, int z) {
            int side = Math.abs(x - C);
            // Dry below the stairs, where the beast appears, and in front of the steps to the altar.
            if (x > C + 5 && z < NAVE + 2 || side <= 4 && z > NAVE_END - 3 || Math.hypot(x - C, z - NAVE - 16) < 3.2) {
                return false;
            }
            return noise(x, z, 5, 60) > (side > 6 ? 0.36 : 0.64);
        }

        private void nave(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 10; x <= C + 10; x++) {
                for (int z = NAVE; z <= NAVE_END; z++) {
                    if (!isHere(chunk, x, z)) {
                        continue;
                    }
                    mix(level, chunk, FLOOR, x, FLOOR_Y - 1, z);
                    if (isWet(x, z)) {
                        put(level, chunk, Blocks.WATER, x, FLOOR_Y - 1, z);
                        mix(level, chunk, BED, x, FLOOR_Y - 2, z);
                        if (chance(x, 61, z, 7) == 0 && x < C + 10 && !isWet(x + 1, z)) {
                            put(level, chunk, Blocks.LILY_PAD, x, FLOOR_Y, z);
                        }
                    } else if (Math.abs(x - C) > 7 && chance(x, 62, z, 9) == 0) {
                        put(level, chunk, chance(x, 63, z, 2) == 0 ? Blocks.MOSS_CARPET : Blocks.BROWN_MUSHROOM, x, FLOOR_Y, z);
                    }
                }
            }
            for (int i = 0; i < PILLARS.length; i++) {
                for (int side : new int[] {-1, 1}) {
                    pillar(level, chunk, C + side * 6, PILLARS[i], !(side > 0 && i == 2) && !(side < 0 && i == 3));
                }
            }
            // Arches from pillar to pillar carry the wall.
            for (int side : new int[] {-6, 6}) {
                for (int z = NAVE; z <= NAVE_END; z++) {
                    int bay = Math.floorMod(z - PILLARS[0], 5);
                    if (bay == 1 || bay == 4) {
                        stair(level, chunk, Blocks.STONE_BRICK_STAIRS, bay == 1 ? BACK : AHEAD, Half.TOP, C + side, 4, z);
                    }
                }
            }
            rubble(level, chunk, C + 4, NAVE + 10, 3.4, 2.4);
            rubble(level, chunk, C - 9, NAVE + 20, 3, 2.6);
            // The rafter that came down with it.
            beam(level, chunk, log(look.log, Direction.Axis.Z), C + 1, FLOOR_Y, NAVE + 8, C + 5, FLOOR_Y + 3, NAVE + 12);
            // Benches: some still stand in rows, for a service without a congregation.
            for (int z : new int[] {NAVE + 4, NAVE + 6, NAVE + 20}) {
                for (int side : new int[] {-1, 1}) {
                    // Never beside the foot of a pillar: stairs change their shape for their neighbours.
                    for (int across = 2; across <= (z == NAVE + 4 ? 3 : 4); across++) {
                        if (chance(C + side * across, 64, z, 5) > 0 && !(side > 0 && z < NAVE + 9 && z > NAVE + 5)) {
                            mix(level, chunk, FLOOR, C + side * across, FLOOR_Y - 1, z);
                            stair(level, chunk, look.roofStairs, BACK, Half.BOTTOM, C + side * across, FLOOR_Y, z);
                        }
                    }
                }
            }
            for (int[] at : new int[][] {{-5, 2}, {5, 14}, {-7, 9}, {-5, 15}, {5, 24}, {7, 19}, {-4, 23}, {4, 23}}) {
                int x = C + at[0];
                int z = NAVE + at[1];
                mix(level, chunk, FLOOR, x, FLOOR_Y - 1, z);
                candles(level, chunk, x, FLOOR_Y, z, 1 + chance(x, 65, z, 4));
            }
            skull(level, chunk, C - 8, FLOOR_Y, NAVE + 5, 3);
            mix(level, chunk, FLOOR, C - 8, FLOOR_Y - 1, NAVE + 5);
            put(level, chunk, Blocks.COBWEB, C - 10, FLOOR_Y + 5, NAVE);
            put(level, chunk, Blocks.COBWEB, C + 10, FLOOR_Y + 6, NAVE_END);
        }

        private void pillar(WorldGenLevel level, BoundingBox chunk, int x, int z, boolean isWhole) {
            mix(level, chunk, FOOT, x - 1, FLOOR_Y - 2, z - 1, x + 1, FLOOR_Y - 1, z + 1);
            ledge(level, chunk, Blocks.MOSSY_STONE_BRICK_STAIRS, Half.BOTTOM, false, FLOOR_Y, x - 1, z - 1, x + 1, z + 1);
            if (isWhole) {
                mix(level, chunk, FOOT, x, FLOOR_Y, z, x, FLOOR_Y + 2, z);
                fill(level, chunk, Blocks.POLISHED_TUFF, x, FLOOR_Y + 3, z, x, 3, z);
            } else {
                // Only the stump is left, and the head of it hangs under the wall.
                mix(level, chunk, FOOT, x, FLOOR_Y, z, x, FLOOR_Y + 2, z);
                put(level, chunk, Blocks.POLISHED_TUFF_SLAB, x, FLOOR_Y + 3, z);
                put(level, chunk, Blocks.POLISHED_TUFF_WALL, x, 3, z);
            }
            put(level, chunk, Blocks.CHISELED_TUFF_BRICKS, x, 4, z);
            ledge(level, chunk, Blocks.STONE_BRICK_STAIRS, Half.TOP, false, 4, x - 1, z - 1, x + 1, z + 1);
            put(level, chunk, Blocks.CHISELED_TUFF_BRICKS, x, 4, z);
        }

        /** The stairs round it take their shape from each other, so nothing may replace one of them. */
        private static boolean isFootOfPillar(int x, int z) {
            int bay = Math.floorMod(z - PILLARS[0], 5);
            return Math.abs(Math.abs(x - C) - 6) <= 1 && (bay <= 1 || bay == 4) && z >= PILLARS[0] - 1 && z <= PILLARS[4] + 1;
        }

        /** What fell from the roof, overgrown where the light comes in. */
        private void rubble(WorldGenLevel level, BoundingBox chunk, int middleX, int middleZ, double radius, double height) {
            for (int x = middleX - 5; x <= middleX + 5; x++) {
                for (int z = middleZ - 5; z <= middleZ + 5; z++) {
                    double away = Math.hypot(x - middleX, z - middleZ);
                    double top = height * (1 - away / radius) + 0.8 * noise(x, z, 2, 66) - 0.2;
                    if (Math.abs(x - C) > 10 || away > radius || top <= 0 || isFootOfPillar(x, z)) {
                        continue;
                    }
                    int full = (int) Math.floor(top);
                    mix(level, chunk, FOOT, x, FLOOR_Y - 1, z, x, FLOOR_Y + full - 1, z);
                    if (top - full > 0.5) {
                        put(level, chunk, Blocks.MOSSY_COBBLESTONE_SLAB, x, FLOOR_Y + full, z);
                    } else if (full > 0) {
                        put(level, chunk, Blocks.MOSS_BLOCK, x, FLOOR_Y + full - 1, z);
                        if (chance(x, 67, z, 3) == 0) {
                            put(level, chunk, chance(x, 68, z, 2) == 0 ? Blocks.FERN : Blocks.MOSS_CARPET, x, FLOOR_Y + full, z);
                        }
                    }
                }
            }
        }

        /** A round choir with the altar in it. */
        private void apse(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 9; x <= C + 9; x++) {
                for (int z = APSE; z <= LENGTH; z++) {
                    if (!isHere(chunk, x, z)) {
                        continue;
                    }
                    double from = Math.hypot(x - C, z - APSE);
                    boolean isWall = from > 6.4;
                    if (from <= 8.2 && z > APSE) {
                        mix(level, chunk, FOOT, x, FLOOR_Y - 4, z, x, FLOOR_Y, z);
                        mix(level, chunk, FOOT, x, FLOOR_Y + 1, z, x, 0, z);
                        mix(level, chunk, WALL, x, 1, z, x, 5, z);
                    }
                    if (!isWall && !(z == APSE && Math.abs(x - C) > 5)) {
                        generateAirBox(level, chunk, x, FLOOR_Y + 1, z, x, z == APSE ? 4 - Math.max(0, Math.abs(x - C) - 2) : 5, z);
                        mix(level, chunk, FLOOR, x, FLOOR_Y, z);
                    }
                    if (z > APSE && from <= 9.2) {
                        // Half a cone.
                        double high = 6 + (9.2 - from) * 0.95;
                        int y = (int) Math.floor(high);
                        boolean isHole = Math.hypot(x - C - 4, z - APSE - 3) < 1.8;
                        if (!isHole) {
                            put(level, chunk, noise(x, z, 3, 69) > 0.7 ? Blocks.MOSSY_COBBLESTONE : look.roof, x, y, z);
                            if (from < 8.2) {
                                put(level, chunk, look.roof, x, y - 1, z);
                            }
                            put(level, chunk, high - y > 0.5 ? look.roofSlab : Blocks.AIR, x, y + 1, z);
                        }
                    }
                }
            }
            for (int x = C - 4; x <= C + 4; x++) {
                stair(level, chunk, Blocks.STONE_BRICK_STAIRS, AHEAD, Half.BOTTOM, x, FLOOR_Y, NAVE_END);
            }
            // Three tall windows behind the altar, with all their glass.
            for (int[] at : new int[][] {{0, 7}, {-5, 5}, {5, 5}}) {
                for (int y = 0; y <= 4; y++) {
                    for (int deep = -1; deep <= 1; deep++) {
                        int x = C + at[0] + Integer.signum(at[0]) * deep;
                        int z = APSE + at[1] + deep;
                        put(level, chunk, deep == 0 ? (y == 4 ? Blocks.STAINED_GLASS.yellow() : Blocks.STAINED_GLASS.orange()) : Blocks.AIR, x, y, z);
                    }
                }
            }
            mix(level, chunk, WALL, C - 2, FLOOR_Y + 1, APSE + 4, C + 2, FLOOR_Y + 1, APSE + 5);
            for (int x = C - 2; x <= C + 2; x++) {
                stair(level, chunk, Blocks.MOSSY_STONE_BRICK_STAIRS, AHEAD, Half.BOTTOM, x, FLOOR_Y + 1, APSE + 3);
            }
            loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, BACK), Lairs.LOOT, C, FLOOR_Y + 2, APSE + 5);
            for (int side : new int[] {-1, 1}) {
                candles(level, chunk, C + side, FLOOR_Y + 2, APSE + 5, 4);
                candles(level, chunk, C + side * 2, FLOOR_Y + 2, APSE + 4, 2);
                fill(level, chunk, Blocks.POLISHED_TUFF_WALL, C + side * 4, FLOOR_Y + 1, APSE + 3, C + side * 4, FLOOR_Y + 2, APSE + 3);
                put(level, chunk, Blocks.LANTERN, C + side * 4, FLOOR_Y + 3, APSE + 3);
            }
        }

        // The tower

        private static int lean(int y) {
            return Math.max(0, (y + 1) / 5);
        }

        private void tower(WorldGenLevel level, BoundingBox chunk) {
            for (int y = -6; y <= 20; y++) {
                int middle = TOWER_X - lean(y);
                boolean isBelfry = y >= BELFRY && y < BELFRY + 4;
                boolean isBand = y == 6 || y == BELFRY - 1 || y == BELFRY + 4;
                int half = isBand ? 4 : 3;
                for (int across = -half; across <= half; across++) {
                    for (int along = -half; along <= half; along++) {
                        int x = middle + across;
                        int z = TOWER_Z + along;
                        int far = Math.max(Math.abs(across), Math.abs(along));
                        int near = Math.min(Math.abs(across), Math.abs(along));
                        if (y > 18 && far > 3) {
                            continue;
                        }
                        if (isBand && far == 4) {
                            // A cornice all round.
                            if (y != BELFRY + 4 || !(across > 1 && along > 1)) {
                                put(level, chunk, near == 4 ? Blocks.MOSSY_STONE_BRICK_SLAB : Blocks.STONE_BRICK_SLAB, x, y, z);
                            }
                        } else if (y >= BELFRY + 5) {
                            continue;
                        } else if (far == 3 || y < 0 || isBand && y != 6 && near < 3 && far < 3 && y != BELFRY + 4) {
                            boolean isOpening = isBelfry && near <= 1 && far == 3;
                            boolean isSlit = near == 0 && far == 3 && (y == 3 || y == 4 || y == 9 || y == 10);
                            if (isOpening) {
                                put(level, chunk, Blocks.AIR, x, y, z);
                                if (y == BELFRY + 3 && near == 1) {
                                    Direction high = along == -3 || along == 3 ? (across < 0 ? Direction.WEST : Direction.EAST) : (along < 0 ? BACK : AHEAD);
                                    stair(level, chunk, Blocks.STONE_BRICK_STAIRS, high, Half.TOP, x, y, z);
                                } else if (y == BELFRY && chance(x, y, z, 4) > 0) {
                                    put(level, chunk, Blocks.STONE_BRICK_WALL, x, y, z);
                                }
                            } else {
                                mix(level, chunk, y < 4 ? FOOT : WALL, x, y, z);
                                if (isSlit) {
                                    put(level, chunk, pane(Blocks.IRON_BARS, Math.abs(along) == 3), x, y, z);
                                }
                            }
                        } else if (y >= 0) {
                            put(level, chunk, Blocks.AIR, x, y, z);
                        }
                    }
                }
            }
            // The roof of the tower: steep, crooked and half gone.
            for (int up = 0; up <= 11; up++) {
                int y = BELFRY + 4 + up;
                double half = 3.6 - up * 0.32;
                int middle = TOWER_X - lean(y) - (up > 6 ? 1 : 0);
                for (int across = -4; across <= 4; across++) {
                    for (int along = -4; along <= 4; along++) {
                        double far = Math.max(Math.abs(across), Math.abs(along));
                        boolean isShell = far <= half && far > half - 1.35 || up > 8 && far <= half;
                        boolean isGone = across + along > 3 + up * 0.25 && up < 6 && !(across == along);
                        if (isShell && !isGone) {
                            put(level, chunk, noise(middle + across, TOWER_Z + along + y, 3, 70) > 0.75 ? Blocks.MOSSY_COBBLESTONE : look.roof, middle + across, y, TOWER_Z + along);
                        }
                    }
                }
            }
            int tip = BELFRY + 16;
            put(level, chunk, look.fence, TOWER_X - lean(tip) - 1, tip, TOWER_Z);
            put(level, chunk, look.fence, TOWER_X - lean(tip) - 1, tip - 1, TOWER_Z);
            // The bell, and a light beside it that one sees from far away.
            int middle = TOWER_X - lean(BELFRY + 3);
            for (int along = -3; along <= 3; along++) {
                put(level, chunk, log(look.log, Direction.Axis.Z), middle, BELFRY + 3, TOWER_Z + along);
            }
            put(level, chunk, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING).setValue(BellBlock.FACING, AHEAD), middle, BELFRY + 2, TOWER_Z);
            hang(level, chunk, Blocks.LANTERN, middle, BELFRY + 2, TOWER_Z - 2);
            hang(level, chunk, Blocks.LANTERN, middle, BELFRY + 2, TOWER_Z + 2);
            // From the porch one gets into it.
            generateAirBox(level, chunk, TOWER_X + 2, 0, TOWER_Z - 1, C - 10, 2, TOWER_Z + 1);
            mix(level, chunk, FLOOR, TOWER_X - 2, -1, TOWER_Z - 2, C - 10, -1, TOWER_Z + 2);
            put(level, chunk, Blocks.BARREL, TOWER_X - 2, 0, TOWER_Z + 2);
            put(level, chunk, Blocks.BARREL, TOWER_X - 1, 0, TOWER_Z + 2);
            put(level, chunk, Blocks.COBWEB, TOWER_X - 2, 1, TOWER_Z + 2);
            candles(level, chunk, TOWER_X - 1, 1, TOWER_Z + 2, 2);
            for (int along = -2; along <= 2; along++) {
                put(level, chunk, log(look.log, Direction.Axis.Z), TOWER_X, 6, TOWER_Z + along);
            }
            fill(level, chunk, Blocks.IRON_CHAIN, TOWER_X, 4, TOWER_Z, TOWER_X, 5, TOWER_Z);
        }

        // Outside

        private void graveyard(WorldGenLevel level, BoundingBox chunk) {
            int left = C + 15;
            int right = 2 * C - 1;
            int near = NAVE - 3;
            int far = NAVE + 19;
            // A low wall with iron bars on it, fallen over in places.
            for (int x = left; x <= right; x++) {
                fence(level, chunk, x, near, true);
                fence(level, chunk, x, far, true);
            }
            for (int z = near + 1; z < far; z++) {
                fence(level, chunk, right, z, false);
            }
            int[][] graves = {{1, 3}, {1, 7}, {1, 12}, {1, 16}, {4, 5}, {4, 10}, {4, 14}};
            for (int i = 0; i < graves.length; i++) {
                grave(level, chunk, left - 1 + graves[i][0], near + graves[i][1], i);
            }
        }

        private static boolean isPost(int x, int z) {
            int near = NAVE - 3;
            return x == C + 15 || x == C + 18 && z == near || x == 2 * C - 1 && (z == NAVE + 19 || (z - near) % 5 == 0);
        }

        private boolean hasBars(int x, int z) {
            return chance(x, 71, z, 5) > 0 && chance(x, 73, z, 4) > 0 && !(z == NAVE - 3 && (x == C + 16 || x == C + 17));
        }

        private void fence(WorldGenLevel level, BoundingBox chunk, int x, int z, boolean isAcross) {
            if (z == NAVE - 3 && (x == C + 16 || x == C + 17)) {
                return;
            }
            foot(level, chunk, Blocks.MOSSY_COBBLESTONE, x, -1, z);
            if (isPost(x, z)) {
                mix(level, chunk, FOOT, x, 0, z, x, 1, z);
                put(level, chunk, Blocks.MOSSY_STONE_BRICK_SLAB, x, 2, z);
            } else if (chance(x, 71, z, 5) > 0) {
                put(level, chunk, chance(x, 72, z, 3) == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.MOSSY_STONE_BRICKS, x, 0, z);
                if (hasBars(x, z)) {
                    int along = isAcross ? 1 : 0;
                    put(level, chunk, pane(Blocks.IRON_BARS, isAcross, isPost(x - along, z - 1 + along) || hasBars(x - along, z - 1 + along),
                            isPost(x + along, z + 1 - along) || hasBars(x + along, z + 1 - along)), x, 1, z);
                }
            } else {
                put(level, chunk, Blocks.MOSSY_COBBLESTONE_SLAB, x, 0, z);
            }
        }

        /** Each lies along the way, with a stone at its head and a wooden lid. One of them is open. */
        private void grave(WorldGenLevel level, BoundingBox chunk, int x, int z, int number) {
            boolean isOpen = number == 4;
            for (int along = 0; along < 2; along++) {
                foot(level, chunk, Blocks.MUD, x, -2, z + along);
                if (isOpen) {
                    put(level, chunk, Blocks.AIR, x, -1, z + along);
                    put(level, chunk, Blocks.SOUL_SOIL, x, -2, z + along);
                } else {
                    put(level, chunk, Blocks.COARSE_DIRT, x, -1, z + along);
                    put(level, chunk, look.lid, x, 0, z + along);
                }
            }
            if (isOpen) {
                skull(level, chunk, x, -1, z + 1, 9);
                board(level, chunk, look.lid, Direction.EAST, x + 1, 0, z);
            }
            int head = z + 2;
            foot(level, chunk, Blocks.MUD, x, -1, head);
            switch (number % 4) {
                case 0 -> {
                    put(level, chunk, Blocks.CHISELED_TUFF_BRICKS, x, 0, head);
                    put(level, chunk, Blocks.STONE_BRICK_SLAB, x, 1, head);
                }
                case 1 -> {
                    put(level, chunk, Blocks.MOSSY_STONE_BRICK_WALL, x, 0, head);
                    put(level, chunk, Blocks.MOSSY_STONE_BRICK_WALL, x, 1, head);
                }
                case 2 -> stair(level, chunk, Blocks.MOSSY_COBBLESTONE_STAIRS, Direction.EAST, Half.BOTTOM, x, 0, head);
                default -> {
                    put(level, chunk, Blocks.MOSSY_COBBLESTONE, x, 0, head);
                    candles(level, chunk, x, 1, head, 2);
                }
            }
        }

        /** Crooked posts with a lantern on an arm, along the way and among the graves. */
        private void posts(WorldGenLevel level, BoundingBox chunk) {
            post(level, chunk, C - 11, 4, 1);
            post(level, chunk, C - 4, 12, 1);
            post(level, chunk, C + 4, 14, -1);
            post(level, chunk, C + 17, NAVE - 4, 1);
        }

        private void post(WorldGenLevel level, BoundingBox chunk, int x, int z, int side) {
            foot(level, chunk, Blocks.MOSSY_COBBLESTONE, x, -1, z);
            fill(level, chunk, look.log, x, 0, z, x, 2, z);
            // The upper half stands beside the lower one.
            Direction out = side > 0 ? Direction.EAST : Direction.WEST;
            put(level, chunk, fence(look.fence, out.getOpposite()), x + side, 2, z);
            put(level, chunk, look.fence, x + side, 3, z);
            put(level, chunk, fence(look.fence, out), x + side, 4, z);
            put(level, chunk, fence(look.fence, out.getOpposite()), x + 2 * side, 4, z);
            hang(level, chunk, Blocks.LANTERN, x + 2 * side, 3, z);
        }

        /** A bare forked trunk behind the graves, and moss hanging from it. */
        private void bareTree(WorldGenLevel level, BoundingBox chunk) {
            int x = C + 17;
            int z = NAVE + 24;
            Block wood = kind == 1 ? Blocks.MANGROVE_WOOD : Blocks.DARK_OAK_WOOD;
            foot(level, chunk, wood, x, 1, z);
            foot(level, chunk, wood, x + 1, 0, z);
            foot(level, chunk, wood, x, 0, z - 1);
            foot(level, chunk, wood, x - 1, 0, z + 1);
            double[][] limbs = {{0, 0, 0, 1, 6, 0}, {1, 6, 0, 4, 11, 2}, {1, 6, 0, -2, 10, -2}, {-2, 10, -2, -5, 12, -1}, {-2, 10, -2, -2, 14, -5}, {4, 11, 2, 3, 14, 4}, {1, 4, 0, 3, 6, -3}};
            for (double[] limb : limbs) {
                beam(level, chunk, wood.defaultBlockState(), x + limb[0], limb[1], z + limb[2], x + limb[3], limb[4], z + limb[5]);
            }
            for (int[] at : new int[][] {{4, 10, 2}, {-5, 11, -1}, {-2, 13, -5}, {3, 5, -3}, {3, 13, 4}}) {
                int length = 2 + chance(x + at[0], 74, z + at[2], 3);
                for (int i = 0; i < length; i++) {
                    put(level, chunk, Blocks.PALE_HANGING_MOSS.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.HangingMossBlock.TIP, i == length - 1), x + at[0], at[1] - i, z + at[2]);
                }
            }
        }
    }
}
