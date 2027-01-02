package dev.spellbeasts.test.bookwild;

import dev.spellbeasts.bookwild.CaveSpores;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.server.level.ServerPlayer;

/**
 * The meter and the green view in the caves, from clean air to an empty meter, and then beside a torch. Runs with -Pbeast=toxic_air.
 * "-Pbeast=toxic_film" films it in real time, about three pictures a second, until the meter is
 * empty. "-Pbeast=toxic_film_torch" goes on from there beside a torch.
 * "-Pbeast=toxic_film_choke" shows how someone in full Protection V dies of it. They are apart because a run may only take 6 minutes.
 */
public class ToxicAirPictures implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        boolean isFilm = System.getProperty("spellbeasts.beast", "").startsWith("toxic_film");
        if (!isFilm && !System.getProperty("spellbeasts.beast", "").equals("toxic_air")) {
            return;
        }
        context.runOnClient(client -> {
            client.options.renderDistance().set(BookwildPictures.RENDER_DISTANCE);
            client.options.guiScale().set(isFilm ? 2 : 3);
            if (client.gui.hud.isHidden()) {
                client.gui.hud.toggle();
            }
        });
        // The meter and the hotbar are only right if the window is as big as the picture.
        context.getInput().resizeWindow(isFilm ? 960 : 1280, isFilm ? 540 : 720);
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
            if (isFilm) {
                if (System.getProperty("spellbeasts.beast", "").equals("toxic_film_choke")) {
                    world.getServer().runCommand("gamerule spawn_mobs false");
                    world.getServer().runCommand("difficulty normal");
                    for (String piece : new String[] {"head with netherite_helmet", "chest with netherite_chestplate", "legs with netherite_leggings", "feet with netherite_boots"}) {
                        world.getServer().runCommand("item replace entity @a armor." + piece + "[enchantments={protection:5}]");
                    }
                    breathed(context, world, CaveSpores.HARMLESS - 6);
                    film(context, 84, 97);
                    return;
                }
                if (!System.getProperty("spellbeasts.beast", "").equals("toxic_film_torch")) {
                    film(context, 0, 96);
                    return;
                }
                breathed(context, world, CaveSpores.HARMLESS);
                world.getServer().runCommand("execute as @a at @s run setblock ^ ^ ^2 torch");
                film(context, 96, 130);
                return;
            }
            for (int seconds : new int[] {20, 50, 89}) {
                breathed(context, world, seconds);
                shoot(context, "toxic_air_" + seconds);
            }
            world.getServer().runCommand("execute as @a at @s run setblock ~ ~ ~ torch");
            context.waitTicks(260);
            shoot(context, "toxic_air_torch");
        }
    }

    private static void film(ClientGameTestContext context, int from, int to) {
        for (int i = from * 5; i < to * 5; i++) {
            context.waitTicks(4);
            shoot(context, String.format(Locale.ROOT, "toxic_film_%04d", i));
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
