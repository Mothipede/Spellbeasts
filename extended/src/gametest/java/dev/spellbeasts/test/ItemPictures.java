package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.ExtendedPoses;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.item.BeastBook;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.Essence;
import dev.spellbeasts.item.ExtendedItems;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Pictures of the shared items, hot and cold, in the hand and in the inventory, and of the tracks. */
public final class ItemPictures implements FabricClientGameTest {
    // The size of the window: the interface is laid out for it, so a smaller picture would cut it off.
    private static final int WIDTH = 854;
    private static final int HEIGHT = 480;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !List.of(only.split(",")).contains("items")) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            world.getServer().runCommand("gamerule minecraft:spawn_mobs false");
            take(context, world);
        }
    }

    private static void take(ClientGameTestContext context, TestSingleplayerContext world) {
        Sheet sheet = new Sheet(context, "items", WIDTH, HEIGHT);
        context.runOnClient(client -> {
            if (client.gui.hud.isHidden()) {
                client.gui.hud.toggle();
            }
        });
        world.getServer().runCommand("gamerule minecraft:send_command_feedback false");
        world.getServer().runCommand("gamemode survival @a");
        world.getServer().runCommand("tp @p 0.5 -60 0.5 0 10");
        world.getServer().runOnServer(server -> fill(server.getPlayerList().getPlayers().getFirst()));
        for (int time : new int[]{6000, 18000}) {
            world.getServer().runCommand("time set " + time);
            String when = time == 6000 ? "day: " : "night: ";
            String[] held = {"hot sword", "hot sword with a beast", "hot bow", "cold sword", "hot shield"};
            for (int slot = 0; slot < held.length; slot++) {
                int key = slot;
                context.getInput().pressKey(options -> options.keyHotbarSlots[key]);
                // Long enough for the last mob's smoke to be gone.
                context.waitTicks(40);
                // The game congratulates on every new recipe, right across the picture.
                context.runOnClient(client -> client.gui.toastManager().clear());
                sheet.shoot(when + held[slot]);
            }
        }

        context.getInput().pressKey(options -> options.keyInventory);
        context.waitForScreen(InventoryScreen.class);
        // The hotbar slots that hold them, see fill().
        point(context, sheet, "hot sword with a beast", 1);
        point(context, sheet, "beast book", 5);
        point(context, sheet, "essence", 6);
        point(context, sheet, "chained book", 7);
        context.setScreen(() -> null);

        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            BeastEntity beast = EmberwolfModule.TYPE.entity().create(player.level(), EntitySpawnReason.COMMAND);
            beast.snapTo(0.5, -60, 40);
            beast.setNoAi(true);
            beast.setPersistenceRequired();
            player.level().addFreshEntity(beast);
            ExtendedPoses.tracks(beast, player);
        });
        world.getServer().runCommand("tp @p 0.5 -60 0.5 0 25");
        context.waitTicks(60);
        sheet.shoot("tracks by night");
        world.getServer().runCommand("time set 1000");
        context.waitTicks(60);
        sheet.shoot("tracks by day");
        sheet.save();
    }

    private static void fill(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        BoundBeast wolf = new BoundBeast(EmberwolfModule.TYPE, 5);
        inventory.setItem(0, hot(player, Items.IRON_SWORD));
        inventory.setItem(1, hot(player, Items.NETHERITE_SWORD));
        BeastItems.put(inventory.getItem(1), wolf);
        inventory.setItem(2, hot(player, Items.BOW));
        inventory.setItem(3, new ItemStack(Items.IRON_SWORD));
        inventory.setItem(4, hot(player, Items.SHIELD));
        inventory.setItem(5, BeastBook.of(wolf));
        inventory.setItem(6, Essence.of(EmberwolfModule.TYPE, 12));
        inventory.setItem(7, new ItemStack(ExtendedItems.CHAINED_BOOK, 3));
        inventory.setItem(8, new ItemStack(EmberwolfModule.TYPE.spawnEgg()));
    }

    private static ItemStack hot(ServerPlayer player, Item item) {
        ItemStack stack = new ItemStack(item);
        BeastItems.heat(stack, player.level());
        return stack;
    }

    /** Holds the mouse over a hotbar slot of the open inventory, so that its tooltip shows. */
    private static void point(ClientGameTestContext context, Sheet sheet, String label, int slot) {
        double[] cursor = context.computeOnClient(client -> {
            var window = client.getWindow();
            // The inventory is 176 x 166 in the middle of the screen; the hotbar is its lowest row.
            double x = (window.getGuiScaledWidth() - 176) / 2.0 + 16 + slot * 18;
            double y = (window.getGuiScaledHeight() - 166) / 2.0 + 150;
            return new double[]{x * window.getGuiScale(), y * window.getGuiScale()};
        });
        context.getInput().setCursorPos(cursor[0], cursor[1]);
        context.waitTicks(3);
        sheet.shoot("tooltip: " + label);
    }
}
