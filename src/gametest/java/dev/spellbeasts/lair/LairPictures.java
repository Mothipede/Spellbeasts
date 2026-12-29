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
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;

/**
 * Pictures of the lairs of one group in a normal world that has made them by itself, all on one sheet:
 * {@code gradlew runClientGameTest -Pbeast=lair_desert}. Only runs when asked for.
 */
public final class LairPictures implements FabricClientGameTest {
    /** Biomes to look for a lair in, where one group builds in several ways. Otherwise the two nearest are taken. */
    private static final Map<BeastGroup, List<String>> BIOMES = Map.of(
            BeastGroup.DESERT, List.of("desert", "badlands"));
    /** More to look at than what every lair shows: from and to in the coordinates of the first piece. */
    private static final Map<BeastGroup, int[][]> VIEWS = Map.of(
            BeastGroup.DESERT, new int[][] {{14, 3, 12, 14, -3, 24}, {14, -7, 27, 14, -12, 35}, {13, -11, 33, 21, -12, 34}, {20, -11, 37, 12, -10, 54},
                    {14, -9, 41, 14, -11, 59}, {22, -8, 57, 5, -11, 43}});
    private static final int VIEW = 8;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;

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
            for (String command : List.of("gamerule send_command_feedback false", "gamerule advance_time false", "gamemode spectator @a", "time set 4000", "weather clear 100000")) {
                world.getServer().runCommand(command);
            }
            context.runOnClient(client -> {
                client.gui.hud.toggle();
                client.options.renderDistance().set(VIEW);
                client.options.broadcastOptions();
            });
            List<String> biomes = BIOMES.getOrDefault(group, List.of("", ""));
            BlockPos last = BlockPos.ZERO;
            for (String biome : biomes) {
                BlockPos from = last;
                StructureStart start = world.getServer().computeOnServer(server -> find(server, group, biome, from));
                if (start == null) {
                    throw new AssertionError("No lair of " + group + " near " + from + " " + biome);
                }
                show(group, biome, start);
                last = start.getBoundingBox().getCenter().offset(2000, 0, 0);
            }
        } finally {
            sheet.save();
        }
    }

    private static StructureStart find(MinecraftServer server, BeastGroup group, String biome, BlockPos from) {
        ServerLevel level = level(server, group);
        BlockPos near = from;
        if (!biome.isEmpty()) {
            var found = level.findClosestBiome3d(candidate -> candidate.is(Identifier.withDefaultNamespace(biome)), from, 6400, 32, 64);
            near = found == null ? from : found.getFirst();
        }
        Structure structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(Spellbeasts.id("lair_" + group.getSerializedName()));
        long before = System.nanoTime();
        BlockPos at = level.findNearestMapStructure(group.lairs(), near, 100, false);
        Spellbeasts.LOGGER.info("LAIRS {} {} from {}: found {} in {} ms, {} blocks away", group.getSerializedName(), biome, near, at,
                (System.nanoTime() - before) / 1_000_000, at == null ? -1 : Math.round(Math.hypot(at.getX() - near.getX(), at.getZ() - near.getZ())));
        if (at == null) {
            return null;
        }
        ChunkPos chunk = ChunkPos.containing(at);
        return level.getChunk(chunk.x(), chunk.z(), ChunkStatus.STRUCTURE_STARTS).getStartForStructure(structure);
    }

    private static ServerLevel level(MinecraftServer server, BeastGroup group) {
        return server.getLevel(group == BeastGroup.NETHER ? Level.NETHER : Level.OVERWORLD);
    }

    private void show(BeastGroup group, String biome, StructureStart start) {
        LairPiece first = (LairPiece) start.getPieces().getFirst();
        BlockPos in = first.entrance();
        String name = biome + " " + first.getOrientation() + " ";
        // From the air, from both sides, and the way somebody comes.
        view(group, name + "from the air", first, in.offset(-26, 22, -26), in.offset(0, 0, 12));
        view(group, "from behind", first, in.offset(28, 16, 50), in.offset(0, 0, 16));
        view(group, "from 60 blocks away", first, in.offset(20, 6, -58), in.offset(0, 4, 10));
        view(group, "path", first, in.offset(-9, 2, -22), in.offset(0, 3, 0));
        view(group, "way in", first, in.offset(0, 2, -5), in.offset(0, 0, 6));
        for (int[] at : VIEWS.getOrDefault(group, new int[0][])) {
            view(group, "%d %d %d".formatted(at[0], at[1], at[2]), first, new BlockPos(at[0], at[1], at[2]), new BlockPos(at[3], at[4], at[5]));
        }
        LairPiece room = start.getPieces().stream().map(LairPiece.class::cast).filter(piece -> piece.home() != null).findFirst().orElseThrow();
        for (Direction side : new Direction[] {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            view(group, "beast's room " + side, room, room.home().above(3), room.home().above(2).relative(side, 8));
        }
    }

    private void view(BeastGroup group, String label, LairPiece piece, BlockPos from, BlockPos to) {
        Vec3 eye = Vec3.atCenterOf(piece.inWorld(from));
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
