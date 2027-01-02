package dev.spellbeasts.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

/** Pictures of the runesilver shield: in the other hand, raised, held by others next to the game's own, and as an icon. {@code -Pbeast=runesilver_shield} runs only this. */
public final class ShieldPictures implements FabricClientGameTest {
    private static final String[] SHIELDS = {"minecraft:shield", "spellbeasts:runesilver_shield"};

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!System.getProperty("spellbeasts.beast", "").equals("runesilver_shield")) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            context.runOnClient(client -> client.options.fov().set(30));
            run(world, "gamerule minecraft:spawn_mobs false", "gamerule minecraft:send_command_feedback false", "gamerule minecraft:advance_time false", "time set 5000",
                "gamemode spectator @p", "fill -30 -61 -4 30 -61 14 minecraft:polished_deepslate", "fill -30 -60 9 30 -54 9 minecraft:deepslate_bricks");
            for (int i = 0; i < SHIELDS.length; i++) {
                String at = (2.4 - 1.6 * i) + " -60 4";
                run(world, "summon mannequin " + at + " {hide_description:1b,immovable:1b,Silent:1b,Rotation:[" + (225 + 17 * i) + "f,0f]}",
                    "execute positioned " + at + " run item replace entity @e[type=mannequin,distance=..0.5] weapon.offhand with " + SHIELDS[i]);
            }
            run(world, "tp @p 0 -60.5 -1.1 0 2");
            shoot(context, world, "held", 1800, 860);
            context.runOnClient(client -> {
                client.options.fov().set(70);
                if (client.gui.hud.isHidden()) {
                    client.gui.hud.toggle();
                }
            });
            run(world, "kill @e[type=!player]", "gamemode survival @p", "tp @p 0 -60 2 0 0");
            context.waitTicks(60);
            for (int i = 0; i < SHIELDS.length; i++) {
                run(world, "item replace entity @p weapon.offhand with " + SHIELDS[i], "item replace entity @p hotbar." + (i + 1) + " with " + SHIELDS[i]);
                shoot(context, world, "own_" + i, 1280, 720);
                context.getInput().holdKey(options -> options.keyUse);
                context.waitTicks(15);
                context.takeScreenshot(TestScreenshotOptions.of("runesilver_shield_raised_" + i).disableCounterPrefix().withSize(1280, 720));
                context.getInput().releaseKey(options -> options.keyUse);
            }
        }
    }

    private static void run(TestSingleplayerContext world, String... commands) {
        for (String command : commands) {
            world.getServer().runCommand(command);
        }
    }

    private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, String name, int width, int height) {
        world.getConnection().waitForClientboundPackets();
        context.waitTicks(25);
        context.takeScreenshot(TestScreenshotOptions.of("runesilver_shield_" + name).disableCounterPrefix().withSize(width, height));
    }
}
