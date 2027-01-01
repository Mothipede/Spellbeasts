package dev.spellbeasts.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.spellbeasts.bestiary.BestiaryItem;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** The chapter about the old portal, which only Extended adds to the bestiary. Written to {@code build/pictures/bestiary_portal.png}. */
public final class PortalPagePictures implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("bestiary")) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BestiaryItem.ITEM)));
            context.waitTicks(10);
            context.getInput().resizeWindow(1280, 960);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(5);
            context.clickScreenButton("spellbeasts.bestiary.chapter.portal");
            Sheet sheet = new Sheet(context, "bestiary_portal", 1280, 960);
            context.waitTicks(25);
            sheet.shoot("being written");
            context.waitTicks(40);
            sheet.shoot("the old portal");
            sheet.save();
            context.setScreen(() -> null);
            context.getInput().resizeWindow(854, 480);
        }
    }
}
