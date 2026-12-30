package dev.spellbeasts.client.map;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.map.MapTableMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.book.BookModel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

/**
 * The enchanting table that makes maps: lapis, a natural thing and an empty map around the book, and the finished map next to them. It
 * names the land, but never what lives there or what that gives, because players find that out themselves.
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
    /** The right end and the top of the name of the land, left of the empty map. */
    private static final int NAME_RIGHT = 72;
    private static final int NAME_TOP = 55;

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

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        super.extractLabels(graphics);
        BeastGroup group = menu.group();
        if (group != null) {
            Component name = name(group);
            graphics.text(font, name, NAME_RIGHT - font.width(name), NAME_TOP, LABEL, false);
        }
    }

    /** Without the colour of the land, which would be hard to read on some windows. */
    private static Component name(BeastGroup group) {
        return Component.translatable("group.spellbeasts." + group.getSerializedName());
    }

    /** As usual, but empty slots say what belongs into them. */
    @Override
    protected void updateSlotWidgets() {
        List<SlotWidget> widgets = new ArrayList<>();
        for (Slot slot : menu.slots) {
            widgets.add(new SlotWidget(slot, minecraft, imageWidth, leftPos, topPos, SlotWidget.defaultTooltipWithCustomEmpty(minecraft, empty -> {
                Component hint = hint(empty.index);
                return hint == null ? null : Tooltip.create(hint);
            })));
        }
        setSlotWidgets(widgets);
    }

    private @Nullable Component hint(int slot) {
        return switch (slot) {
            case MapTableMenu.MAP -> Component.translatable("container.spellbeasts.map_table.map");
            case MapTableMenu.LAPIS -> Component.translatable("container.spellbeasts.map_table.lapis", menu.lapisCost());
            case MapTableMenu.PLACE -> menu.placeCost() == 1 ? Component.translatable("container.spellbeasts.map_table.place")
                    : Component.translatable("container.spellbeasts.map_table.place.more", menu.placeCost());
            // The first thing that is missing.
            case MapTableMenu.RESULT -> !menu.hasPlace() ? hint(MapTableMenu.PLACE)
                    : !menu.hasLapis() ? hint(MapTableMenu.LAPIS) : !menu.getSlot(MapTableMenu.MAP).hasItem() ? hint(MapTableMenu.MAP) : null;
            default -> null;
        };
    }
}
