package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.paleadder.PaleAdder;
import dev.spellbeasts.beast.paleadder.PaleAdderModule;
import dev.spellbeasts.curse.DeathCurse;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

import static dev.spellbeasts.test.Arena.CENTRE;

/** The Pale Adder's fight and its curse, as {@code docs/FIGHTS.md} describes them. */
public final class PaleAdderTests {
    private static final Attack STRIKE = Arena.attack(PaleAdderModule.TYPE, "strike");
    private static final Attack SWEEP = Arena.attack(PaleAdderModule.TYPE, "sweep");
    private static final Attack DART = Arena.attack(PaleAdderModule.TYPE, "dart");

    /** The bite does its damage once, after the wind-up. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void strikeBitesAndCurses(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        PaleAdder adder = Arena.hunter(helper, PaleAdderModule.TYPE, player, CENTRE.add(0, 0, -3));
        Poses.attack(adder, STRIKE);
        long start = helper.getTick();
        helper.onEachTick(() -> helper.assertTrue(player.getHealth() == 20 || helper.getTick() - start >= STRIKE.windUp(), "It hit too soon"));
        helper.runAfterDelay(STRIKE.windUp() + STRIKE.active() + 21, () -> {
            helper.assertValueEqual(player.getHealth(), 8F, "health after the bite");
            helper.assertTrue(player.hasEffect(PaleAdderModule.CURSE.effect()), "It should leave its curse");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Everything heals half as much, until an adder is beaten. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void openWoundsHealBadly(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        DeathCurse.prolong(player, PaleAdderModule.TYPE, 1200);
        helper.runAfterDelay(21, () -> {
            player.setHealth(4);
            player.heal(6);
            helper.assertValueEqual(player.getHealth(), 7F, "health after healing by 6");
            Fixtures.kill(player, Fixtures.beast(helper, PaleAdderModule.TYPE, 1, CENTRE.add(4, 0, 0)));
            player.heal(6);
            helper.assertValueEqual(player.getHealth(), 13F, "health after healing by 6 without the curse");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** After a miss its head can be jumped on. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void jumpOnItsHeadPinsItDown(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        PaleAdder adder = missed(helper, player);
        helper.runAfterDelay(STRIKE.windUp() + STRIKE.active() + 4, () -> {
            helper.assertFalse(adder.isOpen(), "Missing alone doesn't open it");
            Arena.stand(helper, player, CENTRE.add(0, 0.9, -0.3));
            player.setOnGround(false);
            player.fallDistance = 0.4F;
        });
        helper.runAfterDelay(STRIKE.windUp() + STRIKE.active() + 6, () -> {
            helper.assertTrue(adder.isOpen() && Fixtures.trickWorked(adder), "It should be pinned down");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Only to stand beside its head does nothing. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void standingAtItsHeadDoesNothing(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        PaleAdder adder = missed(helper, player);
        helper.runAfterDelay(STRIKE.windUp() + STRIKE.active() + 4, () -> {
            Arena.stand(helper, player, CENTRE.add(0, 0, -0.3));
            player.setOnGround(true);
        });
        helper.runAfterDelay(STRIKE.length() - 1, () -> {
            helper.assertFalse(adder.isOpen(), "It takes a jump");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** One that strikes at the middle of the arena, where nobody is any more. */
    private static PaleAdder missed(GameTestHelper helper, ServerPlayer player) {
        PaleAdder adder = Arena.hunter(helper, PaleAdderModule.TYPE, player, CENTRE.add(0, 0, -3));
        Poses.attack(adder, STRIKE);
        helper.runAfterDelay(STRIKE.windUp() - 3, () -> Arena.stand(helper, player, CENTRE.add(4, 0, 0)));
        return adder;
    }

    /** The tail goes all the way round, but close over the ground. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void sweepCanBeJumpedOver(GameTestHelper helper) {
        ServerPlayer stands = Arena.enter(helper);
        ServerPlayer jumps = Fixtures.player(helper, CENTRE.add(0, 0, -4));
        PaleAdder adder = Arena.hunter(helper, PaleAdderModule.TYPE, stands, CENTRE.add(0, 0, -2));
        Poses.attack(adder, SWEEP);
        for (int i = -1; i <= SWEEP.active(); i++) {
            helper.runAfterDelay(SWEEP.windUp() + i, () -> Arena.stand(helper, jumps, CENTRE.add(0, 0.8, -4)));
        }
        helper.runAfterDelay(SWEEP.length() - 1, () -> {
            helper.assertValueEqual(stands.getHealth(), 11F, "health of the one who stood there");
            helper.assertValueEqual(jumps.getHealth(), 20F, "health of the one who jumped");
            Fixtures.leave(stands);
            Fixtures.leave(jumps);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void dartReachesWhoKeepsAway(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        PaleAdder adder = Arena.hunter(helper, PaleAdderModule.TYPE, player, CENTRE.add(0, 0, -8));
        Poses.attack(adder, DART);
        helper.runAfterDelay(DART.length() - 1, () -> {
            helper.assertValueEqual(player.getHealth(), 9F, "health after the dart");
            helper.assertTrue(player.hasEffect(PaleAdderModule.CURSE.effect()), "Every blow leaves the curse");
            Fixtures.leave(player);
            helper.succeed();
        });
    }
}
