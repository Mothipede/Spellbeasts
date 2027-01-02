package dev.spellbeasts.bookwild;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.feature.Feature;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The caves of the Bookwild. Each one stands alone: a slope leads down from the open into a first hall, from there a passage goes
 * down to a second and another to the last one, which is the deepest and the widest. There it ends. Whoever didn't find what they
 * were looking for goes out and looks for another cave, and never has to dig.
 *
 * <p>Every cell of {@link #CELL} blocks has one such {@link Cave}, or none where the lakes leave no room. That is worked out from
 * the world seed and the shape of the land alone, and each chunk changes only its own blocks, so it doesn't matter in which order
 * chunks are made.
 *
 * <p>Terrain can't do this: the world fills every hole below its sea level with ink.
 */
public class CaveFeature implements Feature {
    public static final MapCodec<CaveFeature> CODEC = MapCodec.unit(new CaveFeature());

    public static final int CELL = 176;
    /** How far apart the halls are, and how deep they lie, the first one first. The land is at about 48. */
    private static final int STEP = 50;
    private static final double[] DEPTHS = {32, 22, 12.5};
    /** Passages and the way out bend, but never more than this. */
    private static final int BEND = 10;
    /** Rock that always stays between a cave and the land or the ink above it. */
    private static final int ROOF = 6;
    /** Everything open below this is full of the liquid of the black lakes. */
    private static final int POOL = 9;
    /** One chunk in so many looks for a place for ore. Most have no cave wall, and get none. */
    private static final int ORE_CHUNKS = 3;
    private static final int DEEPEST_ORE = 9;
    /** One side hall in so many has a runeroot, which goes this far up from below its floor into its ceiling. */
    private static final int RUNEROOT_HALLS = 3;
    private static final int RUNEROOT_HEIGHT = 17;
    /** Every square of so many blocks has one big stalactite or stalagmite, or none. */
    private static final int CONES = 11;
    /** A way in never opens lower than this, or the lakes would run into it. */
    private static final int DRY_LAND = 45;
    /** Blocks a way in climbs for each block it goes along, and how long it can get before it gives up. */
    private static final double CLIMB = 0.62;
    private static final int LONGEST_WAY = 70;
    /** The caves worked out so far, for each world seed and cell. Forgotten when there are too many. */
    private static final Map<Cell, Optional<Cave>> KNOWN = new ConcurrentHashMap<>();
    private static final int MOST_KNOWN = 4096;
    private static final BlockState AIR = Blocks.CAVE_AIR.defaultBlockState();

    @Override
    public MapCodec<CaveFeature> codec() {
        return CODEC;
    }

    /** How high the land is somewhere, also where no chunk was made yet. */
    public interface Land {
        int at(int x, int z);

        static Land of(ChunkGenerator generator, LevelHeightAccessor heights, RandomState random) {
            return (x, z) -> generator.getFirstFreeHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, random);
        }

        static Land of(ServerLevel level) {
            return of(level.getChunkSource().getGenerator(), level, level.getChunkSource().randomState());
        }
    }

    /** The cave that is nearest to this place, or null if there is none far and wide. */
    public static @Nullable Cave nearest(long worldSeed, Land land, double x, double z) {
        int cellX = Mth.floor(x / CELL), cellZ = Mth.floor(z / CELL);
        Cave best = null;
        for (int i = -3; i <= 3; i++) {
            for (int j = -3; j <= 3; j++) {
                Cave cave = Cave.in(worldSeed, land, cellX + i, cellZ + j);
                if (cave != null && (best == null || Math.hypot(cave.first().x - x, cave.first().z - z) < Math.hypot(best.first().x - x, best.first().z - z))) {
                    best = cave;
                }
            }
        }
        return best;
    }

    /** The cave in the cell of this place, or null. */
    public static @Nullable Cave at(long worldSeed, Land land, int x, int z) {
        return Cave.in(worldSeed, land, Math.floorDiv(x, CELL), Math.floorDiv(z, CELL));
    }

    private static double bentX(int seed, double x, double z) {
        return x + 15 * noise(seed, x / 29.0, 0, z / 29.0) + 5 * noise(seed + 1, x / 9.0, 0, z / 9.0);
    }

    private static double bentZ(int seed, double x, double z) {
        return z + 15 * noise(seed + 2, x / 29.0, 0, z / 29.0) + 5 * noise(seed + 3, x / 9.0, 0, z / 9.0);
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        int seed = Long.hashCode(level.getSeed());
        Land shape = Land.of(level.getLevel());
        List<Cave> caves = new ArrayList<>();
        int around = BEND + LONGEST_WAY - CELL / 2 + STEP;
        for (int i = Math.floorDiv(origin.getX() - around, CELL); i <= Math.floorDiv(origin.getX() + 15 + around, CELL); i++) {
            for (int j = Math.floorDiv(origin.getZ() - around, CELL); j <= Math.floorDiv(origin.getZ() + 15 + around, CELL); j++) {
                Cave cave = Cave.in(level.getSeed(), shape, i, j);
                if (cave != null) {
                    caves.add(cave);
                }
            }
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = origin.getX(); x < origin.getX() + 16; x++) {
            for (int z = origin.getZ(); z < origin.getZ() + 16; z++) {
                int land = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
                for (Cave cave : caves) {
                    column(level, pos, seed, cave, x, z, land);
                }
            }
        }
        for (Cave cave : caves) {
            runeroot(level, seed, cave, origin);
        }
        for (int x = origin.getX(); x < origin.getX() + 16; x++) {
            for (int z = origin.getZ(); z < origin.getZ() + 16; z++) {
                int land = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
                dress(level, pos, seed, x, z, land);
            }
        }
        ore(level, pos, random, origin);
        return true;
    }

    private static void column(WorldGenLevel level, BlockPos.MutableBlockPos pos, int seed, Cave cave, int x, int z, int land) {
        // Bent a little, so that no passage is straight and no hall is a circle.
        double bentX = bentX(seed, x, z);
        double bentZ = bentZ(seed, x, z);
        double room = cave.room(bentX, bentZ);
        double slope = cave.way(bentX, bentZ);
        double low = cave.low(x, z);
        double middle = low + 4;
        int bottom = Mth.floor(middle - Math.min(room * 0.45, 7)), top = Mth.floor(middle + room * 0.75);
        bottom = Math.max(bottom, POOL - 4);
        top = Math.min(top, land - ROOF);
        double pillar = room > 11 ? noise(seed + 5, x / 9.0, 0, z / 9.0) : 0;
        if (room >= 1.5 && top - bottom >= 3) {
            for (int y = bottom; y < top; y++) {
                // Pillars of rock in the wide halls, thin in the middle and wide at both ends.
                double up = 2.0 * (y - bottom) / (top - bottom) - 1;
                if (pillar > 0.39 - 0.14 * up * up) {
                    continue;
                }
                // Lumps on the walls and the ceiling.
                double bump = 3.2 * noise(seed + 6, x / 6.0, y / 6.0, z / 6.0) + 6 * noise(seed + 7, x / 13.0, y / 11.0, z / 13.0);
                if (y < bottom + 1 || top - y > bump && room > 1.5 + Math.max(0, bump) * 0.3) {
                    dig(level, pos.set(x, y, z));
                }
            }
        }
        // The way in: a slope from the open to the hall.
        // A tree of the next chunk that already stands here keeps the ground under it.
        if (slope > 0 && land > DRY_LAND && !level.getBlockState(pos.set(x, land, z)).is(BlockTags.LOGS)) {
            double height = slope;
            int foot = Mth.floor(height);
            double wide = 5.5 + 2 * noise(seed + 8, x / 8.0, 0, z / 8.0);
            for (int y = Math.max(foot, 4); y < Math.min(land + 1, height + wide); y++) {
                dig(level, pos.set(x, y, z));
            }
            // And its litter and plants go with the ground.
            for (int y = land; y < land + 3; y++) {
                BlockState left = level.getBlockState(pos.set(x, y, z));
                if (!left.isAir() && !left.canSurvive(level, pos)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** Now and then one or two pieces of runesilver that look out of a wall, and more of them the deeper one goes. */
    private static void ore(WorldGenLevel level, BlockPos.MutableBlockPos pos, RandomSource random, BlockPos origin) {
        if (random.nextInt(ORE_CHUNKS) != 0) {
            return;
        }
        for (int tries = 0; tries < 60; tries++) {
            // One block from the border, so that everything looked at is in this chunk.
            int x = origin.getX() + 1 + random.nextInt(14), y = DEEPEST_ORE + Math.min(random.nextInt(32), random.nextInt(32)), z = origin.getZ() + 1 + random.nextInt(14);
            if (!level.getBlockState(pos.set(x, y, z)).is(BookwildBlocks.PRESSED_PAPER)) {
                continue;
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (level.getBlockState(pos.set(x, y, z).move(side)).is(Blocks.CAVE_AIR)) {
                    level.setBlock(pos.set(x, y, z), BookwildBlocks.RUNESILVER_ORE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    if (random.nextBoolean() && level.getBlockState(pos.set(x, y + 1, z)).is(BookwildBlocks.PRESSED_PAPER)) {
                        level.setBlock(pos, BookwildBlocks.RUNESILVER_ORE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                    return;
                }
            }
        }
    }

    /** The blocks of this cave's runeroot that lie in this chunk, if it has one. */
    private static void runeroot(WorldGenLevel level, int seed, Cave cave, BlockPos chunk) {
        BlockPos bottom = cave.runeroot();
        if (bottom == null) {
            return;
        }
        RunerootShape.blocks(bottom, RUNEROOT_HEIGHT, random(seed + 41, bottom.getX(), 0, bottom.getZ()) * Math.PI * 2).forEach((pos, axis) -> {
            if (pos.getX() >> 4 == chunk.getX() >> 4 && pos.getZ() >> 4 == chunk.getZ() >> 4 && level.getBlockState(pos).is(Blocks.CAVE_AIR)) {
                level.setBlock(pos, CaveBlocks.RUNEROOT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis), Block.UPDATE_CLIENTS);
            }
        });
    }

    private static void dig(WorldGenLevel level, BlockPos.MutableBlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(BookwildBlocks.PRESSED_PAPER) || state.is(BookwildBlocks.PAPER_SOIL) || state.is(BookwildBlocks.PAPER_TURF) || state.is(BookwildBlocks.CRIMSON_MOSS)
            || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.GRAVEL) || state.is(Blocks.POWDER_SNOW)) {
            level.setBlock(pos, AIR, Block.UPDATE_CLIENTS);
        }
    }

    /** Goes down one column and puts moss, wax and plants on every floor and ceiling in it. */
    private static void dress(WorldGenLevel level, BlockPos.MutableBlockPos pos, int seed, int x, int z, int land) {
        double wax = noise(seed + 9, x / 26.0, 0, z / 26.0) + 0.35 * noise(seed + 10, x / 6.0, 0, z / 6.0);
        double moss = noise(seed + 11, x / 21.0, 0, z / 21.0) + 0.35 * noise(seed + 12, x / 5.0, 0, z / 5.0);
        // First where it is open, and only then what grows there. Or it would take the end of a spike for the next ceiling.
        int ceiling = -1;
        for (int y = land + 1; y > 2; y--) {
            boolean here = level.getBlockState(pos.set(x, y, z)).is(Blocks.CAVE_AIR);
            if (here && ceiling < 0) {
                ceiling = y;
            } else if (!here && ceiling >= 0) {
                int top = ceiling, floor = y;
                ceiling = -1;
                if (top < land - 1) {
                    ceiling(level, pos, seed, x, top, z, wax);
                }
                if (top - floor >= 2) {
                    floor(level, pos, seed, x, floor, z, free(level, pos, x, floor + 1, z, 1), wax, moss, top >= land - 1);
                }
                y = floor;
            }
        }
    }

    /** How many blocks are open from here on. */
    private static int free(WorldGenLevel level, BlockPos.MutableBlockPos pos, int x, int y, int z, int step) {
        int free = 0;
        while (free < 40 && level.getBlockState(pos.set(x, y + free * step, z)).is(Blocks.CAVE_AIR)) {
            free++;
        }
        return free;
    }

    private static void ceiling(WorldGenLevel level, BlockPos.MutableBlockPos pos, int seed, int x, int y, int z, double wax) {
        if (level.getBlockState(pos.set(x, y + 1, z)).is(CaveBlocks.RUNEROOT)) {
            return;
        }
        double roll = random(seed + 20, x, y, z);
        int free = Math.min(free(level, pos, x, y, z, -1), 14);
        if (cone(level, pos, seed, x, y, z, free, true)) {
            return;
        }
        if (wax > 0.10) {
            level.setBlock(pos.set(x, y + 1, z), CaveBlocks.RED_WAX.defaultBlockState(), Block.UPDATE_CLIENTS);
            // Thick wax hangs lower where there is more of it.
            int thick = (int) (Math.max(0, noise(seed + 13, x / 3.5, 0, z / 3.5) - 0.12) * 26 * Math.min(1, (wax - 0.10) * 6));
            thick = Math.min(thick, free - 5);
            for (int i = 0; i < thick; i++) {
                level.setBlock(pos.set(x, y - i, z), CaveBlocks.RED_WAX.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            if (roll < 0.22 && free > 4) {
                spike(level, pos, CaveBlocks.RED_SPIKE, x, y - Math.max(thick, 0), z, roll < 0.05 ? 3 : roll < 0.12 ? 2 : 1, true);
            }
        } else if (roll > 0.94 && noise(seed + 16, x / 7.0, 0, z / 7.0) > 0 && free > 4) {
            spike(level, pos, CaveBlocks.BLACK_SPIKE, x, y, z, 1 + (int) ((roll - 0.94) * 50), true);
        } else if (roll < 0.10 && noise(seed + 14, x / 8.0, 0, z / 8.0) > 0 && free > 4) {
            hang(level, pos, CaveBlocks.CRIMSON_VINE, x, y, z, Math.min(free - 3, 1 + (int) (random(seed + 21, x, y, z) * 8)));
        }
    }

    private static void hang(WorldGenLevel level, BlockPos.MutableBlockPos pos, Block block, int x, int y, int z, int length) {
        for (int i = 0; i < length; i++) {
            level.setBlock(pos.set(x, y - i, z), block.defaultBlockState().setValue(HangingBlock.TIP, i == length - 1), Block.UPDATE_CLIENTS);
        }
    }

    private static void floor(WorldGenLevel level, BlockPos.MutableBlockPos pos, int seed, int x, int y, int z, int room, double wax, double moss, boolean outside) {
        if (level.getBlockState(pos.set(x, y, z)).is(CaveBlocks.RUNEROOT)) {
            return;
        }
        if (y < POOL - 1) {
            for (int i = y + 1; i < POOL; i++) {
                level.setBlock(pos.set(x, i, z), BookwildBlocks.INK.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            return;
        }
        if (!outside && cone(level, pos, seed, x, y + 1, z, room, false)) {
            return;
        }
        double roll = random(seed + 22, x, y, z);
        BlockState plant = null;
        if (wax > 0.10 && !outside) {
            if (wax > 0.16) {
                level.setBlock(pos.set(x, y, z), CaveBlocks.RED_WAX.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            // Candles grow where wax dripped for long, in groups and on stumps.
            double group = noise(seed + 15, x / 3.0, 0, z / 3.0);
            if (group > 0.17 && room > 5) {
                int stump = Math.min((int) ((group - 0.17) * 16), room - 4);
                for (int i = 1; i <= stump; i++) {
                    level.setBlock(pos.set(x, y + i, z), CaveBlocks.RED_WAX.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                y += stump;
                plant = roll < 0.7 ? candles(roll < 0.15 ? Blocks.CANDLE : Blocks.DYED_CANDLE.red(), 2 + (int) (random(seed + 23, x, y, z) * 3)) : null;
            } else if (roll < 0.02) {
                plant = candles(Blocks.DYED_CANDLE.red(), 3);
            } else if (roll < 0.09 && room > 4) {
                spike(level, pos, CaveBlocks.RED_SPIKE, x, y + 1, z, roll < 0.04 ? 2 : 1, false);
            }
        } else if (moss > -0.04) {
            level.setBlock(pos.set(x, y, z), BookwildBlocks.CRIMSON_MOSS.defaultBlockState(), Block.UPDATE_CLIENTS);
            plant = roll < 0.13 ? BookwildBlocks.CRIMSON_GRASS.defaultBlockState() : roll < 0.17 ? BookwildBlocks.CRIMSON_FERN.defaultBlockState()
                : roll > 0.985 ? BookwildBlocks.INKCAP.defaultBlockState()
                // These hurt.
                : !outside && roll > 0.965 ? BookwildBlocks.POISON_CAP.defaultBlockState() : !outside && roll > 0.95 ? BookwildBlocks.BRAMBLE.defaultBlockState() : null;
        } else if (roll < 0.028 && !outside) {
            plant = candles(Blocks.DYED_CANDLE.red(), 2 + (int) (roll * 107));
        }
        if (plant == null && !outside && room > 4 && wax <= 0.10 && roll > 0.5 && roll < 0.55 && noise(seed + 16, x / 7.0, 0, z / 7.0) > 0) {
            spike(level, pos, CaveBlocks.BLACK_SPIKE, x, y + 1, z, 1 + (int) ((roll - 0.5) * 50), false);
        }
        if (plant != null) {
            level.setBlock(pos.set(x, y + 1, z), plant, Block.UPDATE_CLIENTS);
        }
    }

    /**
     * The big stalactites and stalagmites, wide at the rock and ending in a point. One under a ceiling often has one on the floor
     * below it. {@code y} is the first open block, {@code free} how far it is to the other side.
     */
    private static boolean cone(WorldGenLevel level, BlockPos.MutableBlockPos pos, int seed, int x, int y, int z, int free, boolean hanging) {
        if (free < 8) {
            return false;
        }
        int cellX = Math.floorDiv(x, CONES), cellZ = Math.floorDiv(z, CONES);
        for (int i = cellX - 1; i <= cellX + 1; i++) {
            for (int j = cellZ - 1; j <= cellZ + 1; j++) {
                if (random(seed + 24, i, 0, j) > 0.5 || random(seed + (hanging ? 25 : 26), i, 0, j) > 0.75) {
                    continue;
                }
                double size = random(seed + 27, i, 0, j);
                double far = Math.hypot(x - (i + random(seed + 28, i, 0, j)) * CONES, z - (j + random(seed + 29, i, 0, j)) * CONES) / (1.7 + 2 * size);
                if (far >= 1) {
                    continue;
                }
                boolean red = random(seed + 35, i, 0, j) < 0.5;
                // Ragged at the sides, and never so long that it closes the way.
                int length = (int) (Math.min(5 + 8 * size, free * 0.42) * Math.pow(1 - far, 1.3) + 1.2 * random(seed + 36, x, 0, z)), step = hanging ? -1 : 1;
                Block rock = red ? CaveBlocks.RED_WAX : BookwildBlocks.PRESSED_PAPER;
                level.setBlock(pos.set(x, y - step, z), rock.defaultBlockState(), Block.UPDATE_CLIENTS);
                for (int k = 0; k < length; k++) {
                    level.setBlock(pos.set(x, y + k * step, z), rock.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                int point = far < 0.35 ? 3 : random(seed + 37, x, 0, z) < 0.45 ? 1 + (int) (2 * random(seed + 38, x, 0, z)) : 0;
                spike(level, pos, red ? CaveBlocks.RED_SPIKE : CaveBlocks.BLACK_SPIKE, x, y + length * step, z, point, hanging);
                return true;
            }
        }
        return false;
    }

    /** {@code y} is the end at the rock. Shorter where there is less room, so that its point never touches anything. */
    private static void spike(WorldGenLevel level, BlockPos.MutableBlockPos pos, Block block, int x, int y, int z, int length, boolean hanging) {
        int step = hanging ? -1 : 1;
        length = Math.min(length, free(level, pos, x, y, z, step) - 2);
        for (int i = 0; i < length; i++) {
            level.setBlock(pos.set(x, y + i * step, z), block.defaultBlockState().setValue(SpikeBlock.HANGING, hanging).setValue(SpikeBlock.THICK, Math.min(length - 1 - i, 2)), Block.UPDATE_CLIENTS);
        }
    }

    /** They aren't lit. A player who lights one has clean air around it, see {@link CaveSpores}. */
    private static BlockState candles(Block kind, int count) {
        return kind.defaultBlockState().setValue(CandleBlock.CANDLES, Math.clamp(count, 1, 4));
    }

    private record Cell(long worldSeed, int x, int z) {
    }

    /** One round hall, in the land as it is before it is bent. {@code low} is about the height of its floor. */
    private record Hall(double x, double z, double wide, double tall, double low) {
        private Hall next(double angle, double far, double wide, double tall, double low) {
            return new Hall(x + Math.cos(angle) * far, z + Math.sin(angle) * far, wide, tall, low);
        }
    }

    /** A passage from one hall to another. */
    private record Passage(Hall from, Hall to) {
        /** 0 at the one end, 1 at the other. */
        private double along(double x, double z) {
            double dx = to.x - from.x, dz = to.z - from.z;
            return Math.clamp(((x - from.x) * dx + (z - from.z) * dz) / (dx * dx + dz * dz), 0, 1);
        }

        private double beside(double x, double z) {
            double along = along(x, z);
            return Math.hypot(x - Mth.lerp(along, from.x, to.x), z - Mth.lerp(along, from.z, to.z));
        }

        /** Level in the halls, and down in between. */
        private double low(double x, double z) {
            double length = Math.hypot(to.x - from.x, to.z - from.z), start = 0.6 * from.wide / length, end = 1 - 0.6 * to.wide / length;
            return Mth.clampedLerp((along(x, z) - start) / (end - start), from.low, to.low);
        }
    }

    /** One cave. {@code turn} is the direction in which its way out climbs, {@code side} a small hall beside the second one, or null. */
    public record Cave(int seed, List<Hall> halls, @Nullable Hall side, List<Passage> passages, double turn) {
        private static final int TURNS = 8;

        private static @Nullable Cave in(long worldSeed, Land land, int cellX, int cellZ) {
            Cell cell = new Cell(worldSeed, cellX, cellZ);
            Optional<Cave> known = KNOWN.get(cell);
            if (known == null) {
                known = Optional.ofNullable(find(Long.hashCode(worldSeed), land, cellX, cellZ));
                if (KNOWN.size() > MOST_KNOWN) {
                    KNOWN.clear();
                }
                KNOWN.put(cell, known);
            }
            return known.orElse(null);
        }

        /** Turned so that its way leads out on dry land, and so that no lake cuts it off. */
        private static @Nullable Cave find(int seed, Land land, int cellX, int cellZ) {
            double first = random(seed + 33, cellX, 0, cellZ);
            for (int i = 0; i < TURNS; i++) {
                Cave cave = of(seed, cellX, cellZ, (first + (double) (i * 3) / TURNS) * Math.PI * 2);
                if (cave.fits(land)) {
                    return cave;
                }
            }
            return null;
        }

        private static Cave of(int seed, int cellX, int cellZ, double turn) {
            double size = random(seed + 32, cellX, 0, cellZ), bend = random(seed + 34, cellX, 0, cellZ) - 0.5;
            Hall second = new Hall((cellX + 0.5) * CELL, (cellZ + 0.5) * CELL, 15 + 5 * random(seed + 30, cellX, 0, cellZ), 17, DEPTHS[1]);
            Hall top = second.next(turn, STEP, 13 + 4 * random(seed + 31, cellX, 0, cellZ), 14, DEPTHS[0]);
            Hall last = second.next(turn + Math.PI + 1.6 * bend, STEP, 19 + 6 * size, 20 + 7 * size, DEPTHS[2]);
            // On the side from which the last passage bends away.
            Hall side = random(seed + 39, cellX, 0, cellZ) < 0.6 ? second.next(turn + Math.PI / 2 * (bend > 0 ? 1 : -1), 34, 9, 10, DEPTHS[1] - 2) : null;
            List<Passage> passages = new ArrayList<>(List.of(new Passage(top, second), new Passage(second, last)));
            if (side != null) {
                passages.add(new Passage(second, side));
            }
            return new Cave(seed, List.of(top, second, last), side, passages, turn);
        }

        private boolean fits(Land land) {
            for (Passage passage : passages) {
                for (double along = 0; along <= 1; along += 0.25) {
                    double x = Mth.lerp(along, passage.from.x, passage.to.x), z = Mth.lerp(along, passage.from.z, passage.to.z);
                    BlockPos at = unbent(seed, x, z);
                    if (land.at(at.getX(), at.getZ()) < passage.low(x, z) + 8 + ROOF) {
                        return false;
                    }
                }
            }
            return mouth(land) != null;
        }

        /** Where the way comes out into the open, or null. */
        public @Nullable BlockPos mouth(Land land) {
            for (int far = 0; far <= LONGEST_WAY; far += 2) {
                double x = first().x + Math.cos(turn) * far, z = first().z + Math.sin(turn) * far;
                BlockPos at = unbent(seed, x, z);
                int top = land.at(at.getX(), at.getZ());
                if (top <= way(x, z) + 1) {
                    return top > DRY_LAND ? at.atY(top) : null;
                }
            }
            return null;
        }

        private Hall first() {
            return halls.getFirst();
        }

        /** The middle of each hall on its floor, the first one first. */
        public List<BlockPos> middles() {
            return halls.stream().map(hall -> {
                BlockPos middle = unbent(seed, hall.x, hall.z);
                return middle.atY(Mth.floor(floor(middle.getX(), middle.getZ())));
            }).toList();
        }

        /** The lowest point of the runeroot in the side hall, a little below the floor. Null where there is none. */
        public @Nullable BlockPos runeroot() {
            if (side == null || random(seed + 40, Mth.floor(side.x), 0, Mth.floor(side.z)) * RUNEROOT_HALLS >= 1) {
                return null;
            }
            BlockPos middle = unbent(seed, side.x, side.z);
            return middle.atY(Mth.floor(floor(middle.getX(), middle.getZ())) - 3);
        }

        /** The direction in which one comes into the last hall. */
        public Direction lastWay() {
            return Direction.getApproximateNearest(halls.get(2).x - halls.get(1).x, 0, halls.get(2).z - halls.get(1).z);
        }

        /** The direction of the way out of the first hall, as the yaw of someone who looks there. */
        float yawOut() {
            return (float) Math.toDegrees(Math.atan2(-Math.cos(turn), Math.sin(turn)));
        }

        /** How high the floor of a passage is where one leads through this column. */
        public double floor(int x, int z) {
            return low(x, z) + 0.4;
        }

        private double low(int x, int z) {
            double bentX = bentX(seed, x, z), bentZ = bentZ(seed, x, z);
            Passage here = Collections.min(passages, Comparator.comparingDouble(passage -> passage.beside(bentX, bentZ)));
            return here.low(bentX, bentZ) + 4 * noise(seed + 4, x / 34.0, 0, z / 34.0);
        }

        /** How high the cave is at this place, or 0 in the rock. */
        private double room(double x, double z) {
            double room = side == null ? 0 : dome(Math.hypot(x - side.x, z - side.z) / side.wide) * side.tall;
            for (Hall hall : halls) {
                room = Math.max(room, dome(Math.hypot(x - hall.x, z - hall.z) / hall.wide) * hall.tall);
            }
            for (Passage passage : passages) {
                room = Math.max(room, dome(passage.beside(x, z) / 6.5) * 8);
            }
            return room;
        }

        /** How high the floor of the way out is at this place, or below 0 beside it. */
        private double way(double px, double pz) {
            Hall hall = first();
            double along = (px - hall.x) * Math.cos(turn) + (pz - hall.z) * Math.sin(turn), beside = Math.abs((pz - hall.z) * Math.cos(turn) - (px - hall.x) * Math.sin(turn));
            // Round at the sides, like a trodden path.
            return along < 0 || along > LONGEST_WAY || beside > 4.5 ? -1 : hall.low - 1 + Math.max(0, along - 0.6 * hall.wide) * CLIMB + beside * beside * 0.09;
        }
    }

    /** The place that is bent to this one. */
    private static BlockPos unbent(int seed, double x, double z) {
        double atX = x, atZ = z;
        for (int i = 0; i < 12; i++) {
            double offX = x - bentX(seed, atX, atZ), offZ = z - bentZ(seed, atX, atZ);
            atX += offX / 2;
            atZ += offZ / 2;
        }
        return BlockPos.containing(atX, 0, atZ);
    }

    /** 1 in the middle, 0 from the edge on, with steep sides like a dome. */
    private static double dome(double far) {
        return far >= 1 ? 0 : Math.sqrt(1 - far * far);
    }

    /** From 0 to 1, always the same for the same place. */
    private static double random(int seed, int x, int y, int z) {
        int h = seed * 1274126177 ^ x * 374761393 + y * 668265263 + z * 1103515245;
        h = (h ^ h >>> 13) * 1274126177;
        h = (h ^ h >>> 15) * 668265263;
        return ((h ^ h >>> 16) & 0xFFFF) / 65536.0;
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    /** Smooth noise from -0.5 to 0.5. */
    private static double noise(int seed, double x, double y, double z) {
        int x0 = Mth.floor(x), y0 = Mth.floor(y), z0 = Mth.floor(z);
        double tx = smooth(x - x0), ty = smooth(y - y0), tz = smooth(z - z0);
        double low = Mth.lerp2(tx, tz, random(seed, x0, y0, z0), random(seed, x0 + 1, y0, z0), random(seed, x0, y0, z0 + 1), random(seed, x0 + 1, y0, z0 + 1));
        if (ty == 0) {
            return low - 0.5;
        }
        double high = Mth.lerp2(tx, tz, random(seed, x0, y0 + 1, z0), random(seed, x0 + 1, y0 + 1, z0), random(seed, x0, y0 + 1, z0 + 1), random(seed, x0 + 1, y0 + 1, z0 + 1));
        return Mth.lerp(ty, low, high) - 0.5;
    }
}
