package dev.spellbeasts.client.bestiary;

import static dev.spellbeasts.client.bestiary.Pen.HEARD;
import static dev.spellbeasts.client.bestiary.Pen.INK;
import static dev.spellbeasts.client.bestiary.Pen.LEFT;
import static dev.spellbeasts.client.bestiary.Pen.RED;
import static dev.spellbeasts.client.bestiary.Pen.RIGHT;
import static dev.spellbeasts.client.bestiary.Pen.WIDTH;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.bestiary.ArchivistDrawing;
import dev.spellbeasts.bestiary.Bestiary;
import dev.spellbeasts.bestiary.LorePageItem;
import dev.spellbeasts.client.bestiary.Pen.Hand;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jspecify.annotations.Nullable;

/** Everything that stands in the bestiary, for one reader. The pictures come from {@code art/bestiary/paint.py}, where their sizes stand too. */
final class BestiaryPages {
    private static final int BEASTS_ON_SPREAD = 13;
    static final int DRAWING_WIDTH = 128;
    static final int DRAWING_HEIGHT = 98;
    static final int SMALL_WIDTH = 34;
    static final int SMALL_HEIGHT = 30;
    private static final int MAP_WIDTH = 126;
    private static final int MAP_HEIGHT = 92;
    private static final int FIRST_LINE = 38;
    static final int BELOW_TITLE = 60;
    private static final int BELOW_LOW_TITLE = 65;
    private static final int LAST_LINE = 206;
    /** Above each heading. */
    private static final int GAP = 6;
    private static final int ROOM_FOR_LOOKS = 4 * Hand.BODY.line;
    static final int TICK_BOX = 15;
    private static final int BOX_LINE = 12;
    private static final Identifier MAPS = Spellbeasts.id("textures/gui/bestiary/maps.png");

    /** Goes to other pages. */
    interface Reader {
        void open(int spread);

        /** Writes the same pages once more. */
        void again();
    }

    private final Player player;
    final Reader reader;
    private final List<BeastType<?>> beasts;
    private final List<BeastType<?>> legends;
    private final Map<ResourceKey<Enchantment>, List<BeastType<?>>> givers = new LinkedHashMap<>();
    final Map<BeastType<?>, Integer> spreadOf = new LinkedHashMap<>();
    final List<Spread> spreads = new ArrayList<>();
    Bestiary known;
    /** The beast that is shown as the rare one of its kind. */
    private @Nullable BeastType<?> rare;

    BestiaryPages(Player player, Reader reader) {
        this.player = player;
        this.reader = reader;
        known = Bestiary.of(player);
        beasts = sorted(BeastTypes.all().stream().filter(type -> type.group() != null));
        legends = sorted(BeastTypes.all().stream().filter(BeastType::isBoss));
        Stream.concat(beasts.stream(), legends.stream()).forEach(type -> giftsOf(type).forEach(gift -> givers.computeIfAbsent(gift, key -> new ArrayList<>()).add(type)));

        for (int i = 0; i < beasts.size(); i += BEASTS_ON_SPREAD) {
            List<BeastType<?>> some = beasts.subList(i, Math.min(i + BEASTS_ON_SPREAD, beasts.size()));
            add(Chapter.BEASTS, "beasts/" + i, Set.of(), pen -> beastList(pen, some));
        }
        beasts.forEach(type -> addBeast(Chapter.BEASTS, type));
        add(Chapter.LEGENDS, "legends", Set.of(), this::legendList);
        legends.forEach(type -> addBeast(Chapter.LEGENDS, type));
        addEnchantments();
        for (String page : LorePageItem.PAGES) {
            String find = Bestiary.lorePage(page);
            Set<String> tells = new HashSet<>(Set.of(find));
            ArchivistDrawing.of(page).forEach(part -> tells.addAll(part.finds()));
            spreads.add(new Spread(Chapter.LORE, () -> find + (known.knows(find) ? "" : "/torn") + "/" + ArchivistDrawing.of(page).stream().filter(this::isMet).count(),
                    tells, pen -> lorePage(pen, page)));
        }
        add(Chapter.MAPS, "maps", Set.of(), this::mapList);
        BeastGroup[] lands = BeastGroup.values();
        for (int i = 0; i < lands.length; i += 2) {
            BeastGroup first = lands[i];
            BeastGroup second = i + 1 < lands.length ? lands[i + 1] : null;
            add(Chapter.MAPS, "maps/" + first.getSerializedName(), Set.of(), pen -> {
                land(pen, first, LEFT);
                if (second != null) {
                    land(pen, second, RIGHT);
                }
            });
        }
        add(Chapter.HELP, "help", Set.of(), this::help);
        for (int i = 0; i < Chapter.ALL.size(); i++) {
            Chapter chapter = Chapter.ALL.get(i);
            if (chapter.pages() != null) {
                chapter.pages().add(this, i);
            }
        }
    }

