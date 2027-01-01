package dev.spellbeasts.client.bestiary;

import com.mojang.blaze3d.platform.InputConstants;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bestiary.Bestiary;
import dev.spellbeasts.bestiary.ReadPages;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * An old book, written by hand. Nothing moves in it, with two exceptions: the ink writes itself on a page that is looked at for the
 * first time, and the bookmark of a chapter with news pulses until somebody opens it.
 */
final class BestiaryScreen extends Screen implements BestiaryPages.Reader {
    private static final Identifier BOOK = Spellbeasts.id("textures/gui/bestiary/book.png");
    private static final Identifier TORN = Spellbeasts.id("textures/gui/bestiary/torn.png");
    /** The book with the ribbons that stand out above it. */
    private static final int WIDTH = 330;
    private static final int HEIGHT = 232;
    private static final int BOOK_X = 7;
    private static final int BOOK_Y = 24;
    /** Here begins the paper, and closed ribbons end. */
    private static final int PAPER_Y = 30;
    private static final int RIBBON_WIDTH = 13;
    private static final int CLOSED = 26;
    private static final int OPEN = 40;
    /** Two bumps and a rest, in ticks. */
    private static final int PULSE = 28;
    private static final int BUMP = 6;

    // The book opens where it was closed.
    private static int spread;

    private final @Nullable Screen from;
    private final Player reader;
    private final BestiaryPages pages;
    /** What the server knows of, and what it is just being told. */
    private final Set<String> read;
    private Pen pen = new Pen(0, 0, button -> { });
    private int age;
    private int opened;
    private String page = "";

