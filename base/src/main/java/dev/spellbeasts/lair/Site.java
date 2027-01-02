package dev.spellbeasts.lair;

import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.PriorityQueue;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * A place that a {@link LairDesign} may take, before there is any land: only the shape that it is going to have is known, without
 * trees, ravines and the narrow kind of caves. Places are given as in a {@link LairPiece}: across to the right, and ahead.
 */
public final class Site {
    /** How far apart the places are that {@link #leadsOut} looks at. */
    private static final int STRIDE = 6;

    private final Structure.GenerationContext context;
    private final BlockPos door;
    private final Direction ahead;
    /** What has been looked at already. The land takes long to ask. */
    private final Map<Part, NoiseColumn> columns;

    private record Part(int x, int z, int lowest, int highest) {
    }

    Site(Structure.GenerationContext context, BlockPos door, Direction ahead) {
        this(context, door, ahead, new HashMap<>());
    }

    private Site(Structure.GenerationContext context, BlockPos door, Direction ahead, Map<Part, NoiseColumn> columns) {
        this.context = context;
        this.door = door;
        this.ahead = ahead;
        this.columns = columns;
    }

    /** The same place, for a lair that is turned to the right. */
    Site turned() {
        return new Site(context, door, ahead.getClockWise(), columns);
    }

    Direction ahead() {
        return ahead;
    }

    public int seaLevel() {
        return context.chunkGenerator().getSeaLevel();
    }

    /** The lowest height there is. */
    public int bottom() {
        return context.heightAccessor().getMinY();
    }

    /** The lowest free block above the ground, or above the water. */
    public int surface(int across, int in) {
        return height(across, in, Heightmap.Types.WORLD_SURFACE_WG);
    }

    /** The lowest block above the ground that is not solid, so in a lake the one above its bed. */
    public int ground(int across, int in) {
        return height(across, in, Heightmap.Types.OCEAN_FLOOR_WG);
    }

    private int height(int across, int in, Heightmap.Types type) {
        BlockPos at = at(across, in);
        return context.chunkGenerator().getFirstFreeHeight(at.getX(), at.getZ(), type, context.heightAccessor(), context.randomState());
    }

    /**
     * Dry ground that is level enough: looks at a grid of 3x3 columns over this rectangle and gives the height in the middle
     * of them all when they are sorted. Empty if they differ by more than this, or if any is under water.
     */
    public OptionalInt level(int across0, int in0, int across1, int in1, int maxSlope) {
        int[] heights = new int[9];
        for (int i = 0; i < 9; i++) {
            int across = across0 + (across1 - across0) * (i % 3) / 2;
            int in = in0 + (in1 - in0) * (i / 3) / 2;
            heights[i] = surface(across, in);
            if (heights[i] <= seaLevel()) {
                return OptionalInt.empty();
            }
        }
        Arrays.sort(heights);
        return heights[8] - heights[0] > maxSlope ? OptionalInt.empty() : OptionalInt.of(heights[4]);
    }

    /**
     * The floor of a cave: the highest place between these heights with solid ground below and this much air above it. For
     * lairs that one finds from a cave or in the Nether. Only knows the big caves.
     */
    public OptionalInt caveFloor(int across, int in, int minY, int maxY, int air) {
        BlockPos at = at(across, in);
        NoiseColumn column = column(at, minY - 1, maxY + air);
        int free = 0;
        for (int y = maxY + air; y >= Math.max(minY - 1, bottom()); y--) {
            BlockState state = block(column, y);
            if (state.isAir()) {
                free++;
            } else {
                if (free >= air && y < maxY && state.getFluidState().isEmpty()) {
                    return OptionalInt.of(y + 1);
                }
                free = 0;
            }
        }
        return OptionalInt.empty();
    }

    /** Whether every block of this column between the two heights is so. */
    public boolean all(int across, int in, int minY, int maxY, Predicate<BlockState> test) {
        BlockPos at = at(across, in);
        NoiseColumn column = column(at, minY, maxY);
        for (int y = minY; y <= maxY; y++) {
            if (!test.test(block(column, y))) {
                return false;
            }
        }
        return true;
    }

