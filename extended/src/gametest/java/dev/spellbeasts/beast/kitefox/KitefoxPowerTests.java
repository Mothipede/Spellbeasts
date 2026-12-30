package dev.spellbeasts.beast.kitefox;

import dev.spellbeasts.power.PowerEvents;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.test.ExtendedFixtures;
import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What the Kitefox does in items, with its numbers and limits. */
public final class KitefoxPowerTests {
    private static final String ARENA = "spellbeasts_test:arena";

    // Weapons

    @GameTest
    public void aCriticalHitThrowsYouUpAgainUnlessYouSneak(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.IRON_SWORD, KitefoxModule.TYPE, 3));
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, MIDDLE.add(1.5, 0, 0));
        critical(player, golem);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(Math.abs(player.getDeltaMovement().y - Targets.speedUp(player, 2)) < 0.01, "It should throw 2 blocks up");
            helper.assertTrue(player.isIgnoringFallDamageFromCurrentImpulse(), "The fall back shouldn't hurt");
            player.setDeltaMovement(Vec3.ZERO);
            player.setShiftKeyDown(true);
            critical(player, golem);
        });
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(player.getDeltaMovement().y < 0.1, "Not while sneaking");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void aShotBlowsTheTargetBack(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, 23, 1, 23).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 12));
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(8, 2, 12));
        Vec3 before = husk.position();
        ItemStack bow = ExtendedFixtures.with(Items.BOW, KitefoxModule.TYPE, 3);
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), bow);
        Projectile.spawnProjectile(arrow, helper.getLevel(), new ItemStack(Items.ARROW), shot -> {
            shot.snapTo(helper.absoluteVec(new Vec3(6, 3, 12)));
            shot.setDeltaMovement(1, 0, 0);
        });
        helper.runAfterDelay(40, () -> {
            Vec3 way = husk.position().subtract(before);
            helper.assertTrue(way.horizontalDistance() > 3.5 && way.horizontalDistance() < 6.5, "Level III should be about 5 blocks, not " + way);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // Tools

    @GameTest
    public void toolsDigOffTheGround(GameTestHelper helper) {
        float[] speed = {0.4F, 0.55F, 0.7F, 0.85F, 1, 1.15F, 1.4F};
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        for (int level = 1; level <= 7; level++) {
            player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.IRON_PICKAXE, KitefoxModule.TYPE, level));
            helper.assertTrue(Math.abs(partLeftInTheAir(player) - speed[level - 1]) < 0.01F,
                    "At level " + level + " it is " + partLeftInTheAir(player));
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        helper.assertTrue(Math.abs(partLeftInTheAir(player) - 0.2F) < 0.01F, "An ordinary one stays as it was");
        Fixtures.leave(player);
        helper.succeed();
    }

    private static float partLeftInTheAir(ServerPlayer player) {
        player.setOnGround(true);
        float onTheGround = player.getDestroySpeed(Blocks.STONE.defaultBlockState());
        player.setOnGround(false);
        return player.getDestroySpeed(Blocks.STONE.defaultBlockState()) / onTheGround;
    }

    // Guard

    @GameTest(maxTicks = 60)
    public void guardThrowsStraightUpOnceInFourSeconds(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1, 2, 1));
        ItemStack shield = ExtendedFixtures.with(Items.SHIELD, KitefoxModule.TYPE, 3);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, MIDDLE);
        LivingEntity second = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(6, 2, 6));
        PowerEvents.onGuard(player, shield, husk);
        PowerEvents.onGuard(player, shield, second);
        helper.assertTrue(second.getDeltaMovement().y <= 0, "The second comes too soon");
        double floor = husk.getY();
        double[] highest = {0};
        helper.onEachTick(() -> highest[0] = Math.max(highest[0], husk.getY() - floor));
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(highest[0] > 3.8 && highest[0] < 5.2, "Level III should be about 5 blocks, not " + highest[0]);
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "The fall should hurt it");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // Armour

    @GameTest(maxTicks = 100)
    public void armourTurnsAShotAsideNowAndThen(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemSlot(EquipmentSlot.CHEST, ExtendedFixtures.with(Items.LEATHER_CHESTPLATE, KitefoxModule.TYPE, 7));
        Arrow arrow = new Arrow(helper.getLevel(), 0, 0, 0, new ItemStack(Items.ARROW), null);
        DamageSource shot = player.damageSources().arrow(arrow, null);
        helper.assertTrue(damageOf(player, shot) == 0, "The first shot should miss");
        helper.assertTrue(damageOf(player, shot) > 0, "The second comes too soon");
        // Level VII: 3 seconds.
        helper.runAfterDelay(50, () -> helper.assertTrue(damageOf(player, shot) > 0, "Still too soon"));
        helper.runAfterDelay(62, () -> {
            helper.assertTrue(damageOf(player, shot) == 0, "Another one should miss now");
            helper.assertTrue(damageOf(player, player.damageSources().fall()) == 10, "Only boots soften a fall");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void bootsAreFeatherFalling(GameTestHelper helper) {
        float[] less = {0.24F, 0.36F, 0.48F, 0.55F, 0.62F, 0.7F, 0.8F};
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        for (int level = 1; level <= 7; level++) {
            player.setItemSlot(EquipmentSlot.FEET, ExtendedFixtures.with(Items.LEATHER_BOOTS, KitefoxModule.TYPE, level));
            float hurt = damageOf(player, player.damageSources().fall());
            helper.assertTrue(Math.abs(hurt - 10 * (1 - less[level - 1])) < 0.01F, "At level " + level + " a fall of 10 does " + hurt);
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    // Helpers

    /** What 10 damage of this kind does to the player. */
    private static float damageOf(ServerPlayer player, DamageSource source) {
        player.damageCooldownTime = 0;
        player.setHealth(player.getMaxHealth());
        player.hurtServer(player.level(), source, 10);
        return player.getMaxHealth() - player.getHealth();
    }

    /** A blow at the end of a jump. */
    private static void critical(ServerPlayer player, LivingEntity victim) {
        // Long enough for a full swing.
        Fixtures.tick(player, 20);
        player.fallDistance = 0.5;
        player.setOnGround(false);
        victim.damageCooldownTime = 0;
        player.attack(victim);
    }
}
