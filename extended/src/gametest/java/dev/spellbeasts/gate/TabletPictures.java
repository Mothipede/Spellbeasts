package dev.spellbeasts.gate;

import dev.spellbeasts.shapeshifter.Lands;
import dev.spellbeasts.test.Gallery;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.ItemStack;

/** Pictures of the tooltips of all six tablets, with {@code -Pbeast=tablets}. */
public final class TabletPictures implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Gallery.isAskedFor("tablets")) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            world.getServer().runCommand("gamemode survival @a");
            world.getServer().runOnServer(server -> {
                for (Lands land : Lands.values()) {
                    server.getPlayerList().getPlayers().getFirst().getInventory().setItem(land.ordinal(), new ItemStack(land.piece()));
                }
            });
            context.waitTicks(5);
            context.getInput().pressKey(options -> options.keyInventory);
            context.waitForScreen(InventoryScreen.class);
            for (Lands land : Lands.values()) {
                double[] cursor = context.computeOnClient(client -> {
                    var window = client.getWindow();
                    // The inventory is 176 x 166 in the middle of the screen; the hotbar is its lowest row.
                    double x = (window.getGuiScaledWidth() - 176) / 2.0 + 16 + land.ordinal() * 18;
                    double y = (window.getGuiScaledHeight() - 166) / 2.0 + 150;
                    return new double[] {x * window.getGuiScale(), y * window.getGuiScale()};
                });
                context.getInput().setCursorPos(cursor[0], cursor[1]);
                context.waitTicks(3);
                context.takeScreenshot(TestScreenshotOptions.of("tablet_" + land.getSerializedName()).withSize(854, 480).disableCounterPrefix());
            }
            context.setScreen(() -> null);
        }
    }
}
