package dev.spellbeasts.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.bestiary.Bestiary;
import dev.spellbeasts.bestiary.LorePageItem;
import dev.spellbeasts.bestiary.WildFinds;
import dev.spellbeasts.shapeshifter.Lands;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

/** What only Extended adds to the bestiary: the old portal, the key fragments, the Rune Wilds and the curses. Written to {@code build/pictures/bestiary_portal.png} and {@code bestiary_wilds*.png}, and the lore pages as items to {@code lore_page_items.png}. */
public final class WildPagePictures implements FabricClientGameTest {
    private static final String TEXT = "spellbeasts.bestiary.";

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("bestiary")) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            context.getInput().resizeWindow(1280, 960);
            context.getInput().pressKey(InputConstants.KEY_J);
            context.waitTicks(5);
            context.clickScreenButton("spellbeasts.bestiary.chapter.portal");
            Sheet sheet = new Sheet(context, "bestiary_portal", 1280, 960);
            context.waitTicks(25);
            sheet.shoot("being written");
            context.waitTicks(40);
            sheet.shoot("the old portal, before its page is found");
            context.clickScreenButton("spellbeasts.bestiary.chapter.help");
            context.waitTicks(65);
            sheet.shoot("how it works, with the key fragments");
            sheet.save();

            Sheet heard = new Sheet(context, "bestiary_wilds_nothing_found", 1280, 960);
            leaf(context, heard, "wilds", 3);
            leaf(context, heard, "curses", 2);
            // The Shifters and the lore pages stand at the end of their chapter, right before the curses.
            context.clickScreenButton(TEXT + "chapter.curses");
            for (int i = 0; i < 6; i++) {
                context.clickScreenButton(TEXT + "back");
                shoot(context, heard);
            }
            leaf(context, heard, "lore", 4);
            heard.save();

            world.getServer().runOnServer(server -> Bestiary.note(server.getPlayerList().getPlayers().getFirst(), everything()));
            world.getConnection().waitForChunksRender();
            // The first click leads to the news, and the second one to the beginning.
            context.waitTicks(10);
            context.clickScreenButton(TEXT + "chapter.curses");
            context.clickScreenButton(TEXT + "chapter.wilds");
            Sheet wilds = new Sheet(context, "bestiary_wilds", 1280, 960);
            leaf(context, wilds, "wilds", 13);
            wilds.save();
            Sheet curses = new Sheet(context, "bestiary_curses", 1280, 960);
            leaf(context, curses, "curses", 11);
            curses.save();
            Sheet lore = new Sheet(context, "bestiary_lore", 1280, 960);
            leaf(context, lore, "lore", 4);
            leaf(context, lore, "portal", 1);
            lore.save();
            context.setScreen(() -> null);
            pagesAsItems(context, world);
            context.getInput().resizeWindow(854, 480);
        }
    }

    /** The lore pages in the hotbar, all but the first, each with the cursor on it. The player knows them all, so they stay items. */
    private static void pagesAsItems(ClientGameTestContext context, TestSingleplayerContext world) {
        List<String> pages = LorePageItem.all().subList(LorePageItem.all().size() - 9, LorePageItem.all().size());
        world.getServer().runOnServer(server -> {
            for (int i = 0; i < pages.size(); i++) {
                server.getPlayerList().getPlayers().getFirst().getInventory().setItem(i, LorePageItem.of(pages.get(i)));
            }
        });
        context.waitTicks(5);
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        Sheet items = new Sheet(context, "lore_page_items", 1280, 960);
        for (int i = 0; i < pages.size(); i++) {
            int slot = i;
            double[] at = context.computeOnClient(client -> {
                double scale = client.getWindow().getGuiScale();
                return new double[] {((client.getWindow().getGuiScaledWidth() - 176) / 2 + 16 + slot * 18) * scale, ((client.getWindow().getGuiScaledHeight() - 166) / 2 + 150) * scale};
            });
            context.getInput().setCursorPos(at[0], at[1]);
            context.waitTicks(2);
            items.shoot("");
        }
        items.save();
        context.setScreen(() -> null);
    }

    /** So many of the first pages of a chapter. */
    private static void leaf(ClientGameTestContext context, Sheet sheet, String chapter, int spreads) {
        context.clickScreenButton(TEXT + "chapter." + chapter);
        for (int i = 0; i < spreads; i++) {
            if (i > 0) {
                context.clickScreenButton(TEXT + "next");
            }
            shoot(context, sheet);
        }
    }

    /** A click beside the book finishes the writing. */
    private static void shoot(ClientGameTestContext context, Sheet sheet) {
        context.waitTicks(1);
        context.getInput().setCursorPos(5, 5);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        sheet.shoot("");
    }

    private static Set<String> everything() {
        Set<String> all = new HashSet<>(Set.of(WildFinds.RUIN, WildFinds.ARENA, WildFinds.TEMPLE, WildFinds.SHAPESHIFTER));
        LorePageItem.all().forEach(page -> all.add(Bestiary.lorePage(page)));
        List<BeastType<?>> cursing = BeastTypes.all().stream().<BeastType<?>>map(type -> type).filter(WildFinds::isCurseBeast).toList();
        for (Lands lands : Lands.values()) {
            all.add(WildFinds.been(lands));
            all.add(WildFinds.piece(lands));
            lands.beasts().forEach(type -> all.add(WildFinds.shape(lands, type)));
            cursing.forEach(type -> all.add(WildFinds.livesIn(type, lands)));
        }
        for (BeastType<?> type : cursing) {
            all.add(Bestiary.met(type));
            all.add(WildFinds.cursedBy(type));
        }
        return all;
    }
}
