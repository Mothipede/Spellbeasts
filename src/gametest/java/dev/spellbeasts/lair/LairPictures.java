package dev.spellbeasts.lair;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.test.Sheet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.phys.Vec3;

/**
 * Pictures of the lairs of one group in a normal world that has made them by itself, all on one sheet:
 * {@code gradlew runClientGameTest -Pbeast=lair_desert}. Only runs when asked for.
 */
public final class LairPictures implements FabricClientGameTest {
    /** Biomes to look for a lair in, where one group builds in several ways. Otherwise the two nearest are taken. */
    private static final Map<BeastGroup, List<String>> BIOMES = Map.of(
            BeastGroup.DESERT, List.of("desert", "badlands"),
            BeastGroup.PLAINS, List.of("plains", "savanna"),
            BeastGroup.FOREST, List.of("forest", "dark_forest", "cherry_grove"),
            BeastGroup.MOUNTAIN, List.of("windswept_hills", "stony_peaks", "meadow"),
            BeastGroup.WATER, List.of("deep_ocean", "river", "warm_ocean"),
            BeastGroup.SWAMP, List.of("swamp", "mangrove_swamp", "mushroom_fields"),
            BeastGroup.SNOW, List.of("snowy_plains", "old_growth_pine_taiga", "frozen_ocean"));
    /** More to look at than what every lair shows: from and to in the coordinates of the first piece. */
    private static final Map<BeastGroup, int[][]> VIEWS = new java.util.EnumMap<>(Map.of(
            BeastGroup.DESERT, new int[][] {{7, 5, -8, 14, 1, 5}, {14, 3, 16, 14, -3, 24}, {14, -7, 27, 14, -12, 35}, {13, -11, 33, 21, -12, 34}, {20, -11, 37, 12, -10, 54},
                    {14, -9, 41, 14, -11, 59}, {22, -8, 57, 5, -11, 43}},
            BeastGroup.PLAINS, new int[][] {{16, 2, 21, 16, 1, 30}, {15, 0, 28, 8, -5, 36}, {8, -5, 41, 16, -4, 56}, {16, -4, 45, 17, -2, 62}, {22, -3, 64, 8, -5, 46},
                    {8, -5, 54, 5, -6, 54}, {-8, 8, 44, 17, 10, 58}},
            BeastGroup.FOREST, new int[][] {{22, 3, 6, 20, 5, 24}, {20, 2, 26, 21, 0, 33}, {20, 15, 30, 20, 0, 31}, {23, 2, 29, 32, -2, 33}, {35, -6, 43, 32, -11, 50}, {25, -11, 50, 15, -8, 36},
                    {12, -8, 46, 20, -9, 30}, {18, -8, 39, 11, -12, 34}, {2, 14, 10, 20, 6, 30}},
            BeastGroup.JUNGLE, new int[][] {{20, 3, 13, 14, -5, 32}, {12, -6, 31, 28, -9, 28}, {20, -7, 24, 20, -5, 40}, {21, -10, 41, 23, -10, 46}, {27, -9, 47, 20, -9, 58},
                    {20, -8, 50, 19, -9, 69}, {12, -8, 67, 26, -7, 56}, {20, 14, 36, 20, 6, 59}, {4, 22, 40, 24, 8, 60}},
            BeastGroup.MOUNTAIN, new int[][] {{19, 8, 4, 19, 10, 21}, {19, 6, 18, 19, 6, 28}, {11, 6, 27, 11, 5, 37}, {12, 6, 39, 24, 8, 49}, {28, 10, 49, 12, 8, 39},
                    {20, 7, 37, 17, 7, 54}, {48, 22, 47, 22, 8, 45}, {14, 8, 0, 6, 13, 8}}));

