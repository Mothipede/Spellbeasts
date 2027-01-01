package dev.spellbeasts.beast.quietone;

import dev.spellbeasts.beast.BossChecks;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Quiet One out of its arena. What it does there is tested with Extended. */
public final class QuietOneTests {
    private static final String GROUND = "spellbeasts_test:running_ground";
    private static final Vec3 PLACE = new Vec3(22, 2, 16);

    private static QuietOne onAField(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, 43, 1, 43).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        QuietOne beast = helper.spawn(QuietOneModule.TYPE.entity(), PLACE);
        beast.removeFreeWill();
        return beast;
    }

    /** A player beside its way, who looks away from it or at it. */
    private static ServerPlayer player(GameTestHelper helper, QuietOne beast, boolean looks) {
        ServerPlayer player = Fixtures.player(helper, PLACE.add(0, 0, 5));
        turn(player, beast, looks);
        beast.setTarget(player);
        return player;
    }

    private static void turn(ServerPlayer player, QuietOne beast, boolean looks) {
        Vec3 to = beast.position().subtract(player.position());
        float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)) + (looks ? 0 : 180);
        player.snapTo(player.getX(), player.getY(), player.getZ(), yaw, 0);
        player.setYHeadRot(yaw);
    }

    @GameTest(structure = GROUND, maxTicks = 80, skyAccess = true)
    public void whoeverStaysGetsKissed(GameTestHelper helper) {
        QuietOne beast = onAField(helper);
        ServerPlayer player = player(helper, beast, true);
        Poses.attack(beast, QuietOne.KISS);
        helper.runAtTickTime(32, () -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "It should have hit them");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = GROUND, maxTicks = 290, skyAccess = true)
    public void itsEyesHitWhoStandsStill(GameTestHelper helper) {
        shotAt(helper, false);
    }

    @GameTest(structure = GROUND, maxTicks = 290, skyAccess = true)
    public void whoKeepsWalkingIsSafeFromItsEyes(GameTestHelper helper) {
        shotAt(helper, true);
    }

    @GameTest(structure = GROUND, maxTicks = 290, skyAccess = true)
    public void itHealsWhileItsEyesShoot(GameTestHelper helper) {
        QuietOne beast = onAField(helper);
        ServerPlayer player = player(helper, beast, true);
        beast.setHealth(50);
        Poses.attack(beast, QuietOne.STARE);
        helper.runAtTickTime(QuietOne.STARE.length(), () -> {
            float share = (beast.getHealth() - 50) / beast.getMaxHealth();
            helper.assertTrue(share > 0.03F && share < 0.05F, "It should have got a twenty-fifth of its health back, but got " + share);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    private static void shotAt(GameTestHelper helper, boolean keepsWalking) {
        QuietOne beast = onAField(helper);
        ServerPlayer player = player(helper, beast, true);
        Poses.attack(beast, QuietOne.STARE);
        Vec3 from = player.position();
        helper.onEachTick(() -> {
            if (keepsWalking) {
                // In a wide circle, no faster than a player walks.
                player.snapTo(from.add(Vec3.directionFromRotation(0, 0.21F / 6 * Mth.RAD_TO_DEG * helper.getTick()).scale(6)));
            }
        });
        helper.runAtTickTime(70, () -> helper.assertValueEqual(player.isOnFire(), !keepsWalking, "whether they burn"));
        helper.runAtTickTime(QuietOne.STARE.length(), () -> {
            helper.assertValueEqual(player.getHealth() < player.getMaxHealth(), !keepsWalking, "whether they are hurt");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = GROUND, maxTicks = 5000, skyAccess = true)
    public void itUsesAllItsAttacks(GameTestHelper helper) {
        BossChecks.usesAllItsAttacks(helper, QuietOneModule.TYPE, new Vec3(22, 2, 22));
    }
}
