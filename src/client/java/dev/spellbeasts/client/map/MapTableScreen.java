package dev.spellbeasts.client.map;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.map.MapTableMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.book.BookModel;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The enchanting table that makes maps: the book, three slots under it, one item for each place and the button. Pointing at an item
 * tells what lives in that place and what it gives, because that is what one chooses a map by. Painted by
 * {@code art/screen/MapTable.java}.
 */
final class MapTableScreen extends AbstractContainerScreen<MapTableMenu> {
    private static final Identifier BACKGROUND = Spellbeasts.id("textures/gui/container/map_table.png");
    private static final Identifier BOOK = Identifier.withDefaultNamespace("textures/entity/enchantment/enchanting_table_book.png");
    private static final WidgetSprites BUTTON = new WidgetSprites(Spellbeasts.id("container/map_table/button"),
            Spellbeasts.id("container/map_table/button_disabled"), Spellbeasts.id("container/map_table/button_highlighted"));
    /** Where the items and the button are, and how they are laid out. */
    private static final int LEFT = 66;
    private static final int TOP = 14;
    private static final int COLUMNS = 6;
    private static final int CELL = 17;
    private static final int BUTTON_TOP = 52;
    private static final int BUTTON_WIDTH = 102;
    private static final int BUTTON_HEIGHT = 19;
    private static final int INK = 0xFF3B2C18;
    private static final int PALE_INK = 0xFF423A2E;

    private BookModel book;
    private Button make;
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
        for (BeastGroup group : BeastGroup.values()) {
            addRenderableWidget(new Place(group, leftPos + LEFT + group.ordinal() % COLUMNS * CELL, topPos + TOP + group.ordinal() / COLUMNS * CELL));
        }
        make = addRenderableWidget(new MakeButton(leftPos + LEFT, topPos + BUTTON_TOP));
        containerTick();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        make.active = menu.isReady(minecraft.player);
        make.setMessage(offer());
        wasOpen = open;
        open = Math.clamp(open + (menu.group() == null ? -0.2F : 0.2F), 0, 1);
    }

    /** The map it would make, or else the first thing that is missing. */
    private Component offer() {
        BeastGroup group = menu.group();
        if (group == null) {
            return Component.translatable("container.spellbeasts.map_table.place");
        }
        if (!menu.getSlot(MapTableMenu.MAP).getItem().is(Items.MAP)) {
            return Component.translatable("container.spellbeasts.map_table.map");
        }
        // The colour of the place would be hard to read on parchment.
        return make.active ? Component.translatable("item.spellbeasts.lair_map.of", Component.translatable("group.spellbeasts." + group.getSerializedName()))
                : Component.translatable("container.spellbeasts.map_table.lapis", MapTableMenu.LAPIS_COST);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        graphics.blit(GuiPipeline.TEXTURED, BACKGROUND, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        graphics.book(book, BOOK, 40, Mth.lerp(partialTick, wasOpen, open), 0, leftPos + 15, topPos + 15, leftPos + 53, topPos + 46);
    }

    /** What lives there, and which enchantments each of them raises. */
    private Component describe(BeastGroup group) {
        List<Component> lines = new ArrayList<>();
        lines.add(group.displayName());
        lines.add(Component.translatable("group.spellbeasts." + group.getSerializedName() + ".where").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("container.spellbeasts.map_table.item", group.mapItem().getDefaultInstance().getHoverName()).withStyle(ChatFormatting.GRAY));
        var enchantments = minecraft.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        for (BeastType<?> beast : group.beasts()) {
            Component gives = ComponentUtils.formatList(beast.gives().stream().flatMap(key -> enchantments.get(key).stream())
                    .map(enchantment -> enchantment.value().description()).toList(), Component.literal(", "));
            lines.add(Component.translatable("container.spellbeasts.map_table.beast", beast.displayName(), gives).withStyle(ChatFormatting.WHITE));
        }
        return CommonComponents.joinLines(lines);
    }

    /** The item of one place. Only to look at: the real one goes into the slot. */
    private final class Place extends AbstractWidget {
        private final BeastGroup group;
        private final ItemStack item;

        private Place(BeastGroup group, int x, int y) {
            super(x, y, CELL, CELL, group.displayName());
            this.group = group;
            item = group.mapItem().getDefaultInstance();
            setTooltip(Tooltip.create(describe(group)));
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
            if (menu.group() == group) {
                graphics.fill(getX(), getY(), getX() + CELL, getY() + CELL, 0xFF000000 | group.color());
            } else if (isHovered()) {
                graphics.fill(getX(), getY(), getX() + CELL, getY() + CELL, 0x80FFFFFF);
            }
            graphics.fakeItem(item, getX(), getY());
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            return false;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    /** A strip of parchment that says what it will become. */
    private final class MakeButton extends Button {
        private MakeButton(int x, int y) {
            super(x, y, BUTTON_WIDTH, BUTTON_HEIGHT, CommonComponents.EMPTY, button -> {
                if (menu.clickMenuButton(minecraft.player, 0)) {
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
                }
            }, DEFAULT_NARRATION);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            graphics.blitSprite(GuiPipeline.TEXTURED, BUTTON.get(isActive(), isHighlighted()), getX(), getY(), getWidth(), getHeight());
            // Only the words, because the game greys the message of a button that is off, too pale for parchment.
            String text = getMessage().getString();
            graphics.text(font, text, getX() + (getWidth() - font.width(text)) / 2, getY() + 6, isActive() ? INK : PALE_INK, false);
        }
    }
}
