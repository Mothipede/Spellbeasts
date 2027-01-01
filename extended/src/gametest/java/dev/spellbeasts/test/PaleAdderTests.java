package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.paleadder.PaleAdder;
import dev.spellbeasts.beast.paleadder.PaleAdderModule;
import dev.spellbeasts.curse.DeathCurse;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Arena.CENTRE;

/** The Pale Adder's fight and its curse, as {@code docs/FIGHTS.md} describes them. */
public final class PaleAdderTests {
    private static final Attack STRIKE = Arena.attack(PaleAdderModule.TYPE, "strike");
    private static final Attack SPIT = Arena.attack(PaleAdderModule.TYPE, "spit");
    private static final Attack FANGS = Arena.attack(PaleAdderModule.TYPE, "fangs");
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
            Fixtures.assertTook(helper, player, PaleAdderModule.TYPE, 10, "health after the bite");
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

    /** One of the five drops flies straight ahead, and between two of them there is room. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void spitLeavesGaps(GameTestHelper helper) {
        ServerPlayer straightAhead = Arena.enter(helper);
        Vec3 mouth = CENTRE.add(0, 0, -5);
        ServerPlayer inTheGap = Fixtures.player(helper, mouth.add(new Vec3(0, 0, 6).yRot((float) Math.toRadians(30))));
        Poses.attack(Arena.hunter(helper, PaleAdderModule.TYPE, straightAhead, mouth.add(0, 0, -0.9)), SPIT);
        helper.runAfterDelay(SPIT.length() - 1, () -> {
            Fixtures.assertTook(helper, straightAhead, PaleAdderModule.TYPE, 9, "health of the one straight ahead");
            helper.assertValueEqual(inTheGap.getHealth(), 20F, "health of the one in the gap");
            Fixtures.leave(straightAhead);
            Fixtures.leave(inTheGap);
            helper.succeed();
        });
    }

    /** Its teeth come out in front of somebody and stab. One step is enough, to the side or back, but not half a one. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 120)
    public void fangsStabFromTheFront(GameTestHelper helper) {
        ServerPlayer stands = Arena.enter(helper);
        ServerPlayer toTheSide = Arena.enter(helper);
        ServerPlayer back = Arena.enter(helper);
        ServerPlayer barely = Arena.enter(helper);
        PaleAdder adder = Arena.hunter(helper, PaleAdderModule.TYPE, stands, CENTRE.add(0, 0, -5));
        Poses.attack(adder, FANGS);
        helper.runAfterDelay(FANGS.windUp() + 4, () -> {
            helper.assertValueEqual(stands.getHealth(), 20F, "health while the dust still runs");
            move(helper, toTheSide, CENTRE.add(1.3, 0, 0.3));
            move(helper, barely, CENTRE.add(0.5, 0, 0));
            move(helper, back, CENTRE.add(0, 0, 1.2));
        });
        helper.runAfterDelay(FANGS.windUp() + FANGS.active(), () -> {
            Fixtures.assertTook(helper, stands, PaleAdderModule.TYPE, 13, "health of who stays");
            helper.assertValueEqual(toTheSide.getHealth(), 20F, "health of who steps aside");
            Fixtures.assertTook(helper, barely, PaleAdderModule.TYPE, 13, "health of who barely moves");
            helper.assertValueEqual(back.getHealth(), 20F, "health of who steps back");
            Fixtures.leave(stands);
            Fixtures.leave(toTheSide);
            Fixtures.leave(back);
            Fixtures.leave(barely);
            helper.succeed();
        });
    }

    private static void move(GameTestHelper helper, ServerPlayer player, Vec3 to) {
        player.snapTo(helper.absoluteVec(to));
    }

    /** As after a strike. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 120)
    public void headIsPinnedWhileItsTeethStick(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        PaleAdder adder = Arena.hunter(helper, PaleAdderModule.TYPE, player, CENTRE.add(0, 0, -5));
        Poses.attack(adder, FANGS);
        helper.runAfterDelay(FANGS.windUp() + 20, () -> {
            player.setOnGround(false);
            player.fallDistance = 1;
            move(helper, player, CENTRE.add(0, 0.8, -2.7));
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(adder.isOpen(), "It should be pinned");
            Fixtures.leave(player);
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 80)
    public void dartReachesWhoKeepsAway(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        PaleAdder adder = Arena.hunter(helper, PaleAdderModule.TYPE, player, CENTRE.add(0, 0, -8));
        Poses.attack(adder, DART);
        helper.runAfterDelay(DART.length() - 1, () -> {
            Fixtures.assertTook(helper, player, PaleAdderModule.TYPE, 9, "health after the dart");
            helper.assertTrue(player.hasEffect(PaleAdderModule.CURSE.effect()), "Every blow leaves the curse");
            Fixtures.leave(player);
            helper.succeed();
        });
    }
}
