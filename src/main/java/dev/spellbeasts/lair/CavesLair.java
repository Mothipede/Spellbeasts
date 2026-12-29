package dev.spellbeasts.lair;

import dev.spellbeasts.beast.BeastGroup;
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
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * An abandoned quarry. Behind a timbered gate with a crane in front of it, rails lead round a corner to a ledge high over the
 * pit. At its far end the masons were cutting a giant's head out of the rock, blindfolded and crowned. Half of it is done.
 */
final class CavesLair extends LairDesign {
    private static final StructurePieceType PIECE = Lairs.piece("lair_caves", Piece::new);
    /** All of it lies over the deep caves, and nearly always under the cellars of the lairs above. */
    private static final int LOWEST = 1 + Piece.BELOW;
    private static final int HIGHEST = 40 - Piece.ABOVE;

    CavesLair() {
        super("caves", BeastGroup.CAVES);
    }

    @Override
    protected OptionalInt height(Site site) {
        OptionalInt floor = site.caveFloor(0, 0, LOWEST, HIGHEST, 5);
        return floor.isPresent() && site.leadsIntoRock(floor.getAsInt(), Piece.GATE - Piece.DOOR, 14, Piece.LENGTH - Piece.DOOR) ? floor : OptionalInt.empty();
    }

    /** Most of them end after one column. */
    @Override
    protected int tries() {
        return 100;
    }

    /** Caves with a dry floor are rare at this height. */
    @Override
    protected int reach() {
        return 24;
    }

    @Override
    public List<LairPiece> pieces(BlockPos door, Direction ahead, Holder<Biome> biome) {
        return List.of(new Piece(door, ahead));
    }

    static final class Piece extends UndergroundPiece {
        static final int BELOW = 10;
        static final int ABOVE = 12;
        /** The middle, across. */
        private static final int C = 19;
        static final int DOOR = 11;
        static final int GATE = 23;
        static final int LENGTH = 72;
        /** The height of one's feet in the quarry. */
        private static final int PIT = -7;
        /** The middle of the quarry, ahead. */
        private static final int MIDDLE = 52;
        /** The ledge that the tunnel ends on, and the stairs down from it to the left. */
        private static final int LEDGE = 36;
        private static final int HEAD = 65;

        private static final Hollow FRONT = new Hollow(C, 18, 12, 10, 12, GATE);

        private static final Mix STONE = Mix.of(Blocks.STONE, Blocks.ANDESITE, Blocks.STONE, Blocks.TUFF);
        /** The rock lies in layers, from the pit up. */
        private static final Mix[] LAYERS = {Mix.of(Blocks.TUFF, Blocks.STONE, Blocks.ANDESITE), Mix.of(Blocks.STONE, Blocks.TUFF, Blocks.ANDESITE),
                Mix.of(Blocks.ANDESITE, Blocks.STONE), STONE, Mix.of(Blocks.GRANITE, Blocks.STONE), STONE};
        private static final Mix TRODDEN = Mix.of(Blocks.GRAVEL, Blocks.COBBLESTONE, Blocks.COARSE_DIRT, Blocks.STONE);
        private static final Mix MASONRY = Mix.of(Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.ANDESITE, Blocks.COBBLESTONE, Blocks.MOSSY_STONE_BRICKS);
        private static final Mix RUBBLE = Mix.of(Blocks.COBBLESTONE, Blocks.STONE, Blocks.ANDESITE, Blocks.TUFF);

        private static final Block TIMBER = Blocks.DARK_OAK_LOG;
        private static final Block HEWN = Blocks.STRIPPED_SPRUCE_LOG;

        Piece(BlockPos door, Direction ahead) {
            super(PIECE, door, ahead, C, C, BELOW, ABOVE, DOOR, LENGTH - DOOR);
        }

        Piece(CompoundTag tag) {
            super(PIECE, tag);
        }

        @Override
        public BlockPos entrance() {
            return new BlockPos(C, 0, DOOR);
        }

        @Override
        public BlockPos home() {
            return new BlockPos(C, PIT, MIDDLE);
        }

        @Override
        public int homeRadius() {
            return 14;
        }

