package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.gonecat.GoneCat;
import dev.spellbeasts.beast.gonecat.GoneCatModule;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.SwingAnimation;

import static dev.spellbeasts.test.Arena.CENTRE;

/** The Gone Cat's fight and power, as {@code docs/FIGHTS.md} and {@code docs/POWERS.md} describe them. */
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

    // The power

    @GameTest(maxTicks = 140)
    public void standingStillHides(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holder(helper, new ItemStack(Items.IRON_SWORD), 1);
        int[] hiddenAt = {0};
        helper.onEachTick(() -> {
            if (hiddenAt[0] == 0 && player.isInvisible()) {
                hiddenAt[0] = (int) helper.getTick();
            }
        });
        helper.runAfterDelay(80, () -> {
            // The item reports itself only every 10 ticks.
            helper.assertTrue(hiddenAt[0] >= 60 && hiddenAt[0] <= 74, "Hidden after " + hiddenAt[0] + " ticks and not 60");
            MobEffectInstance effect = player.getEffect(MobEffects.INVISIBILITY);
            helper.assertTrue(!effect.isVisible() && effect.showIcon(), "It should have an icon and no particles");
            player.snapTo(player.getX() + 0.2, player.getY(), player.getZ(), 90, 0);
        });
        helper.runAfterDelay(83, () -> {
            helper.assertFalse(player.hasEffect(MobEffects.INVISIBILITY), "Moving should end it");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void beingHurtPuttingItAwayAndLeavingEndIt(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer hurt = holder(helper, new ItemStack(Items.IRON_SWORD), 7);
        ServerPlayer putsAway = holder(helper, new ItemStack(Items.IRON_SWORD), 7);
        ServerPlayer leaves = holder(helper, new ItemStack(Items.IRON_SWORD), 7);
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(hurt.isInvisible() && putsAway.isInvisible() && leaves.isInvisible(), "All should be hidden");
            hurt.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1);
            putsAway.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            Fixtures.leave(leaves);
            helper.assertFalse(leaves.hasEffect(MobEffects.INVISIBILITY), "It must not be saved with the player");
        });
        helper.runAfterDelay(43, () -> helper.assertFalse(hurt.hasEffect(MobEffects.INVISIBILITY), "Being hurt should end it"));
        helper.runAfterDelay(60, () -> {
            helper.assertFalse(putsAway.hasEffect(MobEffects.INVISIBILITY), "Without the item it should end");
            Fixtures.leave(hurt);
            Fixtures.leave(putsAway);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void aPotionIsLeftAlone(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holder(helper, new ItemStack(Items.IRON_SWORD), 7);
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 1000));
        helper.runAfterDelay(40, () -> player.snapTo(player.getX() + 0.2, player.getY(), player.getZ(), 90, 0));
        helper.runAfterDelay(45, () -> {
            MobEffectInstance effect = player.getEffect(MobEffects.INVISIBILITY);
            helper.assertTrue(effect != null && effect.isVisible() && effect.getDuration() > 900, "The potion should go on");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** The same swing with a pickaxe that holds the cat, and with a sword that does. */
    @GameTest(maxTicks = 100)
    public void miningAndBlockingDoNotEndIt(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer miner = holder(helper, new ItemStack(Items.IRON_PICKAXE), 7);
        ServerPlayer fencer = holder(helper, new ItemStack(Items.IRON_SWORD), 7);
        ServerPlayer guard = holder(helper, new ItemStack(Items.SHIELD), 7);
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(miner.isInvisible() && fencer.isInvisible() && guard.isInvisible(), "All should be hidden");
            miner.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
            fencer.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
            guard.startUsingItem(InteractionHand.MAIN_HAND);
        });
        helper.runAfterDelay(42, () -> {
            helper.assertTrue(miner.isInvisible(), "Mining shouldn't end it");
            helper.assertTrue(guard.isInvisible(), "Blocking shouldn't end it");
            helper.assertFalse(fencer.isInvisible(), "Swinging a sword should end it");
            Fixtures.leave(miner);
            Fixtures.leave(fencer);
            Fixtures.leave(guard);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void theFirstHitOutOfHidingIsStronger(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holder(helper, new ItemStack(Items.IRON_SWORD), 3);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, Fixtures.middleBlock().east(2));
        DamageSource blow = player.damageSources().playerAttack(player);
        helper.runAfterDelay(65, () -> {
            helper.assertTrue(player.isInvisible(), "The player should be hidden");
            golem.hurtServer(helper.getLevel(), blow, 4);
            helper.assertValueEqual(golem.getMaxHealth() - golem.getHealth(), 8F, "damage of the first hit");
        });
        helper.runAfterDelay(90, () -> {
            golem.hurtServer(helper.getLevel(), blow, 4);
            helper.assertValueEqual(golem.getMaxHealth() - golem.getHealth(), 12F, "damage of both hits");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void movingPlayersAreHurtMore(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer still = holder(helper, new ItemStack(Items.SHIELD), 3);
        ServerPlayer moving = holder(helper, new ItemStack(Items.SHIELD), 3);
        helper.onEachTick(() -> moving.snapTo(moving.getX() + (helper.getTick() % 2 == 0 ? 0.1 : -0.1), moving.getY(), moving.getZ(), 0, 0));
        helper.runAfterDelay(20, () -> {
            DamageSource source = helper.getLevel().damageSources().generic();
            still.hurtServer(helper.getLevel(), source, 5);
            moving.hurtServer(helper.getLevel(), source, 5);
            helper.assertValueEqual(still.getHealth(), 15F, "health of the one who stood still");
            helper.assertValueEqual(moving.getHealth(), 14F, "health of the one who moved");
            Fixtures.leave(still);
            Fixtures.leave(moving);
            helper.succeed();
        });
    }

    @GameTest
    public void bootsSoftenAFall(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        player.setItemSlot(EquipmentSlot.FEET, ExtendedFixtures.with(Items.LEATHER_BOOTS, GoneCatModule.TYPE, 3));
        player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().fall(), 10);
        helper.assertValueEqual(player.getHealth(), 15F, "health after a fall at level III");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** A player with the cat in the item in their hand, whose own ticks run as if a client were there. */
    private static ServerPlayer holder(GameTestHelper helper, ItemStack stack, int level) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(stack.getItem(), GoneCatModule.TYPE, level));
        helper.onEachTick(() -> {
            if (!player.isRemoved()) {
                player.doTick();
            }
        });
        return player;
    }
}
