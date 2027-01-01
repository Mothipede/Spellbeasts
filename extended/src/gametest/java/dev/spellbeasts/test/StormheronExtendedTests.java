package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.ExtendedBeast;
import dev.spellbeasts.beast.stormheron.Stormheron;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.power.PowerEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What Extended adds to {@link StormheronTests}. */
public final class StormheronExtendedTests {
    @GameTest(maxTicks = 60, skyAccess = true)
    public void helperCallsWithoutHurtingAnimals(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(-3, 0, 0));
        LivingEntity creeper = helper.spawnWithNoFreeWill(EntityTypes.CREEPER, StormheronTests.PREY);
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, StormheronTests.PREY.add(1, 0, 0));
        helper(helper, player);
        player.setLastHurtMob(creeper);
        // It walks, and a helper's ring goes with it to the end.
        helper.runAtTickTime(25, () -> creeper.snapTo(helper.absoluteVec(StormheronTests.PREY.add(0, 0, 1.5))));
        helper.runAtTickTime(50, () -> {
            helper.assertValueEqual(creeper.getMaxHealth() - creeper.getHealth(), 4.5F, "damage of a helper's bolt");
            helper.assertValueEqual(cow.getHealth(), cow.getMaxHealth(), "health of a harmless cow");
            helper.assertValueEqual(player.getHealth(), 20F, "health of the owner");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 200, skyAccess = true)
    public void helperUsesItsSpearUnderARoof(GameTestHelper helper) {
        Fixtures.floor(helper);
        StormheronTests.roof(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(-3, 0, 0));
        LivingEntity creeper = helper.spawnWithNoFreeWill(EntityTypes.CREEPER, StormheronTests.PREY.add(0, 0, 1.5));
        helper(helper, player);
        player.setLastHurtMob(creeper);
        helper.succeedWhen(() -> {
            helper.assertValueEqual(creeper.getMaxHealth() - creeper.getHealth(), 4.5F, "damage of a helper's spear");
            Fixtures.leave(player);
        });
    }

    /** Calls a level III heron out of a book. */
    private static void helper(GameTestHelper helper, ServerPlayer owner) {
        Stormheron heron = StormheronModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        heron.snapTo(helper.absoluteVec(StormheronTests.PERCH));
        ExtendedBeast.of(heron).startHelping(owner, 3, 600);
        helper.getLevel().addFreshEntity(heron);
    }

    // The powers

    @GameTest(maxTicks = 100)
    public void everyFourthHitDischargesAndJumps(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holding(helper, Items.IRON_SWORD);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, MIDDLE);
        LivingEntity near = helper.spawnWithNoFreeWill(EntityTypes.HUSK, MIDDLE.add(1, 0, 1));
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, MIDDLE.add(1, 0, -1));
        for (int hit = 1; hit <= 4; hit++) {
            float expected = hit == 4 ? 1 + 4.5F : 1;
            helper.runAtTickTime(hit * 20, () -> {
                float before = golem.getHealth();
                golem.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
                helper.assertValueEqual(before - golem.getHealth(), expected, "damage of a hit");
            });
        }
        helper.runAtTickTime(85, () -> {
            // Armour takes a little of it.
            helper.assertTrue(near.getHealth() < near.getMaxHealth(), "It should have jumped to the husk");
            helper.assertValueEqual(cow.getHealth(), cow.getMaxHealth(), "health of a harmless cow");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 90)
    public void arrowCallsABoltASecondLater(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holding(helper, Items.BOW);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, MIDDLE);
        shoot(helper, player, golem);
        float hit = golem.getHealth();
        helper.runAfterDelay(15, () -> helper.assertValueEqual(golem.getHealth(), hit, "health before the bolt"));
        helper.runAfterDelay(25, () -> helper.assertValueEqual(hit - golem.getHealth(), 5F, "damage of the bolt"));
        // Later, or the game would ignore a hit so soon after the last one.
        helper.runAfterDelay(45, () -> shoot(helper, player, golem));
        helper.runAfterDelay(75, () -> {
            helper.assertValueEqual(hit - golem.getHealth(), 6F, "damage with the second arrow, too soon for another bolt");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Hits it with an arrow for 1 damage, fired with what the player holds. */
    private static void shoot(GameTestHelper helper, ServerPlayer player, LivingEntity target) {
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), player.getMainHandItem());
        target.hurtServer(helper.getLevel(), player.damageSources().arrow(arrow, player), 1);
    }

    @GameTest(maxTicks = 100)
    public void guardShocksAndStuns(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holding(helper, Items.SHIELD);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, MIDDLE);
        BeastEntity beast = Fixtures.beast(helper, StormheronModule.TYPE, 3, MIDDLE.add(2, 0, 0));
        PowerEvents.onGuard(player, player.getMainHandItem(), golem);
        helper.assertValueEqual(golem.getMaxHealth() - golem.getHealth(), 3F, "damage of the shock");
        helper.assertTrue(golem.hasEffect(MobEffects.SLOWNESS), "It should be stunned");
        PowerEvents.onGuard(player, player.getMainHandItem(), golem);
        helper.assertValueEqual(golem.getMaxHealth() - golem.getHealth(), 3F, "damage while the shock rests");
        helper.runAfterDelay(61, () -> {
            helper.assertFalse(golem.hasEffect(MobEffects.SLOWNESS), "The stun should be over");
            PowerEvents.onGuard(player, player.getMainHandItem(), beast);
            helper.assertValueEqual(beast.getMaxHealth() - beast.getHealth(), 3F, "damage to a wild beast");
            helper.assertFalse(beast.hasEffect(MobEffects.SLOWNESS), "A wild beast can't be stunned");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void armourStopsRealLightningAndItsFire(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemSlot(EquipmentSlot.FEET, ExtendedFixtures.with(Items.IRON_BOOTS, StormheronModule.TYPE, 3));
        helper.onEachTick(player::doTick);
        helper.spawn(EntityTypes.LIGHTNING_BOLT, MIDDLE);
        helper.runAtTickTime(5, () -> helper.assertBlockPresent(Blocks.FIRE, Fixtures.middleBlock()));
        helper.runAtTickTime(70, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health after lightning and three seconds in its fire");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void armourHelpsAWaderLessThanASwimmer(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemSlot(EquipmentSlot.FEET, ExtendedFixtures.with(Items.IRON_BOOTS, StormheronModule.TYPE, 3));
        helper.setBlock(Fixtures.middleBlock(), Blocks.WATER);
        helper.onEachTick(() -> {
            // Nothing else ticks a player without a connection, and only a tick notices the water.
            player.doTick();
            player.setOnGround(helper.getTick() < 20);
        });
        // 15 % of 0.4 and of 0.8.
        helper.runAtTickTime(18, () -> assertWaterBonus(helper, player, 0.06));
        helper.runAtTickTime(38, () -> {
            assertWaterBonus(helper, player, 0.12);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    private static void assertWaterBonus(GameTestHelper helper, ServerPlayer player, double expected) {
        double bonus = player.getAttributeValue(Attributes.WATER_MOVEMENT_EFFICIENCY);
        helper.assertTrue(Math.abs(bonus - expected) < 0.001, "The bonus in water should be " + expected + ", not " + bonus);
    }
    @GameTest(maxTicks = 40)
    public void sneakingWhileGlidingBeatsTheWingsOnce(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemSlot(EquipmentSlot.CHEST, ExtendedFixtures.with(Items.ELYTRA, StormheronModule.TYPE, 3));
        // Better boots must not take the wing beat away from the elytra.
        player.setItemSlot(EquipmentSlot.FEET, ExtendedFixtures.with(Items.IRON_BOOTS, StormheronModule.TYPE, 5));
        double[] fastest = {0};
        helper.onEachTick(() -> {
            player.startFallFlying();
            fastest[0] = Math.max(fastest[0], player.getDeltaMovement().length());
        });
        helper.runAtTickTime(10, () -> {
            helper.assertTrue(fastest[0] < 0.3, "It must not push without sneaking");
            player.setShiftKeyDown(true);
        });
        helper.runAtTickTime(15, () -> {
            helper.assertTrue(Math.abs(fastest[0] - 0.6) < 0.15, "Speed of the wing beat: " + fastest[0]);
            player.setDeltaMovement(Vec3.ZERO);
            fastest[0] = 0;
        });
        helper.runAtTickTime(30, () -> {
            helper.assertTrue(fastest[0] < 0.3, "It must rest after a wing beat");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** A player with a level III Storm Heron in this item. */
    private static ServerPlayer holding(GameTestHelper helper, Item item) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(-1.5, 0, 0));
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(item, StormheronModule.TYPE, 3));
        return player;
    }
}
