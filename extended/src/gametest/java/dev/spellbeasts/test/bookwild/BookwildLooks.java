package dev.spellbeasts.test.bookwild;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.bookwild.BookwildTour;
import dev.spellbeasts.bookwild.CaveBlocks;
import dev.spellbeasts.bookwild.LandmarkFeature;
import dev.spellbeasts.bookwild.PoisonCapBlock;
import dev.spellbeasts.bookwild.RattlePodBlock;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import org.slf4j.LoggerFactory;

/** Four views from the middle of each biome of the Bookwild, from the ground and from above. Only with "-Pbeast=bookwild_looks", "bookwild_plants" for the hurting plants up close, "bookwild_new_plants" for the Snow Puff and the Rattle Pod, "bookwild_landmarks" for one of each landmark, or "bookwild_oil" for a look under the oil. */
public class BookwildLooks implements FabricClientGameTest {
    private static final List<ResourceKey<Biome>> BIOMES = List.of(BookwildModule.PAPER_FOREST, BookwildModule.BLANK_PAGE, BookwildModule.BLACK_SPIRES, BookwildModule.INK_FEN, BookwildModule.GOLDEN_PLAINS);

    private static final Map<String, ResourceKey<Biome>> LANDMARKS = new TreeMap<>(Map.of(
        "cracked_earth", BookwildModule.GOLDEN_PLAINS, "ribs", BookwildModule.GOLDEN_PLAINS, "thorn_tree", BookwildModule.GOLDEN_PLAINS,
        "lava_crack", BookwildModule.BLACK_SPIRES, "magma_crack", BookwildModule.BLACK_SPIRES, "lava_pool", BookwildModule.BLACK_SPIRES,
        "frozen_pool", BookwildModule.BLANK_PAGE, "ice_clump", BookwildModule.BLANK_PAGE, "dead_tree", BookwildModule.INK_FEN, "giant_mushroom", BookwildModule.INK_FEN));

