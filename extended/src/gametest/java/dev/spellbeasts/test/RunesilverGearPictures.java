package dev.spellbeasts.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

/** Pictures of runesilver gear, worn and held, next to iron, and of its blocks. {@code -Pbeast=runesilver_gear} runs only this. */
public final class RunesilverGearPictures implements FabricClientGameTest {
    /** Each row is one picture. A figure is: metal, tool, which way it looks, and what else its armor has. */
    private static final String[][][] ROWS = {
        {{"iron", "sword", "150", ""}, {"runesilver", "sword", "150", ""}, {"runesilver", "axe", "115", ""}, {"runesilver", "spear", "150", ""}, {"runesilver", "sword", "20", ""}},
        {{"runesilver", "pickaxe", "115", ""}, {"runesilver", "shovel", "115", ""}, {"runesilver", "hoe", "115", ""},
            {"runesilver", "sword", "205", "'minecraft:trim':{pattern:'minecraft:sentry',material:'minecraft:netherite'}"},
            {"runesilver", "sword", "150", "'minecraft:enchantments':{'minecraft:protection':5}"}},
    };
    private static final String[] WEARERS = {"zombie", "skeleton", "piglin", "armor_stand", "zombie"};

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!System.getProperty("spellbeasts.beast", "").equals("runesilver_gear")) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            context.runOnClient(client -> {
                client.gui.hud.toggle();
                client.options.fov().set(30);
            });
            for (String command : new String[] {"gamerule minecraft:spawn_mobs false", "gamerule minecraft:send_command_feedback false", "gamerule minecraft:advance_time false",
                "time set 5000", "gamemode spectator @p", "fill -30 -61 -4 60 -61 14 minecraft:polished_deepslate", "fill -30 -60 9 60 -54 9 minecraft:deepslate_bricks"}) {
                world.getServer().runCommand(command);
            }
            for (int row = 0; row < ROWS.length; row++) {
                for (int i = 0; i < ROWS[row].length; i++) {
                    String[] figure = ROWS[row][i];
                    summon(world, "mannequin", row * 14 + 3.5 - 1.45 * i, figure, "hide_description:1b,immovable:1b");
                }
            }
            for (int i = 0; i < WEARERS.length; i++) {
                summon(world, WEARERS[i], 28 + 3.5 - 1.45 * i, new String[] {"runesilver", "sword", "160", ""}, "NoAI:1b,ShowArms:1b,IsImmuneToZombification:1b" + (i == 4 ? ",IsBaby:1b" : ""));
            }
            world.getServer().runCommand("fill 44 -60 5 45 -60 5 spellbeasts:runesilver_ore");
            world.getServer().runCommand("setblock 44 -59 5 spellbeasts:runesilver_ore");
            world.getServer().runCommand("fill 41 -60 5 42 -60 5 spellbeasts:runesilver_block");
            world.getServer().runCommand("setblock 41 -59 5 spellbeasts:runesilver_block");
            for (int picture = 0; picture <= ROWS.length + 1; picture++) {
                world.getServer().runCommand("tp @p " + picture * 14 + " -60.5 -1.1 0 2");
                world.getConnection().waitForClientboundPackets();
                context.waitTicks(30);
                context.takeScreenshot(TestScreenshotOptions.of("runesilver_gear_" + picture).disableCounterPrefix().withSize(2200, 860));
            }
            world.getServer().runCommand("gamemode survival @p");
            for (String item : new String[] {"ore", "block", "ingot", "sword", "spear", "axe", "pickaxe", "shovel", "hoe", "helmet", "chestplate", "leggings", "boots"}) {
                world.getServer().runCommand("give @p spellbeasts:runesilver_" + item);
            }
            world.getServer().runCommand("give @p spellbeasts:raw_runesilver");
            world.getServer().runCommand("give @p spellbeasts:runesilver_upgrade");
            world.getServer().runCommand("give @p minecraft:netherite_upgrade_smithing_template");
            context.waitTicks(10);
            context.getInput().pressKey(options -> options.keyInventory);
            context.waitForScreen(InventoryScreen.class);
            context.waitTicks(5);
            context.takeScreenshot(TestScreenshotOptions.of("runesilver_gear_inventory").disableCounterPrefix().withSize(1280, 800));
            context.setScreen(() -> null);
        }
    }

    private static void summon(TestSingleplayerContext world, String who, double x, String[] figure, String more) {
        String item = (figure[0].equals("iron") ? "minecraft:" : "spellbeasts:") + figure[0] + "_";
        StringBuilder worn = new StringBuilder("mainhand:{id:'" + item + figure[1] + "'}");
        for (String[] piece : new String[][] {{"head", "helmet"}, {"chest", "chestplate"}, {"legs", "leggings"}, {"feet", "boots"}}) {
            worn.append("," + piece[0] + ":{id:'" + item + piece[1] + "',components:{" + figure[3] + "}}");
        }
        world.getServer().runCommand("summon " + who + " " + x + " -60 4 {" + more + ",Silent:1b,NoGravity:1b,Rotation:[" + figure[2] + "f,0f],equipment:{" + worn + "}}");
    }
}
