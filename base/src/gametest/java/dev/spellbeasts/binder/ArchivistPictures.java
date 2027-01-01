package dev.spellbeasts.binder;

import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.test.Sheet;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The advancements and the Catcher's theft. Written to {@code build/pictures/archivist_*.png}. */
public final class ArchivistPictures implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("archivists")) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            var server = world.getServer();
            server.runCommand("gamerule minecraft:spawn_mobs false");
            server.runCommand("time set noon");

            server.runCommand("advancement grant @a from spellbeasts:root");
            context.waitTicks(10);
            Sheet advancements = new Sheet(context, "archivist_advancements", 854, 480);
            context.setScreen(() -> new AdvancementsScreen(Minecraft.getInstance().player.connection.getAdvancements()));
            context.waitTicks(10);
            context.getInput().setCursorPos(0, 0);
            // The window shows only a part of the tree, so it is moved over all of it.
            for (int part = 0; part < 8; part++) {
                int right = part / 4;
                int down = part % 4;
                context.runOnClient(client -> {
                    client.gui.screen().mouseScrolled(0, 0, 100, 100);
                    client.gui.screen().mouseScrolled(0, 0, right * -12, down * -6);
                });
                context.waitTicks(3);
                advancements.shoot("advancements, " + right + " to the right, " + down + " down");
            }
            context.setScreen(() -> null);
            advancements.save();
            context.waitTicks(200);

            server.runCommand("gamemode survival @a");
            server.runCommand("tp @a 0.5 -60 2.3 180 15");
            Sheet theft = new Sheet(context, "archivist_theft", 640, 400);
            server.runOnServer(running -> {
                ServerLevel level = running.overworld();
                ServerPlayer player = running.getPlayerList().getPlayers().getFirst();
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
                Chains.set(player, Chains.FULL - 1);
                Catcher catcher = BinderModule.CATCHER.create(level, EntitySpawnReason.COMMAND);
                catcher.setBeastLevel(2);
                catcher.snapTo(0.5, -60, 0.5, 0, 0);
                level.addFreshEntity(catcher);
                catcher.setTarget(player);
                Poses.attack(catcher, Catcher.SLAP);
            });
            // A picture takes longer than a tick.
            server.runCommand("tick freeze");
            for (int i = 1; i <= 16; i++) {
                server.runCommand("tick step 3");
                context.waitTicks(6);
                theft.shoot(i * 3 + " ticks");
            }
            server.runCommand("tick unfreeze");
            theft.save();
        }
    }
}
