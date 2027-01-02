package dev.spellbeasts.client.bestiary;

import static dev.spellbeasts.client.bestiary.BestiaryPages.BELOW_TITLE;
import static dev.spellbeasts.client.bestiary.BestiaryPages.DRAWING_HEIGHT;
import static dev.spellbeasts.client.bestiary.BestiaryPages.DRAWING_WIDTH;
import static dev.spellbeasts.client.bestiary.BestiaryPages.TICK_BOX;
import static dev.spellbeasts.client.bestiary.BestiaryPages.boxes;
import static dev.spellbeasts.client.bestiary.BestiaryPages.nameOf;
import static dev.spellbeasts.client.bestiary.BestiaryPages.text;
import static dev.spellbeasts.client.bestiary.Pen.HEARD;
import static dev.spellbeasts.client.bestiary.Pen.INK;
import static dev.spellbeasts.client.bestiary.Pen.LEFT;
import static dev.spellbeasts.client.bestiary.Pen.RIGHT;
import static dev.spellbeasts.client.bestiary.Pen.WIDTH;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.bestiary.Bestiary;
import dev.spellbeasts.bestiary.LorePageItem;
import dev.spellbeasts.bestiary.WildFinds;
import dev.spellbeasts.client.bestiary.BestiaryPages.Entry;
import dev.spellbeasts.curse.Affliction;
import dev.spellbeasts.shapeshifter.Lands;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * Two more chapters of the bestiary: the Rune Wilds with their lands, and what was built there, and the curse beasts that roam in
 * them. Whatever somebody hasn't been to or met yet is an outline and a rumour, as everywhere in the book.
 */
public final class WildPages {
    private static final Identifier RIBBONS = Spellbeasts.id("textures/gui/bestiary/ribbons_extended.png");
    private static final int RIBBONS_WIDTH = 48;
    /** Below the ribbon, which lies on the right page in both chapters. */
    private static final int FIRST_LINE = 46;
    /** Four small drawings in a row. */
    private static final int COLUMN = 34;
    private static final int ROW = 37;
    private static final int LIST_LINE = 13;
    private static final int BELOW_DRAWING = 159;

    /**
     * Something that was built in the Rune Wilds, or waits there.
     *
     * @param find what one has to know for the drawing
     * @param page the lore page that is torn out on the right, or null if nothing is missing there
     */
    private record Site(String name, String find, Identifier picture, @Nullable String page) {
        private Site(String name, String find, @Nullable String page) {
            this(name, find, Spellbeasts.id("textures/gui/bestiary/wilds/" + name + ".png"), page);
        }

        private Component title() {
            return page == null ? text("wilds." + name) : LorePageItem.title(page);
        }
    }

    private static final Site RUINS = new Site("ruins", WildFinds.RUIN, WildFinds.RUINS_PAGE);
    private static final Site ARENAS = new Site("arena", WildFinds.ARENA, WildFinds.ARENAS_PAGE);
    private static final Site THOSE_IN_WHITE = new Site("those_in_white", WildFinds.SHAPESHIFTER, WildFinds.THOSE_IN_WHITE);
    private static final Site SHAPESHIFTERS = new Site("shapeshifter", WildFinds.SHAPESHIFTER, null);
    private static final Site TEMPLE = new Site("temple", WildFinds.TEMPLE, WildFinds.TEMPLE_PAGE);
    private static final Site PRAYER = new Site("prayer", Bestiary.lorePage(WildFinds.PRAYER_PAGE), WildFinds.PRAYER_PAGE);

    private final BestiaryPages book;
    private final int chapter;
    private final RegistryAccess registries = Minecraft.getInstance().level.registryAccess();
    private final List<BeastType<?>> cursing = BestiaryPages.sorted(BeastTypes.all().stream().filter(WildFinds::isCurseBeast));

    private WildPages(BestiaryPages book, int chapter) {
        this.book = book;
        this.chapter = chapter;
    }

    public static void register() {
        Chapter.add("wilds", RIBBONS, 0, RIBBONS_WIDTH, 96, (book, chapter) -> new WildPages(book, chapter).addWilds());
        Chapter.add("curses", RIBBONS, 16, RIBBONS_WIDTH, 96, (book, chapter) -> new WildPages(book, chapter).addCurses());
        Chapter.add("metal", RIBBONS, 32, RIBBONS_WIDTH, 96, (book, chapter) -> new MetalPages(book, chapter).add());
    }

    /** What the list at the beginning of a chapter says about a page. */
    private record Listed(Component name, Identifier picture, String find, int spread) {
    }

