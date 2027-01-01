package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.item.BeastTrophies;
import dev.spellbeasts.trophy.Trophies;
import dev.spellbeasts.trophy.Trophy;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;

/** All small trophies on a shelf, one that acts, and what they look like in the inventory. Written to {@code build/pictures/trophies.png}. */
public final class BeastTrophyPictures implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("trophies")) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            var server = world.getServer();
            server.runCommand("gamerule minecraft:spawn_mobs false");
            server.runCommand("gamerule minecraft:advance_time false");
            server.runCommand("time set noon");
            server.runCommand("gamemode creative @a");
            List<BeastType<?>> types = BeastTypes.all().stream().filter(type -> type.hasLairs()).toList();
            server.runOnServer(running -> {
                ServerLevel level = running.overworld();
                for (int i = 0; i < 2 * types.size(); i++) {
                    Trophy trophy = new Trophy(types.get(i % types.size()).id(), i >= types.size());
                    int row = i / 13;
                    BlockPos shelf = new BlockPos(6 - i % 13, -60 + row, 4 + row);
                    BlockPos.betweenClosed(shelf.atY(-60), shelf).forEach(pos -> level.setBlockAndUpdate(pos, Blocks.DARK_OAK_PLANKS.defaultBlockState()));
                    level.setBlockAndUpdate(shelf.above(), Trophies.state(trophy, 8));
                    BlockEntity block = level.getBlockEntity(shelf.above());
                    block.applyComponentsFromItemStack(Trophies.of(trophy));
                    level.sendBlockUpdated(shelf.above(), block.getBlockState(), block.getBlockState(), 3);
                    if (i < 36) {
                        running.getPlayerList().getPlayers().getFirst().getInventory().setItem(i, Trophies.of(trophy));
                    }
                }
            });
            Sheet sheet = new Sheet(context, "trophies", 1280, 720);
            shoot(context, world, sheet, "ordinary ones", "4 -58.6 0.8 0 12", 20);
            shoot(context, world, sheet, "ordinary ones, the others", "-3 -58.6 0.8 0 12", 20);
            shoot(context, world, sheet, "rare ones", "4 -56 3 0 12", 20);
            shoot(context, world, sheet, "rare ones, the others", "-3 -56 3 0 12", 20);
            shoot(context, world, sheet, "close by", "5.5 -58.9 2.6 0 25", 20);
            server.runOnServer(running -> BlockPos.betweenClosed(-6, -59, 4, 6, -58, 5).forEach(pos -> {
                if (running.overworld().getBlockState(pos).is(BeastTrophies.BLOCK)) {
                    running.overworld().blockEvent(pos, BeastTrophies.BLOCK, 1, 1);
                }
            }));
            shoot(context, world, sheet, "touched", "4 -58.6 0.8 0 12", 18);
            context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
            context.waitTicks(10);
            sheet.shoot("in the inventory");
            context.setScreen(() -> null);
            sheet.save();
        }
    }

    private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, Sheet sheet, String name, String place, int wait) {
        world.getServer().runCommand("execute as @a run attribute @s minecraft:gravity base set 0");
        world.getServer().runCommand("gamemode spectator @a");
        world.getServer().runCommand("tp @a " + place);
        context.waitTicks(wait);
        sheet.shoot(name);
        world.getServer().runCommand("gamemode creative @a");
    }
}
