package dev.spellbeasts.beast.kitefox;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.test.Fixtures;
import dev.spellbeasts.test.Legs;
import dev.spellbeasts.test.RareFights;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The Kitefox's fight. It decides everything itself, and the player only does what a real one can. */
public final class KitefoxTests {
    /** 24 x 8 x 24 blocks of air. */
    static final String ARENA = "spellbeasts_test:arena";
    private static final int SIZE = 24;
    static final Vec3 CENTRE = new Vec3(12, 2, 12);
    private static final Vec3 START = new Vec3(12, 2, 5);
    /** As far as a sword reaches. */
    private static final double REACH = 3;

    @GameTest(structure = ARENA, maxTicks = 200)
    public void theGustThrowsWhoeverStaysOnTheGround(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Kitefox fox = fox(helper, player, 3);
        Legs legs = new Legs(player);
        helper.onEachTick(() -> {
            boolean isThrown = player.getDeltaMovement().y > 0.4;
            helper.assertValueEqual(isThrown, player.getHealth() < 20, "thrown and hurt at the same time");
            if (isThrown) {
                helper.assertTrue(fox.currentAttack() == Kitefox.GUST && !fox.isWindingUp(), "Only the gust itself may do that");
                helper.assertValueEqual(player.getHealth(), 13F, "health after the gust");
                Fixtures.leave(player);
                helper.succeed();
                return;
            }
            legs.walkTo(player.position(), 0, false);
        });
    }

    /** Its whole trick, with every step of the way done as a player would. */
    @GameTest(structure = ARENA, maxTicks = 300)
    public void aJumpIntoTheGustLeadsAboveItAndABlowFromThereDropsIt(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Kitefox fox = fox(helper, player, 3);
        Legs legs = new Legs(player);
        int[] blowing = {0};
        boolean[] isRiding = {false};
        int[] sinceTheBlow = {0};
        helper.onEachTick(() -> {
            if (sinceTheBlow[0] > 0) {
                if (++sinceTheBlow[0] == 30) {
                    helper.assertTrue(fox.isOpen() && fox.onGround() && !fox.isGliding(), "It should lie on the ground");
                    Fixtures.leave(player);
                    helper.succeed();
                }
                return;
            }
            isRiding[0] |= player.getDeltaMovement().y > 0.6;
            if (!isRiding[0]) {
                // It sees the wind come, and jumps a moment later.
                blowing[0] = fox.currentAttack() == Kitefox.GUST && !fox.isWindingUp() ? blowing[0] + 1 : 0;
                legs.walkTo(player.position(), 0, blowing[0] > 4);
                return;
            }
            helper.assertValueEqual(player.getHealth(), 20F, "health of a rider");
            fly(player);
            if (player.getY() > fox.getY(0.5) + 0.3 && player.getEyePosition().distanceTo(fox.getBoundingBox().getCenter()) < REACH) {
                player.attack(fox);
                helper.assertTrue(fox.isOpen(), "A blow from above should knock it down");
                sinceTheBlow[0] = 1;
            }
            helper.assertFalse(player.onGround(), "The ride ended before the fox was in reach");
        });
    }