    @Override
    public void runTest(ClientGameTestContext context) {
        String wanted = System.getProperty("spellbeasts.beast", "").split(":")[0];
        if (!wanted.equals("bookwild_looks") && !wanted.equals("bookwild_plants") && !wanted.equals("bookwild_new_plants") && !wanted.equals("bookwild_landmarks") && !wanted.equals("bookwild_oil")) {
            return;
        }
        context.runOnClient(client -> {
            client.options.renderDistance().set(BookwildPictures.RENDER_DISTANCE);
            client.options.simulationDistance().set(5);
            client.options.vignette().set(false);
            client.gui.hud.toggle();
        });
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(state -> {
            state.setSeed("paper");
            state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
        }).create()) {
            world.getServer().runCommand("gamerule send_command_feedback false");
            if (wanted.equals("bookwild_plants")) {
                plants(context, world);
                return;
            }
            if (wanted.equals("bookwild_new_plants")) {
                newPlants(context, world);
                return;
            }
            if (wanted.equals("bookwild_oil")) {
                oil(context, world);
                return;
            }
            if (wanted.equals("bookwild_landmarks")) {
                landmarks(context, world);
                shore(context, world);
                brambles(context, world);
                return;
            }
            for (ResourceKey<Biome> biome : BIOMES) {
                BlockPos middle = world.getServer().computeOnServer(server -> BookwildTour.middleOf(server.getLevel(BookwildModule.DIMENSION), biome));
                for (int turn = 0; turn < 360; turn += 90) {
                    String name = "look_" + biome.identifier().getPath() + "_" + turn;
                    BookwildPictures.look(world, middle.getX() + 0.5, middle.getY() + (turn % 180 == 0 ? 0.5 : 24), middle.getZ() + 0.5, turn + 20, turn % 180 == 0 ? 0 : 22);
                    BookwildPictures.shoot(context, world, name);
                }
            }
        }
    }

    /** One of each landmark, put down on the first spot near the middle of its biome that can hold it. */
    private static void landmarks(ClientGameTestContext context, TestSingleplayerContext world) {
        LANDMARKS.forEach((name, biome) -> {
            // To take the picture of one only: -Pbeast=bookwild_landmarks:ribs
            String wanted = System.getProperty("spellbeasts.beast", "");
            if (wanted.contains(":") && !wanted.endsWith(":" + name)) {
                return;
            }
            BlockPos spot = world.getServer().computeOnServer(server -> {
                ServerLevel wild = server.getLevel(BookwildModule.DIMENSION);
                Feature feature = wild.registryAccess().lookupOrThrow(Registries.FEATURE).getValueOrThrow(ResourceKey.create(Registries.FEATURE, Spellbeasts.id(name)));
                if (feature instanceof LandmarkFeature landmark) {
                    // Wherever it fits, even if there is one nearby.
                    feature = new LandmarkFeature(landmark.kind(), 0);
                }
                BlockPos middle = BookwildTour.middleOf(wild, biome);
                for (BlockPos pos : BlockPos.spiralAround(BlockPos.ZERO, 16, Direction.EAST, Direction.SOUTH)) {
                    int x = middle.getX() + pos.getX() * 5, z = middle.getZ() + pos.getZ() * 5;
                    BlockPos at = new BlockPos(x, wild.getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 1, z);
                    boolean isClear = wild.getBiome(at).is(biome) && BlockPos.betweenClosedStream(at.offset(-3, 1, -13), at.offset(3, 7, 3)).allMatch(wild::isEmptyBlock);
                    // Flat enough to see the whole of it.
                    isClear &= BlockPos.betweenClosedStream(at.offset(-6, 0, -9), at.offset(6, 0, 7)).allMatch(p -> Math.abs(wild.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()) + 1 - at.getY()) <= 2);
                    if (name.equals("magma_crack")) {
                        // At the foot of a tall wall.
                        isClear = BlockPos.betweenClosedStream(at.offset(-2, 3, -15), at.offset(2, 10, -1)).allMatch(wild::isEmptyBlock)
                            && BlockPos.betweenClosedStream(at.offset(-2, 1, 3), at.offset(2, 14, 3)).allMatch(p -> wild.getBlockState(p).is(BookwildBlocks.PRESSED_PAPER));
                    }
                    if (name.equals("cracked_earth")) {
                        // It looks for a level spot of its own.
                        isClear = wild.getBiome(at).is(biome);
                    }
                    if (isClear && feature.place(wild, wild.getChunkSource().getGenerator(), RandomSource.create(7), at)) {
                        return name.equals("cracked_earth") ? deepest(wild, at).map(p -> {
                            BlockPos top = p;
                            while (!wild.getBlockState(top).is(Blocks.AIR) || !wild.canSeeSky(top) || wild.getBlockState(top.east()).canOcclude() || wild.getBlockState(top.west()).canOcclude()) {
                                top = top.above();
                            }
                            return top;
                        }).orElse(at) : at;
                    }
                }
                return middle;
            });
            long points = world.getServer().computeOnServer(server -> BlockPos.betweenClosedStream(spot.offset(-6, -2, -6), spot.offset(6, 12, 6)).filter(p -> server.getLevel(BookwildModule.DIMENSION).getBlockState(p).is(CaveBlocks.BLACK_SPIKE)).count());
            LoggerFactory.getLogger("looks").info("{} at {}, {} points", name, spot, points);
            world.getServer().runCommand("kill @e[type=!player]");
            int back = name.endsWith("giant") ? 24 : name.equals("magma_crack") ? 14 : name.equals("lava_crack") || name.equals("cracked_earth") ? 7 : 11;
            int up = name.equals("magma_crack") ? 8 : name.endsWith("giant") || name.equals("lava_crack") || name.equals("cracked_earth") ? 5 : 4;
            int down = name.equals("magma_crack") ? -8 : name.endsWith("giant") ? 0 : name.equals("lava_crack") ? 38 : name.equals("cracked_earth") ? 30 : 20;
            // Plants and trees around it may hide the ravine, so look down on it from higher up.
            BookwildPictures.look(world, spot.getX() + 0.5, name.equals("cracked_earth") ? 62 : spot.getY() + up, spot.getZ() - back, 0, name.equals("cracked_earth") ? 48 : down);
            BookwildPictures.shoot(context, world, "landmark_" + name);
            if (name.equals("cracked_earth")) {
                BookwildPictures.look(world, spot.getX() + 0.5, 68, spot.getZ(), 0, 90);
                BookwildPictures.shoot(context, world, "landmark_cracked_earth_above");
                BlockPos bottom = world.getServer().computeOnServer(server -> deepest(server.getLevel(BookwildModule.DIMENSION), spot).orElse(spot));
                LoggerFactory.getLogger("looks").info("its bottom is at {}", bottom);
                for (int turn = 0; turn < 360; turn += 90) {
                    BookwildPictures.look(world, bottom.getX() + 0.5, bottom.getY() + 2.5, bottom.getZ() + 0.5, turn, 32);
                    BookwildPictures.shoot(context, world, "landmark_cracked_earth_inside_" + turn);
                }
            }
            if (name.equals("ribs") || name.endsWith("tree")) {
                if (name.equals("thorn_tree")) {
                    BookwildPictures.look(world, spot.getX() - 1.9, spot.getY() + 0.2, spot.getZ() - 1.4, -45, 0);
                    BookwildPictures.shoot(context, world, "landmark_thorn_tree_bark");
                }
                BookwildPictures.look(world, spot.getX() - (name.equals("thorn_tree") ? 4.5 : 8.5), spot.getY() + 2, spot.getZ() - (name.equals("thorn_tree") ? 4 : 8), -45, 0);
                BookwildPictures.shoot(context, world, "landmark_" + name + "_near");
            }
        });
    }

    /** The lowest place to stand in the red earth around here. */
    private static Optional<BlockPos> deepest(ServerLevel wild, BlockPos around) {
        return BlockPos.betweenClosedStream(around.offset(-26, -12, -26), around.offset(26, 4, 26))
            .filter(p -> wild.isEmptyBlock(p) && wild.isEmptyBlock(p.above()) && wild.getBlockState(p.below()).is(Blocks.MAGMA_BLOCK))
            .map(BlockPos::immutable).min(Comparator.comparingInt(BlockPos::getY));
    }

    /** The beach of a black lake, from standing on its mud and looking along it to both sides. */
    private static void shore(ClientGameTestContext context, TestSingleplayerContext world) {
        BlockPos spot = world.getServer().computeOnServer(server -> {
            ServerLevel wild = server.getLevel(BookwildModule.DIMENSION);
            BlockPos middle = BookwildTour.middleOf(wild, BookwildModule.INK_FEN), best = middle;
            long most = 0;
            for (BlockPos pos : BlockPos.spiralAround(BlockPos.ZERO, 20, Direction.EAST, Direction.SOUTH)) {
                int x = middle.getX() + pos.getX() * 3, z = middle.getZ() + pos.getZ() * 3;
                BlockPos at = new BlockPos(x, wild.getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
                if (!wild.getBlockState(at).is(Blocks.MUD) || !wild.isEmptyBlock(at.above(2))) {
                    continue;
                }
                long mud = BlockPos.betweenClosedStream(at.offset(-8, -1, -8), at.offset(8, 1, 8)).filter(p -> wild.getBlockState(p).is(Blocks.MUD) && !wild.getBlockState(p.above()).canOcclude()).count();
                if (mud > most) {
                    most = mud;
                    best = at.above();
                }
            }
            return best;
        });
        for (int turn = 0; turn < 360; turn += 90) {
            BookwildPictures.look(world, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, turn, 12);
            BookwildPictures.shoot(context, world, "landmark_shore_" + turn);
        }
    }

    /** A group of brambles as the land grows them. */
    private static void brambles(ClientGameTestContext context, TestSingleplayerContext world) {
        BlockPos spot = world.getServer().computeOnServer(server -> {
            ServerLevel wild = server.getLevel(BookwildModule.DIMENSION);
            BlockPos middle = BookwildTour.middleOf(wild, BookwildModule.GOLDEN_PLAINS), best = middle;
            long most = 0;
            for (BlockPos pos : BlockPos.spiralAround(BlockPos.ZERO, 14, Direction.EAST, Direction.SOUTH)) {
                int x = middle.getX() + pos.getX() * 4, z = middle.getZ() + pos.getZ() * 4;
                BlockPos at = new BlockPos(x, wild.getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 1, z);
                long here = BlockPos.betweenClosedStream(at.offset(-4, -1, -4), at.offset(4, 1, 4)).filter(p -> wild.getBlockState(p).is(BookwildBlocks.BRAMBLE)).count();
                if (here > most && BlockPos.betweenClosedStream(at.offset(-2, 2, -7), at.offset(2, 5, 2)).allMatch(wild::isEmptyBlock)) {
                    most = here;
                    best = at;
                }
            }
            return best;
        });
        BookwildPictures.look(world, spot.getX() + 0.5, spot.getY() + 0.9, spot.getZ() - 4.5, 0, 20);
        BookwildPictures.shoot(context, world, "landmark_brambles");
    }

    /** What you see under the oil: one fish right in front of you, and one that is too far away. */
    private static void oil(ClientGameTestContext context, TestSingleplayerContext world) {
        BlockPos lake = world.getServer().computeOnServer(server -> {
            ServerLevel wild = server.getLevel(BookwildModule.DIMENSION);
            BlockPos middle = BookwildTour.middleOf(wild, BookwildModule.INK_FEN);
            for (BlockPos pos : BlockPos.spiralAround(middle.atY(36), 40, Direction.EAST, Direction.SOUTH)) {
                if (BlockPos.betweenClosedStream(pos.offset(-1, 0, 0), pos.offset(1, 2, 7)).allMatch(p -> wild.getBlockState(p).is(BookwildBlocks.INK))) {
                    return pos.immutable();
                }
            }
            return middle;
        });
        BookwildPictures.look(world, lake.getX() + 0.5, lake.getY(), lake.getZ() + 0.5, 0, 0);
        // Spectators see right through it.
        world.getServer().runCommand("gamemode creative @a");
        for (String fish : new String[] {"~0.5 ~1.3 ~1.8", "~-0.5 ~1.3 ~4.5"}) {
            world.getServer().runCommand("execute as @a at @s run summon salmon " + fish + " {NoAI:1b,Rotation:[90f,0f]}");
        }
        BookwildPictures.shoot(context, world, "landmark_under_oil");
    }

    /** The four hurting plants side by side on the moss of the white grove. */
    private static void plants(ClientGameTestContext context, TestSingleplayerContext world) {
        BlockPos middle = world.getServer().computeOnServer(server -> {
            ServerLevel wild = server.getLevel(BookwildModule.DIMENSION);
            BlockPos pos = BookwildTour.middleOf(wild, BookwildModule.BLANK_PAGE);
            BlockPos.betweenClosed(pos.offset(-4, 0, -1), pos.offset(4, 4, 6)).forEach(p -> wild.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState()));
            BlockPos.betweenClosed(pos.offset(-4, -1, -1), pos.offset(4, -1, 6)).forEach(p -> wild.setBlockAndUpdate(p, BookwildBlocks.CRIMSON_MOSS.defaultBlockState()));
            wild.setBlockAndUpdate(pos.offset(1, 0, 3), BookwildBlocks.EMBER_BLOOM.defaultBlockState());
            for (int i = 1; i <= 3; i++) {
                wild.setBlockAndUpdate(pos.offset(3 - 2 * i, 0, 5), BookwildBlocks.POISON_CAP.defaultBlockState().setValue(PoisonCapBlock.MUSHROOMS, i));
            }
            wild.setBlockAndUpdate(pos.offset(-1, 0, 3), BookwildBlocks.BRAMBLE.defaultBlockState());
            wild.setBlockAndUpdate(pos.offset(2, 0, 3), BookwildBlocks.FIRECAP.defaultBlockState());
            return pos;
        });
        BookwildPictures.look(world, middle.getX() + 0.5, middle.getY(), middle.getZ() + 0.5, 0, 22);
        BookwildPictures.shoot(context, world, "look_plants");
        world.getServer().runOnServer(server -> server.getLevel(BookwildModule.DIMENSION).removeBlock(middle.offset(-1, 0, 3), false));
        BookwildPictures.look(world, middle.getX() - 0.5, middle.getY() - 0.8, middle.getZ() + 2.9, 0, 15);
        BookwildPictures.shoot(context, world, "poison_caps");
        // The magma of the firecap drips.
        for (int i = 0; i < 42; i++) {
            BookwildPictures.look(world, middle.getX() + 2.5, middle.getY() - 0.9, middle.getZ() + 2.0, 0, 10);
            BookwildPictures.shoot(context, world, "firecap_" + i);
        }
        // And where they grow by themselves.
        BlockPos grown = where(world, BookwildModule.PAPER_FOREST, BookwildBlocks.FIRECAP);
        BookwildPictures.look(world, grown.getX() + 0.5, grown.getY() + 0.6, grown.getZ() - 2.5, 0, 20);
        BookwildPictures.shoot(context, world, "firecap_forest");
    }

    /** In the middle of the thickest group of this plant, as the land grew it, with room to look at it from the north. */
    private static BlockPos where(TestSingleplayerContext world, ResourceKey<Biome> biome, Block plant) {
        return world.getServer().computeOnServer(server -> {
            ServerLevel wild = server.getLevel(BookwildModule.DIMENSION);
            BlockPos middle = BookwildTour.middleOf(wild, biome), best = middle;
            int most = 0;
            for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-60, -6, -60), middle.offset(60, 8, 60))) {
                if (wild.getBlockState(pos).is(plant)) {
                    int near = (int) BlockPos.betweenClosedStream(pos.offset(-5, -2, 0), pos.offset(5, 2, 8)).filter(p -> wild.getBlockState(p).is(plant)).count();
                    if (near > most && BlockPos.betweenClosedStream(pos.offset(0, 1, -4), pos.offset(0, 2, -1)).allMatch(wild::isEmptyBlock)) {
                        most = near;
                        best = pos.immutable();
                    }
                }
            }
            return best;
        });
    }

    /** The two plants that don't hurt but give you away: as they grow, and somebody who walks right through one. */
    private static void newPlants(ClientGameTestContext context, TestSingleplayerContext world) {
        for (Block plant : List.of(BookwildBlocks.SNOW_PUFF, BookwildBlocks.RATTLE_POD)) {
            String name = BuiltInRegistries.BLOCK.getKey(plant).getPath();
            BlockPos grown = where(world, plant == BookwildBlocks.SNOW_PUFF ? BookwildModule.BLANK_PAGE : BookwildModule.GOLDEN_PLAINS, plant);
            BookwildPictures.look(world, grown.getX() + 0.5, grown.getY() + 0.6, grown.getZ() - 2.5, 0, 20);
            BookwildPictures.shoot(context, world, name + "_group");
            BookwildPictures.look(world, grown.getX() + 0.5, grown.getY() - 0.7, grown.getZ() - 0.9, 0, 30);
            BookwildPictures.shoot(context, world, name + "_near");
            // Level ground in front of it, to walk on.
            world.getServer().runOnServer(server -> {
                ServerLevel wild = server.getLevel(BookwildModule.DIMENSION);
                BlockState ground = wild.getBlockState(grown.below());
                for (BlockPos pos : BlockPos.betweenClosed(grown.offset(-1, -1, -5), grown.offset(1, 2, -1))) {
                    wild.setBlockAndUpdate(pos, pos.getY() < grown.getY() ? ground : Blocks.AIR.defaultBlockState());
                }
            });
            BookwildPictures.look(world, grown.getX() + 0.5, grown.getY(), grown.getZ() - 4, 0, 30);
            world.getServer().runCommand("gamemode survival @a");
            context.waitTicks(20);
            context.getInput().holdKey(options -> options.keyUp);
            for (int i = 0; i < 36; i++) {
                if (i == 6) {
                    context.getInput().releaseKey(options -> options.keyUp);
                }
                context.waitTicks(2);
                context.takeScreenshot(TestScreenshotOptions.of(String.format(Locale.ROOT, "%s_walk_%02d", name, i)).disableCounterPrefix());
            }
            BookwildPictures.look(world, grown.getX() + 0.5, grown.getY() - 0.7, grown.getZ() - 0.9, 0, 30);
            context.waitTicks(60);
            BookwildPictures.shoot(context, world, name + "_after");
            if (plant == BookwildBlocks.RATTLE_POD) {
                world.getServer().runOnServer(server -> server.getLevel(BookwildModule.DIMENSION).setBlockAndUpdate(grown, plant.defaultBlockState().setValue(RattlePodBlock.SHAKING, true)));
                for (int i = 0; i < 12; i++) {
                    context.waitTicks(1);
                    context.takeScreenshot(TestScreenshotOptions.of(String.format(Locale.ROOT, "%s_shake_%02d", name, i)).disableCounterPrefix());
                }
            }
        }
    }
}
