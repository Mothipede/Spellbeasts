package dev.spellbeasts.client.bestiary;

import com.mojang.blaze3d.platform.InputConstants;
import dev.spellbeasts.mixin.client.AbstractContainerScreenAccessor;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

/** Opens the bestiary, which is no item: with the small book in the inventory, or with a key. */
public final class BestiaryClientModule {
    private static final KeyMapping KEY = new KeyMapping("key.spellbeasts.bestiary", InputConstants.KEY_J, KeyMapping.Category.INVENTORY);

    public static void register() {
        KeyMappingHelper.registerKeyMapping(KEY);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (KEY.consumeClick()) {
                if (client.player != null && client.gui.screen() == null) {
                    client.gui.setScreen(new BestiaryScreen(client.player, null));
                }
            }
        });
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof InventoryScreen inventory) {
                // As far from the button of the recipe book as that is from the slot of the off hand.
                addButton(inventory, 134, 61);
            } else if (screen instanceof CreativeModeInventoryScreen inventory) {
                addButton(inventory, 171, 20);
            }
        });
    }

    private static void addButton(AbstractContainerScreen<?> inventory, int x, int y) {
        BestiaryButton button = new BestiaryButton(() -> {
            var client = Screens.getMinecraft(inventory);
            client.gui.setScreen(new BestiaryScreen(client.player, inventory));
        });
        Screens.getWidgets(inventory).add(button);
        // The inventory moves aside for the recipe book, and the one of Creative mode has other tabs.
        ScreenEvents.beforeExtract(inventory).register((screen, graphics) -> {
            AbstractContainerScreenAccessor place = (AbstractContainerScreenAccessor) inventory;
            button.setPosition(place.spellbeasts$left() + x, place.spellbeasts$top() + y);
            button.setVisible(!(inventory instanceof CreativeModeInventoryScreen creative) || creative.isInventoryOpen());
        });
    }

    private BestiaryClientModule() {
    }
}
