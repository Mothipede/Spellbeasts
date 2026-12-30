package dev.spellbeasts.test;

import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.anvilback.AnvilbackPower;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.mendingstag.MendingHind;
import dev.spellbeasts.beast.mendingstag.MendingStag;
import dev.spellbeasts.beast.mendingstag.MendingStagModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.ExtendedItems;
import dev.spellbeasts.power.PowerEvents;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What Extended adds to {@link MendingStagTests}. */
public final class MendingStagExtendedTests {
    @GameTest(maxTicks = 200)
    public void hindsLeaveWithTheirStag(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        MendingStag stag = MendingStagTests.stag(helper, MIDDLE.add(1, 0, 0));
        MendingHind hind = MendingStagTests.hind(helper, stag, MIDDLE.add(0, 0, 2));
        MendingHind other = MendingStagTests.hind(helper, stag, MIDDLE.add(0, 0, -2));
        other.kill(helper.getLevel());
        helper.assertTrue(other.isRemoved(), "/kill should remove even a hind");
        helper.assertTrue(helper.getEntities(EntityTypes.ITEM).isEmpty(), "Hinds drop nothing");
        Fixtures.kill(player, stag);
        int essence = Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE);
        helper.assertValueInBetween(4, essence, 6, "essence");
        helper.assertValueInBetween(1, Fixtures.count(helper, Items.LEATHER), 3, "leather");
        helper.assertFalse(hind.isRemoved(), "She needs a moment to notice");
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(hind.isRemoved(), "She should have left");
            helper.assertValueEqual(Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE), essence, "essence afterwards");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void fromABookItHealsItsOwner(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = wounded(helper);
        ItemStack book = ExtendedFixtures.with(ExtendedItems.BEAST_BOOK, MendingStagModule.TYPE, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        book.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        // 1 HP every 40 ticks.
        helper.runAfterDelay(41, () -> {
            MendingStagTests.assertHealth(helper, player, 11, "the owner");
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(MendingHind.class, player.getBoundingBox().inflate(8)).isEmpty(),
                    "A helper brings no hinds");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // Powers, all at level III

    @GameTest(maxTicks = 60)
    public void aKillHealsOnceInTwoSeconds(GameTestHelper helper) {
        ServerPlayer player = wounded(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.IRON_SWORD, MendingStagModule.TYPE, 3));
        MendingHind hind = helper.spawnWithNoFreeWill(MendingStagModule.HIND, Fixtures.middleBlock());
        hind.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1000);
        MendingStagTests.assertHealth(helper, player, 10, "after sending a hind to her knees");
        killPig(helper, player);
        MendingStagTests.assertHealth(helper, player, 11.5F, "after a kill");
        killPig(helper, player);
        MendingStagTests.assertHealth(helper, player, 11.5F, "after another one at once");
        ItemStack bow = ExtendedFixtures.with(Items.BOW, MendingStagModule.TYPE, 3);
        LivingEntity pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, Fixtures.middleBlock());
        pig.hurtServer(helper.getLevel(), player.damageSources().arrow(new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), bow), player), 1000);
        MendingStagTests.assertHealth(helper, player, 11.5F, "after a kill with a bow");
        helper.runAfterDelay(41, () -> {
            killPig(helper, player);
            MendingStagTests.assertHealth(helper, player, 13, "after 2 seconds");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    private static void killPig(GameTestHelper helper, ServerPlayer player) {
        LivingEntity pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, Fixtures.middleBlock());
        pig.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1000);
    }

    /** With a hot bow that also holds an Emberwolf: friends must not catch fire. */
    @GameTest
    public void shotsHealFriendsAndHurtTheRest(GameTestHelper helper) {
        ServerPlayer player = wounded(helper);
        ItemStack bow = ExtendedFixtures.with(Items.BOW, MendingStagModule.TYPE, 3);
        BeastItems.put(bow, new BoundBeast(EmberwolfModule.TYPE, 3));
        BeastItems.heat(bow, helper.getLevel());
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), bow);
        LivingEntity villager = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, Fixtures.middleBlock());
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, Fixtures.middleBlock());
        LivingEntity zombie = helper.spawnWithNoFreeWill(EntityTypes.HUSK, Fixtures.middleBlock());
        LivingEntity strayWolf = helper.spawnWithNoFreeWill(EntityTypes.WOLF, Fixtures.middleBlock());
        Wolf pet = helper.spawnWithNoFreeWill(EntityTypes.WOLF, Fixtures.middleBlock());
        pet.tame(player);
        ServerPlayer friend = wounded(helper);
        // All test players have the same name, so they are all in this team until it is gone again below.
        Scoreboard scoreboard = helper.getLevel().getScoreboard();
        PlayerTeam team = scoreboard.addPlayerTeam("mending_stag");
        scoreboard.addPlayerToTeam(player.getScoreboardName(), team);
        for (LivingEntity target : List.of(villager, golem, pet, friend, zombie, strayWolf, player)) {
            target.setHealth(6);
            target.hurtServer(helper.getLevel(), player.damageSources().arrow(arrow, player), 4);
        }
        scoreboard.removePlayerTeam(team);
        for (LivingEntity target : List.of(villager, golem, pet, friend)) {
            MendingStagTests.assertHealth(helper, target, 9.5F, target.getType().toShortString());
            helper.assertFalse(target.isOnFire(), "A healing shot must not burn: " + target.getType().toShortString());
        }
        Fixtures.leave(friend);
        helper.assertTrue(zombie.getHealth() < 6, "A husk is no friend");
        helper.assertTrue(strayWolf.getHealth() < 6, "A wolf without an owner is no pet");
        helper.assertTrue(player.getHealth() <= 6, "Nobody heals themselves with an arrow");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 40)
    public void aHealingArrowSetsNoWolvesOnItsTarget(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = wounded(helper);
        LivingEntity villager = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, Fixtures.middleBlock());
        villager.setHealth(6);
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), ExtendedFixtures.with(Items.BOW, MendingStagModule.TYPE, 3));
        arrow.snapTo(villager.getX() - 1.5, villager.getY(0.6), villager.getZ());
        arrow.setDeltaMovement(1, 0, 0);
        helper.getLevel().addFreshEntity(arrow);
        helper.runAfterDelay(10, () -> {
            MendingStagTests.assertHealth(helper, villager, 9.5F, "the villager");
            // This is what tamed wolves go by.
            helper.assertTrue(player.getLastHurtMob() == null, "The game should not count it as an attack");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** The usual case: your wolf is in the middle of a fight, so something has hit it a moment ago. */
    @GameTest
    public void aShotHealsAPetThatWasJustHurt(GameTestHelper helper) {
        ServerPlayer player = wounded(helper);
        Wolf wolf = helper.spawnWithNoFreeWill(EntityTypes.WOLF, Fixtures.middleBlock());
        wolf.tame(player);
        wolf.setHealth(10);
        MendingStagTests.hurt(helper, wolf, 1);
        float before = wolf.getHealth();
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), ExtendedFixtures.with(Items.BOW, MendingStagModule.TYPE, 3));
        wolf.hurtServer(helper.getLevel(), player.damageSources().arrow(arrow, player), 8);
        MendingStagTests.assertHealth(helper, wolf, before + 3.5F, "the wolf");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 100)
    public void guardHealsOnceInFourSeconds(GameTestHelper helper) {
        ServerPlayer player = wounded(helper);
        ItemStack rod = ExtendedFixtures.with(Items.FISHING_ROD, MendingStagModule.TYPE, 3);
        LivingEntity pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, Fixtures.middleBlock());
        PowerEvents.onGuard(player, rod, pig);
        PowerEvents.onGuard(player, rod, pig);
        MendingStagTests.assertHealth(helper, player, 11, "after two at once");
        helper.runAfterDelay(81, () -> {
            PowerEvents.onGuard(player, rod, pig);
            MendingStagTests.assertHealth(helper, player, 12, "after 4 seconds");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 300)
    public void armourHealsAfterEightCalmSeconds(GameTestHelper helper) {
        ServerPlayer player = wounded(helper);
        player.setItemSlot(EquipmentSlot.FEET, ExtendedFixtures.with(Items.IRON_BOOTS, MendingStagModule.TYPE, 3));
        player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 2);
        float hurt = player.getHealth();
        helper.runAfterDelay(155, () -> MendingStagTests.assertHealth(helper, player, hurt, "too early"));
        helper.runAfterDelay(172, () -> MendingStagTests.assertHealth(helper, player, hurt + 1, "after 8 seconds"));
        helper.runAfterDelay(235, () -> MendingStagTests.assertHealth(helper, player, hurt + 1, "4 seconds for each point"));
        helper.runAfterDelay(255, () -> {
            MendingStagTests.assertHealth(helper, player, hurt + 2, "after 12 seconds");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 420)
    public void anItemRepairsItself(GameTestHelper helper) {
        ServerPlayer player = wounded(helper);
        ItemStack hoe = ExtendedFixtures.with(Items.IRON_HOE, MendingStagModule.TYPE, 3);
        hoe.setDamageValue(50);
        player.setItemInHand(InteractionHand.OFF_HAND, hoe);
        // Any 400 ticks hold four repairs.
        helper.runAfterDelay(400, () -> {
            helper.assertValueEqual(player.getOffhandItem().getDamageValue(), 38, "damage after 20 seconds");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 220)
    public void aWornOutItemRepairsItself(GameTestHelper helper) {
        ServerPlayer player = wounded(helper);
        ItemStack pickaxe = ExtendedFixtures.with(Items.DIAMOND_PICKAXE, MendingStagModule.TYPE, 3);
        BeastItems.put(pickaxe, new BoundBeast(AnvilbackModule.TYPE, 3));
        int most = pickaxe.getMaxDamage() - 1;
        pickaxe.setDamageValue(most);
        player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
        helper.assertTrue(AnvilbackPower.isWornOut(pickaxe), "It should start worn out");
        // Any 200 ticks hold two repairs.
        helper.runAfterDelay(200, () -> {
            helper.assertValueEqual(player.getMainHandItem().getDamageValue(), most - 6, "damage after 10 seconds");
            helper.assertFalse(AnvilbackPower.isWornOut(player.getMainHandItem()), "It should work again");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void aHoeReplantsRipeCrops(GameTestHelper helper) {
        ServerPlayer player = wounded(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.IRON_HOE, MendingStagModule.TYPE, 3));
        BlockPos soil = Fixtures.middleBlock();
        for (Block block : List.of(Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS)) {
            CropBlock crop = (CropBlock) block;
            helper.assertTrue(harvest(helper, player, soil, Blocks.FARMLAND, crop.getStateForAge(crop.getMaxAge()))
                    .equals(crop.getStateForAge(0)), "Not replanted: " + crop);
            helper.assertTrue(harvest(helper, player, soil, Blocks.FARMLAND, crop.getStateForAge(1)).isAir(), "Wasn't ripe: " + crop);
        }
        BlockState wart = Blocks.NETHER_WART.defaultBlockState();
        helper.assertTrue(harvest(helper, player, soil, Blocks.SOUL_SAND, wart.setValue(NetherWartBlock.AGE, 3)).equals(wart),
                "Nether wart wasn't replanted");
        // The rest of the state has to survive: cocoa hangs on the block to its east here.
        BlockState cocoa = Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.FACING, helper.getAbsoluteDirection(Direction.EAST));
        helper.setBlock(soil.above().east(), Blocks.JUNGLE_LOG);
        helper.assertTrue(harvest(helper, player, soil, Blocks.STONE, cocoa.setValue(CocoaBlock.AGE, 2)).equals(cocoa),
                "Cocoa wasn't replanted");
        // It always drops three. One of them is back on the tree.
        helper.assertValueEqual(Fixtures.count(helper, Items.COCOA_BEANS), 2, "cocoa beans left");
        BlockState stem = Blocks.MELON_STEM.defaultBlockState().setValue(StemBlock.AGE, StemBlock.MAX_AGE);
        helper.assertTrue(harvest(helper, player, soil, Blocks.FARMLAND, stem).isAir(), "A stem should be gone when you break it");
        player.setShiftKeyDown(true);
        CropBlock wheat = (CropBlock) Blocks.WHEAT;
        helper.assertTrue(harvest(helper, player, soil, Blocks.FARMLAND, wheat.getStateForAge(7)).isAir(), "Sneaking turns it off");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Lets the player break this crop, and returns what stands there afterwards. */
    private static BlockState harvest(GameTestHelper helper, ServerPlayer player, BlockPos soil, Block ground, BlockState crop) {
        BlockPos pos = soil.above();
        helper.getLevel().setBlock(helper.absolutePos(soil), ground.defaultBlockState(), Block.UPDATE_CLIENTS);
        helper.getLevel().setBlock(helper.absolutePos(pos), crop, Block.UPDATE_CLIENTS);
        player.gameMode.destroyBlock(helper.absolutePos(pos));
        return helper.getBlockState(pos);
    }

    /** A player with 10 HP. */
    private static ServerPlayer wounded(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(-2, 0, 0));
        player.setHealth(10);
        return player;
    }
}
