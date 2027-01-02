package dev.spellbeasts.test;

import dev.spellbeasts.bookwild.BookwildItems;
import dev.spellbeasts.bookwild.CaveBlocks;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.SmithingScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Pictures of the runesilver trident and mace and the runeroot bow and crossbow: held by others, in the own hand, in the air and as icons. {@code -Pbeast=runesilver_weapons} runs only this. */
public final class RunesilverWeaponPictures implements FabricClientGameTest {
    private static final String LOADED = "minecraft:charged_projectiles=[{id:'minecraft:arrow'}]";
    /** What is held, and whether it is also pictured while it is used. */
    private static final String[][] HELD = {
        {"trident", "spellbeasts:runesilver_trident", "use"}, {"trident_of_the_game", "minecraft:trident", ""}, {"mace", "spellbeasts:runesilver_mace", ""}, {"mace_of_the_game", "minecraft:mace", ""},
        {"bow", "spellbeasts:runeroot_bow", "use"}, {"crossbow", "spellbeasts:runeroot_crossbow", "use"},
        {"crossbow_loaded", "spellbeasts:runeroot_crossbow[" + LOADED + "]", ""},
        {"root", "spellbeasts:runeroot", ""},
    };

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!System.getProperty("spellbeasts.beast", "").equals("runesilver_weapons")) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            context.runOnClient(client -> client.options.fov().set(30));
            run(world, "gamerule minecraft:spawn_mobs false", "gamerule minecraft:send_command_feedback false", "gamerule minecraft:advance_time false", "time set 5000",
                "gamemode spectator @p", "fill -30 -61 -4 30 -61 14 minecraft:polished_deepslate", "fill -30 -60 9 30 -54 9 minecraft:deepslate_bricks");
            String[] items = {"{id:'spellbeasts:runesilver_trident'}", "{id:'spellbeasts:runesilver_mace'}", "{id:'spellbeasts:runeroot_bow'}", "{id:'spellbeasts:runeroot_crossbow'}",
                "{id:'spellbeasts:runeroot_crossbow',components:{'minecraft:charged_projectiles':[{id:'minecraft:arrow'}]}}"};
            for (int i = 0; i < items.length; i++) {
                run(world, "summon mannequin " + (i == 0 ? 3.9 : 2.9 - 1.55 * i) + " -60 4 {hide_description:1b,immovable:1b,Silent:1b,Rotation:[" + (i == 0 ? 75 : i == 4 ? 205 : 140) + "f,0f],equipment:{mainhand:" + items[i] + "}}");
            }
            // In a second row, the game's own trident and mace to compare.
            for (int i = 0; i < 4; i++) {
                String item = new String[] {"minecraft:trident", "spellbeasts:runesilver_trident", "minecraft:mace", "spellbeasts:runesilver_mace"}[i];
                run(world, "summon mannequin " + (19.9 - 1.9 * i) + " -60 4 {hide_description:1b,immovable:1b,Silent:1b,Rotation:[" + (i < 2 ? 90 : 120) + "f,0f],equipment:{mainhand:{id:'" + item + "'}}}");
            }
            // In the air, and the one of the game to compare.
            for (int i = 0; i < 2; i++) {
                run(world, "summon trident " + -11 + " " + (-58.8 + i * 0.9) + " 4 {NoGravity:1b,Motion:[0.0001d,0d,0d],Rotation:[90f,0f],item:{id:'" + (i == 0 ? "minecraft:trident" : "spellbeasts:runesilver_trident") + "'}}");
            }
            run(world, "tp @p 0 -60.5 -1.1 0 2");
            shoot(context, world, "held", 2200, 860);
            run(world, "tp @p 16.6 -60.5 -1.1 0 2");
            shoot(context, world, "next_to_the_games_own", 2200, 860);
            run(world, "tp @p -11 -60 -1 0 0");
            shoot(context, world, "thrown", 1280, 720);
            // The trident from near by.
            context.runOnClient(client -> client.options.fov().set(30));
            run(world, "tp @p 2.9 -60.3 1.3 0 12");
            shoot(context, world, "trident_near", 1280, 720);
            // The own hand is only there together with the hotbar.
            context.runOnClient(client -> {
                client.options.fov().set(70);
                if (client.gui.hud.isHidden()) {
                    client.gui.hud.toggle();
                }
            });
            run(world, "kill @e[type=!player]", "gamemode survival @p", "tp @p 0 -60 2 0 0", "item replace entity @p inventory.0 with minecraft:arrow 64");
            // Until the smoke is gone.
            context.waitTicks(60);
            for (String[] one : HELD) {
                run(world, "item replace entity @p weapon.mainhand with " + one[1]);
                context.waitTicks(20);
                shoot(context, world, one[0], 1280, 720);
                if (!one[2].isEmpty()) {
                    context.getInput().holdKey(options -> options.keyUse);
                    context.waitTicks(24);
                    context.takeScreenshot(TestScreenshotOptions.of("runesilver_weapons_" + one[0] + "_used").disableCounterPrefix().withSize(1280, 720));
                    run(world, "item replace entity @p weapon.mainhand with minecraft:air");
                    context.waitTicks(5);
                    context.getInput().releaseKey(options -> options.keyUse);
                }
            }
            for (String item : new String[] {"runeroot", "runesilver_ore", "runesilver_trident", "runesilver_mace", "runeroot_bow", "runeroot_crossbow", "runeroot_crossbow[" + LOADED + "]",
                "runeroot_crossbow[minecraft:charged_projectiles=[{id:'minecraft:firework_rocket'}]]"}) {
                run(world, "give @p spellbeasts:" + item);
            }
            context.waitTicks(10);
            context.getInput().pressKey(options -> options.keyInventory);
            context.waitForScreen(InventoryScreen.class);
            context.waitTicks(5);
            context.takeScreenshot(TestScreenshotOptions.of("runesilver_weapons_inventory").disableCounterPrefix().withSize(1280, 800));
            context.setScreen(() -> null);
            // A bow and a root in the smithing table.
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new SmithingMenu(id, inventory), Component.translatable("container.upgrade")));
                player.containerMenu.getSlot(SmithingMenu.TEMPLATE_SLOT).set(new ItemStack(BookwildItems.RUNESILVER_UPGRADE));
                player.containerMenu.getSlot(SmithingMenu.BASE_SLOT).set(new ItemStack(Items.BOW));
                player.containerMenu.getSlot(SmithingMenu.ADDITIONAL_SLOT).set(new ItemStack(CaveBlocks.RUNEROOT));
            });
            context.waitForScreen(SmithingScreen.class);
            context.waitTicks(10);
            context.takeScreenshot(TestScreenshotOptions.of("runesilver_weapons_smithing").disableCounterPrefix().withSize(1280, 800));
            context.setScreen(() -> null);
        }
    }

    private static void run(TestSingleplayerContext world, String... commands) {
        for (String command : commands) {
            world.getServer().runCommand(command);
        }
    }

    private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, String name, int width, int height) {
        world.getConnection().waitForClientboundPackets();
        context.waitTicks(30);
        context.takeScreenshot(TestScreenshotOptions.of("runesilver_weapons_" + name).disableCounterPrefix().withSize(width, height));
    }
}
