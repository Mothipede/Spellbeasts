package dev.spellbeasts.test.bookwild;

import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.rune.RuneItems;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;

/**
 * Everything made of each of the three woods, whitewood beside the game's pale oak, golden trees grown from saplings, and the rune stone in a
 * crafting table. Only with "-Pbeast=wood", or "-Pbeast=duskwood" for duskwood beside the game's dark oak and under red trees.
 */
public final class WoodPictures implements FabricClientGameTest {
    /** The first layer of air of a flat world. */
    private static final int FLOOR = -60;
    /** What is called otherwise than the rest of its wood. */
    private static final Map<String, String> OLD_NAMES = Map.of(
        "spellbeasts:duskwood_log", "spellbeasts:black_log", "spellbeasts:whitewood_log", "spellbeasts:paper_log",
        "spellbeasts:duskwood_planks", "spellbeasts:shelf_planks", "spellbeasts:duskwood_stairs", "spellbeasts:shelf_stairs");

    @Override
    public void runTest(ClientGameTestContext context) {
        String wanted = System.getProperty("spellbeasts.beast", "");
        if (!List.of("wood", "duskwood", "stone").contains(wanted)) {
            return;
        }
        context.runOnClient(client -> {
            client.options.fov().set(50);
            client.options.vignette().set(false);
            client.gui.hud.toggle();
        });
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            for (String command : List.of("gamerule spawn_mobs false", "gamerule advance_time false", "gamerule random_tick_speed 0", "gamerule send_command_feedback false",
                "weather clear", "time set 4000", "gamemode spectator @a")) {
                world.getServer().runCommand(command);
            }
            if (wanted.equals("stone")) {
                stones(context, world);
                return;
            }
            if (wanted.equals("duskwood")) {
                beside(context, world, "spellbeasts:duskwood", "minecraft:dark_oak", "duskwood_and_dark_oak");
                go(context, world, 7, 3.5, 173, 0);
                doors(world, "spellbeasts:duskwood", 4, 160);
                redTrees(world);
                shoot(context, world, "duskwood_under_red_trees");
                return;
            }
            List<String> woods = List.of("spellbeasts:duskwood", "spellbeasts:whitewood", "spellbeasts:bleached", "minecraft:pale_oak");
            for (int i = 0; i < woods.size(); i++) {
                go(context, world, i * 40 + 6.5, 3.4, 13.5, 14);
                everything(world, woods.get(i), i * 40);
                shoot(context, world, "wood_" + woods.get(i).split(":")[1]);
            }
            go(context, world, 11, 2.6, 76, 3);
            for (int i = 0; i < 3; i++) {
                doors(world, woods.get(i), i * 8, 60);
            }
            shoot(context, world, "doors");
            beside(context, world, "spellbeasts:whitewood", "minecraft:pale_oak", "whitewood_and_pale_oak");
            saplings(context, world);
            runeStone(context, world);
        }
    }

    private static void set(TestSingleplayerContext world, int x, int y, int z, String block) {
        int from = block.indexOf('[');
        String name = from < 0 ? block : block.substring(0, from);
        world.getServer().runCommand("setblock " + x + " " + (FLOOR + y) + " " + z + " " + OLD_NAMES.getOrDefault(name, name) + (from < 0 ? "" : block.substring(from)) + " strict");
    }

    /** A wall of one wood, and in front of it all that is made of it. */
    private static void everything(TestSingleplayerContext world, String wood, int x) {
        for (int y = 0; y < 5; y++) {
            for (int i = 1; i < 13; i++) {
                set(world, x + i, y, 0, wood + "_planks");
            }
            set(world, x, y, 0, wood + "_log[axis=y]");
            set(world, x + 13, y, 0, stripped(wood) + "_log[axis=y]");
        }
        door(world, wood, x + 2, 0, false);
        door(world, wood, x + 5, 0, true);
        for (int i = 0; i < 2; i++) {
            set(world, x + 8 + i, 1, 1, wood + "_trapdoor[facing=south,open=true]");
            set(world, x + 8 + i, 2, 1, wood + "_trapdoor[facing=south,open=true]");
        }
        set(world, x + 11, 2, 1, wood + "_shelf[facing=south]");
        set(world, x + 11, 1, 1, wood + "_button[face=wall,facing=south]");
        set(world, x + 7, 2, 1, wood + "_wall_sign[facing=south]");
        for (int i = 0; i < 3; i++) {
            set(world, x + i, 0, 5, wood + "_fence[east=" + (i < 2) + ",west=" + (i > 0) + "]");
        }
        set(world, x + 3, 0, 5, wood + "_fence_gate[facing=south]");
        set(world, x + 5, 0, 5, wood + "_stairs[facing=west]");
        set(world, x + 6, 0, 5, wood + "_slab");
        set(world, x + 7, 0, 5, wood + "_pressure_plate");
        set(world, x + 8, 0, 5, wood + "_trapdoor");
        set(world, x + 9, 0, 5, wood + "_sign[rotation=0]");
        set(world, x + 10, 0, 5, wood + "_wood");
        set(world, x + 11, 0, 5, stripped(wood) + "_wood");
        set(world, x + 13, 2, 4, wood + "_fence[south=false]");
        set(world, x + 13, 1, 4, wood + "_hanging_sign[attached=true,rotation=0]");
    }

    private static String stripped(String wood) {
        return wood.replace(":", ":stripped_");
    }

    /** Every stone from the left to the right, and from the back to the front the block with a button on it, stairs, slab, wall and pressure plate. */
    private static void stones(ClientGameTestContext context, TestSingleplayerContext world) {
        go(context, world, 5, 8, 13.5, 43);
        List<String> stones = List.of("wild_rock", "black_brick", "smooth_black_stone", "pale_stone", "pale_stone_brick", "smooth_pale_stone");
        for (int i = 0; i < stones.size(); i++) {
            String stone = "spellbeasts:" + stones.get(i);
            int x = i * 2;
            boolean isBrick = stone.endsWith("brick");
            set(world, x, 0, 0, stone.endsWith("wild_rock") ? "spellbeasts:pressed_paper" : isBrick ? stone + "s" : stone);
            set(world, x, 0, 3, stone + "_stairs[facing=north]");
            set(world, x, 0, 5, stone + "_slab");
            set(world, x, 0, 7, stone + "_wall");
            if (!isBrick) {
                set(world, x, 0, 9, stone + "_pressure_plate");
                set(world, x, 0, 1, stone + "_button[face=wall,facing=south]");
            }
        }
        shoot(context, world, "stones");

        go(context, world, 3.5, 2.7, 46.5, 20);
        List<String> polished = List.of("minecraft:polished_blackstone", "spellbeasts:smooth_black_stone", "spellbeasts:smooth_pale_stone");
        for (int i = 0; i < polished.size(); i++) {
            String stone = polished.get(i);
            for (int x = i * 3; x < i * 3 + 2; x++) {
                set(world, x, 0, 40, stone);
                set(world, x, 1, 40, stone);
            }
            set(world, i * 3, 1, 41, stone + "_button[face=wall,facing=south]");
            set(world, i * 3 + 1, 0, 41, stone);
            set(world, i * 3 + 1, 1, 41, stone + "_button[face=floor,facing=north]");
        }
        shoot(context, world, "polished_buttons");
    }

    /** Log, planks, a pair of doors and four trapdoors. */
    private static void doors(TestSingleplayerContext world, String wood, int x, int z) {
        for (int y = 0; y < 4; y++) {
            set(world, x, y, z, wood + "_log[axis=y]");
            for (int i = 1; i < 6; i++) {
                set(world, x + i, y, z, wood + "_planks");
            }
            set(world, x + 6, y, z, stripped(wood) + "_log[axis=y]");
        }
        door(world, wood, x + 1, z, false);
        for (int i = 0; i < 4; i++) {
            set(world, x + 4 + i % 2, 1 + i / 2, z + 1, wood + "_trapdoor[facing=south,open=true]");
        }
    }

    private static void beside(ClientGameTestContext context, TestSingleplayerContext world, String ours, String theirs, String name) {
        go(context, world, 7, 2.6, 131, 3);
        doors(world, ours, 0, 120);
        doors(world, theirs, 8, 120);
        shoot(context, world, name);
    }

    private static void door(TestSingleplayerContext world, String wood, int x, int z, boolean open) {
        for (int y = 0; y < 2; y++) {
            String half = "facing=north,open=" + open + ",half=" + (y == 0 ? "lower" : "upper");
            set(world, x, y, z, wood + "_door[" + half + ",hinge=left]");
            set(world, x + 1, y, z, wood + "_door[" + half + ",hinge=right]");
        }
    }

    private static void redTrees(TestSingleplayerContext world) {
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            for (int x : new int[] {-4, 18}) {
                BlockPos foot = new BlockPos(x, FLOOR, 158);
                level.setBlockAndUpdate(foot, BookwildBlocks.CRIMSON_SAPLING.defaultBlockState());
                for (int i = 0; i < 20 && level.getBlockState(foot).is(BookwildBlocks.CRIMSON_SAPLING); i++) {
                    ((SaplingBlock) BookwildBlocks.CRIMSON_SAPLING).advanceTree(level, foot, level.getBlockState(foot), level.getRandom());
                }
            }
        });
    }

    private static void saplings(ClientGameTestContext context, TestSingleplayerContext world) {
        go(context, world, 11.5, 3.5, 200, -5);
        int grown = world.getServer().computeOnServer(server -> {
            ServerLevel level = server.overworld();
            int trees = 0;
            for (int x : new int[] {0, 11, 22}) {
                BlockPos foot = new BlockPos(x, FLOOR, 180);
                level.setBlockAndUpdate(foot, BookwildBlocks.GOLDEN_SAPLING.defaultBlockState());
                for (int i = 0; i < 20 && level.getBlockState(foot).is(BookwildBlocks.GOLDEN_SAPLING); i++) {
                    ((SaplingBlock) BookwildBlocks.GOLDEN_SAPLING).advanceTree(level, foot, level.getBlockState(foot), level.getRandom());
                }
                trees += level.getBlockState(foot).is(BlockTags.LOGS) ? 1 : 0;
            }
            return trees;
        });
        if (grown != 3) {
            throw new AssertionError("only " + grown + " of 3 saplings grew");
        }
        shoot(context, world, "golden_saplings_grown");
        go(context, world, 11.5, 3, 189, -20);
        shoot(context, world, "golden_sapling_thorns");
    }

    /** What a player has to put where, in the game's own crafting table. */
    private static void runeStone(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runCommand("gamemode survival @a");
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            BlockPos table = player.blockPosition().east();
            player.level().setBlockAndUpdate(table, Blocks.CRAFTING_TABLE.defaultBlockState());
            player.openMenu(Blocks.CRAFTING_TABLE.defaultBlockState().getMenuProvider(player.level(), table));
            for (int slot = 1; slot <= 9; slot++) {
                ItemStack stack = slot == 2 ? new ItemStack(Items.REDSTONE) : slot == 4 || slot == 6 ? ItemStack.EMPTY : new ItemStack(slot > 6 ? Items.POLISHED_BLACKSTONE_BRICK_SLAB : Items.POLISHED_BLACKSTONE_BRICKS);
                player.containerMenu.getSlot(slot).set(stack);
            }
            player.containerMenu.broadcastChanges();
            if (!player.containerMenu.getSlot(0).getItem().is(RuneItems.STONE.asItem())) {
                throw new AssertionError("that makes " + player.containerMenu.getSlot(0).getItem() + " and no rune stone");
            }
        });
        context.waitForScreen(CraftingScreen.class);
        context.waitTicks(5);
        context.runOnClient(client -> client.gui.toastManager().clear());
        context.takeScreenshot(TestScreenshotOptions.of("rune_stone_recipe").withSize(1600, 900));
    }

    /** Looks north from there, {@code y} above the floor. */
    private static void go(ClientGameTestContext context, TestSingleplayerContext world, double x, double y, double z, double pitch) {
        world.getServer().runCommand(String.format(Locale.ROOT, "tp @p %.2f %.2f %.2f 180 %.1f", x + 0.5, FLOOR + y - 1.0, z, pitch));
        context.waitTicks(20);
    }

    private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, String name) {
        context.waitTicks(20);
        world.getConnection().waitForChunksRender();
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1600, 900));
    }
}