    /** By name, in the language of the reader. */
    static List<BeastType<?>> sorted(Stream<? extends BeastType<?>> types) {
        return types.<BeastType<?>>map(type -> type).sorted(Comparator.comparing(type -> nameOf(type).getString())).toList();
    }

    /** Those of the lairs in the Nether too. */
    private static List<ResourceKey<Enchantment>> giftsOf(BeastType<?> type) {
        return Stream.concat(type.gives().stream(), type.givesInNether().stream()).distinct().toList();
    }

    void add(int chapter, String name, Set<String> tells, Consumer<Pen> content) {
        add(chapter, () -> name, tells, content);
    }

    /** @param name another one once the page has to be written anew */
    void add(int chapter, Supplier<String> name, Set<String> tells, Consumer<Pen> content) {
        spreads.add(new Spread(chapter, name, tells, content));
    }

    private void addBeast(int chapter, BeastType<?> type) {
        Set<String> tells = new HashSet<>(Set.of(Bestiary.met(type), Bestiary.metRare(type)));
        for (BeastGroup land : BeastGroup.values()) {
            tells.add(Bestiary.livesIn(type, land));
        }
        spreadOf.put(type, spreads.size());
        spreads.add(new Spread(chapter, () -> isMet(type) ? type.id().getPath() + "/met" : type.id().getPath(), tells, pen -> beast(pen, type)));
    }

    static MutableComponent text(String key, Object... with) {
        return Component.translatable("spellbeasts.bestiary." + key, with);
    }

    /** Which spread is the first of this chapter. */
    int startOf(int chapter) {
        int i = 0;
        while (spreads.get(i).chapter() != chapter) {
            i++;
        }
        return i;
    }

    void open(BeastType<?> type) {
        reader.open(spreadOf.get(type));
    }

    /** The next page is a usual one again. */
    void turned() {
        rare = null;
    }

    // Beasts

    boolean isMet(BeastType<?> type) {
        return known.knows(Bestiary.met(type));
    }

    static Component nameOf(BeastType<?> type) {
        return type.entity().getDescription();
    }

    static Identifier pictureOf(BeastType<?> type) {
        return type.id().withPath(path -> "textures/gui/bestiary/beast/" + path + ".png");
    }

    private void small(Pen pen, @Nullable BeastType<?> type, int middle, int y) {
        small(pen, type == null ? null : pictureOf(type), middle, y);
    }

    /** A small drawing of a beast, or a question mark. */
    void small(Pen pen, @Nullable Identifier picture, int middle, int y) {
        if (picture == null) {
            pen.question(middle, y + 14);
        } else {
            pen.picture(picture, middle - SMALL_WIDTH / 2, y, 128, 100, SMALL_WIDTH, SMALL_HEIGHT, 256, 200);
        }
    }

    /** The number on the left page. */
    static int firstPage(int spread) {
        return spread * 2 + 2;
    }

    private void beastList(Pen pen, List<BeastType<?>> some) {
        pen.title(Chapter.ALL.get(Chapter.BEASTS).title(), Chapter.BEASTS);
        for (int i = 0; i < some.size(); i++) {
            BeastType<?> type = some.get(i);
            // Four in a row, and the last one alone in the middle.
            int x = LEFT + (i == BEASTS_ON_SPREAD - 1 ? WIDTH / 2 : i % 4 * 34 + 17);
            int y = BELOW_TITLE - 2 + i / 4 * 37;
            small(pen, isMet(type) ? type : null, x, y);
            pen.area(nameOf(type), nameOf(type), x - 16, y, 32, 32, false, () -> open(type));
            nameInList(pen, type, FIRST_LINE + i * 13);
        }
    }

