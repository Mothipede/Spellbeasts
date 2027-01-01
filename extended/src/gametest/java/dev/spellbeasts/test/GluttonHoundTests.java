package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.gluttonhound.GluttonHound;
import dev.spellbeasts.beast.gluttonhound.GluttonHoundModule;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Arena.CENTRE;

/** The Glutton Hound's fight and power, as {@code docs/FIGHTS.md} and {@code docs/POWERS.md} describe them. */
public final class GluttonHoundTests {
    private static final Attack GULP = Arena.attack(GluttonHoundModule.TYPE, "gulp");
    private static final Attack BELLY_FLOP = Arena.attack(GluttonHoundModule.TYPE, "belly_flop");
    private static final Attack INHALE = Arena.attack(GluttonHoundModule.TYPE, "inhale");
    private static final Attack WHIRL = Arena.attack(GluttonHoundModule.TYPE, "whirl");
    private static final Attack EAT = Arena.attack(GluttonHoundModule.TYPE, "eat");

    // The fight

    /** Bites after the wind-up, takes one piece of the first food, gives back the bowl, and leaves what it must not touch. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void gulpEatsOneFoodFromTheHotbar(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        putPrecious(player);
        player.getInventory().setItem(5, new ItemStack(Items.MUSHROOM_STEW));
        player.getInventory().setItem(6, new ItemStack(Items.BREAD, 10));
        player.getInventory().setItem(20, new ItemStack(Items.BREAD, 10));
        GluttonHound hound = Arena.hunter(helper, GluttonHoundModule.TYPE, player, CENTRE.add(0, 0, -2.5));
        hound.setHealth(40);
        Poses.attack(hound, GULP);
        long start = helper.getTick();
        helper.onEachTick(() -> helper.assertTrue(player.getHealth() == 20 || helper.getTick() - start >= GULP.windUp(), "It hit too soon"));
        helper.runAfterDelay(GULP.length() - 1, () -> {
            Fixtures.assertTook(helper, player, GluttonHoundModule.TYPE, 10, "health after the gulp");
            helper.assertValueEqual(player.getInventory().countItem(Items.MUSHROOM_STEW), 0, "stews");
            helper.assertValueEqual(player.getInventory().countItem(Items.BOWL), 1, "bowls");
            helper.assertValueEqual(player.getInventory().countItem(Items.BREAD), 20, "bread");
            assertPreciousIsThere(helper, player);
            helper.assertValueEqual(hound.getHealth(), 40 + hound.getMaxHealth() * 0.06F, "its health after the meal");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** The chain reaches who stays at its back, and nobody who backs off in time. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void whirlHitsWhoStaysBehindIt(GameTestHelper helper) {
        ServerPlayer stays = Arena.enter(helper);
        ServerPlayer leaves = Fixtures.player(helper, CENTRE.add(1, 0, 0));
        GluttonHound hound = Arena.hunter(helper, GluttonHoundModule.TYPE, stays, CENTRE.add(0, 0, 2.4));
        lookSouth(hound);
        Poses.attack(hound, WHIRL);
        helper.runAfterDelay(WHIRL.windUp() - 2, () -> {
            helper.assertValueEqual(stays.getHealth(), 20F, "health before the chain flies");
            Arena.stand(helper, leaves, CENTRE.add(1, 0, -2));
        });
        helper.runAfterDelay(WHIRL.length() - 1, () -> {
            Fixtures.assertTook(helper, stays, GluttonHoundModule.TYPE, 9, "health of the one who stayed");
            helper.assertValueEqual(leaves.getHealth(), 20F, "health of the one who backed off");
            Fixtures.leave(stays);
            Fixtures.leave(leaves);
            helper.succeed();
        });
    }

    /** To run round it is right while it breathes in. To stay there afterwards is not. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 140)
    public void whirlsAtWhoStaysBehindItAfterABreath(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        GluttonHound hound = Arena.hunter(helper, GluttonHoundModule.TYPE, player, CENTRE.add(0, 0, -6));
        lookSouth(hound);
        Poses.attack(hound, INHALE);
        helper.runAfterDelay(INHALE.windUp() + INHALE.active(), () -> Arena.stand(helper, player, CENTRE.add(0, 0, -8.4)));
        helper.runAfterDelay(INHALE.length() + 3, () -> {
            helper.assertValueEqual(hound.currentAttack(), WHIRL, "its answer");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    private static void lookSouth(GluttonHound hound) {
        hound.setYRot(0);
        hound.setYHeadRot(0);
        hound.setYBodyRot(0);
    }

    /** Golden food, named food, a fish in a bucket and things that aren't food, in the hotbar and on the ground. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 220)
    public void neverTakesWhatItMustNot(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        putPrecious(player);
        GluttonHound hound = Arena.hunter(helper, GluttonHoundModule.TYPE, player, CENTRE.add(0, 0, -2.5));
        for (int slot = 0; slot < 5; slot++) {
            drop(helper, player.getInventory().getItem(slot).copy(), CENTRE.add(1, 0, -3.5));
        }
        Poses.attack(hound, INHALE);
        helper.runAfterDelay(INHALE.length() + 5, () -> Poses.attack(hound, GULP));
        helper.onEachTick(() -> {
            player.setHealth(20);
            helper.assertTrue(hound.currentAttack() != EAT, "There is nothing to eat");
        });
        helper.runAfterDelay(200, () -> {
            assertPreciousIsThere(helper, player);
            for (int slot = 0; slot < 5; slot++) {
                Item item = player.getInventory().getItem(slot).getItem();
                helper.assertValueEqual(Fixtures.count(helper, item), 1, item + " on the ground");
            }
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Food on the ground comes before the player who stands next to it, but only one piece of it. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 200)
    public void runsForFoodFirst(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        GluttonHound hound = Arena.hunter(helper, GluttonHoundModule.TYPE, player, CENTRE.add(0, 0, -6));
        hound.setHealth(40);
        drop(helper, new ItemStack(Items.COOKED_BEEF, 3), CENTRE.add(-7, 0, -6));
        helper.onEachTick(() -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health while it eats");
            if (Fixtures.count(helper, Items.COOKED_BEEF) < 3) {
                helper.assertTrue(helper.getTick() > 20 && helper.getTick() < 80, "Eaten after " + helper.getTick() + " ticks");
                helper.assertValueEqual(Fixtures.count(helper, Items.COOKED_BEEF), 2, "beef that is left");
                helper.assertValueEqual(hound.getHealth(), 40 + hound.getMaxHealth() * 0.06F, "its health after one meal");
                helper.assertFalse(hound.isOpen() || hound.isSick(), "Beef does it no harm");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    /** Such as one that has just killed its owner, whose things lie around it. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 120)
    public void leavesTheFoodOfTheDead(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        player.getInventory().setItem(0, new ItemStack(Items.COOKED_BEEF, 10));
        GluttonHound hound = Arena.hunter(helper, GluttonHoundModule.TYPE, player, CENTRE.add(0, 0, -2));
        hound.setPersistenceRequired();
        player.kill(helper.getLevel());
        helper.runAfterDelay(100, () -> {
            helper.assertValueEqual(Fixtures.count(helper, Items.COOKED_BEEF), 10, "beef");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** The second one has to wait until it feels better, and then makes it sick again. It fights in the meantime. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 700)
    public void spoiledFoodMakesItSick(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        GluttonHound hound = Arena.hunter(helper, GluttonHoundModule.TYPE, player, CENTRE.add(0, 0, -6));
        Vec3 meal = CENTRE.add(-3, 0, -6);
        drop(helper, new ItemStack(Items.ROTTEN_FLESH), meal);
        int[] open = {0};
        int[] sick = {0};
        helper.onEachTick(() -> {
            player.setHealth(20);
            open[0] += hound.isOpen() ? 1 : 0;
            sick[0] += hound.isSick() ? 1 : 0;
            if (sick[0] == 110 && Fixtures.count(helper, Items.SPIDER_EYE) == 0) {
                drop(helper, new ItemStack(Items.SPIDER_EYE), meal);
            }
            if (sick[0] > 110 && sick[0] < 299) {
                helper.assertValueEqual(Fixtures.count(helper, Items.SPIDER_EYE), 1, "spider eyes while it is still sick");
                helper.assertTrue(open[0] >= 99 && open[0] <= 101, "It was open for " + open[0] + " ticks");
            } else if (sick[0] > 310) {
                helper.assertValueEqual(Fixtures.count(helper, Items.SPIDER_EYE), 0, "spider eyes once it is sick again");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void aBiteOfRottenFleshOpensIt(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        player.getInventory().setItem(0, new ItemStack(Items.ROTTEN_FLESH, 2));
        player.getInventory().setItem(1, new ItemStack(Items.BREAD, 2));
        GluttonHound hound = Arena.hunter(helper, GluttonHoundModule.TYPE, player, CENTRE.add(0, 0, -2.5));
        Poses.attack(hound, GULP);
        helper.runAfterDelay(GULP.windUp() + 4, () -> {
            helper.assertTrue(hound.isOpen() && hound.isSick(), "It should be open and sick");
            helper.assertValueEqual(player.getInventory().countItem(Items.ROTTEN_FLESH), 1, "rotten flesh");
            helper.assertValueEqual(player.getInventory().countItem(Items.BREAD), 2, "bread");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** It lands five blocks on, and hits those around that spot: not the one it jumped over. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void bellyFlopHitsWhereItLands(GameTestHelper helper) {
        ServerPlayer under = Arena.enter(helper);
        ServerPlayer close = Fixtures.player(helper, CENTRE.add(0, 0, -5));
        GluttonHound hound = Arena.hunter(helper, GluttonHoundModule.TYPE, under, CENTRE.add(0, 0, -5.5));
        Poses.attack(hound, BELLY_FLOP);
        long start = helper.getTick();
        helper.onEachTick(() -> helper.assertTrue(under.getHealth() == 20 || helper.getTick() - start >= BELLY_FLOP.windUp(), "It hit too soon"));
        helper.runAfterDelay(BELLY_FLOP.windUp() + BELLY_FLOP.active() + 2, () -> {
            double flown = helper.relativeVec(hound.position()).z - (CENTRE.z - 5.5);
            helper.assertTrue(Math.abs(flown - 5) < 0.8, "It hopped " + flown + " blocks and not 5");
            Fixtures.assertTook(helper, under, GluttonHoundModule.TYPE, 14, "health under it");
            helper.assertValueEqual(close.getHealth(), 20F, "health of the one it jumped over");
            Fixtures.leave(under);
            Fixtures.leave(close);
            helper.succeed();
        });
    }

    /** Pulls items and creatures in front of it, but not through a wall and not from behind, and hurts at the mouth. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 100)
    public void inhalePullsFromTheFront(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        GluttonHound hound = Arena.hunter(helper, GluttonHoundModule.TYPE, player, CENTRE.add(0, 0, -6));
        ItemEntity bread = drop(helper, new ItemStack(Items.BREAD), CENTRE.add(1, 0, -1));
        ItemEntity diamond = drop(helper, new ItemStack(Items.DIAMOND), CENTRE.add(-1, 0, -1));
        ItemEntity behind = drop(helper, new ItemStack(Items.EMERALD), CENTRE.add(0, 0, -10));
        ItemEntity covered = drop(helper, new ItemStack(Items.IRON_INGOT), CENTRE.add(2.5, 0, -1.5));
        BlockPos.betweenClosed(13, 2, 9, 15, 4, 9).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        Vec3 behindAt = behind.position();
        Vec3 coveredAt = covered.position();
        // One that would stroll could walk away as fast as it is pulled.
        LivingEntity pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, CENTRE.add(-0.5, 0, 0));
        pig.setHealth(10);
        Poses.attack(hound, INHALE);
        double pigAt = pig.distanceTo(hound);
        helper.runAfterDelay(INHALE.windUp() - 1, () -> helper.assertTrue(bread.isAlive(), "It breathes in after the wind-up"));
        helper.runAfterDelay(INHALE.windUp() + INHALE.active(), () -> {
            helper.assertTrue(pig.isDeadOrDying() || pig.distanceTo(hound) < pigAt - 1.5, "The pig should have been pulled in");
            helper.assertFalse(bread.isAlive(), "The bread should be eaten");
            helper.assertTrue(diamond.isAlive() && diamond.distanceTo(hound) < 3, "The diamond should lie in front of it");
            helper.assertTrue(behind.position().distanceTo(behindAt) < 0.3, "Behind it nothing should move");
            helper.assertTrue(covered.position().distanceTo(coveredAt) < 0.3, "Behind a wall nothing should move");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void inhaleHurtsAtTheMouth(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        GluttonHound hound = Arena.hunter(helper, GluttonHoundModule.TYPE, player, CENTRE.add(0, 0, -1.8));
        Poses.attack(hound, INHALE);
        helper.runAfterDelay(INHALE.windUp() - 1, () -> helper.assertValueEqual(player.getHealth(), 20F, "health in the wind-up"));
        helper.runAfterDelay(INHALE.windUp() + 25, () -> {
            Fixtures.assertTook(helper, player, GluttonHoundModule.TYPE, 11, "health at the mouth");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE)
    public void leavesBones(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Arena.checkDrops(helper, player, GluttonHoundModule.TYPE, Items.BONE, 3);
        Fixtures.leave(player);
        helper.succeed();
    }

    // The power

    @GameTest(maxTicks = 80)
    public void hittingHostilesFeeds(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holder(helper, Items.IRON_SWORD, 4);
        FoodData food = player.getFoodData();
        food.setFoodLevel(10);
        food.setSaturation(0);
        LivingEntity zombie = helper.spawnWithNoFreeWill(EntityTypes.HUSK, Fixtures.middleBlock().east(2));
        LivingEntity pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, Fixtures.middleBlock().west(2));
        DamageSource blow = player.damageSources().playerAttack(player);
        pig.hurtServer(helper.getLevel(), blow, 1);
        helper.assertValueEqual(food.getFoodLevel(), 10, "food after hitting a pig");
        zombie.hurtServer(helper.getLevel(), blow, 1);
        helper.assertValueEqual(food.getFoodLevel(), 12, "food after hitting a husk at level IV");
        helper.assertValueEqual(food.getSaturationLevel(), 1.2F, "saturation");
        helper.runAfterDelay(22, () -> {
            zombie.hurtServer(helper.getLevel(), blow, 1);
            helper.assertValueEqual(food.getFoodLevel(), 12, "food after another hit within 1.5 s");
        });
        helper.runAfterDelay(50, () -> {
            food.setFoodLevel(19);
            zombie.hurtServer(helper.getLevel(), blow, 1);
            helper.assertValueEqual(food.getFoodLevel(), 20, "food can't go over the top");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void aPickaxeEatsStone(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holder(helper, Items.IRON_PICKAXE, 7);
        FoodData food = player.getFoodData();
        food.setFoodLevel(10);
        for (int x = 0; x < 6; x++) {
            helper.assertValueEqual(food.getFoodLevel(), 10, "food after " + x + " blocks");
            player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(x, 1, 5)));
        }
        helper.assertValueEqual(food.getFoodLevel(), 11, "food after 6 blocks at level VII");
        helper.assertValueEqual(Fixtures.count(helper, Items.COBBLESTONE), 0, "cobblestone");
        helper.setBlock(new BlockPos(1, 1, 6), Blocks.IRON_ORE);
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(1, 1, 6)));
        helper.assertValueEqual(Fixtures.count(helper, Items.RAW_IRON), 1, "raw iron");
        player.setShiftKeyDown(true);
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(2, 1, 6)));
        helper.assertValueEqual(Fixtures.count(helper, Items.COBBLESTONE), 1, "cobblestone when sneaking");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Eats the bread and the stew when 6 food down, one at a time with a pause, and nothing precious or bad. */
    @GameTest(maxTicks = 160)
    public void armourEatsPlainFood(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        player.setItemSlot(EquipmentSlot.CHEST, ExtendedFixtures.with(Items.LEATHER_CHESTPLATE, GluttonHoundModule.TYPE, 7));
        putPrecious(player);
        List<Item> bad = List.of(Items.ROTTEN_FLESH, Items.CHICKEN, Items.CHORUS_FRUIT);
        player.getInventory().setItem(5, new ItemStack(bad.get(0)));
        player.getInventory().setItem(6, new ItemStack(bad.get(1)));
        player.getInventory().setItem(7, new ItemStack(Items.MUSHROOM_STEW));
        player.getInventory().setItem(8, new ItemStack(Items.BREAD, 3));
        FoodData food = player.getFoodData();
        food.setFoodLevel(15);
        helper.runAfterDelay(20, () -> {
            helper.assertValueEqual(food.getFoodLevel(), 15, "food when 5 down");
            food.setFoodLevel(5);
        });
        helper.runAfterDelay(35, () -> {
            helper.assertValueEqual(food.getFoodLevel(), 11, "food after the stew");
            helper.assertTrue(player.getInventory().getItem(7).is(Items.BOWL), "The bowl should be left");
        });
        // The pause is 80 ticks at level VII.
        helper.runAfterDelay(90, () -> helper.assertValueEqual(player.getInventory().countItem(Items.BREAD), 3, "bread before the pause is over"));
        helper.runAfterDelay(125, () -> {
            helper.assertValueEqual(food.getFoodLevel(), 16, "food after a piece of bread");
            helper.assertValueEqual(player.getInventory().countItem(Items.BREAD), 2, "bread");
            helper.assertValueEqual(player.getInventory().countItem(bad.get(0)) + player.getInventory().countItem(bad.get(1)), 2, "bad food");
            assertPreciousIsThere(helper, player);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Twice as hungry, and not four times with two such items. */
    @GameTest
    public void itsOwnerGetsHungryTwiceAsFast(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holder(helper, Items.IRON_SWORD, 1);
        player.setItemSlot(EquipmentSlot.OFFHAND, ExtendedFixtures.with(Items.SHIELD, GluttonHoundModule.TYPE, 1));
        FoodData food = player.getFoodData();
        food.setFoodLevel(10);
        food.setSaturation(5);
        // It takes more than 4 to lose a point.
        player.causeFoodExhaustion(1.5F);
        food.tick(player);
        helper.assertValueEqual(food.getSaturationLevel(), 5F, "saturation after 1.5, which counts as 3");
        player.causeFoodExhaustion(1);
        food.tick(player);
        helper.assertValueEqual(food.getSaturationLevel(), 4F, "saturation after 2.5, which counts as 5");
        Fixtures.leave(player);
        helper.succeed();
    }

    // Helpers

    /** Puts what nothing of this beast may ever touch into the first five slots. */
    private static void putPrecious(ServerPlayer player) {
        ItemStack named = new ItemStack(Items.COOKED_BEEF);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Lunch"));
        List<ItemStack> precious = List.of(new ItemStack(Items.GOLDEN_APPLE), new ItemStack(Items.GOLDEN_CARROT), named,
                new ItemStack(Items.COD_BUCKET), new ItemStack(Items.DIAMOND));
        for (int slot = 0; slot < precious.size(); slot++) {
            player.getInventory().setItem(slot, precious.get(slot));
        }
    }

    private static void assertPreciousIsThere(GameTestHelper helper, ServerPlayer player) {
        for (int slot = 0; slot < 5; slot++) {
            helper.assertValueEqual(player.getInventory().getItem(slot).getCount(), 1, "items in slot " + slot);
        }
    }

    private static ItemEntity drop(GameTestHelper helper, ItemStack stack, Vec3 at) {
        Vec3 pos = helper.absoluteVec(at);
        ItemEntity item = new ItemEntity(helper.getLevel(), pos.x, pos.y, pos.z, stack, 0, 0, 0);
        // The test's own player must not pick it up.
        item.setPickUpDelay(10000);
        helper.getLevel().addFreshEntity(item);
        return item;
    }

    private static ServerPlayer holder(GameTestHelper helper, Item item, int level) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(item, GluttonHoundModule.TYPE, level));
        return player;
    }
}