    /** Only the part between these heights, in whole sections, because a column from top to bottom takes ten times as long. */
    private NoiseColumn column(BlockPos at, int minY, int maxY) {
        int lowest = Math.max(bottom(), Math.floorDiv(minY, 16) * 16);
        int highest = Math.min(context.heightAccessor().getMaxY() + 1, Math.floorDiv(maxY, 16) * 16 + 16);
        return columns.computeIfAbsent(new Part(at.getX(), at.getZ(), lowest, highest), part ->
                context.chunkGenerator().getBaseColumn(part.x, part.z, LevelHeightAccessor.create(lowest, highest - lowest), context.randomState()));
    }

    /** The game doesn't know yet which rock it will be, and gives null for it. */
    private static BlockState block(NoiseColumn column, int y) {
        return column.isSolid(y) ? Blocks.STONE.defaultBlockState() : column.getBlock(y);
    }

    /** The biome at this height. */
    public Holder<Biome> biome(int across, int y, int in) {
        BlockPos at = at(across, in);
        return context.noiseBiomeResolver().getNoiseBiome(QuartPos.fromBlock(at.getX()), QuartPos.fromBlock(y), QuartPos.fromBlock(at.getZ()));
    }

    /** Whether the lair would be in one of its own biomes there. */
    public boolean isHome(int across, int y, int in) {
        return context.validBiome().test(biome(across, y, in));
    }

    /** Whether a lair could be at home at any height here. Asking for biomes is far quicker than measuring the land, so ask this first. */
    boolean mayBeHome() {
        // The game keeps one biome for every four blocks.
        for (int y = bottom(); y <= context.heightAccessor().getMaxY(); y += QuartPos.SIZE) {
            if (isHome(0, y, 0)) {
                return true;
            }
        }
        return false;
    }

    /**
     * For a lair whose gate is in the wall of a cave: whether there is a cave in front of the door that leads somewhere, and mostly
     * rock where its rooms will be. Looks at the likeliest reasons against it first.
     *
     * @param y    the floor of the cave at the door
     * @param gate how far ahead from the door the wall with the gate is
     * @param half how far its rooms reach to both sides
     * @param end  how far they reach ahead
     */
    boolean leadsIntoRock(int y, int gate, int half, int end) {
        int middle = (gate + end) / 2;
        int holes = 0;
        for (int[] at : new int[][] {{0, middle}, {0, end - 4}, {-half, middle}, {half, middle}, {0, gate + 4}}) {
            if (!all(at[0], at[1], y - 3, y + 4, state -> state.isSolid()) && ++holes > 1) {
                return false;
            }
        }
        int open = 0;
        for (int[] at : new int[][] {{0, -5}, {-5, -2}, {5, -2}}) {
            if (all(at[0], at[1], y + 2, y + 3, BlockState::isAir)) {
                open++;
            }
        }
        return open >= 2 && leadsOut(y, gate);
    }

    /**
     * Whether one can walk far away from the door, on the floor of a cave that is not just a pocket: only so somebody who explores
     * the caves will come by. Feels its way from the door, a few blocks at a time, over any slope that a cave has.
     */
    private boolean leadsOut(int y, int gate) {
        Map<List<Integer>, Integer> floors = new HashMap<>();
        // The furthest from the door first.
        PriorityQueue<List<Integer>> open = new PriorityQueue<>(Comparator.comparingInt(at -> -at.get(0) * at.get(0) - at.get(1) * at.get(1)));
        List<Integer> first = List.of(0, -1);
        floors.put(first, y);
        open.add(first);
        boolean isFar = false;
        for (int looked = 0; looked < 80 && !open.isEmpty();) {
            List<Integer> at = open.remove();
            isFar |= Math.hypot(at.get(0), at.get(1)) * STRIDE >= 30;
            if (isFar && floors.size() >= 12) {
                return true;
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                List<Integer> next = List.of(at.get(0) + side.getStepX(), at.get(1) + side.getStepZ());
                int across = next.get(0) * STRIDE;
                int in = next.get(1) * STRIDE;
                if (!floors.containsKey(next) && (in < gate - STRIDE || Math.abs(across) > 24)) {
                    looked++;
                    OptionalInt floor = caveFloor(across, in, floors.get(at) - STRIDE, floors.get(at) + STRIDE, 3);
                    if (floor.isPresent()) {
                        floors.put(next, floor.getAsInt());
                        open.add(next);
                    }
                }
            }
        }
        return false;
    }

    private BlockPos at(int across, int in) {
        return door.relative(ahead, in).relative(LairPiece.right(ahead), across);
    }
}
