package dev.spellbeasts.beast.rattlequill;

import dev.spellbeasts.power.PowerEvents;
import dev.spellbeasts.test.ExtendedFixtures;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What the Rattlequill does in items, with its numbers and limits. */
public final class RattlequillPowerTests {

    /** At level III a quarter of the damage, and three others at most. */
    @GameTest
    public void aBlowPricksTheOthersAround(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.IRON_SWORD, RattlequillModule.TYPE, 3));
        LivingEntity target = skeleton(helper, MIDDLE);
        List<LivingEntity> others = Stream.of(new Vec3(1, 0, 0), new Vec3(-1, 0, 0), new Vec3(0, 0, 1), new Vec3(0, 0, -1))
                .map(beside -> skeleton(helper, MIDDLE.add(beside))).toList();
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, MIDDLE.add(1, 0, 1));
        target.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 8);
        List<Float> lost = others.stream().map(RattlequillPowerTests::lost).filter(health -> health > 0).toList();
        helper.assertValueEqual(lost, List.of(2F, 2F, 2F), "what the others lost");
        helper.assertValueEqual(lost(target), 8F, "what the target lost");
        helper.assertValueEqual(lost(cow), 0F, "what the cow lost");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** The same numbers as for a blow, but an arrow has its own damage. */
    @GameTest(maxTicks = 40)
    public void aShotPricksTheOthersAround(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 1));
        LivingEntity target = skeleton(helper, new Vec3(4, 2, 5));
        LivingEntity other = skeleton(helper, new Vec3(5.5, 2, 5));
        ItemStack bow = ExtendedFixtures.with(Items.BOW, RattlequillModule.TYPE, 3);
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), bow);
        Projectile.spawnProjectile(arrow, helper.getLevel(), new ItemStack(Items.ARROW), shot -> {
            shot.snapTo(player.position().add(0, 1.2, 0));
            shot.setDeltaMovement(target.position().subtract(player.position()).normalize().scale(2));
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(lost(target) > 0, "The arrow hasn't hit yet");
            assertNear(helper, lost(other), lost(target) / 4, "what the other lost");
            Fixtures.leave(player);
        });
    }
    @GameTest(maxTicks = 60)
    public void toolsReachFurtherInTheMainHand(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        double usual = player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE);
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.IRON_PICKAXE, RattlequillModule.TYPE, 3));
        helper.runAfterDelay(15, () -> {
            helper.assertValueEqual(player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE), usual + 1, "reach with the pickaxe");
            player.setItemInHand(InteractionHand.OFF_HAND, player.getMainHandItem());
            player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.IRON_SWORD, RattlequillModule.TYPE, 3));
        });
        helper.runAfterDelay(35, () -> {
            helper.assertValueEqual(player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE), usual, "reach with a sword");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** The player looks along z. */
    @GameTest
    public void theShieldPricksEverythingInFrontOfIt(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Vec3 ahead = Vec3.directionFromRotation(0, player.getYRot());
        LivingEntity blocked = skeleton(helper, MIDDLE);
        blocked.snapTo(player.position().add(ahead));
        LivingEntity other = skeleton(helper, MIDDLE);
        other.snapTo(player.position().add(ahead.scale(3)));
        LivingEntity behind = skeleton(helper, MIDDLE);
        behind.snapTo(player.position().subtract(ahead.scale(2)));
        ItemStack shield = ExtendedFixtures.with(Items.SHIELD, RattlequillModule.TYPE, 3);
        PowerEvents.onGuard(player, shield, blocked);
        blocked.damageCooldownTime = 0;
        PowerEvents.onGuard(player, shield, blocked);
        helper.assertValueEqual(lost(blocked), 2.5F, "what the blocked one lost, only once in 3 s");
        helper.assertValueEqual(lost(other), 2.5F, "what the one behind it lost");
        helper.assertValueEqual(lost(behind), 0F, "what the one at the player's back lost");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void armourPricksWhoeverHitsByHand(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemSlot(EquipmentSlot.HEAD, ExtendedFixtures.with(Items.LEATHER_HELMET, RattlequillModule.TYPE, 3));
        LivingEntity archer = skeleton(helper, MIDDLE);
        LivingEntity fighter = skeleton(helper, MIDDLE);
        hurtBy(player, shotBy(helper, archer));
        hurtBy(player, player.damageSources().mobAttack(fighter));
        fighter.damageCooldownTime = 0;
        hurtBy(player, player.damageSources().mobAttack(fighter));
        helper.assertValueEqual(lost(archer), 0F, "what the archer lost");
        helper.assertValueEqual(lost(fighter), 2F, "what the fighter lost, only once in a second");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** An elytra protects from nothing by itself. */
    @GameTest(environment = "spellbeasts_test:normal")
    public void theChestplateStopsArrowsAndOtherPiecesDoNot(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        LivingEntity archer = skeleton(helper, MIDDLE);
        player.setItemSlot(EquipmentSlot.CHEST, ExtendedFixtures.with(Items.ELYTRA, RattlequillModule.TYPE, 3));
        assertNear(helper, hurtBy(player, shotBy(helper, archer)), 8, "an arrow with a beast in the elytra");
        assertNear(helper, hurtBy(player, player.damageSources().mobAttack(archer)), 10, "a blow with a beast in the elytra");
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.LEATHER_LEGGINGS));
        float usual = hurtBy(player, shotBy(helper, archer));
        player.setItemSlot(EquipmentSlot.LEGS, ExtendedFixtures.with(Items.LEATHER_LEGGINGS, RattlequillModule.TYPE, 3));
        assertNear(helper, hurtBy(player, shotBy(helper, archer)), usual, "an arrow with a beast in the leggings");
        Fixtures.leave(player);
        helper.succeed();
    }
    // Helpers

    /** Has no armour of its own, unlike a zombie. Without the effect it would sometimes burn in the sun and lose more than the quills take. */
    private static LivingEntity skeleton(GameTestHelper helper, Vec3 at) {
        LivingEntity skeleton = helper.spawnWithNoFreeWill(EntityTypes.SKELETON, at);
        skeleton.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, MobEffectInstance.INFINITE_DURATION));
        return skeleton;
    }

    private static float lost(LivingEntity creature) {
        return creature.getMaxHealth() - creature.getHealth();
    }

    private static DamageSource shotBy(GameTestHelper helper, LivingEntity archer) {
        return archer.damageSources().arrow(new Arrow(EntityTypes.ARROW, helper.getLevel()), archer);
    }

    /** What a blow for 10 takes from the player. */
    private static float hurtBy(ServerPlayer player, DamageSource source) {
        player.setHealth(20);
        player.damageCooldownTime = 0;
        player.hurtServer(player.level(), source, 10);
        return 20 - player.getHealth();
    }

    private static void assertNear(GameTestHelper helper, float actual, float expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < 0.01F, what + ": " + actual + " and not " + expected);
    }
}