    @GameTest(structure = ARENA, maxTicks = 100)
    public void aBlowFromBelowOnlyHurts(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Kitefox fox = (Kitefox) Fixtures.beast(helper, KitefoxModule.TYPE, 3, CENTRE.add(0, 1.5, 1.5));
        fox.setNoGravity(true);
        fox.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2);
        helper.assertTrue(fox.getHealth() < fox.getMaxHealth() && !fox.isOpen(), "It should be hurt and nothing else");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Between two gusts there is one other attack, or the updraft and one more, and a dive after every gust that hit. */
    @GameTest(structure = ARENA, maxTicks = 2500)
    public void aGustBeginsEveryRound(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Kitefox fox = fox(helper, player, 3);
        Legs legs = new Legs(player);
        List<Attack> attacks = new ArrayList<>();
        Attack[] last = {null};
        boolean[] wasHit = {false};
        helper.onEachTick(() -> {
            Attack now = fox.currentAttack();
            if (now != null && now != last[0]) {
                boolean isGustNext = attacks.isEmpty() || attacks.getLast() != Kitefox.GUST && attacks.getLast() != Kitefox.UPDRAFT;
                helper.assertTrue(isGustNext == (now == Kitefox.GUST), "After " + attacks + " came " + now.name());
                helper.assertFalse(wasHit[0] && last[0] == null && now == Kitefox.WHIRL, "It should dive after someone in the air");
                attacks.add(now);
                wasHit[0] = false;
            }
            last[0] = now;
            wasHit[0] |= now == Kitefox.GUST && player.getHealth() < 20;
            // Hops whenever it can, so that some gusts miss and there is time for a whirl.
            legs.walkTo(player.position(), 0, attacks.size() % 3 == 1);
            player.setHealth(20);
            player.damageCooldownTime = 0;
            if (attacks.size() >= 20) {
                helper.assertTrue(attacks.contains(Kitefox.DIVE) && attacks.contains(Kitefox.WHIRL), "Only " + attacks);
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 400)
    public void atLowHealthItDivesTwiceInARow(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        // Too low for the whirl.
        Kitefox fox = fox(helper, player, 2);
        fox.setHealth(5);
        Legs legs = new Legs(player);
        int[] dives = {0};
        boolean[] wasWindingUp = {false};
        helper.onEachTick(() -> {
            boolean isDiving = fox.currentAttack() == Kitefox.DIVE;
            if (isDiving && fox.isWindingUp() && !wasWindingUp[0]) {
                dives[0]++;
            }
            wasWindingUp[0] = isDiving && fox.isWindingUp();
            legs.walkTo(player.position(), 0, false);
            player.setHealth(20);
            if (dives[0] > 0 && !isDiving) {
                helper.assertValueEqual(dives[0], 2, "dives in a row");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    // The rare one

    @GameTest(structure = ARENA, maxTicks = 5000)
    public void aRareOneHasOneMoreAttack(GameTestHelper helper) {
        RareFights.assertUsesAll(helper, KitefoxModule.TYPE, true, 4800);
    }

    @GameTest(structure = ARENA, maxTicks = 1700)
    public void aUsualOneNeverUsesThem(GameTestHelper helper) {
        RareFights.assertUsesAll(helper, KitefoxModule.TYPE, false, 1600);
    }

    @GameTest(structure = ARENA, maxTicks = 100)
    public void thereIsRoomBetweenTheBladesOfWind(GameTestHelper helper) {
        ServerPlayer inTheWay = arena(helper);
        Vec3 from = CENTRE.add(0, 0, -7);
        ServerPlayer between = Fixtures.player(helper, from.add(Vec3.directionFromRotation(0, Kitefox.RAZOR_ANGLE / 2F).scale(9)));
        Kitefox fox = fox(helper, inTheWay, 3);
        fox.setRare(true);
        Poses.attack(fox, Kitefox.RAZOR);
        helper.runAfterDelay(Kitefox.RAZOR.windUp() + Kitefox.RAZOR_OUT + 1, () -> {
            helper.assertTrue(inTheWay.getHealth() < 20, "The middle blade should hit");
            helper.assertValueEqual(between.getHealth(), 20F, "health between two blades");
            inTheWay.setHealth(20);
            inTheWay.damageCooldownTime = 0;
        });
        helper.runAfterDelay(Kitefox.RAZOR.windUp() + Kitefox.RAZOR.active(), () -> {
            helper.assertTrue(inTheWay.getHealth() < 20, "They should have come back through its target");
            Fixtures.leave(inTheWay);
            Fixtures.leave(between);
            helper.succeed();
        });
    }

    /** A column hurts whoever is in it when it breaks out, throws them high up, and then the fall hurts in full, but only once. */
    @GameTest(structure = ARENA, maxTicks = 160, skyAccess = true)
    public void aColumnOfWindThrowsItsTargetUpAndTheFallHurts(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        // As after a ride on its gust, which softens a fall.
        player.setIgnoreFallDamageFromCurrentImpulse(true, player.position());
        fallsFromAColumn(helper, player, () -> { }, Kitefox.UPDRAFT.damage());
    }

    /** Whoever steps into one later is only hurt by the fall. */
    @GameTest(structure = ARENA, maxTicks = 160, skyAccess = true)
    public void aColumnOfWindAlsoThrowsWhoeverStepsIntoIt(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        fallsFromAColumn(helper, player, () -> player.snapTo(helper.absoluteVec(CENTRE).add(0, 0, 6)), 0);
    }

    private static void fallsFromAColumn(GameTestHelper helper, ServerPlayer player, Runnable atBreakOut, float blow) {
        Kitefox fox = fox(helper, player, 3);
        Poses.attack(fox, Kitefox.UPDRAFT);
        Legs legs = new Legs(player);
        Vec3 centre = player.position();
        int breaksOut = Kitefox.UPDRAFT.windUp();
        double[] highest = {0};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            if (tick == breaksOut - 2) {
                helper.assertValueEqual(player.getHealth(), 20F, "health during the wind-up");
                atBreakOut.run();
            } else if (tick == breaksOut + 4) {
                fox.removeFreeWill();
                helper.assertValueEqual(player.getHealth(), 20 - blow, "health after the blow");
            }
            legs.drift();
            legs.walkTo(tick < breaksOut + 4 ? player.position() : centre, 0, false);
            highest[0] = Math.max(highest[0], player.getY() - centre.y);
        });
        helper.runAfterDelay(breaksOut + Kitefox.UPDRAFT_STANDS, () -> {
            helper.assertTrue(highest[0] > 9 && highest[0] < 12, "Thrown " + highest[0] + " blocks up");
            helper.assertValueEqual(player.getHealth(), 20 - blow - 7, "health after the fall");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void leavesWindCharges(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        Fixtures.floor(helper);
        Fixtures.kill(player, Fixtures.beast(helper, KitefoxModule.TYPE, 3, Fixtures.MIDDLE));
        int charges = Fixtures.count(helper, Items.WIND_CHARGE);
        int membranes = Fixtures.count(helper, Items.PHANTOM_MEMBRANE);
        helper.assertTrue(charges >= 2 && charges <= 4, charges + " wind charges");
        helper.assertTrue(membranes <= 1, membranes + " membranes");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** A stone floor all over the arena, and a player in the middle of it. */
    static ServerPlayer arena(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, SIZE - 1, 1, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        return Fixtures.player(helper, CENTRE);
    }

    static Kitefox fox(GameTestHelper helper, ServerPlayer player, int level) {
        Kitefox fox = helper.spawn(KitefoxModule.TYPE.entity(), START);
        fox.setBeastLevel(level);
        fox.setTarget(player);
        return fox;
    }

    /** One tick in the air with the speed that something has given this player, as the player's own game does it. */
    private static void fly(ServerPlayer player) {
        Vec3 way = player.getDeltaMovement();
        player.move(MoverType.SELF, way);
        // The game's own numbers for a player.
        player.setDeltaMovement(way.x * 0.91, (way.y - 0.08) * 0.98, way.z * 0.91);
    }
}
