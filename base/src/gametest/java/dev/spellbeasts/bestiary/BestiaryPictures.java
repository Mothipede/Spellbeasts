package dev.spellbeasts.bestiary;

import com.mojang.blaze3d.platform.InputConstants;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.gravemare.GravemareModule;
import dev.spellbeasts.beast.owl.OwlModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.test.Sheet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;

/** The bestiary, empty and with a few finds, opened with the real button. Written to {@code build/pictures/bestiary.png}. */
public final class BestiaryPictures implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("bestiary")) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(server -> player(server.getPlayerList().getPlayers()).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BestiaryItem.ITEM)));
            context.waitTicks(10);
            Sheet sheet = new Sheet(context, "bestiary", 640, 480);
            open(context);
            sheet.shoot("the first page");
            for (int page : new int[] {1, 3}) {
                turn(context, page);
                sheet.shoot("nothing found, page " + (page + 1));
            }
            // While the book is open.
            world.getServer().runOnServer(server -> Bestiary.note(player(server.getPlayerList().getPlayers()), Set.of(
                    Bestiary.met(RazorbackModule.TYPE), Bestiary.livesIn(RazorbackModule.TYPE, BeastGroup.PLAINS), Bestiary.gives(RazorbackModule.TYPE, Enchantments.SHARPNESS),
                    Bestiary.met(GravemareModule.TYPE), Bestiary.gives(GravemareModule.TYPE, Enchantments.SMITE), Bestiary.livesIn(GravemareModule.TYPE, BeastGroup.NETHER),
                    Bestiary.met(StormheronModule.TYPE), Bestiary.livesIn(StormheronModule.TYPE, BeastGroup.WATER), Bestiary.gives(StormheronModule.TYPE, Enchantments.FORTUNE),
                    Bestiary.met(OwlModule.TYPE), Bestiary.mapItem(BeastGroup.PLAINS), Bestiary.mapItem(BeastGroup.WATER))));
            context.waitTicks(10);
            int pages = context.computeOnClient(client -> {
                int last = 0;
                while (((BookViewScreen) client.gui.screen()).setPage(last + 1)) {
                    last++;
                }
                return last + 1;
            });
            for (int page = 0; page < pages; page++) {
                turn(context, page);
                sheet.shoot("page " + (page + 1));
            }
            context.setScreen(() -> null);
            context.waitTicks(30);
            sheet.shoot("in the hand");
            sheet.save();
        }
    }

    private static ServerPlayer player(List<ServerPlayer> players) {
        return players.getFirst();
    }

    private static void open(ClientGameTestContext context) {
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(10);
        if (!context.computeOnClient(client -> client.gui.screen() instanceof BookViewScreen)) {
            throw new AssertionError("The book didn't open");
        }
    }

    private static void turn(ClientGameTestContext context, int page) {
        context.runOnClient(client -> ((BookViewScreen) client.gui.screen()).setPage(page));
        context.waitTicks(3);
    }
}
