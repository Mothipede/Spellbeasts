package dev.spellbeasts.beast.quarrymole;

import dev.spellbeasts.power.PowerEvents;
import dev.spellbeasts.test.ExtendedFixtures;
import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.Vec3;

/** What the Quarrymole does in each family of items, at level III. */
public final class QuarrymolePowerTests {
    private static final BlockPos ROOT = new BlockPos(5, 1, 5);
    /** The trunk of the test tree, taller than the 12 logs of level III can fell. */
    private static final int TRUNK = 15;

    @GameTest(maxTicks = 40)
    public void axeStrikesAndDigsFaster(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.IRON_AXE);
        ServerPlayer plain = Fixtures.player(helper, Fixtures.MIDDLE);
        plain.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        ServerPlayer other = Fixtures.player(helper, Fixtures.MIDDLE);
        other.setItemInHand(InteractionHand.OFF_HAND, ExtendedFixtures.with(Items.IRON_AXE, QuarrymoleModule.TYPE, 3));
        helper.runAfterDelay(15, () -> {
            double ratio = player.getAttributeValue(Attributes.ATTACK_SPEED) / plain.getAttributeValue(Attributes.ATTACK_SPEED);
            helper.assertTrue(Math.abs(ratio - 1.1) < 0.001, "Attack speed should be 10 % higher, but it is " + ratio);
            helper.assertValueEqual(player.getAttributeValue(Attributes.MINING_EFFICIENCY), 12.0, "mining efficiency");
            helper.assertValueEqual(other.getAttributeValue(Attributes.MINING_EFFICIENCY), 0.0, "mining efficiency from the other hand");
            Fixtures.leave(player);
            Fixtures.leave(plain);
            Fixtures.leave(other);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void arrowHoldsOnceInFiveSeconds(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.BOW);
        LivingEntity first = helper.spawnWithNoFreeWill(EntityTypes.HUSK, Fixtures.middleBlock());
        LivingEntity second = helper.spawnWithNoFreeWill(EntityTypes.HUSK, Fixtures.middleBlock().east());
        shoot(helper, player, first);
        shoot(helper, player, second);
        helper.assertValueEqual(first.getEffect(MobEffects.SLOWNESS).getDuration(), 18, "ticks it is held");
        helper.assertFalse(second.hasEffect(MobEffects.SLOWNESS), "The power needs 5 seconds");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void wildBeastsCanNotBeHeld(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.BOW);
        LivingEntity mole = Fixtures.beast(helper, QuarrymoleModule.TYPE, 3, Fixtures.MIDDLE);
        shoot(helper, player, mole);
        helper.assertFalse(mole.hasEffect(MobEffects.SLOWNESS), "A wild beast was held");
        helper.assertTrue(mole.getHealth() < mole.getMaxHealth(), "The arrow still hurts");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void shieldHoldsTheAttacker(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.SHIELD);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, Fixtures.middleBlock());
        PowerEvents.onGuard(player, player.getMainHandItem(), husk);
        helper.assertTrue(husk.hasEffect(MobEffects.SLOWNESS), "The husk should be held");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 40)
    public void axeFellsTwelveLogs(GameTestHelper helper) {
        fell(helper, false, false, TRUNK - 13);
    }

    @GameTest(maxTicks = 40)
    public void placedLeavesProtectALogHouse(GameTestHelper helper) {
        fell(helper, true, false, TRUNK - 1);
    }

    @GameTest(maxTicks = 40)
    public void sneakingFellsNothing(GameTestHelper helper) {
        fell(helper, false, true, TRUNK - 1);
    }

