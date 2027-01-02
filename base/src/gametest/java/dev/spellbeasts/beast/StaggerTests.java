package dev.spellbeasts.beast;

import dev.spellbeasts.beast.cinder.CinderModule;
import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** A boss has no trick. It staggers when it loses a fifth of its health within a short time. */
public final class StaggerTests {
    private static final Vec3 PLACE = new Vec3(4, 2, 4);
    /** Two of these are more than enough, even if it gains health in between because of the players in other tests. */
    private static final float A_BLOW = 0.15F;

    private static BeastEntity boss(GameTestHelper helper) {
        Fixtures.floor(helper);
        BeastEntity boss = helper.spawn(CinderModule.TYPE.entity(), PLACE);
        boss.removeFreeWill();
        return boss;
    }

    /** @param part of all its health */
    private static void hit(ServerPlayer player, BeastEntity boss, float part) {
        boss.hurtServer(player.level(), player.damageSources().playerAttack(player), boss.getMaxHealth() * part);
    }

    @GameTest(maxTicks = 200)
    public void quickBlowsMakeItStagger(GameTestHelper helper) {
        BeastEntity boss = boss(helper);
        ServerPlayer player = Fixtures.player(helper, PLACE.add(0, 0, 2));
        helper.assertFalse(boss.open(50), "Nothing but blows opens a boss");
        hit(player, boss, A_BLOW);
        helper.runAtTickTime(20, () -> {
            helper.assertFalse(boss.isOpen(), "One blow isn't enough");
            hit(player, boss, A_BLOW);
            helper.assertTrue(boss.isOpen(), "It should stagger");
        });
        helper.runAtTickTime(40, () -> {
            float before = boss.getHealth();
            hit(player, boss, 0.1F);
            helper.assertTrue(Math.abs(before - boss.getHealth() - boss.getMaxHealth() * 0.1F) < 0.1F, "Blows are no stronger than usual");
        });
        helper.runAtTickTime(80, () -> {
            helper.assertFalse(boss.isOpen(), "It should fight on");
            hit(player, boss, A_BLOW);
            helper.assertFalse(boss.isOpen(), "What it lost while it staggered doesn't count");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 1000)
    public void slowBlowsDoNot(GameTestHelper helper) {
        BeastEntity boss = boss(helper);
        ServerPlayer player = Fixtures.player(helper, PLACE.add(0, 0, 2));
        hit(player, boss, A_BLOW);
        // The more health it has, the longer it remembers a blow, and the players in other tests give it more.
        helper.runAtTickTime(900, () -> {
            hit(player, boss, A_BLOW);
            helper.assertFalse(boss.isOpen(), "The first blow was too long ago");
            Fixtures.leave(player);
            helper.succeed();
        });
    }
}
