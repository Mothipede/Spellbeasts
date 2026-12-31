package dev.spellbeasts.colosseum;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.world.entity.player.ChatVisiblity;

/** Looks at the colosseum from all sides. Only with "-Pbeast=colosseum". */
public final class ColosseumPictures implements FabricClientGameTest {
    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!System.getProperty("spellbeasts.beast", "").equals("colosseum")) {
            return;
        }
        this.context = context;
        context.runOnClient(client -> {
            client.options.renderDistance().set(14);
            client.options.fov().set(75);
            client.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            if (!client.gui.hud.isHidden()) {
                client.gui.hud.toggle();
            }
        });
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            world = singleplayer;
            world.getServer().runCommand("gamemode spectator @a");
            world.getServer().runCommand("execute as @a at @s run spellbeasts colosseum");
            context.waitTicks(100);
            look("entrance", 0, 1.6, 75, 0, 11, 40);
            look("gate", 0, 1.6, 41, 0, 14, -44);
            look("middle_north", 0, 1.6, 6, 0, 14, -44);
            look("middle_east", 0, 1.6, 0, 44, 10, 16);
            look("middle_west", 0, 1.6, 0, -44, 12, 4);
            look("walk", -24, 1.6, -42, 10, 5, -48);
            look("floor", 0, 44, 52, 0, 0, -8);
            look("outside", 60, 34, 78, 0, 2, 0);
            look("below", -80, -30, 50, 0, 4, 0);
            look("outside_north", -60, 18, -90, 0, 12, 0);
        }
    }

    /** From one point to another, both counted from the middle of the arena's floor. */
    private void look(String name, double x, double y, double z, double toX, double toY, double toZ) {
        double up = ColosseumModule.FLOOR;
        world.getServer().runCommand(String.format(Locale.ROOT, "execute in spellbeasts:colosseum run tp @p %.2f %.2f %.2f facing %.2f %.2f %.2f",
            x + 0.5, up + y - 1.62, z + 0.5, toX + 0.5, up + toY, toZ + 0.5));
        context.waitTicks(8);
        world.getConnection().waitForChunksRender(false, 20 * 30);
        context.waitTicks(4);
        Path file = context.takeScreenshot(TestScreenshotOptions.of("colosseum_" + name).disableCounterPrefix().withSize(1920, 1080));
        try {
            Path folder = Files.createDirectories(Path.of(System.getProperty("spellbeasts.pictures")));
            Files.copy(file, folder.resolve("colosseum_" + name + ".png"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