    private void nameInList(Pen pen, BeastType<?> type, int y) {
        nameInList(pen, nameOf(type), isMet(type), spreadOf.get(type), y);
    }

    /** On the right page, with its number. */
    void nameInList(Pen pen, Component name, boolean isKnown, int spread, int y) {
        Component number = Component.literal(String.valueOf(firstPage(spread)));
        int numberX = RIGHT + WIDTH - pen.width(Hand.BODY, number);
        pen.dots(RIGHT + pen.width(Hand.BODY, name) + 5, numberX - 4, y + 11);
        pen.line(Hand.BODY, number, numberX, y, INK);
        pen.link(Hand.BODY, name, RIGHT, y, isKnown ? INK : HEARD, () -> reader.open(spread));
    }

    private void legendList(Pen pen) {
        pen.title(Chapter.ALL.get(Chapter.LEGENDS).title(), Chapter.LEGENDS);
        for (int i = 0; i < legends.size(); i++) {
            BeastType<?> type = legends.get(i);
            int x = LEFT + 22 + i % 3 * 45;
            int y = 74 + i / 3 * 56;
            small(pen, isMet(type) ? type : null, x, y);
            pen.area(nameOf(type), nameOf(type), x - 17, y, 34, 32, false, () -> open(type));
            nameInList(pen, type, FIRST_LINE + i * 15);
        }
        pen.text(text("legends.about"), RIGHT, FIRST_LINE + legends.size() * 15 + 12, WIDTH, INK);
    }

    private void beast(Pen pen, BeastType<?> type) {
        boolean isMet = isMet(type);
        int color = isMet ? INK : HEARD;
        String words = type.id().getPath();
        pen.title(rare == type && !type.isBoss() ? type.rareName() : nameOf(type), type.isBoss() ? Chapter.LEGENDS : Chapter.BEASTS);
        int x = LEFT + (WIDTH - DRAWING_WIDTH) / 2;
        boolean isRare = rare == type;
        Component looks = text(words + ".looks");
        // A long description would run into the number of the page.
        int up = Math.max(0, pen.height(looks, WIDTH) - ROOM_FOR_LOOKS);
        pen.picture(pictureOf(type), x, BELOW_TITLE - 2 - up, isMet && !isRare ? 128 : 0, isRare ? 100 : 0, DRAWING_WIDTH, DRAWING_HEIGHT, 256, 200);
        if (known.knows(Bestiary.metRare(type))) {
            Component name = text(isRare ? "usual" : type.isBoss() ? "golden" : "rare");
            pen.area(name, name, x, BELOW_TITLE - 2 - up, DRAWING_WIDTH, DRAWING_HEIGHT, false, () -> {
                rare = isRare ? null : type;
                reader.again();
            });
        }
        // How it looks is no secret. Only how it fights has to be found out.
        pen.text(looks, LEFT, 159 - up, WIDTH, color);

        List<Entry> lands = new ArrayList<>();
        for (BeastGroup land : BeastGroup.values()) {
            boolean isKnown = known.knows(Bestiary.livesIn(type, land));
            // The bull of the grasslands may stand in a meadow, high up in the mountains.
            if (isKnown || Bestiary.landsOf(type).contains(land)) {
                lands.add(new Entry(isKnown ? land.displayName() : null, () -> reader.open(startOf(Chapter.MAPS) + 1 + land.ordinal() / 2)));
            }
        }
        Component fights = text(words + (isMet ? ".fights" : ".rumour"));
        // All of it moves closer together if there is much to say. The lands take two lines at most.
        int lines = Math.min(lands.size(), 2) + giftsOf(type).size();
        int tooMuch = Math.max(0, FIRST_LINE + 3 * Hand.HEADING.line + pen.height(fights, WIDTH) + 2 * GAP + lines * BOX_LINE - LAST_LINE - 4);
        int higher = Math.min(tooMuch, GAP);
        int gap = GAP - Math.min((tooMuch - higher + 1) / 2, GAP - 1);
        int y = pen.heading(text("fights"), RIGHT, FIRST_LINE - higher);
        y = pen.text(fights, RIGHT, y, WIDTH, color);
        y = pen.heading(text("lives"), RIGHT, Math.max(y + gap, giftsOf(type).size() > 3 ? 104 : 116));
        y = pen.heading(text("gives"), RIGHT, boxes(pen, lands, y) + gap);
        boxes(pen, giftsOf(type).stream().map(gift -> new Entry(known.knows(Bestiary.gives(type, gift)) ? nameOf(gift) : null, () -> reader.open(spreadOf(gift)))).toList(), y, 1);
    }

