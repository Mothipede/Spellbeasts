package dev.spellbeasts.test.bookwild;

import dev.spellbeasts.bookwild.BookwildBlocks;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.RandomState;

/** Makes a square of Bookwild chunks and measures it: biomes, blocks, heights, and how far you walk without seeing anything. */
final class BookwildSurvey {
    /** Cases stand on this height; see {@code BookcaseFeature}. */
    private static final int CASE_FLOOR = 47;
    /** The surface of the lakes and of the Blank Page: the highest block, one lower than where you stand. */
    private static final int INK_TOP = 39, PAGE_TOP = 53;
    /** Nothing reaches higher than this. */
    private static final int TOP = 90;

    /** From this distance a small sight catches the eye. */
    private static final int SEEN_WITHIN = 24;

    final Map<String, Integer> biomes = new TreeMap<>();
    final Map<String, Integer> blocks = new TreeMap<>();
    /** Paper where only shelf wood belongs: inside the plots of the bookcases. */
    final Map<String, Integer> paperInCases = new TreeMap<>();
    /** The heights of the ground in each biome, from low to high. */
    final Map<String, List<Integer>> heights = new TreeMap<>();
    /** Columns of the fen that are lake, and columns of the Blank Page where you stand at y 54. */
    int lakeColumns, flatPageColumns;
    /** Ladders that begin on the lowest ledge, and those that you reach from the ground with one step. */
    int lowestLadders, reachableLadders;
    /** The longest straight walk without a chest, a lectern, a page or a drawing in sight, in blocks. */
    int longestDullWalk;
    /** The biome in which that walk begins. */
    String dullWalkStartsIn = "";

    /** Generates the chunks one by one and returns the milliseconds each took on average. */
    static double generate(ServerLevel level, int chunkX, int chunkZ, int side) {
        long start = System.nanoTime();
        for (int x = 0; x < side; x++) {
            for (int z = 0; z < side; z++) {
                level.getChunk(chunkX + x, chunkZ + z);
            }
        }
        return (System.nanoTime() - start) / 1e6 / (side * side);
    }

    /** The place, out of a wide area, with the most of this biome within 80 blocks around it. Needs no chunks. */
    static BlockPos middleOf(ServerLevel wild, ResourceKey<Biome> biome) {
        NoiseBiomeResolver exact = wild.getChunkSource().getGenerator().getBiomeSource().createUncachedResolver(wild.getChunkSource().randomState());
        BlockPos best = BlockPos.ZERO;
        int most = -1;
        // Away from the middle of the world, where the other tests build.
        for (int x = 1000; x < 3000; x += 32) {
            for (int z = 1000; z < 3000; z += 32) {
                int fitting = 0;
                for (int dx = -80; dx <= 80; dx += 20) {
                    for (int dz = -80; dz <= 80; dz += 20) {
                        fitting += exact.getNoiseBiome(QuartPos.fromBlock(x + dx), 12, QuartPos.fromBlock(z + dz)).is(biome) ? 1 : 0;
                    }
                }
                if (fitting > most) {
                    most = fitting;
                    best = new BlockPos(x, 48, z);
                }
            }
        }
        return best;
    }

    /** How much of a wide area each biome takes, in percent. Asks the biome source, so it needs no chunks. */
    static Map<String, Integer> shares(ServerLevel wild, long seed) {
        var generator = wild.getChunkSource().getGenerator();
        RandomState random = RandomState.createForGenerator(wild.registryAccess().lookupOrThrow(Registries.NOISE), seed, generator, wild);
        NoiseBiomeResolver biomes = generator.getBiomeSource().createUncachedResolver(random);
        Map<String, Integer> shares = new TreeMap<>();
        for (int x = 0; x < 100; x++) {
            for (int z = 0; z < 100; z++) {
                // Every 40 blocks, so 4000 by 4000 in all.
                shares.merge(biomes.getNoiseBiome(x * 10, 12, z * 10).unwrapKey().orElseThrow().identifier().getPath(), 1, Integer::sum);
            }
        }
        shares.replaceAll((biome, count) -> Math.round(count / 100F));
        return shares;
    }

