package dev.spellbeasts.lair;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.test.Sheet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.phys.Vec3;

/**
 * How the lairs, the camps and the hold sit in the land of a few worlds, from the air, and what floats there or was cut off in a
 * straight line. {@code -Pbeast=joins_lair_desert,joins_binder_camp}, with the names of {@code worldgen/structure}.
 */
public final class JoinPictures implements FabricClientGameTest {
    private static final List<String> SEEDS = List.of("moth", "8264413907", "a fresh world");
    /** So many of each kind in every world. */
    private static final int EACH = 2;
    private static final int REACH = 14;
    /** Blocks around a building that are looked at too. */
    private static final int AROUND = 4;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        List<String> names = List.of(System.getProperty("spellbeasts.beast", "").split(",")).stream()
                .filter(name -> name.startsWith("joins_")).map(name -> name.substring(6)).toList();
        if (names.isEmpty()) {
            return;
        }
        Map<String, Sheet> sheets = new TreeMap<>();
        for (String seed : SEEDS) {
            try (TestSingleplayerContext normal = context.worldBuilder().setUseConsistentSettings(false)
                    .adjustSettings(settings -> settings.setSeed(seed)).create()) {
                world = normal;
                for (String command : List.of("gamerule send_command_feedback false", "gamerule advance_time false", "gamemode spectator @a", "time set 5000", "weather clear 100000")) {
                    world.getServer().runCommand(command);
                }
                context.runOnClient(client -> {
                    if (!client.gui.hud.isHidden()) {
                        client.gui.hud.toggle();
                    }
                    client.options.renderDistance().set(6);
                    client.options.vignette().set(false);
                    client.options.broadcastOptions();
                });
                for (String name : names) {
                    for (BoundingBox box : world.getServer().computeOnServer(server -> find(server, name))) {
                        if (!isBelow(name)) {
                            shoot(sheets.computeIfAbsent(name, key -> new Sheet(context, "joins_" + key, 640, 400)), seed, box);
                        }
                        world.getServer().runOnServer(server -> inspect(level(server, name), seed + " " + name, box));
                    }
                }
            }
        }
        sheets.values().forEach(Sheet::save);
    }

    private static boolean isBelow(String name) {
        return name.endsWith("caves") || name.endsWith("nether");
    }

    private static ServerLevel level(MinecraftServer server, String name) {
        return server.getLevel(name.endsWith("nether") ? Level.NETHER : Level.OVERWORLD);
    }

    private static List<BoundingBox> find(MinecraftServer server, String name) {
        ServerLevel level = level(server, name);
        Structure structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(Spellbeasts.id(name));
        RandomSpreadStructurePlacement spread = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).stream()
                .filter(set -> set.structures().stream().anyMatch(entry -> entry.structure().value() == structure))
                .map(set -> (RandomSpreadStructurePlacement) set.placement()).findFirst().orElseThrow();
        List<BoundingBox> found = new ArrayList<>();
        for (int ring = 0; ring <= REACH; ring++) {
            for (int x = -ring; x <= ring; x++) {
                for (int z = -ring; z <= ring; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != ring || found.size() >= EACH) {
                        continue;
                    }
                    ChunkPos chunk = spread.getPotentialStructureChunk(level.getSeed(), x * spread.spacing(), z * spread.spacing());
                    if (!isBelow(name) && !structure.biomes().contains(level.getUncachedBiome(chunk.getMiddleBlockX(), 70, chunk.getMiddleBlockZ()))) {
                        continue;
                    }
                    StructureStart start = level.getChunk(chunk.x(), chunk.z(), ChunkStatus.STRUCTURE_STARTS).getStartForStructure(structure);
                    if (start != null) {
                        found.add(BoundingBox.encapsulatingBoxes(start.getPieces().stream().map(piece -> piece.getBoundingBox()).toList()).orElseThrow());
                    }
                }
            }
        }
        Spellbeasts.LOGGER.info("JOINS {} in seed {}: {}", name, level.getSeed(), found);
        return found;
    }

    private void shoot(Sheet sheet, String seed, BoundingBox box) {
        BlockPos middle = box.getCenter();
        double far = Math.min(48, Math.max(box.getXSpan(), box.getZSpan()) * 0.62 + 8);
        double[][] sides = {{-1, 0.8, -1}, {1, 0.8, 1}, {1, 0.35, -1}, {-1, 0.35, 1}};
        world.getServer().runCommand("tp @p %d 150 %d".formatted(middle.getX(), middle.getZ()));
        context.waitTicks(10);
        for (double[] side : sides) {
            int ground = world.getServer().computeOnServer(server -> height(server.overworld(), middle.getX(), middle.getZ()));
            int x = middle.getX() + (int) (side[0] * far * 0.75);
            int z = middle.getZ() + (int) (side[2] * far * 0.75);
            double y = Math.max(ground + side[1] * far, world.getServer().computeOnServer(server -> server.overworld().getChunk(x >> 4, z >> 4)
                    .getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15)) + 4);
            Vec3 way = new Vec3(middle.getX(), ground, middle.getZ()).subtract(x, y, z);
            world.getServer().runCommand(String.format(Locale.ROOT, "tp @p %d %.1f %d %.1f %.1f", x, y, z,
                    Math.toDegrees(Math.atan2(-way.x, way.z)), Math.toDegrees(-Math.atan2(way.y, way.horizontalDistance()))));
            context.waitTicks(10);
            world.getConnection().waitForChunksRender(true, 20 * 120);
            context.waitTicks(5);
            sheet.shoot(seed + " " + middle.toShortString());
        }
    }

    private static int height(ServerLevel level, int x, int z) {
        return level.getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
    }

    private static void inspect(ServerLevel level, String name, BoundingBox box) {
        BoundingBox all = box.inflatedBy(AROUND);
        floating(level, name, all);
        // Straight steps in the land along the edges of the box.
        edge(level, name + " west", box.minX(), box.minZ(), 0, 1, box.getZSpan(), -1, 0);
        edge(level, name + " east", box.maxX(), box.minZ(), 0, 1, box.getZSpan(), 1, 0);
        edge(level, name + " north", box.minX(), box.minZ(), 1, 0, box.getXSpan(), 0, -1);
        edge(level, name + " south", box.minX(), box.maxZ(), 1, 0, box.getXSpan(), 0, 1);
    }

    private static void edge(ServerLevel level, String name, int x, int z, int alongX, int alongZ, int length, int outX, int outZ) {
        if (isBelow(name.substring(0, name.lastIndexOf(' ')))) {
            return;
        }
        int run = 0;
        for (int i = 0; i <= length; i++) {
            int atX = x + i * alongX;
            int atZ = z + i * alongZ;
            boolean isStep = i < length && Math.abs(height(level, atX, atZ) - height(level, atX + outX, atZ + outZ)) >= 3;
            if (!isStep && run >= 5) {
                Spellbeasts.LOGGER.warn("JOINS {}: step of {} blocks along the edge up to {} {}", name, run, atX, atZ);
            }
            run = isStep ? run + 1 : 0;
        }
    }

    /** Blocks that hang together, also over edges and corners, but with nothing that leaves the box. */
    private static void floating(ServerLevel level, String name, BoundingBox box) {
        int wide = box.getXSpan();
        int high = box.getYSpan();
        int deep = box.getZSpan();
        BlockState[] states = new BlockState[wide * high * deep];
        BitSet todo = new BitSet(states.length);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < states.length; i++) {
            states[i] = level.getBlockState(pos.set(box.minX() + i % wide, box.minY() + i / wide / deep, box.minZ() + i / wide % deep));
            todo.set(i, !states[i].isAir() && states[i].getFluidState().isEmpty());
        }
        for (int first = todo.nextSetBit(0); first >= 0; first = todo.nextSetBit(first)) {
            ArrayDeque<Integer> open = new ArrayDeque<>(List.of(first));
            todo.clear(first);
            Map<String, Integer> blocks = new TreeMap<>();
            boolean isHeld = false;
            int size = 0;
            while (!open.isEmpty()) {
                int at = open.poll();
                size++;
                int x = at % wide;
                int y = at / wide / deep;
                int z = at / wide % deep;
                isHeld |= x == 0 || y == 0 || z == 0 || x == wide - 1 || y == high - 1 || z == deep - 1;
                blocks.merge(BuiltInRegistries.BLOCK.getKey(states[at].getBlock()).getPath(), 1, Integer::sum);
                for (int side = 0; side < 27; side++) {
                    int nextX = x + side % 3 - 1;
                    int nextY = y + side / 9 - 1;
                    int nextZ = z + side / 3 % 3 - 1;
                    if (nextX < 0 || nextY < 0 || nextZ < 0 || nextX >= wide || nextY >= high || nextZ >= deep) {
                        continue;
                    }
                    int next = nextX + wide * (nextZ + deep * nextY);
                    if (todo.get(next)) {
                        todo.clear(next);
                        open.add(next);
                    }
                }
            }
            // Lily pads lie on water, which isn't looked at.
            if (!isHeld && !blocks.keySet().equals(Set.of("lily_pad"))) {
                Spellbeasts.LOGGER.warn("JOINS {}: floating {} {} at {} {} {}", name, size, blocks,
                        box.minX() + first % wide, box.minY() + first / wide / deep, box.minZ() + first / wide % deep);
            }
        }
    }
}
