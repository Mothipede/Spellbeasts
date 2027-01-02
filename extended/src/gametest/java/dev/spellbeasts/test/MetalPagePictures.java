package dev.spellbeasts.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.spellbeasts.bestiary.Bestiary;
import dev.spellbeasts.bestiary.WildFinds;
import dev.spellbeasts.bookwild.BookwildItems;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.item.Item;

/** The chapter about runesilver, before anything is found and after: {@code build/pictures/bestiary_runesilver*.png}. Only these with {@code -Pbeast=runesilver}. */
public final class MetalPagePictures implements FabricClientGameTest {
    private static final String TEXT = "spellbeasts.bestiary.";
    private static final int PAGES = 4;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!List.of("", "bestiary", "runesilver").contains(System.getProperty("spellbeasts.beast", ""))) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            context.getInput().resizeWindow(1280, 960);
            context.getInput().pressKey(InputConstants.KEY_J);
            context.waitTicks(5);
            leaf(context, "bestiary_runesilver_nothing_found");
            world.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                Bestiary.note(player, Set.of(WildFinds.RUNESILVER, WildFinds.RUNEROOT, WildFinds.UPGRADE));
                for (Item gear : List.of(BookwildItems.RUNESILVER_SWORD, BookwildItems.RUNESILVER_PICKAXE, BookwildItems.RUNESILVER_CHESTPLATE, BookwildItems.RUNESILVER_SHIELD)) {
                    Bestiary.note(player, Set.of(WildFinds.gear(gear)));
                }
            });
            context.waitTicks(10);
            // The first click leads to the news, and the second one to the beginning.
            context.clickScreenButton(TEXT + "chapter.metal");
            context.clickScreenButton(TEXT + "chapter.curses");
            leaf(context, "bestiary_runesilver");
            context.setScreen(() -> null);
            context.getInput().resizeWindow(854, 480);
        }
    }

    private static void leaf(ClientGameTestContext context, String file) {
        Sheet sheet = new Sheet(context, file, 1280, 960);
        context.clickScreenButton(TEXT + "chapter.metal");
        for (int i = 0; i < PAGES; i++) {
            if (i > 0) {
                context.clickScreenButton(TEXT + "next");
            }
            // A click beside the book finishes the writing.
            context.waitTicks(1);
            context.getInput().setCursorPos(5, 5);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(2);
            sheet.shoot("");
        }
        sheet.save();
    }
}
