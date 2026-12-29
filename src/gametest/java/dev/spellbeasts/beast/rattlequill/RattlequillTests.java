package dev.spellbeasts.beast.rattlequill;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.boss.Runner;
import dev.spellbeasts.test.Fixtures;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The Rattlequill's fight. It has its own will, and the players walk on their own feet. */
public final class RattlequillTests {
    /** 24 x 8 x 24 blocks of air. */
    private static final String ARENA = "spellbeasts_test:arena";
    private static final int SIZE = 24;
    private static final Vec3 CENTRE = new Vec3(12, 2, 13);
    private static final Vec3 START = new Vec3(12, 2, 6);

    // Shooting

    @GameTest(structure = ARENA, maxTicks = 100)
    public void shootsTwoFansFromItsBackAndTheyStayInTheGround(GameTestHelper helper) {
        ServerPlayer player = arena(helper, CENTRE);
        Rattlequill beast = rattlequill(helper, player, START, 3);
        int[] tick = {0};
        helper.onEachTick(() -> {
            if (beast.currentAttack() == Rattlequill.VOLLEY) {
                tick[0]++;
                if (player.getHealth() < 20) {
                    helper.assertTrue(tick[0] > Rattlequill.VOLLEY.windUp(), "It hurt at tick " + tick[0]);
                }
            } else if (tick[0] > 0) {
                helper.assertValueEqual(player.getHealth(), 9F, "health after the volley");
                helper.assertValueEqual(beast.rows(), 2, "rows of quills left");
                List<RattlequillSpine> quills = quills(helper);
                helper.assertValueEqual(quills.size(), 9, "quills");
                helper.assertTrue(quills.stream().allMatch(RattlequillSpine::isStanding), "All should stand in the ground");
                Vec3 toPlayer = player.position().subtract(beast.position());
                helper.assertTrue(toPlayer.dot(Vec3.directionFromRotation(0, beast.yBodyRot)) < 0, "It should turn its back");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 300)
    public void theRainMeetsWhoeverRunsOn(GameTestHelper helper) {
        ServerPlayer player = arena(helper, new Vec3(3, 2, 12));
        Rattlequill beast = rattlequill(helper, player, START, 3);
        Runner runner = new Runner(player, Runner.Way.RUNS_AWAY, player.position(), 1);
        int[] tick = {0};
        helper.onEachTick(() -> {
            if (beast.currentAttack() == Rattlequill.RAIN) {
                tick[0]++;
                runner.walkTo(helper.absoluteVec(new Vec3(21, 2, 12)));
            } else if (tick[0] == 0) {
                // The volley before it doesn't count.
                heal(player);
            } else {
                helper.assertValueEqual(player.getHealth(), 7F, "health after running on");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    /** First the row ahead, then the few on top of whoever stands. */
    @GameTest(structure = ARENA, maxTicks = 300)
    public void stoppingAndThenGoingOnDodgesTheRain(GameTestHelper helper) {
        ServerPlayer player = arena(helper, new Vec3(3, 2, 12));
        Rattlequill beast = rattlequill(helper, player, START, 3);
        Runner runner = new Runner(player, Runner.Way.RUNS_AWAY, player.position(), 1);
        int[] tick = {0};
        helper.onEachTick(() -> {
            if (beast.currentAttack() == Rattlequill.RAIN) {
                tick[0]++;
                // Six ticks to see the marks, and the second quills are in the air when they go on.
                boolean waits = tick[0] > Rattlequill.RAIN.windUp() + 6 && tick[0] < Rattlequill.RAIN.windUp() + 20;
                runner.walkTo(waits ? player.position() : helper.absoluteVec(new Vec3(21, 2, 12)));
            } else if (tick[0] == 0) {
                heal(player);
            } else {
                helper.assertValueEqual(player.getHealth(), 20F, "health after dodging");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 500)
    public void noRainBelowLevelThree(GameTestHelper helper) {
        ServerPlayer player = arena(helper, CENTRE);
        Rattlequill beast = rattlequill(helper, player, START, 2);
        helper.onEachTick(() -> {
            heal(player);
            helper.assertTrue(beast.currentAttack() != Rattlequill.RAIN, "It is too young for that");
            if (beast.currentAttack() == Rattlequill.RECALL) {
                helper.assertValueEqual(quills(helper).size(), 18, "quills from two volleys");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    // The trick

    @GameTest(structure = ARENA, maxTicks = 1200)
    public void whoeverCollectsItsQuillsOpensIt(GameTestHelper helper) {
        ServerPlayer player = arena(helper, CENTRE);
        Rattlequill beast = rattlequill(helper, player, START, 3);
        Runner runner = new Runner(player, Runner.Way.RUNS_AWAY, player.position(), 1);
        int[] open = {0};
        helper.onEachTick(() -> {
            heal(player);
            player.doTick();
            Vec3 next = quills(helper).stream().filter(RattlequillSpine::isStanding).map(RattlequillSpine::position)
                    .min(Comparator.comparingDouble(player::distanceToSqr)).orElse(player.position());
            runner.walkTo(next);
            if (beast.isOpen()) {
                open[0]++;
                helper.assertValueEqual(beast.rows(), 0, "rows of quills while it is open");
                helper.assertTrue(quills(helper).isEmpty(), "The others should be gone");
            } else if (open[0] > 0) {
                helper.assertTrue(Math.abs(open[0] - 80) <= 1, "It was open for " + open[0] + " ticks and not 80");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    /** This player gets in the way on purpose, but never picks anything up, because nobody lets time pass for them. */
    @GameTest(structure = ARENA, maxTicks = 500)
    public void otherwiseTheyComeBackThroughWhoeverIsInBetween(GameTestHelper helper) {
        ServerPlayer player = arena(helper, CENTRE);
        Rattlequill beast = rattlequill(helper, player, START, 3);
        Runner runner = new Runner(player, Runner.Way.RUNS_AWAY, player.position(), 1);
        int[] tick = {0};
        Vec3[] inBetween = {null};
        helper.onEachTick(() -> {
            if (beast.currentAttack() == Rattlequill.RECALL) {
                if (tick[0]++ == 0) {
                    Vec3 farthest = quills(helper).stream().map(RattlequillSpine::position)
                            .max(Comparator.comparingDouble(beast::distanceToSqr)).orElseThrow();
                    inBetween[0] = beast.position().lerp(farthest, 0.5);
                }
                runner.walkTo(inBetween[0]);
                if (tick[0] < Rattlequill.RECALL.windUp()) {
                    helper.assertValueEqual(player.getHealth(), 20F, "health before they fly");
                    helper.assertTrue(quills(helper).stream().allMatch(RattlequillSpine::isCalled), "All should tremble");
                }
            } else if (tick[0] == 0) {
                heal(player);
            } else {
                helper.assertValueEqual(player.getHealth(), 6F, "health after they flew back");
                helper.assertFalse(beast.isOpen(), "It has its quills again");
                helper.assertValueEqual(beast.rows(), Rattlequill.ROWS, "rows of quills");
                helper.assertTrue(quills(helper).isEmpty(), "None should be left on the ground");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    // Close by

    @GameTest(structure = ARENA, maxTicks = 80)
    public void rushesBackwardsIntoWhoeverIsClose(GameTestHelper helper) {
        ServerPlayer player = arena(helper, new Vec3(12, 2, 9));
        Rattlequill beast = rattlequill(helper, player, START, 3);
        int[] tick = {0};
        helper.onEachTick(() -> {
            tick[0] += beast.currentAttack() == Rattlequill.RUSH ? 1 : 0;
            if (player.getHealth() < 20) {
                helper.assertTrue(tick[0] > Rattlequill.RUSH.windUp(), "It hurt at tick " + tick[0]);
                helper.assertValueEqual(player.getHealth(), 6F, "health after the rush");
                Vec3 way = beast.getDeltaMovement();
                helper.assertTrue(way.dot(Vec3.directionFromRotation(0, beast.yBodyRot)) < 0, "It should run backwards");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest
    public void pricksWhoeverHitsItFromBehind(GameTestHelper helper) {
        Fixtures.floor(helper);
        Rattlequill beast = (Rattlequill) Fixtures.beast(helper, RattlequillModule.TYPE, 3, Fixtures.MIDDLE);
        Vec3 ahead = Vec3.directionFromRotation(0, beast.yBodyRot).scale(1.5);
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        player.snapTo(beast.position().add(ahead));
        beast.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
        helper.assertValueEqual(player.getHealth(), 20F, "health after a blow from the front");
        player.snapTo(beast.position().subtract(ahead));
        beast.damageCooldownTime = 0;
        beast.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
        helper.assertValueEqual(player.getHealth(), 15F, "health after a blow from behind");
        Fixtures.leave(player);
        helper.succeed();
    }

    // What only a rare one does

    @GameTest(structure = ARENA, maxTicks = 600)
    public void aRareOneRunsAtYouAndShootsAllRound(GameTestHelper helper) {
        ServerPlayer player = arena(helper, CENTRE);
        Rattlequill beast = rattlequill(helper, player, START, 3);
        beast.setRare(true);
        boolean[] ran = {false};
        boolean[] burst = {false};
        helper.onEachTick(() -> {
            Attack attack = beast.currentAttack();
            if (attack == Rattlequill.LANCES && !beast.isWindingUp() && player.getHealth() < 20) {
                helper.assertValueEqual(player.getHealth(), 20 - 15 * 1.15F, "health after its lances");
                ran[0] = true;
            }
            burst[0] |= attack == Rattlequill.BURST;
            if (burst[0] && attack == null) {
                helper.assertTrue(ran[0], "It should have run first");
                helper.assertValueEqual(quills(helper).size(), 16, "quills of two rings");
                helper.assertValueEqual((int) quills(helper).stream().filter(RattlequillSpine::isLong).count(), 4, "long ones among them");
                helper.assertValueEqual(beast.rows(), 2, "rows of quills left");
                Fixtures.leave(player);
                helper.succeed();
            }
            heal(player);
            // Back to where it began, because it throws the player.
            if (attack == null && !burst[0]) {
                player.snapTo(helper.absoluteVec(CENTRE));
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 800)
    public void anOrdinaryOneNeverDoes(GameTestHelper helper) {
        ServerPlayer player = arena(helper, CENTRE);
        Rattlequill beast = rattlequill(helper, player, START, 3);
        helper.onEachTick(() -> {
            heal(player);
            Attack attack = beast.currentAttack();
            helper.assertFalse(attack != null && RattlequillModule.TYPE.rareAttacks().contains(attack), "It isn't rare");
        });
        helper.runAtTickTime(700, () -> {
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // Everything else

    @GameTest(structure = ARENA, maxTicks = 200)
    public void withoutATargetItsQuillsGoAndGrowBack(GameTestHelper helper) {
        ServerPlayer player = arena(helper, CENTRE);
        Rattlequill beast = rattlequill(helper, player, START, 3);
        boolean[] left = {false};
        helper.onEachTick(() -> {
            if (!left[0] && beast.rows() == 2 && beast.currentAttack() == null) {
                left[0] = true;
                Fixtures.leave(player);
                beast.setTarget(null);
                helper.runAfterDelay(3, () -> {
                    helper.assertTrue(quills(helper).isEmpty(), "Nothing should be left");
                    helper.assertValueEqual(beast.rows(), Rattlequill.ROWS, "rows of quills");
                    helper.succeed();
                });
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 200)
    public void asAHelperItShootsYourTargetAndLeavesNoQuills(GameTestHelper helper) {
        ServerPlayer player = arena(helper, CENTRE);
        Zombie husk = helper.spawn(EntityTypes.HUSK, CENTRE.add(0, 0, 7));
        husk.setTarget(player);
        Rattlequill beast = RattlequillModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.COMMAND);
        beast.snapTo(player.position().add(1, 0, 0));
        beast.startHelping(player, 3, 400);
        helper.getLevel().addFreshEntity(beast);
        player.setLastHurtByMob(husk);
        helper.onEachTick(() -> helper.assertTrue(quills(helper).stream().noneMatch(RattlequillSpine::isStanding), "A helper's quill stands"));
        helper.succeedWhen(() -> {
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "It hasn't hit yet");
            helper.assertValueEqual(beast.rows(), Rattlequill.ROWS, "rows of quills");
            beast.discard();
            Fixtures.leave(player);
        });
    }

    @GameTest
    public void leavesArrowsAndFlowers(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        Fixtures.floor(helper);
        Fixtures.kill(player, Fixtures.beast(helper, RattlequillModule.TYPE, 3, Fixtures.MIDDLE));
        int arrows = Fixtures.count(helper, Items.ARROW);
        int flowers = Fixtures.count(helper, Items.CACTUS_FLOWER);
        helper.assertTrue(arrows >= 3 && arrows <= 7, arrows + " arrows");
        helper.assertTrue(flowers >= 1 && flowers <= 2, flowers + " flowers");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** The test world stands still in the morning, so by day is all it can ask here. */
    @GameTest
    public void livesInDryLandsAndThinJunglesButNotByDay(GameTestHelper helper) {
        for (ResourceKey<Biome> key : List.of(Biomes.SAVANNA, Biomes.WOODED_BADLANDS, Biomes.SPARSE_JUNGLE, Biomes.BAMBOO_JUNGLE)) {
            helper.assertTrue(livesIn(helper, key), "Missing in " + key.identifier());
        }
        helper.assertFalse(livesIn(helper, Biomes.PLAINS), "In the plains");
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        helper.setBiome(Biomes.SAVANNA);
        helper.assertFalse(RattlequillModule.TYPE.spawns().fits(helper.getLevel(), player.blockPosition(), player), "By day");
        Fixtures.leave(player);
        helper.succeed();
    }

    // Helpers

    /** A floor with a player on it. */
    private static ServerPlayer arena(GameTestHelper helper, Vec3 at) {
        BlockPos.betweenClosed(0, 1, 0, SIZE - 1, 1, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        return Fixtures.player(helper, at);
    }

    /** One that begins its fight with this player at once. */
    private static Rattlequill rattlequill(GameTestHelper helper, ServerPlayer player, Vec3 at, int level) {
        Rattlequill beast = helper.spawn(RattlequillModule.TYPE.entity(), at);
        beast.setBeastLevel(level);
        beast.setTarget(player);
        return beast;
    }

    private static List<RattlequillSpine> quills(GameTestHelper helper) {
        return helper.getEntities(RattlequillModule.SPINE);
    }

    private static void heal(LivingEntity creature) {
        creature.setHealth(creature.getMaxHealth());
        creature.damageCooldownTime = 0;
    }

    private static boolean livesIn(GameTestHelper helper, ResourceKey<Biome> key) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key).is(RattlequillModule.TYPE.biomes());
    }
}
