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

/** What a cursed player sees: the effects, the cursed items, and a night on which they are hunted. */
public final class CursePictures implements FabricClientGameTest {
    // The size of the window, because the interface is laid out for it.
    private static final int WIDTH = 854;
    private static final int HEIGHT = 480;
    /** Where the helmet and the first place of the hotbar are in the inventory, from the middle of the screen. */
    private static final int LEFT = -72;
    private static final int ARMOUR_Y = -67;
    private static final int HOTBAR_Y = 67;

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
                DeathCurse.curse(player, ClingerModule.TYPE);
                DeathCurse.curse(player, RiptailModule.TYPE);
                DeathCurse.curse(player, RazorbackModule.TYPE);
                player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
                DeathCurse.curseItem(player);
                player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
                DeathCurse.curseItem(player);
            });
            context.waitTicks(40);
            sheet.shoot("cursed three times");
            context.getInput().pressKey(options -> options.keyInventory);
            context.waitForScreen(InventoryScreen.class);
            point(context, ARMOUR_Y);
            sheet.shoot("helmet, by a Binder");
            point(context, HOTBAR_Y);
            sheet.shoot("sword, by a Binder");
            context.setScreen(() -> null);
            world.getServer().runCommand("execute as @p run spellbeasts cursednight");
            // Until the sky has its full colour, but before the hunter gets here.
            context.waitTicks(110);
            sheet.shoot("a night on which they are hunted");
        }
        sheet.save();
    }

    /** Holds the mouse over the first item at this height. */
    private static void point(ClientGameTestContext context, int below) {
        double[] cursor = context.computeOnClient(client -> {
            var window = client.getWindow();
            double x = window.getGuiScaledWidth() / 2.0 + LEFT;
            double y = window.getGuiScaledHeight() / 2.0 + below;
            return new double[] {x * window.getGuiScale(), y * window.getGuiScale()};
        });
        context.getInput().setCursorPos(cursor[0], cursor[1]);
        context.waitTicks(3);
    }
}
