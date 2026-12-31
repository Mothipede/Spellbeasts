package dev.spellbeasts.test.bookwild;

import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;

/** The same few views of the Bookwild every time, to compare how its land looks from one version to the next. Only with "-Pbeast=bookwild_looks". */
public class BookwildLooks implements FabricClientGameTest {
    /** Name, place, and where the camera looks. */
    private record Spot(String name, double x, double y, double z, float yaw, float pitch) {
    }

    private static final List<Spot> SPOTS = List.of(
        new Spot("forest", 328.5, 58, 378.5, 225, 14),
        new Spot("forest_above", 320.5, 78, 386.5, 225, 25),
        new Spot("cliffs", -235.5, 46.3, 8.5, 0, 2),
        new Spot("fen", -283.5, 46.3, -7.5, 180, 2),
        new Spot("fen_above", -283.5, 78, -7.5, 180, 25),
        new Spot("blank_page", -347.5, 78, 0.5, 0, 25),
        new Spot("ground", -227.5, 47.8, 6.5, 45, 24));

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!System.getProperty("spellbeasts.beast", "").equals("bookwild_looks")) {
            return;
        }
        context.runOnClient(client -> {
            client.options.renderDistance().set(BookwildPictures.RENDER_DISTANCE);
            client.options.simulationDistance().set(5);
            client.gui.hud.toggle();
        });
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(state -> {
            state.setSeed("paper");
            state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
        }).create()) {
            world.getServer().runCommand("gamerule send_command_feedback false");
            // The game darkens the edges of its first pictures, so these two are thrown away.
            for (Spot spot : SPOTS.subList(0, 2)) {
                BookwildPictures.look(world, spot.x, spot.y, spot.z, spot.yaw, spot.pitch);
                BookwildPictures.shoot(context, world, "look_warm_up");
            }
            for (Spot spot : SPOTS) {
                BookwildPictures.look(world, spot.x, spot.y, spot.z, spot.yaw, spot.pitch);
                BookwildPictures.shoot(context, world, "look_" + spot.name);
            }
        }
    }
}
