package dev.spellbeasts.test;

import dev.spellbeasts.item.BeastItems;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** Heating items and cooling them down. */
public final class HeatTests {
    /** In front of the feet of a player who looks down at it. */
    private static final BlockPos SOURCE = new BlockPos(4, 2, 6);

    @GameTest
    public void hotBlocksHeat(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        for (Block source : new Block[]{Blocks.CAMPFIRE, Blocks.SOUL_CAMPFIRE, Blocks.FIRE, Blocks.LAVA, Blocks.LAVA_CAULDRON}) {
            helper.setBlock(SOURCE, source);
            helper.assertTrue(BeastItems.isHot(useOnSource(helper, player, true), helper.getLevel()), source + " should heat");
        }
        helper.setBlock(SOURCE, Blocks.CAMPFIRE);
        helper.assertFalse(BeastItems.isHot(useOnSource(helper, player, false), helper.getLevel()), "Only while sneaking");
        helper.setBlock(SOURCE, Blocks.STONE);
        helper.assertFalse(BeastItems.isHot(useOnSource(helper, player, true), helper.getLevel()), "Stone isn't hot");
        helper.setBlock(SOURCE, Blocks.AIR);
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Uses a new sword on the block, as a click by the player does, and returns the sword. */
    private static ItemStack useOnSource(GameTestHelper helper, ServerPlayer player, boolean sneaking) {
        ItemStack sword = Fixtures.hold(player, Items.IRON_SWORD);
        player.setShiftKeyDown(sneaking);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atBottomCenterOf(helper.absolutePos(SOURCE)).add(0, 0.15, 0));
        UseItemCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND);
        return sword;
    }

    @GameTest(maxTicks = 60)
    public void waterCoolsEverythingCarried(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = ExtendedFixtures.hold(player, Items.IRON_SWORD, true);
        ItemStack axe = new ItemStack(Items.IRON_AXE);
        BeastItems.heat(axe, helper.getLevel());
        player.getInventory().setItem(20, axe);
        helper.runAfterDelay(21, () -> {
            helper.assertTrue(BeastItems.isHot(player.getMainHandItem(), helper.getLevel()), "It should stay hot when dry");
            helper.setBlock(Fixtures.middleBlock(), Blocks.WATER);
        });
        // Players in tests have no client that makes them tick, so tell this one that it is wet now.
        helper.runAfterDelay(24, player::doTick);
        helper.runAfterDelay(50, () -> {
            helper.assertFalse(BeastItems.isHot(sword, helper.getLevel()), "The sword should be cold");
            helper.assertFalse(BeastItems.isHot(axe, helper.getLevel()), "The axe in the bag should be cold");
            helper.setBlock(Fixtures.middleBlock(), Blocks.AIR);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void hotHitSetsAlight(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, Fixtures.middleBlock());
        Fixtures.hold(player, Items.IRON_SWORD);
        golem.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
        helper.assertFalse(golem.isOnFire(), "A cold sword must not burn");
        // A second one, because the first can't be hurt again so soon.
        LivingEntity other = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, Fixtures.middleBlock().east(2));
        ExtendedFixtures.hold(player, Items.IRON_SWORD, true);
        other.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
        helper.assertTrue(other.isOnFire(), "A hot sword should burn");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void rainTakesSomeHeat(GameTestHelper helper) {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        BeastItems.heat(sword, helper.getLevel(), 1000);
        helper.assertFalse(BeastItems.coolBy(sword, helper.getLevel(), 600), "Not cold yet");
        helper.assertValueEqual(BeastItems.heatLeft(sword, helper.getLevel()), 400L, "ticks left");
        helper.assertTrue(BeastItems.coolBy(sword, helper.getLevel(), 600), "Cold now");
        helper.assertFalse(BeastItems.isHot(sword, helper.getLevel()), "Cold now");
        helper.succeed();
    }
}
