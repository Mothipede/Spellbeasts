package dev.spellbeasts.client.hammer;

import dev.spellbeasts.hammer.GrindstoneMove;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.GrindstoneMenu;
import org.jspecify.annotations.Nullable;

/** Under the result of a grindstone: turns to the next enchantment or beast that can move. Hidden when there is no choice. */
final class NextMoveButton extends PageButton {
    private final GrindstoneMenu menu;
    /** The move that the tooltip was written for. */
    private int shownIndex = -1;
    private int shownCount;

    NextMoveButton(Minecraft minecraft, GrindstoneMenu menu, int left, int top) {
        super(left + 126, top + 55, true, button -> {
            // Both sides have to turn, as with the buttons of an enchanting table.
            if (menu.clickMenuButton(minecraft.player, 0)) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
            }
        }, true);
        this.menu = menu;
    }

    private @Nullable GrindstoneMove move() {
        return ((GrindstoneMove.Menu) menu).spellbeasts$move();
    }

    @Override
    public boolean isVisible() {
        GrindstoneMove move = move();
        return super.isVisible() && move != null && move.count() > 1;
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics) {
        GrindstoneMove move = move();
        if (move != null && (move.index() != shownIndex || move.count() != shownCount)) {
            shownIndex = move.index();
            shownCount = move.count();
            setMessage(Component.translatable("spellbeasts.grindstone.next", shownIndex + 1, shownCount));
            setTooltip(Tooltip.create(getMessage()));
        }
        super.extractContents(graphics);
    }
}