    /** As the other chapters begin: small drawings on the left, and the names on the right. */
    private void list(Pen pen, String name, List<Listed> all) {
        pen.title(Chapter.ALL.get(chapter).title(), chapter);
        for (int i = 0; i < all.size(); i++) {
            Listed one = all.get(i);
            boolean isKnown = book.known.knows(one.find);
            // The last two in the middle.
            int x = LEFT + 17 + (i % 4 + (i / 4 == all.size() / 4 ? (4 - all.size() % 4) / 2 : 0)) * COLUMN;
            int y = BELOW_TITLE - 2 + i / 4 * ROW;
            book.small(pen, isKnown ? one.picture : null, x, y);
            pen.area(one.name, one.name, x - 16, y, 32, 32, false, () -> book.reader.open(one.spread));
            book.nameInList(pen, one.name, isKnown, one.spread, FIRST_LINE + i * LIST_LINE);
        }
        pen.text(text(name + ".about"), LEFT, BELOW_TITLE + 3 * ROW - 2, WIDTH, INK);
    }

    /** The left page: a drawing of it, or only its outline, and a few words below. */
    private void drawing(Pen pen, Component title, Identifier picture, boolean isKnown, String words) {
        pen.title(title, chapter);
        pen.picture(picture, LEFT + (WIDTH - DRAWING_WIDTH) / 2, BELOW_TITLE - 2, isKnown ? DRAWING_WIDTH : 0, 0, DRAWING_WIDTH, DRAWING_HEIGHT, 256, 200);
        pen.text(text(words + (isKnown ? ".looks" : ".heard")), LEFT, BELOW_DRAWING, WIDTH, isKnown ? INK : HEARD);
    }

    // The Rune Wilds

    private static Identifier pictureOf(Lands lands) {
        return Spellbeasts.id("textures/gui/bestiary/wilds/" + lands.getSerializedName() + ".png");
    }

    private int spreadOf(Lands lands) {
        int wilds = Chapter.ALL.stream().map(Chapter::name).toList().indexOf("wilds");
        return book.startOf(wilds) + 1 + lands.ordinal();
    }

    private void addWilds() {
        List<Listed> all = new ArrayList<>();
        int first = book.spreads.size() + 1;
        for (Lands lands : Lands.values()) {
            all.add(new Listed(lands.displayName(), pictureOf(lands), WildFinds.been(lands), first + all.size()));
        }
        List<Site> sites = List.of(RUINS, ARENAS, THOSE_IN_WHITE, SHAPESHIFTERS, TEMPLE, PRAYER);
        for (Site site : sites) {
            all.add(new Listed(site.title(), site.picture, site.find, first + all.size()));
        }
        book.add(chapter, "wilds", Set.of(), pen -> list(pen, "wilds", all));
        for (Lands lands : Lands.values()) {
            Set<String> tells = new HashSet<>(Set.of(WildFinds.been(lands)));
            cursing.forEach(type -> tells.add(WildFinds.livesIn(type, lands)));
            lands.beasts().forEach(type -> tells.add(WildFinds.shape(lands, type)));
            book.add(chapter, () -> "wilds/" + lands.getSerializedName() + (book.known.knows(WildFinds.been(lands)) ? "/been" : ""), tells, pen -> lands(pen, lands));
        }
        for (Site site : sites) {
            Set<String> tells = new HashSet<>(Set.of(site.find));
            if (site.page != null) {
                tells.add(Bestiary.lorePage(site.page));
            }
            book.add(chapter, () -> "wilds/" + site.name + (book.known.knows(site.find) ? "/been" : "") + (isFound(site) ? "/found" : ""), tells, pen -> site(pen, site));
        }
    }

    private void lands(Pen pen, Lands lands) {
        drawing(pen, lands.displayName(), pictureOf(lands), book.known.knows(WildFinds.been(lands)), "wilds." + lands.getSerializedName());
        int y = pen.heading(text("wilds.roams"), RIGHT, FIRST_LINE);
        y = boxes(pen, cursing.stream().filter(type -> lands.isHomeOf(type, registries)).map(type -> beast(type, WildFinds.livesIn(type, lands))).toList(), y);
        y = pen.heading(text("wilds.turns_into"), RIGHT, y + 10);
        boxes(pen, lands.beasts().stream().map(type -> beast(type, WildFinds.shape(lands, type))).toList(), y);
    }

    private Entry beast(BeastType<?> type, String find) {
        return new Entry(book.known.knows(find) ? nameOf(type) : null, () -> book.open(type));
    }

    private boolean isFound(Site site) {
        return site.page != null && book.known.knows(Bestiary.lorePage(site.page));
    }

