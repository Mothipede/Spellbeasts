package dev.spellbeasts.beast.rimehare;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.test.Fixtures;
import dev.spellbeasts.test.Legs;
import dev.spellbeasts.test.RareFights;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.phys.Vec3;

/** The Rimehare's fight. It has its own will: it lays its track by itself, and the tests only step in. */
public final class RimehareTests {
    /** 24 x 8 x 24 blocks of air. */
    static final String ARENA = "spellbeasts_test:arena";
    private static final int SIZE = 24;
    static final Vec3 CENTRE = new Vec3(12, 2, 12);
    private static final Vec3 OFF_THE_ICE = new Vec3(16, 2, 12);
    private static final Vec3 START = new Vec3(12, 2, 6);
    /** More than enough for one track. */
    private static final int ONE_RUN = 200;

    // The track

    @GameTest(structure = ARENA, maxTicks = ONE_RUN)
    public void laysItsTrackRoundYouHopsOffAndLetsItShatter(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Rimehare hare = hare(helper, player, START, 3);
        long[] from = {0};
        helper.onEachTick(() -> {
            long tick = helper.getTick() - from[0];
            if (hare.currentAttack() == Rimehare.TRACK && from[0] == 0) {
                from[0] = helper.getTick();
                tick = 0;
                List<RimePlate> track = plates(helper);
                helper.assertTrue(track.size() <= Rimehare.MOST_PLATES, track.size() + " plates");
                helper.assertTrue(nearest(helper, player).distanceTo(player) < 0.8, "The ice should reach under the player");
                for (int side = 0; side < 4; side++) {
                    Vec3 beside = player.position().add(new Vec3(1.2, 0, 0).yRot(side * (float) Math.PI / 2));
                    helper.assertTrue(track.stream().anyMatch(plate -> plate.position().distanceTo(beside) < 1), "No ice on side " + side);
                }
                helper.assertTrue(track.stream().noneMatch(RimePlate::isLit), "Nothing should be lit yet");
            }
            if (from[0] > 0 && tick == 13) {
                long lit = plates(helper).stream().filter(RimePlate::isLit).count();
                helper.assertTrue(lit > 2 && lit < plates(helper).size() - 2, "About half should be lit, not " + lit);
            }
            if (from[0] > 0 && tick == Rimehare.TRACK.windUp() - 1) {
                helper.assertTrue(plates(helper).stream().allMatch(RimePlate::isLit), "All should be lit after the third thump");
                helper.assertTrue(hare.distanceTo(player) > 2.5, "It should have hopped off, not " + hare.distanceTo(player));
                helper.assertValueEqual(player.getHealth(), 20F, "health before it shatters");
            }
            if (from[0] > 0 && hare.currentAttack() == null) {
                assertTook(helper, player, 14, "health after the ice has shattered");
                helper.assertFalse(hare.isOpen(), "It should not have tripped");
                helper.assertTrue(plates(helper).stream().noneMatch(RimePlate::isWhole), "The ice should be used up");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = ONE_RUN)
    public void itLeapsAfterWhoeverOnlyStepsOffTheIce(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Rimehare hare = hare(helper, player, START, 3);
        Legs legs = new Legs(player);
        helper.onEachTick(() -> {
            if (hare.currentAttack() == Rimehare.TRACK) {
                legs.walkTo(helper.absoluteVec(OFF_THE_ICE), 0, false);
            } else if (hare.currentAttack() == Rimehare.LEAP && hare.isWindingUp()) {
                helper.assertValueEqual(player.getHealth(), 20F, "health off the ice");
            }
        });
        whenTheTrackIsOver(helper, hare, () -> {
            assertTook(helper, player, 12, "health after the leap");
            helper.assertFalse(hare.isOpen(), "It should not have tripped");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = ONE_RUN)
    public void steppingAsideDodgesTheLeap(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Rimehare hare = hare(helper, player, START, 3);
        Legs legs = new Legs(player);
        int[] leaping = {0};
        helper.onEachTick(() -> {
            if (hare.currentAttack() == Rimehare.TRACK) {
                legs.walkTo(helper.absoluteVec(OFF_THE_ICE), 0, false);
            } else if (hare.currentAttack() == Rimehare.LEAP && ++leaping[0] > 10) {
                // Half a second after it dug its feet in.
                Vec3 aside = hare.position().vectorTo(player.position()).multiply(1, 0, 1).normalize().yRot((float) Math.PI / 2);
                legs.walkTo(player.position().add(aside), 0, false);
            }
        });
        whenTheTrackIsOver(helper, hare, () -> {
            helper.assertTrue(leaping[0] > 0, "It should have leapt");
            helper.assertValueEqual(player.getHealth(), 20F, "health beside its way");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // The trick

    @GameTest(structure = ARENA, maxTicks = 300)
    public void aGapTripsIt(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Rimehare hare = hare(helper, player, START, 3);
        afterThumps(helper, hare, () -> {
            RimePlate plate = nearest(helper, player);
            helper.assertTrue(plate.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1), "A fist should break it");
            helper.assertFalse(plate.isPickable(), "Broken ice should be in nobody's way");
        });
        int[] open = {0};
        helper.onEachTick(() -> {
            open[0] += hare.isOpen() ? 1 : 0;
            if (open[0] > 0 && !hare.isOpen()) {
                helper.assertTrue(Math.abs(open[0] - 70) <= 1, "It lay there for " + open[0] + " ticks and not 70");
                helper.assertValueEqual(player.getHealth(), 20F, "health behind the gap");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    /** Cutting the ice and then getting off it has to stay the best answer. */
    @GameTest(structure = ARENA, maxTicks = 300)
    public void aGapTripsItAlsoWhenNobodyIsOnTheIce(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Rimehare hare = hare(helper, player, START, 3);
        Legs legs = new Legs(player);
        afterThumps(helper, hare, () -> nearest(helper, player).hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1));
        helper.onEachTick(() -> {
            if (hare.currentAttack() == Rimehare.TRACK) {
                legs.walkTo(helper.absoluteVec(OFF_THE_ICE), 0, false);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hare.isOpen(), "It should have tripped over the gap");
            helper.assertValueEqual(player.getHealth(), 20F, "health behind the gap");
            Fixtures.leave(player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = ONE_RUN)
    public void itMendsAGapFromBeforeTheFirstThump(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Rimehare hare = hare(helper, player, START, 3);
        boolean[] cut = {false};
        helper.onEachTick(() -> {
            if (!cut[0] && plates(helper).size() == 8) {
                cut[0] = true;
                plates(helper).get(3).shatter();
            }
        });
        whenTheTrackIsOver(helper, hare, () -> {
            helper.assertFalse(hare.isOpen(), "It should have mended the gap");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void arrowsBreakIceAndBeastsDoNot(GameTestHelper helper) {
        Fixtures.floor(helper);
        Rimehare hare = still(helper, new Vec3(1, 2, 1), 3);
        RimePlate plate = RimePlate.lay(helper.getLevel(), hare, helper.absoluteVec(new Vec3(5, 2, 5)), 0);
        helper.assertFalse(plate.hurtServer(helper.getLevel(), hare.damageSources().mobAttack(hare), 5), "The hare itself");
        helper.assertFalse(plate.hurtServer(helper.getLevel(), hare.damageSources().mobAttack(
                Fixtures.beast(helper, EmberwolfModule.TYPE, 3, new Vec3(1, 2, 6))), 5), "Another beast");
        helper.assertTrue(plate.isWhole(), "It should still be whole");
        Arrow arrow = new Arrow(EntityTypes.ARROW, helper.getLevel());
        arrow.snapTo(plate.position().add(0, 2, 0));
        arrow.setDeltaMovement(0, -1, 0);
        helper.getLevel().addFreshEntity(arrow);
        helper.runAfterDelay(8, () -> {
            helper.assertFalse(plate.isWhole(), "The arrow should have broken it");
            helper.assertTrue(plate.isAlive(), "It should still be falling to pieces");
        });
        helper.runAfterDelay(24, () -> {
            helper.assertFalse(plate.isAlive(), "It should be gone");
            helper.succeed();
        });
    }

    // The ice

    @GameTest(maxTicks = 240)
    public void iceMeltsAfterTenSecondsAndWithItsHare(GameTestHelper helper) {
        Fixtures.floor(helper);
        Rimehare hare = still(helper, new Vec3(1, 2, 1), 3);
        Rimehare other = still(helper, new Vec3(1, 2, 6), 3);
        RimePlate plate = RimePlate.lay(helper.getLevel(), hare, helper.absoluteVec(new Vec3(4, 2, 4)), 0);
        RimePlate orphan = RimePlate.lay(helper.getLevel(), other, helper.absoluteVec(new Vec3(6, 2, 6)), 0);
        helper.assertFalse(plate.getType().canSerialize(), "Ice must never be saved");
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(plate.isWhole() && orphan.isWhole(), "Both should be there");
            other.discard();
        });
        helper.runAfterDelay(13, () -> helper.assertFalse(orphan.isWhole(), "It should go with its hare"));
        helper.runAfterDelay(195, () -> helper.assertTrue(plate.isWhole(), "It should last 10 seconds"));
        helper.runAfterDelay(220, () -> {
            helper.assertFalse(plate.isAlive(), "It should have melted");
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = ONE_RUN)
    public void standingOnItFreezesYouUnlessYouWearLeather(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        ServerPlayer dressed = Fixtures.player(helper, CENTRE);
        dressed.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
        Rimehare hare = hare(helper, player, START, 3);
        int[] coldest = {0};
        helper.onEachTick(() -> {
            // Back to the middle of the ice, because the two push each other away.
            for (ServerPlayer each : List.of(player, dressed)) {
                each.snapTo(helper.absoluteVec(CENTRE));
                each.doTick();
                // Nobody survives several tracks.
                each.setHealth(20);
            }
            coldest[0] = Math.max(coldest[0], player.getTicksFrozen());
            helper.assertValueEqual(dressed.getTicksFrozen(), 0, "frost on someone in leather boots");
        });
        whenTheTrackIsOver(helper, hare, () -> {
            helper.assertTrue(coldest[0] > 40, "Only " + coldest[0] + " ticks of frost");
            Fixtures.leave(player);
            Fixtures.leave(dressed);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void playersSlideOnIt(GameTestHelper helper) {
        Fixtures.floor(helper);
        Rimehare hare = still(helper, new Vec3(1, 2, 1), 3);
        ServerPlayer sliding = Fixtures.player(helper, new Vec3(3, 2, 3));
        ServerPlayer walking = Fixtures.player(helper, new Vec3(3, 2, 6));
        for (int x = 2; x < 8; x++) {
            RimePlate.lay(helper.getLevel(), hare, helper.absoluteVec(new Vec3(x, 2, 3)), 0);
        }
        Vec3 push = helper.absoluteVec(new Vec3(0.3, 0, 0)).subtract(helper.absoluteVec(Vec3.ZERO));
        for (ServerPlayer each : List.of(sliding, walking)) {
            helper.runAfterDelay(3, () -> each.setDeltaMovement(push));
            // What a client does with its own player.
            helper.onEachTick(() -> each.travel(Vec3.ZERO));
        }
        Vec3 from = sliding.position();
        Vec3 fromHere = walking.position();
        helper.runAfterDelay(20, () -> {
            double slid = sliding.position().distanceTo(from);
            double walked = walking.position().distanceTo(fromHere);
            helper.assertTrue(slid > 1.2 && slid > 2 * walked, "It slid " + slid + ", and beside the ice " + walked);
            Fixtures.leave(sliding);
            Fixtures.leave(walking);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = ONE_RUN)
    public void theTrackStaysOutOfTheWater(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        BlockPos.betweenClosed(0, 0, 0, SIZE - 1, 0, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        beside(helper, 1, Blocks.WATER);
        assertStaysOnTheStrip(helper, player);
    }

    @GameTest(structure = ARENA, maxTicks = ONE_RUN)
    public void theTrackStaysAwayFromADrop(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        beside(helper, 0, Blocks.AIR);
        assertStaysOnTheStrip(helper, player);
    }

    /** Too high for it, though there is room on top. */
    @GameTest(structure = ARENA, maxTicks = 500)
    public void theTrackStaysBetweenWalls(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        BlockPos.betweenClosed(0, 2, 0, 8, 3, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        BlockPos.betweenClosed(17, 2, 0, SIZE - 1, 3, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        assertStaysOnTheStrip(helper, player);
    }
    /** Leaves only a strip of the floor, 8 blocks wide, with this on both sides of it as far as the edge. */
    private static void beside(GameTestHelper helper, int edge, Block block) {
        BlockPos.betweenClosed(edge, 1, edge, 8, 1, SIZE - 1 - edge).forEach(pos -> helper.setBlock(pos, block));
        BlockPos.betweenClosed(17, 1, edge, SIZE - 1 - edge, 1, SIZE - 1 - edge).forEach(pos -> helper.setBlock(pos, block));
    }

    private static void assertStaysOnTheStrip(GameTestHelper helper, ServerPlayer player) {
        Rimehare hare = hare(helper, player, START, 3);
        helper.onEachTick(() -> {
            for (RimePlate plate : plates(helper)) {
                double x = helper.relativeVec(plate.position()).x;
                helper.assertTrue(x >= 9 && x <= 17, "A plate at " + x);
            }
            helper.assertTrue(helper.relativeVec(hare.position()).y > 1.9, "It fell");
        });
        whenTheTrackIsOver(helper, hare, () -> {
            Fixtures.leave(player);
            helper.succeed();
        });
    }
    @GameTest(structure = ARENA, maxTicks = ONE_RUN)
    public void theTrackLiesOnTheSnowAndGoesUpSteps(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        BlockPos.betweenClosed(0, 2, 9, SIZE - 1, 2, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.SNOW_BLOCK));
        // Without telling the neighbours, or the first layers would fall off again.
        BlockPos.betweenClosed(0, 3, 10, SIZE - 1, 3, SIZE - 1).forEach(pos -> helper.getLevel().setBlock(helper.absolutePos(pos),
                Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 3), Block.UPDATE_CLIENTS));
        player.snapTo(helper.absoluteVec(CENTRE.add(0, 1.25, 0)));
        Rimehare hare = hare(helper, player, START, 3);
        whenTheTrackIsOver(helper, hare, () -> {
            helper.assertFalse(hare.isOpen(), "Its own track should hold");
            for (RimePlate plate : plates(helper)) {
                Vec3 at = helper.relativeVec(plate.position());
                helper.assertValueEqual(at.y, at.z < 9 ? 2.0 : at.z < 10 ? 3.0 : 3.375, "height of a plate at " + at.z);
            }
            helper.assertTrue(player.getHealth() < 20, "The ice should have shattered under the player");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // Its other attacks

    @GameTest(maxTicks = 60)
    public void theKickHitsWhoeverStaysBehindIt(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 5.6));
        Rimehare hare = hare(helper, player, new Vec3(4, 2, 4), 3);
        long[] start = {0};
        helper.onEachTick(() -> {
            if (hare.currentAttack() == Rimehare.KICK && start[0] == 0) {
                start[0] = helper.getTick();
                helper.assertTrue(plates(helper).isEmpty(), "So near it should kick first");
            }
            if (player.getHealth() < 20) {
                long tick = helper.getTick() - start[0];
                helper.assertTrue(tick >= Rimehare.KICK.windUp() && tick <= Rimehare.KICK.windUp() + 4, "It kicked at tick " + tick);
                assertTook(helper, player, 11, "health after the kick");
                double facing = Math.cos(Math.toRadians(hare.getYRot() - (-Math.toDegrees(Math.atan2(
                        player.getX() - hare.getX(), player.getZ() - hare.getZ())))));
                helper.assertTrue(facing < -0.9, "It should turn its back to the player");
                helper.assertTrue(player.getDeltaMovement().horizontalDistance() > 0.5, "It should throw the player");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(maxTicks = 60)
    public void steppingBackDodgesTheKick(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 4.6));
        Rimehare hare = hare(helper, player, new Vec3(4, 2, 3), 3);
        boolean[] kicked = {false};
        helper.onEachTick(() -> {
            if (hare.currentAttack() == Rimehare.KICK && !kicked[0]) {
                kicked[0] = true;
                helper.runAfterDelay(8, () -> player.snapTo(player.position().add(helper.absoluteVec(new Vec3(0, 0, 1.6))
                        .subtract(helper.absoluteVec(Vec3.ZERO)))));
                helper.runAfterDelay(Rimehare.KICK.length(), () -> {
                    helper.assertValueEqual(player.getHealth(), 20F, "health out of reach");
                    Fixtures.leave(player);
                    helper.succeed();
                });
            }
        });
    }

    @GameTest(maxTicks = 100)
    public void whoeverStepsBackFromTheKickIsBoxed(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 6.2));
        Rimehare hare = hare(helper, player, new Vec3(4, 2, 3), 3);
        hare.setNoAi(true);
        helper.runAfterDelay(2, () -> {
            hare.setNoAi(false);
            Poses.attack(hare, Rimehare.BOX);
        });
        helper.runAfterDelay(2 + Rimehare.BOX.windUp() + Rimehare.BOX.active() + 1, () -> {
            assertTook(helper, player, 9, "health after its fists");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // The rare one

    @GameTest(structure = ARENA, maxTicks = 5000)
    public void aRareOneHasTwoMoreAttacks(GameTestHelper helper) {
        RareFights.assertUsesAll(helper, RimehareModule.TYPE, true, 4800);
    }

    @GameTest(structure = ARENA, maxTicks = 1700)
    public void aUsualOneNeverUsesThem(GameTestHelper helper) {
        RareFights.assertUsesAll(helper, RimehareModule.TYPE, false, 1600);
    }

    @GameTest(structure = ARENA, maxTicks = 100)
    public void itKicksThreePlatesOfIce(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Rimehare hare = hare(helper, player, START, 3);
        hare.setRare(true);
        Poses.attack(hare, Rimehare.VOLLEY);
        int[] hits = {0};
        helper.onEachTick(() -> {
            if (player.getHealth() < 20) {
                hits[0]++;
                player.setHealth(20);
                player.damageCooldownTime = 0;
            }
        });
        helper.runAfterDelay(Rimehare.VOLLEY.length() + 5, () -> {
            helper.assertValueEqual(hits[0], 3, "plates that hit one who stands still");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = 1200)
    public void theFrenzyIsThreeLeaps(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Rimehare hare = hare(helper, player, START, 3);
        hare.setRare(true);
        int[] leaps = {0};
        boolean[] wasWindingUp = {false};
        helper.onEachTick(() -> {
            boolean isWindingUp = hare.currentAttack() == Rimehare.FRENZY && hare.isWindingUp();
            leaps[0] += isWindingUp && !wasWindingUp[0] ? 1 : 0;
            wasWindingUp[0] = isWindingUp;
            player.setHealth(20);
            if (leaps[0] > 0 && hare.currentAttack() == null) {
                helper.assertValueEqual(leaps[0], Rimehare.FRENZY_LEAPS, "leaps");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    /** Whoever has a wall behind them and steps aside gets a free blow. */
    @GameTest(maxTicks = 80)
    public void itsAntlersGetStuckInAWall(GameTestHelper helper) {
        Fixtures.floor(helper);
        for (int x = 0; x < 8; x++) {
            helper.setBlock(x, 2, 6, Blocks.STONE);
            helper.setBlock(x, 3, 6, Blocks.STONE);
            helper.setBlock(x, 4, 6, Blocks.STONE);
        }
        Rimehare hare = still(helper, new Vec3(4, 2, 2), 3);
        hare.setRare(true);
        hare.setYRot(0);
        hare.setYHeadRot(0);
        hare.setYBodyRot(0);
        helper.runAfterDelay(2, () -> {
            hare.setNoAi(false);
            Poses.attack(hare, Rimehare.FRENZY);
        });
        helper.succeedWhen(() -> helper.assertTrue(hare.isOpen(), "It should be stuck"));
    }

    /** One stands on a ray of the star, one between two of them, and one on a ray that was broken in time. */
    @GameTest(structure = ARENA, maxTicks = 80)
    public void thornsGrowOnlyOnTheRays(GameTestHelper helper) {
        ServerPlayer onIt = arena(helper);
        Rimehare hare = hare(helper, onIt, CENTRE.add(0, 0, -5), 3);
        hare.setRare(true);
        hare.setNoAi(true);
        Vec3 middle = CENTRE.add(0, 0, -5);
        // Further away, or the hare may aim at one of these two instead.
        ServerPlayer between = Fixtures.player(helper, middle.add(Vec3.directionFromRotation(0, 30).scale(6)));
        ServerPlayer careful = Fixtures.player(helper, middle.add(Vec3.directionFromRotation(0, 60).scale(6)));
        helper.runAfterDelay(2, () -> {
            hare.setNoAi(false);
            Poses.attack(hare, Rimehare.THORNS);
        });
        helper.runAfterDelay(2 + Rimehare.THORNS.windUp() - 4, () -> {
            helper.assertTrue(plates(helper).size() > 2 * Rimehare.THORNS_ON_A_RAY, "Only " + plates(helper).size() + " plates");
            plates(helper).stream().filter(plate -> plate.distanceTo(careful) < 2.5).forEach(plate ->
                    plate.hurtServer(helper.getLevel(), careful.damageSources().playerAttack(careful), 1));
        });
        helper.runAfterDelay(2 + Rimehare.THORNS.windUp() + 3, () -> {
            helper.assertTrue(onIt.getHealth() < 20, "The thorns should hurt");
            helper.assertValueEqual(between.getHealth(), 20F, "health between two rays");
            helper.assertValueEqual(careful.getHealth(), 20F, "health where the ice is broken");
            List.of(onIt, between, careful).forEach(Fixtures::leave);
            helper.succeed();
        });
    }

    // Everything else

    @GameTest(structure = ARENA, maxTicks = ONE_RUN)
    public void withoutATargetItsIceGoesAway(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Rimehare hare = hare(helper, player, START, 3);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(plates(helper).size() > 3, "It should be laying a track");
            Fixtures.leave(player);
            hare.setTarget(null);
            hare.setNoAi(true);
        });
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(plates(helper).isEmpty(), "Nothing should be left");
            helper.succeed();
        });
    }

    @GameTest
    public void leavesHideAndSnowballs(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        Fixtures.floor(helper);
        Fixtures.kill(player, still(helper, Fixtures.MIDDLE, 3));
        int hide = Fixtures.count(helper, Items.RABBIT_HIDE);
        int snowballs = Fixtures.count(helper, Items.SNOWBALL);
        helper.assertTrue(hide >= 1 && hide <= 3, hide + " hides");
        helper.assertTrue(snowballs >= 2 && snowballs <= 6, snowballs + " snowballs");
        Fixtures.leave(player);
        helper.succeed();
    }

    // Helpers

    /** A floor with a player in the middle. */
    static ServerPlayer arena(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, SIZE - 1, 1, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        return Fixtures.player(helper, CENTRE);
    }

    /** One that begins its fight with this player at once. */
    static Rimehare hare(GameTestHelper helper, ServerPlayer player, Vec3 at, int level) {
        Rimehare hare = helper.spawn(RimehareModule.TYPE.entity(), at);
        hare.setBeastLevel(level);
        hare.setTarget(player);
        return hare;
    }

    private static Rimehare still(GameTestHelper helper, Vec3 at, int level) {
        return (Rimehare) Fixtures.beast(helper, RimehareModule.TYPE, level, at);
    }

    /** All that are still there, in the order in which they were laid. */
    static List<RimePlate> plates(GameTestHelper helper) {
        return helper.getEntities(RimehareModule.PLATE).stream().sorted(Comparator.comparingInt(RimePlate::getId)).toList();
    }

    private static RimePlate nearest(GameTestHelper helper, LivingEntity creature) {
        return plates(helper).stream().min(Comparator.comparingDouble(plate -> plate.distanceToSqr(creature))).orElseThrow();
    }

    /** Runs this once, right after the third thump. */
    private static void afterThumps(GameTestHelper helper, Rimehare hare, Runnable action) {
        boolean[] started = {false};
        helper.onEachTick(() -> {
            if (!started[0] && hare.currentAttack() == Rimehare.TRACK) {
                started[0] = true;
                helper.runAfterDelay(20, action);
            }
        });
    }

    /** Runs this once, when its first track has ended in whatever way. */
    private static void whenTheTrackIsOver(GameTestHelper helper, Rimehare hare, Runnable action) {
        boolean[] seen = {false, false};
        helper.onEachTick(() -> {
            seen[0] |= hare.currentAttack() == Rimehare.TRACK;
            if (seen[0] && !seen[1] && hare.currentAttack() == null) {
                seen[1] = true;
                action.run();
            }
        });
    }

    private static void assertTook(GameTestHelper helper, Player player, float damage, String what) {
        float expected = 20 - damage * RimehareModule.TYPE.strength();
        helper.assertTrue(Math.abs(player.getHealth() - expected) < 0.01, what + ": expected " + expected + ", got " + player.getHealth());
    }
}
