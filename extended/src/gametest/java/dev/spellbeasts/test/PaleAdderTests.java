package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.paleadder.PaleAdder;
import dev.spellbeasts.beast.paleadder.PaleAdderModule;
import dev.spellbeasts.curse.DeathCurse;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Arena.CENTRE;

/** The Pale Adder's fight and its curse, as {@code docs/FIGHTS.md} describes them. */
public final class PaleAdderTests {
    private static final Attack STRIKE = Arena.attack(PaleAdderModule.TYPE, "strike");
    private static final Attack SPIT = Arena.attack(PaleAdderModule.TYPE, "spit");
    private static final Attack SWALLOW = Arena.attack(PaleAdderModule.TYPE, "swallow");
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

    /** It takes somebody into its mouth, gulps three times, and spits them out. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 130)
    public void swallowsAndSpitsOut(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        PaleAdder adder = Arena.hunter(helper, PaleAdderModule.TYPE, player, CENTRE.add(0, 0, -2.6));
        Poses.attack(adder, SWALLOW);
        // The clock of this player doesn't run.
        helper.onEachTick(() -> player.damageCooldownTime = 0);
        helper.runAfterDelay(SWALLOW.windUp() + 8, () -> helper.assertTrue(player.getVehicle() == adder, "They should be in its mouth"));
        helper.runAfterDelay(SWALLOW.windUp() + SWALLOW.active() + 2, () -> {
            helper.assertFalse(player.isPassenger(), "It should have spat them out");
            Fixtures.assertTook(helper, player, PaleAdderModule.TYPE, 14, "health after the snap and three gulps");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Three blows from inside, and it lets go and lies open. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 130)
    public void whoHitsItFromInsideGetsOut(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        PaleAdder adder = Arena.hunter(helper, PaleAdderModule.TYPE, player, CENTRE.add(0, 0, -2.6));
        Poses.attack(adder, SWALLOW);
        float health = adder.getHealth();
        helper.onEachTick(() -> {
            if (player.isPassenger()) {
                player.doTick();
                // A new one every half a second, which the swing of a bare hand needs.
                if (player.tickCount % 10 == 0) {
                    player.swing(InteractionHand.MAIN_HAND, player.getMainHandItem().getAttackAnimation(), false);
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(adder.isOpen(), "It should choke");
            helper.assertFalse(player.isPassenger(), "It should have spat them out");
            helper.assertTrue(adder.getHealth() < health, "The blows should have hurt it");
            helper.assertTrue(player.getHealth() > 6, "They should get off lightly");
            Fixtures.leave(player);
        });
    }

    @GameTest
    public void wallsDoNotChokeWhoIsInItsMouth(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 4));
        PaleAdder adder = helper.spawnWithNoFreeWill(PaleAdderModule.TYPE.entity(), new Vec3(4, 2, 4));
        DamageSource wall = helper.getLevel().damageSources().inWall();
        player.startRiding(adder, true, false);
        helper.assertFalse(player.hurtServer(helper.getLevel(), wall, 1), "Its head goes through walls, and they can't help it");
        player.stopRiding();
        helper.assertTrue(player.hurtServer(helper.getLevel(), wall, 1), "Everybody else chokes as always");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** To sneak is enough. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 130)
    public void whoSneaksSlipsOut(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        PaleAdder adder = Arena.hunter(helper, PaleAdderModule.TYPE, player, CENTRE.add(0, 0, -2.6));
        Poses.attack(adder, SWALLOW);
        // What the game does when somebody sneaks on a horse.
        helper.runAfterDelay(SWALLOW.windUp() + 10, player::stopRiding);
        helper.runAfterDelay(SWALLOW.windUp() + 14, () -> helper.assertFalse(adder.isVehicle(), "Its mouth should be empty"));
        helper.runAfterDelay(SWALLOW.windUp() + SWALLOW.active(), () -> {
            Fixtures.assertTook(helper, player, PaleAdderModule.TYPE, 3.5F, "health after the snap alone");
            Fixtures.leave(player);
            helper.succeed();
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
