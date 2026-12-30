package dev.spellbeasts.beast.rimehare;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.power.PowerEvents;
import dev.spellbeasts.test.ExtendedFixtures;
import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What the Rimehare does in items, with its numbers and limits. */
public final class RimeharePowerTests {
    /** An arena of air, for water that is wider than the longest reach. */
    private static final String ARENA = "spellbeasts_test:arena";

    // Freezing

    @GameTest
    public void enoughHitsFreezeAndTheNextOneShatters(GameTestHelper helper) {
        int[] needed = {4, 4, 3, 3, 3, 2, 2};
        float[] shatter = {2, 3, 4, 5, 6, 7.5F, 10};
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        for (int level = 1; level <= 7; level++) {
            hold(player, Items.IRON_SWORD, level);
            LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, MIDDLE);
            for (int hit = 1; hit <= needed[level - 1]; hit++) {
                helper.assertFalse(RimeharePower.isFrozenSolid(golem), "Frozen before hit " + hit + " at level " + level);
                assertTakes(helper, golem, 1, () -> strike(player, golem));
            }
            helper.assertTrue(RimeharePower.isFrozenSolid(golem) && golem.isFullyFrozen(), "Not frozen at level " + level);
            assertTakes(helper, golem, 1 + shatter[level - 1], () -> strike(player, golem));
            helper.assertFalse(RimeharePower.isFrozenSolid(golem) || golem.isFullyFrozen(), "The ice should be gone at level " + level);
            golem.discard();
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 200)
    public void aWeaponFreezesTheSameCreatureOnlyOnceInEightSeconds(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        hold(player, Items.IRON_SWORD, 7);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, MIDDLE);
        for (int i = 0; i < 6; i++) {
            strike(player, golem);
        }
        helper.assertFalse(RimeharePower.isFrozenSolid(golem), "It froze twice");
        helper.runAfterDelay(150, () -> {
            strike(player, golem);
            strike(player, golem);
            helper.assertFalse(RimeharePower.isFrozenSolid(golem), "Too early");
        });
        helper.runAfterDelay(162, () -> {
            strike(player, golem);
            helper.assertTrue(RimeharePower.isFrozenSolid(golem), "It should be able to freeze again");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 200)
    public void theChillGoesAwayAndWeakSwingsDontCount(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        hold(player, Items.IRON_SWORD, 7);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, MIDDLE);
        // Clicked as fast as a mouse can: only the first is a full swing.
        for (int i = 0; i < 5; i++) {
            golem.damageCooldownTime = 0;
            player.attack(golem);
        }
        helper.assertFalse(RimeharePower.isFrozenSolid(golem), "Weak swings must not chill");
        helper.runAfterDelay(105, () -> {
            strike(player, golem);
            helper.assertFalse(RimeharePower.isFrozenSolid(golem), "The first hit should be forgotten after 5 seconds");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void theFrozenNeitherMoveNorThawEarly(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1, 2, 1));
        Husk husk = helper.spawn(EntityTypes.HUSK, new Vec3(6, 2, 6));
        husk.setTarget(player);
        // As from a hot weapon.
        husk.igniteForSeconds(8);
        PowerEvents.onGuard(player, ExtendedFixtures.with(Items.SHIELD, RimehareModule.TYPE, 7), husk);
        helper.assertTrue(RimeharePower.isFrozenSolid(husk), "The shield should have frozen it");
        Vec3 before = husk.position();
        // 2.4 seconds.
        helper.runAfterDelay(46, () -> {
            helper.assertTrue(husk.position().distanceTo(before) < 0.1, "It moved in the ice");
            helper.assertTrue(RimeharePower.isFrozenSolid(husk), "It thawed too early");
            helper.assertValueEqual(husk.getHealth(), husk.getMaxHealth(), "health, which vanilla's frost must leave alone");
        });
        helper.runAfterDelay(90, () -> {
            helper.assertFalse(RimeharePower.isFrozenSolid(husk), "It should have thawed");
            helper.assertTrue(husk.position().distanceTo(before) > 1, "It should be on its way again");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void guardFreezesOnceInFiveSecondsAndStopsAFuse(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack shield = ExtendedFixtures.with(Items.SHIELD, RimehareModule.TYPE, 3);
        Creeper creeper = helper.spawnWithNoFreeWill(EntityTypes.CREEPER, MIDDLE);
        creeper.setSwellDir(1);
        PowerEvents.onGuard(player, shield, creeper);
        helper.assertTrue(RimeharePower.isFrozenSolid(creeper), "The first should freeze");
        helper.assertValueEqual(creeper.getSwellDir(), -1, "direction of the fuse");
        LivingEntity second = helper.spawnWithNoFreeWill(EntityTypes.HUSK, MIDDLE);
        PowerEvents.onGuard(player, shield, second);
        helper.assertFalse(RimeharePower.isFrozenSolid(second), "The second comes too soon");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Beasts and players only feel the shattering ice. */
    @GameTest
    public void beastsAndPlayersAreNeverHeld(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        hold(player, Items.IRON_SWORD, 3);
        BeastEntity wolf = Fixtures.beast(helper, EmberwolfModule.TYPE, 3, MIDDLE);
        // A chestplate would make its damage harder to tell.
        ServerPlayer other = Fixtures.player(helper, MIDDLE);
        PowerEvents.onGuard(player, ExtendedFixtures.with(Items.SHIELD, RimehareModule.TYPE, 3), wolf);
        for (LivingEntity victim : new LivingEntity[] {wolf, other}) {
            for (int hit = 0; hit < 3; hit++) {
                strike(player, victim);
            }
            helper.assertFalse(RimeharePower.isFrozenSolid(victim) || victim.getTicksFrozen() > 0, "Held: " + victim.getType().toShortString());
        }
        assertTakes(helper, wolf, 5, () -> strike(player, wolf));
        assertTakes(helper, other, 3, () -> strike(player, other));
        Fixtures.leave(other);
        Fixtures.leave(player);
        helper.succeed();
    }

    // Lava

    @GameTest
    public void toolsHardenLavaBehindTheBlock(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 1));
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.IRON_PICKAXE, RimehareModule.TYPE, 3));
        lavaBehindAStone(helper);
        player.setShiftKeyDown(true);
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(4, 2, 3)));
        helper.assertTrue(helper.getBlockState(new BlockPos(4, 2, 4)).is(Blocks.LAVA), "Sneaking turns it off");
        player.setShiftKeyDown(false);
        lavaBehindAStone(helper);
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(4, 2, 3)));
        helper.assertTrue(helper.getBlockState(new BlockPos(4, 2, 4)).is(Blocks.OBSIDIAN), "Still lava");
        helper.assertTrue(helper.getBlockState(new BlockPos(4, 2, 5)).is(Blocks.COBBLESTONE), "Flowing lava");
        helper.assertTrue(helper.getBlockState(new BlockPos(4, 2, 6)).is(Blocks.OBSIDIAN), "The third block");
        helper.assertTrue(helper.getBlockState(new BlockPos(4, 2, 7)).is(Blocks.LAVA), "Level III does 3");
        // Before it flows anywhere.
        for (int z = 4; z <= 7; z++) {
            helper.setBlock(4, 2, z, Blocks.AIR);
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    /** A stone, and behind it four blocks of lava in a row. The second is flowing. */
    private static void lavaBehindAStone(GameTestHelper helper) {
        helper.setBlock(4, 2, 3, Blocks.STONE);
        for (int z = 4; z <= 7; z++) {
            // Without telling the neighbours, so that it stays as it is.
            helper.getLevel().setBlock(helper.absolutePos(new BlockPos(4, 2, z)),
                    Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, z == 5 ? 2 : 0), Block.UPDATE_CLIENTS);
        }
    }

    // Water

    @GameTest(structure = ARENA, maxTicks = 60)
    public void armourCarriesYouOverWaterUntilYouSneak(GameTestHelper helper) {
        lake(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(12.5, 2, 12.5));
        player.setItemSlot(EquipmentSlot.FEET, ExtendedFixtures.with(Items.IRON_BOOTS, RimehareModule.TYPE, 3));
        helper.runAfterDelay(15, () -> {
            assertIce(helper, 12, 12, true);
            // Level III: 2 blocks each way.
            assertIce(helper, 14, 12, true);
            assertIce(helper, 12, 10, true);
            assertIce(helper, 15, 12, false);
            // A sprinter does 3 blocks between two questions to the armour.
            player.snapTo(helper.absoluteVec(new Vec3(16.5, 2, 12.5)));
        });
        helper.runAfterDelay(19, () -> assertIce(helper, 18, 12, true));
        helper.runAfterDelay(20, () -> player.setShiftKeyDown(true));
        helper.runAfterDelay(35, () -> {
            assertIce(helper, 16, 12, false);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = 40)
    public void whoeverFallsFromHighUpLandsInTheWater(GameTestHelper helper) {
        lake(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(12.5, 2.5, 12.5));
        player.setItemSlot(EquipmentSlot.FEET, ExtendedFixtures.with(Items.IRON_BOOTS, RimehareModule.TYPE, 3));
        helper.onEachTick(() -> player.fallDistance = 4);
        helper.runAfterDelay(25, () -> {
            assertIce(helper, 12, 12, false);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void aShotIntoWaterFreezesARaft(GameTestHelper helper) {
        lake(helper);
        // On the shore.
        ServerPlayer player = Fixtures.player(helper, new Vec3(12.5, 2, 0.5));
        ItemStack bow = ExtendedFixtures.with(Items.BOW, RimehareModule.TYPE, 7);
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), bow);
        Projectile.spawnProjectile(arrow, helper.getLevel(), new ItemStack(Items.ARROW), shot -> {
            shot.snapTo(helper.absoluteVec(new Vec3(12.5, 5, 12.5)));
            shot.setDeltaMovement(0, -1.5, 0);
        });
        helper.runAfterDelay(8, () -> {
            assertIce(helper, 12, 12, true);
            // Level VII: 3 blocks each way.
            assertIce(helper, 15, 12, true);
            assertIce(helper, 12, 9, true);
            assertIce(helper, 16, 12, false);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Water, one block deep, with a shore of stone. Its surface is level with the ground at height 2. */
    private static void lake(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 0, 0, 23, 1, 23).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        BlockPos.betweenClosed(1, 1, 1, 22, 1, 22).forEach(pos -> helper.setBlock(pos, Blocks.WATER));
    }

    private static void assertIce(GameTestHelper helper, int x, int z, boolean frozen) {
        helper.assertTrue(helper.getBlockState(new BlockPos(x, 1, z)).is(frozen ? Blocks.FROSTED_ICE : Blocks.WATER),
                "At " + x + ", " + z + " is " + helper.getBlockState(new BlockPos(x, 1, z)));
    }

    // Helpers

    private static void hold(ServerPlayer player, Item item, int level) {
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(item, RimehareModule.TYPE, level));
    }

    /** One blow for 1, as fully charged as if it were the first in a long time. */
    private static void strike(ServerPlayer player, LivingEntity victim) {
        victim.damageCooldownTime = 0;
        victim.hurtServer(player.level(), player.damageSources().playerAttack(player), 1);
    }

    private static void assertTakes(GameTestHelper helper, LivingEntity victim, float expected, Runnable action) {
        float before = victim.getHealth();
        action.run();
        helper.assertTrue(Math.abs(before - victim.getHealth() - expected) < 0.01F,
                "It lost " + (before - victim.getHealth()) + " and not " + expected);
    }
}
