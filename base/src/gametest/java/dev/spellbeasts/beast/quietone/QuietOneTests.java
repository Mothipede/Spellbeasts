package dev.spellbeasts.beast.quietone;

import dev.spellbeasts.beast.BossChecks;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The Quiet One out of its arena. What it does there is tested with Extended. */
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
    public void whoTurnsRoundInTimeCatchesIt(GameTestHelper helper) {
        QuietOne beast = onAField(helper);
        ServerPlayer player = player(helper, beast, true);
        Poses.attack(beast, QuietOne.KISS);
        helper.runAtTickTime(18, () -> {
            Vec3 away = player.position().subtract(beast.position());
            helper.assertTrue(away.dot(Vec3.directionFromRotation(0, player.getYHeadRot())) > 0, "It should hang behind them");
            helper.assertFalse(beast.isOpen(), "Nobody has looked yet");
            turn(player, beast, true);
        });
        helper.runAtTickTime(22, () -> {
            helper.assertTrue(beast.isOpen(), "It should have fallen");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = GROUND, maxTicks = 80, skyAccess = true)
    public void whoDoesNotGetsKissed(GameTestHelper helper) {
        QuietOne beast = onAField(helper);
        ServerPlayer player = player(helper, beast, true);
        Poses.attack(beast, QuietOne.KISS);
        helper.runAtTickTime(32, () -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth() && !beast.isOpen(), "It should have hit them");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = GROUND, maxTicks = 80, skyAccess = true)
    public void itsEyesHurtWhoLooksIntoThem(GameTestHelper helper) {
        looksIntoItsEyes(helper, true);
    }

    @GameTest(structure = GROUND, maxTicks = 80, skyAccess = true)
    public void whoLooksAwayIsSafeFromItsEyes(GameTestHelper helper) {
        looksIntoItsEyes(helper, false);
    }

    private static void looksIntoItsEyes(GameTestHelper helper, boolean looks) {
        QuietOne beast = onAField(helper);
        ServerPlayer player = player(helper, beast, looks);
        Poses.attack(beast, QuietOne.STARE);
        helper.runAtTickTime(50, () -> {
            helper.assertValueEqual(player.getHealth() < player.getMaxHealth(), looks, "whether they are hurt");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = GROUND, maxTicks = 5000, skyAccess = true)
    public void itUsesAllItsAttacks(GameTestHelper helper) {
        BossChecks.usesAllItsAttacks(helper, QuietOneModule.TYPE, PLACE);
    }
}
