package dev.spellbeasts.beast.switchtail;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.boss.Legs;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.test.Fixtures;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The Switchtail's rings, its trades, and how the two together are its undoing. */
public final class SwitchtailTests {
    /** 24 x 8 x 24 blocks of air. */
    private static final String ARENA = "spellbeasts_test:arena";
    private static final int SIZE = 24;
    private static final Vec3 PLAYER = new Vec3(12, 2, 5);
    private static final Vec3 BEAST = new Vec3(12, 2, 13);

    // Rings

    @GameTest(structure = ARENA, maxTicks = 60)
    public void aRingHurtsAndHoldsWhoeverStaysInIt(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Switchtail beast = attack(helper, player, Switchtail.SNARE);
        helper.runAtTickTime(20, () -> {
            helper.assertValueEqual(rings(helper).size(), 1, "rings");
            helper.assertFalse(rings(helper).getFirst().isLit(), "It should still be dull");
            helper.assertValueEqual(player.getHealth(), 20F, "health before it lights up");
        });
        helper.runAtTickTime(30, () -> {
            helper.assertValueEqual(player.getHealth(), 8F, "health after 12 damage");
            helper.assertTrue(player.hasEffect(MobEffects.SLOWNESS), "It should hold the player");
            done(helper, player, beast);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void aStepAsideIsEnough(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Switchtail beast = attack(helper, player, Switchtail.SNARE);
        Legs legs = new Legs(player);
        Vec3 aside = player.position().add(2, 0, 0);
        helper.onEachTick(() -> {
            if (Poses.attackTicks(beast) > 14 || beast.currentAttack() == null) {
                legs.walkTo(aside, 0, false);
            }
        });
        helper.runAtTickTime(40, () -> {
            helper.assertTrue(rings(helper).getFirst().isLit(), "It should be lit and wait");
            helper.assertValueEqual(player.getHealth(), 20F, "health beside the ring");
            done(helper, player, beast);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void aRingLeavesAloneWhoJumpsOverItAndItsMaker(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Switchtail beast = still(helper, player);
        TailRing over = TailRing.lay(helper.getLevel(), beast, helper.absoluteVec(PLAYER), Switchtail.SNARE, 1, 100);
        TailRing own = TailRing.lay(helper.getLevel(), beast, beast.position(), Switchtail.SNARE, 1, 100);
        Vec3 inTheAir = helper.absoluteVec(PLAYER.add(0, 0.8, 0));
        player.snapTo(inTheAir.x, inTheAir.y, inTheAir.z, 0, 0);
        helper.runAtTickTime(10, () -> {
            helper.assertTrue(over.isWhole() && own.isWhole(), "Both should still lie there");
            helper.assertFalse(beast.isOpen(), "It walks over its own rings");
            Vec3 down = helper.absoluteVec(PLAYER);
            player.snapTo(down.x, down.y, down.z, 0, 0);
        });
        helper.runAtTickTime(13, () -> {
            helper.assertValueEqual(player.getHealth(), 8F, "health after landing in it");
            done(helper, player, beast);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void ringsGoOutWithTheirMaker(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Switchtail beast = still(helper, player);
        TailRing.lay(helper.getLevel(), beast, helper.absoluteVec(new Vec3(5, 2, 12)), Switchtail.SNARE, 1, 1000);
        helper.runAtTickTime(5, beast::discard);
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(rings(helper).isEmpty(), "A ring without a Switchtail");
            done(helper, player, beast);
        });
    }

    // Trades

    @GameTest(structure = ARENA, maxTicks = 80)
    public void aTradeSwapsBothAndLeavesARingUnderYou(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Switchtail beast = attack(helper, player, Switchtail.SWAP);
        Vec3 mine = player.position();
        Vec3 its = beast.position();
        helper.runAtTickTime(25, () -> helper.assertTrue(player.position().distanceTo(mine) < 0.1, "Too early"));
        helper.runAtTickTime(34, () -> {
            helper.assertTrue(player.position().distanceTo(its) < 0.6, "The player should be where it was");
            helper.assertTrue(beast.position().distanceTo(mine) < 0.6, "It should be where the player was");
            helper.assertFalse(beast.isOpen(), "There was no ring to catch it");
            helper.assertValueEqual(player.getHealth(), 20F, "health right after the trade");
        });
        helper.runAtTickTime(46, () -> {
            helper.assertValueEqual(player.getHealth(), 7F, "health of someone who stays there");
            done(helper, player, beast);
        });
    }

    /** Whoever counts the lit rings of its tail knows when a trade comes. */
    @GameTest(structure = ARENA, maxTicks = 1500)
    public void itsTailTellsWhenATradeComes(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Switchtail beast = still(helper, player);
        beast.setNoAi(false);
        int[] before = {0};
        Set<Integer> seen = new HashSet<>();
        helper.onEachTick(() -> {
            player.setHealth(20);
            player.removeAllEffects();
            boolean trades = beast.currentAttack() == Switchtail.SWAP;
            if (trades && beast.isWindingUp() && Poses.attackTicks(beast) > 1) {
                helper.assertValueEqual(beast.charge(), 3, "lit rings while it trades");
                helper.assertTrue(before[0] >= 2, "Two should have been lit before that, not " + before[0]);
            } else if (!trades) {
                before[0] = beast.charge();
            }
            seen.add(beast.charge());
            if (seen.containsAll(Set.of(0, 1, 2, 3))) {
                done(helper, player, beast);
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 40)
    public void itLeapsWithItsClaws(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Switchtail beast = still(helper, player);
        // On the side to which it looks already.
        Vec3 near = helper.absoluteVec(BEAST.add(0, 0, 3.6));
        player.snapTo(near.x, near.y, near.z, 0, 0);
        beast.setNoAi(false);
        Poses.attack(beast, Switchtail.SCRATCH);
        helper.runAtTickTime(20, () -> {
            helper.assertValueEqual(player.getHealth(), 10F, "health of someone who stands further away than its arms reach");
            done(helper, player, beast);
        });
    }

    /** Its trick, with the ring that it has thrown itself. */
    @GameTest(structure = ARENA, maxTicks = 80)
    public void besideItsRingATradeCatchesIt(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Switchtail beast = attack(helper, player, Switchtail.SWAP);
        TailRing.lay(helper.getLevel(), beast, helper.absoluteVec(new Vec3(3, 2, 20)), Switchtail.SNARE, 1, 1000);
        beast.remember(TailRing.lay(helper.getLevel(), beast, player.position().add(1.8, 0, 0), Switchtail.SNARE, 1, 1000));
        helper.runAtTickTime(26, () -> helper.assertValueEqual(player.getHealth(), 20F, "health beside the ring"));
        helper.runAtTickTime(34, () -> helper.assertTrue(beast.isOpen(), "Its own ring should have caught it"));
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(beast.isOpen(), "It should still be caught");
            helper.assertValueEqual(player.getHealth(), 20F, "There should be no ring under the player this time");
            done(helper, player, beast);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void behindAWallNobodyIsTraded(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Switchtail beast = attack(helper, player, Switchtail.SWAP);
        Vec3 mine = player.position();
        helper.runAtTickTime(20, () -> BlockPos.betweenClosed(8, 2, 8, 16, 5, 8).forEach(pos -> helper.setBlock(pos, Blocks.STONE)));
        helper.runAtTickTime(40, () -> {
            helper.assertTrue(player.position().distanceTo(mine) < 0.1, "It can't see the player");
            done(helper, player, beast);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void nobodyIsTradedOverLava(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        BlockPos.betweenClosed(11, 1, 12, 13, 1, 14).forEach(pos -> helper.setBlock(pos, Blocks.LAVA));
        Switchtail beast = still(helper, player);
        beast.setNoGravity(true);
        beast.setNoAi(false);
        Poses.attack(beast, Switchtail.SWAP);
        Vec3 mine = player.position();
        helper.runAtTickTime(40, () -> {
            helper.assertTrue(player.position().distanceTo(mine) < 0.1, "The player would be in lava now");
            done(helper, player, beast);
        });
    }

    // The whole fight

    @GameTest(structure = ARENA, maxTicks = 1500)
    public void anOrdinaryOneNeverUsesTheRareAttacks(GameTestHelper helper) {
        fight(helper, false, Set.of(Switchtail.SNARE, Switchtail.SWAP));
    }

    @GameTest(structure = ARENA, maxTicks = 3000)
    public void aRareOneUsesAllOfThem(GameTestHelper helper) {
        fight(helper, true, Set.of(Switchtail.SNARE, Switchtail.SWAP, Switchtail.CAGE, Switchtail.LASH, Switchtail.JUGGLE));
    }

    /** Goes after it for a while, so that all distances occur. */
    private static void fight(GameTestHelper helper, boolean isRare, Set<Attack> expected) {
        ServerPlayer player = arena(helper);
        Switchtail beast = helper.spawn(SwitchtailModule.TYPE.entity(), BEAST);
        beast.setBeastLevel(3);
        beast.setRare(isRare);
        beast.setTarget(player);
        Legs legs = new Legs(player);
        Set<Attack> seen = new HashSet<>();
        int[] ticks = {0};
        helper.onEachTick(() -> {
            player.setHealth(20);
            player.removeAllEffects();
            // Now near to it, now away from it.
            boolean isNear = ticks[0]++ % 300 < 150;
            legs.walkTo(isNear ? beast.position() : helper.absoluteVec(new Vec3(12, 2, 12)), isNear ? 1.5 : 0, false);
            if (beast.currentAttack() != null) {
                seen.add(beast.currentAttack());
                helper.assertTrue(isRare || !SwitchtailModule.TYPE.rareAttacks().contains(beast.currentAttack()),
                        "Only a rare one has " + beast.currentAttack().name());
            }
            if (ticks[0] > 900 && seen.containsAll(expected)) {
                done(helper, player, beast);
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 100)
    public void theCageHasOneWayOut(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Switchtail beast = still(helper, player);
        beast.setRare(true);
        beast.setNoAi(false);
        Poses.attack(beast, Switchtail.CAGE);
        helper.runAtTickTime(30, () -> helper.assertValueEqual(rings(helper).size(), 5, "rings around the player"));
        helper.runAtTickTime(44, () -> {
            helper.assertValueEqual(rings(helper).size(), 6, "rings with the one in the middle");
            helper.assertValueEqual(player.getHealth(), 20F, "health in the middle until that one is lit");
        });
        helper.runAtTickTime(62, () -> {
            helper.assertTrue(player.getHealth() < 20, "Whoever stays in the middle is caught");
            done(helper, player, beast);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void theLashIsForJumping(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        ServerPlayer jumper = Fixtures.player(helper, new Vec3(9, 2, 13));
        Switchtail beast = still(helper, player);
        beast.setRare(true);
        beast.setNoAi(false);
        Vec3 near = helper.absoluteVec(new Vec3(15, 2, 13));
        player.snapTo(near.x, near.y, near.z, 0, 0);
        Legs legs = new Legs(player);
        Legs jumping = new Legs(jumper);
        Poses.attack(beast, Switchtail.LASH);
        helper.onEachTick(() -> {
            legs.walkTo(player.position(), 0, false);
            jumping.walkTo(jumper.position(), 0, Poses.attackTicks(beast) == 21);
        });
        helper.runAtTickTime(45, () -> {
            helper.assertTrue(player.getHealth() < 20, "Whoever stands is hit");
            helper.assertValueEqual(jumper.getHealth(), 20F, "health of the one who jumps");
            Fixtures.leave(jumper);
            done(helper, player, beast);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 400)
    public void atLowHealthItTradesTwiceInARow(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Switchtail beast = attack(helper, player, Switchtail.SWAP);
        beast.setHealth(5);
        helper.runAtTickTime(45, () -> helper.assertTrue(beast.currentAttack() == Switchtail.SWAP && beast.isWindingUp(), "It should wind up again"));
        helper.runAtTickTime(88, () -> {
            helper.assertFalse(beast.currentAttack() == Switchtail.SWAP && beast.isWindingUp(), "But not a third time");
            done(helper, player, beast);
        });
    }

    @GameTest
    public void itLeavesEssence(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        Fixtures.kill(player, Fixtures.beast(helper, SwitchtailModule.TYPE, 3, Fixtures.MIDDLE.add(1, 0, 0)));
        helper.assertTrue(Fixtures.count(helper, ModItems.BEAST_ESSENCE) >= 4, "Too little essence");
        Fixtures.leave(player);
        helper.succeed();
    }

    // Helpers

    private static ServerPlayer arena(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, SIZE - 1, 1, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        return Fixtures.player(helper, PLAYER);
    }

    /** At level III, after the player, and without a will of its own. */
    private static Switchtail still(GameTestHelper helper, ServerPlayer player) {
        Switchtail beast = (Switchtail) Fixtures.beast(helper, SwitchtailModule.TYPE, 3, BEAST);
        beast.setTarget(player);
        return beast;
    }

    /** In the first tick of this attack. */
    private static Switchtail attack(GameTestHelper helper, ServerPlayer player, Attack attack) {
        Switchtail beast = still(helper, player);
        beast.setNoAi(false);
        Poses.attack(beast, attack);
        return beast;
    }

    private static List<TailRing> rings(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(TailRing.class, helper.getBounds());
    }

    private static void done(GameTestHelper helper, ServerPlayer player, Switchtail beast) {
        beast.discard();
        Fixtures.leave(player);
        helper.succeed();
    }
}
