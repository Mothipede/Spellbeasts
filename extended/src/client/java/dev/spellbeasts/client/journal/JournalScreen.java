package dev.spellbeasts.client.journal;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.item.WeaponKind;
import dev.spellbeasts.journal.Journal;
import dev.spellbeasts.journal.Page;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * An open book: every creature on the left, what the player knows about the chosen one on the right. It only shows; the server
 * writes. Creatures come from the registries, and one without a text simply has fewer lines.
 */
final class JournalScreen extends Screen {
    private static final int BOOK_WIDTH = 292;
    private static final int BOOK_HEIGHT = 180;
    private static final int TAB_HEIGHT = 14;
    /** The free area of a page, from the corner of the book. */
    private static final int LEFT_PAGE = 14;
    private static final int RIGHT_PAGE = 158;
    private static final int PAGE_TOP = 12;
    private static final int PAGE_WIDTH = 120;

    private static final int HEADS_IN_ROW = 5;
    private static final int HEAD = 22;
    private static final int HEAD_STEP = 24;
    /** As many as fit above the arrows. */
    private static final int HEADS_ON_PAGE = 6 * HEADS_IN_ROW;

    private static final int LINE = 9;
    private static final int TEXT_TOP = PAGE_TOP + 13;
    private static final int LINES = 14;
    private static final int PICTURE_HEIGHT = 48;
    /** The first text page of a creature has its picture on top. */
    private static final int LINES_BELOW_PICTURE = 8;
    private static final int BUTTONS_TOP = 153;

    private static final int INK = 0xFF33261A;
    private static final int LABEL = 0x8A4B1F;
    private static final int PENCIL = 0x6F675C;

    /** A leaf of the book, chosen with the tabs on its upper edge. */
    private enum Tab {
        BEASTS, OTHERS, PAIRS;

        private Component title() {
            return Component.translatable("spellbeasts.journal.tab." + name().toLowerCase(Locale.ROOT));
        }
    }

    /** Something with a page of its own. {@code beast} is null for Binders and Elders. */
    private record Subject(Identifier id, EntityType<?> entity, @Nullable BeastType<?> beast) {
    }

    private final Player reader;
    private final List<Subject> beasts = new ArrayList<>();
    private final List<Subject> others = new ArrayList<>();
    private Journal journal;
    private Tab tab;
    private @Nullable Subject chosen;
    /** The chosen creature, made only to be drawn. Null while the player hasn't met it. */
    private @Nullable Entity model;
    /** What is written, cut into pieces that fit on a page. */
    private final List<List<FormattedCharSequence>> text = new ArrayList<>();
    private Component narration = CommonComponents.EMPTY;
    private int textPage;
    private int headPage;
    private int age;

