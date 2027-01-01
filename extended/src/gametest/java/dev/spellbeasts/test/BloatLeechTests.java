package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.bloatleech.BloatLeech;
import dev.spellbeasts.beast.bloatleech.BloatLeechModule;
import dev.spellbeasts.curse.Affliction;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Arena.CENTRE;

/** The Coffin Leech's fight and its curse, as {@code docs/FIGHTS.md} describes them. */
public final class BloatLeechTests {
    private static final Attack LATCH = Arena.attack(BloatLeechModule.TYPE, "latch");
    private static final Attack DRINK = Arena.attack(BloatLeechModule.TYPE, "drink");
    private static final Attack BURST = Arena.attack(BloatLeechModule.TYPE, "burst");
    private static final Attack SLAM = Arena.attack(BloatLeechModule.TYPE, "slam");

    /** It lands on the back, and what it drinks there heals it. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 220)
    public void latchesOnAndDrinks(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        BloatLeech leech = Arena.hunter(helper, BloatLeechModule.TYPE, player, CENTRE.add(0, 0, -6));
        leech.setHealth(leech.getMaxHealth() / 2);
        float before = leech.getHealth();
        Poses.attack(leech, LATCH);
        // The curse takes two hearts, so they never have all of them.
        player.setHealth(14);
        int[] gulps = {0};
        helper.onEachTick(() -> {
            if (player.getHealth() < 14) {
                gulps[0]++;
                player.setHealth(14);
                // The game protects whoever was just hurt, and this player's own clock doesn't run.
                player.damageCooldownTime = 0;
            }
        });
        helper.runAfterDelay(LATCH.windUp() + LATCH.active() + 2, () -> helper.assertTrue(leech.host() == player, "It should be on the back"));
        helper.runAfterDelay(LATCH.length() + DRINK.length() + 10, () -> {
            helper.assertValueEqual(gulps[0], 7, "hits: the leap and six gulps");
            helper.assertTrue(leech.getHealth() > before + 20, "Drinking should heal it, but it has " + leech.getHealth() + " after " + before);
            helper.assertTrue(player.hasEffect(Affliction.GONE_CAT.effect()), "It should leave its curse");
            helper.assertValueEqual(player.getMaxHealth(), 16F, "most health with thin blood");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Whoever jumps against a wall squeezes it. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 120)
    public void isCrushedAgainstAWall(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        BloatLeech leech = Arena.hunter(helper, BloatLeechModule.TYPE, player, CENTRE.add(0, 0, -6));
        Poses.attack(leech, LATCH);
        int held = LATCH.windUp() + LATCH.active() + 12;
        helper.runAfterDelay(held, () -> {
            helper.assertTrue(leech.host() == player, "It should be on the back");
            player.horizontalCollision = true;
            player.setOnGround(true);
        });
        helper.runAfterDelay(held + 3, () -> {
            helper.assertTrue(leech.host() == player, "Leaning against a wall is not enough");
            player.setOnGround(false);
        });
        helper.runAfterDelay(held + 6, () -> {
            helper.assertTrue(leech.host() == null && leech.isOpen() && Fixtures.trickWorked(leech), "It should be crushed");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Drops of blood fly to all sides, and there is room between two of them. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void burstLeavesGaps(GameTestHelper helper) {
        ServerPlayer before = Arena.enter(helper);
        Vec3 middle = CENTRE.add(0, 0, -5);
        ServerPlayer behind = Fixtures.player(helper, middle.add(0, 0, -5));
        ServerPlayer inTheGap = Fixtures.player(helper, middle.add(new Vec3(0, 0, 5).yRot((float) Math.toRadians(54))));
        Poses.attack(Arena.hunter(helper, BloatLeechModule.TYPE, before, middle), BURST);
        helper.runAfterDelay(BURST.length() - 1, () -> {
            Fixtures.assertTook(helper, before, BloatLeechModule.TYPE, 10, "health before it");
            Fixtures.assertTook(helper, behind, BloatLeechModule.TYPE, 10, "health behind it");
            helper.assertValueEqual(inTheGap.getHealth(), 20F, "health in the gap");
            Fixtures.leave(before);
            Fixtures.leave(behind);
            Fixtures.leave(inTheGap);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void slamHitsWhoStandsBeforeIt(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Poses.attack(Arena.hunter(helper, BloatLeechModule.TYPE, player, CENTRE.add(0, 0, -2)), SLAM);
        helper.runAfterDelay(SLAM.length() - 1, () -> {
            Fixtures.assertTook(helper, player, BloatLeechModule.TYPE, 10, "health after the slam");
            Fixtures.leave(player);
            helper.succeed();
        });
    }
}
