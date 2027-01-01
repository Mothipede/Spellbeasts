package dev.spellbeasts.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;

/** The same place on an ordinary night and on a cursed one, at nightfall and at midnight. Only with "-Pbeast=nights". */
public final class NightPictures implements FabricClientGameTest {
    private static final int NIGHTFALL = 13100;
    private static final int MIDNIGHT = 18000;
    /** Longer than the sky takes to change its colour. */
    private static final int UNTIL_THE_SKY_HAS_CHANGED = 130;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Gallery.isAskedFor("nights")) {
            return;
        }
        context.runOnClient(client -> client.gui.hud.toggle());
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(state -> {
            state.setSeed("tryout");
            state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
        }).create()) {
            world.getServer().runCommand("gamerule send_command_feedback false");
            world.getServer().runCommand("gamerule advance_time false");
            world.getServer().runCommand("gamerule spawn_mobs false");
            world.getConnection().waitForChunksRender();
            // Westwards, where the sun has gone down.
            world.getServer().runCommand("execute as @a at @s run tp @s ~ ~8 ~ 90 2");
            shootBothHours(context, world, "ordinary");
            world.getServer().runCommand("execute as @a run spellbeasts cursednight");
            shootBothHours(context, world, "cursed");
        }
    }

    private static void shootBothHours(ClientGameTestContext context, TestSingleplayerContext world, String night) {
        shoot(context, world, NIGHTFALL, night + "_nightfall");
        shoot(context, world, MIDNIGHT, night + "_midnight");
    }

    private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, int time, String name) {
        world.getServer().runCommand("time set " + time);
        context.waitTicks(UNTIL_THE_SKY_HAS_CHANGED);
        context.takeScreenshot(name);
    }
}
