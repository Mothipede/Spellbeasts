package dev.spellbeasts.test.bookwild;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bookwild.BookBlock;
import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.BookwildItems;
import dev.spellbeasts.bookwild.Doorways;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * The Bookwild's rules: opening a page, blocks, drops, recipes, ink and the glider. The test server has no Bookwild, so the
 * trip itself is tested in {@link BookwildPictures}.
 */
public class BookwildTests {
    /** The left bookshelf of the frame most tests build. The gap is one to the east. */
    private static final BlockPos SHELF = new BlockPos(2, 2, 4);
    private static final BlockPos GAP = SHELF.east();

    private static void frame(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
        helper.setBlock(SHELF, Blocks.CHISELED_BOOKSHELF);
        helper.setBlock(GAP.east(), Blocks.CHISELED_BOOKSHELF);
    }

    private static boolean open(GameTestHelper helper) {
        return Doorways.open(helper.getLevel(), helper.absolutePos(SHELF));
    }

    @GameTest(maxTicks = 700)
    public void pageOpensForThirtySeconds(GameTestHelper helper) {
        frame(helper);
        helper.assertTrue(open(helper), "two shelves one apart should open");
        helper.assertBlockPresent(BookwildBlocks.DOORWAY, GAP);
        helper.assertBlockPresent(BookwildBlocks.DOORWAY, GAP.above());
        helper.runAtTickTime(560, () -> helper.assertBlockPresent(BookwildBlocks.DOORWAY, GAP));
        helper.runAtTickTime(620, () -> {
            helper.assertBlockPresent(Blocks.AIR, GAP);
            helper.assertBlockPresent(Blocks.AIR, GAP.above());
            helper.succeed();
        });
    }

    @GameTest
    public void pageNeedsItsFrame(GameTestHelper helper) {
        frame(helper);
        helper.setBlock(GAP.above(), Blocks.STONE);
        helper.assertFalse(open(helper), "a blocked gap must not open");
        helper.setBlock(GAP.above(), Blocks.AIR);
        helper.setBlock(GAP.east(), Blocks.AIR);
        helper.assertFalse(open(helper), "one shelf must not open");
        helper.setBlock(GAP.east(), Blocks.CHISELED_BOOKSHELF);
        helper.assertTrue(open(helper), "the full frame should open");
        helper.setBlock(GAP.east(), Blocks.AIR);
        helper.assertBlockPresent(Blocks.AIR, GAP);
        helper.assertBlockPresent(Blocks.AIR, GAP.above());
        helper.succeed();
    }

    @GameTest
    public void stackedBooksJoin(GameTestHelper helper) {
        BlockState book = BookwildBlocks.NAVY_BOOK.defaultBlockState();
        for (int y = 1; y <= 4; y++) {
            helper.setBlock(3, y, 3, book);
        }
        BookBlock.Part[] expected = {BookBlock.Part.BOTTOM, BookBlock.Part.MIDDLE, BookBlock.Part.TITLE, BookBlock.Part.TOP};
        for (int i = 0; i < 4; i++) {
            helper.assertBlockProperty(new BlockPos(3, 1 + i, 3), BookBlock.PART, expected[i]);
        }
        helper.succeed();
    }

    @GameTest
    public void looseBooksCrumbleTogether(GameTestHelper helper) {
        BlockState loose = BookwildBlocks.PLUM_BOOK.defaultBlockState().setValue(BookBlock.LOOSE, true);
        for (int y = 1; y <= 3; y++) {
            helper.setBlock(3, y, 3, loose);
        }
        helper.setBlock(4, 1, 3, BookwildBlocks.PLUM_BOOK);
        helper.useBlock(new BlockPos(3, 2, 3));
        for (int y = 1; y <= 3; y++) {
            helper.assertBlockPresent(Blocks.AIR, 3, y, 3);
        }
        helper.assertBlockPresent(BookwildBlocks.PLUM_BOOK, 4, 1, 3);
        helper.succeed();
    }

