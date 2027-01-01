package dev.spellbeasts.map;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.lair.Lairs;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.jspecify.annotations.Nullable;

/**
 * Films the trail of a map where the land is difficult, in a normal world and through the eyes of whoever holds the map:
 * {@code -Pbeast=trail_cliff_up,trail_cliff_down,trail_cave,trail_above_cave_lair,trail_hold}. It takes single pictures, ten for each second, in
 * {@code base/build/run/clientGameTest/screenshots}.
 */
public final class TrailFilms implements FabricClientGameTest {
    private static final String FILM = "trail_";
    /** Blocks in a tick, as one walks. */
    private static final double PACE = 0.216;
    /** How long one stands still at the end, in ticks. */
    private static final int STANDS = 60;
    /** So far away that the map never notices that there is no lair. */
    private static final int FAR_AWAY = 2000;
    /** Where the search for a lair under flat land begins. The land above the one it finds has no holes, so that one sees all of the ring. */
    private static final BlockPos FLAT_LAND = new BlockPos(3000, 0, 3000);
    private static final int TALL_CLIFF = 14;
    /** Cliffs are looked for in steps of so many blocks. */
    private static final int GRID = 4;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    /** The one to the hold, once it is found. */
    private @Nullable ItemStack map;

    /** Where a walk begins, which way it goes and for how many blocks. */
    private record Walk(BlockPos from, Direction ahead, int length) {
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        List<String> only = List.of(System.getProperty("spellbeasts.beast", "").split(",")).stream().filter(name -> name.startsWith(FILM)).toList();
        if (only.isEmpty()) {
            return;
        }
        this.context = context;
        try (TestSingleplayerContext normal = context.worldBuilder().setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("trails")).create()) {
            world = normal;
            for (String command : List.of("gamerule send_command_feedback false", "gamerule advance_time false", "gamerule advance_weather false",
                    "gamerule spawn_mobs false", "gamemode creative @a", "time set 5000", "effect give @a night_vision infinite 0 true")) {
                world.getServer().runCommand(command);
            }
            context.runOnClient(client -> {
                client.options.chatVisibility().set(ChatVisiblity.HIDDEN);
                client.options.renderDistance().set(6);
                client.options.broadcastOptions();
            });
            for (String film : only) {
                switch (film) {
                    case "trail_cliff_up", "trail_cliff_down" -> cliff(film, film.endsWith("up"));
                    case "trail_cave" -> cave(film);
                    case "trail_above_cave_lair" -> aboveCaveLair(film);
                    case "trail_hold" -> hold(film);
                    default -> throw new IllegalArgumentException(film);
                }
            }
        }
    }

    /** Towards a cliff from below, or to its edge from above. */
    private void cliff(String film, boolean isUp) {
        Walk walk = world.getServer().computeOnServer(server -> findCliff(server.overworld(), isUp));
        follow(film, walk, isUp ? -25 : 65, walk.from.relative(walk.ahead, FAR_AWAY), true);
    }

    /** In the cave in front of a lair, with a map that leads to another one far away on the surface. */
    private void cave(String film) {
        BlockPos cave = caveLair(BlockPos.ZERO, 20);
        world.getServer().runOnServer(server -> player(server).teleportTo(cave.getX() + 0.5, cave.getY(), cave.getZ() + 0.5));
        context.waitTicks(40);
        world.getConnection().waitForChunksRender();
        // The way that one can walk the farthest, until there is a wall.
        Walk walk = world.getServer().computeOnServer(server -> {
            Walk longest = new Walk(cave, Direction.NORTH, 0);
            for (Direction ahead : Direction.Plane.HORIZONTAL) {
                int length = path(server.overworld(), new Walk(cave, ahead, 60), false).size() - 1;
                Spellbeasts.LOGGER.info("TRAIL cave {} {} is open for {}", cave, ahead, length);
                longest = length > longest.length && length < 60 ? new Walk(cave, ahead, length) : longest;
            }
            return longest;
        });
        follow(film, walk, 10, walk.from.relative(walk.ahead, FAR_AWAY).atY(70), false);
    }

    /** Over the land right above a lair in a cave, with the real map that leads there. */
    private void aboveCaveLair(String film) {
        BlockPos lair = caveLair(FLAT_LAND, 1);
        follow(film, new Walk(lair.west(26), Direction.EAST, 21), 25, null, true);
    }

    /** With the map to the Keymaster's hold, as it lies in the chests of the camps, in the last blocks before the hold. */
    private void hold(String film) {
        world.getServer().runOnServer(server -> {
            ServerPlayer player = player(server);
            LootTable chest = server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id("chests/binder_camp")));
            for (int i = 0; i < 40 && map == null; i++) {
                map = chest.getRandomItems(new LootParams.Builder(player.level()).withParameter(LootContextParams.ORIGIN, player.position())
                        .create(LootContextParamSets.CHEST)).stream().filter(stack -> stack.has(MapsModule.LEADS_TO_PLACE)).findFirst().orElse(null);
            }
        });
        var cross = Objects.requireNonNull(map, "No chest had a map").get(DataComponents.MAP_DECORATIONS).decorations().values().iterator().next();
        follow(film, new Walk(BlockPos.containing(cross.x() - 60, 64, cross.z()), Direction.EAST, 19), 30, BlockPos.ZERO, true);
    }

    /** The closest one with land right above it that isn't steeper than this, in blocks. */
    private BlockPos caveLair(BlockPos near, int steepness) {
        LairSearch search = world.getServer().computeOnServer(server -> new LairSearch(server.overworld(), near, LairSearch.FARTHEST,
                server.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(BeastGroup.CAVES.lairs()), start -> isUnderLand(server.overworld(), Lairs.entrance(start), steepness)));
        while (!search.isDone()) {
            world.getServer().runOnServer(server -> search.step(20_000_000));
            context.waitTick();
        }
        StructureStart found = Objects.requireNonNull(search.nearest());
        Spellbeasts.LOGGER.info("TRAIL lair in a cave at {}", Lairs.entrance(found));
        return Lairs.entrance(found);
    }

    /** And not under water. */
    private static boolean isUnderLand(ServerLevel level, BlockPos pos, int steepness) {
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (BlockPos at : List.of(pos, pos.west(4), pos.east(4), pos.north(4), pos.south(4), pos.west(10))) {
            int height = level.getChunkSource().getGenerator().getFirstFreeHeight(at.getX(), at.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, level,
                    level.getChunkSource().randomState());
            lowest = Math.min(lowest, height);
            highest = Math.max(highest, height);
        }
        // Flat land is asked for to see something, so there shouldn't be a wood on it either.
        var biome = level.getChunkSource().getGenerator().getBiomeSource().createUncachedResolver(level.getChunkSource().randomState())
                .getNoiseBiome(pos.getX() >> 2, highest >> 2, pos.getZ() >> 2);
        boolean isOpen = biome.is(Biomes.PLAINS) || biome.is(Biomes.SUNFLOWER_PLAINS) || biome.is(Biomes.SAVANNA) || biome.is(Biomes.MEADOW);
        return lowest > level.getSeaLevel() + 3 && highest - lowest <= steepness && (isOpen || steepness > 1);
    }

    /**
     * Walks along, stands still at the end, and films both.
     *
     * @param pitch where one looks at the end
     * @param end   where the map leads, or null for the real lair in the caves
     */
    private void follow(String film, Walk walk, float pitch, BlockPos end, boolean isOnSurface) {
        List<Double> heights = world.getServer().computeOnServer(server -> path(server.overworld(), walk, isOnSurface));
        Spellbeasts.LOGGER.info("TRAIL {} {} heights {}", film, walk, heights);
        int ticks = (int) ((heights.size() - 1) / PACE);
        place(walk, heights, 0, 15);
        world.getServer().runOnServer(server -> {
            if (map != null) {
                player(server).getInventory().clearContent();
                player(server).setItemInHand(InteractionHand.OFF_HAND, map);
                return;
            }
            ItemStack map = LairMapItem.of(end == null ? BeastGroup.CAVES : BeastGroup.DESERT);
            if (end != null) {
                map.set(MapsModule.TARGET, new LairTarget(server.overworld().dimension(), MapTests.LAIR, ChunkPos.containing(end), end));
            }
            player(server).getInventory().clearContent();
            player(server).setItemInHand(InteractionHand.OFF_HAND, map);
        });
        context.waitTicks(40);
        world.getConnection().waitForChunksRender();
        for (int i = 0; map == null && i < 600 && world.getServer().computeOnServer(server -> !player(server).getOffhandItem().has(MapsModule.TARGET)); i++) {
            context.waitTicks(10);
        }
        for (int tick = -40; tick < ticks + STANDS; tick++) {
            float turned = Math.clamp((tick - ticks) / 20F, 0, 1);
            place(walk, heights, Math.clamp(tick, 0, ticks) * PACE, Mth.lerp(turned, 15, pitch));
            context.waitTick();
            if (tick >= 0 && tick % 2 == 0) {
                context.takeScreenshot(TestScreenshotOptions.of(String.format(Locale.ROOT, "%s_%03d", film, tick / 2)).withSize(854, 480).disableCounterPrefix());
            }
        }
    }

    private void place(Walk walk, List<Double> heights, double along, float pitch) {
        int step = Math.min((int) along, heights.size() - 1);
        double y = Mth.lerp(along - step, heights.get(step), heights.get(Math.min(step + 1, heights.size() - 1)));
        world.getServer().runCommand(String.format(Locale.ROOT, "tp @p %.3f %.3f %.3f %.1f %.1f", walk.from.getX() + 0.5 + walk.ahead.getStepX() * along, y,
                walk.from.getZ() + 0.5 + walk.ahead.getStepZ() * along, walk.ahead.toYRot(), pitch));
    }

    /** The height of one's feet on every block of the way, until a wall or a drop that nobody could walk over. */
    private static List<Double> path(ServerLevel level, Walk walk, boolean isOnSurface) {
        List<Double> heights = new ArrayList<>();
        int y = walk.from.getY();
        for (int i = 0; i <= walk.length; i++) {
            BlockPos at = walk.from.relative(walk.ahead, i);
            level.getChunk(at);
            if (isOnSurface) {
                y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
            } else {
                int floor = Integer.MIN_VALUE;
                for (int up = 2; up >= -3; up--) {
                    BlockPos feet = at.atY(y + up);
                    if (isFree(level, feet) && isFree(level, feet.above()) && !isFree(level, feet.below())) {
                        floor = feet.getY();
                        break;
                    }
                }
                if (floor == Integer.MIN_VALUE) {
                    break;
                }
                y = floor;
            }
            heights.add((double) y);
        }
        return heights;
    }

    private static boolean isFree(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /** Somewhere in the mountains, where one can walk up to a wall of rock, or to the edge above one. */
    private static Walk findCliff(ServerLevel level, boolean isUp) {
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                Walk found = findCliff(level, isUp, new BlockPos(x * 2000, 64, z * 2000));
                if (found != null) {
                    return found;
                }
            }
        }
        throw new AssertionError("No cliff that is tall enough");
    }

    private static @Nullable Walk findCliff(ServerLevel level, boolean isUp, BlockPos near) {
        var found = level.findClosestBiome3d(biome -> biome.is(Biomes.STONY_PEAKS) || biome.is(Biomes.JAGGED_PEAKS)
                || biome.is(Biomes.WINDSWEPT_HILLS), near, 1500, 32, 64);
        if (found == null) {
            return null;
        }
        BlockPos mountains = found.getFirst();
        int size = 90;
        int[][] heights = new int[size][size];
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                heights[x][z] = level.getChunkSource().getGenerator().getFirstFreeHeight(mountains.getX() + (x - size / 2) * GRID, mountains.getZ() + (z - size / 2) * GRID,
                        Heightmap.Types.WORLD_SURFACE_WG, level, level.getChunkSource().randomState());
            }
        }
        // The heights are only what the land will be like before its caves and trees, so the real land has the last word.
        Map<Walk, Integer> guesses = new HashMap<>();
        for (int x = 5; x < size - 5; x++) {
            for (int z = 5; z < size - 5; z++) {
                for (Direction ahead : Direction.Plane.HORIZONTAL) {
                    int rise = heights[x + ahead.getStepX()][z + ahead.getStepZ()] - heights[x][z];
                    int fromX = x - 4 * ahead.getStepX();
                    int fromZ = z - 4 * ahead.getStepZ();
                    int lower = Math.min(heights[x][z], heights[x][z] + rise);
                    if ((isUp ? rise : -rise) >= TALL_CLIFF && Math.abs(heights[x][z] - heights[fromX][fromZ]) < 10 && lower > level.getSeaLevel()) {
                        BlockPos from = new BlockPos(mountains.getX() + (fromX - size / 2) * GRID, heights[fromX][fromZ], mountains.getZ() + (fromZ - size / 2) * GRID);
                        guesses.put(new Walk(from, ahead, 5 * GRID), isUp ? rise : -rise);
                    }
                }
            }
        }
        Spellbeasts.LOGGER.info("TRAIL {} cliffs near {}", guesses.size(), mountains);
        for (Walk guess : guesses.keySet().stream().sorted(Comparator.comparing(guesses::get).reversed()).limit(60).toList()) {
            List<Double> path = path(level, guess, true);
            for (int i = 1; i < path.size() - 1; i++) {
                // Two blocks, about as far as from one rune to the next.
                double rise = path.get(i + 1) - path.get(i - 1);
                if (i > 10 && (isUp ? rise : -rise) >= TALL_CLIFF && isSolid(level, guess, i, path)) {
                    Spellbeasts.LOGGER.info("TRAIL cliff of {} at {}", rise, guess);
                    return new Walk(guess.from, guess.ahead, i - (isUp ? 4 : 1));
                }
                if (Math.abs(path.get(i) - path.get(i - 1)) > 2) {
                    break;
                }
            }
        }
        return null;
    }

    /** Whether the wall of a cliff is rock from its foot to its top, so that there is no way under it. */
    private static boolean isSolid(ServerLevel level, Walk walk, int edge, List<Double> path) {
        boolean isUp = path.get(edge + 1) > path.get(edge - 1);
        BlockPos top = walk.from.relative(walk.ahead, isUp ? edge + 1 : edge - 1);
        for (int y = (int) Math.min(path.get(edge + 1), path.get(edge - 1)); y < Math.max(path.get(edge + 1), path.get(edge - 1)); y++) {
            if (isFree(level, top.atY(y))) {
                return false;
            }
        }
        return true;
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }
}
