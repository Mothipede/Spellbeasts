package dev.spellbeasts.curse;

import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.bloatleech.BloatLeechModule;
import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.gluttonhound.GluttonHoundModule;
import dev.spellbeasts.beast.gonecat.GoneCatModule;
import dev.spellbeasts.beast.grudgegoat.GrudgeGoatModule;
import dev.spellbeasts.beast.hornsnail.HornSnailModule;
import dev.spellbeasts.beast.paleadder.PaleAdderModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.beast.riptail.RiptailModule;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** What Extended adds to {@link DeathCurseTests}. */
public final class DeathCurseExtendedTests {
    /** Each hunter leaves its own, with its numbers, and a win over any of them will do. */
    @GameTest
    public void theNightHuntersLeaveTheirOwn(GameTestHelper helper) {
        double speed = 0;
        for (BeastType<?> hunter : List.of(ClingerModule.TYPE, GoneCatModule.TYPE, GluttonHoundModule.TYPE, BloatLeechModule.TYPE, HornSnailModule.TYPE)) {
            ServerPlayer player = DeathCurseTests.victim(helper);
            speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
            player = DeathCurseTests.dieBy(helper, hunter, player);
            Affliction affliction = DeathCurse.of(player).getFirst().affliction().orElseThrow();
            helper.assertValueEqual(affliction, Affliction.of(hunter.id()), "what " + hunter.id() + " leaves");
            helper.assertTrue(DeathCurse.isByKin(player), "The next hunter should come sooner");
            boolean isSlow = affliction == Affliction.CLINGER;
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed * (isSlow ? 0.85 : 1)) < 0.001, "speed");
            helper.assertValueEqual(player.getMaxHealth(), affliction == Affliction.GONE_CAT ? 16F : 20F, "most health");
            helper.assertValueEqual(DeathCurse.exhaustion(player, 1), affliction == Affliction.GLUTTON_HOUND ? 2F : 1F, "hunger");
            Fixtures.kill(player, Fixtures.beast(helper, GoneCatModule.TYPE, 1, Fixtures.MIDDLE));
            helper.assertTrue(DeathCurse.of(player).isEmpty(), "Any hunter should lift it");
            helper.assertValueEqual(player.getMaxHealth(), 20F, "most health afterwards");
            DeathCurseTests.clear(helper);
            Fixtures.leave(player);
        }
        helper.succeed();
    }

    /** Every blow adds a minute, a death keeps what is left, and a death by that beast makes it stay. A win ends both. */
    @GameTest(maxTicks = 100)
    public void blowsAddTimeAndDeathMakesItStay(GameTestHelper helper) {
        ServerPlayer player = DeathCurseTests.victim(helper);
        blow(helper, GrudgeGoatModule.TYPE, player, 1);
        blow(helper, GrudgeGoatModule.TYPE, player, 2);
        blow(helper, ClingerModule.TYPE, player, 3);
        assertLeft(helper, player, GrudgeGoatModule.CURSE, 2400);
        assertLeft(helper, player, Affliction.CLINGER, 1200);
        helper.assertFalse(DeathCurse.isByKin(player), "It passes by itself, so no hunter should come sooner");
        ServerPlayer again = DeathCurseTests.dieBy(helper, EmberwolfModule.TYPE, player);
        assertLeft(helper, again, GrudgeGoatModule.CURSE, 2400);
        ServerPlayer last = DeathCurseTests.dieBy(helper, GrudgeGoatModule.TYPE, again);
        helper.assertTrue(last.getEffect(GrudgeGoatModule.CURSE.effect()).isInfiniteDuration(), "It should stay after a death");
        blow(helper, GrudgeGoatModule.TYPE, last, 1);
        helper.assertTrue(last.getEffect(GrudgeGoatModule.CURSE.effect()).isInfiniteDuration(), "Another blow should not change that");
        Fixtures.kill(last, Fixtures.beast(helper, PaleAdderModule.TYPE, 1, Fixtures.MIDDLE));
        helper.assertFalse(last.hasEffect(GrudgeGoatModule.CURSE.effect()) || last.hasEffect(Affliction.CLINGER.effect()), "A win should lift both");
        DeathCurse.prolong(last, GrudgeGoatModule.TYPE, 40);
        helper.runAfterDelay(65, () -> {
            helper.assertTrue(DeathCurse.of(last).stream().noneMatch(curse -> !curse.stays()) && !last.hasEffect(GrudgeGoatModule.CURSE.effect()),
                    "It should pass by itself");
            DeathCurseTests.done(helper, last);
        });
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

    /** The Clinger and the Horn Snail share Heavy Limbs, so what a blow of one left becomes the curse of the other. */
    @GameTest
    public void aSharedAfflictionIsNotGivenTwice(GameTestHelper helper) {
        ServerPlayer player = DeathCurseTests.victim(helper);
        blow(helper, ClingerModule.TYPE, player, 1);
        player = DeathCurseTests.dieBy(helper, HornSnailModule.TYPE, player);
        helper.assertValueEqual(DeathCurse.of(player).stream().map(DeathCurse.Curse::affliction).toList(),
                List.of(Optional.of(Affliction.CLINGER)), "afflictions");
        helper.assertTrue(DeathCurse.of(player).getFirst().stays(), "It should stay after a death");
        DeathCurseTests.done(helper, player);
    }

    /** Once for each kind, and no more than there are afflictions. */
    @GameTest
    public void cursesDontPileUp(GameTestHelper helper) {
        ServerPlayer player = DeathCurseTests.victim(helper);
        int[] sizes = new int[5];
        List<BeastType<?>> killers = List.of(RazorbackModule.TYPE, RazorbackModule.TYPE, RiptailModule.TYPE, ClingerModule.TYPE, EmberwolfModule.TYPE);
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
