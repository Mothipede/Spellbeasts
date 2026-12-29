package dev.spellbeasts.client.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.binder.Chains;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Shows the chains a Catcher has put on the player, over the hotbar. */
final class ChainsHud {
    /** Above the hearts, the food and the line for short messages. */
    private static final int ABOVE_BOTTOM = 90;
    private static final int SPACING = 14;

    static void register() {
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Spellbeasts.id("chains"), ChainsHud::draw);
    }

    private static void draw(GuiGraphicsExtractor graphics) {
        Player player = Minecraft.getInstance().player;
        int chains = player == null ? 0 : Chains.on(player);
        int left = (graphics.guiWidth() - 16 - (chains - 1) * SPACING) / 2;
        for (int i = 0; i < chains; i++) {
            graphics.item(new ItemStack(Items.IRON_CHAIN), left + i * SPACING, graphics.guiHeight() - ABOVE_BOTTOM);
        }
    }

    private ChainsHud() {
    }
}