    @GameTest(maxTicks = 40)
    public void logsBelowTheCutStay(GameTestHelper helper) {
        ServerPlayer player = holding(helper, Items.DIAMOND_AXE);
        for (int y = 1; y <= 6; y++) {
            helper.setBlock(ROOT.atY(y), Blocks.OAK_LOG);
        }
        helper.setBlock(ROOT.atY(7), Blocks.OAK_LEAVES);
        player.gameMode.destroyBlock(helper.absolutePos(ROOT.atY(3)));
        helper.runAfterDelay(20, () -> {
            for (int y = 1; y <= 6; y++) {
                helper.assertBlockPresent(y < 3 ? Blocks.OAK_LOG : Blocks.AIR, ROOT.atY(y));
            }
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Cuts the lowest log of a tree and counts what is left. The trunk is folded, because the test is only 8 blocks high. */
    private static void fell(GameTestHelper helper, boolean placedLeaves, boolean sneak, int left) {
        ServerPlayer player = holding(helper, Items.DIAMOND_AXE);
        player.setShiftKeyDown(sneak);
        for (int i = 0; i < TRUNK; i++) {
            helper.setBlock(log(i), Blocks.OAK_LOG);
        }
        helper.setBlock(log(TRUNK - 1).east(), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, placedLeaves));
        player.gameMode.destroyBlock(helper.absolutePos(ROOT));
        helper.assertValueEqual(countLogs(helper) >= TRUNK - 5, true, "at most 4 more in the first tick");
        helper.runAfterDelay(20, () -> {
            helper.assertValueEqual(countLogs(helper), left, "logs left");
            helper.assertValueEqual(player.getMainHandItem().getDamageValue(), TRUNK - left, "durability used");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Up for 7 logs, two to the side, and down again. */
    private static BlockPos log(int i) {
        return i < 7 ? ROOT.above(i) : i == 7 ? ROOT.offset(-1, 6, 0) : ROOT.offset(-2, 14 - i, 0);
    }

    /** Logs of the test tree that still stand. */
    private static int countLogs(GameTestHelper helper) {
        int logs = 0;
        for (int i = 0; i < TRUNK; i++) {
            logs += helper.getBlockState(log(i)).is(Blocks.OAK_LOG) ? 1 : 0;
        }
        return logs;
    }

    @GameTest(maxTicks = 240)
    public void seesInTheDarkAfterSixSeconds(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 7, 7)) {
            helper.setBlock(pos, Blocks.STONE);
        }
        helper.setBlock(2, 2, 2, Blocks.AIR);
        helper.setBlock(2, 3, 2, Blocks.AIR);
        ServerPlayer player = Fixtures.player(helper, new Vec3(2.5, 2, 2.5));
        player.setItemSlot(EquipmentSlot.HEAD, ExtendedFixtures.with(Items.IRON_HELMET, QuarrymoleModule.TYPE, 3));
        helper.runAfterDelay(100, () -> helper.assertFalse(player.hasEffect(MobEffects.NIGHT_VISION), "Too soon"));
        helper.runAfterDelay(150, () -> {
            helper.assertTrue(player.hasEffect(MobEffects.NIGHT_VISION), "It should see by now");
            Vec3 outside = helper.absoluteVec(new Vec3(4, 8, 4));
            player.snapTo(outside.x, outside.y, outside.z);
        });
        helper.runAfterDelay(175, () -> {
            helper.assertFalse(player.hasEffect(MobEffects.NIGHT_VISION), "Under the open sky it ends at once");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Loads a real crossbow. A plain one takes 25 ticks, and one with Quick Charge III 10. */
    @GameTest
    public void aCrossbowLoadsFaster(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holding(helper, Items.CROSSBOW);
        player.getInventory().add(new ItemStack(Items.ARROW));
        ItemStack crossbow = player.getMainHandItem();
        crossbow.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        Fixtures.tick(player, 16);
        helper.assertFalse(CrossbowItem.isCharged(crossbow), "Not after 16 ticks");
        Fixtures.tick(player, 5);
        helper.assertTrue(CrossbowItem.isCharged(crossbow), "24 % less than 25 ticks are 19");
        crossbow.enchant(player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.QUICK_CHARGE), 3);
        helper.assertValueEqual(CrossbowItem.getChargeDuration(crossbow, player), 7, "ticks together with Quick Charge III");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** A player with this item in the main hand, with a level III mole in it. */
    private static ServerPlayer holding(GameTestHelper helper, Item item) {
        ServerPlayer player = Fixtures.player(helper, new Vec3(1.5, 2, 1.5));
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(item, QuarrymoleModule.TYPE, 3));
        return player;
    }

    /** Hits the target with an arrow from the player's bow. */
    private static void shoot(GameTestHelper helper, ServerPlayer player, LivingEntity target) {
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), player.getMainHandItem());
        target.hurtServer(helper.getLevel(), helper.getLevel().damageSources().arrow(arrow, player), 3);
    }
}
