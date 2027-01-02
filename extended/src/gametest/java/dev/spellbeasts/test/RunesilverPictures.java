package dev.spellbeasts.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.spellbeasts.bookwild.BookwildItems;
import dev.spellbeasts.rune.Runes;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

/** Pictures of what the enchantments of runesilver read like, before and after the first win over the boss of the bosses. */
public final class RunesilverPictures implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !List.of(only.split(",")).contains("runesilver")) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            Sheet sheet = new Sheet(context, "runesilver", 854, 480);
            context.runOnClient(client -> {
                if (client.gui.hud.isHidden()) {
                    client.gui.hud.toggle();
                }
            });
            world.getServer().runCommand("gamemode survival @a");
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                give(player, 0, BookwildItems.RUNESILVER_CHESTPLATE, Enchantments.PROTECTION, 2, Enchantments.FIRE_PROTECTION, 5, Enchantments.THORNS, 2, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1);
                give(player, 1, Items.NETHERITE_CHESTPLATE, Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1);
                give(player, 2, BookwildItems.RUNESILVER_PICKAXE, Enchantments.EFFICIENCY, 6, Enchantments.FORTUNE, 4, Enchantments.SILK_TOUCH, 1);
            });
            tooltips(context, sheet, "before");
            world.getServer().runCommand("execute as @p run spellbeasts last_level");
            context.waitTicks(5);
            sheet.shoot("the first win over the boss of the bosses");
            tooltips(context, sheet, "after");
            context.getInput().holdKey(InputConstants.KEY_H);
            tooltips(context, sheet, "after, holding H");
            world.getServer().runOnServer(server -> give(server.getPlayerList().getPlayers().getFirst(), 0, BookwildItems.RUNESILVER_BOOTS,
                    Enchantments.PROTECTION, 6, Enchantments.FIRE_PROTECTION, 6, Enchantments.BLAST_PROTECTION, 6, Enchantments.PROJECTILE_PROTECTION, 6,
                    Enchantments.FEATHER_FALLING, 6, Enchantments.THORNS, 5, Enchantments.DEPTH_STRIDER, 3, Enchantments.FROST_WALKER, 4,
                    Enchantments.SOUL_SPEED, 5, Enchantments.UNBREAKING, 5, Enchantments.MENDING, 1));
            context.waitTicks(5);
            context.getInput().pressKey(options -> options.keyInventory);
            context.waitForScreen(InventoryScreen.class);
            point(context, sheet, "runesilver boots with everything, holding H", 0);
            context.setScreen(() -> null);
            context.getInput().releaseKey(InputConstants.KEY_H);
            sheet.save();
        }
    }

    private static void tooltips(ClientGameTestContext context, Sheet sheet, String when) {
        context.getInput().pressKey(options -> options.keyInventory);
        context.waitForScreen(InventoryScreen.class);
        String[] items = {"runesilver chestplate", "netherite chestplate", "runesilver pickaxe"};
        for (int slot = 0; slot < items.length; slot++) {
            point(context, sheet, items[slot] + ", " + when, slot);
        }
        context.setScreen(() -> null);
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

    /** @param enchantments each with its level */
    private static void give(ServerPlayer player, int slot, Item item, Object... enchantments) {
        ItemStack stack = new ItemStack(item);
        for (int i = 0; i < enchantments.length; i += 2) {
            @SuppressWarnings("unchecked")
            var key = (ResourceKey<Enchantment>) enchantments[i];
            stack.enchant(player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key), (int) enchantments[i + 1]);
        }
        Runes.apply(stack);
        player.getInventory().setItem(slot, stack);
    }
}