    static {
        VIEWS.putAll(Map.of(
            BeastGroup.CAVES, new int[][] {{19, 4, 2, 19, 3, 23}, {27, 4, 9, 17, 4, 22}, {12, 3, 10, 24, 3, 22}, {19, 2, 21, 20, 1, 34}, {26, 2, 32, 24, -3, 60},
                    {26, 2, 37, 15, -4, 60}, {19, -4, 47, 19, -3, 66}, {8, 1, 60, 28, -3, 40}, {30, 1, 58, 8, -4, 44}, {17, -4, 60, 19, -4, 68}},
            BeastGroup.DEEP_CAVES, new int[][] {{21, 4, 1, 21, 4, 23}, {33, 4, 8, 17, 4, 23}, {10, 4, 10, 30, 4, 22}, {21, 3, 22, 21, 2, 30}, {21, 2, 38, 21, -5, 62},
                    {21, 2, 42, 21, -9, 50}, {21, -7, 45, 21, -5, 67}, {13, -6, 60, 28, -3, 42}, {30, -5, 44, 12, -2, 58}, {21, -6, 60, 21, -7, 69}, {35, 2, 46, 14, -3, 58}},
            BeastGroup.NETHER, new int[][] {{23, 5, 1, 23, 7, 25}, {37, 6, 6, 20, 7, 25}, {9, 4, 9, 30, 7, 25}, {23, 2, 20, 23, 2, 34}, {23, 2, 32, 12, -3, 32},
                    {14, -2, 36, 26, -1, 62}, {23, 1, 38, 23, -1, 66}, {35, 3, 63, 12, -3, 40}, {23, -1, 56, 23, 0, 66}, {12, -2, 58, 36, 0, 44}}));
        VIEWS.putAll(Map.of(
            BeastGroup.WATER, new int[][] {{26, 4, 0, 28, 9, 14}, {8, 5, -4, 14, 5, 20}, {28, 2, 18, 30, 2, 32}, {36, 3, 36, 26, 2, 50}, {38, 4, 50, 22, 4, 46},
                    {24, 4, 44, 28, 2, 60}, {28, 40, 30, 26, 0, 48}},
            BeastGroup.SWAMP, new int[][] {{30, 4, 4, 18, 9, 22}, {42, 5, 16, 36, 0, 34}, {22, 2, 19, 31, -2, 21}, {31, -2, 22, 22, -3, 40}, {22, 6, 26, 22, 0, 52},
                    {22, -1, 50, 20, 4, 26}, {22, -2, 46, 22, -3, 56}},
            BeastGroup.SNOW, new int[][] {{36, 4, 2, 22, 5, 24}, {23, 3, 14, 28, -7, 30}, {28, -5, 29, 27, -12, 38}, {24, -9, 43, 22, -12, 56}, {23, -4, 48, 23, -12, 66},
                    {13, -8, 60, 30, -11, 50}, {32, 24, 34, 23, -2, 56}}));
    }

