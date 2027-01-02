package dev.spellbeasts.client.map;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.map.MapTableMenu;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.book.BookModel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * The enchanting table that makes maps: lapis, a natural thing and a map around the book, and the finished map next to them. It
 * names the land, but never what lives there or what that gives, because players find that out themselves. In the place of that name it
 * says in red why it refuses a map. No text says what belongs into the slots. The empty ones only show how much, if it is more than one.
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

    private static final int LABEL = 0xFF404040;
    /** The right end and the top of the name of the land, left of the map. */
    private static final int NAME_RIGHT = 72;
    private static final int NAME_TOP = 55;

    /** A refusal takes all the room from the edge of the window to the map, so that it needs no more than three lines. */
    private static final int REFUSAL_RIGHT = 76;
    private static final int REFUSAL_WIDTH = REFUSAL_RIGHT - 5;
    /** The red of an anvil that asks too much. */
    private static final int REFUSAL = 0xFFFF6060;

    private static final float PAGE_PER_TICK = 0.1F;

    private BookModel book;
    /** How far the book is open, now and a tick ago. */
    private float open;
    private float wasOpen;
    /** How far its pages have turned. They turn as long as the table looks for a lair. */
    private float turned;
    private float wasTurned;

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
        wasTurned = turned;
        // Always up to a whole page, so that none stays standing.
        turned = menu.isLooking() ? turned + PAGE_PER_TICK : Math.min(turned + PAGE_PER_TICK, Mth.ceil(turned));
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
        graphics.book(book, BOOK, 52, Mth.lerp(partialTick, wasOpen, open), Mth.lerp(partialTick, wasTurned, turned), leftPos + 62, topPos + 14, leftPos + 114, topPos + 52);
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

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        super.extractLabels(graphics);
        cost(graphics, MapTableMenu.LAPIS, menu.lapisCost());
        cost(graphics, MapTableMenu.PLACE, menu.placeCost());
        BeastGroup group = menu.group();
        if (group != null && menu.hasNoLairs()) {
            refuse(graphics, Component.translatable("container.spellbeasts.map_table.no_lairs." + group.getSerializedName()));
        } else if (menu.neededLevel() > 0) {
            refuse(graphics, Component.translatable("container.spellbeasts.map_table.needs_level", menu.neededLevel()));
        } else if (group != null) {
            Component name = name(group);
            graphics.text(font, name, NAME_RIGHT - font.width(name), NAME_TOP, LABEL, false);
        }
    }

    private void refuse(GuiGraphicsExtractor graphics, Component why) {
        List<FormattedCharSequence> lines = font.split(why, REFUSAL_WIDTH);
        int height = lines.size() * font.lineHeight;
        // Three lines just fit between the book and the word over the inventory.
        int top = Math.min(NAME_TOP + (font.lineHeight - height) / 2, INVENTORY_TOP - height);
        for (int i = 0; i < lines.size(); i++) {
            graphics.text(font, lines.get(i), REFUSAL_RIGHT - font.width(lines.get(i)), top + i * font.lineHeight, REFUSAL, true);
        }
    }

    /** Where the game writes how many of an item there are. */
    private void cost(GuiGraphicsExtractor graphics, int index, int cost) {
        Slot slot = menu.getSlot(index);
        if (cost > 1 && !slot.hasItem()) {
            String number = Integer.toString(cost);
            graphics.text(font, number, slot.x + 17 - font.width(number), slot.y + 9, LABEL, false);
        }
    }

    /** Without the colour of the land, which would be hard to read on some windows. */
    private static Component name(BeastGroup group) {
        return Component.translatable("group.spellbeasts." + group.getSerializedName());
    }
}
