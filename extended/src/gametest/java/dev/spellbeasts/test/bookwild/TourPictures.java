package dev.spellbeasts.test.bookwild;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bookwild.BookwildTour;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;

/** Every stop of {@code /spellbeasts bookwild <place>} as a player sees it on arrival, then all blocks of the mod in rows. Only with "-Pbeast=bookwild_tour". */
public class TourPictures implements FabricClientGameTest {
    private static final int ROW = 12;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!System.getProperty("spellbeasts.beast", "").equals("bookwild_tour")) {
            return;
        }
        context.runOnClient(client -> {
            client.options.renderDistance().set(BookwildPictures.RENDER_DISTANCE);
            if (!client.gui.hud.isHidden()) {
                client.gui.hud.toggle();
            }
        });
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(state -> {
            state.setSeed("tryout");
            state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
        }).create()) {
            world.getServer().runCommand("gamerule send_command_feedback false");
            for (BookwildTour stop : BookwildTour.values()) {
                String name = stop.name().toLowerCase(Locale.ROOT);
                world.getServer().runCommand("execute as @a at @s run spellbeasts bookwild " + name);
                context.waitTicks(100);
                System.out.println("TOUR " + name + " " + world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst().position()));
                BookwildPictures.shoot(context, world, "tour_" + name);
            }
            world.getServer().runCommand("execute as @a at @s run spellbeasts bookwild");
            context.waitTicks(60);
            List<Block> blocks = BuiltInRegistries.BLOCK.stream().filter(block -> BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(Spellbeasts.MOD_ID) && !(block instanceof LiquidBlock)).toList();
            BlockPos corner = world.getServer().computeOnServer(server -> layOut(server.getPlayerList().getPlayers().getFirst(), blocks));
            world.getServer().runCommand("gamemode spectator @a");
            for (int i = 0; i * 2 * ROW < blocks.size(); i++) {
                world.getServer().runCommand(String.format(Locale.ROOT, "tp @a %d %d %d 0 35", corner.getX() + ROW, corner.getY() + 6, corner.getZ() + i * 6 - 9));
                context.waitTicks(40);
                BookwildPictures.shoot(context, world, "blocks_" + i);
            }
        }
    }

    /** Rows of blocks on a floor high in the air, three blocks between the rows. */
    private static BlockPos layOut(ServerPlayer player, List<Block> blocks) {
        ServerLevel level = player.level();
        System.out.println("TOUR home again in " + level.dimension().identifier());
        BlockPos corner = player.blockPosition().atY(200);
        BlockPos.betweenClosed(corner.offset(-2, -1, -8), corner.offset(2 * ROW + 2, -1, 3 * blocks.size() / ROW + 6))
            .forEach(pos -> level.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS));
        for (int i = 0; i < blocks.size(); i++) {
            BlockPos pos = corner.offset(2 * (ROW - 1 - i % ROW) + 1, 0, 3 * (i / ROW));
            level.setBlock(pos, blocks.get(i).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            System.out.println("TOUR row " + i / ROW + " place " + i % ROW + " " + BuiltInRegistries.BLOCK.getKey(blocks.get(i)).getPath());
        }
        return corner;
    }
}
