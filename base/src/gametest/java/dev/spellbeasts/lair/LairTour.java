package dev.spellbeasts.lair;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * A few large pictures of each lair for people to look at, one file for each: its outside, the way in and the room. In a normal world,
 * {@code -Pbeast=tour_jungle,tour_water}. A second biome is asked for like this: {@code tour_forest@cherry_grove}.
 * With {@code look_} in place of {@code tour_} it leaves out the way in and the room.
 */
public final class LairTour implements FabricClientGameTest {
    private static final int VIEW = 6;
    /** @param at from and to, in the coordinates of the first piece. A picture of the outside looks for a place without trees in the way */
    private record Shot(String name, boolean isOutside, double... at) {
    }

    private static final Map<BeastGroup, String> BIOMES = Map.of(BeastGroup.PLAINS, "plains", BeastGroup.FOREST, "forest", BeastGroup.WATER, "deep_ocean",
            BeastGroup.SWAMP, "swamp", BeastGroup.SNOW, "snowy_plains", BeastGroup.MOUNTAIN, "windswept_hills");
    private static final Map<BeastGroup, List<Shot>> SHOTS = new EnumMap<>(BeastGroup.class);

    static {
        SHOTS.put(BeastGroup.JUNGLE, List.of(
                new Shot("1_outside", true, 2, 18, -4, 20, 0, 40), new Shot("2_front", false, 20, -4, 20, 20, -5, 40), new Shot("3_side", false, 12, -2, 25, 22, -6, 40),
                new Shot("4_path", true, 11, 3, -4, 20, 3, 20), new Shot("5_top", true, 44, 24, 24, 20, 2, 50)));
        SHOTS.put(BeastGroup.WATER, List.of(
                new Shot("1_outside", true, 6, 8, -16, 28, 5, 22), new Shot("2_front", true, 28, 4, -14, 28, 6, 14), new Shot("3_side", true, 48, 6, -2, 28, 6, 20),
                new Shot("4_top", true, 0, 34, 4, 28, 2, 40)));
        SHOTS.put(BeastGroup.PLAINS, List.of(
                new Shot("1_outside", true, 6, 7, -8, 27, 6, 34), new Shot("2_front", true, 26, 3, 5, 26, 4, 22), new Shot("3_side", true, 42, 6, 6, 24, 4, 26),
                new Shot("4_top", true, 58, 26, 10, 26, 4, 46)));
        SHOTS.put(BeastGroup.FOREST, List.of(
                new Shot("1_outside", true, 6, 7, 0, 20, 6, 30), new Shot("2_front", true, 20, 3, 8, 20, 5, 28), new Shot("3_side", true, 42, 8, 16, 20, 6, 30),
                new Shot("4_top", true, 0, 26, 6, 20, 4, 30)));
        SHOTS.put(BeastGroup.MOUNTAIN, List.of(
                new Shot("1_outside", true, 34, 9, -10, 17, 10, 20), new Shot("2_front", true, 20, 7, -2, 19, 11, 21), new Shot("3_side", true, 40, 16, 6, 17, 12, 24),
                new Shot("4_top", true, -10, 32, -8, 19, 10, 30)));
        SHOTS.put(BeastGroup.SNOW, List.of(
                new Shot("1_outside", true, 4, 9, -10, 23, 5, 24), new Shot("2_front", true, 24, 4, 2, 23, 3, 20), new Shot("3_side", true, 48, 9, 6, 22, 4, 26),
                new Shot("4_top", true, 50, 28, 2, 23, 0, 36)));
        SHOTS.put(BeastGroup.SWAMP, List.of(
                new Shot("1_outside", true, 36, 15, 12, 20, 0, 28), new Shot("2_front", false, 26, 4, 1, 20, 4, 15), new Shot("3_pond", false, 20, 9, 33, 24, -1, 44),
                new Shot("4_cave", false, 24, -11, 36, 23, -11, 57), new Shot("5_way_down", false, 20, -2, 15, 18, -7, 23)));
        SHOTS.put(BeastGroup.DESERT, List.of(
                new Shot("1_outside", true, -12, 14, -6, 18, 2, 34), new Shot("2_front", true, 27, 4, -6, 19, 1, 16), new Shot("3_side", true, -8, 9, 50, 20, 3, 44),
                new Shot("4_top", true, 20, 62, 38, 20, 0, 40), new Shot("5_tail", true, 48, 14, 84, 22, 2, 58)));
        SHOTS.put(BeastGroup.NETHER, List.of(
                new Shot("1_outside", false, 34, 6, 3, 23, 7, 25), new Shot("2_front", false, 23, 5, 3, 23, 7, 25), new Shot("3_side", false, 10, 5, 9, 25, 7, 25)));
        SHOTS.put(BeastGroup.DEEP_CAVES, List.of(
                new Shot("1_outside", false, 35, 5, 6, 23, 4, 23), new Shot("2_front", false, 24, 4, 3, 24, 5, 23), new Shot("3_side", false, 13, 4, 10, 27, 5, 23)));
        SHOTS.put(BeastGroup.CAVES, List.of(
                new Shot("1_outside", false, 27, 4, 7, 18, 4, 22), new Shot("2_front", false, 19, 4, 5, 19, 4, 23)));
    }

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        List<String> names = List.of(System.getProperty("spellbeasts.beast", "").split(",")).stream()
                .filter(name -> name.startsWith("tour_") || name.startsWith("look_")).map(name -> name.substring(5)).toList();
        if (names.isEmpty()) {
            return;
        }
        String seed = System.getProperty("spellbeasts.seed", "lairs");
        try (TestSingleplayerContext normal = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> settings.setSeed(seed)).create()) {
            world = normal;
            for (String command : List.of("gamerule send_command_feedback false", "gamerule advance_time false", "gamerule show_advancement_messages false",
                    "gamerule spawn_mobs false", "gamemode spectator @a", "time set 4000", "weather clear 100000")) {
                world.getServer().runCommand(command);
            }
            context.runOnClient(client -> {
                client.gui.hud.toggle();
                client.options.renderDistance().set(VIEW);
                client.options.vignette().set(false);
                client.options.broadcastOptions();
            });
            for (String name : names) {
                String[] parts = name.split("@");
                boolean isLibrary = parts[0].equals("library");
                BeastGroup group = isLibrary ? BeastGroup.CAVES : List.of(BeastGroup.values()).stream().filter(one -> one.getSerializedName().equals(parts[0])).findFirst().orElseThrow();
                String biome = parts.length > 1 ? parts[1] : BIOMES.getOrDefault(group, "");
                StructureStart start = world.getServer().computeOnServer(server -> LairPictures.find(server, group, biome, BlockPos.ZERO, 
                        one -> isLibrary ? one.getPieces().getFirst() instanceof LibraryLair.Piece
                                : group != BeastGroup.WATER || one.getPieces().getFirst() instanceof WaterLair.Piece));
                if (start == null) {
                    Spellbeasts.LOGGER.warn("LAIRS none for {}", name);
                    continue;
                }
                show(group, name.replace('@', '_').replace(':', '_'), start);
            }
        }
    }

    private void show(BeastGroup group, String name, StructureStart start) {
        LairPiece first = (LairPiece) start.getPieces().getFirst();
        Spellbeasts.LOGGER.info("LAIRS {} looks {}", name, first.getOrientation());
        for (Shot shot : SHOTS.get(group)) {
            shoot(group, name + "_" + shot.name, first, shot.isOutside, shot.at);
        }
        if (System.getProperty("spellbeasts.beast").startsWith("look_")) {
            return;
        }
        BlockPos in = first.entrance();
        shoot(group, name + "_6_way_in", first, false, in.getX(), in.getY() + 2, in.getZ() - 2, in.getX(), in.getY(), in.getZ() + 6);
        LairPiece room = start.getPieces().stream().map(LairPiece.class::cast).filter(piece -> piece.home() != null).findFirst().orElseThrow();
        Arena arena = room.arena();
        shoot(group, name + "_7_room", room, false, arena.x() - 7, arena.floor() + 4, arena.z() - 8, arena.x() + 5, arena.floor() + 2, arena.z() + 10);
        shoot(group, name + "_8_room_back", room, false, arena.x() + 7, arena.floor() + 4, arena.z() + 6, arena.x() - 5, arena.floor() + 3, arena.z() - 10);
    }

    private void shoot(BeastGroup group, String name, LairPiece piece, boolean isOutside, double... at) {
        BlockPos from = piece.inWorld(BlockPos.containing(at[0], at[1], at[2]));
        Vec3 to = Vec3.atCenterOf(piece.inWorld(BlockPos.containing(at[3], at[4], at[5])));
        // All of it has to be made first, or the way there would be seen as free.
        world.getServer().runCommand("execute in %s run tp @p %d %d %d".formatted(dimension(group), from.getX(), from.getY(), from.getZ()));
        context.waitTicks(10);
        world.getConnection().waitForChunksRender(true, 20 * 90);
        Vec3 eye = isOutside ? world.getServer().computeOnServer(server -> free(server.getLevel(Level.OVERWORLD), from, to)) : Vec3.atCenterOf(from);
        Vec3 way = to.subtract(eye);
        world.getServer().runCommand(String.format(Locale.ROOT, "execute in %s run tp @p %.2f %.2f %.2f %.1f %.1f", dimension(group), eye.x, eye.y - 1.62, eye.z,
                Math.toDegrees(Math.atan2(-way.x, way.z)), Math.toDegrees(-Math.atan2(way.y, way.horizontalDistance()))));
        context.waitTicks(10);
        world.getConnection().waitForChunksRender(true, 20 * 60);
        context.waitTicks(10);
        Path file = context.takeScreenshot(TestScreenshotOptions.of("tour_" + name).withSize(1600, 900));
        try {
            Path folder = Files.createDirectories(Path.of(System.getProperty("spellbeasts.pictures")).resolve("tour"));
            Files.copy(file, folder.resolve(name + ".png"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String dimension(BeastGroup group) {
        return group == BeastGroup.NETHER ? "minecraft:the_nether" : "minecraft:overworld";
    }

    /** The place near this one from which most of the way can be seen. */
    private static Vec3 free(ServerLevel level, BlockPos from, Vec3 to) {
        Vec3 best = Vec3.atCenterOf(from);
        double most = -1;
        for (int up = 0; up <= 12; up += 2) {
            for (int[] side : new int[][] {{0, 0}, {3, 0}, {-3, 0}, {0, 3}, {0, -3}, {5, 5}, {-5, 5}, {5, -5}, {-5, -5}}) {
                Vec3 eye = Vec3.atCenterOf(from.offset(side[0], up, side[1]));
                BlockState in = level.getBlockState(BlockPos.containing(eye));
                if (!in.isAir()) {
                    continue;
                }
                double seen = 0;
                for (int[] aim : new int[][] {{0, 0, 0}, {5, 0, 0}, {-5, 0, 0}, {0, 0, 5}, {0, 0, -5}, {0, 4, 0}, {0, -3, 0}}) {
                    Vec3 goal = to.add(aim[0], aim[1], aim[2]);
                    HitResult hit = level.clip(new ClipContext(eye, goal, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty()));
                    seen += Math.min(0.8, hit.getLocation().distanceTo(eye) / goal.distanceTo(eye));
                }
                seen -= 0.04 * up;
                if (seen > most) {
                    most = seen;
                    best = eye;
                }
            }
        }
        return best;
    }
}
