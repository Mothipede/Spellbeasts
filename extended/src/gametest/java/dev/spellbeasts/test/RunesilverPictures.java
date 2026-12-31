package dev.spellbeasts.test;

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
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

/** Pictures of what the enchantments of runesilver read like, before and after the last level. */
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
                give(player, 0, BookwildItems.RUNESILVER_SWORD, Enchantments.SHARPNESS, 6, Enchantments.SMITE, 6, Enchantments.FIRE_ASPECT, 3, Enchantments.MENDING, 1);
                give(player, 1, BookwildItems.RUNESILVER_CHESTPLATE, Enchantments.PROTECTION, 5, Enchantments.FIRE_PROTECTION, 5, Enchantments.UNBREAKING, 4);
            });
            tooltips(context, sheet, "one past the maximum");
            world.getServer().runCommand("execute as @p run spellbeasts last_level");
            context.waitTicks(5);
            sheet.shoot("the last level");
            tooltips(context, sheet, "with the last level");
            sheet.save();
        }
    }

    private static void tooltips(ClientGameTestContext context, Sheet sheet, String when) {
        context.getInput().pressKey(options -> options.keyInventory);
        context.waitForScreen(InventoryScreen.class);
        ItemPictures.point(context, sheet, "sword, " + when, 0);
        ItemPictures.point(context, sheet, "chestplate, " + when, 1);
        context.setScreen(() -> null);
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
