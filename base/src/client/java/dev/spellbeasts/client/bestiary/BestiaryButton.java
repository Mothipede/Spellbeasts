package dev.spellbeasts.client.bestiary;

import dev.spellbeasts.Spellbeasts;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** The small red book in the inventory. */
final class BestiaryButton extends Button {
    private static final Identifier BOOK = Spellbeasts.id("textures/item/bestiary.png");
    private static final int SIZE = 16;

    BestiaryButton(Runnable open) {
        super(0, 0, SIZE, SIZE, Component.translatable("spellbeasts.bestiary"), button -> open.run(), DEFAULT_NARRATION);
        setTooltip(Tooltip.create(getMessage()));
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics) {
        // It lifts a little under the pointer.
        graphics.blit(GuiPipeline.TEXTURED, BOOK, getX(), isHovered() || isFocused() ? getY() - 1 : getY(), 0, 0, SIZE, SIZE, SIZE, SIZE);
    }
}
