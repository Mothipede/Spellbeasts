package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.gonecat.GoneCat;
import dev.spellbeasts.beast.gonecat.GoneCatModule;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;

import static dev.spellbeasts.test.Arena.CENTRE;

/** The Omen Cat's fight, as {@code docs/FIGHTS.md} describes it. */
public final class GoneCatTests {
    private static final Attack POUNCE = Arena.attack(GoneCatModule.TYPE, "pounce");
    private static final Attack RAKE = Arena.attack(GoneCatModule.TYPE, "rake");
    private static final Attack HISS = Arena.attack(GoneCatModule.TYPE, "hiss");

    // The fight

    /** Follows one hunt: unseen, a stop, the pounce, seen while it recovers, unseen again. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 500)
    public void stalksUnseenAndStopsBeforeItPounces(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        GoneCat cat = Arena.hunter(helper, GoneCatModule.TYPE, player, CENTRE.add(-9, 0, 0));
        long[] moved = {0};
        long[] pounced = {0};
        helper.onEachTick(() -> {
            long now = helper.getTick();
            if (cat.getDeltaMovement().horizontalDistance() > 0.01 && pounced[0] == 0) {
                moved[0] = now;
            }
            if (pounced[0] == 0 && cat.currentAttack() == POUNCE) {
                pounced[0] = now;
                helper.assertTrue(now - moved[0] >= 14, "It stood still for only " + (now - moved[0]) + " ticks");
            }
            if (pounced[0] == 0) {
                helper.assertTrue(now < 5 || cat.isUnseen() && cat.isInvisible(), "It should stalk unseen");
                return;
            }
            long tick = now - pounced[0];
            if (tick < POUNCE.windUp() - 1) {
                helper.assertTrue(cat.isUnseen(), "It leaps out of hiding");
                helper.assertValueEqual(player.getHealth(), 20F, "health during the wind-up");
            } else if (tick > POUNCE.windUp() + 1 && tick < POUNCE.length()) {
                helper.assertFalse(cat.isUnseen(), "It should be seen at tick " + tick);
            } else if (tick >= POUNCE.length() && cat.isUnseen()) {
                // It has vanished again. How soon depends on how often it rakes first.
                helper.assertTrue(player.getHealth() <= 4, "The pounce does 16 damage, health is " + player.getHealth());
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 100)
    public void steppingAsideDodgesThePounce(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        GoneCat cat = Arena.hunter(helper, GoneCatModule.TYPE, player, CENTRE.add(0, 0, -6));
        Poses.attack(cat, POUNCE);
        long start = helper.getTick();
        helper.onEachTick(() -> {
            // At walking speed, from the moment the aim is fixed.
            long steps = Math.clamp(helper.getTick() - start - (POUNCE.windUp() - 6), 0, 12);
            Arena.stand(helper, player, CENTRE.add(steps * 0.215, 0, 0));
        });
        helper.runAfterDelay(POUNCE.windUp() + POUNCE.active() + 5, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health after stepping aside");
            helper.assertTrue(helper.relativeVec(cat.position()).z > 11, "It should have leapt past");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 160)
    public void aShieldKeepsItVisible(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
        player.snapTo(player.getX(), player.getY(), player.getZ(), 180, 0);
        player.setYHeadRot(180);
        player.startUsingItem(InteractionHand.MAIN_HAND);
        helper.onEachTick(player::doTick);
        GoneCat cat = Arena.hunter(helper, GoneCatModule.TYPE, player, CENTRE.add(0, 0, -6));
        // A shield needs a moment before it covers its owner.
        helper.runAfterDelay(8, () -> Poses.attack(cat, POUNCE));
        int[] seen = {0};
        helper.onEachTick(() -> seen[0] += helper.getTick() > 20 && !cat.isUnseen() ? 1 : 0);
        // Before it can pounce again, which it would do from the side.
        helper.runAfterDelay(150, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health behind the shield");
            helper.assertTrue(seen[0] >= 80, "It was seen for only " + seen[0] + " ticks");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 40)
    public void rakesOnceWhoStandsClose(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        GoneCat cat = Arena.hunter(helper, GoneCatModule.TYPE, player, CENTRE.add(0, 0, -1.5));
        Poses.attack(cat, RAKE);
        long start = helper.getTick();
        helper.onEachTick(() -> helper.assertTrue(player.getHealth() == 20 || helper.getTick() - start >= RAKE.windUp(), "It hit too soon"));
        helper.runAfterDelay(RAKE.length() - 1, () -> {
            Fixtures.assertTook(helper, player, GoneCatModule.TYPE, 9, "health after the rake");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Its smoke hurts whoever stays in front of it, and then the cat is gone. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 100)
    public void hissesSmokeAndVanishesInIt(GameTestHelper helper) {
        ServerPlayer before = Arena.enter(helper);
        ServerPlayer beside = Fixtures.player(helper, CENTRE.add(3, 0, -3));
        GoneCat cat = Arena.hunter(helper, GoneCatModule.TYPE, before, CENTRE.add(0, 0, -3));
        Poses.attack(cat, HISS);
        helper.runAfterDelay(HISS.windUp() + HISS.active() - 1, () -> {
            helper.assertTrue(before.getHealth() < 20, "The smoke should hurt");
            helper.assertValueEqual(beside.getHealth(), 20F, "health beside the smoke");
            helper.assertFalse(cat.isUnseen(), "It can be seen while it hisses");
        });
        helper.runAfterDelay(HISS.length() + 3, () -> {
            helper.assertTrue(cat.isUnseen(), "It should have vanished");
            Fixtures.leave(before);
            Fixtures.leave(beside);
            helper.succeed();
        });
    }

    // Strike first

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 100)
    public void aHitWhileUnseenOpensIt(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        GoneCat cat = Arena.hunter(helper, GoneCatModule.TYPE, player, CENTRE.add(9, 0, 0));
        int[] open = {0};
        helper.onEachTick(() -> open[0] += cat.isOpen() ? 1 : 0);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(cat.isUnseen(), "It should be unseen by now");
            cat.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
            helper.assertTrue(cat.isOpen() && !cat.isUnseen(), "It should be open and visible");
        });
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(Math.abs(open[0] - 60) <= 1, "Open for " + open[0] + " ticks and not 60");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void aHitWhileItIsSeenDoesNot(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        GoneCat cat = Arena.hunter(helper, GoneCatModule.TYPE, player, CENTRE.add(0, 0, -6));
        Poses.attack(cat, POUNCE);
        helper.runAfterDelay(POUNCE.windUp() + POUNCE.active() + 3, () -> {
            cat.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
            helper.assertFalse(cat.isOpen(), "Only a hit while it is unseen counts");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void aSnowballFindsIt(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        GoneCat cat = Arena.hunter(helper, GoneCatModule.TYPE, player, CENTRE.add(9, 0, 0));
        helper.runAfterDelay(5, () -> {
            Snowball ball = new Snowball(helper.getLevel(), player, new ItemStack(Items.SNOWBALL));
            ball.setPos(cat.getX(), cat.getY() + 2, cat.getZ());
            ball.setDeltaMovement(0, -1, 0);
            helper.getLevel().addFreshEntity(ball);
        });
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(cat.isOpen() && !cat.isUnseen(), "A snowball should be enough");
            helper.assertValueEqual(cat.getHealth(), cat.getMaxHealth(), "health after a snowball");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void aBottleOfWaterFindsIt(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        GoneCat cat = Arena.hunter(helper, GoneCatModule.TYPE, player, CENTRE.add(9, 0, 0));
        helper.runAfterDelay(5, () -> Arena.splash(helper, Potions.WATER, cat.position().add(1.5, 0.5, 0)));
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(cat.isOpen() && !cat.isUnseen(), "A splash close by should be enough");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** At a quarter of its health: Darkness, three pounces, and then it is worn out. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 900)
    public void aWeakCatPouncesThreeTimesAndPants(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        GoneCat cat = Arena.hunter(helper, GoneCatModule.TYPE, player, CENTRE.add(-7, 0, 0));
        cat.setHealth(cat.getMaxHealth() / 5);
        Attack[] before = {null};
        int[] pounces = {0};
        boolean[] dark = {false};
        helper.onEachTick(() -> {
            player.setHealth(20);
            Arena.stand(helper, player, CENTRE);
            dark[0] |= player.hasEffect(MobEffects.DARKNESS);
            if (cat.currentAttack() == POUNCE && before[0] != POUNCE) {
                pounces[0]++;
                helper.assertTrue(dark[0] && cat.isUnseen(), "It should be dark, and the cat unseen");
            }
            before[0] = cat.currentAttack();
            if (cat.isOpen()) {
                helper.assertValueEqual(pounces[0], 3, "pounces before it pants");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(structure = Arena.STRUCTURE)
    public void leavesStringAndMembranes(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Arena.checkDrops(helper, player, GoneCatModule.TYPE, Items.STRING, 2);
        Arena.checkDrops(helper, player, GoneCatModule.TYPE, Items.PHANTOM_MEMBRANE, 1);
        Fixtures.leave(player);
        helper.succeed();
    }
}
