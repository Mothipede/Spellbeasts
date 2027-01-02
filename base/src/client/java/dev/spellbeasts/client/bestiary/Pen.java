package dev.spellbeasts.client.bestiary;

import dev.spellbeasts.Spellbeasts;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * Writes and draws on two open pages. The places are those of {@link BestiaryScreen}'s picture, in which the book lies. Whatever it
 * has written it can also write before one's eyes, from the top of the left page to the foot of the right one.
 */
final class Pen {
    /** Where the writing begins on each page, and how wide it is. */
    static final int LEFT = 20;
    static final int RIGHT = 175;
    static final int WIDTH = 134;
    /** Ticks until the last word is dry. */
    static final int WRITING_TIME = 54;

    static final int INK = 0xFF34241A;
    static final int HEARD = 0xFF68503A;
    static final int FADED = 0xFF967F60;
    static final int RED = 0xFF842E22;

    private static final Identifier MARKS = Spellbeasts.id("textures/gui/bestiary/marks.png");
    private static final int MARKS_WIDTH = 160;
    private static final int MARKS_HEIGHT = 64;
    private static final int STRIP = 4;
    /** The joined hand needs less room. In its font this is a space that goes back by one. */
    private static final String CLOSER = "\uE000";

    /** The sizes of the handwriting, each of which is a font of its own. */
    enum Hand {
        BODY("handwriting", 13, 11), TITLE("handwriting_title", 19, 19), HEADING("handwriting_heading", 16, 15), SMALL("handwriting_small", 13, 11), JOINED("handwriting_small", 13, 11);

        private final FontDescription font;
        /** From the top of a line to the line that the letters stand on. */
        private final int ascent;
        final int line;

        Hand(String font, int ascent, int line) {
            this.font = new FontDescription.Resource(Spellbeasts.id(font));
            this.ascent = ascent;
            this.line = line;
        }

        /** In the ink of the page: colours that a name brings along are made for a dark ground. */
        MutableComponent write(Component text) {
            String words = text.getString();
            return Component.literal(this == JOINED ? String.join(CLOSER, words.split("")).replace(" " + CLOSER, " ") : words).withStyle(style -> style.withFont(font));
        }
    }

    private interface Mark {
        /** @param written how much of it is on the paper, from 0 to 1 */
        void draw(GuiGraphicsExtractor graphics, float written);
    }

    private record Placed(Mark mark, int x, int y, int time) {
    }

    private final Font font = Minecraft.getInstance().font;
    private final int left;
    private final int top;
    private final Consumer<Button> widgets;
    private final List<Placed> marks = new ArrayList<>();
    /** In ticks since the page was opened. */
    private float age = WRITING_TIME;

    /** @param widgets takes what one can click */
    Pen(int left, int top, Consumer<Button> widgets) {
        this.left = left;
        this.top = top;
        this.widgets = widgets;
    }

    void draw(GuiGraphicsExtractor graphics, float age) {
        this.age = age;
        graphics.pose().pushMatrix();
        graphics.pose().translate(left, top);
        for (Placed one : marks) {
            float written = written(one.x, one.y, one.time);
            if (written > 0) {
                one.mark.draw(graphics, written);
            }
        }
        graphics.pose().popMatrix();
    }

    private float written(int x, int y, int time) {
        float start = (x < RIGHT - 10 ? 0 : 20) + Math.max(0, y - 30) * 0.13F;
        return Math.clamp((age - start) / time, 0.0F, 1.0F);
    }

    private void add(int x, int y, int time, Mark mark) {
        marks.add(new Placed(mark, x, y, time));
    }

    // Words

    int width(Hand hand, Component text) {
        return font.width(hand.write(text));
    }

    void line(Hand hand, Component text, int x, int y, int color) {
        line(hand, hand.write(text).getVisualOrderText(), x, y, color);
    }

    private void line(Hand hand, FormattedCharSequence text, int x, int y, int color) {
        int width = font.width(text);
        add(x, y, 7, (graphics, written) -> {
            if (written < 1) {
                graphics.enableScissor(x, y, x + Mth.ceil(width * written), y + hand.ascent + 8);
            }
            graphics.text(font, text, x, y + hand.ascent - 7, color, false);
            if (written < 1) {
                graphics.disableScissor();
            }
        });
    }

    /** @return the height below it */
    int text(Component text, int x, int y, int width, int color) {
        return text(text, x, y, width, color, Hand.BODY.line, 6);
    }

    /** How high a text without paragraphs gets. */
    int height(Component text, int width) {
        return font.split(Hand.BODY.write(Component.literal(text.getString())), width).size() * Hand.BODY.line;
    }

    /** A long text, for which the lines have to move closer together. @return the height below it */
    int longText(Component text, int x, int y, int width, int color) {
        return text(text, x, y, width, color, Hand.BODY.line - 1, 4);
    }

