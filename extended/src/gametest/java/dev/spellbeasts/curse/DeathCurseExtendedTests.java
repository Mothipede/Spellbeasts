package dev.spellbeasts.curse;

import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.gluttonhound.GluttonHoundModule;
import dev.spellbeasts.beast.gonecat.GoneCatModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.beast.riptail.RiptailModule;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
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
        for (BeastType<?> hunter : List.of(ClingerModule.TYPE, GoneCatModule.TYPE, GluttonHoundModule.TYPE)) {
            ServerPlayer player = DeathCurseTests.victim(helper);
            speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
            player = DeathCurseTests.dieBy(helper, hunter, player);
            Affliction affliction = DeathCurse.of(player).getFirst().affliction().orElseThrow();
            helper.assertValueEqual(affliction.getSerializedName(), hunter.id().getPath(), "affliction");
            helper.assertTrue(DeathCurse.isByKin(player), "The next hunter should come sooner");
            boolean isClinger = affliction == Affliction.CLINGER;
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed * (isClinger ? 0.85 : 1)) < 0.001, "speed");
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
