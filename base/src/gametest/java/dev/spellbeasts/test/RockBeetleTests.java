package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.rockbeetle.BeetleStone;
import dev.spellbeasts.beast.rockbeetle.RockBeetle;
import dev.spellbeasts.beast.rockbeetle.RockBeetleModule;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** The Gritbeetle's attacks, those of the rare one, and how it chokes. */
public final class RockBeetleTests {
    /** It looks to the south from here. */
    private static final Vec3 START = new Vec3(4, 2, 1.2);

    // The trick

    @GameTest(maxTicks = 90)
    public void aBlowInTheFaceWhileItChewsMakesItChoke(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, START.add(0, 0, 2.5));
        BeastEntity beetle = attack(helper, "spew", START);
        helper.runAtTickTime(20, () -> {
            hit(player, beetle, 4);
            helper.assertTrue(beetle.isOpen(), "It should choke");
        });
        helper.runAtTickTime(45, () -> {
            helper.assertTrue(stones(helper).isEmpty(), "It has nothing left to spit");
            helper.assertTrue(beetle.isOpen(), "It should still be choking");
        });
        helper.runAtTickTime(75, () -> {
            helper.assertFalse(beetle.isOpen(), "It should have got over it");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void fromBehindItDoesNotChoke(GameTestHelper helper) {
        neverChokes(helper, "spew", START.add(0, 0, -1), 20);
    }

    @GameTest(maxTicks = 60)
    public void beforeItsMouthIsFullItDoesNotChoke(GameTestHelper helper) {
        neverChokes(helper, "spew", START.add(0, 0, 2.5), 4);
    }

    @GameTest(maxTicks = 60)
    public void itOnlyChokesOnStone(GameTestHelper helper) {
        neverChokes(helper, "bite", START.add(0, 0, 2.5), 11);
    }

    private static void neverChokes(GameTestHelper helper, String attack, Vec3 from, int when) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, from);
        // Or it would notice the player and turn round.
        player.setGameMode(GameType.CREATIVE);
        BeastEntity beetle = attack(helper, attack, START);
        helper.runAtTickTime(when, () -> {
            hit(player, beetle, 4);
            helper.assertTrue(beetle.getHealth() < beetle.getMaxHealth(), "The blow should land");
            helper.assertFalse(beetle.isOpen(), "It must not choke");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // Attacks

    @GameTest(maxTicks = 80)
    public void itSpitsFiveStonesStraightAhead(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity ahead = cow(helper, START.add(0, 0, 4.5));
        LivingEntity aside = cow(helper, START.add(-3, 0, 3));
        attack(helper, "spew", START);
        int[] most = new int[1];
        helper.onEachTick(() -> most[0] = Math.max(most[0], stones(helper).size()));
        helper.runAtTickTime(33, () -> helper.assertValueEqual(ahead.getHealth(), 40F, "health during the wind-up"));
        helper.runAtTickTime(55, () -> {
            helper.assertValueEqual(most[0], 5, "stones");
            helper.assertValueEqual(ahead.getHealth(), 30F, "health after one stone, however many reach it");
            helper.assertValueEqual(aside.getHealth(), 40F, "health of the one that stands aside");
            helper.assertTrue(stones(helper).isEmpty(), "No stone may be left");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void aWallStopsTheStones(GameTestHelper helper) {
        Fixtures.floor(helper);
        wall(helper, 4);
        LivingEntity behind = cow(helper, START.add(0, 0, 5));
        attack(helper, "spew", START);
        helper.runAtTickTime(60, () -> {
            helper.assertValueEqual(behind.getHealth(), 40F, "health behind the wall");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void theBiteOnlyHitsInFront(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity ahead = cow(helper, MIDDLE.add(0, 0, 2.4));
        LivingEntity behind = cow(helper, MIDDLE.add(0, 0, -2.4));
        attack(helper, "bite", MIDDLE);
        helper.runAtTickTime(13, () -> helper.assertValueEqual(ahead.getHealth(), 40F, "health during the wind-up"));
        helper.runAtTickTime(24, () -> {
            helper.assertValueEqual(ahead.getHealth(), 29F, "health after 11 damage");
            helper.assertValueEqual(behind.getHealth(), 40F, "health of the one behind");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void whoeverItBitesGoesOverItsBack(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 2.2));
        attack(helper, "bite", MIDDLE);
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "It should bite");
            Vec3 way = player.getDeltaMovement();
            helper.assertTrue(way.z < -0.4 && way.y > 0.4, "They should fly up and backwards over it, not " + way);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void theRushHitsWhatIsInItsWay(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity ahead = cow(helper, START.add(0, 0, 3.5));
        LivingEntity aside = cow(helper, START.add(2.6, 0, 3.5));
        BeastEntity beetle = attack(helper, "rush", START);
        helper.runAtTickTime(17, () -> helper.assertValueEqual(ahead.getHealth(), 40F, "health during the wind-up"));
        helper.runAtTickTime(40, () -> {
            helper.assertValueEqual(ahead.getHealth(), 28F, "health after 12 damage");
            helper.assertValueEqual(aside.getHealth(), 40F, "health of the one that stands aside");
            helper.assertTrue(helper.relativeVec(beetle.position()).z > 4, "It should have come far");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void theRushStopsAtLava(GameTestHelper helper) {
        Fixtures.floor(helper);
        for (int x = 0; x < 8; x++) {
            for (int z = 5; z < 8; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
                helper.setBlock(x, 1, z, Blocks.LAVA);
            }
        }
        BeastEntity beetle = attack(helper, "rush", START);
        helper.runAtTickTime(50, () -> {
            double z = helper.relativeVec(beetle.position()).z;
            helper.assertTrue(z > 1.5 && z < 5 && !beetle.isInLava(), "It should have stopped before the lava, but is at " + z);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void theHeapStopsArrowsAndHitsWhatIsInItsWay(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity ahead = cow(helper, START.add(0, 0, 3.5));
        BeastEntity beetle = attack(helper, "bulldoze", START);
        float full = beetle.getHealth();
        helper.runAtTickTime(24, () -> {
            for (int side = 1; side >= -1; side -= 2) {
                Arrow arrow = helper.spawn(EntityTypes.ARROW, START.add(0, 1, 2 * side));
                beetle.hurtServer(helper.getLevel(), helper.getLevel().damageSources().arrow(arrow, ahead), 5);
                helper.assertValueEqual(beetle.getHealth(), side == 1 ? full : full - 5, "health after an arrow from " + side);
                arrow.discard();
            }
        });
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(ahead.getHealth() < 40, "The heap should have reached the cow");
            helper.succeed();
        });
    }

    // The rare one

    @GameTest(maxTicks = 120)
    public void theCeilingFallsWhereItsTargetStands(GameTestHelper helper) {
        Fixtures.floor(helper);
        BlockPos.betweenClosed(0, 7, 0, 7, 7, 7).forEach(pos -> helper.setBlock(pos, Blocks.TUFF));
        LivingEntity target = cow(helper, START.add(0, 0, 4.5));
        BeastEntity beetle = attack(helper, "rockfall", START);
        beetle.setTarget(target);
        helper.runAtTickTime(30, () -> {
            helper.assertFalse(stones(helper).isEmpty(), "The first stones should hang there");
            helper.assertTrue(stones(helper).stream().allMatch(stone -> stone.falls() && stone.stone().is(Blocks.TUFF)), "They should be pieces of the ceiling");
            helper.assertValueEqual(target.getHealth(), 40F, "health while they hang");
        });
        helper.runAtTickTime(110, () -> {
            helper.assertTrue(target.getHealth() < 40, "Whoever stays there should be hit");
            helper.assertTrue(stones(helper).isEmpty(), "No stone may be left");
            helper.assertBlockPresent(Blocks.TUFF, new BlockPos(4, 7, 5));
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void theCrystalsFlyToAllSides(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity ahead = cow(helper, MIDDLE.add(0, 0, 3));
        LivingEntity behind = cow(helper, MIDDLE.add(0, 0, -3));
        attack(helper, "shatter", MIDDLE);
        helper.runAtTickTime(25, () -> helper.assertValueEqual(ahead.getHealth() + behind.getHealth(), 80F, "health during the wind-up"));
        helper.runAtTickTime(45, () -> {
            helper.assertValueEqual(ahead.getHealth(), 29F, "health of the one in front");
            helper.assertValueEqual(behind.getHealth(), 29F, "health of the one behind");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 220)
    public void burstCrystalsOnlyGrowBackOutOfAMeal(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 2.5));
        player.setGameMode(GameType.CREATIVE);
        RockBeetle beetle = (RockBeetle) attack(helper, "shatter", MIDDLE);
        beetle.setRare(true);
        helper.assertFalse(beetle.isBare(), "It begins with its crystals");
        Attack spew = RockBeetleModule.TYPE.attacks().stream().filter(one -> one.name().equals("spew")).findFirst().orElseThrow();
        helper.runAtTickTime(30, () -> {
            helper.assertTrue(beetle.isBare(), "They should have flown off");
            Poses.attack(beetle, spew);
        });
        helper.runAtTickTime(50, () -> {
            hit(player, beetle, 4);
            helper.assertTrue(beetle.isOpen(), "It should choke");
        });
        helper.runAtTickTime(110, () -> {
            helper.assertTrue(beetle.isBare(), "It has eaten nothing");
            Poses.attack(beetle, spew);
        });
        helper.runAtTickTime(110 + spew.windUp() + 3, () -> {
            helper.assertFalse(beetle.isBare(), "They should be back after a meal");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 120)
    public void theRampageTurnsRoundForItsTarget(GameTestHelper helper) {
        Fixtures.floor(helper);
        LivingEntity target = cow(helper, START.add(2.8, 0, 0.5));
        BeastEntity beetle = attack(helper, "rampage", START);
        helper.runAtTickTime(28, () -> {
            helper.assertValueEqual(target.getHealth(), 40F, "health after the first rush, which goes past it");
            beetle.setTarget(target);
        });
        helper.runAtTickTime(90, () -> {
            helper.assertTrue(target.getHealth() < 40, "One of the next two should hit");
            helper.succeed();
        });
    }

    /** For a minute each, with a player whose wounds close at once. */
    @GameTest(maxTicks = 1300)
    public void onlyTheRareOneHasTheRareAttacks(GameTestHelper helper) {
        fightsWith(helper, false, Set.of("bite", "spew"));
    }

    @GameTest(maxTicks = 6000)
    public void theRareOneUsesThem(GameTestHelper helper) {
        fightsWith(helper, true, Set.of("rockfall", "shatter"));
    }

    private static void fightsWith(GameTestHelper helper, boolean rare, Set<String> expected) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity beetle = helper.spawn(RockBeetleModule.TYPE.entity(), START);
        beetle.setBeastLevel(3);
        beetle.setRare(rare);
        helper.assertValueEqual(beetle.getMaxHealth(), Fixtures.healthOf(RockBeetleModule.TYPE) * (rare ? 1.5F : 1), "health");
        beetle.setPersistenceRequired();
        beetle.setTarget(player);
        Set<String> rareOnes = RockBeetleModule.TYPE.rareAttacks().stream().map(Attack::name).collect(Collectors.toSet());
        Set<String> seen = new HashSet<>();
        helper.onEachTick(() -> {
            player.setHealth(player.getMaxHealth());
            if (beetle.currentAttack() != null) {
                seen.add(beetle.currentAttack().name());
            }
            helper.assertTrue(rare || seen.stream().noneMatch(rareOnes::contains), "A common one used " + seen);
        });
        helper.runAtTickTime(rare ? 5900 : 1200, () -> {
            helper.assertTrue(seen.containsAll(expected), "It only used " + seen);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // Someone who moves

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void itHitsWhoRunsAboutAndMissesWhoStepsAside(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, RockBeetleModule.TYPE);
        rates.measure(() -> {
            rates.assertFair("spew");
            rates.assertFair("rush");
        });
    }

    @GameTest
    public void itLeavesRedstoneAndIron(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Fixtures.hold(player, Items.IRON_SWORD);
        Fixtures.kill(player, Fixtures.beast(helper, RockBeetleModule.TYPE, 3, MIDDLE.add(1, 0, 0)));
        int redstone = Fixtures.count(helper, Items.REDSTONE);
        int iron = Fixtures.count(helper, Items.RAW_IRON);
        helper.assertTrue(redstone >= 3 && redstone <= 7 && iron >= 1 && iron <= 3, "Got " + redstone + " redstone and " + iron + " iron");
        Fixtures.leave(player);
        helper.succeed();
    }

    // Setting up

    /** A level III one without a will of its own that has just begun this attack, looking to the south. */
    private static BeastEntity attack(GameTestHelper helper, String name, Vec3 at) {
        BeastEntity beetle = helper.spawnWithNoFreeWill(RockBeetleModule.TYPE.entity(), at);
        beetle.setBeastLevel(3);
        beetle.setYBodyRot(0);
        Poses.attack(beetle, RockBeetleModule.TYPE.attacks().stream().filter(one -> one.name().equals(name)).findFirst().orElseThrow());
        return beetle;
    }

    /** One with 40 health, so that it survives a blow, that nothing pushes. */
    private static LivingEntity cow(GameTestHelper helper, Vec3 at) {
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, at);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
        cow.setHealth(40);
        return cow;
    }

    private static void hit(ServerPlayer player, BeastEntity beetle, float damage) {
        beetle.hurtServer(player.level(), player.damageSources().playerAttack(player), damage);
    }

    private static List<BeetleStone> stones(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(BeetleStone.class, helper.getBounds().inflate(2, 12, 2));
    }

    private static void wall(GameTestHelper helper, int z) {
        BlockPos.betweenClosed(0, 2, z, 7, 4, z).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
    }
}
