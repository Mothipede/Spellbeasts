package dev.spellbeasts.beast.gravemare;

import dev.spellbeasts.power.PowerEvents;
import dev.spellbeasts.test.ExtendedFixtures;
import dev.spellbeasts.test.Fixtures;
import dev.spellbeasts.test.Legs;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What the Gravemare does in items, with its numbers and limits. */
public final class GravemarePowerTests {

    @GameTest
    public void weaponsSmiteOnlyTheUndead(GameTestHelper helper) {
        float[] more = {2.5F, 4, 6, 8, 10, 12.5F, 16};
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        for (int level = 1; level <= 7; level++) {
            player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.IRON_SWORD, GravemareModule.TYPE, level));
            // Without armour of its own, unlike a zombie.
            LivingEntity skeleton = helper.spawnWithNoFreeWill(EntityTypes.SKELETON, MIDDLE);
            helper.assertTrue(Math.abs(lostTo(player, skeleton) - 1 - more[level - 1]) < 0.01F, "Wrong damage at level " + level);
            skeleton.discard();
        }
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, MIDDLE);
        helper.assertTrue(Math.abs(lostTo(player, golem) - 1) < 0.01F, "It should do nothing to the living");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** At level III through two, so the third is the last. */
    @GameTest(maxTicks = 60)
    public void arrowsFlyThroughCreatures(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 0.5));
        LivingEntity[] row = new LivingEntity[4];
        for (int i = 0; i < row.length; i++) {
            row[i] = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new Vec3(4, 2, 2 + 1.5 * i));
        }
        ItemStack bow = ExtendedFixtures.with(Items.BOW, GravemareModule.TYPE, 3);
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), bow);
        Projectile.spawnProjectile(arrow, helper.getLevel(), new ItemStack(Items.ARROW), shot -> {
            shot.snapTo(player.position().add(0, 1.4, 0));
            shot.setDeltaMovement(row[3].position().subtract(player.position()).multiply(1, 0, 1).normalize().scale(3));
        });
        helper.runAfterDelay(20, () -> {
            for (int i = 0; i < row.length; i++) {
                helper.assertValueEqual(row[i].getHealth() < row[i].getMaxHealth(), i < 3, "number " + (i + 1) + " was hit");
            }
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void miningShowsTheUndeadNearby(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.IRON_PICKAXE, GravemareModule.TYPE, 3));
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(1, 2, 1));
        LivingEntity creeper = helper.spawnWithNoFreeWill(EntityTypes.CREEPER, new Vec3(6, 2, 1));
        BlockPos stone = new BlockPos(4, 1, 6);
        helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(stone)), "It should break");
        helper.assertTrue(husk.hasEffect(MobEffects.GLOWING), "The husk should glow");
        helper.assertFalse(creeper.hasEffect(MobEffects.GLOWING), "A creeper isn't dead");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void theShieldTakesStrengthButNotFromBeasts(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack shield = ExtendedFixtures.with(Items.SHIELD, GravemareModule.TYPE, 3);
        LivingEntity beast = Fixtures.beast(helper, GravemareModule.TYPE, 3, MIDDLE);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, MIDDLE);
        LivingEntity second = helper.spawnWithNoFreeWill(EntityTypes.HUSK, MIDDLE);
        for (LivingEntity creature : new LivingEntity[] {beast, husk, second}) {
            PowerEvents.onGuard(player, shield, creature);
        }
        helper.assertFalse(beast.hasEffect(MobEffects.WEAKNESS), "Beasts can't be weakened");
        helper.assertValueEqual(husk.getEffect(MobEffects.WEAKNESS).getDuration(), 60, "ticks of weakness");
        helper.assertFalse(second.hasEffect(MobEffects.WEAKNESS), "The second comes too soon");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void armourKeepsOffTheUndead(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, MIDDLE);
        LivingEntity spider = helper.spawnWithNoFreeWill(EntityTypes.SPIDER, MIDDLE);
        float fromHusk = hurtBy(player, husk);
        float fromSpider = hurtBy(player, spider);
        // An elytra protects from nothing by itself.
        player.setItemSlot(EquipmentSlot.CHEST, ExtendedFixtures.with(Items.ELYTRA, GravemareModule.TYPE, 3));
        helper.assertTrue(Math.abs(hurtBy(player, husk) - fromHusk * 0.88F) < 0.01F, "12 % less from a husk");
        helper.assertValueEqual(hurtBy(player, spider), fromSpider, "damage from a spider");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Only in boots, only on soul sand and soul soil. */
    @GameTest(maxTicks = 80)
    public void bootsRunOnSoulSand(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        double usual = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        player.setItemSlot(EquipmentSlot.FEET, ExtendedFixtures.with(Items.LEATHER_BOOTS, GravemareModule.TYPE, 3));
        ground(helper, Blocks.SOUL_SAND);
        helper.runAfterDelay(15, () -> {
            assertSpeed(helper, player, usual * 1.4);
            helper.assertValueEqual(player.getAttributeValue(Attributes.MOVEMENT_EFFICIENCY), 1.0, "how little the sand holds");
            ground(helper, Blocks.STONE);
        });
        helper.runAfterDelay(30, () -> {
            assertSpeed(helper, player, usual);
            ground(helper, Blocks.SOUL_SOIL);
            player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.HEAD, ExtendedFixtures.with(Items.LEATHER_HELMET, GravemareModule.TYPE, 3));
        });
        helper.runAfterDelay(45, () -> {
            assertSpeed(helper, player, usual);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Armour is asked every 10 ticks, and a jump takes 12. */
    @GameTest(maxTicks = 100)
    public void jumpsOnSoulSandKeepTheSpeed(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Legs legs = new Legs(player);
        double usual = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        player.setItemSlot(EquipmentSlot.FEET, ExtendedFixtures.with(Items.LEATHER_BOOTS, GravemareModule.TYPE, 3));
        ground(helper, Blocks.SOUL_SOIL);
        helper.onEachTick(() -> {
            // Jumps again and again, also when the ground has become stone.
            legs.walkTo(player.position(), 0, helper.getTick() > 15);
            player.setOnGround(legs.isStanding());
            if (helper.getTick() > 15 && helper.getTick() < 60) {
                assertSpeed(helper, player, usual * 1.4);
            } else if (helper.getTick() == 60) {
                ground(helper, Blocks.STONE);
            } else if (helper.getTick() >= 75 && helper.getTick() < 95) {
                assertSpeed(helper, player, usual);
            } else if (helper.getTick() == 95) {
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    // Helpers

    private static void ground(GameTestHelper helper, Block block) {
        BlockPos.betweenClosed(3, 1, 3, 5, 1, 5).forEach(pos -> helper.setBlock(pos, block));
    }

    private static void assertSpeed(GameTestHelper helper, ServerPlayer player, double expected) {
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.assertTrue(Math.abs(speed - expected) < 0.0001, "Speed " + speed + " and not " + expected);
    }

    /** What one fully charged blow for 1 takes from the victim. */
    private static float lostTo(ServerPlayer player, LivingEntity victim) {
        float before = victim.getHealth();
        victim.damageCooldownTime = 0;
        victim.hurtServer(player.level(), player.damageSources().playerAttack(player), 1);
        return before - victim.getHealth();
    }

    /** What a blow for 10 from this creature takes from the player. */
    private static float hurtBy(ServerPlayer player, LivingEntity attacker) {
        player.setHealth(20);
        player.damageCooldownTime = 0;
        player.hurtServer(player.level(), player.damageSources().mobAttack(attacker), 10);
        return 20 - player.getHealth();
    }
}
