package dev.spellbeasts.client.bestiary;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bestiary.Bestiary;
import dev.spellbeasts.bestiary.LorePageItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * A bookmark of the bestiary.
 *
 * @param name    its text is {@code spellbeasts.bestiary.chapter.<name>}
 * @param ribbons the picture that its ribbon is in: one below the other closed, closed and lit, and open
 * @param u       where in that picture
 * @param pages   writes what stands there, or null for one of the base mod
 */
public record Chapter(String name, Identifier ribbons, int u, int ribbonsWidth, int ribbonsHeight, @Nullable Pages pages) {
    static final int BEASTS = 0;
    static final int LEGENDS = 1;
    static final int ENCHANTMENTS = 2;
    static final int LORE = 3;
    static final int MAPS = 4;
    static final int HELP = 5;
    /** The last ribbon on the right lies no farther out than this, and the others close up to it. */
    private static final int LAST_RIBBON = 298;
    private static final int RIBBON_STEP = 20;
    private static final List<String> NAMES = List.of("beasts", "legends", "enchantments", "lore", "maps", "help");
    /** The drawing on a page of its own, and the ribbon to the right of it. */
    private static final int PAINTING = 128;
    static final List<Chapter> ALL = new ArrayList<>();

    interface Pages {
        void add(BestiaryPages book, int chapter);
    }

    static {
        for (String name : NAMES) {
            ALL.add(new Chapter(name, Spellbeasts.id("textures/gui/bestiary/ribbons.png"), ALL.size() * 16, 96, 96, null));
        }
    }

    /**
     * Puts one more chapter at the end of the book, for a mod that adds to this one: one large drawing and the
     * {@link LorePageItem lore page} of the same name. Everything about it goes by that name: the picture
     * {@code textures/gui/bestiary/<name>.png} has the drawing, below it the outline for those who haven't found the page, and on the right the ribbon.
     */
    public static void add(String name) {
        add(name, Spellbeasts.id("textures/gui/bestiary/" + name + ".png"), PAINTING, 144, 300, (book, chapter) ->
                book.add(chapter, () -> name + (book.known.knows(Bestiary.lorePage(name)) ? "" : "/torn"), Set.of(Bestiary.lorePage(name)), pen -> book.painting(pen, ALL.get(chapter))));
    }

    /** The same for a chapter with pages of its own. */
    static void add(String name, Identifier ribbons, int u, int ribbonsWidth, int ribbonsHeight, Pages pages) {
        ALL.add(new Chapter(name, ribbons, u, ribbonsWidth, ribbonsHeight, pages));
    }

    Component title() {
        return Component.translatable("spellbeasts.bestiary.chapter." + name);
    }

    static boolean isOnLeft(int chapter) {
        return chapter < 3;
    }

    /** Where its ribbon lies. */
    static int ribbonX(int chapter) {
        return isOnLeft(chapter) ? 18 + chapter * RIBBON_STEP : Math.min(LAST_RIBBON - RIBBON_STEP, LAST_RIBBON - (ALL.size() - 1 - HELP) * RIBBON_STEP) - (HELP - chapter) * RIBBON_STEP;
    }
}