    private void site(Pen pen, Site site) {
        boolean isKnown = book.known.knows(site.find);
        String words = "wilds." + site.name;
        drawing(pen, site.title(), site.picture, isKnown, words);
        if (site.page == null) {
            int y = pen.heading(text("fights"), RIGHT, FIRST_LINE);
            pen.text(text(words + (isKnown ? ".known" : ".rumour")), RIGHT, y, WIDTH, isKnown ? INK : HEARD);
        } else if (!isFound(site)) {
            BestiaryPages.tornOut(pen);
        } else if (site != PRAYER) {
            Component lore = Component.translatable("spellbeasts.lore." + site.page);
            if (site == THOSE_IN_WHITE) {
                pen.longText(lore, RIGHT, FIRST_LINE, WIDTH, INK);
            } else {
                pen.text(lore, RIGHT, FIRST_LINE, WIDTH, INK);
            }
        } else {
            int y = pen.longText(Component.translatable("spellbeasts.lore." + site.page), RIGHT, FIRST_LINE, WIDTH, INK);
            y = pen.heading(text("wilds.prayer.places"), RIGHT, y + 6);
            // Whoever has won some of the tablets before finding this page sees them ticked at once.
            for (Lands lands : Lands.values()) {
                y = BestiaryPages.tickBox(pen, lands.displayName(), book.known.knows(WildFinds.piece(lands)), y, () -> book.reader.open(spreadOf(lands)));
            }
        }
    }

    // The curses

    private void addCurses() {
        List<Listed> all = new ArrayList<>();
        int first = book.spreads.size() + 1;
        for (BeastType<?> type : cursing) {
            all.add(new Listed(nameOf(type), BestiaryPages.pictureOf(type), Bestiary.met(type), first + all.size()));
        }
        book.add(chapter, "curses", Set.of(), pen -> list(pen, "curses", all));
        for (BeastType<?> type : cursing) {
            book.spreadOf.put(type, book.spreads.size());
            Set<String> tells = new HashSet<>(homesOf(type).values());
            tells.add(Bestiary.met(type));
            tells.add(WildFinds.cursedBy(type));
            book.add(chapter, () -> "curses/" + type.id().getPath() + (book.isMet(type) ? "/met" : ""), tells, pen -> curse(pen, type));
        }
    }

    /** Where it can be met, and what one knows then. */
    private Map<Entry, String> homesOf(BeastType<?> type) {
        Map<Entry, String> homes = new LinkedHashMap<>();
        for (Lands lands : Lands.values()) {
            if (lands.isHomeOf(type, registries)) {
                homes.put(new Entry(lands.displayName(), () -> book.reader.open(spreadOf(lands))), WildFinds.livesIn(type, lands));
            }
        }
        // Six lines wouldn't fit on the page.
        return isEverywhere(type) ? Map.of(new Entry(text("curses.everywhere"), null), Bestiary.met(type)) : homes;
    }

    /** Only the Clinger. It comes to every land, but only on a cursed night, which has a green sky. */
    private boolean isEverywhere(BeastType<?> type) {
        return Stream.of(Lands.values()).allMatch(lands -> lands.isHomeOf(type, registries));
    }

    private void curse(Pen pen, BeastType<?> type) {
        boolean isMet = book.isMet(type);
        String words = "curses." + type.id().getPath();
        drawing(pen, nameOf(type), BestiaryPages.pictureOf(type), isMet, words);
        // Higher, because it has one more line at the end.
        int y = pen.heading(text("fights"), RIGHT, FIRST_LINE - (isEverywhere(type) ? 6 : 0));
        y = pen.text(text(words + (isMet ? ".fights" : ".rumour")), RIGHT, y, WIDTH, isMet ? INK : HEARD);
        Map<Entry, String> homes = homesOf(type);
        // Higher up for those with many homes, or the last one would be below the page.
        int up = homes.size() > 2 ? 14 : 0;
        y = pen.heading(text("curses.its_curse"), RIGHT, Math.max(y + 3, 108 - up));
        boolean isFelt = book.known.knows(WildFinds.cursedBy(type));
        Affliction affliction = Affliction.of(type.id());
        y = boxes(pen, List.of(new Entry(isFelt ? affliction.effect().value().getDisplayName() : null, null)), y);
        if (isFelt) {
            y = pen.text(text(words + ".curse"), RIGHT + 2, y - 1, WIDTH - 2, INK);
        }
        y = pen.heading(text("lives"), RIGHT, Math.max(y + 4, 151 - up));
        y = boxes(pen, homes.entrySet().stream().map(home -> book.known.knows(home.getValue()) ? home.getKey() : new Entry(null, home.getKey().open())).toList(), y);
        if (isEverywhere(type) && isMet) {
            pen.text(text("curses.green_night"), RIGHT + TICK_BOX, y - 1, WIDTH - TICK_BOX, INK);
        }
    }
}