    /**
     * @param name null as long as the player doesn't know it
     * @param open null if it has no page
     */
    record Entry(@Nullable Component name, @Nullable Runnable open) {
    }

    /** A box for each of them, two in a line if there is room. */
    static int boxes(Pen pen, List<Entry> entries, int y) {
        return boxes(pen, entries, y, 2);
    }

    /**
     * A box for each of them.
     *
     * @param inALine 1, or 2 where there is room for it
     * @return the height below
     */
    private static int boxes(Pen pen, List<Entry> entries, int y, int inALine) {
        // The known ones first, or their place would tell which the others are.
        List<Entry> sorted = entries.stream().sorted(Comparator.comparing(entry -> entry.name == null)).toList();
        int x = RIGHT + 2;
        for (Entry entry : sorted) {
            Component name = entry.name == null ? text("not_known") : entry.name;
            int width = pen.width(Hand.BODY, name) + TICK_BOX;
            if (x > RIGHT + 2 && (inALine == 1 || x + width > RIGHT + WIDTH + 2)) {
                x = RIGHT + 2;
                y += BOX_LINE;
            }
            pen.box(entry.name != null, x, y + 4);
            if (entry.name == null) {
                pen.line(Hand.BODY, name, x + TICK_BOX - 2, y - 1, HEARD);
            } else if (entry.open == null) {
                pen.line(Hand.BODY, name, x + TICK_BOX - 2, y - 1, INK);
            } else {
                pen.link(Hand.BODY, name, x + TICK_BOX - 2, y - 1, INK, entry.open);
            }
            // The second one begins in the middle, if it can.
            x = Math.max(x + width + 4, x < RIGHT + WIDTH / 2 ? RIGHT + 2 + WIDTH / 2 : x + WIDTH / 2);
        }
        return y + BOX_LINE;
    }

    /** A line of its own for something that isn't a secret. The box says whether the player has it. */
    static int tickBox(Pen pen, Component name, boolean isTicked, int y, Runnable open) {
        pen.box(isTicked, RIGHT + 2, y + 4);
        pen.link(Hand.BODY, name, RIGHT + TICK_BOX, y - 1, INK, open);
        return y + BOX_LINE;
    }

    // Enchantments

    private Component nameOf(ResourceKey<Enchantment> gift) {
        return player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(gift).map(one -> one.value().description())
                .orElseGet(() -> Component.literal(gift.identifier().getPath()));
    }

    private record Place(ResourceKey<Enchantment> gift, int x, int y) {
    }

    private int spreadOf(ResourceKey<Enchantment> gift) {
        String find = Bestiary.gives(givers.get(gift).getFirst(), gift);
        for (int i = 0; i < spreads.size(); i++) {
            if (spreads.get(i).tells().contains(find)) {
                return i;
            }
        }
        throw new IllegalStateException(gift + " is nowhere in the book");
    }

    /** As many on each page as there is room for. */
    private void addEnchantments() {
        List<Place> places = new ArrayList<>();
        int x = LEFT;
        int y = BELOW_LOW_TITLE;
        for (ResourceKey<Enchantment> gift : givers.keySet().stream().sorted(Comparator.comparing(gift -> nameOf(gift).getString())).toList()) {
            int height = 11 + givers.get(gift).size() * BOX_LINE + 4;
            if (y + height > LAST_LINE) {
                if (x == RIGHT) {
                    addEnchantments(places);
                    places = new ArrayList<>();
                }
                y = x == LEFT ? FIRST_LINE : BELOW_LOW_TITLE;
                x = x == LEFT ? RIGHT : LEFT;
            }
            places.add(new Place(gift, x, y));
            y += height;
        }
        addEnchantments(places);
    }

