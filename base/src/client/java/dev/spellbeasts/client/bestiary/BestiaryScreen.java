package dev.spellbeasts.client.bestiary;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.scorpion.Scorpion;
import dev.spellbeasts.beast.thousandshard.Thousandshard;
import dev.spellbeasts.bestiary.Bestiary;
import dev.spellbeasts.bestiary.BestiaryItem;
import dev.spellbeasts.bestiary.LorePageItem;
import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.map.MapsModule;
import dev.spellbeasts.rune.RuneItems;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.ItemLike;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * An open book. In every chapter the left page lists what there is, and the right one tells about what is chosen: a box for
 * everything there is to know, and its text once the player knows it.
 */
final class BestiaryScreen extends Screen {
    private static final int BOOK_WIDTH = 292;
    private static final int BOOK_HEIGHT = 180;
    private static final int TAB_WIDTH = 24;
    private static final int TAB_HEIGHT = 20;
    /** The free area of both pages, from the corner of the book. */
    private static final int LEFT_PAGE = 14;
    private static final int RIGHT_PAGE = 158;
    private static final int PAGE_TOP = 12;
    private static final int PAGE_WIDTH = 120;
    private static final int BELOW_TITLE = 13;
    private static final int LINE = 9;
    private static final int ARROWS_TOP = 153;

    private static final int HEAD = 22;
    private static final int HEADS_IN_ROW = 5;
    private static final int PICTURE_HEIGHT = 54;
    private static final int ENCHANTMENTS_ON_PAGE = 14;

    private static final int INK = 0xFF33261A;
    private static final int FAINT = 0xFF8A7A62;
    private static final int LINK = 0xFF7A3B12;
    private static final int LEGEND = 0xFF5B2A86;
    private static final int SHADOW = 0x70201408;
    private static final int NIGHT = 0xFF14121F;
    private static final int GOLD = 0xFFC28F2A;
    private static final int BRIGHT_GOLD = 0xFFFBE58C;

    private enum Chapter {
        BEASTS, LEGENDS, ENCHANTMENTS, PLACES, LORE, GUIDE;

        private Component title() {
            return text("chapter." + name().toLowerCase(Locale.ROOT));
        }

        private ItemStack icon() {
            ItemLike icon = switch (this) {
                case BEASTS -> Items.BONE;
                case LEGENDS -> Items.NETHER_STAR;
                case ENCHANTMENTS -> Items.ENCHANTED_BOOK;
                case PLACES -> MapsModule.LAIR_MAP;
                case LORE -> LorePageItem.ITEM;
                case GUIDE -> RuneItems.RUNE;
            };
            return new ItemStack(icon);
        }
    }

    private record Line(FormattedCharSequence text, int x, int y, int color) {
    }

    private record Icon(ItemStack stack, int x, int y) {
    }

    // The book opens where it was closed.
    private static Chapter chapter = Chapter.BEASTS;
    private static final Map<Chapter, Integer> CHOSEN = new LinkedHashMap<>();

    private final Player reader;
    private final List<BeastType<?>> beasts;
    private final List<BeastType<?>> bosses;
    private final Map<ResourceKey<Enchantment>, List<BeastType<?>>> givers = new LinkedHashMap<>();
    private final List<ResourceKey<Enchantment>> enchantments;
    private Bestiary known;
    /** Which part of the list of enchantments is open. */
    private int part;
    private boolean showsRare;
    private boolean isComplete;
    private final List<Line> lines = new ArrayList<>();
    private final List<Icon> icons = new ArrayList<>();
    /** Whoever stands on a page, made only to be drawn. */
    private @Nullable Entity model;
    private int modelPage;
    private int modelHeight;
    private int age;

    BestiaryScreen(Player reader) {
        super(Component.translatable("item.spellbeasts.bestiary"));
        this.reader = reader;
        known = Bestiary.of(reader);
        // They can register in another order at the next start, and a beast should stay where the player found it.
        beasts = sorted(BeastTypes.all().stream().filter(type -> type.group() != null));
        bosses = sorted(BeastTypes.all().stream().filter(BeastType::isBoss));
        Stream.concat(beasts.stream(), bosses.stream()).forEach(type -> giftsOf(type).forEach(gift -> givers.computeIfAbsent(gift, key -> new ArrayList<>()).add(type)));
        enchantments = givers.keySet().stream().sorted(Comparator.comparing(gift -> nameOf(gift).getString())).toList();
        part = chosen(Chapter.ENCHANTMENTS) / ENCHANTMENTS_ON_PAGE;
    }

