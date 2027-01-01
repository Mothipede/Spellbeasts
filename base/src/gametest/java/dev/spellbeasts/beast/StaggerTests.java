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

    /** A boss whose fight has begun, because players of the tests nearby give it more health then. */
    private static BeastEntity boss(GameTestHelper helper, ServerPlayer player) {
        BeastEntity boss = helper.spawn(CinderModule.TYPE.entity(), PLACE);
        boss.removeFreeWill();
        hit(player, boss, 0.001F);
        return boss;
    }

    /** @param part of all its health */
    private static void hit(ServerPlayer player, BeastEntity boss, float part) {
        boss.hurtServer(player.level(), player.damageSources().playerAttack(player), boss.getMaxHealth() * part);
    }

    @GameTest(maxTicks = 200)
    public void quickBlowsMakeItStagger(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, PLACE.add(0, 0, 2));
        BeastEntity boss = boss(helper, player);
        helper.assertFalse(boss.open(50), "Nothing but blows opens a boss");
        helper.runAtTickTime(20, () -> hit(player, boss, 0.11F));
        helper.runAtTickTime(40, () -> {
            helper.assertFalse(boss.isOpen(), "One blow isn't enough");
            hit(player, boss, 0.11F);
            helper.assertTrue(boss.isOpen(), "It should stagger");
        });
        helper.runAtTickTime(60, () -> {
            float before = boss.getHealth();
            hit(player, boss, 0.1F);
            helper.assertTrue(Math.abs(before - boss.getHealth() - boss.getMaxHealth() * 0.1F) < 0.1F, "Blows are no stronger than usual");
        });
        helper.runAtTickTime(100, () -> {
            helper.assertFalse(boss.isOpen(), "It should fight on");
            hit(player, boss, 0.11F);
            helper.assertFalse(boss.isOpen(), "What it lost while it staggered doesn't count");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 300)
    public void slowBlowsDoNot(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, PLACE.add(0, 0, 2));
        BeastEntity boss = boss(helper, player);
        helper.runAtTickTime(20, () -> hit(player, boss, 0.11F));
        helper.runAtTickTime(270, () -> {
            hit(player, boss, 0.11F);
            helper.assertFalse(boss.isOpen(), "The first blow was too long ago");
            Fixtures.leave(player);
            helper.succeed();
        });
    }
}
