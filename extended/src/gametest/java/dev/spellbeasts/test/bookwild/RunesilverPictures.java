package dev.spellbeasts.test.bookwild;

import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

/** Runesilver armor from all sides, by day and night, on stands and on a mob. {@code -Pbeast=runesilver} runs only this. */
public final class RunesilverPictures implements FabricClientGameTest {
    private static final String WORN = "head:{id:'spellbeasts:runesilver_helmet'},chest:{id:'spellbeasts:runesilver_chestplate'},"
            + "legs:{id:'spellbeasts:runesilver_leggings'},feet:{id:'spellbeasts:runesilver_boots'}";
    private static final String SWORD = ",mainhand:{id:'spellbeasts:runesilver_sword'}";
    private static final String FIGHTING = "Pose:{RightArm:[-70f,20f,0f],LeftArm:[-20f,0f,-15f],RightLeg:[20f,0f,3f],LeftLeg:[-20f,0f,-3f],Head:[5f,-10f,0f]},";

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !List.of(only.split(",")).contains("runesilver")) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            context.runOnClient(client -> client.gui.hud.toggle());
            for (String command : new String[] {"gamerule minecraft:spawn_mobs false", "gamerule minecraft:send_command_feedback false", "time set 2000",
                    "fill -8 -61 0 8 -61 12 minecraft:polished_deepslate", "fill -8 -60 10 8 -53 10 minecraft:dark_oak_planks", "gamemode spectator @p"}) {
                world.getServer().runCommand(command);
            }
            stand(world, -3, 180, "", SWORD);
            stand(world, -1, 215, FIGHTING, SWORD);
            stand(world, 1, 90, "", "");
            stand(world, 3, 0, "", "");
            world.getServer().runCommand("summon zombie 5 -60 5 {NoAI:1b,Silent:1b,Rotation:[160f,0f],equipment:{" + WORN + SWORD + "}}");
            look(context, world, "all", 0.5, -60.2, 0.6, 0, 1);
            look(context, world, "front", -2, -60.2, 2.7, 0, 3);
            look(context, world, "back", 2, -60.2, 2.7, 0, 3);
            world.getServer().runCommand("time set 18000");
            look(context, world, "night", -2, -60.2, 2.7, 0, 3);
        }
    }

    private static void stand(TestSingleplayerContext world, int x, int turned, String pose, String held) {
        world.getServer().runCommand("summon armor_stand " + x + " -60 5 {ShowArms:1b,NoBasePlate:1b," + pose + "Rotation:[" + turned + "f,0f],equipment:{" + WORN + held + "}}");
    }

    private static void look(ClientGameTestContext context, TestSingleplayerContext world, String name, double x, double y, double z, int yaw, int pitch) {
        world.getServer().runCommand("tp @p " + x + " " + y + " " + z + " " + yaw + " " + pitch);
        world.getConnection().waitForClientboundPackets();
        context.waitTicks(30);
        context.takeScreenshot(TestScreenshotOptions.of("runesilver_" + name).disableCounterPrefix().withSize(1600, 900));
    }
}
