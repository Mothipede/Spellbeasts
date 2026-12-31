package dev.spellbeasts.client.bestiary;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.bestiary.Bestiary;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.PlainTextButton;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** The game's own book screen, bound in leather, with the beasts standing on their pages. */
final class BestiaryScreen extends BookViewScreen {
    private static final Identifier BOOK = Spellbeasts.id("textures/gui/bestiary.png");
    private static final int BOOK_WIDTH = 146;
    private static final int BOOK_HEIGHT = 180;
    private static final int TOP = 2;
    private static final int PICTURE_TOP = TOP + 26;
    private static final int PICTURE_HEIGHT = 48;
    private static final int BOSS_PICTURE_HEIGHT = 9 * BestiaryPages.BOSS_PICTURE_LINES - 4;
    private static final int NIGHT = 0xFF14121F;
    private static final int GOLD = 0xFFC28F2A;
    private static final int BRIGHT_GOLD = 0xFFFBE58C;

    private final Player reader;
    private Bestiary known;
    private BestiaryPages written;
    private int page;
    /** The beast on this page, made only to be drawn. */
    private @Nullable Entity model;
    private int age;

    BestiaryScreen(Player reader) {
        this(reader, Bestiary.of(reader));
    }

    private BestiaryScreen(Player reader, Bestiary known) {
        this(reader, known, new BestiaryPages(known, reader.registryAccess()));
    }

    private BestiaryScreen(Player reader, Bestiary known, BestiaryPages written) {
        super(new BookAccess(written.pages));
        this.reader = reader;
        this.known = known;
        this.written = written;
    }

    private void open(int page) {
        this.page = page;
        BeastType<?> type = written.pictures.get(page);
        model = type == null ? null : type.entity().create(reader.level(), EntitySpawnReason.LOAD);
        if (model != null) {
            // It is in no world, which would give it a number, and the game refuses to draw anything without one.
            model.setId(-1);
        }
    }

    // The game's screen keeps its page to itself, so it is counted along here.

    @Override
    public boolean setPage(int page) {
        boolean isTurned = super.setPage(page);
        if (isTurned) {
            open(Math.clamp(page, 0, written.pages.size() - 1));
        }
        return isTurned;
    }

    @Override
    protected void pageBack() {
        super.pageBack();
        open(Math.max(page - 1, 0));
    }

    @Override
    protected void pageForward() {
        super.pageForward();
        open(Math.min(page + 1, written.pages.size() - 1));
    }

    @Override
    protected void init() {
        super.init();
        Component contents = Component.translatable("spellbeasts.bestiary.contents").withColor(BestiaryPages.LINK).withoutShadow();
        addRenderableWidget(new PlainTextButton((width - font.width(contents)) / 2 - 5, TOP + 160, font.width(contents), 9, contents,
                button -> forcePage(0), font));
    }

    @Override
    public void tick() {
        age++;
        // The world goes on while the book is open.
        if (Bestiary.of(reader) != known) {
            known = Bestiary.of(reader);
            written = new BestiaryPages(known, reader.registryAccess());
            setBookAccess(new BookAccess(written.pages));
            open(page);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        int left = (width - 192) / 2 + 20;
        graphics.blit(GuiPipeline.TEXTURED, BOOK, left, TOP, 0, 0, BOOK_WIDTH, BOOK_HEIGHT, BOOK_WIDTH, BOOK_HEIGHT);
        if (model != null) {
            boolean isBoss = written.pictures.get(page).isBoss();
            if (isBoss) {
                frame(graphics, left + 10, PICTURE_TOP, left + BOOK_WIDTH - 10, PICTURE_TOP + BOSS_PICTURE_HEIGHT);
            }
            drawModel(graphics, left + 10, PICTURE_TOP, isBoss ? BOSS_PICTURE_HEIGHT : PICTURE_HEIGHT);
        }
    }

    /** A spell boss stands before the night, in a golden frame. */
    private static void frame(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom) {
        graphics.fill(left, top, right, bottom, GOLD);
        graphics.fill(left + 1, top + 1, right - 1, bottom - 1, NIGHT);
        for (int x : new int[] {left - 1, right - 2}) {
            for (int y : new int[] {top - 1, bottom - 2}) {
                graphics.fill(x, y, x + 3, y + 3, BRIGHT_GOLD);
            }
        }
    }

    /** It turns slowly. */
    private void drawModel(GuiGraphicsExtractor graphics, int x, int y, int height) {
        model.tickCount = age;
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        if (minecraft.getEntityRenderDispatcher().getRenderer(model).createRenderState(model, partialTick)
                instanceof LivingEntityRenderState state) {
            state.shadowPieces.clear();
            state.outlineColor = 0;
            // Room for antlers, wings and tails, which stand out of the box in which it can be hit.
            float size = Math.min(height / (state.boundingBoxHeight / state.scale * 1.7F),
                    (BOOK_WIDTH - 20) / (state.boundingBoxWidth / state.scale * 2.2F));
            state.scale = 1;
            state.bodyRot = 215 + (age + partialTick) * 1.5F;
            state.yRot = 0;
            state.xRot = 0;
            graphics.entity(state, size, new Vector3f(0, (height / 2F - 3) / size, 0), new Quaternionf().rotateZ((float) Math.PI), null,
                    x, y, x + BOOK_WIDTH - 20, y + height);
        }
    }
}
