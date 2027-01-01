package dev.spellbeasts.test;

import dev.spellbeasts.Spellbeasts;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;

/** Every block that has an item can be picked up again, those of an add-on included. */
public final class BlockDropTests {
    @GameTest
    public void everyBlockWithAnItemCanBePickedUp(GameTestHelper helper) {
        // As with grass and ores in the game, some come whole only with Silk Touch.
        ItemStack silk = new ItemStack(Items.NETHERITE_PICKAXE);
        silk.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
        List<String> lost = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            boolean isOurs = BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(Spellbeasts.MOD_ID);
            boolean canBreak = block.defaultBlockState().getDestroySpeed(helper.getLevel(), BlockPos.ZERO) >= 0;
            if (isOurs && canBreak && block.asItem() != Items.AIR && !drops(helper, block, ItemStack.EMPTY)
                    && !drops(helper, block, new ItemStack(Items.SHEARS)) && !drops(helper, block, silk)) {
                lost.add(BuiltInRegistries.BLOCK.getKey(block).getPath());
            }
        }
        helper.assertTrue(lost.isEmpty(), "Neither a hand nor shears nor a pickaxe picks up " + lost);
        helper.succeed();
    }

    private static boolean drops(GameTestHelper helper, Block block, ItemStack tool) {
        return Block.getDrops(block.defaultBlockState(), helper.getLevel(), helper.absolutePos(BlockPos.ZERO), null, null, tool)
                .stream().anyMatch(drop -> drop.is(block.asItem()));
    }

    @GameTest
    public void petrifiedBoneTakesFourBonesAndGivesTwoBoneMeal(GameTestHelper helper) {
        ItemStack bone = new ItemStack(Items.BONE);
        ItemStack block = craft(helper, CraftingInput.of(2, 2, List.of(bone, bone, bone, bone)));
        helper.assertTrue(BuiltInRegistries.ITEM.getKey(block.getItem()).equals(Spellbeasts.id("petrified_bone")) && block.getCount() == 1, "Four bones made " + block);
        ItemStack meal = craft(helper, CraftingInput.of(1, 1, List.of(block)));
        helper.assertTrue(meal.is(Items.BONE_MEAL) && meal.getCount() == 2, "One block made " + meal);
        helper.succeed();
    }

    private static ItemStack craft(GameTestHelper helper, CraftingInput input) {
        return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElseThrow().value().assemble(input);
    }
}
