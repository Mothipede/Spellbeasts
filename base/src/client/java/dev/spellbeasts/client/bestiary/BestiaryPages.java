package dev.spellbeasts.client.bestiary;

import static dev.spellbeasts.client.bestiary.Pen.FADED;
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
import dev.spellbeasts.bestiary.Bestiary;
import dev.spellbeasts.bestiary.BestiaryItem;
import dev.spellbeasts.bestiary.LorePageItem;
import dev.spellbeasts.client.bestiary.Pen.Hand;
import dev.spellbeasts.map.MapsModule;
import dev.spellbeasts.rune.RuneItems;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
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
import net.minecraft.world.level.ItemLike;
import org.jspecify.annotations.Nullable;

/** Everything that stands in the bestiary, for one reader. The pictures come from {@code art/bestiary/paint.py}, where their sizes stand too. */
final class BestiaryPages {
    private static final int BEASTS_ON_SPREAD = 13;
    private static final int DRAWING_WIDTH = 128;
    private static final int DRAWING_HEIGHT = 98;
    private static final int PERSON_HEIGHT = 150;
    private static final int SMALL_WIDTH = 34;
    private static final int SMALL_HEIGHT = 30;
    private static final int MAP_WIDTH = 126;
    private static final int MAP_HEIGHT = 92;
    private static final int FIRST_LINE = 38;
    private static final int BELOW_TITLE = 60;
    private static final int BELOW_LOW_TITLE = 65;
    private static final int LAST_LINE = 206;
    private static final int TICK_BOX = 15;
    private static final int BOX_LINE = 12;
    private static final Identifier MAPS = Spellbeasts.id("textures/gui/bestiary/maps.png");

    /** Goes to other pages. */
    interface Reader {
        void open(int spread);

        /** Writes the same pages once more. */
        void again();
    }