    /** @param from where one comes back to, or null for the game */
    BestiaryScreen(Player reader, @Nullable Screen from) {
        super(Component.translatable("spellbeasts.bestiary"));
        this.from = from;
        this.reader = reader;
        pages = new BestiaryPages(reader, this);
        read = new HashSet<>(ReadPages.of(reader));
        spread = Math.min(spread, pages.spreads.size() - 1);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(from);
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int top() {
        return (height - HEIGHT) / 2;
    }

    private Spread spread() {
        return pages.spreads.get(spread);
    }

    // Turning the pages

    @Override
    public void open(int to) {
        if (to < 0 || to >= pages.spreads.size() || to == spread) {
            return;
        }
        spread = to;
        pages.turned();
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN));
        rebuildWidgets();
    }

    @Override
    public void again() {
        rebuildWidgets();
    }

    /** Goes to the news if there is some, and else to the beginning. */
    private void openChapter(int chapter) {
        int to = pages.startOf(chapter);
        Set<String> news = new HashSet<>();
        for (int i = pages.spreads.size() - 1; i >= 0; i--) {
            if (pages.spreads.get(i).chapter() == chapter && !news(pages.spreads.get(i)).isEmpty()) {
                news.addAll(news(pages.spreads.get(i)));
                to = i;
            }
        }
        remember(news);
        open(to);
    }

    /** What the player has found out and not seen in the book yet. */
    private Set<String> news(Spread one) {
        Set<String> news = new HashSet<>(one.tells());
        news.removeIf(find -> !pages.known.knows(find) || read.contains(find));
        return news;
    }

    private void remember(Set<String> news) {
        if (read.addAll(news)) {
            ClientPlayNetworking.send(new ReadPages(news));
        }
    }

    @Override
    protected void init() {
        pen = new Pen(left(), top(), this::addRenderableWidget);
        for (int chapter = 0; chapter < Chapter.ALL.size(); chapter++) {
            addRenderableWidget(new RibbonButton(chapter));
        }
        spread().content().accept(pen);
        int number = BestiaryPages.firstPage(spread);
        Component next = Component.literal(String.valueOf(number + 1));
        pen.line(Pen.Hand.SMALL, Component.literal(String.valueOf(number)), Pen.LEFT, 207, Pen.FADED);
        pen.line(Pen.Hand.SMALL, next, Pen.RIGHT + Pen.WIDTH - pen.width(Pen.Hand.SMALL, next), 207, Pen.FADED);
        if (spread > 0) {
            pen.arrow(true, Pen.LEFT + 18, Component.translatable("spellbeasts.bestiary.back"), () -> open(spread - 1));
        }
        if (spread < pages.spreads.size() - 1) {
            pen.arrow(false, Pen.RIGHT + Pen.WIDTH - 36, Component.translatable("spellbeasts.bestiary.next"), () -> open(spread + 1));
        }

        String before = page;
        page = ReadPages.page(spread().name().get());
        if (!read.contains(page)) {
            opened = age;
        } else if (!page.equals(before)) {
            opened = age - Pen.WRITING_TIME;
        }
        Set<String> seen = news(spread());
        seen.add(page);
        remember(seen);
    }

    @Override
    public void tick() {
        age++;
        // The world goes on while the book is open.
        if (Bestiary.of(reader) != pages.known) {
            pages.known = Bestiary.of(reader);
            rebuildWidgets();
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_PAGEUP || event.key() == InputConstants.KEY_LEFT) {
            open(spread - 1);
            return true;
        }
        if (event.key() == InputConstants.KEY_PAGEDOWN || event.key() == InputConstants.KEY_RIGHT) {
            open(spread + 1);
            return true;
        }
        if (minecraft.options.keyInventory.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double across, double up) {
        open(spread - (int) Math.signum(up));
        return true;
    }

    /** Whoever doesn't want to wait for the ink clicks. */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDouble) {
        opened = Math.min(opened, age - Pen.WRITING_TIME);
        return super.mouseClicked(event, isDouble);
    }

    // Drawing

    private float partialTick() {
        return minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        int x = left();
        int y = top();
        graphics.blit(GuiPipeline.TEXTURED, BOOK, x + BOOK_X, y + BOOK_Y, 0, 0, 316, 204, 316, 204);
        if (pages.isTorn(spread())) {
            graphics.blit(GuiPipeline.TEXTURED, TORN, x + Pen.RIGHT - 9, y + PAPER_Y - 1, 0, 0, 48, 194, 48, 194);
        }
        pen.draw(graphics, age - opened + partialTick());
    }

    /** A strip of cloth between the pages. That of the open chapter lies on the paper, the others disappear behind its edge. */
    private final class RibbonButton extends Button {
        private final int number;
        private final Chapter chapter;
        private final boolean isOpen;

        private RibbonButton(int number) {
            super(left() + Chapter.ribbonX(number), top() + 2, RIBBON_WIDTH, PAPER_Y - 2, Chapter.ALL.get(number).title(), button -> openChapter(number), DEFAULT_NARRATION);
            this.number = number;
            chapter = Chapter.ALL.get(number);
            isOpen = spread().chapter() == number;
            setTooltip(Tooltip.create(getMessage()));
        }

        /** From 0 to 1 and back, twice, and then nothing for a while. */
        private float pulse() {
            if (pages.spreads.stream().noneMatch(one -> one.chapter() == number && !news(one).isEmpty())) {
                return 0;
            }
            float time = (age + partialTick()) % PULSE;
            return time < 2 * BUMP ? (float) Math.sin(time % BUMP / BUMP * Math.PI) : 0;
        }

        private void strip(GuiGraphicsExtractor graphics, int y, int v, int height, int color) {
            graphics.blit(GuiPipeline.TEXTURED, chapter.ribbons(), getX(), y, chapter.u(), v, RIBBON_WIDTH + 1, height, chapter.ribbonsWidth(), chapter.ribbonsHeight(), color);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            float pulse = pulse();
            int y = top() + 9 - Math.round(pulse * 5) - (isHighlighted() && !isOpen ? 1 : 0);
            if (isOpen) {
                strip(graphics, top() + 2, CLOSED + 1 + CLOSED + 1, OPEN, -1);
                return;
            }
            graphics.enableScissor(getX(), 0, getRight(), top() + PAPER_Y);
            strip(graphics, y, 0, CLOSED, -1);
            if (pulse > 0) {
                strip(graphics, y, CLOSED + 1, CLOSED, (int) (pulse * 200) << 24 | 0xFFFFFF);
            }
            graphics.disableScissor();
        }

        @Override
        public void playDownSound(SoundManager sounds) {
            // The page that turns is heard instead.
        }
    }
}
