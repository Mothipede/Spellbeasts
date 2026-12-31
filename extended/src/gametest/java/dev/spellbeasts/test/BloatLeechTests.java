package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.bloatleech.BloatLeech;
import dev.spellbeasts.beast.bloatleech.BloatLeechModule;
import dev.spellbeasts.curse.Affliction;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

import static dev.spellbeasts.test.Arena.CENTRE;

/** The Bloat Leech's fight and its curse, as {@code docs/FIGHTS.md} describes them. */
public final class BloatLeechTests {
    private static final Attack LATCH = Arena.attack(BloatLeechModule.TYPE, "latch");
    private static final Attack DRINK = Arena.attack(BloatLeechModule.TYPE, "drink");
    private static final Attack SLAM = Arena.attack(BloatLeechModule.TYPE, "slam");

    /** It lands on the back, and what it drinks there heals it. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 220)
    public void latchesOnAndDrinks(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        BloatLeech leech = Arena.hunter(helper, BloatLeechModule.TYPE, player, CENTRE.add(0, 0, -6));
        leech.setHealth(leech.getMaxHealth() / 2);
        float before = leech.getHealth();
        Poses.attack(leech, LATCH);
        int[] gulps = {0};
        helper.onEachTick(() -> {
            // The curse takes two hearts.
            if (player.getHealth() < 16) {
                gulps[0]++;
                player.setHealth(20);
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

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void slamHitsWhoStandsBeforeIt(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Poses.attack(Arena.hunter(helper, BloatLeechModule.TYPE, player, CENTRE.add(0, 0, -2)), SLAM);
        helper.runAfterDelay(SLAM.length() - 1, () -> {
            helper.assertValueEqual(player.getHealth(), 7F, "health after the slam");
            Fixtures.leave(player);
            helper.succeed();
        });
    }
}
