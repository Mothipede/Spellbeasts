package dev.spellbeasts.beast.cinder;

import dev.spellbeasts.beast.BossChecks;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Old Cinder out of its arena. What it does there is tested with Extended. */
public final class CinderTests {
    private static final String GROUND = "spellbeasts_test:running_ground";
    private static final Vec3 PLACE = new Vec3(22, 2, 16);

    private static Cinder onAField(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, 43, 1, 43).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        Cinder beast = helper.spawn(CinderModule.TYPE.entity(), PLACE);
        beast.removeFreeWill();
        return beast;
    }

    @GameTest(structure = GROUND, maxTicks = 60, skyAccess = true)
    public void aHandOnItsChainStopsItsLeap(GameTestHelper helper) {
        Cinder beast = onAField(helper);
        ServerPlayer player = Fixtures.player(helper, PLACE.add(0, 0, 3));
        beast.setTarget(player);
        helper.assertFalse(player.interactOn(beast, InteractionHand.MAIN_HAND, Vec3.ZERO).consumesAction(), "It isn't crouching");
        Poses.attack(beast, Cinder.LUNGE);
        helper.runAtTickTime(12, () -> {
            helper.assertTrue(player.interactOn(beast, InteractionHand.MAIN_HAND, Vec3.ZERO).consumesAction() && beast.isOpen(), "It should be open");
            helper.assertTrue(beast.currentAttack() == null, "It should have stopped");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = GROUND, maxTicks = 300, skyAccess = true)
    public void itsRunLeavesARingOfFire(GameTestHelper helper) {
        Cinder beast = onAField(helper);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, PLACE.add(0, 0, 5));
        beast.setTarget(golem);
        Poses.attack(beast, Cinder.WILDFIRE);
        helper.runAtTickTime(66, () -> helper.assertTrue(golem.getHealth() == golem.getMaxHealth() && beast.hasFire(), "It should still run round"));
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(golem.getHealth() < golem.getMaxHealth(), "It should have gone through the middle");
            double far = beast.distanceTo(golem);
            helper.assertTrue(far > 3 && far < 9, "It should have come out on the other side, not " + far + " away");
        });
        helper.runAtTickTime(100 + Cinder.FIRE_FOR, () -> {
            helper.assertFalse(beast.hasFire(), "The fire should be out");
            helper.succeed();
        });
    }

    @GameTest(structure = GROUND, maxTicks = 5000, skyAccess = true)
    public void itUsesAllItsAttacks(GameTestHelper helper) {
        BossChecks.usesAllItsAttacks(helper, CinderModule.TYPE, new Vec3(22, 2, 22));
    }
}
