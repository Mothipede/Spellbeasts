package dev.spellbeasts.rune;

import dev.spellbeasts.test.Sheet;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** The rune stone while a rune is made on it. Written to {@code build/pictures/rune_stone.png}. */
public final class RuneStonePictures implements FabricClientGameTest {
    private static final BlockPos AT = new BlockPos(0, -60, 0);

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("rune_stone")) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            var server = world.getServer();
            server.runCommand("gamerule minecraft:spawn_mobs false");
            server.runCommand("time set noon");
            server.runOnServer(running -> {
                ServerLevel level = running.overworld();
                level.setBlockAndUpdate(AT, RuneItems.STONE.defaultBlockState());
                level.setBlockAndUpdate(AT.east(2), Blocks.ENCHANTING_TABLE.defaultBlockState());
                level.setBlockAndUpdate(AT.west(2), Blocks.STONECUTTER.defaultBlockState());
            });
            server.runCommand("execute as @a run attribute @s minecraft:gravity base set 0");
            server.runCommand("gamemode spectator @a");
            server.runCommand("tp @a 0.5 -60 -2.2 0 22");
            context.waitTicks(20);
            Sheet sheet = new Sheet(context, "rune_stone", 1280, 720);
            sheet.shoot("empty, between vanilla blocks");
            server.runCommand("tp @a 0.5 -59.8 -0.9 0 32");
            server.runOnServer(running -> stone(running.overworld()).setFragments(3));
            context.waitTicks(10);
            sheet.shoot("three fragments");
            // Every tick of it, for a clip. A picture takes longer than a tick, so the game waits for it.
            server.runCommand("tick freeze");
            Sheet clip = new Sheet(context, "rune_stone_clip", 640, 360);
            for (int count = 0; count <= RuneStoneBlock.FRAGMENTS; count++) {
                int fragments = count;
                server.runOnServer(running -> stone(running.overworld()).setFragments(fragments));
                for (int i = 0; i < 4 && count < RuneStoneBlock.FRAGMENTS; i++) {
                    server.runCommand("tick step 1");
                    context.waitTicks(3);
                    clip.shoot("");
                }
            }
            server.runOnServer(running -> {
                ServerLevel level = running.overworld();
                stone(level).begin();
                level.setBlockAndUpdate(AT, RuneItems.STONE.defaultBlockState().setValue(RuneStoneBlock.LIT, true));
                level.scheduleTick(AT, RuneItems.STONE, RuneStoneBlock.TAKES);
            });
            for (int i = 0; i < 50; i++) {
                server.runCommand("tick step 1");
                context.waitTicks(3);
                clip.shoot("");
                if (i == 8) {
                    sheet.shoot("they shake");
                } else if (i == 14) {
                    sheet.shoot("they fly together");
                } else if (i == 40) {
                    sheet.shoot("the rune");
                }
            }
            server.runCommand("tick unfreeze");
            clip.save();
            sheet.save();
        }
    }

    private static RuneStoneBlockEntity stone(ServerLevel level) {
        return (RuneStoneBlockEntity) level.getBlockEntity(AT);
    }
}
