package dev.spellbeasts.test.bookwild;

import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.BookwildModule;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;

/** Four views from the middle of each biome of the Bookwild, from the ground and from above. Only with "-Pbeast=bookwild_looks", or "bookwild_plants" for the hurting plants up close. */
public class BookwildLooks implements FabricClientGameTest {
    private static final List<ResourceKey<Biome>> BIOMES = List.of(BookwildModule.PAPER_FOREST, BookwildModule.BLANK_PAGE, BookwildModule.BLACK_SPIRES, BookwildModule.INK_FEN,
        BookwildModule.GOLDEN_PLAINS, BookwildModule.SHELF_CLIFFS);

    @Override
    public void runTest(ClientGameTestContext context) {
        String wanted = System.getProperty("spellbeasts.beast", "");
        if (!wanted.equals("bookwild_looks") && !wanted.equals("bookwild_plants")) {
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
            for (ResourceKey<Biome> biome : BIOMES) {
                BlockPos middle = world.getServer().computeOnServer(server -> middleOf(server.getLevel(BookwildModule.DIMENSION), biome));
                for (int turn = 0; turn < 360; turn += 90) {
                    String name = "look_" + biome.identifier().getPath() + "_" + turn;
                    BookwildPictures.look(world, middle.getX() + 0.5, middle.getY() + (turn % 180 == 0 ? 0.5 : 24), middle.getZ() + 0.5, turn + 20, turn % 180 == 0 ? 0 : 22);
                    BookwildPictures.shoot(context, world, name);
                }
            }
        }
    }

    /** The three hurting plants side by side on the moss of the white grove. */
    private static void plants(ClientGameTestContext context, TestSingleplayerContext world) {
        BlockPos middle = world.getServer().computeOnServer(server -> {
            ServerLevel wild = server.getLevel(BookwildModule.DIMENSION);
            BlockPos pos = middleOf(wild, BookwildModule.BLANK_PAGE);
            BlockPos.betweenClosed(pos.offset(-4, 0, -1), pos.offset(4, 4, 6)).forEach(p -> wild.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState()));
            BlockPos.betweenClosed(pos.offset(-4, -1, -1), pos.offset(4, -1, 6)).forEach(p -> wild.setBlockAndUpdate(p, BookwildBlocks.CRIMSON_MOSS.defaultBlockState()));
            wild.setBlockAndUpdate(pos.offset(1, 0, 3), BookwildBlocks.EMBER_BLOOM.defaultBlockState());
            wild.setBlockAndUpdate(pos.offset(0, 0, 3), BookwildBlocks.POISON_CAP.defaultBlockState());
            wild.setBlockAndUpdate(pos.offset(-1, 0, 3), BookwildBlocks.BRAMBLE.defaultBlockState());
            return pos;
        });
        BookwildPictures.look(world, middle.getX() + 0.5, middle.getY(), middle.getZ() + 0.5, 0, 22);
        BookwildPictures.shoot(context, world, "look_plants");
    }

    /** On the ground of the nearest place that has this biome all around it. Asks the biome source, so it makes only one chunk. */
    private static BlockPos middleOf(ServerLevel wild, ResourceKey<Biome> biome) {
        var exact = wild.getChunkSource().getGenerator().getBiomeSource().createUncachedResolver(wild.getChunkSource().randomState());
        BlockPos best = BlockPos.ZERO;
        int most = -1;
        for (BlockPos pos : BlockPos.spiralAround(BlockPos.ZERO, 40, Direction.EAST, Direction.SOUTH)) {
            int same = 0;
            for (int i = 0; i < 24; i++) {
                double angle = i * Math.PI / 4, far = 16 * (1 + i / 8);
                int x = pos.getX() * 16 + (int) (Math.cos(angle) * far), z = pos.getZ() * 16 + (int) (Math.sin(angle) * far);
                same += exact.getNoiseBiome(QuartPos.fromBlock(x), 12, QuartPos.fromBlock(z)).is(biome) ? 1 : 0;
            }
            if (same > most && isOutside(wild, pos.getX() * 16, pos.getZ() * 16)) {
                most = same;
                best = new BlockPos(pos.getX() * 16, 0, pos.getZ() * 16);
            }
        }
        return best.atY(wild.getChunk(best).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, best.getX(), best.getZ()) + 1);
    }

    /** Not on a roof or in a room of a building, whose floors are none of these. */
    private static boolean isOutside(ServerLevel wild, int x, int z) {
        var chunk = wild.getChunk(x >> 4, z >> 4);
        var ground = chunk.getBlockState(new BlockPos(x, chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15), z));
        return ground.is(BookwildBlocks.PAPER_TURF) || ground.is(BookwildBlocks.CRIMSON_MOSS) || ground.is(BookwildBlocks.INK);
    }
}