    private final Player player;
    private final Reader reader;
    private final List<BeastType<?>> beasts;
    private final List<BeastType<?>> legends;
    private final Map<ResourceKey<Enchantment>, List<BeastType<?>>> givers = new LinkedHashMap<>();
    private final Map<BeastType<?>, Integer> spreadOf = new LinkedHashMap<>();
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
        for (int page = 1; page <= LorePageItem.PAGES; page++) {
            int number = page;
            String find = Bestiary.lorePage(page);
            spreads.add(new Spread(Chapter.LORE, () -> known.knows(find) ? find : find + "/torn", Set.of(find), pen -> lorePage(pen, number)));
        }
        add(Chapter.MAPS, "maps", Set.of(), this::mapList);
        BeastGroup[] lands = BeastGroup.values();
        for (int i = 0; i < lands.length; i += 2) {
            BeastGroup first = lands[i];
            BeastGroup second = i + 1 < lands.length ? lands[i + 1] : null;
            add(Chapter.MAPS, "maps/" + first.getSerializedName(), Set.of(), pen -> {
                land(pen, first, LEFT, LEFT, LEFT + WIDTH);
                if (second != null) {
                    land(pen, second, RIGHT, RIGHT, Chapter.ribbonX(Chapter.MAPS) - 2);
                }
            });
        }
        add(Chapter.HELP, "help", Set.of(), this::help);
        for (int i = 0; i < Chapter.ALL.size(); i++) {
            Chapter chapter = Chapter.ALL.get(i);
            if (chapter.isAdded()) {
                add(i, chapter.name(), Set.of(), pen -> painting(pen, chapter));
            }
        }
    }

    /** By name, in the language of the reader. */
    private static List<BeastType<?>> sorted(Stream<? extends BeastType<?>> types) {
        return types.<BeastType<?>>map(type -> type).sorted(Comparator.comparing(type -> nameOf(type).getString())).toList();
    }

    /** Those of the lairs in the Nether too. */
    private static List<ResourceKey<Enchantment>> giftsOf(BeastType<?> type) {
        return Stream.concat(type.gives().stream(), type.givesInNether().stream()).distinct().toList();
    }

    private void add(int chapter, String name, Set<String> tells, Consumer<Pen> content) {
        spreads.add(new Spread(chapter, () -> name, tells, content));
    }

    private void addBeast(int chapter, BeastType<?> type) {
        Set<String> tells = new HashSet<>(Set.of(Bestiary.met(type), Bestiary.metRare(type)));
        for (BeastGroup land : BeastGroup.values()) {
            tells.add(Bestiary.livesIn(type, land));
        }
        spreadOf.put(type, spreads.size());
        spreads.add(new Spread(chapter, () -> isMet(type) ? type.id().getPath() + "/met" : type.id().getPath(), tells, pen -> beast(pen, type)));
    }

    private static MutableComponent text(String key, Object... with) {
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

    private void open(BeastType<?> type) {
        reader.open(spreadOf.get(type));
    }

    /** The next page is a usual one again. */
    void turned() {
        rare = null;
    }

    // Beasts

    private boolean isMet(BeastType<?> type) {
        return known.knows(Bestiary.met(type));
    }

    private static Component nameOf(BeastType<?> type) {
        return type.entity().getDescription();
    }

    private static Identifier pictureOf(BeastType<?> type) {
        return type.id().withPath(path -> "textures/gui/bestiary/beast/" + path + ".png");
    }

    /** A small drawing of a beast, or a question mark. */
    private void small(Pen pen, @Nullable BeastType<?> type, int middle, int y) {
        if (type == null) {
            pen.question(middle, y + 14);
        } else {
            pen.picture(pictureOf(type), middle - SMALL_WIDTH / 2, y, 128, 100, SMALL_WIDTH, SMALL_HEIGHT, 256, 200);
        }
    }

    /** The number on the left page. */
    static int firstPage(int spread) {
        return spread * 2 + 2;
    }

    private String pageNumber(BeastType<?> type) {
        return String.valueOf(firstPage(spreadOf.get(type)));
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
        Component number = Component.literal(pageNumber(type));
        int numberX = RIGHT + WIDTH - pen.width(Hand.BODY, number);
        pen.dots(RIGHT + pen.width(Hand.BODY, nameOf(type)) + 5, numberX - 4, y + 11);
        pen.line(Hand.BODY, number, numberX, y, INK);
        pen.link(Hand.BODY, nameOf(type), RIGHT, y, isMet(type) ? INK : HEARD, () -> open(type));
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
        pen.picture(pictureOf(type), x, BELOW_TITLE - 2, isMet && !isRare ? 128 : 0, isRare ? 100 : 0, DRAWING_WIDTH, DRAWING_HEIGHT, 256, 200);
        if (known.knows(Bestiary.metRare(type))) {
            Component name = text(isRare ? "usual" : type.isBoss() ? "golden" : "rare");
            pen.area(name, name, x, BELOW_TITLE - 2, DRAWING_WIDTH, DRAWING_HEIGHT, false, () -> {
                rare = isRare ? null : type;
                reader.again();
            });
        }
        pen.text(text(words + (isMet ? ".looks" : ".heard")), LEFT, 159, WIDTH, color);

        int y = pen.heading(text("fights"), RIGHT, FIRST_LINE);
        y = pen.text(text(words + (isMet ? ".fights" : ".rumour")), RIGHT, y, WIDTH, color);
        y = pen.heading(text("lives"), RIGHT, Math.max(y + 6, 116));
        List<Entry> lands = new ArrayList<>();
        for (BeastGroup land : BeastGroup.values()) {
            boolean isKnown = known.knows(Bestiary.livesIn(type, land));
            // The bull of the grasslands may stand in a meadow, high up in the mountains.
            if (isKnown || Bestiary.landsOf(type).contains(land)) {
                lands.add(new Entry(isKnown ? land.displayName() : null, () -> reader.open(startOf(Chapter.MAPS) + 1 + land.ordinal() / 2)));
            }
        }
        y = pen.heading(text("gives"), RIGHT, boxes(pen, lands, y) + 6);
        boxes(pen, giftsOf(type).stream().map(gift -> new Entry(known.knows(Bestiary.gives(type, gift)) ? nameOf(gift) : null, () -> reader.open(spreadOf(gift)))).toList(), y);
    }

    /** @param name null as long as the player doesn't know it */
    private record Entry(@Nullable Component name, Runnable open) {
    }

    /**
     * A box for each of them, two in a line if there is room.
     *
     * @return the height below
     */
    private static int boxes(Pen pen, List<Entry> entries, int y) {
        // The known ones first, or their place would tell which the others are.
        List<Entry> sorted = entries.stream().sorted(Comparator.comparing(entry -> entry.name == null)).toList();
        int x = RIGHT + 2;
        for (Entry entry : sorted) {
            Component name = entry.name == null ? text("not_known") : entry.name;
            int width = pen.width(Hand.BODY, name) + TICK_BOX;
            if (x > RIGHT + 2 && x + width > RIGHT + WIDTH + 2) {
                x = RIGHT + 2;
                y += BOX_LINE;
            }
            pen.box(entry.name != null, x, y + 4);
            if (entry.name == null) {
                pen.line(Hand.BODY, name, x + TICK_BOX - 2, y - 1, HEARD);
            } else {
                pen.link(Hand.BODY, name, x + TICK_BOX - 2, y - 1, INK, entry.open);
            }
            // The second one begins in the middle, if it can.
            x = Math.max(x + width + 4, x < RIGHT + WIDTH / 2 ? RIGHT + 2 + WIDTH / 2 : x + WIDTH / 2);
        }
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
        // To know how much room they take, the names have to be measured.
        Pen measure = new Pen(0, 0, button -> { });
        List<Place> places = new ArrayList<>();
        int x = LEFT;
        int y = BELOW_LOW_TITLE;
        for (ResourceKey<Enchantment> gift : givers.keySet().stream().sorted(Comparator.comparing(gift -> nameOf(gift).getString())).toList()) {
            int height = enchantment(measure, gift, 0, 0, true) + 3;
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
            places.forEach(place -> enchantment(pen, place.gift, place.x, place.y, false));
        });
    }

    /**
     * Its name, and under it those who give it.
     *
     * @param isWhole as if all of them were known
     * @return how high that is
     */
    private int enchantment(Pen pen, ResourceKey<Enchantment> gift, int x, int y, boolean isWhole) {
        List<BeastType<?>> from = givers.get(gift);
        List<BeastType<?>> shown = from.stream().filter(type -> isWhole || known.knows(Bestiary.gives(type, gift))).toList();
        pen.box(!shown.isEmpty(), x + 1, y + 4);
        pen.line(Hand.BODY, nameOf(gift), x + TICK_BOX, y - 1, shown.isEmpty() ? HEARD : INK);
        int lineX = x + TICK_BOX;
        int lineY = y + 10;
        for (int i = 0; i < from.size(); i++) {
            BeastType<?> type = i < shown.size() ? shown.get(i) : null;
            Component name = type == null ? text("not_known") : nameOf(type);
            int width = pen.width(Hand.SMALL, name);
            if (lineX > x + TICK_BOX && lineX + width > x + WIDTH) {
                lineX = x + TICK_BOX;
                lineY += Hand.SMALL.line;
            }
            if (type == null) {
                pen.line(Hand.SMALL, name, lineX, lineY, FADED);
            } else {
                pen.link(Hand.SMALL, name, lineX, lineY, RED, () -> open(type));
            }
            lineX += width + 8;
        }
        return lineY + Hand.SMALL.line - y;
    }

    // The Archivists

    private void lorePage(Pen pen, int page) {
        boolean isFound = known.knows(Bestiary.lorePage(page));
        pen.title(Component.translatable("spellbeasts.lore." + page + ".title"), Chapter.LORE);
        pen.picture(Spellbeasts.id("textures/gui/bestiary/lore/" + page + ".png"), LEFT + 3, BELOW_TITLE - 2, isFound ? DRAWING_WIDTH : 0, 0, DRAWING_WIDTH, PERSON_HEIGHT, 256, PERSON_HEIGHT);
        if (isFound) {
            pen.text(Component.translatable("spellbeasts.lore." + page), RIGHT, 42, WIDTH, INK);
        } else {
            pen.line(Hand.BODY, text("torn"), RIGHT + 42, 112, HEARD);
        }
    }

    /** Whether the right page of this spread is missing. */
    boolean isTorn(Spread spread) {
        return spread.chapter() == Chapter.LORE && spread.tells().stream().noneMatch(known::knows);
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

    private void land(Pen pen, BeastGroup land, int x, int titleFrom, int titleTo) {
        pen.title(land.displayName(), titleFrom, titleTo, 32);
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
        List<ItemLike> steps = List.of(RuneItems.FRAGMENT, RuneItems.STONE_ITEM, RuneItems.RUNE, MapsModule.LAIR_MAP, Items.ENCHANTED_BOOK, Items.EXPERIENCE_BOTTLE, BestiaryItem.ITEM);
        int x = LEFT;
        int y = BELOW_TITLE + 4;
        for (int i = 0; i < steps.size(); i++) {
            if (i == 3) {
                x = RIGHT;
                y = 46;
            }
            pen.item(new ItemStack(steps.get(i)), x, y);
            y = Math.max(y + 18, pen.text(text("help." + (i + 1)), x + 22, y, WIDTH - 22, INK)) + 6;
        }
    }

    // What other mods add

    private void painting(Pen pen, Chapter chapter) {
        pen.title(text(chapter.name() + ".title"), Chapter.ALL.indexOf(chapter));
        pen.picture(chapter.ribbons(), LEFT + 3, BELOW_TITLE - 2, 0, 0, DRAWING_WIDTH, PERSON_HEIGHT, chapter.ribbonsWidth(), chapter.ribbonsHeight());
        pen.text(text(chapter.name()), RIGHT, 48, WIDTH, INK);
    }
}
