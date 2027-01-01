package dev.spellbeasts.bestiary;

import com.mojang.blaze3d.platform.InputConstants;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.beast.gravemare.GravemareModule;
import dev.spellbeasts.beast.owl.OwlModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.beast.riptail.RiptailModule;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.beast.webspider.WebSpiderModule;
import dev.spellbeasts.test.Sheet;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.world.item.enchantment.Enchantments;

/** The bestiary with nothing found, with a few finds and with everything, opened with the real button. Written to {@code build/pictures/bestiary*.png}. */
public final class BestiaryPictures implements FabricClientGameTest {
    private static final int ON_SHEET = 12;
    private static final String TEXT = "spellbeasts.bestiary.";

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("bestiary")) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            Sheet where = new Sheet(context, "bestiary_button", 1280, 960);
            context.getInput().resizeWindow(1280, 960);
            context.getInput().pressKey(options -> options.keyInventory);
            context.waitTicks(3);
            where.shoot("the book in the inventory");
            context.getInput().setCursorPos(4 * (72 + 134 + 10), 4 * (37 + 61 + 9));
            context.waitTicks(3);
            where.shoot("under the pointer");
            context.clickScreenButton("spellbeasts.bestiary");
            context.waitTicks(60);
            where.shoot("after a click");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(3);
            where.shoot("after Escape");
            context.runOnClient(client -> {
                if (!(client.gui.screen() instanceof AbstractContainerScreen<?>)) {
                    throw new AssertionError("Escape leads to " + client.gui.screen() + " and not back to the inventory");
                }
            });
            context.runOnClient(client -> ((AbstractRecipeBookScreen<?>) client.gui.screen()).children().stream().filter(ImageButton.class::isInstance)
                    .map(ImageButton.class::cast).findFirst().orElseThrow().onPress(null));
            context.waitTicks(3);
            where.shoot("beside the recipe book");
            context.setScreen(() -> null);
            world.getServer().runCommand("gamemode creative @a");
            context.waitTicks(5);
            context.getInput().pressKey(options -> options.keyInventory);
            context.waitTicks(3);
            where.shoot("Creative mode, where it is only in the last tab");
            context.getInput().setCursorPos(976, 808);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(3);
            where.shoot("the last tab");
            context.setScreen(() -> null);
            world.getServer().runCommand("gamemode survival @a");
            where.save();
            // A screen has no less room than this, whatever the size of the window.
            context.getInput().resizeWindow(1280, 960);
            context.getInput().pressKey(InputConstants.KEY_B);
            context.waitTicks(3);

            Sheet first = new Sheet(context, "bestiary_first_look", 1280, 960);
            for (int i = 0; i < 6; i++) {
                first.shoot("the ink after " + (3 + i * 10) + " ticks");
                context.waitTicks(10);
            }
            Sheet heard = new Sheet(context, "bestiary_nothing_found", 1280, 960);
            chapters(context, heard);
            beast(context, heard, RazorbackModule.TYPE);
            beast(context, heard, StormheronModule.TYPE);

            List<Sheet> allHeard = wholeBook(context, "bestiary_all_heard_");

            // While the book is open.
            note(world, Set.of(
                    Bestiary.met(RazorbackModule.TYPE), Bestiary.livesIn(RazorbackModule.TYPE, BeastGroup.PLAINS), Bestiary.gives(RazorbackModule.TYPE, Enchantments.SHARPNESS),
                    Bestiary.metRare(RazorbackModule.TYPE), Bestiary.met(RiptailModule.TYPE),
                    Bestiary.met(GravemareModule.TYPE), Bestiary.gives(GravemareModule.TYPE, Enchantments.SMITE), Bestiary.livesIn(GravemareModule.TYPE, BeastGroup.NETHER),
                    Bestiary.met(StormheronModule.TYPE), Bestiary.livesIn(StormheronModule.TYPE, BeastGroup.WATER), Bestiary.gives(StormheronModule.TYPE, Enchantments.FORTUNE),
                    Bestiary.met(OwlModule.TYPE), Bestiary.lorePage("1"), Bestiary.metArchivist(BinderModule.GUARD)));
            context.clickScreenButton(TEXT + "chapter.help");
            Sheet some = new Sheet(context, "bestiary_some_found", 1280, 960);
            for (int i = 0; i < 4; i++) {
                some.shoot("news");
                context.waitTicks(7);
            }
            context.clickScreenButton(TEXT + "chapter.legends");
            finish(context);
            some.shoot("a bookmark with news opens at the news");
            chapters(context, some);
            beast(context, some, RazorbackModule.TYPE);
            context.clickScreenButton(TEXT + "rare");
            context.waitTicks(3);
            some.shoot("the rare one");

            note(world, everything());
            // The longest name there is.
            beast(context, some, WebSpiderModule.TYPE);
            context.clickScreenButton(TEXT + "rare");
            context.waitTicks(3);
            some.shoot("a long name");
            List<Sheet> all = wholeBook(context, "bestiary_all_found_");
            context.setScreen(() -> null);
            Stream.of(List.of(first, heard, some), allHeard, all).flatMap(List::stream).forEach(Sheet::save);
            context.getInput().resizeWindow(854, 480);
        }
    }

    /** Every page from the first one to the last, as the reader knows them now. */
    private static List<Sheet> wholeBook(ClientGameTestContext context, String name) {
        List<Sheet> all = new ArrayList<>();
        // A bookmark with news leads to the news first, and to the beginning with the next click.
        context.clickScreenButton(TEXT + "chapter.beasts");
        context.clickScreenButton(TEXT + "chapter.beasts");
        while (press(context, TEXT + "back")) {
            context.waitTicks(1);
        }
        int spreads = 0;
        do {
            finish(context);
            if (spreads % ON_SHEET == 0) {
                all.add(new Sheet(context, name + (spreads / ON_SHEET + 1), 1280, 960));
            }
            all.getLast().shoot("");
            spreads++;
        } while (press(context, TEXT + "next"));
        return all;
    }

    private static void note(TestSingleplayerContext world, Set<String> finds) {
        world.getServer().runOnServer(server -> Bestiary.note(player(server.getPlayerList().getPlayers()), finds));
        world.getConnection().waitForChunksRender();
    }

    private static Set<String> everything() {
        Set<String> all = new HashSet<>();
        for (BeastType<?> type : BeastTypes.all()) {
            if (type.hasLairs()) {
                all.add(Bestiary.met(type));
                all.add(Bestiary.metRare(type));
                Bestiary.landsOf(type).forEach(land -> all.add(Bestiary.livesIn(type, land)));
                Stream.concat(type.gives().stream(), type.givesInNether().stream()).forEach(gift -> all.add(Bestiary.gives(type, gift)));
            }
        }
        for (String page : LorePageItem.PAGES) {
            all.add(Bestiary.lorePage(page));
            ArchivistDrawing.of(page).forEach(part -> all.addAll(part.finds()));
        }
        return all;
    }

    private static void chapters(ClientGameTestContext context, Sheet sheet) {
        for (String chapter : List.of("beasts", "legends", "enchantments", "lore", "maps", "help")) {
            context.clickScreenButton(TEXT + "chapter." + chapter);
            finish(context);
            sheet.shoot(chapter);
            if (chapter.equals("maps")) {
                context.clickScreenButton(TEXT + "next");
                finish(context);
                sheet.shoot("the first lands");
            }
        }
    }

    private static void beast(ClientGameTestContext context, Sheet sheet, BeastType<?> type) {
        context.clickScreenButton(TEXT + "chapter." + (type.isBoss() ? "legends" : "beasts"));
        for (int i = 0; i < 2 && !press(context, type.entity().getDescriptionId()); i++) {
            context.clickScreenButton(TEXT + "next");
        }
        finish(context);
        sheet.shoot(type.id().getPath());
    }

    /** @return false if there is no such button on these pages */
    private static boolean press(ClientGameTestContext context, String text) {
        boolean isPressed = context.tryClickScreenButton(text);
        context.waitTicks(1);
        return isPressed;
    }

    /** A click beside the book finishes the writing. */
    private static void finish(ClientGameTestContext context) {
        context.waitTicks(1);
        context.getInput().setCursorPos(5, 5);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
    }

    private static ServerPlayer player(List<ServerPlayer> players) {
        return players.getFirst();
    }
}
