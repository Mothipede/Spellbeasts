package dev.spellbeasts.beast.squid;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.test.Fixtures;
import dev.spellbeasts.test.Legs;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The Inkhook's fight, on a dry floor without any water near, and in deep water. */
public final class SquidTests {
    /** 24 x 8 x 24 blocks of air. */
    private static final String ARENA = "spellbeasts_test:arena";
    private static final int SIZE = 24;
    /** Where it begins. */
    private static final Vec3 SQUID = new Vec3(12, 1, 8);
    private static final float HEALTH = Fixtures.healthOf(SquidModule.TYPE);

    // The tentacle

    @GameTest(structure = ARENA, maxTicks = 80)
    public void theTentacleHitsWhoeverStandsStill(GameTestHelper helper) {
        ServerPlayer player = onLand(helper, 5);
        Squid squid = squid(helper, player, false);
        Poses.attack(squid, Squid.LASH);
        helper.runAfterDelay(Squid.LASH.windUp() - 1, () -> helper.assertValueEqual(player.getHealth(), 20F, "health before the blow"));
        helper.runAfterDelay(Squid.LASH.windUp() + 5, () -> {
            helper.assertValueEqual(player.getHealth(), 4F, "health after the blow");
            end(helper, player);
        });
    }

    /** The trick from start to end, as a player does it. */
    @GameTest(structure = ARENA, maxTicks = 200)
    public void strikingTheStuckEndOpensIt(GameTestHelper helper) {
        ServerPlayer player = onLand(helper, 5);
        Squid squid = squid(helper, player, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        Legs legs = new Legs(player);
        Poses.attack(squid, Squid.LASH);
        // Out of its line as soon as the aim is fixed.
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            legs.walkTo(helper.absoluteVec(new Vec3(tick < Squid.LASH.windUp() - 5 ? 12 : 14.2, 1, 13)), 0.1, false);
        });
        helper.runAfterDelay(Squid.LASH.windUp() + 8, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health after stepping aside");
            SquidClub club = club(helper);
            helper.assertTrue(club != null, "The hooks should be stuck");
            helper.assertTrue(player.distanceTo(club) < 3, "It lies " + player.distanceTo(club) + " blocks away");
            Fixtures.tick(player, 20);
            float before = squid.getHealth();
            player.attack(club);
            helper.assertTrue(squid.isOpen(), "It should be open");
            helper.assertTrue(squid.getHealth() <= before - 13, "The blow should count double, but it has " + squid.getHealth());
            helper.assertTrue(club.isRemoved(), "The end should be gone");
            end(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 100)
    public void theHooksComeLooseByThemselves(GameTestHelper helper) {
        ServerPlayer player = onLand(helper, 5);
        Squid squid = squid(helper, player, false);
        Poses.attack(squid, Squid.LASH);
        // Or it would reel its prey in.
        helper.runAfterDelay(Squid.LASH.windUp() - 4, () -> player.snapTo(helper.absoluteVec(SQUID.add(4, 0, 5))));
        helper.runAfterDelay(Squid.COMES_LOOSE - 4, () -> helper.assertTrue(club(helper) != null, "Still stuck"));
        helper.runAfterDelay(Squid.COMES_LOOSE + 3, () -> {
            helper.assertTrue(club(helper) == null, "It should be loose");
            helper.assertFalse(squid.isOpen(), "Nobody struck it");
            end(helper, player);
        });
    }

    /** A blow on its body in the same moment is an ordinary one. */
    @GameTest(structure = ARENA, maxTicks = 100)
    public void aBlowOnItsBodyDoesNotOpenIt(GameTestHelper helper) {
        ServerPlayer player = onLand(helper, 5);
        Squid squid = squid(helper, player, false);
        Poses.attack(squid, Squid.LASH);
        helper.runAfterDelay(Squid.LASH.windUp() - 4, () -> player.snapTo(helper.absoluteVec(SQUID.add(4, 0, 5))));
        helper.runAfterDelay(Squid.LASH.windUp() + 6, () -> {
            // Players in the tests next to this one may have raised its health.
            float before = squid.getHealth();
            squid.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 10);
            helper.assertFalse(squid.isOpen(), "It should not be open");
            helper.assertValueEqual(squid.getHealth(), before - 10, "health");
            end(helper, player);
        });
    }

    // The beak