    private void addEnchantments(List<Place> places) {
        Set<String> tells = new HashSet<>();
        places.forEach(place -> givers.get(place.gift).forEach(type -> tells.add(Bestiary.gives(type, place.gift))));
        add(Chapter.ENCHANTMENTS, "enchantments/" + places.getFirst().gift.identifier().getPath(), tells, pen -> {
            pen.title(Chapter.ALL.get(Chapter.ENCHANTMENTS).title(), Chapter.ENCHANTMENTS);
            places.forEach(place -> enchantment(pen, place.gift, place.x, place.y));
        });
    }

    /**
     * Its name as a heading, and under it a box for each beast that can give it. A box is only ticked once this very beast has given
     * it, so the empty ones tell how many others there still are, and never which.
     *
     * @return how high that is
     */
    private int enchantment(Pen pen, ResourceKey<Enchantment> gift, int x, int y) {
        List<BeastType<?>> from = givers.get(gift);
        List<BeastType<?>> gaveIt = from.stream().filter(type -> known.knows(Bestiary.gives(type, gift))).toList();
        pen.line(Hand.BODY, nameOf(gift), x, y - 1, RED);
        for (int i = 0; i < from.size(); i++) {
            int lineY = y + 11 + i * BOX_LINE;
            boolean isKnown = i < gaveIt.size();
            pen.box(isKnown, x + 6, lineY + 4);
            if (isKnown) {
                BeastType<?> type = gaveIt.get(i);
                pen.link(Hand.BODY, nameOf(type), x + 4 + TICK_BOX, lineY - 1, INK, () -> open(type));
            } else {
                pen.line(Hand.BODY, text("not_known"), x + 4 + TICK_BOX, lineY - 1, HEARD);
            }
        }
        return 11 + from.size() * BOX_LINE;
    }

    // The Archivists

    private void lorePage(Pen pen, String page) {
        boolean isFound = known.knows(Bestiary.lorePage(page));
        pen.title(LorePageItem.title(page), Chapter.LORE);
        Identifier picture = Spellbeasts.id("textures/gui/bestiary/lore/" + page + ".png");
        for (ArchivistDrawing part : ArchivistDrawing.of(page)) {
            pen.picture(picture, LEFT + 3 + part.x(), BELOW_TITLE - 2 + part.y(), part.x() + (isMet(part) ? ArchivistDrawing.WIDTH : 0), part.y(),
                    part.width(), part.height(), 2 * ArchivistDrawing.WIDTH, ArchivistDrawing.HEIGHT);
        }
        if (isFound) {
            pen.text(Component.translatable("spellbeasts.lore." + page), RIGHT, 42, WIDTH, INK);
        } else {
            tornOut(pen);
        }
    }

    private boolean isMet(ArchivistDrawing part) {
        return part.finds().stream().anyMatch(known::knows);
    }

    /** All that is left of a right page that somebody hasn't found. */
    static void tornOut(Pen pen) {
        pen.line(Hand.BODY, text("torn"), RIGHT + 42, 112, HEARD);
    }

    /** Whether the right page of this spread is missing. */
    boolean isTorn(Spread spread) {
        return LorePageItem.all().stream().map(Bestiary::lorePage).anyMatch(page -> spread.tells().contains(page) && !known.knows(page));
    }

    // Maps

    /** What makes which map. That is no secret: one has to begin somewhere. */
    private void mapList(Pen pen) {
        pen.title(Chapter.ALL.get(Chapter.MAPS).title(), Chapter.MAPS);
        pen.picture(MAPS, LEFT + 3, 36, 384, 192, 128, 96, 512, 288);
        int y = pen.text(text("maps.table"), LEFT, 134, WIDTH, INK) + 4;
        Map<Item, String> needed = new LinkedHashMap<>();
        needed.put(Items.MAP, "maps.empty");
        needed.put(Items.LAPIS_LAZULI, "maps.lapis");
        needed.put(BeastGroup.WATER.mapItem(), "maps.thing");
        for (Map.Entry<Item, String> one : needed.entrySet()) {
            pen.item(new ItemStack(one.getKey()), LEFT, y);
            y = Math.max(y + 15, pen.text(text(one.getValue()), LEFT + 20, y, WIDTH - 20, INK));
        }
        for (BeastGroup land : BeastGroup.values()) {
            int row = 42 + land.ordinal() * 15;
            pen.item(new ItemStack(land.mapItem()), RIGHT - 4, row);
            pen.link(Hand.JOINED, land.displayName(), RIGHT + 13, row + 1, RED, () -> reader.open(startOf(Chapter.MAPS) + 1 + land.ordinal() / 2));
            Component item = shortened(pen, land.mapItem().getDefaultInstance().getHoverName(), WIDTH - 20 - pen.width(Hand.JOINED, land.displayName()));
            pen.line(Hand.JOINED, item, RIGHT + WIDTH + 4 - pen.width(Hand.JOINED, item), row + 1, INK);
        }
    }

