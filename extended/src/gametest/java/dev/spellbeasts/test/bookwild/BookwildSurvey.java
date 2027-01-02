package dev.spellbeasts.test.bookwild;

import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.RuinBlocks;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;

/** Makes a square of Bookwild chunks and measures it: biomes, blocks and heights. */
final class BookwildSurvey {
    /** The surface of the lakes: the highest block, one lower than where you stand. */
    private static final int INK_TOP = 39;
    /** Nothing reaches higher than this. */
    private static final int TOP = 90;

    final Map<String, Integer> biomes = new TreeMap<>();
    final Map<String, Integer> blocks = new TreeMap<>();
    /** The heights of the ground in each biome, from low to high. */
    final Map<String, List<Integer>> heights = new TreeMap<>();
    /** What the ground is made of in each biome, as "biome block". */
    final Map<String, Integer> grounds = new TreeMap<>();
    /** How many Frost Ferns and brambles grow in each biome, as "biome plant". */
    final Map<String, Integer> plants = new TreeMap<>();
    /** Where the two mushrooms that hurt grow, as "biome mushroom open", or "deep" for under the ground. */
    final Map<String, Integer> mushrooms = new TreeMap<>();
    /** Columns of the lakes biome that are oil. */
    int lakeColumns;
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
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int px = 0; px < size; px++) {
            for (int pz = 0; pz < size; pz++) {
                int x = chunkX * 16 + px, z = chunkZ * 16 + pz;
                LevelChunk chunk = wild.getChunk(x >> 4, z >> 4);
                String biome = exact.getNoiseBiome(QuartPos.fromBlock(x), 12, QuartPos.fromBlock(z)).unwrapKey().orElseThrow().identifier().getPath();
                survey.biomes.merge(biome, 1, Integer::sum);
                int ground = 0;
                String groundBlock = "none";
                for (int y = 0; y < TOP; y++) {
                    BlockState state = chunk.getBlockState(pos.set(x, y, z));
                    if (state.isAir()) {
                        continue;
                    }
                    survey.blocks.merge(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath(), 1, Integer::sum);
                    if (state.is(BookwildBlocks.FROST_FERN) || state.is(BookwildBlocks.BRAMBLE)) {
                        survey.plants.merge(biome + " " + BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath(), 1, Integer::sum);
                    }
                    if (state.is(BookwildBlocks.FIRECAP) || state.is(BookwildBlocks.POISON_CAP)) {
                        boolean isOpen = y >= chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                        survey.mushrooms.merge(biome + " " + BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath() + (isOpen ? " open" : " deep"), 1, Integer::sum);
                    }
                    if (isGround(state)) {
                        ground = y;
                        groundBlock = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
                    }
                }
                survey.grounds.merge(biome + " " + groundBlock, 1, Integer::sum);
                survey.heights.computeIfAbsent(biome, b -> new ArrayList<>()).add(ground);
                if (biome.equals("ink_fen") && chunk.getFluidState(pos.set(x, INK_TOP, z)).is(BookwildBlocks.INK_TAG)) {
                    survey.lakeColumns++;
                }
            }
        }
        survey.heights.values().forEach(Collections::sort);
        return survey;
    }

    /** Whether you walk on this, and don't climb it. */
    private static boolean isGround(BlockState state) {
        return state.is(BookwildBlocks.PAPER_TURF) || state.is(BookwildBlocks.CRIMSON_MOSS) || state.is(BookwildBlocks.PAPER_SOIL) || state.is(BookwildBlocks.PRESSED_PAPER)
            || state.is(Blocks.MUD) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.GRAVEL) || state.is(Blocks.POWDER_SNOW) || state.is(BookwildBlocks.WHITE_ICE)
            || state.is(RuinBlocks.PALE_STONE);
    }

    int count(String block) {
        return blocks.getOrDefault(block, 0);
    }

    /** How much of this biome's ground is made of this block. */
    double groundShare(String biome, String block) {
        return grounds.getOrDefault(biome + " " + block, 0) / (double) biomes.getOrDefault(biome, 1);
    }

    /** The height that this share of the biome's ground lies below. */
    int height(String biome, double share) {
        List<Integer> sorted = heights.get(biome);
        return sorted.get((int) (sorted.size() * share));
    }
}
