package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.clinger.Clinger;
import dev.spellbeasts.beast.clinger.ClingerModule;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Arena.CENTRE;

/** The Clinger's fight, as {@code docs/FIGHTS.md} describes it. */
public final class ClingerTests {
    private static final Attack CLAW = Arena.attack(ClingerModule.TYPE, "claw");
    private static final Attack CLAWS = Arena.attack(ClingerModule.TYPE, "claws");
    private static final Attack THROUGH = Arena.attack(ClingerModule.TYPE, "through");
    private static final Vec3 SIX_AWAY = CENTRE.add(0, 0, -6);

    // The jump

    /** It hits once, blinds, is gone for a moment in which nothing hurts it, and comes back where it jumped from. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void jumpsThroughAndComesBack(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Clinger clinger = Arena.hunter(helper, ClingerModule.TYPE, player, SIX_AWAY);
        Poses.attack(clinger, THROUGH);
        long start = helper.getTick();
        boolean[] wasGone = {false};
        helper.onEachTick(() -> {
            long tick = helper.getTick() - start;
            helper.assertTrue(player.getHealth() == 20 || tick >= THROUGH.windUp(), "It hit during the wind-up");
            helper.assertTrue(tick >= THROUGH.windUp() || helper.relativeVec(clinger.position()).distanceTo(SIX_AWAY) < 1, "It should lie still before it jumps");
            if (clinger.isGone()) {
                wasGone[0] = true;
                helper.assertValueEqual(player.getHealth(), 20F - THROUGH.damage(), "health after the jump");
                helper.assertTrue(player.hasEffect(MobEffects.BLINDNESS), "It should have blinded them");
                clinger.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 5);
                helper.assertValueEqual(clinger.getHealth(), clinger.getMaxHealth(), "health of one that isn't there");
            } else if (wasGone[0]) {
                helper.assertTrue(helper.relativeVec(clinger.position()).distanceTo(SIX_AWAY) < 1, "It should be back where it jumped from");
                helper.assertFalse(clinger.isNoGravity() || clinger.isInvisible(), "It should be solid again");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void steppingAsideDodgesTheJump(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Clinger clinger = Arena.hunter(helper, ClingerModule.TYPE, player, SIX_AWAY);
        Poses.attack(clinger, THROUGH);
        long start = helper.getTick();
        helper.onEachTick(() -> {
            long steps = Math.clamp(helper.getTick() - start - (THROUGH.windUp() - 6), 0, 12);
            Arena.stand(helper, player, CENTRE.add(steps * 0.215, 0, 0));
            helper.assertFalse(clinger.isGone(), "It should not vanish when it meets nobody");
        });
        helper.runAfterDelay(THROUGH.windUp() + THROUGH.active() + 3, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health after stepping aside");
            helper.assertTrue(helper.relativeVec(clinger.position()).z > CENTRE.z, "It should have flown past them");
            helper.assertTrue(clinger.currentAttack() == THROUGH && !clinger.isNoGravity(), "It should still lie there");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void aShieldStopsTheJump(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
        player.snapTo(player.getX(), player.getY(), player.getZ(), 180, 0);
        player.setYHeadRot(180);
        player.startUsingItem(InteractionHand.MAIN_HAND);
        helper.onEachTick(player::doTick);
        Clinger clinger = Arena.hunter(helper, ClingerModule.TYPE, player, SIX_AWAY);
        helper.onEachTick(() -> helper.assertFalse(clinger.isGone(), "It can't go through a shield"));
        helper.runAfterDelay(8, () -> Poses.attack(clinger, THROUGH));
        helper.runAfterDelay(8 + THROUGH.windUp() + THROUGH.active() + 3, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health behind the shield");
            helper.assertFalse(player.hasEffect(MobEffects.BLINDNESS), "A shield keeps it off the eyes");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** By itself, as soon as it sees somebody, and then it is soon beside whoever can't see it. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 200)
    public void comesForWhoeverItHasBlinded(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Clinger clinger = Arena.hunter(helper, ClingerModule.TYPE, player, CENTRE.add(0, 0, -9));
        helper.onEachTick(() -> {
            player.setHealth(20);
            Attack attack = clinger.currentAttack();
            if (player.hasEffect(MobEffects.BLINDNESS) && (attack == CLAW || attack == CLAWS)) {
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    // The claws

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 40)
    public void clawsWhoStandsClose(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Clinger clinger = Arena.hunter(helper, ClingerModule.TYPE, player, CENTRE.add(0, 0, -2));
        Poses.attack(clinger, CLAW);
        long start = helper.getTick();
        helper.onEachTick(() -> helper.assertTrue(player.getHealth() == 20 || helper.getTick() - start >= CLAW.windUp(), "It hit too soon"));
        helper.runAfterDelay(CLAW.length() - 1, () -> {
            helper.assertValueEqual(player.getHealth(), 20F - CLAW.damage(), "health after the claw");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void clawsThreeTimesInARow(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Clinger clinger = Arena.hunter(helper, ClingerModule.TYPE, player, CENTRE.add(0, 0, -2));
        Poses.attack(clinger, CLAWS);
        int[] hits = {0};
        helper.onEachTick(() -> {
            if (player.getHealth() < 20) {
                hits[0]++;
                player.setHealth(20);
                // This player's own clock doesn't run.
                player.damageCooldownTime = 0;
            }
        });
        helper.runAfterDelay(CLAWS.length() - 1, () -> {
            helper.assertValueEqual(hits[0], 3, "hits");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE)
    public void leavesLeatherAndString(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Arena.checkDrops(helper, player, ClingerModule.TYPE, Items.LEATHER, 1);
        Arena.checkDrops(helper, player, ClingerModule.TYPE, Items.STRING, 2);
        Fixtures.leave(player);
        helper.succeed();
    }
}
