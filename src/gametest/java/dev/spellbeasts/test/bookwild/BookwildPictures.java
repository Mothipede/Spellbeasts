package dev.spellbeasts.test.bookwild;

import com.mojang.datafixers.util.Pair;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.bookwild.Doorways;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Looks at the Bookwild the way a player would, for people to check by eye: a trip through the doorway and
 * back, a flight over land that nobody has seen, and several spots in each biome. Then it saves the world and opens it again,
 * so the land really is made in the background and written to disk, which the test server never does. It also times chunk generation against the Overworld on three seeds.
 * The pictures land in {@code build/run/clientGameTest/screenshots}.
 */
public class BookwildPictures implements FabricClientGameTest {
    private static final String[] SEEDS = {"paper", "ink", "42"};
    /** Side of the square of chunks that is timed on each seed. */
    private static final int SIDE = 14;
    private static final int SPOTS_PER_BIOME = 3;
    private static final int RENDER_DISTANCE = 10;
    /** Length of the flight over new land. */
    private static final int JOURNEY = 320;

    /** Where the first trip came out, beside the permanent page. */
    private BlockPos arrival;

    @Override
    public void runTest(ClientGameTestContext context) {
        // "-Pbeast=bookwild" takes only these pictures, and "-Pbeast=<a beast>" only that beast's.
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("bookwild")) {
            return;
        }
        context.runOnClient(client -> {
            client.options.renderDistance().set(RENDER_DISTANCE);
            client.options.simulationDistance().set(5);
        });
        TestWorldSave save = null;
        for (String seed : SEEDS) {
            try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(state -> {
                state.setSeed(seed);
                state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
            }).create()) {
                world.getServer().runOnServer(server -> time(server, seed));
                if (seed.equals(SEEDS[0])) {
                    pictures(context, world);
                    save = world.getWorldSave();
                }
            }
        }
        try (TestSingleplayerContext again = save.open()) {
            afterTheRestart(context, again);
        }
    }

    /** The player was in the Bookwild when the world closed. They are still there, and so are the page and the way home. */
    private void afterTheRestart(ClientGameTestContext context, TestSingleplayerContext world) {
        shoot(context, world, "after_restart");
        boolean isPageThere = world.getServer().computeOnServer(server -> {
            ServerLevel wild = server.getLevel(BookwildModule.DIMENSION);
            return server.getPlayerList().getPlayers().getFirst().level() == wild
                && BlockPos.betweenClosedStream(arrival.offset(-3, -2, -3), arrival.offset(3, 2, 3)).anyMatch(pos -> wild.getBlockState(pos).is(BookwildBlocks.DOORWAY));
        });
        world.getServer().runCommand("execute as @p run spellbeasts bookwild");
        boolean isHome = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst().level() == server.overworld());
        if (!isPageThere || !isHome) {
            throw new AssertionError("After the restart: page there " + isPageThere + ", went home " + isHome);
        }
    }

    /** Flies over new land in the direction with the most kinds of it, a few blocks at a time, and comes back. */
    private static void journey(ClientGameTestContext context, TestSingleplayerContext world, BlockPos start) {
        float yaw = world.getServer().computeOnServer(server -> {
            float best = 0;
            long most = 0;
            for (int turn = 0; turn < 360; turn += 45) {
                long kinds = biomesOnTheWay(server.getLevel(BookwildModule.DIMENSION), start, turn).stream().distinct().count();
                if (kinds > most) {
                    most = kinds;
                    best = turn;
                }
            }
            return best;
        });
        List<String> passed = world.getServer().computeOnServer(server -> biomesOnTheWay(server.getLevel(BookwildModule.DIMENSION), start, yaw));
        world.getServer().runCommand("gamemode spectator @p");
        for (int way = 0; way <= JOURNEY; way += 6) {
            Vec3 at = Vec3.atCenterOf(start).add(Vec3.directionFromRotation(0, yaw).scale(way));
            look(world, at.x, 78, at.z, yaw, 25);
            context.waitTicks(4);
        }
        shoot(context, world, "journey_end");
        System.out.println("BOOKWILD flew " + JOURNEY + " blocks over " + passed);
        look(world, start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0, 0);
        world.getServer().runCommand("gamemode creative @p");
        context.waitTicks(20);
    }

    /** The biomes every 40 blocks. Asks the biome source, so it makes no chunks. */
    private static List<String> biomesOnTheWay(ServerLevel wild, BlockPos start, float yaw) {
        var exact = wild.getChunkSource().getGenerator().getBiomeSource().createUncachedResolver(wild.getChunkSource().randomState());
        List<String> passed = new ArrayList<>();
        for (int way = 0; way <= JOURNEY; way += 40) {
            BlockPos pos = BlockPos.containing(Vec3.atCenterOf(start).add(Vec3.directionFromRotation(0, yaw).scale(way)));
            passed.add(exact.getNoiseBiome(QuartPos.fromBlock(pos.getX()), 12, QuartPos.fromBlock(pos.getZ())).unwrapKey().orElseThrow().identifier().getPath());
        }
        return passed;
    }

    /** Compares both dimensions on new chunks, far from spawn. A few chunks go first, to warm the code up. */
    private static void time(MinecraftServer server, String seed) {
        ServerLevel wild = server.getLevel(BookwildModule.DIMENSION);
        BookwildSurvey.generate(server.overworld(), 300, 300, 6);
        BookwildSurvey.generate(wild, 300, 300, 6);
        double overworld = BookwildSurvey.generate(server.overworld(), 100, 100, SIDE);
        double bookwild = BookwildSurvey.generate(wild, 100, 100, SIDE);
        System.out.printf(Locale.ROOT, "BOOKWILD seed %s: %.1f ms per chunk, Overworld %.1f ms, %d chunks each%n", seed, bookwild, overworld, SIDE * SIDE);
    }

    /** Everything on the first seed: the trip, the gear, and the biomes from the ground and from above. */
    private void pictures(ClientGameTestContext context, TestSingleplayerContext world) {
        context.runOnClient(client -> client.gui.hud.toggle());
        // No chat lines in the pictures.
        world.getServer().runCommand("gamerule send_command_feedback false");
        trip(context, world);
        gear(context, world);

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
        // Binders camp in the forest too. This one was put there by the generator itself.
        BlockPos camp = world.getServer().computeOnServer(server -> {
            ServerLevel wild = server.getLevel(BookwildModule.DIMENSION);
            var type = wild.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, Spellbeasts.id("binder_camp")));
            BlockPos chunk = wild.findNearestMapStructure(HolderSet.direct(type), BlockPos.ZERO, 100, false);
            if (chunk == null) {
                throw new AssertionError("No Binders' camp in the Bookwild");
            }
            BlockPos middle = chunk.offset(8, 0, 8);
            return middle.atY(wild.getChunk(middle).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, middle.getX(), middle.getZ()) + 1);
        });
        look(world, camp.getX() + 0.5, camp.getY() + 8, camp.getZ() - 13.5, 0, 32);
        shoot(context, world, "camp");
        // The drawings are rare, so this puts one in view.
        View page = world.getServer().computeOnServer(server -> findView(server.getLevel(BookwildModule.DIMENSION), BookwildModule.BLANK_PAGE, 1));
        BlockPos spot = BlockPos.containing(new Vec3(page.x, page.y, page.z).add(Vec3.directionFromRotation(0, page.yaw).scale(14)));
        world.getServer().runCommand(String.format(Locale.ROOT, "execute in spellbeasts:bookwild run place feature spellbeasts:drawings %d %d %d", spot.getX(), spot.getY(), spot.getZ()));
        look(world, page.x, page.y + 4, page.z, page.yaw, 22);
        shoot(context, world, "drawing");
    }

    /** Goes there and back as a player would: opens the page with a book, walks in, turns round and walks home. */
    private void trip(ClientGameTestContext context, TestSingleplayerContext world) {
        BlockPos gap = world.getServer().computeOnServer(server -> {
            ServerLevel level = server.overworld();
            BlockPos foot = new BlockPos(4, 150, 4);
            BlockPos.betweenClosed(foot.offset(-4, -1, -5), foot.offset(4, -1, 5)).forEach(pos -> level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
            level.setBlockAndUpdate(foot.west(), Blocks.CHISELED_BOOKSHELF.defaultBlockState());
            level.setBlockAndUpdate(foot.east(), Blocks.CHISELED_BOOKSHELF.defaultBlockState());
            return foot;
        });
        world.getServer().runCommand("item replace entity @p weapon.mainhand with spellbeasts:beast_book");
        world.getServer().runCommand(String.format(Locale.ROOT, "tp @p %d.5 %d %d.5 180 40", gap.getX() + 1, gap.getY(), gap.getZ() + 2));
        context.waitTicks(20);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(5);
        world.getServer().runCommand(String.format(Locale.ROOT, "tp @p %d.5 %d %d.5 180 0", gap.getX(), gap.getY(), gap.getZ() + 3));
        shoot(context, world, "doorway");
        // The Bookwild has no nights, but the way in has to look right in the dark too.
        world.getServer().runCommand("execute in overworld run time set 18000");
        shoot(context, world, "doorway_night");
        world.getServer().runCommand("execute in overworld run time set 6000");
        walkInto(context, world, BookwildModule.DIMENSION);
        shoot(context, world, "arrival");
        arrival = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst().blockPosition());
        Vec3 look = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst().getLookAngle());
        journey(context, world, arrival);
        world.getServer().runCommand(String.format(Locale.ROOT, "execute as @p at @s run tp @s ~ ~ ~ %.1f 0", Math.toDegrees(Math.atan2(-look.x, look.z))));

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

    /** Runesilver as it's worn and held, on a grown-up and a baby, beside the page glider and one of each block. */
    private static void gear(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            BlockPos.betweenClosed(new BlockPos(38, 149, 0), new BlockPos(50, 149, 8)).forEach(pos -> level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState()));
            int i = 0;
            for (Block block : BuiltInRegistries.BLOCK) {
                boolean ours = BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(Spellbeasts.MOD_ID);
                if (ours && block.asItem() != Items.AIR && block.defaultBlockState().isCollisionShapeFullBlock(level, BlockPos.ZERO)) {
                    level.setBlockAndUpdate(new BlockPos(39 + i % 11, 150 + i / 11, 0), block.defaultBlockState());
                    i++;
                }
            }
        });
        String armour = "head:{id:'spellbeasts:runesilver_helmet'},chest:{id:'spellbeasts:runesilver_chestplate'},legs:{id:'spellbeasts:runesilver_leggings'},feet:{id:'spellbeasts:runesilver_boots'}";
        String[] held = {"runesilver_sword", "runesilver_spear", "runesilver_pickaxe", "page_glider"};
        for (int i = 0; i < held.length; i++) {
            world.getServer().runCommand("execute in overworld run summon armor_stand " + (41 + i * 2) + ".0 150 3.5 {ShowArms:1b,NoBasePlate:1b,equipment:{"
                + armour + ",mainhand:{id:'spellbeasts:" + held[i] + "'}}}");
        }
        world.getServer().runCommand("execute in overworld run summon zombie 49.0 150 3.5 {IsBaby:1b,NoAI:1b,Silent:1b,equipment:{" + armour + "}}");
        world.getServer().runCommand("gamemode spectator @p");
        world.getServer().runCommand("execute in overworld run tp @p 45.0 150.2 8.5 180 8");
        shoot(context, world, "gear");
    }

    /** Puts the camera at a spot in the Bookwild. */
    private static void look(TestSingleplayerContext world, double x, double y, double z, float yaw, float pitch) {
        world.getServer().runCommand("gamemode spectator @p");
        world.getServer().runCommand(String.format(Locale.ROOT, "execute in spellbeasts:bookwild run tp @p %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
    }

    private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, String name) {
        // Only after the client has moved, or it would count the chunks of the place before.
        world.getConnection().waitForClientboundPackets();
        context.waitFor(BookwildPictures::hasLandInView, 20 * 90);
        world.getConnection().waitForChunksRender(false, 20 * 30);
        context.waitTicks(10);
        context.takeScreenshot(TestScreenshotOptions.of("bookwild_" + name).disableCounterPrefix().withSize(1280, 720));
    }

    /**
     * Whether all the land in view has arrived. The test library's own check waits for a full square of chunks, but the server
     * never sends its corners at this render distance.
     */
    private static boolean hasLandInView(Minecraft client) {
        ChunkPos centre = client.player.chunkPosition();
        for (int x = -RENDER_DISTANCE; x <= RENDER_DISTANCE; x++) {
            for (int z = -RENDER_DISTANCE; z <= RENDER_DISTANCE; z++) {
                if (ChunkTrackingView.isWithinDistance(0, 0, RENDER_DISTANCE, x, z, false)
                    && !client.level.getChunkSource().hasChunk(centre.x() + x, centre.z() + z)) {
                    return false;
                }
            }
        }
        return true;
    }

    private record View(double x, double y, double z, float yaw) {
    }

    /** A place on the ground in this biome with nothing close in front of it. In the cliffs, one that looks at a bookcase. */
    private static View findView(ServerLevel level, ResourceKey<Biome> biome, int index) {
        BlockPos start = new BlockPos(index * 700 - 300, 48, index * 450);
        Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(b -> b.is(biome), start, 2000, 32, 64);
        BlockPos centre = found == null ? start : found.getFirst();
        View best = new View(centre.getX(), 70, centre.getZ(), 0);
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int dx = -48; dx <= 48; dx += 8) {
            for (int dz = -48; dz <= 48; dz += 8) {
                BlockPos column = centre.offset(dx, 0, dz);
                BlockPos ground = column.atY(level.getChunk(column).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()) + 1);
                // Not on top of a bookcase, and in the right biome.
                if (ground.getY() > 55 || !level.getBiome(ground).is(biome)) {
                    continue;
                }
                for (int yaw = 0; yaw < 360; yaw += 45) {
                    int ahead = freeLine(level, ground, yaw);
                    int narrowest = Math.min(ahead, Math.min(freeLine(level, ground, yaw - 30), freeLine(level, ground, yaw + 30)));
                    double score = biome == BookwildModule.SHELF_CLIFFS ? narrowest - 2 * Math.abs(ahead - 16) : narrowest;
                    if (score > bestScore) {
                        bestScore = score;
                        best = new View(ground.getX() + 0.5, ground.getY() + 0.3, ground.getZ() + 0.5, yaw);
                    }
                }
            }
        }
        return best;
    }

    /** How many blocks are free at eye height in this direction, up to 40. */
    private static int freeLine(ServerLevel level, BlockPos ground, float yaw) {
        Vec3 eye = Vec3.atBottomCenterOf(ground).add(0, 1.9, 0);
        Vec3 step = Vec3.directionFromRotation(0, yaw);
        int length = 0;
        while (length < 40 && level.getBlockState(BlockPos.containing(eye.add(step.scale(length + 1)))).isAir()) {
            length++;
        }
        return length;
    }
}