    /** Measures the square with this corner. The chunks are made if they don't exist yet. */
    static BookwildSurvey of(ServerLevel wild, int chunkX, int chunkZ, int side) {
        BookwildSurvey survey = new BookwildSurvey();
        NoiseBiomeResolver exact = wild.getChunkSource().getGenerator().getBiomeSource().createUncachedResolver(wild.getChunkSource().randomState());
        int size = side * 16;
        boolean[][] sightNear = new boolean[size][size];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int px = 0; px < size; px++) {
            for (int pz = 0; pz < size; pz++) {
                int x = chunkX * 16 + px, z = chunkZ * 16 + pz;
                LevelChunk chunk = wild.getChunk(x >> 4, z >> 4);
                String biome = exact.getNoiseBiome(QuartPos.fromBlock(x), 12, QuartPos.fromBlock(z)).unwrapKey().orElseThrow().identifier().getPath();
                boolean cliffPlot = biome.equals("shelf_cliffs");
                survey.biomes.merge(biome, 1, Integer::sum);
                int ground = 0;
                for (int y = 0; y < TOP; y++) {
                    BlockState state = chunk.getBlockState(pos.set(x, y, z));
                    if (state.isAir()) {
                        continue;
                    }
                    survey.blocks.merge(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath(), 1, Integer::sum);
                    if (isGround(state)) {
                        ground = y;
                    }
                    if (cliffPlot && y >= CASE_FLOOR && (state.is(BookwildBlocks.PAPER_TURF) || state.is(BookwildBlocks.PRESSED_PAPER))) {
                        survey.paperInCases.merge(state.getBlock() + " at height " + y, 1, Integer::sum);
                    }
                    if (state.is(Blocks.CHEST) || state.is(Blocks.BARREL) || state.is(Blocks.LECTERN) || state.is(BookwildBlocks.DOORWAY)) {
                        markNear(sightNear, px, pz);
                    }
                    if (y == CASE_FLOOR && state.is(Blocks.LADDER)) {
                        survey.countLadder(wild, pos.immutable(), state.getValue(LadderBlock.FACING));
                    }
                }
                survey.heights.computeIfAbsent(biome, b -> new ArrayList<>()).add(ground);
                if (biome.equals("ink_fen") && chunk.getFluidState(pos.set(x, INK_TOP, z)).is(BookwildBlocks.INK_TAG)) {
                    survey.lakeColumns++;
                }
                if (biome.equals("blank_page") && ground == PAGE_TOP) {
                    survey.flatPageColumns++;
                }
            }
        }
        survey.heights.values().forEach(Collections::sort);
        survey.walk(sightNear, (px, pz) -> exact.getNoiseBiome(QuartPos.fromBlock(chunkX * 16 + px), 12, QuartPos.fromBlock(chunkZ * 16 + pz))
            .unwrapKey().orElseThrow().identifier().getPath());
        return survey;
    }

    /** Whether you walk on this, and don't climb it. Barrels are here because drawings have one as an eye. */
    private static boolean isGround(BlockState state) {
        return state.is(BookwildBlocks.PAPER_TURF) || state.is(BookwildBlocks.CRIMSON_MOSS) || state.is(BookwildBlocks.PAPER_SOIL) || state.is(BookwildBlocks.PRESSED_PAPER)
            || state.is(BookwildBlocks.PAGE_BLOCK) || state.is(Blocks.MUD) || state.is(Blocks.CONCRETE.black()) || state.is(Blocks.BARREL);
    }

    /** Looks at the ground just in front of the ledge that this ladder stands on. */
    private void countLadder(ServerLevel wild, BlockPos ladder, Direction out) {
        BlockPos front = ladder.relative(out);
        // Inside a case or over ink nobody walks up to it.
        if (!wild.isEmptyBlock(front) || !wild.getFluidState(front.atY(INK_TOP)).isEmpty()) {
            return;
        }
        lowestLadders++;
        // One block lower than the ledge is a step you can jump.
        if (!wild.isEmptyBlock(front.below()) || !wild.isEmptyBlock(front.below(2))) {
            reachableLadders++;
        }
    }

    private static void markNear(boolean[][] sightNear, int px, int pz) {
        for (int dx = -SEEN_WITHIN; dx <= SEEN_WITHIN; dx++) {
            for (int dz = -SEEN_WITHIN; dz <= SEEN_WITHIN; dz++) {
                int x = px + dx, z = pz + dz;
                if (dx * dx + dz * dz <= SEEN_WITHIN * SEEN_WITHIN && x >= 0 && z >= 0 && x < sightNear.length && z < sightNear.length) {
                    sightNear[x][z] = true;
                }
            }
        }
    }

    /** Walks from every sixteenth block in all eight directions until something is in sight, or to the edge of the square. */
    private void walk(boolean[][] sightNear, BiFunction<Integer, Integer, String> biomeAt) {
        for (int startX = 0; startX < sightNear.length; startX += 16) {
            for (int startZ = 0; startZ < sightNear.length; startZ += 16) {
                for (int direction = 0; direction < 8; direction++) {
                    int stepX = (int) Math.round(Math.cos(direction * Math.PI / 4)), stepZ = (int) Math.round(Math.sin(direction * Math.PI / 4));
                    int steps = 0;
                    for (int x = startX, z = startZ; x >= 0 && z >= 0 && x < sightNear.length && z < sightNear.length && !sightNear[x][z]; x += stepX, z += stepZ) {
                        steps++;
                    }
                    int length = (int) (steps * Math.hypot(stepX, stepZ));
                    if (length > longestDullWalk) {
                        longestDullWalk = length;
                        dullWalkStartsIn = biomeAt.apply(startX, startZ);
                    }
                }
            }
        }
    }

    int count(String block) {
        return blocks.getOrDefault(block, 0);
    }

    /** The height that this share of the biome's ground lies below. */
    int height(String biome, double share) {
        List<Integer> sorted = heights.get(biome);
        return sorted.get((int) (sorted.size() * share));
    }
}