    @GameTest
    public void blocksDropWhatTheyShould(GameTestHelper helper) {
        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        for (Block block : BuiltInRegistries.BLOCK) {
            String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
            // These drop nothing, or only by chance or with shears.
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(Spellbeasts.MOD_ID)
                || List.of("ink", "doorway", "page_grass", "page_leaves").contains(name) || block.asItem() == Items.AIR) {
                continue;
            }
            List<ItemStack> drops = drops(helper, block, pickaxe);
            Item expected = block == BookwildBlocks.RUNESILVER_ORE ? BookwildItems.RAW_RUNESILVER
                : block == BookwildBlocks.PAPER_TURF ? BookwildBlocks.PAPER_SOIL.asItem()
                : block.asItem();
            helper.assertTrue(drops.size() == 1 && drops.getFirst().is(expected), name + " dropped " + drops);
        }
        helper.assertTrue(drops(helper, BookwildBlocks.PAGE_LEAVES, new ItemStack(Items.SHEARS)).getFirst().is(BookwildBlocks.PAGE_LEAVES.asItem()), "shears should take page leaves");
        BlockState ore = BookwildBlocks.RUNESILVER_ORE.defaultBlockState();
        helper.assertTrue(pickaxe.isCorrectToolForDrops(ore), "diamond should mine runesilver");
        helper.assertFalse(new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(ore), "iron should not mine runesilver");
        helper.assertTrue(new ItemStack(BookwildItems.RUNESILVER_PICKAXE).isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()), "runesilver should mine obsidian");
        helper.succeed();
    }

    private static List<ItemStack> drops(GameTestHelper helper, Block block, ItemStack tool) {
        return Block.getDrops(block.defaultBlockState(), helper.getLevel(), helper.absolutePos(BlockPos.ZERO), null, null, tool);
    }

    @GameTest
    public void everythingCanBeMade(GameTestHelper helper) {
        for (String name : new String[] {"sword", "spear", "axe", "pickaxe", "shovel", "hoe", "helmet", "chestplate", "leggings", "boots", "block",
            "ingot_from_block", "ingot_from_smelting", "ingot_from_blasting"}) {
            assertRecipe(helper, "runesilver_" + name);
        }
        for (String name : new String[] {"page_glider", "shelf_planks", "shelf_stairs", "shelf_slab", "page_block", "crimson_book", "navy_book", "moss_book",
            "ochre_book", "plum_book", "paper_from_page_block", "paper_from_paper_log", "red_dye_from_wax_bloom", "ink_sac_from_inkcap", "feather_from_quill_reed"}) {
            assertRecipe(helper, name);
        }
        helper.succeed();
    }

    private static void assertRecipe(GameTestHelper helper, String name) {
        helper.assertTrue(helper.getLevel().getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, Spellbeasts.id(name))).isPresent(), "no recipe " + name);
    }

    @GameTest
    public void chestsHoldLoot(GameTestHelper helper) {
        LootParams params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
        for (String name : new String[] {"small", "room", "ink"}) {
            LootTable table = helper.getLevel().getServer().reloadableRegistries()
                .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id("chests/bookwild_" + name)));
            for (int i = 0; i < 20; i++) {
                helper.assertTrue(table.getRandomItems(params, i + 1L).size() >= 2, "an almost empty chest from " + name);
            }
        }
        helper.succeed();
    }

    @GameTest(maxTicks = 60)
    public void inkBlindsSwimmers(GameTestHelper helper) {
        for (int x = 1; x <= 5; x++) {
            for (int z = 1; z <= 5; z++) {
                for (int y = 1; y <= 4; y++) {
                    boolean wall = x == 1 || x == 5 || z == 1 || z == 5 || y == 1;
                    helper.setBlock(x, y, z, wall ? Blocks.STONE : BookwildBlocks.INK);
                }
            }
        }
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.snapTo(helper.absoluteVec(new Vec3(3.5, 2.0, 3.5)));
        helper.runAtTickTime(2, () -> {
            // Nobody ticks a mock player, so the test does.
            for (int i = 0; i < 12; i++) {
                player.tickCount++;
                player.doTick();
            }
            helper.assertTrue(player.isInSwimmableLiquid(), "ink should carry a swimmer");
            helper.assertTrue(player.hasEffect(MobEffects.BLINDNESS), "ink should blind");
            player.connection.disconnect(net.minecraft.network.chat.Component.literal("done"));
            helper.succeed();
        });
    }

    @GameTest
    public void gliderSlowsAFall(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.snapTo(helper.absoluteVec(new Vec3(3.5, 6.0, 3.5)));
        player.setOnGround(false);
        player.setDeltaMovement(0, -1.5, 0);
        player.fallDistance = 20;
        ItemStack glider = new ItemStack(BookwildItems.PAGE_GLIDER);
        for (int i = 0; i < 20; i++) {
            BookwildItems.PAGE_GLIDER.onUseTick(helper.getLevel(), player, glider, 1000 - i);
        }
        Vec3 motion = player.getDeltaMovement();
        helper.assertTrue(motion.y > -0.2, "should sink slowly, not at " + motion.y);
        helper.assertTrue(motion.horizontalDistance() > 0.3, "should move ahead, not at " + motion.horizontalDistance());
        helper.assertTrue(player.fallDistance == 0, "should land unhurt");
        player.connection.disconnect(net.minecraft.network.chat.Component.literal("done"));
        helper.succeed();
    }
}