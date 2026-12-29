package dev.spellbeasts.curse;

import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.beast.riptail.RiptailModule;
import dev.spellbeasts.test.Sheet;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** What a cursed player sees: the effects, the armour that stays on, and a night on which they are hunted. */
public final class CursePictures implements FabricClientGameTest {
    // The size of the window, because the interface is laid out for it.
    private static final int WIDTH = 854;
    private static final int HEIGHT = 480;
    /** Where the four pieces of armour are in the inventory, from the middle of the screen. */
    private static final int ARMOUR_X = -72;
    private static final int ARMOUR_Y = -67;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("curse")) {
            return;
        }
        context.runOnClient(client -> {
            if (client.gui.hud.isHidden()) {
                client.gui.hud.toggle();
            }
        });
        Sheet sheet = new Sheet(context, "curse", WIDTH, HEIGHT);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            for (String command : List.of("gamerule minecraft:spawn_mobs false", "gamerule minecraft:advance_time false",
                    "gamemode survival @a", "time set 14000", "tp @p 0.5 -60 0.5 90 -5")) {
                world.getServer().runCommand(command);
            }
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
                DeathCurse.curse(player, ClingerModule.TYPE);
                player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
                DeathCurse.curse(player, RiptailModule.TYPE);
                DeathCurse.curse(player, RazorbackModule.TYPE);
            });
            context.waitTicks(40);
            sheet.shoot("cursed three times");
            context.getInput().pressKey(options -> options.keyInventory);
            context.waitForScreen(InventoryScreen.class);
            point(context, 0);
            sheet.shoot("helmet, by a night hunter");
            point(context, 1);
            sheet.shoot("chestplate, by a beast");
            context.setScreen(() -> null);
            world.getServer().runCommand("execute as @p run spellbeasts cursednight");
            // Until the sky has its full colour, but before the hunter gets here.
            context.waitTicks(110);
            sheet.shoot("a night on which they are hunted");
        }
        sheet.save();
    }

    /** Holds the mouse over a piece of worn armour, counted from the helmet. */
    private static void point(ClientGameTestContext context, int piece) {
        double[] cursor = context.computeOnClient(client -> {
            var window = client.getWindow();
            double x = window.getGuiScaledWidth() / 2.0 + ARMOUR_X;
            double y = window.getGuiScaledHeight() / 2.0 + ARMOUR_Y + piece * 18;
            return new double[] {x * window.getGuiScale(), y * window.getGuiScale()};
        });
        context.getInput().setCursorPos(cursor[0], cursor[1]);
        context.waitTicks(3);
    }
}
