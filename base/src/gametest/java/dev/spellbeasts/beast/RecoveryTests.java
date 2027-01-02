package dev.spellbeasts.beast;

import dev.spellbeasts.beast.gravemare.GravemareModule;
import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** A beast heals within three minutes after it has killed somebody. */
public final class RecoveryTests {
    private static final int THREE_MINUTES = 3 * 60 * 20;

    /** At half its health, and this player gave it a blow. */
    private static BeastEntity hurtBy(GameTestHelper helper, ServerPlayer player) {
        BeastEntity mare = Fixtures.beast(helper, GravemareModule.TYPE, 3, MIDDLE.add(1, 0, 0));
        mare.setNoAi(true);
        mare.actuallyHurt(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1);
        mare.setHealth(mare.getMaxHealth() / 2);
        return mare;
    }

    private static float share(BeastEntity beast) {
        return beast.getHealth() / beast.getMaxHealth();
    }

    @GameTest(maxTicks = 400)
    public void healsSlowlyOnceItsOpponentIsDead(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity mare = hurtBy(helper, player);
        helper.startSequence().thenExecuteAfter(60, () -> {
            helper.assertValueEqual(share(mare), 0.5F, "While they live it doesn't heal: health");
            player.kill(helper.getLevel());
        }).thenExecuteAfter(200, () -> {
            float healed = share(mare) - 0.5F;
            helper.assertTrue(Math.abs(healed - 200F / THREE_MINUTES) < 0.01F, "Healed by " + healed + " in 10 seconds");
            Fixtures.leave(player);
        }).thenSucceed();
    }

    @GameTest(maxTicks = 200)
    public void waitsWhileItFightsSomebodyElse(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity mare = hurtBy(helper, player);
        player.kill(helper.getLevel());
        mare.setTarget(Fixtures.beast(helper, GravemareModule.TYPE, 3, new Vec3(1, 2, 1)));
        helper.startSequence().thenExecuteAfter(100, () -> {
            helper.assertValueEqual(share(mare), 0.5F, "health in the next fight");
            Fixtures.leave(player);
        }).thenSucceed();
    }

    /** A player often wakes up so far away that the beast isn't loaded any more. */
    @GameTest(maxTicks = 100)
    public void healsWhileNobodyIsNear(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity mare = hurtBy(helper, player);
        player.kill(helper.getLevel());
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, mare.registryAccess());
        mare.saveWithoutId(output);
        CompoundTag saved = output.buildResult();
        helper.assertTrue(saved.getLongOr("RecoveredUntil", 0) > 0, "It remembers when it began to heal");
        saved.putLong("RecoveredUntil", helper.getLevel().getGameTime() - THREE_MINUTES);
        mare.load(TagValueInput.create(ProblemReporter.DISCARDING, mare.registryAccess(), saved));
        helper.startSequence().thenExecuteAfter(5, () -> {
            helper.assertValueEqual(share(mare), 1F, "health after three minutes");
            Fixtures.leave(player);
        }).thenSucceed();
    }
}
