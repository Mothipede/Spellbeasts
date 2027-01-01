package dev.spellbeasts.test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Looks at the colosseum and the Rune Wilds with every shader pack in a folder. "-Pbeast=shader_packs -Pshaders=folder", where the folder has
 * Iris and Sodium in "mods" and the packs as zips in "packs". "-Ppack=bsl" takes only packs with that in their name, and "-Ppack=off" none.
 * It also shows the hand in front of the sky, and the evening of the Overworld to compare with.
 * Iris isn't needed to build the mod, so it is only used by name here.
 */
public final class ShaderPackPictures implements FabricClientGameTest {
    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!System.getProperty("spellbeasts.beast", "").equals("shader_packs")) {
            return;
        }
        this.context = context;
        context.runOnClient(client -> {
            client.options.renderDistance().set(12);
            client.options.fov().set(75);
            if (!client.gui.hud.isHidden()) {
                client.gui.hud.toggle();
            }
        });
        String only = System.getProperty("spellbeasts.pack", "");
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create(); Stream<Path> files = Files.list(Path.of(System.getProperty("spellbeasts.shaders"), "packs"))) {
            world = singleplayer;
            world.getServer().runCommand("gamerule send_command_feedback false");
            world.getServer().runCommand("gamemode spectator @a");
            List<Path> packs = files.filter(file -> file.getFileName().toString().toLowerCase(Locale.ROOT).contains(only)).sorted().toList();
            if (packs.isEmpty()) {
                look("off");
            }
            for (Path pack : packs) {
                String name = pack.getFileName().toString();
                System.out.println("SHADER PACK " + name);
                context.runOnClient(client -> use(pack));
                String shortName = name.replaceAll("[^A-Za-z].*", "").toLowerCase(Locale.ROOT);
                look(shortName);
                if (pack.equals(packs.getFirst())) {
                    lookAtHand(shortName);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void use(Path pack) {
        try {
            Path folder = Files.createDirectories(FabricLoader.getInstance().getGameDir().resolve("shaderpacks"));
            Files.copy(pack, folder.resolve(pack.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            Class<?> iris = Class.forName("net.irisshaders.iris.Iris");
            Object config = iris.getMethod("getIrisConfig").invoke(null);
            config.getClass().getMethod("setShaderPackName", String.class).invoke(config, pack.getFileName().toString());
            config.getClass().getMethod("setShadersEnabled", boolean.class).invoke(config, true);
            config.getClass().getMethod("save").invoke(config);
            iris.getMethod("reload").invoke(null);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Is Iris in the folder \"mods\"?", e);
        }
    }

    private void look(String pack) {
        // Not arriving first, or the far side of the arena isn't there yet.
        for (String place : List.of("behind", "arriving")) {
            world.getServer().runCommand("execute in spellbeasts:colosseum run tp @p " + switch (place) {
                case "arriving" -> "0.5 80 75.5 facing -1.5 98 40.5";
                default -> "0.5 80 -13.5 facing 0.5 98 20.5";
            });
            shoot(pack + "_colosseum_" + place);
        }
        // To compare with, the evening of the normal world and the shaded side of a wall.
        world.getServer().runCommand("time set 11800");
        world.getServer().runCommand("execute in overworld run tp @p 14.5 -58 4.5 100 -5");
        context.waitTicks(20);
        world.getServer().runCommand("execute in overworld run fill 2 -60 -4 2 -52 4 smooth_sandstone");
        shoot(pack + "_overworld");
        for (String place : List.of("red_forest", "golden_plains")) {
            world.getServer().runCommand("execute as @a at @s run spellbeasts rune_wilds " + place);
            shoot(pack + "_" + place);
        }
    }

    /** The hand must stay in front of the sky. */
    private void lookAtHand(String pack) {
        world.getServer().runCommand("execute in spellbeasts:colosseum run tp @p 0.5 78 75.5 facing -1.5 98 40.5");
        world.getServer().runCommand("gamemode creative @a");
        world.getServer().runCommand("item replace entity @a weapon.mainhand with diamond_sword");
        context.runOnClient(client -> client.gui.hud.toggle());
        shoot(pack + "_colosseum_hand");
        context.runOnClient(client -> client.gui.hud.toggle());
        world.getServer().runCommand("gamemode spectator @a");
    }

    private void shoot(String name) {
        context.waitTicks(30);
        world.getConnection().waitForChunksRender(false, 20 * 60);
        context.waitTicks(10);
        Path file = context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1280, 720));
        try {
            Files.copy(file, Files.createDirectories(Path.of(System.getProperty("spellbeasts.pictures"))).resolve("shaders_" + name + ".png"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
