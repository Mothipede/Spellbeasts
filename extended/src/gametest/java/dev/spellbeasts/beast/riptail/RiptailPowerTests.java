package dev.spellbeasts.beast.riptail;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.rimehare.RimehareModule;
import dev.spellbeasts.beast.rimehare.RimeharePower;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.power.PowerEvents;
import dev.spellbeasts.power.Wet;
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
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What the Riptail does in items, with its numbers and limits, and its pair with the Rimehare. */
public final class RiptailPowerTests {
    /** 24 x 8 x 24 blocks of air. */
    private static final String ARENA = "spellbeasts_test:arena";
    private static final int SIZE = 24;

    // Weapons

    @GameTest
    public void whateverIsWetIsHitHarder(GameTestHelper helper) {
        float[] more = {2, 3.5F, 5, 6.5F, 8, 10, 13};
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        for (int level = 1; level <= 7; level++) {
            hold(player, Items.TRIDENT, level);
            LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, MIDDLE);
            assertTakes(helper, golem, 1, () -> strike(player, golem));
            Wet.soak(golem, 20);
            assertTakes(helper, golem, 1 + more[level - 1], () -> strike(player, golem));
            golem.discard();
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void standingInWaterIsWetToo(GameTestHelper helper) {
        pool(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        hold(player, Items.IRON_SWORD, 3);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, MIDDLE);
        helper.runAfterDelay(3, () -> {
            assertTakes(helper, golem, 6, () -> strike(player, golem));
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** The same shot twice, through 20 blocks of water, with the beast and without. */
    @GameTest(structure = ARENA, maxTicks = 100)
    public void shotsFlyFarUnderWater(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 0, 0, SIZE - 1, 4, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        BlockPos.betweenClosed(1, 1, 1, SIZE - 2, 4, SIZE - 2).forEach(pos -> helper.setBlock(pos, Blocks.WATER));
        ServerPlayer player = Fixtures.player(helper, new Vec3(12, 5, 12));
        Arrow plain = shoot(helper, player, new ItemStack(Items.BOW), 6);
        Arrow swift = shoot(helper, player, ExtendedFixtures.with(Items.BOW, RiptailModule.TYPE, 4), 16);
        helper.runAfterDelay(40, () -> {
            double plainWay = helper.relativeVec(plain.position()).z - 1.5;
            double swiftWay = helper.relativeVec(swift.position()).z - 1.5;
            helper.assertTrue(plainWay < 12, "Without the beast it should soon stop, not fly " + plainWay);
            helper.assertTrue(swiftWay > 19, "It should fly to the far wall, not only " + swiftWay);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    private static Arrow shoot(GameTestHelper helper, ServerPlayer player, ItemStack bow, double x) {
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), bow);
        player.setItemInHand(InteractionHand.MAIN_HAND, bow);
        return Projectile.spawnProjectile(arrow, helper.getLevel(), new ItemStack(Items.ARROW), shot -> {
            shot.snapTo(helper.absoluteVec(new Vec3(x, 4, 1.5)));
            // Full draw, and a little up, because it sinks.
            shot.setDeltaMovement(helper.absoluteVec(new Vec3(0, 0.15, 3)).subtract(helper.absoluteVec(Vec3.ZERO)));
        });
    }

    // Digging

    @GameTest(maxTicks = 40)
    public void toolsDigUnderWaterAsOnLand(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        // Level IV digs exactly as fast as on land.
        hold(player, Items.IRON_PICKAXE, 4);
        player.setOnGround(true);
        float onLand = player.getDestroySpeed(Blocks.STONE.defaultBlockState());
        pool(helper);
        helper.onEachTick(() -> {
            player.doTick();
            // Afloat, though this player sinks to the floor.
            player.setOnGround(false);
        });
        helper.runAfterDelay(20, () -> {
            player.setOnGround(false);
            assertNear(helper, player.getDestroySpeed(Blocks.STONE.defaultBlockState()), onLand, "speed under water, afloat");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void aHelmetDigsUnderWaterWithAnyTool(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        player.setItemSlot(EquipmentSlot.HEAD, ExtendedFixtures.with(Items.IRON_HELMET, RiptailModule.TYPE, 3));
        helper.runAfterDelay(15, () -> {
            assertNear(helper, player.getAttributeValue(Attributes.SUBMERGED_MINING_SPEED), 0.8, "digging speed under water");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // Armour

    /** What only one piece does goes by the level in that piece, and not by the best one. */
    @GameTest(maxTicks = 80)
    public void eachPieceOfArmourDoesItsOwn(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemSlot(EquipmentSlot.CHEST, ExtendedFixtures.with(Items.IRON_CHESTPLATE, RiptailModule.TYPE, 5));
        helper.runAfterDelay(15, () -> {
            helper.assertValueEqual(player.getAttributeValue(Attributes.OXYGEN_BONUS), 3.0, "breath from any piece");
            helper.assertValueEqual(player.getAttributeValue(Attributes.WATER_MOVEMENT_EFFICIENCY), 0.0, "no striding without boots");
            assertNear(helper, player.getAttributeValue(Attributes.SUBMERGED_MINING_SPEED), 0.2, "digging without a helmet");
            player.setItemSlot(EquipmentSlot.FEET, ExtendedFixtures.with(Items.IRON_BOOTS, RiptailModule.TYPE, 2));
        });
        helper.runAfterDelay(30, () -> {
            helper.assertValueEqual(player.getAttributeValue(Attributes.OXYGEN_BONUS), 3.0, "breath with two pieces");
            assertNear(helper, player.getAttributeValue(Attributes.WATER_MOVEMENT_EFFICIENCY), 0.4, "striding of boots II");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // Guard

    @GameTest
    public void theShieldSendsAWave(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 1));
        ItemStack shield = ExtendedFixtures.with(Items.SHIELD, RiptailModule.TYPE, 3);
        LivingEntity husk = helper.spawn(EntityTypes.HUSK, new Vec3(4, 2, 3));
        LivingEntity beside = helper.spawn(EntityTypes.HUSK, new Vec3(5, 2, 4));
        husk.igniteForSeconds(5);
        PowerEvents.onGuard(player, shield, husk);
        for (LivingEntity each : new LivingEntity[] {husk, beside}) {
            helper.assertTrue(Wet.isWet(each), "Still dry");
            helper.assertTrue(each.getDeltaMovement().horizontalDistance() > 0.4, "Not thrown");
            helper.assertTrue(each.getDeltaMovement().dot(each.position().subtract(player.position())) > 0, "Thrown the wrong way");
        }
        helper.assertFalse(husk.isOnFire(), "The wave should put it out");
        LivingEntity late = helper.spawn(EntityTypes.HUSK, new Vec3(4, 2, 3));
        PowerEvents.onGuard(player, shield, late);
        helper.assertFalse(Wet.isWet(late), "The second wave comes too soon");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** What is reeled in stays on the hook, and the wave only takes the others. */
    @GameTest
    public void aRodKeepsItsCatch(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 1));
        LivingEntity husk = helper.spawn(EntityTypes.HUSK, new Vec3(4, 2, 3));
        LivingEntity beside = helper.spawn(EntityTypes.HUSK, new Vec3(5, 2, 4));
        PowerEvents.onGuard(player, ExtendedFixtures.with(Items.FISHING_ROD, RiptailModule.TYPE, 3), husk);
        helper.assertTrue(Wet.isWet(husk), "Still dry");
        helper.assertTrue(husk.getDeltaMovement().horizontalDistance() < 0.1, "It should stay on the hook");
        helper.assertTrue(beside.getDeltaMovement().horizontalDistance() > 0.4, "The other should be washed away");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void theWavePutsOutAnEmberwolf(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity wolf = Fixtures.beast(helper, EmberwolfModule.TYPE, 3, new Vec3(4, 2, 6));
        PowerEvents.onGuard(player, ExtendedFixtures.with(Items.SHIELD, RiptailModule.TYPE, 3), wolf);
        helper.assertTrue(Wet.isWet(wolf) && !wolf.isOnFire(), "It should be wet and out");
        Fixtures.leave(player);
        helper.succeed();
    }

    // Flash Freeze

    @GameTest
    public void withARimehareTheWetFreezeAtTheFirstHit(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = ExtendedFixtures.with(Items.DIAMOND_SWORD, RimehareModule.TYPE, 1);
        BeastItems.put(sword, new BoundBeast(RiptailModule.TYPE, 1));
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        LivingEntity dry = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, MIDDLE);
        strike(player, dry);
        helper.assertFalse(RimeharePower.isFrozenSolid(dry), "The dry should take 4 hits");
        LivingEntity wet = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, MIDDLE);
        Wet.soak(wet, 20);
        strike(player, wet);
        helper.assertTrue(RimeharePower.isFrozenSolid(wet), "The wet should freeze at once");
        // Without the Riptail being wet changes nothing.
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.DIAMOND_SWORD, RimehareModule.TYPE, 1));
        LivingEntity other = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, MIDDLE);
        Wet.soak(other, 20);
        strike(player, other);
        helper.assertFalse(RimeharePower.isFrozenSolid(other), "Only the pair may do that");
        Fixtures.leave(player);
        helper.succeed();
    }

    // Helpers

    /** Walls round the test, and water in it that is deeper than a player. */
    private static void pool(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, 7, 5, 7).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        BlockPos.betweenClosed(1, 2, 1, 6, 5, 6).forEach(pos -> helper.setBlock(pos, Blocks.WATER));
    }

    private static void hold(ServerPlayer player, Item item, int level) {
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(item, RiptailModule.TYPE, level));
    }

    private static void strike(ServerPlayer player, LivingEntity victim) {
        victim.damageCooldownTime = 0;
        victim.hurtServer(player.level(), player.damageSources().playerAttack(player), 1);
    }

    private static void assertTakes(GameTestHelper helper, LivingEntity victim, float expected, Runnable action) {
        float before = victim.getHealth();
        action.run();
        assertNear(helper, before - victim.getHealth(), expected, "damage");
    }

    private static void assertNear(GameTestHelper helper, double value, double expected, String what) {
        helper.assertTrue(Math.abs(value - expected) < 0.01, what + " is " + value + " and not " + expected);
    }
}
