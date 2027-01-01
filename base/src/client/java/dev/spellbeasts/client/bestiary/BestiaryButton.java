package dev.spellbeasts.client.bestiary;

import dev.spellbeasts.Spellbeasts;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** The red book in the inventory, on a button like the one of the recipe book. */
final class BestiaryButton extends Button {
    private static final Identifier BOOK = Spellbeasts.id("textures/item/bestiary.png");
    private static final int WIDTH = 20, HEIGHT = 18, BOOK_SIZE = 16;
    private static final Frame USUAL = new Frame(0xFF000000, 0xFFFFFFFF, 0xFFC6C6C6, 0xFF555555);
    private static final Frame HIGHLIGHTED = new Frame(0xFF00073E, 0xFFFFFFFF, 0xFF8892C9, 0xFF343E75);

    /** The colours of the recipe book's button. */
    private record Frame(int line, int light, int face, int shadow) {
    }

    BestiaryButton(Runnable open) {
        super(0, 0, WIDTH, HEIGHT, Component.translatable("spellbeasts.bestiary"), button -> open.run(), DEFAULT_NARRATION);
        setTooltip(Tooltip.create(getMessage()));
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics) {
        Frame frame = isHovered() || isFocused() ? HIGHLIGHTED : USUAL;
        int x = getX(), y = getY(), right = x + WIDTH, bottom = y + HEIGHT;
        // Two fills leave out the corners, so that they look round.
        graphics.fill(x + 2, y, right - 2, bottom, frame.line);
        graphics.fill(x, y + 2, right, bottom - 2, frame.line);
        graphics.fill(x + 1, y + 1, right - 1, bottom - 1, frame.line);
        graphics.fill(x + 2, y + 1, right - 2, y + 2, frame.light);
        graphics.fill(x + 1, y + 2, x + 2, bottom - 2, frame.light);
        graphics.fill(x + 2, bottom - 2, right - 2, bottom - 1, frame.shadow);
        graphics.fill(right - 2, y + 2, right - 1, bottom - 2, frame.shadow);
        graphics.fill(x + 2, y + 2, right - 2, bottom - 2, frame.face);
        graphics.blit(GuiPipeline.TEXTURED, BOOK, x + 2, y + 1, 0, 0, BOOK_SIZE, BOOK_SIZE, BOOK_SIZE, BOOK_SIZE);
    }
}