    private int text(Component text, int x, int y, int width, int color, int lineHeight, int gap) {
        String[] paragraphs = text.getString().split("\n\n");
        for (int i = 0; i < paragraphs.length; i++) {
            for (FormattedCharSequence line : font.split(Hand.BODY.write(Component.literal(paragraphs[i])), width)) {
                line(Hand.BODY, line, x, y, color);
                y += lineHeight;
            }
            y += i + 1 < paragraphs.length ? gap : 0;
        }
        return y;
    }

    /** At the head of the left page, underlined, beside the ribbon that lies there. If it is too long for that, a little below it. */
    void title(Component title, int ribbon) {
        int from = Chapter.isOnLeft(ribbon) ? Chapter.ribbonX(ribbon) + 15 : LEFT;
        boolean isLong = width(Hand.TITLE, title) > LEFT + WIDTH - from;
        title(title, isLong ? LEFT : from, LEFT + WIDTH, isLong ? 37 : 32);
    }

    /** Underlined, in the middle between these two. */
    void title(Component title, int from, int to, int y) {
        int width = width(Hand.TITLE, title);
        int x = from + (to - from - width) / 2;
        line(Hand.TITLE, title, x, y, INK);
        mark(x - 4, y + 22, 0, 16, Math.min(width + 8, 140), 2);
    }

    /** @return the height below it */
    int heading(Component heading, int x, int y) {
        line(Hand.HEADING, heading, x, y - 3, RED);
        return y + Hand.HEADING.line;
    }

    // Pictures

    void picture(Identifier texture, int x, int y, int u, int v, int width, int height, int textureWidth, int textureHeight) {
        add(x, y, 20, (graphics, written) -> {
            if (written == 1) {
                graphics.blit(GuiPipeline.TEXTURED, texture, x, y, u, v, width, height, textureWidth, textureHeight);
                return;
            }
            // Stroke beside stroke, and no two of them end at the same height.
            for (int i = 0; i < width; i += STRIP) {
                float late = (i / STRIP * 7 % 11) / 11F * 0.35F;
                int drawn = (int) (height * Math.clamp((written - late) / 0.65F, 0.0F, 1.0F));
                graphics.blit(GuiPipeline.TEXTURED, texture, x + i, y, u + i, v, Math.min(STRIP, width - i), drawn, textureWidth, textureHeight);
            }
        });
    }

    private void mark(int x, int y, int u, int v, int width, int height) {
        picture(MARKS, x, y, u, v, width, height, MARKS_WIDTH, MARKS_HEIGHT);
    }

    /** For something that the player doesn't know yet, with its middle here. */
    void question(int x, int y) {
        mark(x - 13, y - 17, 96, 18, 26, 34);
    }

    void box(boolean isTicked, int x, int y) {
        mark(x, y - 4, isTicked ? 16 : 0, 0, 13, 13);
    }

    void dots(int from, int to, int y) {
        add(from, y, 7, (graphics, written) -> {
            for (int x = from; x < from + (to - from) * written; x += 4) {
                graphics.fill(x, y, x + 1, y + 1, FADED);
            }
        });
    }

    void item(ItemStack stack, int x, int y) {
        add(x, y, 10, (graphics, written) -> {
            if (written > 0.5F) {
                graphics.fakeItem(stack, x, y);
            }
        });
    }

    // What one can click

    /** Words that lead somewhere, underlined while the mouse is on them. */
    void link(Hand hand, Component text, int x, int y, int color, Runnable action) {
        line(hand, text, x, y, color);
        area(text, null, x, y + 1, width(hand, text), hand.line, true, action);
    }

    /** A place that reacts to the mouse. What is drawn there stays as it is. */
    void area(Component name, Component tooltip, int x, int y, int width, int height, boolean isUnderlined, Runnable action) {
        widgets.accept(new Area(left + x, top + y, width, height, name, tooltip, isUnderlined, action));
    }

    /** An arrow at the foot of the page. */
    void arrow(boolean isBack, int x, Component name, Runnable action) {
        widgets.accept(new Button(left + x, top + 206, 18, 14, name, button -> action.run(), supplier -> supplier.get()) {
            @Override
            protected void extractContents(GuiGraphicsExtractor graphics) {
                graphics.blit(GuiPipeline.TEXTURED, MARKS, getX(), getY(), (isBack ? 40 : 0) + (isHighlighted() ? 20 : 0), 20, 18, 14, MARKS_WIDTH, MARKS_HEIGHT);
            }

            @Override
            public void playDownSound(SoundManager sounds) {
                // The page that turns is heard instead.
            }
        });
    }

    private static final class Area extends Button {
        private final boolean isUnderlined;

        private Area(int x, int y, int width, int height, Component name, Component tooltip, boolean isUnderlined, Runnable action) {
            super(x, y, width, height, name, button -> action.run(), DEFAULT_NARRATION);
            this.isUnderlined = isUnderlined;
            if (tooltip != null) {
                setTooltip(Tooltip.create(tooltip));
            }
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            if (isUnderlined && isHighlighted()) {
                graphics.fill(getX(), getBottom() + 1, getRight(), getBottom() + 2, RED);
            }
        }

        @Override
        public void playDownSound(SoundManager sounds) {
            // As above.
        }
    }
}
