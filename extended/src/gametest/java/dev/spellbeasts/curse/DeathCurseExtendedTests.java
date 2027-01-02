package dev.spellbeasts.curse;

import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.bloatleech.BloatLeechModule;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.beast.gluttonhound.GluttonHoundModule;
import dev.spellbeasts.beast.gonecat.GoneCatModule;
import dev.spellbeasts.beast.grudgegoat.GrudgeGoatModule;
import dev.spellbeasts.beast.hornsnail.HornSnailModule;
import dev.spellbeasts.beast.paleadder.PaleAdderModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.beast.riptail.RiptailModule;
import dev.spellbeasts.config.ExtendedConfig;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** What Extended adds to {@link DeathCurseTests}. */
public final class DeathCurseExtendedTests {
    /** Each hunter leaves its own, with its numbers. It runs out by itself, and no win ends it sooner. */
    @GameTest
    public void theNightHuntersLeaveTheirOwn(GameTestHelper helper) {
        double speed = 0;
        for (BeastType<?> hunter : List.of(GoneCatModule.TYPE, GluttonHoundModule.TYPE, BloatLeechModule.TYPE, HornSnailModule.TYPE, ClingerModule.TYPE)) {
            ServerPlayer player = DeathCurseTests.victim(helper);
            speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
            player = DeathCurseTests.dieBy(helper, hunter, player);
            Affliction affliction = DeathCurse.of(player).getFirst().affliction().orElseThrow();
            helper.assertValueEqual(affliction, Affliction.of(hunter.id()), "what " + hunter.id() + " leaves");
            assertLeft(helper, player, affliction, 12000);
            helper.assertFalse(DeathCurse.isByKin(player), "It passes by itself, so no hunter should come sooner");
            boolean isSlow = affliction == Affliction.CLINGER;
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed * (isSlow ? 0.85 : 1)) < 0.001, "speed");
            helper.assertValueEqual(player.getMaxHealth(), affliction == Affliction.GONE_CAT ? 16F : 20F, "most health");
            helper.assertValueEqual(DeathCurse.exhaustion(player, 1), affliction == Affliction.GLUTTON_HOUND ? 2F : 1F, "hunger");
            Fixtures.kill(player, Fixtures.beast(helper, GoneCatModule.TYPE, 1, Fixtures.MIDDLE));
            assertLeft(helper, player, affliction, 12000);
            Fixtures.run(player, "spellbeasts uncurse");
            helper.assertValueEqual(player.getMaxHealth(), 20F, "most health afterwards");
            DeathCurseTests.clear(helper);
            Fixtures.leave(player);
        }
        helper.succeed();
    }

    /** Every blow adds two and a half minutes, a death keeps what is left, and a death by that beast adds ten. A win changes nothing. */
    @GameTest(maxTicks = 100)
    public void blowsAndDeathAddTime(GameTestHelper helper) {
        ServerPlayer player = DeathCurseTests.victim(helper);
        blow(helper, GrudgeGoatModule.TYPE, player, 1);
        blow(helper, GrudgeGoatModule.TYPE, player, 2);
        blow(helper, HornSnailModule.TYPE, player, 3);
        assertLeft(helper, player, GrudgeGoatModule.CURSE, 6000);
        assertLeft(helper, player, Affliction.CLINGER, 3000);
        helper.assertFalse(DeathCurse.isByKin(player), "It passes by itself, so no hunter should come sooner");
        ServerPlayer again = DeathCurseTests.dieBy(helper, EmberwolfModule.TYPE, player);
        assertLeft(helper, again, GrudgeGoatModule.CURSE, 6000);
        ServerPlayer last = DeathCurseTests.dieBy(helper, GrudgeGoatModule.TYPE, again);
        assertLeft(helper, last, GrudgeGoatModule.CURSE, 18000);
        blow(helper, GrudgeGoatModule.TYPE, last, 1);
        Fixtures.kill(last, Fixtures.beast(helper, PaleAdderModule.TYPE, 1, Fixtures.MIDDLE));
        assertLeft(helper, last, GrudgeGoatModule.CURSE, 21000);
        assertLeft(helper, last, Affliction.CLINGER, 3000);
        Fixtures.run(last, "spellbeasts uncurse");
        DeathCurse.prolong(last, GrudgeGoatModule.TYPE, 40);
        helper.runAfterDelay(65, () -> {
            helper.assertTrue(DeathCurse.of(last).stream().noneMatch(curse -> !curse.stays()) && !last.hasEffect(GrudgeGoatModule.CURSE.effect()),
                    "It should pass by itself");
            DeathCurseTests.done(helper, last);
        });
    }

    /** On Normal a blow adds two minutes and a death eight, and on Easy one and a half and six. */
    @GameTest
    public void curseBeastsCurseForLessTimeOnEasierDifficulties(GameTestHelper helper) {
        for (Difficulty difficulty : List.of(Difficulty.NORMAL, Difficulty.EASY)) {
            ServerPlayer player = DeathCurseTests.victim(helper);
            boolean normal = difficulty == Difficulty.NORMAL;
            Fixtures.on(difficulty, helper.getLevel(), () -> blow(helper, GrudgeGoatModule.TYPE, player, 1));
            assertLeft(helper, player, GrudgeGoatModule.CURSE, normal ? 2400 : 1800);
            ServerPlayer[] again = new ServerPlayer[1];
            Fixtures.on(difficulty, helper.getLevel(), () -> again[0] = DeathCurseTests.dieBy(helper, GluttonHoundModule.TYPE, player));
            // The deadly blow doesn't count as one more.
            assertLeft(helper, again[0], Affliction.GLUTTON_HOUND, normal ? 9600 : 7200);
            Fixtures.run(again[0], "spellbeasts uncurse");
            DeathCurseTests.clear(helper);
            Fixtures.leave(again[0]);
        }
        helper.succeed();
    }

    /** One right after another has to be harder to get through. */
    private static void blow(GameTestHelper helper, BeastType<?> type, ServerPlayer player, float damage) {
        var beast = Fixtures.beast(helper, type, 1, Fixtures.MIDDLE);
        player.hurtServer(player.level(), beast.damageSources().mobAttack(beast), damage);
        beast.discard();
    }

    /** Give or take the second in which it is counted. */
    private static void assertLeft(GameTestHelper helper, ServerPlayer player, Affliction affliction, int ticks) {
        var effect = player.getEffect(affliction.effect());
        helper.assertTrue(effect != null && effect.getDuration() <= ticks && effect.getDuration() > ticks - 45,
                affliction.name() + " should last " + ticks + " ticks, not " + effect);
    }

    /** With the setting for it, the curse of one that kills somebody stays until they beat any of them, and that lifts all. */
    @GameTest
    public void aWinCanBeSetToLiftThem(GameTestHelper helper) {
        ExtendedConfig.get().winLiftsCurses = true;
        try {
            ServerPlayer player = DeathCurseTests.victim(helper);
            blow(helper, PaleAdderModule.TYPE, player, 1);
            player = DeathCurseTests.dieBy(helper, GrudgeGoatModule.TYPE, player);
            helper.assertTrue(player.getEffect(GrudgeGoatModule.CURSE.effect()).isInfiniteDuration() && DeathCurse.isByKin(player), "It should stay");
            Fixtures.kill(player, Fixtures.beast(helper, GoneCatModule.TYPE, 1, Fixtures.MIDDLE));
            helper.assertTrue(DeathCurse.of(player).isEmpty() && player.getActiveEffects().isEmpty(), "A win should lift both");
            DeathCurseTests.done(helper, player);
        } finally {
            ExtendedConfig.get().winLiftsCurses = false;
        }
    }

    /** One that stayed until a win, from a world where it was like that, runs out from now on. */
    @GameTest(maxTicks = 60)
    public void anOldOneRunsOutToo(GameTestHelper helper) {
        ServerPlayer player = DeathCurseTests.victim(helper);
        ExtendedConfig.get().winLiftsCurses = true;
        try {
            player = DeathCurseTests.dieBy(helper, GrudgeGoatModule.TYPE, player);
        } finally {
            ExtendedConfig.get().winLiftsCurses = false;
        }
        ServerPlayer cursed = player;
        helper.runAfterDelay(25, () -> {
            assertLeft(helper, cursed, GrudgeGoatModule.CURSE, 12000);
            DeathCurseTests.done(helper, cursed);
        });
    }

    /** Once for each kind, and no more than there are afflictions. */
    @GameTest
    public void cursesDontPileUp(GameTestHelper helper) {
        ServerPlayer player = DeathCurseTests.victim(helper);
        int[] sizes = new int[5];
        List<BeastType<?>> killers = List.of(RazorbackModule.TYPE, RazorbackModule.TYPE, RiptailModule.TYPE, AnvilbackModule.TYPE, EmberwolfModule.TYPE);
        for (int i = 0; i < sizes.length; i++) {
            player = DeathCurseTests.dieBy(helper, killers.get(i), player);
            sizes[i] = DeathCurse.of(player).size();
        }
        helper.assertTrue(sizes[0] == 1 && sizes[1] == 1 && sizes[2] == 2 && sizes[3] <= 3 && sizes[4] == 3,
                "Curses after each death: " + IntStream.of(sizes).boxed().toList());
        helper.assertValueEqual(DeathCurse.of(player).stream().map(DeathCurse.Curse::affliction).distinct().count(), 3L, "afflictions");
        Fixtures.run(player, "spellbeasts uncurse");
        helper.assertTrue(DeathCurse.of(player).isEmpty() && player.getActiveEffects().isEmpty(), "An operator can lift them all");
        DeathCurseTests.done(helper, player);
    }
}
