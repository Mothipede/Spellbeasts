package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.trophy.Trophies;
import dev.spellbeasts.trophy.Trophy;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** The living trophies of the super rare spell bosses, by day, by night and when they are touched. */
public final class GreatTrophyPictures implements FabricClientGameTest {
    private static final int FRAMES = 180;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!System.getProperty("spellbeasts.beast", "").equals("great_trophies")) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            var server = world.getServer();
            server.runCommand("gamerule minecraft:spawn_mobs false");
            server.runCommand("gamerule minecraft:advance_time false");
            server.runCommand("time set noon");
            List<BeastType<?>> types = BeastTypes.all().stream().filter(BeastType::isBoss).toList();
            server.runOnServer(running -> {
                ServerLevel level = running.overworld();
                for (int i = 0; i < types.size(); i++) {
                    Trophy trophy = new Trophy(types.get(i).id(), true, Optional.of(new Trophy.Win("Alex", 100 + 37 * i)));
                    BlockPos at = at(i);
                    level.setBlockAndUpdate(at, Trophies.state(trophy, 8));
                    BlockEntity block = level.getBlockEntity(at);
                    block.applyComponentsFromItemStack(Trophies.of(trophy));
                    level.sendBlockUpdated(at, block.getBlockState(), block.getBlockState(), 3);
                    running.getPlayerList().getPlayers().getFirst().getInventory().setItem(i, Trophies.of(trophy));
                }
            });
            Sheet sheet = new Sheet(context, "great_trophies", 1280, 720);
            server.runCommand("gamemode creative @a");
            for (int i = 0; i < types.size(); i++) {
                server.runCommand("tp @a " + (at(i).getX() + 1.4) + " -59.5 0.6 15 3");
                context.waitTicks(30);
                sheet.shoot(types.get(i).id().getPath());
            }
            server.runCommand("tp @a 0.5 -59 -4 0 8");
            context.waitTicks(20);
            sheet.shoot("all six");
            server.runCommand("time set midnight");
            context.waitTicks(20);
            sheet.shoot("at night");
            server.runCommand("time set noon");
            server.runOnServer(running -> {
                for (int i = 0; i < types.size(); i++) {
                    running.overworld().blockEvent(at(i), Trophies.GREAT_BLOCK, 1, 1);
                }
            });
            context.waitTicks(18);
            sheet.shoot("touched");
            context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
            context.waitTicks(10);
            sheet.shoot("in the inventory");
            context.setScreen(() -> null);
            sheet.save();
            film(context, world, types.size());
        }
    }

    /** A walk past them, back and forth: they look round, and each is touched on the way. */
    private static void film(ClientGameTestContext context, TestSingleplayerContext world, int many) {
        for (int frame = 0; frame < FRAMES; frame++) {
            double x = 9.5 - 18.0 * frame / FRAMES;
            world.getServer().runCommand("tp @a " + x + " -59.6 -0.6 0 2");
            int i = frame * many / FRAMES;
            if (frame > 0 && i != (frame - 1) * many / FRAMES || frame == 6) {
                world.getServer().runOnServer(running -> running.overworld().blockEvent(at(i), Trophies.GREAT_BLOCK, 1, i));
            }
            context.waitTicks(2);
            context.takeScreenshot(TestScreenshotOptions.of("trophy_film_%03d".formatted(frame)).withSize(960, 540));
        }
    }

    private static BlockPos at(int i) {
        return new BlockPos(8 - 3 * i, -60, 4);
    }
}
