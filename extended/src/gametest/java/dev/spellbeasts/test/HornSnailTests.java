package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.hornsnail.HornSnail;
import dev.spellbeasts.beast.hornsnail.HornSnailModule;
import dev.spellbeasts.curse.Affliction;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;

import static dev.spellbeasts.test.Arena.CENTRE;

/** The Horn Snail's fight and its curse, as {@code docs/FIGHTS.md} describes them. */
public final class HornSnailTests {
    private static final Attack BITE = Arena.attack(HornSnailModule.TYPE, "bite");
    private static final Attack GORE = Arena.attack(HornSnailModule.TYPE, "gore");
    private static final Attack SLIDE = Arena.attack(HornSnailModule.TYPE, "slide");
    private static final Attack WHIRL = Arena.attack(HornSnailModule.TYPE, "whirl");

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 100)
    public void biteAndGoreHit(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        HornSnail snail = Arena.hunter(helper, HornSnailModule.TYPE, player, CENTRE.add(0, 0, -1.8));
        Poses.attack(snail, BITE);
        helper.runAfterDelay(BITE.windUp() + BITE.active() + 21, () -> {
            Fixtures.assertTook(helper, player, HornSnailModule.TYPE, 8, "health after the bite");
            helper.assertTrue(player.hasEffect(Affliction.CLINGER.effect()), "It should leave its curse");
            player.setHealth(20);
            player.damageCooldownTime = 0;
            Poses.attack(snail, GORE);
        });
        helper.runAfterDelay(BITE.windUp() + BITE.active() + 21 + GORE.windUp() + GORE.active(), () -> {
            Fixtures.assertTook(helper, player, HornSnailModule.TYPE, 10, "health after the horn");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Nothing hurts it in its shell. A blow right after knocks it out. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 120)
    public void hitWhileDizzyKnocksItOut(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        HornSnail snail = whirling(helper, player);
        helper.runAfterDelay(WHIRL.windUp() + 10, () -> {
            snail.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 5);
            helper.assertValueEqual(snail.getHealth(), snail.getMaxHealth(), "its health in the shell");
            helper.assertFalse(snail.isOpen(), "The shell should hold");
        });
        helper.runAfterDelay(WHIRL.windUp() + WHIRL.active() + 5, () -> {
            snail.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
            helper.assertTrue(snail.isOpen() && Fixtures.trickWorked(snail), "It should be knocked out");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** When everything stands still before its eyes again, a blow is only a blow. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 120)
    public void hitTooLateDoesNothing(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        HornSnail snail = whirling(helper, player);
        helper.runAfterDelay(WHIRL.length() - 2, () -> {
            snail.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
            helper.assertFalse(snail.isOpen(), "It isn't dizzy any more");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** One that whirls where it doesn't reach anybody. */
    private static HornSnail whirling(GameTestHelper helper, ServerPlayer player) {
        HornSnail snail = Arena.hunter(helper, HornSnailModule.TYPE, player, CENTRE.add(0, 0, -11));
        Arena.stand(helper, player, CENTRE.add(0, 0, 10));
        Poses.attack(snail, WHIRL);
        return snail;
    }

    /** The slime holds whoever stands in it, and the snail comes along it. Two steps to the side are enough. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void slidesAlongItsSlime(GameTestHelper helper) {
        ServerPlayer stays = Arena.enter(helper);
        ServerPlayer beside = Fixtures.player(helper, CENTRE.add(2.2, 0, 0));
        Poses.attack(Arena.hunter(helper, HornSnailModule.TYPE, stays, CENTRE.add(0, 0, -8)), SLIDE);
        // The game doesn't move these players, so it doesn't notice where they stand either.
        stays.setOnGround(true);
        beside.setOnGround(true);
        helper.runAfterDelay(SLIDE.windUp() - 2, () -> {
            helper.assertTrue(stays.hasEffect(MobEffects.SLOWNESS), "The slime should hold them");
            helper.assertFalse(beside.hasEffect(MobEffects.SLOWNESS), "There is no slime here");
        });
        helper.runAfterDelay(SLIDE.windUp() + SLIDE.active() + 2, () -> {
            Fixtures.assertTook(helper, stays, HornSnailModule.TYPE, 13, "health of the one in the slime");
            helper.assertValueEqual(beside.getHealth(), 20F, "health of the one beside it");
            Fixtures.leave(stays);
            Fixtures.leave(beside);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void whirlComesAfterPeople(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Poses.attack(Arena.hunter(helper, HornSnailModule.TYPE, player, CENTRE.add(0, 0, -6)), WHIRL);
        helper.runAfterDelay(WHIRL.windUp() + WHIRL.active(), () -> {
            helper.assertTrue(player.getHealth() < 20, "The horn should have reached them");
            Fixtures.leave(player);
            helper.succeed();
        });
    }
}