        @Override
        protected void build(WorldGenLevel level, BoundingBox chunk) {
            hollow(level, chunk, STONE, FRONT, BELOW);
            lump(level, chunk, STONE, C - 3, -1, GATE + 3, C + 10, 4, LEDGE - 3);
            quarry(level, chunk);
            tunnel(level, chunk);
            stairs(level, chunk);
            gate(level, chunk);
            crane(level, chunk);
            yard(level, chunk);
            trestle(level, chunk);
            loadingArm(level, chunk);
            giant(level, chunk);
            scaffold(level, chunk);
            stock(level, chunk);
        }

        // The quarry

        /** Steps from the middle to the rim, which is 1. Goes in squares of three blocks, as the stone was cut. */
        private double rim(int x, int z) {
            int across = Math.floorDiv(x - C + 1, 3) * 3;
            int along = Math.floorDiv(z - MIDDLE + 1, 3) * 3;
            return Math.cbrt(Math.pow(Math.abs(across) / 16.0, 3) + Math.pow(Math.abs(along) / 15.0, 3)) + 0.02 * chance(across, 0, along, 4);
        }

        /** The height of one's feet here, or {@link #ELSEWHERE} in the rock. */
        private int floor(int x, int z) {
            if (z >= LEDGE && z < LEDGE + 3 && x >= C - 7 && x <= C + 10) {
                return x >= C + 4 ? 0 : Math.max(PIT, x - C - 4);
            }
            if (z >= LEDGE + 3 && z < LEDGE + 6 && x >= C - 7 && x <= C - 3 || z >= HEAD - 6 && z < HEAD && x >= C - 6 && x <= C + 8) {
                return PIT;
            }
            double rim = rim(x, z);
            return z < LEDGE || z >= HEAD + 3 || rim > 1.04 ? ELSEWHERE : rim > 0.98 ? 0 : rim > 0.84 ? -2 : rim > 0.7 ? -5 : PIT;
        }

        /** The highest free block. */
        private int ceiling(int x, int z) {
            if (z >= HEAD - 5 && Math.abs(x - C) <= 6) {
                return 7;
            }
            double rim = Math.min(1, rim(x, z));
            return 7 - (int) Math.round(3.5 * rim * rim) - (chance(Math.floorDiv(x, 2), 1, Math.floorDiv(z, 2), 5) == 0 ? 1 : 0);
        }

        private Mix layer(int y) {
            return LAYERS[Math.clamp(Math.floorDiv(y + 9, 3), 0, LAYERS.length - 1)];
        }

        /** The rock of the quarry, with copper in it. */
        private void cut(WorldGenLevel level, BoundingBox chunk, int x, int y, int z) {
            int vein = chance(Math.floorDiv(x + y, 3), Math.floorDiv(y, 2), Math.floorDiv(z + y, 3), 22);
            if (vein == 0 && chance(x, y, z, 5) > 1) {
                put(level, chunk, chance(z, y, x, 7) == 0 ? Blocks.RAW_COPPER_BLOCK : Blocks.COPPER_ORE, x, y, z);
            } else {
                mix(level, chunk, layer(y), x, y, z);
            }
        }

        private void quarry(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 19; x <= C + 19; x++) {
                for (int z = LEDGE - 2; z <= LENGTH; z++) {
                    if (!isHere(chunk, x, z)) {
                        continue;
                    }
                    int floor = floor(x, z);
                    int from = floor == ELSEWHERE ? PIT - 2 : floor;
                    int to = floor == ELSEWHERE ? PIT - 3 : ceiling(x, z);
                    if (floor == ELSEWHERE && !isNextToQuarry(x, z)) {
                        continue;
                    }
                    for (int y = PIT - 2; y <= 9; y++) {
                        if (y < from || y > to) {
                            cut(level, chunk, x, y, z);
                        } else {
                            put(level, chunk, Blocks.AIR, x, y, z);
                        }
                    }
                    if (floor == ELSEWHERE) {
                        continue;
                    }
                    if (floor == PIT) {
                        if (chance(Math.floorDiv(x, 2), 2, Math.floorDiv(z, 2), 4) == 0) {
                            mix(level, chunk, TRODDEN, x, PIT - 1, z);
                        }
                    } else if (chance(x, 3, z, 9) == 0) {
                        // Loose stones on the terraces.
                        put(level, chunk, chance(x, 4, z, 2) == 0 ? Blocks.COBBLESTONE_SLAB : Blocks.STONE_SLAB, x, floor, z);
                    }
                    if (chance(x, 5, z, 16) == 0) {
                        put(level, chunk, Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(
                                BlockStateProperties.VERTICAL_DIRECTION, Direction.DOWN), x, to, z);
                    }
                }
            }
            // Ways up onto the terraces.
            ladder(level, chunk, Direction.WEST, C + 10, PIT, PIT + 1, MIDDLE);
            ladder(level, chunk, Direction.WEST, C + 13, PIT + 2, PIT + 4, MIDDLE);
        }

