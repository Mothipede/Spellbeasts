package dev.spellbeasts.binder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * All of a fortress that can be seen from outside: a hut with the Binders' banners, a landmark on its roof that belongs to the
 * Elder, and on top of that a fire whose smoke shows the way from afar. Inside, stairs lead down round a pillar.
 *
 * <p>Height 0 is the floor at the bottom, {@link #ground} the floor of the hut. In front of the hut lies a yard, {@value #YARD} deep.
 */
final class GatePiece extends FortressPiece {
    /** Blocks that one flight of stairs leads down. Each runs along one side, and four make a full turn. */
    static final int FLIGHT = 3;
    static final int YARD = 3;
    /** The hut is this long and wide, less one. */
    static final int LAST = 8;
    /** Its foot, pillars and eaves stand out from the walls. The box is this much wider on all sides, but x and z still count from the wall. */
    private static final int EDGE = 2;

    private static final int MIDDLE = LAST / 2;
    private static final int FEWEST = 4;
    private static final int ROOF = 6;
    private static final int LANES = 2;

    /**
     * @param door  the lowest free block in the middle of the way in, inside the wall of the hut
     * @param ahead from there into the hut
     */
    GatePiece(Fortress fortress, BlockPos door, Direction ahead, int flights) {
        super(Fortresses.GATE, fortress, box(door, ahead, flights), ahead);
    }

    GatePiece(CompoundTag tag) {
        super(Fortresses.GATE, tag);
    }

    private static BoundingBox box(BlockPos door, Direction ahead, int flights) {
        Direction side = ahead.getClockWise();
        return BoundingBox.fromCorners(door.relative(side, -MIDDLE - EDGE).relative(ahead, -YARD - EDGE).below(1 + flights * FLIGHT),
                door.relative(side, MIDDLE + EDGE).relative(ahead, LAST + EDGE).above(ROOF));
    }

    /** The hut and its shaft without what stands out above the ground. Only this must not run into a room. */
    BoundingBox walls() {
        return new BoundingBox(boundingBox.minX() + EDGE, boundingBox.minY(), boundingBox.minZ() + EDGE,
                boundingBox.maxX() - EDGE, boundingBox.maxY(), boundingBox.maxZ() - EDGE);
    }

    @Override
    protected int getWorldX(int x, int z) {
        return super.getWorldX(x + EDGE, z + EDGE);
    }

    @Override
    protected int getWorldZ(int x, int z) {
        return super.getWorldZ(x + EDGE, z + EDGE);
    }

    /** How many flights lead at least this deep. */
    static int flights(int depth) {
        int flights = Math.max(FEWEST, Math.ceilDiv(depth, FLIGHT));
        // Always ends at the same place, so with this many the first flight would begin right behind the door.
        return flights % 4 == 2 ? flights + 1 : flights;
    }

    /** The lowest free block in the middle of the way out at the bottom, inside the wall. */
    static BlockPos wayOut(BlockPos door, Direction ahead, int flights) {
        return door.relative(ahead, LAST).below(flights * FLIGHT);
    }

    private int ground() {
        return boundingBox.getYSpan() - ROOF - 2;
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunk, ChunkPos chunkPos, BlockPos reference) {
        int ground = ground();
        masonry(level, chunk, fortress.wall, fortress.worn, 0, 0, YARD, LAST, ground + ROOF, YARD + LAST);
        generateAirBox(level, chunk, 1, 1, YARD + 1, LAST - 1, ground + ROOF - 1, YARD + LAST - 1);
        for (int y : new int[] {0, ground}) {
            fill(level, chunk, fortress.floor, 1, y, YARD + 1, LAST - 1, y, YARD + LAST - 1);
        }
        fill(level, chunk, fortress.pillar, 3, 1, YARD + 3, 5, ground - 1, YARD + 5);
        // Seen from the way out at the bottom.
        put(level, chunk, lamp(), MIDDLE, 3, YARD + 5);
        stairs(level, chunk, ground);
        generateAirBox(level, chunk, MIDDLE - 1, ground + 1, YARD, MIDDLE + 1, ground + 4, YARD);
        generateAirBox(level, chunk, MIDDLE - 1, 1, YARD + LAST, MIDDLE + 1, 4, YARD + LAST);
        arch(level, chunk, fortress.stairs, true, MIDDLE, ground + 4, YARD);
        arch(level, chunk, fortress.stairs, true, MIDDLE, 4, YARD + LAST);
        yard(level, chunk, ground);
        outside(level, chunk, ground);
        roof(level, chunk, ground + ROOF);
    }

    private void stairs(WorldGenLevel level, BoundingBox chunk, int ground) {
        int flights = ground / FLIGHT;
        // The last one always comes down on side 1. So the way out at the bottom, on side 2, has room above it.
        int first = Math.floorMod(2 - flights, 4);
        for (int lane = 0; lane < LANES; lane++) {
            for (int along = 3; along < LAST; along++) {
                putOnSide(level, chunk, Blocks.AIR.defaultBlockState(), first, along, lane, ground);
            }
        }
        for (int i = 0; i < flights; i++) {
            flight(level, chunk, (first + i) % 4, ground - i * FLIGHT);
        }
    }

    /** Three steps down from this height, and the landing at their end, where the next side begins. */
    private void flight(WorldGenLevel level, BoundingBox chunk, int side, int top) {
        // Along the four sides: x, z, back along x, back along z.
        Direction up = new Direction[] {Direction.WEST, BACK, Direction.EAST, AHEAD}[side];
        BlockState stairs = fortress.stairs.defaultBlockState().setValue(StairBlock.FACING, up);
        for (int lane = 0; lane < LANES; lane++) {
            for (int step = 0; step < FLIGHT; step++) {
                putOnSide(level, chunk, stairs, side, 3 + step, lane, top - step);
                putOnSide(level, chunk, fortress.wall.defaultBlockState(), side, 3 + step, lane, top - step - 1);
            }
            for (int along = LAST - LANES; along < LAST; along++) {
                putOnSide(level, chunk, fortress.floor.defaultBlockState(), side, along, lane, top - FLIGHT);
            }
        }
        // In the pillar, beside the steps.
        putOnSide(level, chunk, lamp().defaultBlockState(), side, MIDDLE, LANES, top - 1);
    }

    /**
     * Puts a block beside one of the four walls.
     *
     * @param side  0 is the wall with the door, then on in the direction in which the stairs lead down
     * @param along from 1 to 7 in that direction
     * @param lane  how far from the wall
     */
    private void putOnSide(WorldGenLevel level, BoundingBox chunk, BlockState state, int side, int along, int lane, int y) {
        int near = 1 + lane;
        int far = LAST - 1 - lane;
        int x = new int[] {along, far, LAST - along, near}[side];
        int z = new int[] {near, along, far, LAST - along}[side];
        placeBlock(level, state, x, y, YARD + z, chunk);
    }

    /** A paved place, so the door is free wherever the hut stands, with two lanterns and the Binders' colours. */
    private void yard(WorldGenLevel level, BoundingBox chunk, int ground) {
        generateAirBox(level, chunk, 0, ground + 1, 0, LAST, ground + ROOF, YARD - 1);
        masonry(level, chunk, fortress.floor, fortress.worn, 1, ground, 0, LAST - 1, ground, YARD - 1);
        for (int x = 0; x <= LAST; x++) {
            for (int z = 0; z < YARD; z++) {
                fillColumnDown(level, fortress.wall.defaultBlockState(), x, x == 0 || x == LAST ? ground : ground - 1, z, chunk);
            }
            // The paving goes on for a bit, with gaps.
            for (int z = -EDGE; z < 0; z++) {
                if (chance(x, ground, z, 3) > 0 && getBlock(level, x, ground, z, chunk).isSolid()) {
                    masonry(level, chunk, fortress.floor, fortress.worn, x, ground, z, x, ground, z);
                }
            }
        }
        for (int x : new int[] {1, LAST - 1}) {
            put(level, chunk, fortress.trim, x, ground + 1, 0);
            put(level, chunk, fortress.post, x, ground + 2, 0);
            put(level, chunk, Blocks.LANTERN, x, ground + 3, 0);
        }
        // What is left of a wall around it.
        for (int x : new int[] {0, LAST}) {
            put(level, chunk, fortress.wall, x, ground + 1, 1);
            fill(level, chunk, fortress.post, x, ground + 1, 0, x, ground + 1 + chance(x, 0, 0, 2), 0);
        }
        BlockState banner = Blocks.WALL_BANNER.pick(DyeColor.RED).defaultBlockState().setValue(WallBannerBlock.FACING, BACK);
        for (int x : new int[] {1, LAST - 1}) {
            placeBlock(level, banner, x, ground + 4, YARD - 1, chunk);
        }
    }

    /** All that stands out from its walls: a foot, pillars, a porch before the door, windows, and the eaves. */
    private void outside(WorldGenLevel level, BoundingBox chunk, int ground) {
        int front = YARD;
        int back = YARD + LAST;
        for (int x = -1; x <= LAST + 1; x++) {
            for (int z = front - 1; z <= back + 1; z++) {
                if (x < 0 || x > LAST || z < front || z > back) {
                    fillColumnDown(level, fortress.wall.defaultBlockState(), x, ground, z, chunk);
                }
            }
        }
        ledge(level, chunk, fortress.stairs, Half.BOTTOM, false, ground + 1, -1, front - 1, LAST + 1, back + 1);
        ledge(level, chunk, fortress.stairs, Half.TOP, false, ground + ROOF, -1, front - 1, LAST + 1, back + 1);
        for (int z : new int[] {front, front + MIDDLE, back}) {
            fill(level, chunk, fortress.pillar, -1, ground + 1, z, -1, ground + ROOF - 1, z);
            fill(level, chunk, fortress.pillar, LAST + 1, ground + 1, z, LAST + 1, ground + ROOF - 1, z);
        }
        for (int x : new int[] {0, MIDDLE, LAST}) {
            fill(level, chunk, fortress.pillar, x, ground + 1, back + 1, x, ground + ROOF - 1, back + 1);
        }
        for (int x : new int[] {0, 2, LAST - 2, LAST}) {
            fill(level, chunk, fortress.pillar, x, ground + 1, front - 1, x, ground + ROOF - 1, front - 1);
        }
        generateAirBox(level, chunk, MIDDLE - 1, ground + 1, front - 1, MIDDLE + 1, ground + 4, front - 1);
        fill(level, chunk, fortress.trim, 2, ground + ROOF - 1, front - 1, LAST - 2, ground + ROOF - 1, front - 1);
        placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), MIDDLE, ground + ROOF - 2, front - 1, chunk);
        for (int z : new int[] {front + 2, back - 2}) {
            for (int x : new int[] {0, LAST}) {
                fill(level, chunk, Blocks.IRON_BARS, x, ground + 3, z, x, ground + 4, z);
            }
        }
    }

    private void roof(WorldGenLevel level, BoundingBox chunk, int roof) {
        fill(level, chunk, fortress.trim, 0, roof, YARD, LAST, roof, YARD + LAST);
        fill(level, chunk, fortress.wall, 1, roof, YARD + 1, LAST - 1, roof, YARD + LAST - 1);
        placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), MIDDLE, roof - 1, YARD + MIDDLE, chunk);
        if (fortress != Fortress.GRANDMOTHER_SHELL) {
            // Two steps up to the landmark. Her shell needs the whole roof.
            for (int step = 0; step < 2; step++) {
                int y = roof + 1 + step;
                masonry(level, chunk, fortress.wall, fortress.worn, step + 1, y, YARD + step + 1, LAST - step - 1, y, YARD + LAST - step - 1);
                ledge(level, chunk, fortress.stairs, Half.BOTTOM, false, y, step, YARD + step, LAST - step, YARD + LAST - step);
            }
        }
        int top = roof + landmark(level, chunk, roof);
        // Hay makes the smoke rise higher.
        put(level, chunk, Blocks.HAY_BLOCK, MIDDLE, top, YARD + MIDDLE);
        placeBlock(level, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, true), MIDDLE, top + 1, YARD + MIDDLE, chunk);
    }

    /**
     * What stands on the roof, so that one knows from afar whose fortress this is.
     *
     * @return how far above the roof the hay under the fire lies
     */
    private int landmark(WorldGenLevel level, BoundingBox chunk, int roof) {
        return switch (fortress) {
            // A chimney.
            case OLD_CINDER -> {
                square(level, chunk, fortress.wall, 2, roof + 1, roof + 1);
                square(level, chunk, fortress.wall, 1, roof + 2, roof + 6);
                square(level, chunk, fortress.trim, 1, roof + 4, roof + 4);
                square(level, chunk, fortress.trim, 2, roof + 6, roof + 6);
                for (int side : new int[] {-1, 1}) {
                    put(level, chunk, lamp(), MIDDLE + side, roof + 3, YARD + MIDDLE);
                    put(level, chunk, lamp(), MIDDLE, roof + 3, YARD + MIDDLE + side);
                }
                yield 6;
            }
            // Her shell, with ridges and moss.
            case GRANDMOTHER_SHELL -> {
                for (int x = 0; x <= LAST; x++) {
                    for (int z = 0; z <= LAST; z++) {
                        double away = Math.hypot(x - MIDDLE, z - MIDDLE);
                        int height = (int) Math.round(Math.sqrt(Math.max(0, 23 - away * away)));
                        for (int y = 1; y <= height; y++) {
                            put(level, chunk, x % 3 == 1 || z % 3 == 1 ? fortress.trim : Blocks.MOSS_BLOCK, x, roof + y, YARD + z);
                        }
                    }
                }
                yield 5;
            }
            // A belfry, which nobody rings here.
            case THE_QUIET_ONE -> {
                for (int x : new int[] {MIDDLE - 2, MIDDLE + 2}) {
                    for (int z : new int[] {MIDDLE - 2, MIDDLE + 2}) {
                        fill(level, chunk, fortress.pillar, x, roof + 1, YARD + z, x, roof + 6, YARD + z);
                    }
                }
                square(level, chunk, fortress.trim, 2, roof + 7, roof + 7);
                square(level, chunk, fortress.wall, 1, roof + 8, roof + 8);
                placeBlock(level, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING), MIDDLE, roof + 6, YARD + MIDDLE, chunk);
                yield 8;
            }
            // A spire between lightning rods.
            case LONG_THUNDER -> {
                square(level, chunk, fortress.wall, 2, roof + 1, roof + 2);
                square(level, chunk, fortress.wall, 1, roof + 3, roof + 7);
                square(level, chunk, fortress.trim, 1, roof + 5, roof + 5);
                for (int x : new int[] {MIDDLE - 2, MIDDLE + 2}) {
                    for (int z : new int[] {MIDDLE - 2, MIDDLE + 2}) {
                        fill(level, chunk, fortress.pillar, x, roof + 1, YARD + z, x, roof + 4, YARD + z);
                        put(level, chunk, Blocks.LIGHTNING_ROD.weathering().unaffected(), x, roof + 5, YARD + z);
                    }
                }
                yield 7;
            }
            // The top of a lighthouse.
            case FATHER_FATHOM -> {
                square(level, chunk, fortress.trim, 2, roof + 3, roof + 3);
                square(level, chunk, lamp(), 1, roof + 4, roof + 6);
                for (int x : new int[] {MIDDLE - 2, MIDDLE + 2}) {
                    for (int z : new int[] {MIDDLE - 2, MIDDLE + 2}) {
                        fill(level, chunk, fortress.pillar, x, roof + 4, YARD + z, x, roof + 6, YARD + z);
                    }
                }
                square(level, chunk, fortress.trim, 2, roof + 7, roof + 7);
                square(level, chunk, fortress.wall, 1, roof + 8, roof + 8);
                yield 8;
            }
            // A tenth blade, driven into the roof up to a third.
            case NINE_SWORDS -> {
                square(level, chunk, fortress.wall, 1, roof + 3, roof + 3);
                fill(level, chunk, Blocks.POLISHED_ANDESITE, MIDDLE - 1, roof + 4, YARD + MIDDLE, MIDDLE + 1, roof + 7, YARD + MIDDLE);
                fill(level, chunk, fortress.trim, MIDDLE - 3, roof + 8, YARD + MIDDLE, MIDDLE + 3, roof + 8, YARD + MIDDLE);
                fill(level, chunk, fortress.pillar, MIDDLE, roof + 9, YARD + MIDDLE, MIDDLE, roof + 10, YARD + MIDDLE);
                yield 11;
            }
            // A crown of icicles round the chimney.
            case SLOW_WINTER -> {
                square(level, chunk, fortress.wall, 1, roof + 3, roof + 6);
                for (int x = -2; x <= 2; x++) {
                    for (int z = -2; z <= 2; z++) {
                        if (Math.max(Math.abs(x), Math.abs(z)) == 2 && (x + z) % 2 == 0) {
                            int tall = Math.abs(x) == Math.abs(z) ? 5 : 3;
                            fill(level, chunk, Blocks.PACKED_ICE, MIDDLE + x, roof + 3, YARD + MIDDLE + z, MIDDLE + x, roof + 2 + tall, YARD + MIDDLE + z);
                            put(level, chunk, Blocks.BLUE_ICE, MIDDLE + x, roof + 3 + tall, YARD + MIDDLE + z);
                        }
                    }
                }
                yield 7;
            }
        };
    }

    /** Layers of a square around the middle of the hut, this far to each side. */
    private void square(WorldGenLevel level, BoundingBox chunk, Block block, int size, int from, int to) {
        fill(level, chunk, block, MIDDLE - size, from, YARD + MIDDLE - size, MIDDLE + size, to, YARD + MIDDLE + size);
    }
}
