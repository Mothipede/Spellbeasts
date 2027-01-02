package dev.spellbeasts.test.bookwild;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.binder.Catcher;
import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.BookwildItems;
import dev.spellbeasts.bookwild.BrambleBlock;
import dev.spellbeasts.bookwild.PoisonCapBlock;
import dev.spellbeasts.bookwild.RattlePodBlock;
import dev.spellbeasts.bookwild.SnowPuffBlock;
import dev.spellbeasts.bookwild.ThornyEndsDecorator;
import dev.spellbeasts.gate.GateModule;
import dev.spellbeasts.test.Fixtures;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecorator;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Bookwild's rules: blocks, drops, recipes, ink and the glider. What needs the
 * dimension is in {@link BookwildWorldTests}.
 */
public class BookwildTests {
    /** Ink boils away where water does. */
    @GameTest
    public void inkBoilsAwayInTheNether(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        BlockPos pos = new BlockPos(500, 50, 500);
        helper.assertTrue(((BucketItem) BookwildItems.INK_BUCKET).emptyContents(null, nether, pos, null), "the bucket should be emptied");
        helper.assertTrue(nether.getFluidState(pos).isEmpty(), "ink in the Nether");
        helper.succeed();
    }

    /** Neither beasts nor Binders go through a portal. Anything else does; {@code GateTests} tests that. */
    @GameTest(maxTicks = 80)
    public void beastsAndBindersStayOnTheirSide(GameTestHelper helper) {
        Fixtures.floor(helper);
        BlockPos middle = new BlockPos(3, 2, 4);
        // Without the ring, so nobody may look at whether it is whole.
        helper.getLevel().setBlock(helper.absolutePos(middle), GateModule.PORTAL.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        BeastEntity beast = Fixtures.beast(helper, EmberwolfModule.TYPE, 3, Vec3.atBottomCenterOf(middle));
        Catcher catcher = helper.spawn(BinderModule.CATCHER, Vec3.atBottomCenterOf(middle));
        catcher.setNoAi(true);
        helper.runAfterDelay(40, () -> {
            helper.assertBlockPresent(GateModule.PORTAL, middle);
            for (Entity fighter : List.of(beast, catcher)) {
                helper.assertTrue(fighter.isAlive() && fighter.level() == helper.getLevel(), fighter.getType() + " went through the portal");
                fighter.discard();
            }
            helper.succeed();
        });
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
        ItemStack pickaxe = new ItemStack(Items.NETHERITE_PICKAXE);
        for (Block block : BuiltInRegistries.BLOCK) {
            String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(Spellbeasts.MOD_ID) || List.of("ink", "doorway").contains(name) || block.asItem() == Items.AIR) {
                continue;
            }
            // Like the game's grass: whole only with shears. Without them they give nothing, or only now and then something.
            if (name.endsWith("_strands") || List.of("bramble", "crimson_fern", "crimson_grass", "crimson_leaves", "crimson_vine", "golden_leaves", "page_grass", "page_leaves", "quill_reed", "tall_crimson_fern", "tall_golden_grass").contains(name)) {
                helper.assertTrue(drops(helper, block, new ItemStack(Items.SHEARS)).stream().anyMatch(stack -> stack.is(block.asItem())), "shears should take " + name);
                helper.assertTrue(name.endsWith("_leaves") || drops(helper, block, pickaxe).stream().noneMatch(stack -> stack.is(block.asItem())), "a pickaxe should not take " + name);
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
        helper.assertTrue(pickaxe.isCorrectToolForDrops(ore), "netherite should mine runesilver");
        helper.assertFalse(new ItemStack(Items.DIAMOND_PICKAXE).isCorrectToolForDrops(ore), "diamond should not mine runesilver");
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
        for (String name : new String[] {"shelf_planks", "shelf_stairs", "white_dye_from_white_lily", "yellow_dye_from_golden_bell",
            "orange_dye_from_ember_bloom", "red_dye_from_wax_bloom", "ink_sac_from_firecap", "feather_from_quill_reed"}) {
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
        LootTable table = helper.getLevel().getServer().reloadableRegistries()
            .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id("chests/bookwild_ink")));
        for (int i = 0; i < 20; i++) {
            List<ItemStack> loot = table.getRandomItems(params, i + 1L);
            helper.assertTrue(loot.size() >= 2, "an almost empty chest");
            stacked |= loot.stream().anyMatch(stack -> stack.is(BookwildItems.RUNESILVER_INGOT) && stack.getCount() > 1);
        }
        helper.assertTrue(stacked, "some chests should hold several ingots");
        helper.succeed();
    }

    @GameTest(maxTicks = 60)
    public void oilHoldsSwimmers(GameTestHelper helper) {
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
            helper.assertTrue(!player.hasEffect(MobEffects.BLINDNESS), "the black fog is enough, and blindness would hide what swims up to you");
            int delay = BookwildBlocks.INK_FLUID.getTickDelay(helper.getLevel());
            helper.assertTrue(delay > 10 && delay < 30, "oil should spread a little faster than lava");
            int lost = player.getMaxAirSupply() - player.getAirSupply();
            helper.assertTrue(lost > 14, "ink should take air fast, but took only " + lost + " in 12 ticks");
            player.setDeltaMovement(1, 0, 0);
            BlockPos feet = player.blockPosition();
            helper.getLevel().getFluidState(feet).entityInside(helper.getLevel(), feet, player, InsideBlockEffectApplier.NOOP);
            helper.assertTrue(player.getDeltaMovement().x < 0.7, "ink should hold a swimmer back");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** The thorns of the thorn trees. */
    @GameTest
    public void bramblesGrowOutOfLogs(GameTestHelper helper) {
        BlockPos log = new BlockPos(3, 3, 3);
        helper.setBlock(log, BookwildBlocks.BLACK_LOG);
        for (Direction side : Direction.values()) {
            BlockState thorns = BookwildBlocks.BRAMBLE.defaultBlockState().setValue(BrambleBlock.FACING, side);
            helper.assertTrue(thorns.canSurvive(helper.getLevel(), helper.absolutePos(log.relative(side))), "should hold on to the log towards " + side);
        }
        helper.setBlock(log.east(), BookwildBlocks.BRAMBLE.defaultBlockState().setValue(BrambleBlock.FACING, Direction.EAST));
        helper.setBlock(log, Blocks.AIR);
        helper.assertBlockPresent(Blocks.AIR, log.east());
        helper.succeed();
    }

    /** With any tool or none, and the thorny one keeps its thorns. */
    @GameTest
    public void logsDropThemselves(GameTestHelper helper) {
        for (Block log : List.of(BookwildBlocks.BLACK_LOG, BookwildBlocks.BLEACHED_LOG, BookwildBlocks.THORNY_BLEACHED_LOG)) {
            List<ItemStack> drops = Block.getDrops(log.defaultBlockState(), helper.getLevel(), helper.absolutePos(BlockPos.ZERO), null, null, ItemStack.EMPTY);
            helper.assertTrue(drops.size() == 1 && drops.getFirst().is(log.asItem()), log + " drops " + drops);
        }
        helper.succeed();
    }

    /** Every cut end of a golden tree that no leaves cover has thorns, and the bark has none. */
    @GameTest
    public void goldenTreesHaveThornsOnTheirCutEnds(GameTestHelper helper) {
        BlockPos log = helper.absolutePos(new BlockPos(3, 4, 3));
        ServerLevel level = helper.getLevel();
        level.setBlockAndUpdate(log, BookwildBlocks.BLEACHED_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        level.setBlockAndUpdate(log.west(), BookwildBlocks.GOLDEN_LEAVES.defaultBlockState());
        level.setBlockAndUpdate(log.above(2), BookwildBlocks.BLEACHED_LOG.defaultBlockState());
        new ThornyEndsDecorator().place(new TreeDecorator.Context(level, level::setBlockAndUpdate, level.getRandom(), Set.of(log, log.above(2)), Set.of(log.west()), Set.of()));
        for (BlockPos end : List.of(log.east(), log.above(), log.above(3))) {
            helper.assertTrue(level.getBlockState(end).is(BookwildBlocks.BRAMBLE) && level.getBlockState(end).getValue(BrambleBlock.ON_WOOD), "no thorns at " + end.subtract(log));
        }
        for (BlockPos other : List.of(log.north(), log.south(), log.below(), log.above(2).east())) {
            helper.assertTrue(level.isEmptyBlock(other), "something on the bark at " + other.subtract(log));
        }
        helper.assertTrue(level.getBlockState(log.west()).is(BookwildBlocks.GOLDEN_LEAVES), "the leaves are gone");
        helper.succeed();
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
        player.removeAllEffects();
        player.clearFire();
        helper.setBlock(plant, BookwildBlocks.FIRECAP);
        helper.getLevel().getBlockState(at).entityInside(helper.getLevel(), at, player, InsideBlockEffectApplier.NOOP, true);
        helper.assertValueEqual(player.getRemainingFireTicks(), 40, "ticks on fire from a firecap");
        helper.assertTrue(!player.hasEffect(MobEffects.POISON), "a firecap should not poison");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void snowPuffBurstsInYourFace(GameTestHelper helper) {
        BlockPos plant = new BlockPos(3, 2, 3), at = helper.absolutePos(plant);
        helper.setBlock(plant.below(), Blocks.SNOW_BLOCK);
        helper.setBlock(plant, BookwildBlocks.SNOW_PUFF);
        ServerPlayer player = Fixtures.player(helper, new Vec3(3.5, 2.0, 3.5));
        helper.getBlockState(plant).entityInside(helper.getLevel(), at, player, InsideBlockEffectApplier.NOOP, true);
        helper.assertTrue(helper.getBlockState(plant).getValue(SnowPuffBlock.BURST) && SnowPuffBlock.dustLeft(player) == 50, "should burst and blind");
        helper.assertTrue(Block.getDrops(helper.getBlockState(plant), helper.getLevel(), at, null, null, ItemStack.EMPTY).isEmpty(), "an empty one drops nothing");
        ServerPlayer next = Fixtures.player(helper, new Vec3(3.5, 2.0, 3.5));
        helper.getBlockState(plant).entityInside(helper.getLevel(), at, next, InsideBlockEffectApplier.NOOP, true);
        helper.assertTrue(SnowPuffBlock.dustLeft(next) == 0, "an empty one has no dust");
        Fixtures.leave(next);
        for (int i = 0; i < 100 && helper.getBlockState(plant).getValue(SnowPuffBlock.BURST); i++) {
            helper.getBlockState(plant).randomTick(helper.getLevel(), at, helper.getLevel().getRandom());
        }
        helper.assertTrue(!helper.getBlockState(plant).getValue(SnowPuffBlock.BURST), "should grow back");
        helper.assertTrue(Block.getDrops(helper.getBlockState(plant), helper.getLevel(), at, null, null, ItemStack.EMPTY).size() == 1, "a full one drops itself");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Beasts that stand far off and haven't noticed anybody come, but not for somebody who sneaks. */
    @GameTest(maxTicks = 60)
    public void rattlePodGivesYouAway(GameTestHelper helper) {
        BlockPos plant = new BlockPos(3, 2, 3), at = helper.absolutePos(plant);
        helper.setBlock(plant.below(), BookwildBlocks.PAPER_TURF);
        helper.setBlock(plant, BookwildBlocks.RATTLE_POD);
        ServerPlayer player = Fixtures.player(helper, new Vec3(3.5, 2.0, 3.5));
        BeastEntity beast = Fixtures.beast(helper, EmberwolfModule.TYPE, 1, new Vec3(6.5, 2.0, 6.5));
        beast.setNoAi(true);
        player.setKnownMovement(new Vec3(0.1, 0, 0));
        player.setShiftKeyDown(true);
        helper.getBlockState(plant).entityInside(helper.getLevel(), at, player, InsideBlockEffectApplier.NOOP, true);
        helper.assertTrue(beast.getTarget() == null && !helper.getBlockState(plant).getValue(RattlePodBlock.SHAKING), "nobody should hear who sneaks");
        player.setShiftKeyDown(false);
        helper.getBlockState(plant).entityInside(helper.getLevel(), at, player, InsideBlockEffectApplier.NOOP, true);
        helper.assertTrue(beast.getTarget() == player && helper.getBlockState(plant).getValue(RattlePodBlock.SHAKING), "the beast should come");
        beast.discard();
        Fixtures.leave(player);
        helper.runAfterDelay(35, () -> {
            helper.assertTrue(!helper.getBlockState(plant).getValue(RattlePodBlock.SHAKING), "should be still again");
            helper.succeed();
        });
    }

    /** One, two or three of them, whatever the player does, but never more than one to take along. */
    @GameTest
    public void poisonCapsStandLikeCandles(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, new Vec3(0.5, 2.0, 0.5));
        ItemStack caps = new ItemStack(BookwildBlocks.POISON_CAP, 64);
        player.setItemInHand(InteractionHand.MAIN_HAND, caps);
        Set<Integer> seen = new HashSet<>();
        for (int i = 0; i < 25; i++) {
            BlockPos ground = helper.absolutePos(new BlockPos(1 + i % 5, 1, 1 + i / 5));
            helper.getLevel().setBlockAndUpdate(ground, BookwildBlocks.CRIMSON_MOSS.defaultBlockState());
            caps.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(ground).add(0, 0.5, 0), Direction.UP, ground, false)));
            BlockState placed = helper.getLevel().getBlockState(ground.above());
            helper.assertTrue(placed.is(BookwildBlocks.POISON_CAP), "nothing placed on " + ground);
            seen.add(placed.getValue(PoisonCapBlock.MUSHROOMS));
            List<ItemStack> drops = Block.getDrops(placed, helper.getLevel(), ground.above(), null, null, ItemStack.EMPTY);
            helper.assertTrue(drops.size() == 1 && drops.getFirst().getCount() == 1, "drops " + drops);
        }
        helper.assertTrue(seen.equals(Set.of(1, 2, 3)), "only saw " + seen);
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Standing in a White Ice Bloom is like standing in powder snow: first you shiver, then it hurts until you die. */
    @GameTest
    public void iceBloomFreezes(GameTestHelper helper) {
        BlockPos plant = new BlockPos(3, 2, 3);
        helper.setBlock(plant.below(), Blocks.SNOW_BLOCK);
        helper.setBlock(plant, BookwildBlocks.WHITE_LILY);
        helper.assertTrue(BookwildBlocks.WHITE_LILY.defaultBlockState().canSurvive(helper.getLevel(), helper.absolutePos(plant)), "it should grow on snow");
        ServerPlayer player = Fixtures.player(helper, new Vec3(3.5, 2.0, 3.5));
        Fixtures.tick(player, 100);
        helper.assertTrue(player.getTicksFrozen() > 50 && player.getLastDamageSource() == null, "it should only shiver at first, frozen for " + player.getTicksFrozen() + " ticks");
        // The game itself counts a player's ticks, and frost hurts at every fortieth.
        player.tickCount = 40;
        Fixtures.tick(player, 120);
        helper.assertTrue(player.isFullyFrozen() && player.getLastDamageSource() != null && player.getLastDamageSource().is(DamageTypes.FREEZE), "it should hurt by now, frozen for " + player.getTicksFrozen() + " ticks");
        Fixtures.leave(player);
        helper.succeed();
    }
}
