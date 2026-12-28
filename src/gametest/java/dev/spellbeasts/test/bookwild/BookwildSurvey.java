package dev.spellbeasts.test.bookwild;

import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.BookwildModule;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import javax.imageio.ImageIO;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.material.MapColor;

/** Makes a square of Bookwild chunks and tells what is in it: which biomes and blocks, and a map to look at. */
final class BookwildSurvey {
    /** Cases stand on this height; see {@code BookcaseFeature}. */
    private static final int CASE_FLOOR = 47;
    /** Nothing reaches higher than this. */
    private static final int TOP = 90;

    final Map<String, Integer> biomes = new TreeMap<>();
    final Map<String, Integer> blocks = new TreeMap<>();
    /** Paper where only shelf wood belongs: inside the plots of the bookcases. */
    final Map<String, Integer> paperInCases = new TreeMap<>();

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

    /** Counts everything in the square and draws it from above, with two cuts from the side below. */
    static BookwildSurvey of(ServerLevel wild, int chunkX, int chunkZ, int side, Path mapFile) {
        BookwildSurvey survey = new BookwildSurvey();
        NoiseBiomeResolver exact = wild.getChunkSource().getGenerator().getBiomeSource().createUncachedResolver(wild.getChunkSource().randomState());
        int size = side * 16;
        BufferedImage map = new BufferedImage(size, size + TOP * 2, BufferedImage.TYPE_INT_RGB);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int px = 0; px < size; px++) {
            for (int pz = 0; pz < size; pz++) {
                int x = chunkX * 16 + px, z = chunkZ * 16 + pz;
                LevelChunk chunk = wild.getChunk(x >> 4, z >> 4);
                int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                map.setRGB(px, pz, shade(chunk.getBlockState(pos.set(x, top, z)).getMapColor(wild, pos), 0.55 + top / 110.0));
                survey.biomes.merge(wild.getBiome(pos).unwrapKey().orElseThrow().identifier().getPath(), 1, Integer::sum);
                boolean cliffPlot = exact.getNoiseBiome(QuartPos.fromBlock(x), 12, QuartPos.fromBlock(z)).is(BookwildModule.SHELF_CLIFFS);
                for (int y = 0; y < TOP; y++) {
                    BlockState state = chunk.getBlockState(pos.setY(y));
                    if (!state.isAir()) {
                        survey.blocks.merge(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath(), 1, Integer::sum);
                    }
                    if (cliffPlot && y >= CASE_FLOOR && (state.is(BookwildBlocks.PAPER_TURF) || state.is(BookwildBlocks.PRESSED_PAPER))) {
                        survey.paperInCases.merge(state.getBlock() + " at height " + y, 1, Integer::sum);
                    }
                    if (pz == size / 3 || pz == size * 2 / 3) {
                        int bottom = size + (pz == size / 3 ? TOP : 2 * TOP) - 1;
                        map.setRGB(px, bottom - y, state.isAir() ? 0x9FB7C9 : shade(state.getMapColor(wild, pos), 1.0));
                    }
                }
            }
        }
        try {
            Files.createDirectories(mapFile.toAbsolutePath().getParent());
            ImageIO.write(map, "png", mapFile.toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return survey;
    }

    int count(String block) {
        return blocks.getOrDefault(block, 0);
    }

    /** The block's colour on a vanilla map, lighter the higher it lies. */
    private static int shade(MapColor colour, double brightness) {
        double b = Math.min(1.25, brightness);
        int red = (int) Math.min(255, (colour.col >> 16 & 255) * b);
        int green = (int) Math.min(255, (colour.col >> 8 & 255) * b);
        int blue = (int) Math.min(255, (colour.col & 255) * b);
        return red << 16 | green << 8 | blue;
    }
}