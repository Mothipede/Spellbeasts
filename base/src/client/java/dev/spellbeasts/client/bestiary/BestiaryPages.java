package dev.spellbeasts.client.bestiary;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.bestiary.Bestiary;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

/** Writes the pages of the bestiary for one player: a box for everything there is to know, and its text once it is known. */
final class BestiaryPages {
    /** What fits on a page of the game's own books. */
    private static final int LINES = 14;
    /** Lines at the top of a beast's page that are left to its picture. */
    static final int PICTURE_LINES = 5;
    private static final int ENCHANTMENTS_ON_PAGE = 6;
    private static final int LORE_PAGES = 3;
    private static final int GUIDE_PAGES = 3;
    private static final int FAINT = 0x8A7A62;
    static final int LINK = 0x7A3B12;

    final List<Component> pages = new ArrayList<>();
    /** The beast whose picture is on a page, by the number of the page from 0. */
    final Map<Integer, BeastType<?>> pictures = new LinkedHashMap<>();
    private final Bestiary known;
    private final RegistryAccess registries;
    private final List<BeastType<?>> beasts;
    private final int firstBeast;

    BestiaryPages(Bestiary known, RegistryAccess registries) {
        this.known = known;
        this.registries = registries;
        beasts = BeastTypes.all().stream().filter(type -> type.group() != null).<BeastType<?>>map(type -> type)
                .sorted(Comparator.comparing(BeastType::id)).toList();
        int listPages = (beasts.size() + LINES - 1) / LINES;
        firstBeast = 1 + listPages;

        pages.add(Component.empty());
        for (int first = 0; first < beasts.size(); first += LINES) {
            pages.add(lines(beasts.subList(first, Math.min(first + LINES, beasts.size())).stream().map(type -> box(isMet(type), nameOf(type))).toList()));
        }
        beasts.forEach(this::beast);
        int enchantments = pages.size();
        int gifts = enchantments();
        int places = pages.size();
        places();
        int lore = pages.size();
        prose("lore", LORE_PAGES);
        int guide = pages.size();
        prose("guide", GUIDE_PAGES);
        pages.set(0, lines(List.of(
                text("title").withStyle(style -> style.withBold(true)), Component.empty(),
                text("beasts", beasts.stream().filter(this::isMet).count(), beasts.size()).withStyle(style -> link(style, 1)), Component.empty(),
                text("enchantments", gifts, byEnchantment().size()).withStyle(style -> link(style, enchantments)), Component.empty(),
                text("places").withStyle(style -> link(style, places)), Component.empty(),
                text("lore").withStyle(style -> link(style, lore)), Component.empty(),
                text("guide").withStyle(style -> link(style, guide)))));
    }

    private boolean isMet(BeastType<?> type) {
        return known.knows(Bestiary.met(type));
    }

    // The pages

    private void beast(BeastType<?> type) {
        pictures.put(pages.size(), type);
        List<Component> lines = new ArrayList<>();
        for (int i = 0; i < PICTURE_LINES; i++) {
            lines.add(Component.empty());
        }
        lines.add((isMet(type) ? type.entity().getDescription().copy() : text("unknown")).withStyle(style -> style.withBold(true)));
        lines.add(Component.translatable("journal." + type.id().toLanguageKey() + ".signs").withStyle(style -> style.withItalic(true).withColor(FAINT)));
        for (BeastGroup land : Bestiary.landsOf(type)) {
            boolean isKnown = known.knows(Bestiary.livesIn(type, land));
            lines.add(box(isKnown, isKnown ? plain(land.displayName()) : text("land")));
        }
        for (ResourceKey<Enchantment> gift : giftsOf(type)) {
            boolean isKnown = known.knows(Bestiary.gives(type, gift));
            lines.add(box(isKnown, isKnown ? nameOf(gift) : text("enchantment")));
        }
        pages.add(lines(lines));
    }