    /** Whoever is hooked is reeled in from any distance, and bitten if they stay. */
    @GameTest(structure = ARENA, maxTicks = 100)
    public void whoeverIsHookedIsBitten(GameTestHelper helper) {
        ServerPlayer player = onLand(helper, 5);
        Squid squid = squid(helper, player, false);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60);
        player.setHealth(60);
        Poses.attack(squid, Squid.LASH);
        helper.runAfterDelay(Squid.LASH.windUp() + 5, () -> {
            helper.assertValueEqual(squid.currentAttack(), Squid.BITE, "attack");
            helper.assertTrue(club(helper) == null, "The hooks are in the prey, not in the floor");
            // A test player doesn't fly by itself. This is where the pull ends.
            player.snapTo(helper.absoluteVec(SQUID.add(0, 0, 1.6)));
        });
        helper.runAfterDelay(Squid.LASH.windUp() + Squid.LASH.active() + Squid.BITE.windUp() + 5, () -> {
            helper.assertValueEqual(player.getHealth(), 60F - 16 - 14, "health after the bite");
            end(helper, player);
        });
    }

    /** The time before the bite is enough to walk out of its reach. */
    @GameTest(structure = ARENA, maxTicks = 100)
    public void aHookedPlayerCanStepBackFromTheBite(GameTestHelper helper) {
        ServerPlayer player = onLand(helper, 5);
        Squid squid = squid(helper, player, false);
        Legs legs = new Legs(player);
        Poses.attack(squid, Squid.LASH);
        int reeledIn = Squid.LASH.windUp() + Squid.LASH.active() + 2;
        helper.runAfterDelay(reeledIn, () -> player.snapTo(helper.absoluteVec(SQUID.add(0, 0, 1.6))));
        helper.onEachTick(() -> {
            if (helper.getTick() > reeledIn + 1) {
                legs.walkTo(helper.absoluteVec(SQUID.add(0, 0, 8)), 0.28, false);
            }
        });
        helper.runAfterDelay(reeledIn + Squid.BITE.length() - 3, () -> {
            helper.assertValueEqual(player.getHealth(), 4F, "only the lash should have hurt");
            end(helper, player);
        });
    }

    // The other attacks

    @GameTest(structure = ARENA, maxTicks = 80)
    public void theInkBlinds(GameTestHelper helper) {
        ServerPlayer player = onLand(helper, 10);
        Poses.attack(squid(helper, player, false), Squid.JET);
        helper.runAfterDelay(Squid.JET.windUp() + 8, () -> {
            helper.assertValueEqual(player.getHealth(), 11F, "health after the ink");
            helper.assertTrue(player.hasEffect(MobEffects.BLINDNESS), "It should be blind");
            end(helper, player);
        });
    }

    /** Whoever climbs a pillar is not safe from it. */
    @GameTest(structure = ARENA, maxTicks = 80)
    public void theInkGetsUpAPillar(GameTestHelper helper) {
        ServerPlayer player = onLand(helper, 7);
        BlockPos.betweenClosed(12, 1, 15, 12, 4, 15).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        player.snapTo(helper.absoluteVec(new Vec3(12.5, 5, 15.5)));
        Poses.attack(squid(helper, player, false), Squid.JET);
        helper.runAfterDelay(Squid.JET.windUp() + 8, () -> {
            helper.assertValueEqual(player.getHealth(), 11F, "health on the pillar");
            end(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void aWallStopsTheInk(GameTestHelper helper) {
        ServerPlayer player = onLand(helper, 10);
        BlockPos.betweenClosed(9, 1, 14, 15, 4, 14).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        Poses.attack(squid(helper, player, false), Squid.JET);
        helper.runAfterDelay(Squid.JET.windUp() + 8, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health behind the wall");
            end(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void theDartGoesThroughYou(GameTestHelper helper) {
        ServerPlayer player = onLand(helper, 7);
        Squid squid = squid(helper, player, false);
        double before = squid.getZ();
        Poses.attack(squid, Squid.DART);
        helper.runAfterDelay(Squid.DART.windUp() + Squid.DART.active() + 1, () -> {
            helper.assertValueEqual(player.getHealth(), 6F, "health after the dart");
            helper.assertTrue(squid.getZ() - before > 7, "It only got " + (squid.getZ() - before) + " blocks far");
            end(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void aStepAsideAvoidsTheDart(GameTestHelper helper) {
        ServerPlayer player = onLand(helper, 7);
        Poses.attack(squid(helper, player, false), Squid.DART);
        Legs legs = new Legs(player);
        helper.onEachTick(() -> legs.walkTo(helper.absoluteVec(new Vec3(helper.getTick() < Squid.DART.windUp() - 5 ? 12 : 16, 1, 15)), 0.1, false));
        helper.runAfterDelay(Squid.DART.length() - 2, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health after the step");
            end(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void theWhirlOnlyHitsNearIt(GameTestHelper helper) {
        ServerPlayer near = onLand(helper, 2.5);
        ServerPlayer far = Fixtures.player(helper, SQUID.add(-5.5, 0, 0));
        Poses.attack(squid(helper, near, false), Squid.WHIRL);
        helper.runAfterDelay(Squid.WHIRL.length() - 2, () -> {
            helper.assertValueEqual(near.getHealth(), 7F, "health next to it");
            helper.assertValueEqual(far.getHealth(), 20F, "health further away");
            Fixtures.leave(far);
            end(helper, near);
        });
    }

    // The rare one

    /** The anchor swings round with it. */
    @GameTest(structure = ARENA, maxTicks = 80)
    public void theAnchorOfARareOneReachesFurther(GameTestHelper helper) {
        ServerPlayer player = onLand(helper, 4.5);
        Poses.attack(squid(helper, player, true), Squid.WHIRL);
        helper.runAfterDelay(Squid.WHIRL.length() - 2, () -> {
            helper.assertTrue(player.getHealth() < 20, "The anchor should have hit");
            end(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 160)
    public void aRareOneGraspsAndThenCrushes(GameTestHelper helper) {
        ServerPlayer player = onLand(helper, 3);
        Squid squid = squid(helper, null, true);
        // Before the fight, which gives it more for every other player around, those of the next test included.
        helper.assertValueEqual(squid.getMaxHealth(), HEALTH * 1.5F, "health of a rare one");
        squid.setTarget(player);
        Poses.attack(squid, Squid.GRASP);
        float[] lost = {0, 0};
        // The crush alone would kill someone without armour.
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60);
        player.setHealth(60);
        helper.onEachTick(() -> {
            // A test player only falls and stands when it is told to.
            player.setOnGround(true);
            if (player.getHealth() < 60) {
                lost[squid.currentAttack() == Squid.CRUSH ? 1 : 0] += 60 - player.getHealth();
                player.setHealth(60);
                player.damageCooldownTime = 0;
            }
        });
        helper.runAfterDelay(Squid.GRASP.length() + Squid.CRUSH.windUp() + 6, () -> {
            helper.assertTrue(Math.abs(lost[0] - 8 * 1.15F) < 0.1, "The grasp took " + lost[0]);
            helper.assertTrue(lost[1] > 0, "The crush should have hit");
            end(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 160)
    public void theInkRainMissesWhoeverTurnsRound(GameTestHelper helper) {
        ServerPlayer player = onLand(helper, 8);
        ServerPlayer lazy = Fixtures.player(helper, SQUID.add(0, 0, 8));
        Squid squid = squid(helper, lazy, true);
        Poses.attack(squid, Squid.INK_RAIN);
        player.snapTo(helper.absoluteVec(new Vec3(3, 1, 20)));
        helper.runAfterDelay(Squid.INK_RAIN.windUp() + 3, () -> {
            helper.assertTrue(lazy.getHealth() < 20, "The first drop should hit someone who stands still");
            helper.assertValueEqual(player.getHealth(), 20F, "health far from the drops");
            Fixtures.leave(lazy);
            end(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 8000)
    public void onlyARareOneUsesTheRareAttacks(GameTestHelper helper) {
        ServerPlayer player = onLand(helper, 5);
        Squid squid = squid(helper, player, false);
        Set<Attack> usual = new HashSet<>();
        Set<Attack> rare = new HashSet<>();
        helper.onEachTick(() -> {
            player.setHealth(20);
            player.snapTo(helper.absoluteVec(SQUID.add(0, 0, helper.getTick() / 100 % 2 == 0 ? 2.5 : 9)));
            if (squid.currentAttack() != null) {
                (squid.isRare() ? rare : usual).add(squid.currentAttack());
            }
            helper.assertFalse(usual.stream().anyMatch(SquidModule.TYPE.rareAttacks()::contains), "A usual one did " + usual);
            if (!squid.isRare() && usual.size() == 5 && helper.getTick() > 1000) {
                Poses.idle(squid);
                squid.setRare(true);
            }
            if (rare.containsAll(List.of(Squid.INK_RAIN, Squid.GRASP, Squid.CRUSH))) {
                end(helper, player);
            }
        });
    }

    // In deep water

    @GameTest(structure = ARENA, maxTicks = 200)
    public void itSwimsUpToYou(GameTestHelper helper) {
        pool(helper, 6);
        ServerPlayer player = Fixtures.player(helper, new Vec3(12, 5, 18));
        Squid squid = squid(helper, player, false);
        helper.onEachTick(() -> {
            player.setHealth(20);
            player.snapTo(helper.absoluteVec(new Vec3(12, 5, 18)));
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(squid.isAfloat(), "It should swim");
            helper.assertTrue(squid.distanceTo(player) < 3.5, "Still " + squid.distanceTo(player) + " blocks away");
            Fixtures.leave(player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 100)
    public void openInTheWaterItDoesNotSink(GameTestHelper helper) {
        pool(helper, 6);
        Squid squid = helper.spawn(SquidModule.TYPE.entity(), new Vec3(12, 3.5, 12));
        squid.open(80);
        helper.runAfterDelay(70, () -> {
            double height = helper.relativeVec(squid.position()).y;
            helper.assertTrue(height > 3, "It sank to " + height);
            helper.succeed();
        });
    }

    /** Whoever stands on the bank is hunted from the water. */
    @GameTest(structure = ARENA, maxTicks = 700)
    public void itStaysInTheWater(GameTestHelper helper) {
        // Not as deep as the others, so that there is some air under the roof of the arena.
        pool(helper, 4);
        BlockPos.betweenClosed(1, 1, 15, SIZE - 2, 4, SIZE - 2).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        Vec3 bank = new Vec3(12, 5, 18);
        ServerPlayer player = Fixtures.player(helper, bank);
        Squid squid = squid(helper, player, false);
        boolean[] hasHit = {false};
        helper.onEachTick(() -> {
            hasHit[0] |= player.getHealth() < 20;
            player.setHealth(20);
            player.snapTo(helper.absoluteVec(bank));
            helper.assertTrue(squid.isInWater() || helper.getTick() < 20, "It left the water for " + helper.relativeVec(squid.position()));
        });
        helper.runAfterDelay(600, () -> {
            helper.assertTrue(hasHit[0], "It should have reached the bank with its ink");
            end(helper, player);
        });
    }

    /** One that lands on the bank gets back by itself. */
    @GameTest(structure = ARENA, maxTicks = 300)
    public void itFindsBackToTheWater(GameTestHelper helper) {
        pool(helper, 4);
        BlockPos.betweenClosed(1, 1, 1, SIZE - 2, 4, 14).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        Squid squid = helper.spawn(SquidModule.TYPE.entity(), SQUID.add(0, 4, 0));
        helper.succeedWhen(() -> helper.assertTrue(squid.isInWater(), "Still at " + helper.relativeVec(squid.position())));
    }

    @GameTest(structure = ARENA, maxTicks = 100)
    public void aRareOneGraspsInDeepWaterToo(GameTestHelper helper) {
        pool(helper, 6);
        Vec3 near = SQUID.add(0, 2, 3);
        ServerPlayer player = Fixtures.player(helper, near);
        Squid squid = helper.spawn(SquidModule.TYPE.entity(), SQUID.add(0, 2, 0));
        squid.setBeastLevel(3);
        squid.setRare(true);
        squid.setTarget(player);
        Poses.attack(squid, Squid.GRASP);
        helper.runAfterDelay(Squid.GRASP.length() - 2, () -> {
            helper.assertTrue(player.getHealth() < 20, "It should be caught");
            end(helper, player);
        });
    }

    // Everything else

    @GameTest
    public void leavesInkAndCrystals(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        Fixtures.kill(player, Fixtures.beast(helper, SquidModule.TYPE, 3, Fixtures.MIDDLE));
        int ink = Fixtures.count(helper, Items.INK_SAC);
        int crystals = Fixtures.count(helper, Items.PRISMARINE_CRYSTALS);
        helper.assertTrue(ink >= 2 && ink <= 5, ink + " ink sacs");
        helper.assertTrue(crystals >= 1 && crystals <= 4, crystals + " crystals");
        end(helper, player);
    }

    // Helpers

    /** A dry floor with a player this far in front of where the squid will be. */
    private static ServerPlayer onLand(GameTestHelper helper, double away) {
        BlockPos.betweenClosed(0, 0, 0, SIZE - 1, 0, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        return Fixtures.player(helper, SQUID.add(0, 0, away));
    }

    /** So many blocks of water in a basin of stone. */
    private static void pool(GameTestHelper helper, int deep) {
        BlockPos.betweenClosed(0, 0, 0, SIZE - 1, deep, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        BlockPos.betweenClosed(1, 1, 1, SIZE - 2, deep, SIZE - 2).forEach(pos -> helper.setBlock(pos, Blocks.WATER));
    }

    /** One of level III that begins its fight with this player at once. */
    private static Squid squid(GameTestHelper helper, ServerPlayer player, boolean isRare) {
        Squid squid = helper.spawn(SquidModule.TYPE.entity(), SQUID);
        squid.setBeastLevel(3);
        squid.setRare(isRare);
        squid.setTarget(player);
        return squid;
    }

    private static SquidClub club(GameTestHelper helper) {
        return helper.getEntities(SquidModule.CLUB).stream().findFirst().orElse(null);
    }

    private static void end(GameTestHelper helper, ServerPlayer player) {
        Fixtures.leave(player);
        helper.succeed();
    }
}
