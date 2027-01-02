package dev.spellbeasts.test.bookwild;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.WoodSet;
import dev.spellbeasts.test.Fixtures;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeafLitterBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Duskwood, Whitewood and Bleached wood, which should do all that the game's own woods do. */
public class WoodTests {
    private static Item item(String name) {
        return BuiltInRegistries.ITEM.getOptional(Spellbeasts.id(name)).orElseThrow(() -> new AssertionError("no item " + name));
    }

    /** What a crafting table makes of this. Letters are items, a point is an empty slot. */
    private static ItemStack craft(GameTestHelper helper, int width, List<Item> items) {
        CraftingInput input = CraftingInput.of(width, items.size() / width, items.stream().map(item -> item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item)).toList());
        return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    private static void makes(GameTestHelper helper, int width, List<Item> items, Item result, int count) {
        ItemStack made = craft(helper, width, items);
        helper.assertTrue(made.is(result) && made.getCount() == count, items + " should make " + count + " " + result + ", not " + made);
    }

    @GameTest
    public void everythingIsMadeFromItsOwnWood(GameTestHelper helper) {
        for (WoodSet wood : WoodSet.ALL) {
            Item planks = wood.planks.asItem(), log = wood.log.asItem(), stick = Items.STICK, none = Items.AIR;
            for (Block block : List.of(wood.log, wood.wood, wood.strippedLog, wood.strippedWood)) {
                makes(helper, 1, List.of(block.asItem()), planks, 4);
            }
            makes(helper, 2, Collections.nCopies(4, log), wood.wood.asItem(), 3);
            makes(helper, 2, Collections.nCopies(4, wood.strippedLog.asItem()), wood.strippedWood.asItem(), 3);
            makes(helper, 3, List.of(planks, planks, planks), item(wood.name + "_slab"), 6);
            makes(helper, 3, List.of(planks, stick, planks, planks, stick, planks), item(wood.name + "_fence"), 3);
            makes(helper, 3, List.of(stick, planks, stick, stick, planks, stick), item(wood.name + "_fence_gate"), 1);
            makes(helper, 2, Collections.nCopies(6, planks), wood.door.asItem(), 3);
            makes(helper, 3, Collections.nCopies(6, planks), wood.trapdoor.asItem(), 2);
            makes(helper, 2, List.of(planks, planks), item(wood.name + "_pressure_plate"), 1);
            makes(helper, 1, List.of(planks), item(wood.name + "_button"), 1);
            makes(helper, 3, List.of(planks, planks, planks, planks, planks, planks, none, stick, none), wood.sign.asItem(), 3);
            makes(helper, 3, List.of(planks, none, planks, planks, planks, planks), item(wood.name + "_boat"), 1);
            makes(helper, 2, List.of(item(wood.name + "_boat"), Items.CHEST), item(wood.name + "_chest_boat"), 1);
        }
        makes(helper, 1, List.of(BookwildBlocks.THORNY_BLEACHED_LOG.asItem()), WoodSet.BLEACHED.planks.asItem(), 4);
        helper.succeed();
    }

    /** What the game calls a thing of oak, and what it is called here. */
    private static Item ours(WoodSet wood, String kind) {
        return switch (kind) {
            case "planks" -> wood.planks.asItem();
            case "log" -> wood.log.asItem();
            case "stairs" -> wood == WoodSet.DUSKWOOD ? BookwildBlocks.SHELF_STAIRS.asItem() : item(wood.name + "_stairs");
            default -> item(kind.startsWith("stripped_") ? "stripped_" + wood.name + kind.substring("stripped".length()) : wood.name + "_" + kind);
        };
    }