    /** @return how many of them the player has had */
    private int enchantments() {
        List<Component> entries = new ArrayList<>();
        int had = 0;
        for (var entry : byEnchantment().entrySet()) {
            List<MutableComponent> givers = entry.getValue().stream().filter(type -> known.knows(Bestiary.gives(type, entry.getKey()))).map(this::nameOf).toList();
            had += givers.isEmpty() ? 0 : 1;
            MutableComponent line = box(!givers.isEmpty(), nameOf(entry.getKey()));
            for (int i = 0; i < entry.getValue().size() && !givers.isEmpty(); i++) {
                line.append(i == 0 ? "\n   " : ", ").append(i < givers.size() ? givers.get(i) : Component.literal("?"));
            }
            entries.add(line);
        }
        entries.sort(Comparator.comparing(Component::getString, Comparator.comparing(line -> line.substring(2))));
        for (int first = 0; first < entries.size(); first += ENCHANTMENTS_ON_PAGE) {
            pages.add(lines(entries.subList(first, Math.min(first + ENCHANTMENTS_ON_PAGE, entries.size()))));
        }
        return had;
    }

    /** As many lands on a page as fit. */
    private void places() {
        List<Component> page = new ArrayList<>();
        for (BeastGroup land : BeastGroup.values()) {
            List<Component> lines = new ArrayList<>();
            lines.add(plain(land.displayName()).withStyle(style -> style.withBold(true)));
            boolean hasMap = known.knows(Bestiary.mapItem(land));
            lines.add(box(hasMap, hasMap ? text("map", new ItemStack(land.mapItem()).getHoverName()) : text("map.unknown")));
            // The known ones first, or their place would tell which the others are.
            land.beasts().stream().map(type -> known.knows(Bestiary.livesIn(type, land)) ? box(true, nameOf(type)) : box(false, text("beast")))
                    .sorted(Comparator.comparing((Component line) -> line.getString().startsWith(boxText(false)))).forEach(lines::add);
            if (page.size() + 1 + lines.size() > LINES) {
                pages.add(lines(page));
                page = new ArrayList<>();
            }
            if (!page.isEmpty()) {
                page.add(Component.empty());
            }
            page.addAll(lines);
        }
        pages.add(lines(page));
    }

    private void prose(String chapter, int count) {
        for (int i = 1; i <= count; i++) {
            pages.add(text(chapter + "." + i));
        }
    }

    // What they are made of

    /** Those of the lairs in the Nether too. */
    private static List<ResourceKey<Enchantment>> giftsOf(BeastType<?> type) {
        List<ResourceKey<Enchantment>> all = new ArrayList<>(type.gives());
        type.givesInNether().stream().filter(gift -> !all.contains(gift)).forEach(all::add);
        return all;
    }

    private Map<ResourceKey<Enchantment>, List<BeastType<?>>> byEnchantment() {
        Map<ResourceKey<Enchantment>, List<BeastType<?>>> all = new LinkedHashMap<>();
        beasts.forEach(type -> giftsOf(type).forEach(gift -> all.computeIfAbsent(gift, key -> new ArrayList<>()).add(type)));
        return all;
    }

    /** Leads to its page. */
    private MutableComponent nameOf(BeastType<?> type) {
        return (isMet(type) ? type.entity().getDescription().copy() : text("unknown")).withStyle(style -> link(style, firstBeast + beasts.indexOf(type)));
    }

    private MutableComponent nameOf(ResourceKey<Enchantment> gift) {
        return registries.lookupOrThrow(Registries.ENCHANTMENT).get(gift).map(one -> plain(one.value().description()))
                .orElseGet(() -> Component.literal(gift.identifier().getPath()));
    }

    /** In the ink of the page: the usual colours are made for a dark ground. */
    private static MutableComponent plain(Component text) {
        return Component.literal(text.getString());
    }

    private static String boxText(boolean isTicked) {
        return isTicked ? "☑ " : "☐ ";
    }

    private static MutableComponent box(boolean isTicked, MutableComponent text) {
        MutableComponent line = Component.literal(boxText(isTicked)).append(text);
        return isTicked ? line : line.withColor(FAINT);
    }

    private static MutableComponent text(String key, Object... with) {
        return Component.translatable("spellbeasts.bestiary." + key, with);
    }

    /** @param page from 0 */
    private static Style link(Style style, int page) {
        return style.withColor(LINK).withClickEvent(new ClickEvent.ChangePage(page + 1));
    }

    private static Component lines(List<? extends Component> lines) {
        MutableComponent page = Component.empty();
        for (Component line : lines) {
            page.append(line).append("\n");
        }
        return page;
    }
}