    JournalScreen(Player reader) {
        super(Component.translatable("item.spellbeasts.journal"));
        this.reader = reader;
        journal = Journal.of(reader);
        for (BeastType<?> type : BeastTypes.all()) {
            beasts.add(new Subject(type.id(), type.entity(), type));
        }
        // They can register in another order at the next start, and a page should stay where the player found it. The curses come last.
        beasts.sort(Comparator.comparing((Subject subject) -> BeastTraits.of(subject.beast).curse()).thenComparing(Subject::id));
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (id.getNamespace().equals(Spellbeasts.MOD_ID) && BeastTypes.get(id) == null && Language.getInstance().has(textKey(id, "trick"))) {
                others.add(new Subject(id, type, null));
            }
        }
        Identifier latest = journal.latest().orElse(null);
        tab = others.stream().anyMatch(subject -> subject.id.equals(latest)) ? Tab.OTHERS : Tab.BEASTS;
        chosen = subjects().stream().filter(subject -> subject.id.equals(latest)).findFirst()
                .orElseGet(() -> subjects().isEmpty() ? null : subjects().getFirst());
        headPage = headPageOf(chosen);
    }

    private static String textKey(Identifier id, String part) {
        return "journal." + id.toLanguageKey() + "." + part;
    }

    private List<Subject> subjects() {
        return switch (tab) {
            case BEASTS -> beasts;
            case OTHERS -> others;
            case PAIRS -> List.of();
        };
    }

    private Page page(Subject subject) {
        return journal.page(subject.id);
    }

    /** Whether the player knows what it is: from a fight, or because somebody gave them one. */
    private static boolean isMet(Page page) {
        return page.has(Page.Note.MET) || page.level() > 0;
    }

    private int left() {
        return (width - BOOK_WIDTH) / 2;
    }

    /** The tabs stand out above the book, and a button is below it. */
    private int top() {
        return (height - TAB_HEIGHT - BOOK_HEIGHT - 24) / 2 + TAB_HEIGHT;
    }

    @Override
    protected void init() {
        write();
        int x = left() + LEFT_PAGE;
        List<Tab> tabs = new ArrayList<>(List.of(Tab.BEASTS));
        if (!others.isEmpty()) {
            tabs.add(Tab.OTHERS);
        }
        if (!journal.pairs().isEmpty()) {
            tabs.add(Tab.PAIRS);
        }
        if (tabs.size() > 1) {
            for (Tab each : tabs) {
                TabButton button = addRenderableWidget(new TabButton(x, top() - TAB_HEIGHT, each));
                x += button.getWidth() + 2;
            }
        }
        int firstHead = headPage * HEADS_ON_PAGE;
        int lastHead = Math.min(firstHead + HEADS_ON_PAGE, subjects().size());
        for (int i = firstHead; i < lastHead; i++) {
            int place = i - firstHead;
            addRenderableWidget(new HeadButton(left() + LEFT_PAGE + place % HEADS_IN_ROW * HEAD_STEP,
                    top() + PAGE_TOP + place / HEADS_IN_ROW * HEAD_STEP, subjects().get(i)));
        }
        if (firstHead > 0) {
            addRenderableWidget(new PageButton(left() + LEFT_PAGE, top() + BUTTONS_TOP, false, button -> turnHeads(-1), true));
        }
        if (lastHead < subjects().size()) {
            addRenderableWidget(new PageButton(left() + LEFT_PAGE + PAGE_WIDTH - 23, top() + BUTTONS_TOP, true, button -> turnHeads(1), true));
        }
        if (textPage > 0) {
            addRenderableWidget(new PageButton(left() + RIGHT_PAGE, top() + BUTTONS_TOP, false, button -> turn(-1), true));
        }
        if ((textPage + 1) * columns() < text.size()) {
            addRenderableWidget(new PageButton(left() + RIGHT_PAGE + PAGE_WIDTH - 23, top() + BUTTONS_TOP, true, button -> turn(1), true));
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds((width - 200) / 2, top() + BOOK_HEIGHT + 4, 200, 20).build());
    }

    /** The pairs fill both pages, everything else only the right one. */
    private int columns() {
        return tab == Tab.PAIRS ? 2 : 1;
    }

    private void turn(int pages) {
        textPage += pages;
        rebuildWidgets();
    }

    private int headPageOf(@Nullable Subject subject) {
        return subject == null ? 0 : Math.max(0, subjects().indexOf(subject)) / HEADS_ON_PAGE;
    }

    /** What is written on the right stays. */
    private void turnHeads(int pages) {
        headPage += pages;
        rebuildWidgets();
    }

    private void open(Tab tab, @Nullable Subject subject) {
        this.tab = tab;
        headPage = headPageOf(subject);
        chosen = subject;
        textPage = 0;
        rebuildWidgets();
    }

    @Override
    public void tick() {
        age++;
        // The world may go on while the book is open.
        if (Journal.of(reader) != journal) {
            journal = Journal.of(reader);
            rebuildWidgets();
        }
    }

    // What it says

    /** Puts together the text for what is chosen. */
    private void write() {
        List<Component> paragraphs = new ArrayList<>();
        if (tab == Tab.PAIRS) {
            for (Component pair : journal.pairs().values()) {
                // With an empty line below, which has to be a space: without any text there would be no line.
                paragraphs.add(pair.copy().append("\n "));
            }
        } else if (chosen != null) {
            describe(chosen, page(chosen), paragraphs);
        }
        model = tab != Tab.PAIRS && chosen != null && isMet(page(chosen)) ? chosen.entity.create(reader.level(), EntitySpawnReason.LOAD) : null;
        if (model != null) {
            // It is in no world, which would give it a number, and the game refuses to draw anything without one.
            model.setId(-1);
        }
        narration = CommonComponents.joinLines(paragraphs);

        text.clear();
        int room = 0;
        for (Component paragraph : paragraphs) {
            List<FormattedCharSequence> lines = font.split(paragraph, PAGE_WIDTH);
            // One that doesn't fit begins on the next page, so that nobody has to turn it in the middle of a sentence.
            if (lines.size() > room) {
                room = text.isEmpty() && tab != Tab.PAIRS ? LINES_BELOW_PICTURE : LINES;
                text.add(new ArrayList<>());
            }
            text.getLast().addAll(lines);
            room -= lines.size();
        }
        textPage = Math.min(textPage, Math.max(0, (text.size() - 1) / columns()));
    }

    private static void describe(Subject subject, Page page, List<Component> paragraphs) {
        if (!page.has(Page.Note.TRACKED) && !isMet(page)) {
            paragraphs.add(pencil(Component.translatable(subject.beast == null ? "spellbeasts.journal.empty.others"
                    : "spellbeasts.journal.empty")));
            return;
        }
        if (Language.getInstance().has(textKey(subject.id, "signs"))) {
            paragraphs.add(labelled("signs", Component.translatable(textKey(subject.id, "signs"))));
        }
        if (subject.beast != null && BeastTraits.of(subject.beast).bait() != null) {
            // Already with its first track, so that a player can call the next one.
            paragraphs.add(labelled("bait", Component.translatable("spellbeasts.journal.bait.throw",
                    new ItemStack(BeastTraits.of(subject.beast).bait()).getHoverName())));
        }
        if (isMet(page) && Language.getInstance().has(textKey(subject.id, "trick"))) {
            paragraphs.add(labelled("trick", page.has(Page.Note.TRICK) ? Component.translatable(textKey(subject.id, "trick"))
                    : pencil(Component.translatable(page.has(Page.Note.HINT) ? textKey(subject.id, "hint")
                            : "spellbeasts.journal.trick.unknown"))));
        }
        if (isMet(page) && Language.getInstance().has(textKey(subject.id, "enchantments"))) {
            paragraphs.add(labelled("enchantments", Component.translatable(textKey(subject.id, "enchantments"))));
        }
        if (page.has(Page.Note.LOST) && !page.has(Page.Note.TAKEN)) {
            paragraphs.add(Component.translatable("spellbeasts.journal.lost"));
        }
        if (page.has(Page.Note.LIMPED) && !page.has(Page.Note.TAKEN)) {
            paragraphs.add(Component.translatable("spellbeasts.journal.limped"));
        }
        if (subject.beast != null && page.level() > 0) {
            describePowers(subject.beast, page, paragraphs);
        }
        // Nobody would guess which two make a pair, and every try costs a hunt.
        if (page.has(Page.Note.TAKEN) && Language.getInstance().has(textKey(subject.id, "pair"))) {
            paragraphs.add(pencil(Component.translatable(textKey(subject.id, "pair"))));
        }
    }

    /** A line for each kind of item in which the player has used its power, and the names of those they haven't tried. */
    private static void describePowers(BeastType<?> beast, Page page, List<Component> paragraphs) {
        List<Component> untried = new ArrayList<>();
        for (Family family : Family.values()) {
            if (page.families().contains(family)) {
                paragraphs.add(labelled("family." + family.key(), BeastTraits.of(beast).power().describe(beast, family, page.level())));
                if (family == Family.ARMOUR) {
                    describePieces(beast, page.level(), paragraphs);
                }
                describeWeapons(beast, family, page.level(), paragraphs);
            } else {
                untried.add(Component.translatable("spellbeasts.journal.family." + family.key()));
            }
        }
        if (!untried.isEmpty()) {
            paragraphs.add(pencil(Component.translatable("spellbeasts.journal.untried",
                    ComponentUtils.formatList(untried, Component.literal(", ")))));
        }
    }

    /** A line for each piece of armour in which it does something more. */
    private static void describePieces(BeastType<?> beast, int level, List<Component> paragraphs) {
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            Component line = BeastTraits.of(beast).power().describePiece(beast, slot, level);
            if (line != null) {
                paragraphs.add(labelled("piece." + slot.getName(), line));
            }
        }
    }

    /** A line for each kind of weapon in this family in which it does something more. */
    private static void describeWeapons(BeastType<?> beast, Family family, int level, List<Component> paragraphs) {
        for (WeaponKind kind : WeaponKind.values()) {
            Component line = kind.family() == family ? BeastTraits.of(beast).power().describeWeapon(beast, kind, level) : null;
            if (line != null) {
                paragraphs.add(labelled("weapon." + kind.key(), line));
            }
        }
    }

    private static Component labelled(String label, Component text) {
        return Component.translatable("spellbeasts.tooltip.beast",
                Component.translatable("spellbeasts.journal." + label).withColor(LABEL), text);
    }

    private static Component pencil(MutableComponent text) {
        return text.withColor(PENCIL);
    }

    private static Component nameOf(Subject subject, Page page) {
        if (!isMet(page)) {
            return Component.translatable(page.has(Page.Note.TRACKED) ? "spellbeasts.journal.tracked" : "spellbeasts.journal.unknown");
        }
        Component name = subject.entity.getDescription();
        return page.level() == 0 ? name : Component.translatable("spellbeasts.beast_with_level", name,
                Component.translatable("enchantment.level." + page.level()));
    }

    @Override
    public Component getNarrationMessage() {
        Component heading = tab == Tab.PAIRS || chosen == null ? tab.title() : nameOf(chosen, page(chosen));
        return CommonComponents.joinLines(super.getNarrationMessage(), heading, narration);
    }

    // How it looks

    private static Identifier sprite(String name) {
        return Spellbeasts.id("journal/" + name);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        graphics.blitSprite(GuiPipeline.TEXTURED, sprite(journal.isComplete() ? "book_gold" : "book"), left(), top(), BOOK_WIDTH, BOOK_HEIGHT);
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        int right = left() + RIGHT_PAGE;
        if (tab == Tab.PAIRS) {
            drawText(graphics, textPage * 2, left() + LEFT_PAGE, top() + PAGE_TOP);
            drawText(graphics, textPage * 2 + 1, right, top() + PAGE_TOP);
            return;
        }
        if (tab == Tab.BEASTS) {
            Component count = Component.translatable("spellbeasts.journal.count", journal.count(Page.Note.TAKEN), Journal.counted().size());
            drawCentred(graphics, count, left() + LEFT_PAGE, top() + BUTTONS_TOP + 3);
        }
        if (chosen == null) {
            return;
        }
        Page page = page(chosen);
        drawCentred(graphics, nameOf(chosen, page), right, top() + PAGE_TOP);
        if (textPage > 0) {
            drawText(graphics, textPage, right, top() + TEXT_TOP);
        } else {
            drawPicture(graphics, page, right, top() + TEXT_TOP);
            drawText(graphics, 0, right, top() + TEXT_TOP + PICTURE_HEIGHT + 3);
        }
        if (chosen.beast != null) {
            drawMark(graphics, page.has(Page.Note.TAKEN), "taken", right + PAGE_WIDTH / 2 - 12);
            drawMark(graphics, page.has(Page.Note.CLEAN), "clean", right + PAGE_WIDTH / 2 + 3);
        }
    }

    private void drawCentred(GuiGraphicsExtractor graphics, Component line, int pageX, int y) {
        graphics.text(font, line, pageX + (PAGE_WIDTH - font.width(line)) / 2, y, INK, false);
    }

    private void drawText(GuiGraphicsExtractor graphics, int index, int x, int y) {
        if (index < text.size()) {
            for (FormattedCharSequence line : text.get(index)) {
                graphics.text(font, line, x, y, INK, false);
                y += LINE;
            }
        }
    }

    /** One of the two marks at the foot of the page, faint until it is earned. */
    private void drawMark(GuiGraphicsExtractor graphics, boolean earned, String name, int x) {
        int y = top() + BUTTONS_TOP + 2;
        graphics.blitSprite(GuiPipeline.TEXTURED, sprite(name), x, y, 9, 9, earned ? 1 : 0.2F);
        if (graphics.mouseX() >= x && graphics.mouseX() < x + 9 && graphics.mouseY() >= y && graphics.mouseY() < y + 9) {
            graphics.setTooltipForNextFrame(Component.translatable("spellbeasts.journal." + (earned ? "" : "not_") + name),
                    graphics.mouseX(), graphics.mouseY());
        }
    }

    /** The creature, standing at the bottom and turning slowly. Only its print while the player hasn't seen more than that. */
    private void drawPicture(GuiGraphicsExtractor graphics, Page page, int x, int y) {
        if (model == null) {
            String name = page.has(Page.Note.TRACKED) ? "print" : "smudge";
            graphics.blitSprite(GuiPipeline.TEXTURED, sprite(name), x + PAGE_WIDTH / 2 - 16, y + 8, 32, 32, page.has(Page.Note.TRACKED) ? INK : -1);
            return;
        }
        model.tickCount = age;
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        if (minecraft.getEntityRenderDispatcher().getRenderer(model).createRenderState(model, partialTick)
                instanceof LivingEntityRenderState state) {
            state.shadowPieces.clear();
            state.outlineColor = 0;
            float bodyHeight = state.boundingBoxHeight / state.scale;
            // Room above for antlers and wings, which stand out of the box in which it can be hit.
            float tall = bodyHeight * 1.5F;
            // As long as it is wide twice, so that a wolf seen from the side still fits.
            float length = state.boundingBoxWidth / state.scale * 2.2F;
            state.scale = 1;
            state.bodyRot = 215 + (age + partialTick) * 1.5F;
            state.yRot = 0;
            state.xRot = 0;
            float size = Math.min(PICTURE_HEIGHT / tall, PAGE_WIDTH / length);
            graphics.entity(state, size, new Vector3f(0, (PICTURE_HEIGHT / 2F - 2) / size, 0), new Quaternionf().rotateZ((float) Math.PI), null,
                    x, y, x + PAGE_WIDTH, y + PICTURE_HEIGHT);
        }
    }

    /** One creature on the left page: a smudge, its print, its print in colour, or its painted head. */
    private final class HeadButton extends Button {
        private final Subject subject;

        private HeadButton(int x, int y, Subject subject) {
            super(x, y, HEAD, HEAD, nameOf(subject, page(subject)), button -> open(tab, subject), DEFAULT_NARRATION);
            this.subject = subject;
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            if (subject == chosen || isHighlighted()) {
                graphics.fill(getX() - 1, getY() - 1, getRight() + 1, getBottom() + 1, subject == chosen ? 0x40332010 : 0x20332010);
            }
            Page page = page(subject);
            // Binders and Elders can't be taken, so theirs is painted at once.
            if (page.has(Page.Note.TAKEN) || subject.beast == null && isMet(page)) {
                graphics.blitSprite(GuiPipeline.TEXTURED, sprite(head()), getX(), getY(), HEAD, HEAD);
            } else if (isMet(page)) {
                small(graphics, "print", ARGB.opaque(subject.beast.color()));
            } else if (page.has(Page.Note.TRACKED)) {
                small(graphics, "print", INK);
            } else {
                small(graphics, "smudge", -1);
            }
        }

        private void small(GuiGraphicsExtractor graphics, String name, int color) {
            graphics.blitSprite(GuiPipeline.TEXTURED, sprite(name), getX() + 3, getY() + 3, 16, 16, color);
        }

        /** All Binders wear the same hood, and Hundredhide is painted as the wolf, its first shape. */
        private String head() {
            String path = subject.id.getPath();
            return path.startsWith("binder_") ? "binder" : path.equals("hundredhide") ? "hundredhide_wolf" : path;
        }
    }

    private final class TabButton extends Button {
        private final Tab leaf;

        private TabButton(int x, int y, Tab leaf) {
            // It reaches a little behind the edge of the book.
            super(x, y, font.width(leaf.title()) + 10, TAB_HEIGHT + 2, leaf.title(),
                    button -> open(leaf, leaf == Tab.OTHERS ? others.getFirst() : leaf == Tab.BEASTS ? beasts.getFirst() : null),
                    DEFAULT_NARRATION);
            this.leaf = leaf;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            graphics.blitSprite(GuiPipeline.TEXTURED, sprite(leaf == tab ? "tab_open" : "tab"), getX(), getY(), getWidth(), getHeight());
            graphics.text(font, getMessage(), getX() + 5, getY() + 4, INK, false);
        }
    }
}
