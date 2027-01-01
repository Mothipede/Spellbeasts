package dev.spellbeasts.client.map;

import dev.spellbeasts.map.MapTableMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.book.BookModel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * The enchanting table that makes maps: lapis, a natural thing and an empty map around the book, and the finished map next to them. No
 * text says what belongs into the slots. The book opens once the natural thing is right.
 *
 * <p>It is drawn only from the game's own pictures and in the game's own colours, so resource packs that change those, such as dark
 * ones, change this screen too.
 */
final class MapTableScreen extends AbstractContainerScreen<MapTableMenu> {
    private static final Identifier WINDOW = Identifier.withDefaultNamespace("textures/gui/container/enchanting_table.png");
    private static final Identifier ARROW = Identifier.withDefaultNamespace("textures/gui/container/cartography_table.png");
    private static final Identifier SLOT = Identifier.withDefaultNamespace("container/slot");
    private static final Identifier BOOK = Identifier.withDefaultNamespace("textures/entity/enchantment/enchanting_table_book.png");
    /** The strip of the window that the title stands on, the only one without slots or edges. */
    private static final int PLAIN_TOP = 5;
    private static final int PLAIN_HEIGHT = 8;
    /** From here on the window is as in the picture: the word above the inventory, and the inventory. */
    private static final int INVENTORY_TOP = 72;

    private BookModel book;
    /** How far the book is open, now and a tick ago. */
    private float open;
    private float wasOpen;

    MapTableScreen(MapTableMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        super.init();
        book = new BookModel(minecraft.getEntityModels().bakeLayer(ModelLayers.BOOK));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        wasOpen = open;
        open = Math.clamp(open + (menu.group() == null ? -0.2F : 0.2F), 0, 1);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        window(graphics);
        for (int slot = 0; slot <= MapTableMenu.RESULT; slot++) {
            Slot at = menu.getSlot(slot);
            graphics.blitSprite(GuiPipeline.TEXTURED, SLOT, leftPos + at.x - 1, topPos + at.y - 1, 18, 18);
        }
        graphics.blit(GuiPipeline.TEXTURED, ARROW, leftPos + 108, topPos + 52, 37, 34, 26, 15, 256, 256);
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        graphics.book(book, BOOK, 52, Mth.lerp(partialTick, wasOpen, open), 0, leftPos + 62, topPos + 14, leftPos + 114, topPos + 52);
    }

    /** The window of the game's enchanting table, with its plain strip repeated over the slots and offers that don't belong here. */
    private void window(GuiGraphicsExtractor graphics) {
        int top = PLAIN_TOP + PLAIN_HEIGHT;
        graphics.blit(GuiPipeline.TEXTURED, WINDOW, leftPos, topPos, 0, 0, imageWidth, top, 256, 256);
        for (int y = top; y < INVENTORY_TOP; y += PLAIN_HEIGHT) {
            graphics.blit(GuiPipeline.TEXTURED, WINDOW, leftPos, topPos + y, 0, PLAIN_TOP, imageWidth, Math.min(PLAIN_HEIGHT, INVENTORY_TOP - y), 256, 256);
        }
        graphics.blit(GuiPipeline.TEXTURED, WINDOW, leftPos, topPos + INVENTORY_TOP, 0, INVENTORY_TOP, imageWidth, imageHeight - INVENTORY_TOP, 256, 256);
    }
}
