package dev.spellbeasts.beast.nineblades;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.test.Fixtures;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Nine Swords out of its arena. What it shares with the one of Extended is tested there. */
public final class NineBladesTests {
    private static final String GROUND = "spellbeasts_test:running_ground";
    private static final Vec3 BULL = new Vec3(22, 2, 16);

    private static void field(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, 43, 1, 43).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
    }

    @GameTest(structure = GROUND, maxTicks = 200, skyAccess = true)
    public void aPulledBladeOpensItAndLiesOnTheGround(GameTestHelper helper) {
        field(helper);
        ServerPlayer player = Fixtures.player(helper, BULL.add(2, 0, 0));
        NineBlades bull = helper.spawn(NineBladesModule.TYPE.entity(), BULL);
        bull.removeFreeWill();
        helper.assertFalse(player.interactOn(bull, InteractionHand.MAIN_HAND, Vec3.ZERO).consumesAction(), "Nothing is loose yet");
        bull.loosen(NineBlades.LEFT);
        helper.assertTrue(player.interactOn(bull, InteractionHand.MAIN_HAND, Vec3.ZERO).consumesAction() && bull.isOpen(), "It should be open");
        helper.runAtTickTime(20, () -> {
            OldBlade blade = bull.bladesInTheGround().getFirst();
            helper.assertTrue(blade.pose() == OldBlade.Pose.STUCK, "It should have landed");
            helper.assertValueEqual(blade.getBlockY(), helper.absolutePos(new BlockPos(0, 2, 0)).getY(), "height of the blade");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = GROUND, maxTicks = 100, skyAccess = true)
    public void theGallopEndsAtAWall(GameTestHelper helper) {
        field(helper);
        BlockPos.betweenClosed(16, 2, 26, 28, 5, 26).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, BULL.add(0, 0, 6));
        NineBlades bull = helper.spawn(NineBladesModule.TYPE.entity(), BULL);
        bull.removeFreeWill();
        bull.setTarget(golem);
        Poses.attack(bull, NineBlades.GALLOP);
        helper.runAtTickTime(55, () -> {
            helper.assertTrue(golem.getHealth() < golem.getMaxHealth(), "It should have run over its prey");
            double z = helper.relativeVec(bull.position()).z;
            helper.assertTrue(z > 20 && z < 25.2, "It should stand in front of the wall, not at " + z);
            helper.succeed();
        });
    }

    /** With somebody who pulls every blade, it does all it can. */
    @GameTest(structure = GROUND, maxTicks = 3000, skyAccess = true)
    public void itUsesAllItsAttacks(GameTestHelper helper) {
        field(helper);
        ServerPlayer player = Fixtures.player(helper, BULL.add(0, 0, 4));
        NineBlades bull = helper.spawn(NineBladesModule.TYPE.entity(), BULL);
        bull.setBeastLevel(3);
        Set<Attack> seen = new HashSet<>();
        RandomSource random = RandomSource.create(3);
        helper.onEachTick(() -> {
            player.setHealth(20);
            bull.setTarget(player);
            if (bull.getHealth() > bull.getMaxHealth() * 0.7) {
                bull.setHealth(bull.getMaxHealth() * 0.7F);
            }
            // Before each attack it is beside it, or further off, or in front of it.
            if (bull.currentAttack() == null) {
                // Back to the middle, so that it doesn't reach the tests next to this one.
                bull.snapTo(helper.absoluteVec(new Vec3(22, 2, 22)));
                int turn = !seen.contains(NineBlades.HORN_HIGH) ? 0 : seen.contains(NineBlades.WALLOW_LEFT) ? 90 : -90;
                Vec3 side = Vec3.directionFromRotation(0, bull.yBodyRot + turn).scale(random.nextInt(3) > 0 ? 2.5 : 9);
                player.snapTo(bull.position().add(side));
            }
            if (IntStream.range(0, BladeCarrier.BLADES).anyMatch(bull::isLoose) && bull.distanceTo(player) < 4) {
                player.interactOn(bull, InteractionHand.MAIN_HAND, Vec3.ZERO);
            }
            if (bull.currentAttack() != null) {
                seen.add(bull.currentAttack());
            }
        });
        helper.succeedWhen(() -> {
            List<String> missing = NineBladesModule.TYPE.attacks().stream().filter(attack -> !seen.contains(attack)).map(Attack::name).toList();
            helper.assertTrue(missing.isEmpty(), "Not yet: " + missing);
            Fixtures.leave(player);
        });
    }
}