    private static List<BeastType<?>> sorted(Stream<? extends BeastType<?>> types) {
        return types.<BeastType<?>>map(type -> type).sorted(Comparator.comparing(BeastType::id)).toList();
    }

    /** Those of the lairs in the Nether too. */
    private static List<ResourceKey<Enchantment>> giftsOf(BeastType<?> type) {
        return Stream.concat(type.gives().stream(), type.givesInNether().stream()).distinct().toList();
    }

    // Turning the pages

    private static int chosen(Chapter in) {
        return CHOSEN.getOrDefault(in, 0);
    }

    private void open(Chapter in, int choice) {
        chapter = in;
        CHOSEN.put(in, choice);
        showsRare = false;
        if (in == Chapter.ENCHANTMENTS) {
            part = choice / ENCHANTMENTS_ON_PAGE;
        }
        rebuildWidgets();
    }

    private void open(BeastType<?> type) {
        open(type.isBoss() ? Chapter.LEGENDS : Chapter.BEASTS, (type.isBoss() ? bosses : beasts).indexOf(type));
    }

    @Override
    public void tick() {
        age++;
        // The world goes on while the book is open.
        if (Bestiary.of(reader) != known) {
            known = Bestiary.of(reader);
            rebuildWidgets();
        }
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
        lines.clear();
        icons.clear();
        model = null;
        isComplete = knowsAll();
        for (Chapter each : Chapter.values()) {
            addRenderableWidget(new TabButton(left() + LEFT_PAGE + each.ordinal() * (TAB_WIDTH + 2), top() - TAB_HEIGHT, each));
        }
        int x = left() + LEFT_PAGE;
        int right = left() + RIGHT_PAGE;
        int y = top() + PAGE_TOP;
        int choice = chosen(chapter);
        switch (chapter) {
            case BEASTS -> {
                title(text("beasts", beasts.stream().filter(this::isMet).count(), beasts.size()), x, y, INK);
                heads(beasts, x, y + BELOW_TITLE - 2, HEADS_IN_ROW, beasts.get(choice));
                beast(beasts.get(choice), right, y);
            }
            case LEGENDS -> {
                title(text("legends", bosses.stream().filter(this::isMet).count(), bosses.size()), x, y, LEGEND);
                heads(bosses, x + 24, y + BELOW_TITLE, 3, bosses.get(choice));
                int below = write(text("tale." + bosses.get(choice).id().getPath()).withStyle(style -> style.withItalic(true)), x, y + 66, PAGE_WIDTH, INK);
                write(text("legends.about"), x, below + 5, PAGE_WIDTH, FAINT);
                legend(bosses.get(choice), right, y);
            }
            case ENCHANTMENTS -> {
                listEnchantments(x, y);
                enchantment(enchantments.get(choice), right, y);
            }
            case PLACES -> {
                title(text("places"), x, y, INK);
                for (BeastGroup land : BeastGroup.values()) {
                    link(nameOf(land), x + 14, y + BELOW_TITLE + 2 + land.ordinal() * 12, land.ordinal() == choice ? INK : LINK, () -> open(Chapter.PLACES, land.ordinal()));
                }
                place(BeastGroup.values()[choice], right, y);
            }
            case LORE -> {
                listLore(x, y);
                lorePage(choice + 1, right, y);
            }
            case GUIDE -> guide(x, right, y);
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose()).bounds((width - 200) / 2, top() + BOOK_HEIGHT + 4, 200, 20).build());
    }

    // Beasts

    private boolean isMet(BeastType<?> type) {
        return known.knows(Bestiary.met(type));
    }

    /** Everybody has heard of the spell bosses, so their names are no secret. */
    private MutableComponent nameOf(BeastType<?> type) {
        return isMet(type) || type.isBoss() ? type.entity().getDescription().copy() : text("unknown");
    }

    /** @param types null for one that the player doesn't know of */
    private void heads(List<? extends @Nullable BeastType<?>> types, int x, int y, int inRow, @Nullable BeastType<?> open) {
        for (int i = 0; i < types.size(); i++) {
            addRenderableWidget(new HeadButton(x + i % inRow * 24 + 1, y + i / inRow * 23, types.get(i), open != null && types.get(i) == open));
        }
    }

    private void beast(BeastType<?> type, int x, int y) {
        title(nameOf(type), x, y, INK);
        stand(type.entity(), x, PICTURE_HEIGHT);
        y = write(Component.translatable("journal." + type.id().toLanguageKey() + ".signs").withStyle(style -> style.withItalic(true)), x, y + BELOW_TITLE + PICTURE_HEIGHT + 2, PAGE_WIDTH, FAINT);
        facts(type, x, y + 3);
    }

    private void legend(BeastType<?> type, int x, int y) {
        title(nameOf(type), x, y, LEGEND);
        stand(type.entity(), x, PICTURE_HEIGHT);
        facts(type, x, y + BELOW_TITLE + PICTURE_HEIGHT + 6);
    }

    /** A box for each land, each enchantment and the rare one. */
    private void facts(BeastType<?> type, int x, int y) {
        List<BeastGroup> usual = Bestiary.landsOf(type);
        for (BeastGroup land : BeastGroup.values()) {
            boolean isKnown = known.knows(Bestiary.livesIn(type, land));
            // The bull of the grasslands may stand in a meadow, high up in the mountains.
            if (isKnown || usual.contains(land)) {
                y = box(isKnown, isKnown ? nameOf(land) : text("land"), x, y, () -> open(Chapter.PLACES, land.ordinal()));
            }
        }
        for (ResourceKey<Enchantment> gift : giftsOf(type)) {
            boolean isKnown = known.knows(Bestiary.gives(type, gift));
            y = box(isKnown, isKnown ? nameOf(gift) : text("enchantment"), x, y, () -> open(Chapter.ENCHANTMENTS, enchantments.indexOf(gift)));
        }
        boolean isKnown = known.knows(Bestiary.metRare(type));
        box(isKnown, text(!isKnown ? type.isBoss() ? "golden.unknown" : "rare.unknown" : showsRare ? "rare.back" : type.isBoss() ? "golden" : "rare"), x, y, () -> {
            showsRare = !showsRare;
            rebuildWidgets();
        });
    }

    // Enchantments

    private MutableComponent nameOf(ResourceKey<Enchantment> gift) {
        return reader.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(gift).map(one -> plain(one.value().description()))
                .orElseGet(() -> Component.literal(gift.identifier().getPath()));
    }

    private List<BeastType<?>> knownGivers(ResourceKey<Enchantment> gift) {
        return givers.get(gift).stream().filter(type -> known.knows(Bestiary.gives(type, gift))).toList();
    }

    private void listEnchantments(int x, int y) {
        title(text("enchantments", enchantments.stream().filter(gift -> !knownGivers(gift).isEmpty()).count(), enchantments.size()), x, y, INK);
        int first = part * ENCHANTMENTS_ON_PAGE;
        int last = Math.min(first + ENCHANTMENTS_ON_PAGE, enchantments.size());
        for (int i = first; i < last; i++) {
            int index = i;
            boolean isHad = !knownGivers(enchantments.get(i)).isEmpty();
            int color = i == chosen(Chapter.ENCHANTMENTS) ? INK : isHad ? LINK : FAINT;
            link(boxText(isHad).append(nameOf(enchantments.get(i))), x, y + BELOW_TITLE - 1 + (i - first) * LINE, color, () -> open(Chapter.ENCHANTMENTS, index));
        }
        if (part > 0) {
            addRenderableWidget(new PageButton(x, top() + ARROWS_TOP, false, button -> turn(-1), true));
        }
        if (last < enchantments.size()) {
            addRenderableWidget(new PageButton(x + PAGE_WIDTH - 23, top() + ARROWS_TOP, true, button -> turn(1), true));
        }
    }

    private void turn(int parts) {
        part += parts;
        rebuildWidgets();
    }

    private void enchantment(ResourceKey<Enchantment> gift, int x, int y) {
        title(nameOf(gift), x, y, INK);
        int levels = reader.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(gift).map(one -> one.value().getMaxLevel()).orElse(1);
        y = write(text("levels", Component.translatable("enchantment.level." + levels)), x, y + BELOW_TITLE, PAGE_WIDTH, FAINT);
        y = write(text("givers"), x, y + 6, PAGE_WIDTH, INK) + 3;
        List<BeastType<?>> known = knownGivers(gift);
        for (int i = 0; i < givers.get(gift).size(); i++) {
            // The known ones first, or their place would tell which the others are.
            BeastType<?> type = i < known.size() ? known.get(i) : null;
            addRenderableWidget(new HeadButton(x + 1, y, type, false));
            if (type == null) {
                write(text("unknown"), x + 29, y + 7, PAGE_WIDTH - 29, FAINT);
            } else {
                link(nameOf(type), x + 29, y + 7, type.isBoss() ? LEGEND : LINK, () -> open(type));
            }
            y += 24;
        }
    }

    // Places

    private static MutableComponent nameOf(BeastGroup land) {
        return plain(land.displayName());
    }

    private void place(BeastGroup land, int x, int y) {
        title(nameOf(land), x, y, INK);
        boolean hasMap = known.knows(Bestiary.mapItem(land));
        ItemStack item = new ItemStack(hasMap ? land.mapItem() : MapsModule.LAIR_MAP);
        y += BELOW_TITLE + 2;
        icons.add(new Icon(item, x + 2, y));
        int below = write(hasMap ? text("map", item.getHoverName()) : text("map.unknown"), x + 24, y, PAGE_WIDTH - 24, hasMap ? INK : FAINT);
        y = write(text("living"), x, Math.max(below, y + 16) + 6, PAGE_WIDTH, INK) + 3;

        List<BeastType<?>> here = land.beasts().stream().filter(type -> known.knows(Bestiary.livesIn(type, land))).toList();
        List<BeastType<?>> shown = new ArrayList<>(here);
        while (shown.size() < land.beasts().size()) {
            shown.add(null);
        }
        heads(shown, x, y, HEADS_IN_ROW, null);
        // That a legend comes here as well is only told once it is known.
        List<BeastType<?>> passing = bosses.stream().filter(type -> known.knows(Bestiary.livesIn(type, land))).toList();
        if (!passing.isEmpty()) {
            y = write(text("passing"), x, y + (shown.size() + HEADS_IN_ROW - 1) / HEADS_IN_ROW * 23 + 6, PAGE_WIDTH, LEGEND) + 3;
            heads(passing, x, y, HEADS_IN_ROW, null);
        }
    }

    // The Archivists

    private boolean hasLore(int page) {
        return known.knows(Bestiary.lorePage(page));
    }

    private void listLore(int x, int y) {
        int found = 0;
        for (int page = 1; page <= LorePageItem.PAGES; page++) {
            int index = page - 1;
            boolean isFound = hasLore(page);
            found += isFound ? 1 : 0;
            int color = index == chosen(Chapter.LORE) ? INK : isFound ? LINK : FAINT;
            link(boxText(isFound).append(isFound ? Component.translatable("spellbeasts.lore." + page + ".title") : text("lore.missing")),
                    x, y + BELOW_TITLE + 74 + index * 13, color, () -> open(Chapter.LORE, index));
        }
        title(text("lore", found, LorePageItem.PAGES), x, y, INK);
    }

    private void lorePage(int page, int x, int y) {
        // Somebody that the page tells about stands on the left.
        EntityType<?> writer = !hasLore(page) ? BinderModule.SCRIBE : switch (page) {
            case 2 -> BinderModule.CATCHER;
            case 3 -> BinderModule.GUARD;
            case 4 -> BinderModule.KEYMASTER;
            default -> BinderModule.SCRIBE;
        };
        stand(writer, left() + LEFT_PAGE, 66);
        if (hasLore(page)) {
            title(Component.translatable("spellbeasts.lore." + page + ".title"), x, y, INK);
            write(Component.translatable("spellbeasts.lore." + page), x, y + BELOW_TITLE, PAGE_WIDTH, INK);
        } else {
            title(text("lore.missing"), x, y, FAINT);
            write(text("lore.where").withStyle(style -> style.withItalic(true)), x, y + BELOW_TITLE + 2, PAGE_WIDTH, FAINT);
        }
    }

    // How it works

    private void guide(int x, int right, int y) {
        title(text("guide"), x, y, INK);
        List<ItemLike> steps = List.of(RuneItems.FRAGMENT, RuneItems.STONE_ITEM, RuneItems.RUNE, MapsModule.LAIR_MAP, Items.ENCHANTED_BOOK, Items.EXPERIENCE_BOTTLE, BestiaryItem.ITEM);
        int pageX = x;
        int stepY = y + BELOW_TITLE + 2;
        for (int i = 0; i < steps.size(); i++) {
            Component step = text("guide." + (i + 1));
            if (pageX == x && stepY + font.split(step, PAGE_WIDTH - 22).size() * LINE > top() + ARROWS_TOP + LINE) {
                pageX = right;
                stepY = y;
            }
            icons.add(new Icon(new ItemStack(steps.get(i)), pageX, stepY));
            stepY = Math.max(write(step, pageX + 22, stepY, PAGE_WIDTH - 22, INK), stepY + 16) + 6;
        }
    }

    // What the pages are made of

    private static MutableComponent text(String key, Object... with) {
        return Component.translatable("spellbeasts.bestiary." + key, with);
    }

    /** In the ink of the page: the usual colours are made for a dark ground. */
    private static MutableComponent plain(Component text) {
        return Component.literal(text.getString());
    }

    private static MutableComponent boxText(boolean isTicked) {
        return Component.literal(isTicked ? "☑ " : "☐ ");
    }

    private void title(MutableComponent title, int x, int y, int color) {
        MutableComponent bold = title.withStyle(style -> style.withBold(true));
        lines.add(new Line(bold.getVisualOrderText(), x + (PAGE_WIDTH - font.width(bold)) / 2, y, color));
    }

    /** @return the height below it */
    private int write(Component text, int x, int y, int width, int color) {
        for (FormattedCharSequence line : font.split(text, width)) {
            lines.add(new Line(line, x, y, color));
            y += LINE;
        }
        return y;
    }

    private void link(Component text, int x, int y, int color, Runnable action) {
        addRenderableWidget(new LinkButton(x, y, text, color, action));
    }

    /** With a link as soon as it is ticked. */
    private int box(boolean isTicked, Component text, int x, int y, Runnable action) {
        MutableComponent line = boxText(isTicked).append(text);
        if (isTicked) {
            link(line, x, y, LINK, action);
        } else {
            write(line, x, y, PAGE_WIDTH, FAINT);
        }
        return y + LINE;
    }

    private void stand(EntityType<?> type, int page, int height) {
        model = type.create(reader.level(), EntitySpawnReason.LOAD);
        modelPage = page;
        modelHeight = height;
        if (model != null) {
            // It is in no world, which would give it a number, and the game refuses to draw anything without one.
            model.setId(-1);
            if (showsRare && model instanceof BeastEntity beast) {
                beast.setRare(true);
            }
        }
    }

    // Drawing

    private static Identifier sprite(String name) {
        return Spellbeasts.id("journal/" + name);
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        graphics.blitSprite(GuiPipeline.TEXTURED, sprite(isComplete ? "book_gold" : "book"), left(), top(), BOOK_WIDTH, BOOK_HEIGHT);
        if (model != null) {
            int y = top() + PAGE_TOP + BELOW_TITLE - 1;
            if (chapter == Chapter.LEGENDS) {
                frame(graphics, modelPage, y, modelPage + PAGE_WIDTH, y + modelHeight);
            }
            drawModel(graphics, modelPage, y);
        }
    }

    /** The book turns golden once there is nothing left to find out. */
    private boolean knowsAll() {
        return Stream.concat(beasts.stream(), bosses.stream()).allMatch(type -> isMet(type) && known.knows(Bestiary.metRare(type))
                && Bestiary.landsOf(type).stream().allMatch(land -> known.knows(Bestiary.livesIn(type, land)))
                && giftsOf(type).stream().allMatch(gift -> known.knows(Bestiary.gives(type, gift))))
                && Stream.of(BeastGroup.values()).allMatch(land -> known.knows(Bestiary.mapItem(land)))
                && hasLore(LorePageItem.PAGES);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        for (Line line : lines) {
            graphics.text(font, line.text, line.x, line.y, line.color, false);
        }
        for (Icon icon : icons) {
            graphics.fakeItem(icon.stack, icon.x, icon.y);
        }
        if (chapter == Chapter.PLACES) {
            for (BeastGroup land : BeastGroup.values()) {
                int x = left() + LEFT_PAGE + 2;
                int y = top() + PAGE_TOP + BELOW_TITLE + 2 + land.ordinal() * 12;
                graphics.fill(x, y, x + 8, y + 8, INK);
                graphics.fill(x + 1, y + 1, x + 7, y + 7, ARGB.opaque(land.color()));
            }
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
    private void drawModel(GuiGraphicsExtractor graphics, int x, int y) {
        model.tickCount = age;
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        if (minecraft.getEntityRenderDispatcher().getRenderer(model).createRenderState(model, partialTick)
                instanceof LivingEntityRenderState state) {
            state.shadowPieces.clear();
            state.outlineColor = 0;
            boolean isBeast = model instanceof BeastEntity;
            // Room for antlers, wings and tails, which stand out of the box in which it can be hit.
            float size = Math.min(modelHeight / (state.boundingBoxHeight / state.scale * (isBeast ? 1.7F : 1.25F)),
                    PAGE_WIDTH / (state.boundingBoxWidth / state.scale * 2.2F));
            // These two reach out further than all others.
            size *= model instanceof Scorpion ? 0.7F : model instanceof Thousandshard ? 0.85F : 1;
            state.scale = 1;
            state.bodyRot = (isBeast ? 215 : 200) + (isBeast ? (age + partialTick) * 1.5F : 0);
            state.yRot = 0;
            state.xRot = 0;
            graphics.entity(state, size, new Vector3f(0, (modelHeight / 2F - 3) / size, 0), new Quaternionf().rotateZ((float) Math.PI), null,
                    x, y, x + PAGE_WIDTH, y + modelHeight);
        }
    }

    /** The painted head of a beast that leads to its page: only its shadow before the player has met it, and a smudge if even that would tell too much. */
    private final class HeadButton extends Button {
        private final @Nullable BeastType<?> type;
        private final boolean isOpen;

        private HeadButton(int x, int y, @Nullable BeastType<?> type, boolean isOpen) {
            super(x, y, HEAD, HEAD, type == null ? text("unknown") : nameOf(type), button -> open(type), DEFAULT_NARRATION);
            this.type = type;
            this.isOpen = isOpen;
            active = type != null;
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            if (isOpen || active && isHighlighted()) {
                graphics.fill(getX() - 1, getY() - 1, getRight() + 1, getBottom() + 1, isOpen ? 0x40332010 : 0x20332010);
            }
            if (type == null) {
                graphics.blitSprite(GuiPipeline.TEXTURED, sprite("smudge"), getX() + 3, getY() + 3, 16, 16);
            } else {
                graphics.blitSprite(GuiPipeline.TEXTURED, sprite(type.id().getPath()), getX(), getY(), HEAD, HEAD, isMet(type) ? -1 : SHADOW);
            }
        }
    }

    /** Words on the page that lead somewhere, underlined while the mouse is on them. */
    private final class LinkButton extends Button {
        private final int color;

        private LinkButton(int x, int y, Component text, int color, Runnable action) {
            super(x, y, font.width(text), LINE, text, button -> action.run(), DEFAULT_NARRATION);
            this.color = color;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            graphics.text(font, getMessage(), getX(), getY(), color, false);
            if (isHighlighted()) {
                graphics.fill(getX(), getBottom() - 1, getRight(), getBottom(), color);
            }
        }
    }

    private final class TabButton extends Button {
        private final Chapter leaf;
        private final ItemStack icon;

        private TabButton(int x, int y, Chapter leaf) {
            // It reaches a little behind the edge of the book.
            super(x, y, TAB_WIDTH, TAB_HEIGHT + 2, leaf.title(), button -> open(leaf, chosen(leaf)), DEFAULT_NARRATION);
            this.leaf = leaf;
            icon = leaf.icon();
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            graphics.blitSprite(GuiPipeline.TEXTURED, sprite(leaf == chapter ? "tab_open" : "tab"), getX(), getY(), getWidth(), getHeight());
            graphics.fakeItem(icon, getX() + 4, getY() + 3);
        }
    }
}