    private static Item vanilla(String name) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.withDefaultNamespace(name)).orElseThrow(() -> new AssertionError("no item " + name));
    }

    private static Item vanilla(String wood, String kind) {
        return vanilla(kind.startsWith("stripped_") ? "stripped_" + wood + kind.substring("stripped".length()) : wood + "_" + kind);
    }

    /** Chests, barrels, tools, beds, smokers, charcoal and so on: whatever takes any of the game's own woods takes ours. The recipe book shows the same list. */
    @GameTest
    public void recipesForAnyWoodTakeOurs(GameTestHelper helper) {
        Set<String> checked = new TreeSet<>();
        for (RecipeHolder<?> recipe : helper.getLevel().getServer().getRecipeManager().getRecipes()) {
            for (Ingredient part : recipe.value().placementInfo().ingredients()) {
                for (String kind : List.of("planks", "log", "wood", "stripped_log", "stripped_wood", "stairs", "slab", "fence", "fence_gate", "door", "trapdoor", "button",
                    "pressure_plate", "sign", "hanging_sign", "shelf", "boat", "chest_boat")) {
                    if (!part.test(new ItemStack(vanilla("oak", kind))) || !part.test(new ItemStack(vanilla("pale_oak", kind)))) {
                        continue;
                    }
                    checked.add(recipe.id().identifier().getPath());
                    for (WoodSet wood : WoodSet.ALL) {
                        helper.assertTrue(part.test(new ItemStack(ours(wood, kind))), recipe.id().identifier() + " doesn't take the " + kind + " of " + wood.name);
                    }
                }
            }
        }
        helper.assertTrue(checked.containsAll(List.of("chest", "barrel", "crafting_table", "stick", "bookshelf", "wooden_pickaxe", "shield", "smoker", "charcoal")), "only looked at " + checked);
        for (WoodSet wood : WoodSet.ALL) {
            for (String kind : List.of("planks", "log", "stairs", "slab", "fence", "door", "button", "sign", "boat")) {
                helper.assertTrue(new ItemStack(ours(wood, kind)).has(DataComponents.COOKING_FUEL), kind + " of " + wood.name + " should burn in a furnace");
            }
        }
        helper.succeed();
    }

    /** The rock of the Rune Wilds does what cobblestone does. */
    @GameTest
    public void furnacesAndToolsAreMadeOfWildRock(GameTestHelper helper) {
        Item rock = BookwildBlocks.PRESSED_PAPER.asItem(), stick = Items.STICK, none = Items.AIR;
        makes(helper, 3, List.of(rock, rock, rock, rock, none, rock, rock, rock, rock), Items.FURNACE, 1);
        makes(helper, 3, List.of(rock, rock, rock, none, stick, none, none, stick, none), Items.STONE_PICKAXE, 1);
        helper.succeed();
    }

    /** Every shape of every stone, in the crafting table and in the stonecutter. */
    @GameTest
    public void stoneIsCraftedAndCut(GameTestHelper helper) {
        for (String stone : List.of("wild_rock", "black_brick", "smooth_black_stone", "pale_stone", "pale_stone_brick", "smooth_pale_stone")) {
            boolean isBrick = stone.endsWith("brick");
            Item block = item(stone.equals("wild_rock") ? "pressed_paper" : isBrick ? stone + "s" : stone), none = Items.AIR;
            makes(helper, 3, List.of(block, none, none, block, block, none, block, block, block), item(stone + "_stairs"), 4);
            makes(helper, 3, List.of(block, block, block), item(stone + "_slab"), 6);
            makes(helper, 3, Collections.nCopies(6, block), item(stone + "_wall"), 6);
            cuts(helper, block, item(stone + "_stairs"), 1);
            cuts(helper, block, item(stone + "_slab"), 2);
            cuts(helper, block, item(stone + "_wall"), 1);
            if (!isBrick) {
                makes(helper, 1, List.of(block), item(stone + "_button"), 1);
                makes(helper, 2, List.of(block, block), item(stone + "_pressure_plate"), 1);
                cuts(helper, block, item(stone + "_button"), 1);
                cuts(helper, block, item(stone + "_pressure_plate"), 1);
            }
        }
        helper.succeed();
    }

    private static void cuts(GameTestHelper helper, Item block, Item result, int count) {
        SingleRecipeInput input = new SingleRecipeInput(new ItemStack(block));
        boolean found = helper.getLevel().getServer().getRecipeManager().getRecipes().stream().anyMatch(recipe -> recipe.value() instanceof StonecutterRecipe cut
            && cut.matches(input, helper.getLevel()) && cut.assemble(input).is(result) && cut.assemble(input).getCount() == count);
        helper.assertTrue(found, "the stonecutter should make " + count + " " + result + " out of " + block);
    }

    private static ItemStack peel(GameTestHelper helper, ServerPlayer player, BlockPos at) {
        BlockPos pos = helper.absolutePos(at);
        ItemStack axe = Fixtures.hold(player, Items.IRON_AXE);
        player.gameMode.useItemOn(player, helper.getLevel(), axe, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        return axe;
    }

    /** An axe peels logs and bark, and keeps the way they lie. */
    @GameTest
    public void axesPeelTheLogs(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1.5, 2, 3.5));
        for (WoodSet wood : WoodSet.ALL) {
            for (Block[] both : new Block[][] {{wood.log, wood.strippedLog}, {wood.wood, wood.strippedWood}}) {
                helper.setBlock(pos, both[0].defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
                ItemStack axe = peel(helper, player, pos);
                BlockState now = helper.getBlockState(pos);
                helper.assertTrue(now.is(both[1]) && now.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.X, both[0] + " became " + now);
                helper.assertTrue(axe.getDamageValue() == 1, "the axe should wear");
            }
        }
        helper.setBlock(pos, BookwildBlocks.THORNY_BLEACHED_LOG);
        peel(helper, player, pos);
        helper.assertBlockPresent(WoodSet.BLEACHED.strippedLog, pos);
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Signs and shelves keep something, so the game has to know that they may. */
    @GameTest
    public void signsAndShelvesCanHoldSomething(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        for (WoodSet wood : WoodSet.ALL) {
            for (Block block : List.of(wood.sign, wood.wallSign, wood.hangingSign, wood.wallHangingSign, wood.shelf)) {
                helper.setBlock(pos, Blocks.AIR);
                helper.getLevel().setBlock(helper.absolutePos(pos), block.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(pos)) != null, block + " holds nothing");
            }
            helper.assertTrue(wood.door.defaultBlockState().is(BlockTags.WOODEN_DOORS) && wood.planks.defaultBlockState().is(BlockTags.PLANKS)
                && wood.log.defaultBlockState().is(BlockTags.LOGS), wood.name + " is missing from a tag");
            helper.assertTrue(new ItemStack(wood.planks).has(DataComponents.COOKING_FUEL), wood.name + " should burn");
        }
        helper.succeed();
    }

    /** As with the game's own, what lies there in a pile is what you get. */
    @GameTest
    public void leafLitterDropsEveryPiece(GameTestHelper helper) {
        for (Block litter : List.of(BookwildBlocks.CRIMSON_LITTER, BookwildBlocks.WHITE_LITTER, BookwildBlocks.GOLDEN_LITTER)) {
            for (int pieces = 1; pieces <= 4; pieces++) {
                List<ItemStack> drops = Block.getDrops(litter.defaultBlockState().setValue(((LeafLitterBlock) litter).getSegmentAmountProperty(), pieces), helper.getLevel(),
                    helper.absolutePos(BlockPos.ZERO), null, null, ItemStack.EMPTY);
                helper.assertTrue(drops.size() == 1 && drops.getFirst().is(litter.asItem()) && drops.getFirst().getCount() == pieces, pieces + " of " + litter + " dropped " + drops);
            }
        }
        helper.succeed();
    }

    /** A tree grown by a player gets its thorns like a wild one, and a log that somebody places gets none. */
    @GameTest
    public void goldenSaplingsGrowThorns(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // High enough to have the sky to itself.
        BlockPos foot = helper.absolutePos(new BlockPos(3, 60, 3));
        BlockPos around = new BlockPos(8, 14, 8);
        Iterable<BlockPos> room = List.copyOf(BlockPos.betweenClosedStream(foot.offset(-8, -1, -8), foot.offset(around)).map(BlockPos::immutable).toList());
        level.setBlockAndUpdate(foot.below(), Blocks.GRASS_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(foot, BookwildBlocks.GOLDEN_SAPLING.defaultBlockState());
        for (int i = 0; i < 20 && level.getBlockState(foot).is(BookwildBlocks.GOLDEN_SAPLING); i++) {
            ((SaplingBlock) BookwildBlocks.GOLDEN_SAPLING).advanceTree(level, foot, level.getBlockState(foot), level.getRandom());
        }
        // The lowest end stands on the ground. Straight trees have all others under leaves, so the rule is checked and not a number of thorns.
        List<BlockPos> bare = new ArrayList<>();
        for (BlockPos pos : room) {
            BlockState state = level.getBlockState(pos);
            if (state.is(BlockTags.LOGS)) {
                for (Direction.AxisDirection way : Direction.AxisDirection.values()) {
                    BlockPos end = pos.relative(Direction.fromAxisAndDirection(state.getValue(RotatedPillarBlock.AXIS), way));
                    if (level.isEmptyBlock(end)) {
                        bare.add(end.subtract(foot));
                    }
                }
            }
        }
        boolean grew = level.getBlockState(foot).is(BlockTags.LOGS);
        room.forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
        helper.assertTrue(grew, "the sapling should have grown");
        helper.assertTrue(bare.isEmpty(), "cut ends without thorns at " + bare);

        BlockPos placed = new BlockPos(3, 3, 3);
        helper.setBlock(placed, BookwildBlocks.BLEACHED_LOG);
        helper.assertBlockPresent(Blocks.AIR, placed.above());
        helper.succeed();
    }
}
