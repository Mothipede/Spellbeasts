package dev.spellbeasts.client.bestiary;

import dev.spellbeasts.bestiary.BestiaryItem;
import dev.spellbeasts.map.MapsModule;
import dev.spellbeasts.rune.RuneItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/** The steps on the pages about how it works. */
public final class HowItWorks {
    static final List<Step> LEFT = new ArrayList<>(List.of(
            new Step(RuneItems.FRAGMENT, "1"), new Step(RuneItems.STONE_ITEM, "2"), new Step(RuneItems.RUNE, "3")));
    static final List<Step> RIGHT = List.of(
            new Step(MapsModule.LAIR_MAP, "4"), new Step(Items.ENCHANTED_BOOK, "5"), new Step(Items.EXPERIENCE_BOTTLE, "6"), new Step(BestiaryItem.ITEM, "7"));

    private HowItWorks() {}

    /** One more step, for a mod that adds to this one. Its text is {@code spellbeasts.bestiary.help.<name>}. There is room for one of three lines. */
    public static void add(ItemLike item, String name) {
        LEFT.add(new Step(item, name));
    }

    record Step(ItemLike item, String name) {}
}
