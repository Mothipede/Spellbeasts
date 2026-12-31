package dev.spellbeasts.test.bookwild;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.binder.Catcher;
import dev.spellbeasts.bookwild.BookBlock;
import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.BookwildItems;
import dev.spellbeasts.bookwild.DoorwayBlock;
import dev.spellbeasts.bookwild.Doorways;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.test.Fixtures;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * The Bookwild's rules: opening a page, blocks, drops, recipes, ink and the glider. What needs the
 * dimension is in {@link BookwildWorldTests}.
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

    /** Whoever arrived by it could be stranded otherwise. */
    @GameTest
    public void permanentPageCantBeDestroyed(GameTestHelper helper) {
        BlockState page = BookwildBlocks.DOORWAY.defaultBlockState().setValue(DoorwayBlock.PERMANENT, true);
        helper.setBlock(GAP, page);
        helper.setBlock(GAP.above(), page.setValue(DoorwayBlock.HALF, DoubleBlockHalf.UPPER));
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(GAP);
        ((BucketItem) Items.WATER_BUCKET).emptyContents(null, level, pos, null);
        ((BucketItem) Items.LAVA_BUCKET).emptyContents(null, level, pos.above(), null);
        level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 2, Level.ExplosionInteraction.TNT);
        helper.assertTrue(page.is(BlockTags.WITHER_IMMUNE) && page.is(BlockTags.DRAGON_IMMUNE), "bosses should not break it");
        helper.assertBlockPresent(BookwildBlocks.DOORWAY, GAP);
        helper.assertBlockPresent(BookwildBlocks.DOORWAY, GAP.above());
        helper.succeed();
    }

    /** Ink boils away where water does. */
    @GameTest
    public void inkBoilsAwayInTheNether(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        BlockPos pos = new BlockPos(500, 50, 500);
        helper.assertTrue(((BucketItem) BookwildItems.INK_BUCKET).emptyContents(null, nether, pos, null), "the bucket should be emptied");
        helper.assertTrue(nether.getFluidState(pos).isEmpty(), "ink in the Nether");
        helper.succeed();
    }

    /** Neither beasts nor Binders go through a page. Anything else does; {@code BookwildWorldTests} tests that. */
    @GameTest(maxTicks = 80)
    public void beastsAndBindersStayOnTheirSide(GameTestHelper helper) {
        frame(helper);
        open(helper);
        BeastEntity beast = Fixtures.beast(helper, EmberwolfModule.TYPE, 3, Vec3.atBottomCenterOf(GAP));
        Catcher catcher = helper.spawn(BinderModule.CATCHER, Vec3.atBottomCenterOf(GAP));
        catcher.setNoAi(true);
        helper.runAfterDelay(40, () -> {
            for (Entity fighter : List.of(beast, catcher)) {
                helper.assertTrue(fighter.isAlive() && fighter.level() == helper.getLevel(), fighter.getType() + " went through the page");
                fighter.discard();
            }
            helper.succeed();
        });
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

    /**
     * The game takes a block for ground only if it is in this tag, whatever its shape. Without it nothing grows on the block, fluids
     * wash through it and nobody can arrive on it. Looks at every block of the mod, because it's so easy to forget.
     */
    @GameTest
    public void solidBlocksCountAsGround(GameTestHelper helper) {
        for (Block block : BuiltInRegistries.BLOCK) {
            BlockState state = block.defaultBlockState();
            if (BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(Spellbeasts.MOD_ID) && state.isCollisionShapeFullBlock(helper.getLevel(), helper.absolutePos(BlockPos.ZERO))) {
                helper.assertTrue(state.is(BlockTags.BLOCKS_MOTION), block + " is missing from the block tag minecraft:blocks_motion_no_leaves");
            }
        }
        helper.succeed();
    }

    @GameTest
    public void blocksDropWhatTheyShould(GameTestHelper helper) {
        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        for (Block block : BuiltInRegistries.BLOCK) {
            String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
            // These drop nothing, or only by chance or with shears.
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(Spellbeasts.MOD_ID)
                || List.of("ink", "doorway", "page_grass", "page_leaves", "crimson_leaves", "golden_leaves", "crimson_grass", "crimson_fern", "tall_golden_grass", "tall_crimson_fern").contains(name) || name.endsWith("_strands") || block.asItem() == Items.AIR) {
                continue;
            }
            List<ItemStack> drops = drops(helper, block, pickaxe);
            Item expected = block == BookwildBlocks.RUNESILVER_ORE ? BookwildItems.RAW_RUNESILVER
                : block == BookwildBlocks.PAPER_TURF || block == BookwildBlocks.CRIMSON_MOSS ? BookwildBlocks.PAPER_SOIL.asItem()
                : block.asItem();
            helper.assertTrue(drops.size() == 1 && drops.getFirst().is(expected), name + " dropped " + drops);
        }
        helper.assertTrue(drops(helper, BookwildBlocks.PAGE_LEAVES, new ItemStack(Items.SHEARS)).getFirst().is(BookwildBlocks.PAGE_LEAVES.asItem()), "shears should take page leaves");
        BlockState ore = BookwildBlocks.RUNESILVER_ORE.defaultBlockState();
        helper.assertTrue(pickaxe.isCorrectToolForDrops(ore), "diamond should mine runesilver");
        helper.assertFalse(new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(ore), "iron should not mine runesilver");
        helper.assertTrue(new ItemStack(BookwildItems.RUNESILVER_PICKAXE).isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()), "runesilver should mine obsidian");
        // Counts and enchantments, because a loot table with a wrong key loads without a word and just drops the wrong thing.
        var enchantments = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        ItemStack fortune = new ItemStack(Items.DIAMOND_PICKAXE);
        fortune.enchant(enchantments.getOrThrow(Enchantments.FORTUNE), 3);
        int raw = 0;
        for (int i = 0; i < 200; i++) {
            raw += drops(helper, BookwildBlocks.RUNESILVER_ORE, fortune).getFirst().getCount();
        }
        helper.assertTrue(raw > 300 && raw < 600, "Fortune III should give about 2.2 raw runesilver, not " + raw / 200.0);
        ItemStack silk = new ItemStack(Items.DIAMOND_PICKAXE);
        silk.enchant(enchantments.getOrThrow(Enchantments.SILK_TOUCH), 1);
        helper.assertTrue(drops(helper, BookwildBlocks.RUNESILVER_ORE, silk).getFirst().is(BookwildBlocks.RUNESILVER_ORE.asItem()), "silk touch should take the ore");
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
        for (String name : new String[] {"page_glider", "shelf_planks", "shelf_stairs", "page_block", "crimson_book", "navy_book", "moss_book",
            "ochre_book", "plum_book", "paper_from_page_block", "paper_from_paper_log", "red_dye_from_wax_bloom", "ink_sac_from_inkcap", "feather_from_quill_reed"}) {
            assertRecipe(helper, name);
        }
        helper.succeed();
    }

    /** Otherwise the recipe book never shows it, and with the game rule limited_crafting nobody could make it at all. */
    @GameTest
    public void everyRecipeUnlocks(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        Set<ResourceKey<Recipe<?>>> unlocked = new HashSet<>();
        server.getAdvancements().getAllAdvancements().forEach(advancement -> unlocked.addAll(advancement.value().rewards().recipes()));
        for (RecipeHolder<?> recipe : server.getRecipeManager().getRecipes()) {
            boolean ours = recipe.id().identifier().getNamespace().equals(Spellbeasts.MOD_ID);
            helper.assertTrue(!ours || unlocked.contains(recipe.id()), "nothing unlocks the recipe " + recipe.id().identifier());
        }
        helper.succeed();
    }

    private static void assertRecipe(GameTestHelper helper, String name) {
        helper.assertTrue(helper.getLevel().getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, Spellbeasts.id(name))).isPresent(), "no recipe " + name);
    }

    @GameTest
    public void chestsHoldLoot(GameTestHelper helper) {
        LootParams params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
        boolean stacked = false;
        for (String name : new String[] {"small", "room", "ink"}) {
            LootTable table = helper.getLevel().getServer().reloadableRegistries()
                .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id("chests/bookwild_" + name)));
            for (int i = 0; i < 20; i++) {
                List<ItemStack> loot = table.getRandomItems(params, i + 1L);
                helper.assertTrue(loot.size() >= 2, "an almost empty chest from " + name);
                stacked |= loot.stream().anyMatch(stack -> stack.is(BookwildItems.RUNESILVER_INGOT) && stack.getCount() > 1);
            }
        }
        helper.assertTrue(stacked, "some chests should hold several ingots");
        helper.succeed();
    }

    @GameTest
    public void runesilverHoldsFiveBeasts(GameTestHelper helper) {
        int found = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            if (BuiltInRegistries.ITEM.getKey(item).getPath().startsWith("runesilver_") && new ItemStack(item).isDamageableItem()) {
                helper.assertValueEqual(BeastItems.capacity(new ItemStack(item)), 5, "beasts in " + item);
                found++;
            }
        }
        helper.assertValueEqual(found, 10, "tools and armour made of runesilver");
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
        ServerPlayer player = Fixtures.player(helper, new Vec3(3.5, 2.0, 3.5));
        helper.runAtTickTime(2, () -> {
            // Without a client nobody ticks a player, so the test does.
            for (int i = 0; i < 12; i++) {
                player.tickCount++;
                player.doTick();
            }
            helper.assertTrue(player.isInSwimmableLiquid(), "ink should carry a swimmer");
            helper.assertTrue(player.hasEffect(MobEffects.BLINDNESS), "ink should blind");
            int lost = player.getMaxAirSupply() - player.getAirSupply();
            helper.assertTrue(lost > 20, "ink should take air fast, but took only " + lost + " in 12 ticks");
            player.setDeltaMovement(1, 0, 0);
            BlockPos feet = player.blockPosition();
            helper.getLevel().getFluidState(feet).entityInside(helper.getLevel(), feet, player, InsideBlockEffectApplier.NOOP);
            helper.assertTrue(player.getDeltaMovement().x < 0.7, "ink should hold a swimmer back");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void plantsHurtWhoTouchesThem(GameTestHelper helper) {
        BlockPos plant = new BlockPos(3, 2, 3), at = helper.absolutePos(plant);
        ServerPlayer player = Fixtures.player(helper, new Vec3(3.5, 2.0, 3.5));
        for (Block block : List.of(BookwildBlocks.EMBER_BLOOM, BookwildBlocks.POISON_CAP)) {
            helper.setBlock(plant.below(), BookwildBlocks.CRIMSON_MOSS);
            helper.setBlock(plant, block);
            helper.getLevel().getBlockState(at).entityInside(helper.getLevel(), at, player, InsideBlockEffectApplier.NOOP, true);
        }
        helper.assertValueEqual(player.getRemainingFireTicks(), 40, "ticks on fire from an ember bloom");
        helper.assertTrue(player.hasEffect(MobEffects.POISON), "a poison cap should poison");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void gliderSlowsAFall(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, new Vec3(3.5, 6.0, 3.5));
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
        Fixtures.leave(player);
        helper.succeed();
    }
}
