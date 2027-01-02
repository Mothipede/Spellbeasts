package dev.spellbeasts.client.bestiary;

import static dev.spellbeasts.client.bestiary.BestiaryPages.BELOW_TITLE;
import static dev.spellbeasts.client.bestiary.BestiaryPages.DRAWING_HEIGHT;
import static dev.spellbeasts.client.bestiary.BestiaryPages.DRAWING_WIDTH;
import static dev.spellbeasts.client.bestiary.BestiaryPages.text;
import static dev.spellbeasts.client.bestiary.Pen.HEARD;
import static dev.spellbeasts.client.bestiary.Pen.INK;
import static dev.spellbeasts.client.bestiary.Pen.LEFT;
import static dev.spellbeasts.client.bestiary.Pen.RIGHT;
import static dev.spellbeasts.client.bestiary.Pen.WIDTH;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bestiary.WildFinds;
import dev.spellbeasts.bookwild.BookwildItems;
import dev.spellbeasts.bookwild.CaveBlocks;
import dev.spellbeasts.runesilver.Runesilver;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/** The chapter about runesilver: the ore, the runeroot, the upgrade, and the gear that is made of them. Each page is a rumour until its thing is found. */
final class MetalPages {
    /** Below the ribbon, which lies on the right page. */
    private static final int FIRST_LINE = 46;
    private static final int BELOW_DRAWING = 159;
    private static final int GEAR_IN_A_ROW = 4;
    private static final int GEAR_COLUMN = 34;
    private static final int GEAR_ROW = 24;
    private static final int ICON = 16;
    /** From an icon to the words beside it. */
    private static final int WORDS = 22;

    private final BestiaryPages book;
    private final int chapter;

    MetalPages(BestiaryPages book, int chapter) {
        this.book = book;
        this.chapter = chapter;
    }

    void add() {
        addThing("runesilver", WildFinds.RUNESILVER, this::whereAndWhatFor);
        addThing("runeroot", WildFinds.RUNEROOT, this::whereAndWhatFor);
        addThing("upgrade", WildFinds.UPGRADE, this::howToUpgrade);
        List<Item> gear = BuiltInRegistries.ITEM.getOrThrow(Runesilver.GEAR).stream().map(Holder::value).toList();
        Set<String> finds = gear.stream().map(WildFinds::gear).collect(Collectors.toSet());
        book.add(chapter, () -> "metal/gear/" + finds.stream().filter(book.known::knows).count(), finds, pen -> gear(pen, gear));
    }

    private interface RightPage {
        void write(Pen pen, String words, boolean isFound);
    }

    private void addThing(String name, String find, RightPage right) {
        String words = "metal." + name;
        book.add(chapter, () -> "metal/" + name + (book.known.knows(find) ? "/found" : ""), Set.of(find), pen -> {
            boolean isFound = book.known.knows(find);
            pen.title(text(words), chapter);
            pen.picture(Spellbeasts.id("textures/gui/bestiary/metal/" + name + ".png"), LEFT + (WIDTH - DRAWING_WIDTH) / 2, BELOW_TITLE - 2,
                    isFound ? DRAWING_WIDTH : 0, 0, DRAWING_WIDTH, DRAWING_HEIGHT, 256, 200);
            pen.text(text(words + (isFound ? ".looks" : ".heard")), LEFT, BELOW_DRAWING, WIDTH, isFound ? INK : HEARD);
            right.write(pen, words, isFound);
        });
    }

    private void whereAndWhatFor(Pen pen, String words, boolean isFound) {
        int y = pen.heading(text("metal.where"), RIGHT, FIRST_LINE);
        y = pen.text(text(words + (isFound ? ".where" : ".rumour")), RIGHT, y, WIDTH, isFound ? INK : HEARD);
        y = pen.heading(text("metal.use"), RIGHT, y + 8);
        pen.text(isFound ? text(words + ".use") : text("not_known"), RIGHT, y, WIDTH, isFound ? INK : HEARD);
    }

    private void howToUpgrade(Pen pen, String words, boolean isFound) {
        if (!isFound) {
            whereAndWhatFor(pen, words, false);
            return;
        }
        int y = pen.heading(text("metal.use"), RIGHT, FIRST_LINE);
        y = pen.text(text(words + ".table"), RIGHT, y, WIDTH, INK) + 6;
        List<ItemLike> with = List.of(BookwildItems.RUNESILVER_INGOT, CaveBlocks.RUNEROOT, Items.DIAMOND);
        for (int i = 0; i < with.size(); i++) {
            pen.item(new ItemStack(with.get(i)), RIGHT, y);
            y = pen.text(text(words + "." + (i + 1)), RIGHT + WORDS, y, WIDTH - WORDS, INK) + 4;
        }
    }

    private void gear(Pen pen, List<Item> gear) {
        pen.title(text("metal.gear"), chapter);
        for (int i = 0; i < gear.size(); i++) {
            int x = LEFT + 9 + i % GEAR_IN_A_ROW * GEAR_COLUMN;
            int y = BELOW_TITLE + 2 + i / GEAR_IN_A_ROW * GEAR_ROW;
            if (book.known.knows(WildFinds.gear(gear.get(i)))) {
                ItemStack stack = new ItemStack(gear.get(i));
                pen.item(stack, x, y);
                pen.area(stack.getHoverName(), stack.getHoverName(), x, y, ICON, ICON, false, () -> { });
            } else {
                pen.line(Pen.Hand.TITLE, Component.literal("?"), x + 5, y - 3, HEARD);
            }
        }
        boolean isAny = gear.stream().map(WildFinds::gear).anyMatch(book.known::knows);
        if (isAny) {
            pen.text(text("metal.gear.about"), LEFT, BELOW_DRAWING, WIDTH, INK);
        }
        int y = pen.heading(text("metal.holds"), RIGHT, FIRST_LINE);
        pen.longText(text(isAny ? "metal.gear.known" : "metal.gear.rumour"), RIGHT, y, WIDTH, isAny ? INK : HEARD);
    }
}
