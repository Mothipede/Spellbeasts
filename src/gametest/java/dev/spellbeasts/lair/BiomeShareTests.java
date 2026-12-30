package dev.spellbeasts.lair;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/** Measures how common each biome group and its lairs are. Does nothing unless SHARE_OUT names a file for the results: {@code SHARE_OUT=/tmp/shares.tsv sh ./gradlew runGameTest -Ptests=biome_share}. */
public final class BiomeShareTests {
    static final Map<String, Long> OUT = new ConcurrentHashMap<>();
    static void add(String k, long n) { OUT.merge(k, n, Long::sum); }
    static int env(String k, int d) { String v = System.getenv(k); return v == null ? d : Integer.parseInt(v); }

    @GameTest(maxTicks = 100000)
    public void measure(GameTestHelper helper) throws Exception {
        if (System.getenv("SHARE_OUT") == null) {
            helper.succeed();
            return;
        }
        var server = helper.getLevel();
        var reg = server.registryAccess();
        int seedsA = env("SEEDS_A", 200), secondsB = env("SECONDS_B", 60);
        long base = env("SEED_BASE", 1000);
        List<String> rows = Collections.synchronizedList(new ArrayList<>());
        for (BeastGroup g : BeastGroup.values()) rows.add("beasts\t" + g.getSerializedName() + "\t" + g.beasts().stream().map(b -> b.id().toString()).toList());
        ExecutorService pool = Executors.newFixedThreadPool(4);
        List<Future<?>> jobs = new ArrayList<>();
        long t0 = System.nanoTime();
        for (int s = 0; s < seedsA; s++) {
            long seed = new Random(base + s).nextLong();
            for (boolean nether : new boolean[] {false, true}) jobs.add(pool.submit(() -> {
                World w = new World(reg, seed, nether);
                int n = 128, step = 32; // quarts: 128 blocks
                String[][] at = new String[n][n];
                for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
                    Holder<Biome> b = w.at((i - n / 2) * step, nether ? 16 : 80, (j - n / 2) * step);
                    at[i][j] = name(b);
                    add("share\t" + (nether ? "nether" : "surface") + "\t" + at[i][j], 1);
                }
                if (nether) return null;
                // distance from land in the middle to each group's nearest biome
                Map<String, String> groupOf = new HashMap<>();
                for (BeastGroup g : BeastGroup.values()) if (g.ordinal() < 8)
                    for (Holder<Biome> b : reg.lookupOrThrow(Registries.BIOME).getOrThrow(g.biomes())) groupOf.put(name(b), g.getSerializedName());
                for (int i = 44; i < 84; i += 13) for (int j = 44; j < 84; j += 13) {
                    if (at[i][j].contains("ocean")) continue;
                    Map<String, Double> best = new HashMap<>();
                    for (int x = 0; x < n; x++) for (int z = 0; z < n; z++)
                        best.merge(groupOf.getOrDefault(at[x][z], "none"), 128 * Math.hypot(x - i, z - j), Math::min);
                    for (BeastGroup g : BeastGroup.values()) if (g.ordinal() < 8)
                        rows.add("dist\t" + g.getSerializedName() + "\t" + best.getOrDefault(g.getSerializedName(), 99999.0).intValue());
                }
                return null;
            }));
        }
        for (var j : jobs) j.get();
        Spellbeasts.LOGGER.info("SHARE part A {} s", (System.nanoTime() - t0) / 1_000_000_000);
        long end = System.nanoTime() + secondsB * 1_000_000_000L;
        AtomicInteger next = new AtomicInteger();
        List<Future<?>> more = new ArrayList<>();
        for (int t = 0; t < 4; t++) more.add(pool.submit(() -> {
            while (System.nanoTime() < end) {
                int k = next.getAndIncrement();
                lairs(server, reg, new Random(base + 1_000_000 + k).nextLong(), k, rows);
            }
            return null;
        }));
        for (var j : more) j.get();
        pool.shutdown();
        OUT.forEach((k, v) -> rows.add(k + "\t" + v));
        Files.write(Path.of(System.getenv("SHARE_OUT")), rows);
        helper.succeed();
    }

    static String name(Holder<Biome> b) { return b.unwrapKey().orElseThrow().identifier().getPath(); }

    static final int SIZE = 192; // chunks: 3072 blocks

    static void lairs(net.minecraft.server.level.ServerLevel server, net.minecraft.core.RegistryAccess reg, long seed, int k, List<String> rows) {
        for (boolean nether : new boolean[] {false, true}) {
            World w = new World(reg, seed, nether);
            var state = ChunkGeneratorStructureState.createForNormal(w.state, seed, new ChunkPos(0, 0), w.biomes, reg.lookupOrThrow(Registries.STRUCTURE_SET));
            // area sampled for the ratio
            Map<String, Integer> area = new HashMap<>();
            for (int x = 0; x < SIZE; x += 4) for (int z = 0; z < SIZE; z += 4)
                area.merge(name(w.at(x * 4 + 2, nether ? 16 : 80, z * 4 + 2)), 1, Integer::sum);
            area.forEach((b, n) -> rows.add("area\t" + k + "\t" + (nether ? "nether" : "surface") + "\t" + b + "\t" + n));
            for (BeastGroup g : BeastGroup.values()) {
                if ((g == BeastGroup.NETHER) != nether) continue;
                String id = g.getSerializedName();
                Structure structure = reg.lookupOrThrow(Registries.STRUCTURE).getValue(Spellbeasts.id("lair_" + id));
                var spread = (RandomSpreadStructurePlacement) reg.lookupOrThrow(Registries.STRUCTURE_SET).getValue(Spellbeasts.id("lair_" + id)).placement();
                boolean cave = g == BeastGroup.CAVES || g == BeastGroup.DEEP_CAVES;
                int size = cave || nether ? 64 : SIZE;
                int tried = 0, home = 0, found = 0;
                for (int x = 0; x < size; x += spread.spacing()) for (int z = 0; z < size; z += spread.spacing()) {
                    ChunkPos c = spread.getPotentialStructureChunk(seed, x, z);
                    tried++;
                    if (!cave && !nether) {
                        boolean near = false;
                        for (int dx = 0; dx < 4 && !near; dx++) for (int dz = 0; dz < 4 && !near; dz++)
                            near = structure.biomes().contains(w.at(c.x() * 4 + dx, 80, c.z() * 4 + dz));
                        if (!near) continue;
                    }
                    home++;
                    if (!spread.isStructureChunk(state, c.x(), c.z())) { add("why\t" + id + "\ttooCloseToOther", 1); continue; }
                    if (g == BeastGroup.DESERT || g == BeastGroup.PLAINS) {
                        int[] h = new int[9]; boolean wet = false;
                        for (int i = 0; i < 9; i++) { h[i] = w.generator.getFirstFreeHeight(c.getMinBlockX() + 8 + 11 * (i % 3 - 1), c.getMinBlockZ() + 8 + 20 * (i / 3 - 1), Heightmap.Types.WORLD_SURFACE_WG, w.heights, w.state); wet |= h[i] <= 63; }
                        Arrays.sort(h); int d = h[8] - h[0];
                        add("why\t" + id + "\t" + (wet ? "wet" : d <= 5 ? "flat0-5" : d <= 7 ? "flat6-7" : d <= 12 ? "slope8-12" : "slope13+"), 1);
                    }
                    if (structure.findValidGenerationPoint(new Structure.GenerationContext(reg, w.generator, w.biomes, w.sampler, w.state,
                            server.getStructureTemplateManager(), seed, c, w.heights, structure.biomes()::contains)).isPresent()) { found++; } else if (g.ordinal() < 8) add("why\t" + id + "\tnoPlace", 1);
                }
                rows.add("lair\t" + k + "\t" + id + "\t" + spread.spacing() + "\t" + tried + "\t" + home + "\t" + found);
            }
        }
    }

    static final class World {
        final MultiNoiseBiomeSource biomes; final NoiseBasedChunkGenerator generator; final RandomState state;
        final LevelHeightAccessor heights; final Climate.Sampler sampler; final NoiseBiomeResolver resolver;
        World(net.minecraft.core.RegistryAccess reg, long seed, boolean nether) {
            biomes = MultiNoiseBiomeSource.createFromPreset(reg.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                    .getOrThrow(nether ? MultiNoiseBiomeSourceParameterLists.NETHER : MultiNoiseBiomeSourceParameterLists.OVERWORLD));
            generator = new NoiseBasedChunkGenerator(biomes, reg.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(nether ? NoiseGeneratorSettings.NETHER : NoiseGeneratorSettings.OVERWORLD));
            heights = nether ? LevelHeightAccessor.create(0, 256) : LevelHeightAccessor.create(-64, 384);
            state = RandomState.createForGenerator(reg.lookupOrThrow(Registries.NOISE), seed, generator, heights);
            sampler = state.createClimateSampler(SamplerContext.builder().build());
            resolver = biomes.createUncachedResolver(state);
        }
        Holder<Biome> at(int x, int y, int z) { return resolver.getNoiseBiome(x, y, z); }
    }
}
