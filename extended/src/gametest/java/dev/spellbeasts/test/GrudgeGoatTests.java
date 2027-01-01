package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.grudgegoat.GrudgeGoat;
import dev.spellbeasts.beast.grudgegoat.GrudgeGoatModule;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;

import static dev.spellbeasts.test.Arena.CENTRE;

/** The Grudge Goat's fight and its curse, as {@code docs/FIGHTS.md} describes them. */
public final class GrudgeGoatTests {
    private static final Attack RAM = Arena.attack(GrudgeGoatModule.TYPE, "ram");
    private static final Attack REAR = Arena.attack(GrudgeGoatModule.TYPE, "rear");
    private static final Attack JUGGLE = Arena.attack(GrudgeGoatModule.TYPE, "juggle");
    private static final Attack KICK = Arena.attack(GrudgeGoatModule.TYPE, "kick");

    /** The ram leaves numb hands, which milk doesn't warm, and a win over the goat does. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 140)
    public void ramLeavesNumbHands(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        double attackSpeed = player.getAttributeValue(Attributes.ATTACK_SPEED);
        GrudgeGoat goat = Arena.hunter(helper, GrudgeGoatModule.TYPE, player, CENTRE.add(0, 0, -5));
        Poses.attack(goat, RAM);
        long start = helper.getTick();
        helper.onEachTick(() -> helper.assertTrue(player.getHealth() == 20 || helper.getTick() - start >= RAM.windUp(), "It hit too soon"));
        helper.runAfterDelay(RAM.length() + 3, () -> {
            Fixtures.assertTook(helper, player, GrudgeGoatModule.TYPE, 10, "health after the ram");
            helper.runAfterDelay(21, () -> {
                // What a bucket of milk does.
                player.removeAllEffects();
                helper.assertTrue(player.hasEffect(GrudgeGoatModule.CURSE.effect()), "It should last");
            });
            helper.runAfterDelay(43, () -> {
                helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.ATTACK_SPEED) - attackSpeed * 0.8) < 0.001, "slower blows, also after milk");
                helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.BLOCK_BREAK_SPEED) - 0.8) < 0.001, "slower digging, also after milk");
                Fixtures.kill(player, goat);
                helper.assertFalse(player.hasEffect(GrudgeGoatModule.CURSE.effect()), "Beating it should lift the curse");
                Fixtures.leave(player);
                helper.succeed();
            });
        });
    }

    /** A step to the side is enough. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void ramMissesWhoStepsAside(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        GrudgeGoat goat = Arena.hunter(helper, GrudgeGoatModule.TYPE, player, CENTRE.add(0, 0, -5));
        Poses.attack(goat, RAM);
        helper.runAfterDelay(RAM.windUp() - 3, () -> Arena.stand(helper, player, CENTRE.add(3, 0, 0)));
        helper.runAfterDelay(RAM.length(), () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health");
            helper.assertFalse(player.hasEffect(GrudgeGoatModule.CURSE.effect()), "Nobody was hit");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Whoever sprints at it while it rises frightens it. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void faintsWhenSomebodyRunsAtIt(GameTestHelper helper) {
        runAt(helper, true);
    }

    /** Walking up to it isn't enough, and gets the horns. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void standsUpToWhoWalks(GameTestHelper helper) {
        runAt(helper, false);
    }

    private static void runAt(GameTestHelper helper, boolean sprints) {
        ServerPlayer player = Arena.enter(helper);
        GrudgeGoat goat = Arena.hunter(helper, GrudgeGoatModule.TYPE, player, CENTRE.add(0, 0, -4.4));
        Poses.attack(goat, REAR);
        for (int i = 0; i < 8; i++) {
            double nearer = 0.28 * (i + 1);
            helper.runAfterDelay(8 + i, () -> {
                Arena.stand(helper, player, CENTRE.add(0, 0, -nearer));
                player.setOnGround(true);
                player.setSprinting(sprints);
            });
        }
        helper.runAfterDelay(REAR.windUp() + REAR.active() + 4, () -> {
            helper.assertValueEqual(goat.isOpen(), sprints, "whether it has fainted");
            helper.assertValueEqual(Fixtures.trickWorked(goat), sprints, "whether that was the trick");
            Fixtures.assertTook(helper, player, GrudgeGoatModule.TYPE, sprints ? 0 : 10, "health");
            helper.assertValueEqual(player.hasEffect(GrudgeGoatModule.CURSE.effect()), !sprints, "whether the blow has cursed");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Both hind hooves go backwards. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void kicksWhoStandsBehindIt(GameTestHelper helper) {
        ServerPlayer behind = Arena.enter(helper);
        ServerPlayer before = Fixtures.player(helper, CENTRE.add(0, 0, 4.5));
        GrudgeGoat goat = Arena.hunter(helper, GrudgeGoatModule.TYPE, behind, CENTRE.add(0, 0, 2.2));
        goat.setYRot(0);
        goat.setYHeadRot(0);
        goat.setYBodyRot(0);
        Poses.attack(goat, KICK);
        helper.runAfterDelay(KICK.length() - 1, () -> {
            Fixtures.assertTook(helper, behind, GrudgeGoatModule.TYPE, 9, "health of the one behind it");
            helper.assertValueEqual(before.getHealth(), 20F, "health of the one in front of it");
            Fixtures.leave(behind);
            Fixtures.leave(before);
            helper.succeed();
        });
    }

    /** The shock runs along the ground, all round. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void shockCanBeJumpedOver(GameTestHelper helper) {
        ServerPlayer stands = Arena.enter(helper);
        ServerPlayer jumps = Fixtures.player(helper, CENTRE.add(0, 0, -7));
        Poses.attack(Arena.hunter(helper, GrudgeGoatModule.TYPE, stands, CENTRE.add(0, 0, -3.5)), REAR);
        // The game doesn't move these players, so it doesn't notice where they stand either.
        stands.setOnGround(true);
        for (int i = 0; i < REAR.active() + 4; i++) {
            helper.runAfterDelay(REAR.windUp() + i, () -> {
                Arena.stand(helper, jumps, CENTRE.add(0, 0.8, -7));
                jumps.setOnGround(false);
            });
        }
        helper.runAfterDelay(REAR.length() - 1, () -> {
            Fixtures.assertTook(helper, stands, GrudgeGoatModule.TYPE, 10, "health of the one who stood there");
            helper.assertValueEqual(jumps.getHealth(), 20F, "health of the one who jumped");
            Fixtures.leave(stands);
            Fixtures.leave(jumps);
            helper.succeed();
        });
    }

    /** It butts somebody up, and again when they come down before its horns. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 100, skyAccess = true)
    public void jugglesWhoStaysInFrontOfIt(GameTestHelper helper) {
        juggle(helper, false);
    }

    /** Whoever steers aside in the air only gets the first butt. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 100, skyAccess = true)
    public void missesWhoSteersAside(GameTestHelper helper) {
        juggle(helper, true);
    }

    private static void juggle(GameTestHelper helper, boolean steers) {
        ServerPlayer player = Arena.enter(helper);
        Poses.attack(Arena.hunter(helper, GrudgeGoatModule.TYPE, player, CENTRE.add(0, 0, -2.2)), JUGGLE);
        double[] fastest = new double[1];
        helper.onEachTick(() -> fastest[0] = Math.max(fastest[0], player.getDeltaMovement().y));
        helper.runAfterDelay(JUGGLE.windUp() + 10, () -> {
            Fixtures.assertTook(helper, player, GrudgeGoatModule.TYPE, 6.5F, "health after the first butt");
            helper.assertTrue(fastest[0] > 0.7, "It should fly high: " + fastest[0]);
            // The clock of this player doesn't run.
            player.damageCooldownTime = 0;
        });
        if (steers) {
            helper.runAfterDelay(JUGGLE.windUp() + 20, () -> Arena.stand(helper, player, CENTRE.add(3.5, 1, 1)));
        }
        helper.runAfterDelay(JUGGLE.windUp() + JUGGLE.active() + 1, () -> {
            Fixtures.assertTook(helper, player, GrudgeGoatModule.TYPE, steers ? 6.5F : 13, "health in the end");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE)
    public void leavesLeather(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Arena.checkDrops(helper, player, GrudgeGoatModule.TYPE, Items.LEATHER, 3);
        Fixtures.leave(player);
        helper.succeed();
    }
}