        private boolean isNextToQuarry(int x, int z) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (floor(x + dx, z + dz) != ELSEWHERE) {
                        return true;
                    }
                }
            }
            return false;
        }

        // The way in

        /** Straight on it is boarded up. The rails turn off to the right and end on the ledge. */
        private void tunnel(WorldGenLevel level, BoundingBox chunk) {
            generateAirBox(level, chunk, C - 2, 0, GATE, C + 2, 3, LEDGE - 3);
            generateAirBox(level, chunk, C - 2, 0, LEDGE - 7, C + 9, 3, LEDGE - 3);
            generateAirBox(level, chunk, C + 5, 0, LEDGE - 3, C + 9, 3, LEDGE - 1);
            mix(level, chunk, TRODDEN, C - 2, -1, GATE, C + 2, -1, LEDGE - 3);
            mix(level, chunk, TRODDEN, C + 3, -1, LEDGE - 7, C + 9, -1, LEDGE - 3);
            mix(level, chunk, TRODDEN, C + 5, -1, LEDGE - 2, C + 9, -1, LEDGE + 1);
            frame(level, chunk, GATE + 3);
            frame(level, chunk, LEDGE - 8);
            // Across the side tunnel.
            for (int z : new int[] {LEDGE - 7, LEDGE - 3}) {
                beam(level, chunk, TIMBER, Direction.Axis.Y, C + 4, 0, z, C + 4, 2, z);
            }
            beam(level, chunk, HEWN, Direction.Axis.Z, C + 4, 3, LEDGE - 7, C + 4, 3, LEDGE - 3);
            // And where it opens.
            for (int x : new int[] {C + 5, C + 9}) {
                beam(level, chunk, TIMBER, Direction.Axis.Y, x, 0, LEDGE - 1, x, 2, LEDGE - 1);
            }
            beam(level, chunk, HEWN, Direction.Axis.X, C + 5, 3, LEDGE - 1, C + 9, 3, LEDGE - 1);
            hang(level, chunk, Blocks.LANTERN, C + 5, 2, LEDGE - 2);
            put(level, chunk, STONE.main(), C + 5, 3, LEDGE - 2);

            // Boards, with a gap that shows the dark behind them.
            for (int x = C - 2; x <= C + 2; x++) {
                for (int y = 0; y <= 3; y++) {
                    boolean isGap = x == C + 1 && y == 2 || x == C && y == 2;
                    put(level, chunk, isGap ? Blocks.AIR : y == 1 ? Blocks.SPRUCE_PLANKS : Blocks.DARK_OAK_PLANKS, x, y, LEDGE - 2);
                }
            }
            put(level, chunk, Blocks.CONCRETE.black(), C, 2, LEDGE - 1);
            put(level, chunk, Blocks.CONCRETE.black(), C + 1, 2, LEDGE - 1);
            put(level, chunk, Blocks.BARREL, C - 2, 0, LEDGE - 3);
            put(level, chunk, Blocks.LANTERN, C - 2, 1, LEDGE - 3);
            put(level, chunk, Blocks.COBWEB, C + 9, 3, LEDGE - 7);
            put(level, chunk, Blocks.COBBLESTONE, C + 9, 0, LEDGE - 7);
            put(level, chunk, Blocks.COBBLESTONE_SLAB, C + 8, 0, LEDGE - 7);
            put(level, chunk, Blocks.COBBLESTONE_SLAB, C + 9, 0, LEDGE - 6);

            for (int z = DOOR - 2; z <= LEDGE - 6; z++) {
                rail(level, chunk, RailShape.NORTH_SOUTH, C, 0, z);
            }
            rail(level, chunk, RailShape.SOUTH_EAST, C, 0, LEDGE - 5);
            for (int x = C + 1; x <= C + 6; x++) {
                rail(level, chunk, RailShape.EAST_WEST, x, 0, LEDGE - 5);
            }
            rail(level, chunk, RailShape.NORTH_WEST, C + 7, 0, LEDGE - 5);
            for (int z = LEDGE - 4; z <= LEDGE + 2; z++) {
                rail(level, chunk, RailShape.NORTH_SOUTH, C + 7, 0, z);
            }
        }

        /** Some pieces have been taken away. */
        private void rail(WorldGenLevel level, BoundingBox chunk, RailShape shape, int x, int y, int z) {
            if (chance(x, 8, z, 7) > 0) {
                put(level, chunk, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, shape), x, y, z);
            }
        }

        private void frame(WorldGenLevel level, BoundingBox chunk, int z) {
            for (int side : new int[] {-2, 2}) {
                beam(level, chunk, TIMBER, Direction.Axis.Y, C + side, 0, z, C + side, 2, z);
            }
            beam(level, chunk, HEWN, Direction.Axis.X, C - 2, 3, z, C + 2, 3, z);
        }

        private void stairs(WorldGenLevel level, BoundingBox chunk) {
            for (int step = 1; step <= -PIT; step++) {
                int x = C + 4 - step;
                for (int z = LEDGE; z < LEDGE + 3; z++) {
                    if (chance(x, 6, z, 6) == 0) {
                        put(level, chunk, Blocks.COBBLESTONE, x, -step - 1, z);
                        put(level, chunk, Blocks.COBBLESTONE_SLAB, x, -step, z);
                    } else {
                        stair(level, chunk, chance(x, 7, z, 3) == 0 ? Blocks.COBBLESTONE_STAIRS : Blocks.STONE_STAIRS, Direction.EAST, Half.BOTTOM, x, -step, z);
                    }
                }
            }
            // The edge of the ledge.
            for (int x = C + 4; x <= C + 10; x++) {
                put(level, chunk, chance(x, 1, LEDGE, 3) == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS, x, -1, LEDGE + 2);
                if (x != C + 7 && x % 2 == 0) {
                    put(level, chunk, Blocks.DARK_OAK_FENCE, x, 0, LEDGE + 2);
                }
            }
        }

        private void gate(WorldGenLevel level, BoundingBox chunk) {
            int[] heights = {3, 5, 7, 8, 9, 9, 9, 9, 8, 8, 6, 6, 4, 2, 2};
            for (int i = 0; i < heights.length; i++) {
                int x = C - 7 + i;
                mix(level, chunk, MASONRY, x, -2, GATE - 1, x, heights[i] - 1, GATE + 1);
                if (chance(x, 2, GATE, 3) > 0) {
                    put(level, chunk, Blocks.STONE_BRICK_SLAB, x, heights[i], GATE - 1);
                }
            }
            // Buttresses. The right one has come down.
            for (int side : new int[] {-1, 1}) {
                int top = side < 0 ? 4 : 1;
                for (int x : new int[] {C + side * 5, C + side * 6}) {
                    mix(level, chunk, MASONRY, x, -1, GATE - 3, x, top, GATE - 2);
                    stair(level, chunk, Blocks.STONE_BRICK_STAIRS, AHEAD, Half.BOTTOM, x, top, GATE - 3);
                    stair(level, chunk, Blocks.STONE_BRICK_STAIRS, AHEAD, Half.BOTTOM, x, top + 1, GATE - 2);
                }
            }
            put(level, chunk, Blocks.COBBLESTONE, C + 5, 0, GATE - 4);
            put(level, chunk, Blocks.STONE_BRICK_SLAB, C + 6, 0, GATE - 4);
            put(level, chunk, Blocks.COBBLESTONE_SLAB, C + 7, 0, GATE - 3);

            generateAirBox(level, chunk, C - 2, 0, GATE - 1, C + 2, 4, GATE + 1);
            // Timber: posts that lean on struts, a heavy lintel, and a gable of boards over it.
            for (int side : new int[] {-1, 1}) {
                beam(level, chunk, TIMBER, Direction.Axis.Y, C + side * 3, 0, GATE - 2, C + side * 3, 4, GATE - 2);
                put(level, chunk, Blocks.COBBLESTONE, C + side * 3, 0, GATE - 2);
                stair(level, chunk, Blocks.DARK_OAK_STAIRS, side < 0 ? Direction.WEST : Direction.EAST, Half.TOP, C + side * 2, 4, GATE - 2);
                put(level, chunk, Blocks.DARK_OAK_FENCE, C + side * 4, 4, GATE - 2);
            }
            beam(level, chunk, TIMBER, Direction.Axis.X, C - 5, 5, GATE - 2, C + 5, 5, GATE - 2);
            for (int up = 0; up < 3; up++) {
                int half = 4 - 2 * up;
                for (int x = C - half; x <= C + half; x++) {
                    put(level, chunk, chance(x, up, 1, 4) == 0 ? Blocks.SPRUCE_PLANKS : Blocks.DARK_OAK_PLANKS, x, 6 + up, GATE - 2);
                }
                if (half > 0) {
                    stair(level, chunk, Blocks.DARK_OAK_STAIRS, Direction.EAST, Half.BOTTOM, C - half - 1, 6 + up, GATE - 2);
                    stair(level, chunk, Blocks.DARK_OAK_STAIRS, Direction.WEST, Half.BOTTOM, C + half + 1, 6 + up, GATE - 2);
                }
            }
            put(level, chunk, HEWN, C, 8, GATE - 2);
            put(level, chunk, HEWN, C, 6, GATE - 2);
            put(level, chunk, Blocks.COPPER_BULB.waxed().exposed().defaultBlockState().setValue(CopperBulbBlock.LIT, true), C, 7, GATE - 2);
            chain(level, chunk, C - 5, 4, 4, GATE - 2);
            hang(level, chunk, Blocks.LANTERN, C - 5, 3, GATE - 2);
            chain(level, chunk, C + 5, 4, 4, GATE - 2);
            hang(level, chunk, Blocks.LANTERN, C + 5, 3, GATE - 2);
            // A gate that hangs open, and the other one on the ground.
            for (int y = 0; y <= 3; y++) {
                board(level, chunk, Blocks.DARK_OAK_TRAPDOOR, Direction.EAST, C - 2, y, GATE);
                board(level, chunk, Blocks.DARK_OAK_TRAPDOOR, Direction.EAST, C - 2, y, GATE + 1);
            }
            put(level, chunk, Blocks.DARK_OAK_TRAPDOOR, C + 3, 0, GATE - 4);
            put(level, chunk, Blocks.DARK_OAK_TRAPDOOR, C + 3, 0, GATE - 5);
            put(level, chunk, Blocks.DARK_OAK_TRAPDOOR, C + 2, 0, GATE - 5);
        }

        // In front of it

        private void crane(WorldGenLevel level, BoundingBox chunk) {
            int x = C - 8;
            int z = 15;
            mix(level, chunk, MASONRY, x - 1, -1, z - 1, x + 1, -1, z + 1);
            beam(level, chunk, TIMBER, Direction.Axis.Y, x, 0, z, x, 5, z);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                // In the directions of a piece north is ahead.
                stair(level, chunk, Blocks.COBBLESTONE_STAIRS, side.getOpposite(), Half.BOTTOM, x + side.getStepX(), 0, z - side.getStepZ());
            }
            beam(level, chunk, HEWN, Direction.Axis.X, x - 2, 6, z, x + 5, 6, z);
            stair(level, chunk, Blocks.SPRUCE_STAIRS, Direction.WEST, Half.TOP, x + 1, 5, z);
            put(level, chunk, Blocks.SPRUCE_FENCE, x + 2, 5, z);
            // The weight on the short end.
            fill(level, chunk, Blocks.POLISHED_ANDESITE, x - 2, 4, z, x - 2, 5, z);
            chain(level, chunk, x + 5, 5, 4, z);
            fill(level, chunk, Blocks.POLISHED_ANDESITE, x + 5, 2, z - 1, x + 5, 3, z + 1);
            put(level, chunk, Blocks.CUT_COPPER.waxed().exposed(), x + 5, 3, z);
        }

        private void yard(WorldGenLevel level, BoundingBox chunk) {
            way(level, chunk, FRONT, TRODDEN, C - 1, 5, C, GATE - 2, 3.6);
            way(level, chunk, FRONT, TRODDEN, C, 17, C + 7, 13, 2.4);
            for (int z = DOOR - 2; z < GATE; z++) {
                rail(level, chunk, RailShape.NORTH_SOUTH, C, 0, z);
            }
            // What was cut, and never fetched.
            block(level, chunk, Blocks.POLISHED_ANDESITE, C + 8, 0, 17, C + 9, 1, 19);
            block(level, chunk, Blocks.SMOOTH_STONE, C + 8, 2, 18, C + 9, 2, 19);
            put(level, chunk, Blocks.POLISHED_ANDESITE_SLAB, C + 7, 0, 18);
            lamp(level, chunk, C - 3, 0, 9, 2);
            lamp(level, chunk, C + 4, 0, 15, 3);
            // A cold fire and a bench.
            lie(level, chunk, FRONT, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false), C + 7, 12);
            lie(level, chunk, FRONT, along(HEWN, Direction.Axis.Z), C + 9, 12);
            lie(level, chunk, FRONT, along(HEWN, Direction.Axis.Z), C + 9, 13);
            lie(level, chunk, FRONT, Blocks.BARREL.defaultBlockState(), C - 7, 19);
            lie(level, chunk, FRONT, Blocks.BARREL.defaultBlockState(), C - 7, 20);
            lie(level, chunk, FRONT, Blocks.CRAFTING_TABLE.defaultBlockState(), C - 8, 18);
            cart(level, chunk, Blocks.RAW_COPPER_BLOCK.defaultBlockState(), C, 0, 13);
        }

        private void block(WorldGenLevel level, BoundingBox chunk, Block stone, int x0, int y0, int z0, int x1, int y1, int z1) {
            fill(level, chunk, stone, x0, y0, z0, x1, y1, z1);
        }

        // Inside

        /** It carried the rails on over the pit, until it broke. */
        private void trestle(WorldGenLevel level, BoundingBox chunk) {
            for (int z = LEDGE + 3; z <= LEDGE + 8; z++) {
                for (int x = C + 6; x <= C + 8; x++) {
                    boolean isBroken = z > LEDGE + 6 && chance(x, 1, z, 3) == 0 && x != C + 7;
                    if (!isBroken) {
                        put(level, chunk, chance(x, 2, z, 4) == 0 ? Blocks.SPRUCE_PLANKS : Blocks.DARK_OAK_PLANKS, x, -1, z);
                    }
                }
                rail(level, chunk, RailShape.NORTH_SOUTH, C + 7, 0, z);
            }
            for (int z : new int[] {LEDGE + 5, LEDGE + 8}) {
                for (int x : new int[] {C + 6, C + 8}) {
                    beam(level, chunk, TIMBER, Direction.Axis.Y, x, Math.max(PIT, floor(x, z)), z, x, -2, z);
                }
                beam(level, chunk, HEWN, Direction.Axis.X, C + 5, -2, z, C + 9, -2, z);
            }
            put(level, chunk, Blocks.DARK_OAK_FENCE, C + 6, 0, LEDGE + 8);
            put(level, chunk, Blocks.LANTERN, C + 6, 1, LEDGE + 8);
            // The rest of it lies below.
            put(level, chunk, along(TIMBER, Direction.Axis.Z), C + 8, PIT, LEDGE + 10);
            put(level, chunk, along(TIMBER, Direction.Axis.Z), C + 8, PIT, LEDGE + 11);
            put(level, chunk, Blocks.DARK_OAK_SLAB, C + 7, PIT, LEDGE + 12);
            put(level, chunk, Blocks.SPRUCE_SLAB, C + 9, PIT, LEDGE + 12);
            cart(level, chunk, Blocks.COBBLESTONE.defaultBlockState(), C + 6, PIT, LEDGE + 11);
        }

        /** A second crane on a terrace. What it was lifting still hangs over the pit. */
        private void loadingArm(WorldGenLevel level, BoundingBox chunk) {
            int x = C - 12;
            int z = MIDDLE;
            int foot = floor(x, z);
            beam(level, chunk, TIMBER, Direction.Axis.Y, x, foot, z, x, 2, z);
            beam(level, chunk, HEWN, Direction.Axis.X, x - 1, 3, z, x + 7, 3, z);
            beam(level, chunk, HEWN, Direction.Axis.X, x, 2, z, x + 1, 2, z);
            stair(level, chunk, Blocks.SPRUCE_STAIRS, Direction.WEST, Half.TOP, x + 2, 2, z);
            stair(level, chunk, Blocks.SPRUCE_STAIRS, Direction.WEST, Half.TOP, x + 1, 1, z);
            for (int side : new int[] {-1, 1}) {
                stair(level, chunk, Blocks.SPRUCE_STAIRS, side < 0 ? AHEAD : BACK, Half.BOTTOM, x, foot, z + side);
            }
            chain(level, chunk, x + 7, 2, 1, z);
            block(level, chunk, Blocks.SMOOTH_STONE, x + 6, -1, z - 1, x + 8, 0, z + 1);
            for (int along = -1; along <= 1; along++) {
                put(level, chunk, Blocks.CUT_COPPER.waxed().exposed(), x + 7, 0, z + along);
            }
            hang(level, chunk, Blocks.LANTERN, x + 3, 2, z);
        }

        /** How far each part of the finished face stands out of the wall, from its middle to the ear and from the chin up. */
        private static final int[][] FACE = {
                {2, 2, 1, 0}, {3, 2, 2, 1}, {2, 2, 2, 1}, {3, 3, 2, 1, 0}, {2, 2, 2, 2, 0}, {4, 3, 3, 2, 1}, {4, 2, 3, 3, 1},
                {4, 2, 2, 2, 1}, {3, 3, 3, 3, 2}, {3, 3, 3, 3, 2}, {3, 3, 3, 2, 1}};

        /** Its left side and its mouth are finished. The rest to the right is still the block that it was to be cut from. */
        private void giant(WorldGenLevel level, BoundingBox chunk) {
            Mix face = Mix.of(Blocks.SMOOTH_STONE, Blocks.SMOOTH_STONE, Blocks.POLISHED_ANDESITE);
            Mix raw = Mix.of(Blocks.TUFF, Blocks.ANDESITE, Blocks.COBBLESTONE);
            for (int x = -6; x <= 6; x++) {
                for (int up = 0; up <= 14; up++) {
                    int side = Math.abs(x);
                    boolean isDone = x <= 1 || x == 2 && up < 8 || x == 3 && up < 4;
                    int out = isDone ? up < FACE.length && side < FACE[up].length ? FACE[up][side] : 0
                            : x <= 5 && up <= 11 ? chance(x / 2, up / 2, 1, 3) == 0 ? 2 : 3 : 0;
                    boolean isFace = isDone && out > 0;
                    for (int in = 0; in < 3 + out; in++) {
                        mix(level, chunk, isFace ? face : raw, C + x, PIT + up, HEAD + 2 - in);
                    }
                    if (isFace && (up == 8 || up == 9)) {
                        // The band over its eyes.
                        put(level, chunk, up == 8 ? Blocks.CUT_COPPER.waxed().unaffected() : Blocks.CUT_COPPER.waxed().exposed(), C + x, PIT + up, HEAD - out);
                    }
                }
            }
            for (int side : new int[] {-1, 1}) {
                // Nostrils, and the ends of the band.
                stair(level, chunk, Blocks.ANDESITE_STAIRS, side < 0 ? Direction.EAST : Direction.WEST, Half.TOP, C + side, PIT + 5, HEAD - 4);
            }
            put(level, chunk, Blocks.CUT_COPPER.waxed().unaffected(), C - 5, PIT + 7, HEAD - 1);
            put(level, chunk, Blocks.CUT_COPPER.waxed().unaffected(), C - 5, PIT + 8, HEAD - 1);
            put(level, chunk, Blocks.CUT_COPPER_SLAB.waxed().unaffected(), C - 5, PIT + 9, HEAD - 1);
            // The crown: high and low points in turn, up to where the work stopped.
            for (int x = -4; x <= 1; x++) {
                fill(level, chunk, Blocks.STONE_BRICKS, C + x, PIT + 11, HEAD - 3, C + x, PIT + 11, HEAD);
                put(level, chunk, Math.floorMod(x, 2) == 0 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICKS, C + x, PIT + 11, HEAD - 4);
                if (Math.floorMod(x, 2) == 0) {
                    fill(level, chunk, Blocks.STONE_BRICKS, C + x, PIT + 12, HEAD - 4, C + x, PIT + (Math.floorMod(x, 4) == 0 ? 13 : 12), HEAD - 4);
                }
            }
            // Its open mouth.
            generateAirBox(level, chunk, C - 2, PIT + 1, HEAD - 3, C + 2, PIT + 2, HEAD + 1);
            for (int x = C - 1; x <= C + 1; x++) {
                stair(level, chunk, Blocks.ANDESITE_STAIRS, AHEAD, Half.BOTTOM, x, PIT, HEAD - 3);
            }
            loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, BACK), Lairs.LOOT, C, PIT + 1, HEAD + 1);
            candles(level, chunk, Blocks.CANDLE, C - 2, PIT + 1, HEAD, 3);
            candles(level, chunk, Blocks.CANDLE, C + 2, PIT + 1, HEAD, 2);
            lamp(level, chunk, C - 6, PIT, HEAD - 4, 2);
            lamp(level, chunk, C + 4, PIT, HEAD - 6, 1);
            candles(level, chunk, Blocks.CANDLE, C - 1, PIT + 1, HEAD + 1, 4);
        }

        /** Where the masons stood. */
        private void scaffold(WorldGenLevel level, BoundingBox chunk) {
            int back = HEAD - 3;
            int front = HEAD - 5;
            for (int x : new int[] {C + 4, C + 8}) {
                for (int z : new int[] {front, back}) {
                    int foot = Math.max(PIT, floor(x, z));
                    int top = x == C + 8 && z == front ? 0 : 3;
                    beam(level, chunk, HEWN, Direction.Axis.Y, x, foot, z, x, top, z);
                }
            }
            for (int y : new int[] {PIT + 3, PIT + 7}) {
                for (int x = C + 4; x <= C + 8; x++) {
                    beam(level, chunk, HEWN, Direction.Axis.X, x, y, front, x, y, front);
                    for (int z = front + 1; z <= back; z++) {
                        if (x > C + 4 && x < C + 8 || z == front + 1) {
                            if (chance(x, y, z, 6) > 0) {
                                put(level, chunk, chance(z, y, x, 3) == 0 ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS, x, y, z);
                            }
                        }
                    }
                }
            }
            // One leans against the outside to climb it.
            ladder(level, chunk, BACK, C + 6, PIT, PIT + 7, front - 1);
            put(level, chunk, Blocks.SPRUCE_FENCE, C + 6, PIT, front);
            for (int y : new int[] {PIT + 1, PIT + 2, PIT + 4, PIT + 5, PIT + 6}) {
                put(level, chunk, along(HEWN, Direction.Axis.Y), C + 6, y, front);
            }
            put(level, chunk, along(HEWN, Direction.Axis.Y), C + 6, PIT, front);
            put(level, chunk, Blocks.LANTERN, C + 7, PIT + 8, front + 1);
            put(level, chunk, Blocks.BARREL, C + 5, PIT + 4, back);
            put(level, chunk, Blocks.SPRUCE_FENCE, C + 4, PIT + 8, front + 1);
        }

        /** A lantern on a post. */
        private void lamp(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, int high) {
            fill(level, chunk, Blocks.DARK_OAK_FENCE, x, y, z, x, y + high - 1, z);
            put(level, chunk, Blocks.LANTERN, x, y + high, z);
        }

        /** Blocks at the edge of the pit, to hide behind. */
        private void stock(WorldGenLevel level, BoundingBox chunk) {
            block(level, chunk, Blocks.POLISHED_ANDESITE, C - 9, PIT, MIDDLE + 5, C - 8, PIT + 1, MIDDLE + 7);
            block(level, chunk, Blocks.SMOOTH_STONE, C - 9, PIT + 2, MIDDLE + 5, C - 8, PIT + 2, MIDDLE + 6);
            put(level, chunk, Blocks.ANDESITE_SLAB, C - 7, PIT, MIDDLE + 6);
            block(level, chunk, Blocks.SMOOTH_STONE, C + 8, PIT, MIDDLE + 3, C + 9, PIT + 1, MIDDLE + 5);
            put(level, chunk, Blocks.LANTERN, C + 8, PIT + 2, MIDDLE + 4);
            put(level, chunk, Blocks.LANTERN, C - 5, PIT + 1, MIDDLE - 9);
            block(level, chunk, Blocks.POLISHED_ANDESITE, C - 7, PIT, MIDDLE - 9, C - 5, PIT, MIDDLE - 8);
            put(level, chunk, Blocks.STONE_SLAB, C - 6, PIT + 1, MIDDLE - 8);
            mix(level, chunk, RUBBLE, C - 10, PIT, MIDDLE - 2, C - 10, PIT, MIDDLE + 1);
            mix(level, chunk, RUBBLE, C - 10, PIT + 1, MIDDLE - 1, C - 10, PIT + 1, MIDDLE);
            put(level, chunk, Blocks.LANTERN, C - 10, PIT + 2, MIDDLE);
            lamp(level, chunk, C + 9, PIT, MIDDLE - 6, 2);
            put(level, chunk, Blocks.COBBLESTONE_SLAB, C - 9, PIT, MIDDLE);
            put(level, chunk, skull(Blocks.SKELETON_SKULL, 12), C - 8, PIT, MIDDLE - 4);
            put(level, chunk, along(Blocks.BONE_BLOCK, Direction.Axis.X), C + 10, PIT, MIDDLE - 4);
        }
    }
}
