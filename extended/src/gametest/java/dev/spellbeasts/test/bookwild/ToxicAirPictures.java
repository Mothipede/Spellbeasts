package dev.spellbeasts.test.bookwild;

import dev.spellbeasts.bookwild.CaveSpores;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.server.level.ServerPlayer;

/** The meter and the green view in the caves, from clean air to an empty meter, and then beside a torch. Runs with -Pbeast=toxic_air. */
public class ToxicAirPictures implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        if (!System.getProperty("spellbeasts.beast", "").equals("toxic_air")) {
            return;
        }
        context.runOnClient(client -> {
            client.options.renderDistance().set(BookwildPictures.RENDER_DISTANCE);
            client.options.guiScale().set(3);
            if (client.gui.hud.isHidden()) {
                client.gui.hud.toggle();
            }
        });
        // The meter and the hotbar are only right if the window is as big as the picture.
        context.getInput().resizeWindow(1280, 720);
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(state -> {
            state.setSeed("paper");
            state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
        }).create()) {
            world.getServer().runCommand("gamerule send_command_feedback false");
            world.getServer().runCommand("difficulty peaceful");
            world.getServer().runCommand("execute as @a at @s run spellbeasts rune_wilds caves");
            context.waitTicks(200);
            world.getServer().runCommand("execute as @a at @s run tp @s ~ ~ ~ ~180 0");
            world.getServer().runCommand("gamemode survival @a");
            for (int seconds : new int[] {20, 50, 89}) {
                breathed(context, world, seconds);
                shoot(context, "toxic_air_" + seconds);
            }
            world.getServer().runCommand("execute as @a at @s run setblock ~ ~ ~ torch");
            context.waitTicks(260);
            shoot(context, "toxic_air_torch");
        }
    }

    private static void shoot(ClientGameTestContext context, String name) {
        context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix());
    }

    /** Long enough for the view to turn as green as it gets. */
    private static void breathed(ClientGameTestContext context, TestSingleplayerContext world, int seconds) {
        for (int i = 0; i < 6; i++) {
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                CaveSpores.setBreathed(player, seconds);
            });
            context.waitTicks(20);
        }
    }
}
