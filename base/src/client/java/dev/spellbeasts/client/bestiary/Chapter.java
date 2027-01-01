package dev.spellbeasts.client.bestiary;

import dev.spellbeasts.Spellbeasts;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * A bookmark of the bestiary.
 *
 * @param name    its text is {@code spellbeasts.bestiary.chapter.<name>}
 * @param ribbons the picture that its ribbon is in: one below the other closed, closed and lit, and open
 * @param u       where in that picture
 */
public record Chapter(String name, Identifier ribbons, int u, int ribbonsWidth, int ribbonsHeight) {
    static final int BEASTS = 0;
    static final int LEGENDS = 1;
    static final int ENCHANTMENTS = 2;
    static final int LORE = 3;
    static final int MAPS = 4;
    static final int HELP = 5;
    private static final List<String> NAMES = List.of("beasts", "legends", "enchantments", "lore", "maps", "help");
    /** The drawing on a page of its own, and the ribbon to the right of it. */
    private static final int PAINTING = 128;
    static final List<Chapter> ALL = new ArrayList<>();

    static {
        for (String name : NAMES) {
            ALL.add(new Chapter(name, Spellbeasts.id("textures/gui/bestiary/ribbons.png"), ALL.size() * 16, 96, 96));
        }
    }

    /**
     * Puts one more chapter at the end of the book, for a mod that adds to this one: two pages with one large drawing. Everything
     * about it goes by its name: the picture {@code textures/gui/bestiary/<name>.png}, with the drawing and the ribbon, and the texts
     * {@code spellbeasts.bestiary.<name>} and {@code spellbeasts.bestiary.<name>.title}.
     */
    public static void add(String name) {
        ALL.add(new Chapter(name, Spellbeasts.id("textures/gui/bestiary/" + name + ".png"), PAINTING, 144, 150));
    }

    boolean isAdded() {
        return !NAMES.contains(name);
    }

    Component title() {
        return Component.translatable("spellbeasts.bestiary.chapter." + name);
    }

    static boolean isOnLeft(int chapter) {
        return chapter < 3;
    }

    /** Where its ribbon lies. */
    static int ribbonX(int chapter) {
        return 18 + chapter * 20 + (isOnLeft(chapter) ? 0 : 160);
    }
}