    /** As one does by hand when the line gets full: Ferm. Spider Eye. */
    private static Component shortened(Pen pen, Component name, int width) {
        String full = name.getString();
        int space = full.indexOf(' ');
        return pen.width(Hand.JOINED, name) <= width || space < 5 ? name : Component.literal(full.substring(0, 4) + "." + full.substring(space));
    }

    private void land(Pen pen, BeastGroup land, int x) {
        // Beside the ribbon, which lies on the right page, or below it if there isn't enough room.
        int ribbon = Chapter.ribbonX(Chapter.MAPS);
        boolean isRight = x == RIGHT;
        int room = ribbon - 2 - RIGHT;
        boolean isLong = isRight && pen.width(Hand.TITLE, land.displayName()) > room;
        pen.title(land.displayName(), x, isRight && !isLong ? x + room : x + WIDTH, isLong ? 37 : 32);
        int number = land.ordinal();
        pen.picture(MAPS, x + 4, BELOW_TITLE, number % 4 * 128, number / 4 * 96, MAP_WIDTH, MAP_HEIGHT, 512, 288);
        pen.heading(text("maps.seen"), x, 158);
        List<BeastType<?>> seen = new ArrayList<>(land.beasts().stream().filter(type -> known.knows(Bestiary.livesIn(type, land))).toList());
        int unseen = land.beasts().size() - seen.size();
        // That a legend comes here as well is only told once it is known.
        legends.stream().filter(type -> known.knows(Bestiary.livesIn(type, land))).forEach(seen::add);
        int step = Math.min(SMALL_WIDTH, WIDTH / (seen.size() + unseen));
        for (int i = 0; i < seen.size() + unseen; i++) {
            BeastType<?> type = i < seen.size() ? seen.get(i) : null;
            int middle = x + step * i + step / 2;
            small(pen, type, middle, 175);
            if (type != null) {
                pen.area(nameOf(type), nameOf(type), middle - step / 2, 175, step, SMALL_HEIGHT, false, () -> open(type));
            }
        }
    }

    // How it works

    private void help(Pen pen) {
        pen.title(Chapter.ALL.get(Chapter.HELP).title(), Chapter.HELP);
        steps(pen, HowItWorks.LEFT, LEFT, HowItWorks.LEFT.size() > 3 ? BELOW_TITLE - 4 : BELOW_TITLE + 4);
        steps(pen, HowItWorks.RIGHT, RIGHT, 46);
    }

    private void steps(Pen pen, List<HowItWorks.Step> steps, int x, int top) {
        int gap = steps.size() > 3 ? 3 : 6;
        int y = top;
        for (HowItWorks.Step step : steps) {
            pen.item(new ItemStack(step.item()), x, y);
            y = Math.max(y + 18, pen.text(text("help." + step.name()), x + 22, y, WIDTH - 22, INK)) + gap;
        }
    }

    // What other mods add

    /** The lore page that a whole chapter consists of. Until it is found, its drawing is only an outline, which lies below the other in the picture. */
    void painting(Pen pen, Chapter chapter) {
        boolean isFound = known.knows(Bestiary.lorePage(chapter.name()));
        pen.title(LorePageItem.title(chapter.name()), Chapter.ALL.indexOf(chapter));
        pen.picture(chapter.ribbons(), LEFT + 3, BELOW_TITLE - 2, 0, isFound ? 0 : ArchivistDrawing.HEIGHT, ArchivistDrawing.WIDTH, ArchivistDrawing.HEIGHT, chapter.ribbonsWidth(), chapter.ribbonsHeight());
        if (isFound) {
            pen.text(Component.translatable("spellbeasts.lore." + chapter.name()), RIGHT, 48, WIDTH, INK);
        } else {
            tornOut(pen);
        }
    }
}