    /** Chunks. Further out the server leaves away the corners, and the test library would wait for them in vain. */
    private static final int VIEW = 6;
    /** So many squares of the structure set are searched to each side at most. */
    private static final int REACH = 12;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;
    private boolean isOutside;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        this.context = context;
        for (BeastGroup group : BeastGroup.values()) {
            if (List.of(only.split(",")).contains("lair_" + group.getSerializedName())) {
                shoot(group);
            }
        }
    }

    private void shoot(BeastGroup group) {
        sheet = new Sheet(context, "lair_" + group.getSerializedName(), 960, 600);
        try (TestSingleplayerContext normal = context.worldBuilder().setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("lairs")).create()) {
            world = normal;
            for (String command : List.of("gamerule send_command_feedback false", "gamerule advance_time false", "gamerule show_advancement_messages false", "gamemode spectator @a", "time set 4000", "weather clear 100000")) {
                world.getServer().runCommand(command);
            }
            context.runOnClient(client -> {
                client.gui.hud.toggle();
                client.options.renderDistance().set(VIEW);
                // It keeps the size of the window and would darken a part of every picture.
                client.options.vignette().set(false);
                client.options.broadcastOptions();
            });
            List<String> biomes = BIOMES.getOrDefault(group, List.of("", ""));
            BlockPos last = BlockPos.ZERO;
            boolean isFound = false;
            for (String biome : biomes) {
                BlockPos from = last;
                StructureStart start = world.getServer().computeOnServer(server -> find(server, group, biome, from));
                if (start == null) {
                    // Some biomes are small, and it has to lie in this very one.
                    Spellbeasts.LOGGER.warn("LAIRS found none of {} near {} in {}", group, from, biome);
                    continue;
                }
                isFound = true;
                show(group, biome, start);
                last = start.getBoundingBox().getCenter().offset(2000, 0, 0);
            }
            if (!isFound) {
                throw new AssertionError("No lair of " + group);
            }
        }
        sheet.save();
    }

    private static StructureStart find(MinecraftServer server, BeastGroup group, String biome, BlockPos from) {
        ServerLevel level = level(server, group);
        BlockPos near = from;
        Spellbeasts.LOGGER.info("LAIRS looking for {} {}", group.getSerializedName(), biome);
        if (!biome.isEmpty()) {
            var found = level.findClosestBiome3d(candidate -> candidate.is(Identifier.withDefaultNamespace(biome)), from, 6400, 32, 64);
            near = found == null ? from : found.getFirst();
        }
        Structure structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(Spellbeasts.id("lair_" + group.getSerializedName()));
        RandomSpreadStructurePlacement spread = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).stream()
                .filter(set -> set.structures().stream().anyMatch(entry -> entry.structure().value() == structure))
                .map(set -> (RandomSpreadStructurePlacement) set.placement()).findFirst().orElseThrow();
        long before = System.nanoTime();
        StructureStart nearest = null;
        int count = 0;
        int asked = 0;
        int middleX = Math.floorDiv(near.getX() >> 4, spread.spacing());
        int middleZ = Math.floorDiv(near.getZ() >> 4, spread.spacing());
        // Not the game's own search, because this one also tells how often there is one in the right biome.
        for (int ring = 0; ring <= REACH && (nearest == null || ring <= 3); ring++) {
            for (int x = -ring; x <= ring; x++) {
                for (int z = -ring; z <= ring; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != ring) {
                        continue;
                    }
                    ChunkPos chunk = spread.getPotentialStructureChunk(level.getChunkSource().getGeneratorState().getLevelSeed(),
                            (middleX + x) * spread.spacing(), (middleZ + z) * spread.spacing());
                    if (!structure.biomes().contains(level.getUncachedBiome(chunk.getMiddleBlockX(), 70, chunk.getMiddleBlockZ()))) {
                        continue;
                    }
                    asked++;
                    StructureStart start = level.getChunk(chunk.x(), chunk.z(), ChunkStatus.STRUCTURE_STARTS).getStartForStructure(structure);
                    if (start != null) {
                        count++;
                        BlockPos in = Lairs.entrance(start);
                        boolean isWanted = biome.isEmpty()
                                || level.getUncachedBiome(in.getX(), in.getY(), in.getZ()).is(Identifier.withDefaultNamespace(biome));
                        nearest = nearest == null && isWanted ? start : nearest;
                    }
                }
            }
        }
        Spellbeasts.LOGGER.info("LAIRS {} {} from {}: {} in {} squares of the right biome, {} ms, nearest {}", group.getSerializedName(), biome, near,
                count, asked, (System.nanoTime() - before) / 1_000_000, nearest == null ? null : nearest.getBoundingBox());
        return nearest;
    }

    private static ServerLevel level(MinecraftServer server, BeastGroup group) {
        return server.getLevel(group == BeastGroup.NETHER ? Level.NETHER : Level.OVERWORLD);
    }

    private void show(BeastGroup group, String biome, StructureStart start) {
        LairPiece first = (LairPiece) start.getPieces().getFirst();
        BlockPos in = first.entrance();
        String name = biome + " " + first.getOrientation() + " ";
        isOutside = group != BeastGroup.CAVES && group != BeastGroup.DEEP_CAVES && group != BeastGroup.NETHER;
        // From the air, from both sides, and the way somebody comes.
        if (isOutside) {
            view(group, name + "from the air", first, in.offset(-26, 22, -26), in.offset(0, 0, 12));
            view(group, "from behind", first, in.offset(28, 16, 50), in.offset(0, 0, 16));
            view(group, "from 60 blocks away", first, in.offset(20, 6, -58), in.offset(0, 4, 10));
            view(group, "path", first, in.offset(-9, 2, -22), in.offset(0, 3, 0));
        }
        isOutside = false;
        view(group, name + "way in", first, in.offset(0, 2, -2), in.offset(0, 0, 6));
        for (int[] at : VIEWS.getOrDefault(group, new int[0][])) {
            view(group, "%d %d %d".formatted(at[0], at[1], at[2]), first, new BlockPos(at[0], at[1], at[2]), new BlockPos(at[3], at[4], at[5]));
        }
        LairPiece room = start.getPieces().stream().map(LairPiece.class::cast).filter(piece -> piece.home() != null).findFirst().orElseThrow();
        for (Direction side : new Direction[] {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            view(group, "beast's room " + side, room, room.home().above(3), room.home().above(2).relative(side, 8));
        }
    }

    private void view(BeastGroup group, String label, LairPiece piece, BlockPos from, BlockPos to) {
        BlockPos at = piece.inWorld(from);
        // Never from inside a hill, when it looks at the outside.
        int lowest = !isOutside ? at.getY() : world.getServer().computeOnServer(server ->
                level(server, group).getChunk(at).getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX() & 15, at.getZ() & 15) + 3);
        Vec3 eye = Vec3.atCenterOf(at.atY(Math.max(at.getY(), lowest)));
        Vec3 way = Vec3.atCenterOf(piece.inWorld(to)).subtract(eye);
        double yaw = Math.toDegrees(Math.atan2(-way.x, way.z));
        double pitch = Math.toDegrees(-Math.atan2(way.y, way.horizontalDistance()));
        world.getServer().runCommand(String.format(Locale.ROOT, "execute in %s run tp @p %.2f %.2f %.2f %.1f %.1f",
                group == BeastGroup.NETHER ? "minecraft:the_nether" : "minecraft:overworld", eye.x, eye.y - 1.62, eye.z, yaw, pitch));
        context.waitTicks(10);
        world.getConnection().waitForChunksRender(true, 20 * 60);
        context.waitTicks(10);
        sheet.shoot(label);
    }
}
