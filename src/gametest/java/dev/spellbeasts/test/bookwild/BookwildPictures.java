package dev.spellbeasts.test.bookwild;

import com.mojang.datafixers.util.Pair;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.bookwild.Doorways;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;

/**
 * Looks at the Bookwild the way a player would, for people to check by eye: a trip through the doorway and
 * back, and several spots in each biome. It also times chunk generation against the Overworld and draws a map with two cuts
 * from the side. Everything lands in {@code build/run/clientGameTest}, in {@code screenshots} and {@code bookwild}.
 */
public class BookwildPictures implements FabricClientGameTest {
    private static final Path REPORT = Path.of(System.getProperty("spellbeasts.bookwild.report", "bookwild"));
    private static final String[] SEEDS = {"paper", "ink", "42"};
    /** Side of the square of chunks that is generated and timed on each seed. */
    private static final int SIDE = 20;
    private static final int SPOTS_PER_BIOME = 3;

    @Override
    public void runTest(ClientGameTestContext context) {
        context.runOnClient(client -> {
            client.options.renderDistance().set(12);
            client.options.simulationDistance().set(5);
        });
        List<String> report = new ArrayList<>();
        for (int i = 0; i < SEEDS.length; i++) {
            String seed = SEEDS[i];
            try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(state -> {
                state.setSeed(seed);
                state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
            }).create()) {
                if (i == 0) {
                    pictures(context, world);
                }
                world.getServer().runOnServer(server -> survey(server, seed, report));
            }
        }
        report.forEach(System.out::println);
    }

    // ---------- pictures ----------

    private void pictures(ClientGameTestContext context, TestSingleplayerContext world) {
        context.runOnClient(client -> client.gui.hud.toggle());
        trip(context, world);

        for (ResourceKey<Biome> biome : List.of(BookwildModule.SHELF_CLIFFS, BookwildModule.PAPER_FOREST, BookwildModule.INK_FEN, BookwildModule.BLANK_PAGE)) {
            String name = biome.identifier().getPath();
            for (int spot = 0; spot < SPOTS_PER_BIOME; spot++) {
                int index = spot;
                View view = world.getServer().computeOnServer(server -> findView(server.getLevel(BookwildModule.DIMENSION), biome, index));
                look(world, view.x, view.y, view.z, view.yaw, 2);
                shoot(context, world, name + "_" + spot);
                // From above the treetops, looking down a little, to see how the pieces fit together.
                look(world, view.x, 82, view.z, view.yaw, 28);
                shoot(context, world, name + "_" + spot + "_above");
            }
        }
    }

    /** Goes there and back as a player would: opens the page with a book, walks in, turns round and walks home. */
    private static void trip(ClientGameTestContext context, TestSingleplayerContext world) {
        BlockPos gap = world.getServer().computeOnServer(server -> {
            ServerLevel level = server.overworld();
            BlockPos foot = new BlockPos(4, 150, 4);
            BlockPos.betweenClosed(foot.offset(-4, -1, -5), foot.offset(4, -1, 5)).forEach(pos -> level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
            level.setBlockAndUpdate(foot.west(), Blocks.CHISELED_BOOKSHELF.defaultBlockState());
            level.setBlockAndUpdate(foot.east(), Blocks.CHISELED_BOOKSHELF.defaultBlockState());
            return foot;
        });
        // The test's data makes enchanted books open pages, so this doesn't depend on beast books.
        world.getServer().runCommand("item replace entity @p weapon.mainhand with minecraft:enchanted_book");
        world.getServer().runCommand(String.format(Locale.ROOT, "tp @p %d.5 %d %d.5 180 40", gap.getX() + 1, gap.getY(), gap.getZ() + 2));
        context.waitTicks(20);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(5);
        world.getServer().runCommand(String.format(Locale.ROOT, "tp @p %d.5 %d %d.5 180 0", gap.getX(), gap.getY(), gap.getZ() + 3));
        shoot(context, world, "doorway");
        walkInto(context, world, BookwildModule.DIMENSION);
        shoot(context, world, "arrival");

        world.getServer().runCommand("execute as @p at @s run tp @s ~ ~ ~ ~180 0");
        shoot(context, world, "arrival_page");
        walkInto(context, world, Level.OVERWORLD);
        double away = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst().position().distanceTo(Vec3.atBottomCenterOf(gap)));
        if (away > 4) {
            throw new AssertionError("Came home " + away + " blocks away from the bookshelves");
        }
        // With the way home walled in, the page has to lead to the spawn point.
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            player.teleport(Doorways.enter(server.overworld(), player, gap));
            BlockPos.betweenClosed(gap.offset(-4, -4, -4), gap.offset(4, 4, 4)).forEach(pos -> server.overworld().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
        });
        context.waitTicks(20);
        world.getServer().runCommand("execute as @p at @s run tp @s ~ ~ ~ ~180 0");
        walkInto(context, world, Level.OVERWORLD);
        boolean stuck = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst().isInWall());
        if (stuck) {
            throw new AssertionError("Came home inside a wall");
        }
    }

    private static void walkInto(ClientGameTestContext context, TestSingleplayerContext world, ResourceKey<Level> dimension) {
        long start = System.nanoTime();
        context.getInput().holdKey(options -> options.keyUp);
        // The land on the other side may have to be made first.
        context.waitFor(client -> client.level != null && client.level.dimension() == dimension, 20 * 60);
        System.out.printf(Locale.ROOT, "BOOKWILD walked into %s in %.1f s%n", dimension.identifier(), (System.nanoTime() - start) / 1e9);
        context.getInput().releaseKey(options -> options.keyUp);
        context.waitTicks(10);
    }

    private static void look(TestSingleplayerContext world, double x, double y, double z, float yaw, float pitch) {
        world.getServer().runCommand("gamemode spectator @p");
        world.getServer().runCommand(String.format(Locale.ROOT, "execute in spellbeasts:bookwild run tp @p %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
    }

    private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, String name) {
        context.waitTicks(10);
        // New chunks have to be made first, which takes longer than the usual limit.
        world.getConnection().waitForChunksRender(false, 20 * 120);
        context.waitTicks(10);
        context.takeScreenshot(TestScreenshotOptions.of("bookwild_" + name).disableCounterPrefix().withSize(1280, 720));
    }

    private record View(double x, double y, double z, float yaw) {
    }

    /** A place on the ground in this biome with a long free view, looking along it. */
    private static View findView(ServerLevel level, ResourceKey<Biome> biome, int index) {
        BlockPos start = new BlockPos(index * 700 - 300, 48, index * 450);
        Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(b -> b.is(biome), start, 2000, 32, 64);
        BlockPos centre = found == null ? start : found.getFirst();
        View best = null;
        int bestLength = -1;
        for (int dx = -40; dx <= 40; dx += 8) {
            for (int dz = -40; dz <= 40; dz += 8) {
                level.getChunk(centre.offset(dx, 0, dz)); // a missing chunk has no height
                BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, centre.offset(dx, 0, dz));
                // Not on top of a bookcase, and in the right biome.
                if (ground.getY() > 60 || !level.getBiome(ground).is(biome)) {
                    continue;
                }
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    int length = 0;
                    while (length < 40 && level.getBlockState(ground.above(2).relative(direction, length + 1)).isAir()) {
                        length++;
                    }
                    if (length > bestLength) {
                        bestLength = length;
                        best = new View(ground.getX() + 0.5, ground.getY() + 0.3, ground.getZ() + 0.5, direction.toYRot() + 20);
                    }
                }
            }
        }
        return best != null ? best : new View(centre.getX(), 70, centre.getZ(), 0);
    }

    // ---------- timing, counts and maps ----------

    private static void survey(MinecraftServer server, String seed, List<String> report) {
        ServerLevel wild = server.getLevel(BookwildModule.DIMENSION);
        // Far from spawn, so both dimensions start from nothing. A few chunks first, to warm the code up.
        for (ResourceKey<Level> dimension : List.of(Level.OVERWORLD, BookwildModule.DIMENSION)) {
            generate(server.getLevel(dimension), 300, 300, 6);
        }
        double overworld = generate(server.overworld(), 100, 100, SIDE);
        double bookwild = generate(wild, 100, 100, SIDE);
        report.add(String.format(Locale.ROOT, "BOOKWILD seed %s: %.2f ms per chunk, Overworld %.2f ms, %d chunks each", seed, bookwild, overworld, SIDE * SIDE));
        Map<String, Integer> biomes = new TreeMap<>();
        Map<String, Integer> blocks = new TreeMap<>();
        int size = SIDE * 16;
        BufferedImage map = new BufferedImage(size, size + 128 * 2, BufferedImage.TYPE_INT_RGB);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int cx = 0; cx < SIDE; cx++) {
            for (int cz = 0; cz < SIDE; cz++) {
                LevelChunk chunk = wild.getChunk(100 + cx, 100 + cz);
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        int px = cx * 16 + x, pz = cz * 16 + z;
                        int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                        BlockState state = chunk.getBlockState(pos.set(chunk.getPos().getBlockX(x), top, chunk.getPos().getBlockZ(z)));
                        map.setRGB(px, pz, shade(state.getMapColor(wild, pos), 0.55 + top / 110.0));
                        if (x % 8 == 4 && z % 8 == 4) {
                            biomes.merge(wild.getBiome(pos).unwrapKey().orElseThrow().identifier().getPath(), 1, Integer::sum);
                        }
                        for (int y = 0; y < 90; y++) {
                            BlockState at = chunk.getBlockState(pos.setY(y));
                            Block block = at.getBlock();
                            if (!at.isAir()) {
                                blocks.merge(block.getDescriptionId().replaceAll(".*\\.", ""), 1, Integer::sum);
                            }
                            // Two cuts through the land, below the map.
                            if (pz == size / 3 || pz == size * 2 / 3) {
                                int row = size + (pz == size / 3 ? 127 : 255) - y;
                                map.setRGB(px, row, at.isAir() ? 0x9FB7C9 : shade(at.getMapColor(wild, pos), 1.0));
                            }
                        }
                    }
                }
            }
        }
        report.add("BOOKWILD biomes " + biomes);
        report.add("BOOKWILD blocks " + blocks);
        try {
            Files.createDirectories(REPORT);
            ImageIO.write(map, "png", REPORT.resolve("map_" + seed + ".png").toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (blocks.getOrDefault("runesilver_ore", 0) == 0 || blocks.getOrDefault("crimson_book", 0) == 0 || biomes.size() < 3) {
            throw new AssertionError("Seed " + seed + " has no books, no ore or too few biomes: " + biomes + " " + blocks);
        }
    }

    private static double generate(ServerLevel level, int chunkX, int chunkZ, int side) {
        long start = System.nanoTime();
        for (int x = 0; x < side; x++) {
            for (int z = 0; z < side; z++) {
                level.getChunk(chunkX + x, chunkZ + z);
            }
        }
        return (System.nanoTime() - start) / 1e6 / (side * side);
    }

    private static int shade(MapColor colour, double brightness) {
        int rgb = colour.col;
        double b = Math.min(1.25, brightness);
        int red = (int) Math.min(255, (rgb >> 16 & 255) * b), green = (int) Math.min(255, (rgb >> 8 & 255) * b), blue = (int) Math.min(255, (rgb & 255) * b);
        return red << 16 | green << 8 | blue;
    }
}