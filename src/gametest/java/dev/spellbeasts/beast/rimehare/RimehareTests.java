package dev.spellbeasts.beast.rimehare;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.boss.Legs;
import dev.spellbeasts.test.Fixtures;
import dev.spellbeasts.test.RareFights;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.phys.Vec3;

/** The Rimehare's fight. It has its own will: it lays its track by itself, and the tests only step in. */
public final class RimehareTests {
    /** 24 x 8 x 24 blocks of air. */
    private static final String ARENA = "spellbeasts_test:arena";
    private static final int SIZE = 24;
    private static final Vec3 CENTRE = new Vec3(12, 2, 12);
    private static final Vec3 START = new Vec3(12, 2, 6);
    /** More than enough for one track and the race. */
    private static final int ONE_RUN = 200;

    // The race

    @GameTest(structure = ARENA, maxTicks = ONE_RUN)
    public void laysATrackPastYouAndRacesBack(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Rimehare hare = hare(helper, player, START, 3);
        long[] raceFrom = {0};
        helper.onEachTick(() -> {
            if (hare.currentAttack() == Rimehare.TRACK && raceFrom[0] == 0) {
                raceFrom[0] = helper.getTick();
                List<RimePlate> track = plates(helper);
                helper.assertTrue(track.size() >= 10 && track.size() <= Rimehare.MOST_PLATES, track.size() + " plates");
                double nearest = track.stream().mapToDouble(plate -> plate.distanceTo(player)).min().orElseThrow();
                helper.assertTrue(nearest < 1, "It should pass close by, not at " + nearest);
                helper.assertTrue(track.stream().noneMatch(RimePlate::isLit), "Nothing should be lit yet");
            }
            long tick = helper.getTick() - raceFrom[0];
            if (raceFrom[0] > 0 && tick == 13) {
                long lit = plates(helper).stream().filter(RimePlate::isLit).count();
                helper.assertTrue(lit > 2 && lit < plates(helper).size() - 2, "About half should be lit, not " + lit);
            }
            if (raceFrom[0] > 0 && tick == 22) {
                helper.assertTrue(plates(helper).stream().allMatch(RimePlate::isLit), "All should be lit after the third thump");
            }
            if (player.getHealth() < 20) {
                helper.assertTrue(raceFrom[0] > 0 && tick >= Rimehare.TRACK.windUp(), "It hurt at tick " + tick);
                helper.assertValueEqual(player.getHealth(), 6F, "health after the race");
            }
            if (raceFrom[0] > 0 && hare.currentAttack() == null) {
                helper.assertValueEqual(player.getHealth(), 6F, "health after the race");
                helper.assertFalse(hare.isOpen(), "It should not have tripped");
                double left = helper.relativeVec(hare.position()).distanceTo(START);
                helper.assertTrue(left < 1.5, "It should be back at the start, not " + left + " away");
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
                legs.walkTo(besideTheIce(helper, player, 2), 0, false);
            } else if (hare.currentAttack() == Rimehare.LEAP && hare.isWindingUp()) {
                helper.assertValueEqual(player.getHealth(), 20F, "health off the ice");
            }
        });
        whenTheRaceIsOver(helper, hare, () -> {
            helper.assertValueEqual(player.getHealth(), 8F, "health after the leap");
            helper.assertFalse(hare.isOpen(), "It should not have tripped");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** There must be no strip beside the ice where neither the race nor the leap comes. */
    @GameTest(structure = ARENA, maxTicks = ONE_RUN)
    public void rightBesideTheIceIsNoSafePlace(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Rimehare hare = hare(helper, player, START, 3);
        Legs legs = new Legs(player);
        helper.onEachTick(() -> {
            if (hare.currentAttack() == Rimehare.TRACK) {
                legs.walkTo(besideTheIce(helper, player, 1), 0, false);
            }
        });
        whenTheRaceIsOver(helper, hare, () -> {
            helper.assertTrue(player.getHealth() < 20, "One block beside the ice nothing came");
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
                legs.walkTo(besideTheIce(helper, player, 2), 0, false);
            } else if (hare.currentAttack() == Rimehare.LEAP && ++leaping[0] > 10) {
                // Half a second after it dug its feet in.
                Vec3 aside = hare.position().vectorTo(player.position()).multiply(1, 0, 1).normalize().yRot((float) Math.PI / 2);
                legs.walkTo(player.position().add(aside), 0, false);
            }
        });
        whenTheRaceIsOver(helper, hare, () -> {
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
            RimePlate plate = betweenThem(helper, player);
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
                legs.walkTo(besideTheIce(helper, player, 2), 0, false);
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
        whenTheRaceIsOver(helper, hare, () -> {
            helper.assertFalse(hare.isOpen(), "It should have mended the gap");
            helper.assertTrue(helper.relativeVec(hare.position()).distanceTo(START) < 1.5, "It should be back at the start");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = ONE_RUN)
    public void aBlockInItsWayTripsItToo(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Rimehare hare = hare(helper, player, START, 3);
        afterThumps(helper, hare, () -> {
            BlockPos pos = betweenThem(helper, player).blockPosition();
            helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(pos.above(), Blocks.STONE.defaultBlockState());
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hare.isOpen(), "It should have run into the wall");
            Fixtures.leave(player);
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
                // Nobody survives several races.
                each.setHealth(20);
            }
            coldest[0] = Math.max(coldest[0], player.getTicksFrozen());
            helper.assertValueEqual(dressed.getTicksFrozen(), 0, "frost on someone in leather boots");
        });
        whenTheRaceIsOver(helper, hare, () -> {
            helper.assertTrue(coldest[0] > 40, "Only " + coldest[0] + " ticks of frost");
            Fixtures.leave(player);
            Fixtures.leave(dressed);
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
        whenTheRaceIsOver(helper, hare, () -> {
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
        whenTheRaceIsOver(helper, hare, () -> {
            helper.assertFalse(hare.isOpen(), "Its own track should hold");
            for (RimePlate plate : plates(helper)) {
                Vec3 at = helper.relativeVec(plate.position());
                helper.assertValueEqual(at.y, at.z < 9 ? 2.0 : at.z < 10 ? 3.0 : 3.375, "height of a plate at " + at.z);
            }
            helper.assertTrue(player.getHealth() < 20, "It should have raced over the player");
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
                helper.assertValueEqual(player.getHealth(), 9F, "health after the kick");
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

    @GameTest(structure = ARENA, maxTicks = 300)
    public void frostBloomsOnTheIceFromLevelThree(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        // Too far from the ice.
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, new Vec3(20, 2, 3));
        Rimehare hare = hare(helper, player, START, 3);
        long[] start = {0};
        helper.onEachTick(() -> {
            if (hare.currentAttack() == Rimehare.BLOOM && start[0] == 0) {
                start[0] = helper.getTick();
                player.setHealth(20);
                player.damageCooldownTime = 0;
            }
            long tick = helper.getTick() - start[0];
            if (start[0] > 0 && tick == Rimehare.BLOOM.windUp() - 2) {
                helper.assertValueEqual(player.getHealth(), 20F, "health before the frost");
                helper.assertTrue(plates(helper).stream().filter(RimePlate::isWhole).allMatch(RimePlate::isLit), "All the ice should shine");
            }
            if (start[0] > 0 && tick == Rimehare.BLOOM.length() - 2) {
                helper.assertValueEqual(player.getHealth(), 8F, "health after the frost");
                helper.assertValueEqual(cow.getHealth(), cow.getMaxHealth(), "health of the cow");
                helper.assertTrue(plates(helper).stream().noneMatch(RimePlate::isWhole), "The ice should be used up");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 600)
    public void noFrostBelowLevelThree(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Rimehare hare = hare(helper, player, START, 2);
        int[] races = {0};
        Attack[] before = {null};
        helper.onEachTick(() -> {
            player.setHealth(20);
            Attack now = hare.currentAttack();
            helper.assertTrue(now != Rimehare.BLOOM, "It is too young for that");
            races[0] += now == Rimehare.TRACK && before[0] != now ? 1 : 0;
            before[0] = now;
            if (races[0] == 2) {
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = ONE_RUN)
    public void atLowHealthTheTrackCrossesItself(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Rimehare hare = hare(helper, player, START, 3);
        hare.setHealth(8);
        helper.onEachTick(() -> {
            if (hare.currentAttack() != Rimehare.TRACK) {
                return;
            }
            // In the order in which they were laid.
            List<RimePlate> track = plates(helper);
            helper.assertTrue(track.size() <= Rimehare.MOST_PLATES, track.size() + " plates");
            boolean crosses = false;
            for (int i = 0; i < track.size(); i++) {
                for (int j = i + 5; j < track.size(); j++) {
                    crosses |= track.get(i).distanceTo(track.get(j)) < 0.8;
                }
            }
            helper.assertTrue(crosses, "It should cross itself");
            Fixtures.leave(player);
            helper.succeed();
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
            helper.assertValueEqual(player.getHealth(), 11F, "health after its fists");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // The rare one

    @GameTest(structure = ARENA, maxTicks = 1700)
    public void aRareOneHasTwoMoreAttacks(GameTestHelper helper) {
        RareFights.assertUsesAll(helper, RimehareModule.TYPE, true, 1600);
    }

    @GameTest(structure = ARENA, maxTicks = 1700)
    public void aUsualOneNeverUsesThem(GameTestHelper helper) {
        RareFights.assertUsesAll(helper, RimehareModule.TYPE, false, 1600);
    }

    @GameTest(structure = ARENA, maxTicks = 200)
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

    @GameTest(structure = ARENA, maxTicks = 100)
    public void asAHelperItSlowsYourTarget(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Zombie husk = helper.spawn(EntityTypes.HUSK, CENTRE.add(0, 0, 4));
        husk.setTarget(player);
        Rimehare hare = RimehareModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.COMMAND);
        hare.snapTo(player.position().add(1, 0, 0));
        hare.startHelping(player, 3, 400);
        helper.getLevel().addFreshEntity(hare);
        player.setLastHurtByMob(husk);
        helper.succeedWhen(() -> {
            helper.assertTrue(husk.hasEffect(MobEffects.SLOWNESS), "The husk isn't slow yet");
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "It hasn't kicked yet");
            helper.assertTrue(plates(helper).isEmpty(), "A helper lays no ice");
            hare.discard();
            Fixtures.leave(player);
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

    /** The test world stands still in the morning, so by day is what it can ask here. */
    @GameTest
    public void livesOnSnowAndByDayOnlyInIceCaves(GameTestHelper helper) {
        for (ResourceKey<Biome> key : List.of(Biomes.SNOWY_PLAINS, Biomes.FROZEN_RIVER, Biomes.DEEP_FROZEN_OCEAN, Biomes.ICE_CAVES)) {
            helper.assertTrue(biome(helper, key).is(RimehareModule.TYPE.biomes()), "Missing in " + key.identifier());
        }
        helper.assertFalse(biome(helper, Biomes.PLAINS).is(RimehareModule.TYPE.biomes()), "In the plains");
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        BlockPos pos = player.blockPosition();
        helper.setBiome(Biomes.SNOWY_PLAINS);
        helper.assertFalse(RimehareModule.TYPE.spawns().fits(helper.getLevel(), pos, player), "By day on the surface");
        helper.setBiome(Biomes.ICE_CAVES);
        helper.assertTrue(RimehareModule.TYPE.spawns().fits(helper.getLevel(), pos, player), "By day in an ice cave");
        Fixtures.leave(player);
        helper.succeed();
    }

    // Helpers

    /** A floor with a player in the middle. */
    private static ServerPlayer arena(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, SIZE - 1, 1, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        return Fixtures.player(helper, CENTRE);
    }

    /** One that begins its fight with this player at once. */
    private static Rimehare hare(GameTestHelper helper, ServerPlayer player, Vec3 at, int level) {
        Rimehare hare = helper.spawn(RimehareModule.TYPE.entity(), at);
        hare.setBeastLevel(level);
        hare.setTarget(player);
        return hare;
    }

    private static Rimehare still(GameTestHelper helper, Vec3 at, int level) {
        return (Rimehare) Fixtures.beast(helper, RimehareModule.TYPE, level, at);
    }

    /** All that are still there, in the order in which they were laid. */
    private static List<RimePlate> plates(GameTestHelper helper) {
        return helper.getEntities(RimehareModule.PLATE).stream().sorted(Comparator.comparingInt(RimePlate::getId)).toList();
    }

    private static RimePlate nearest(GameTestHelper helper, LivingEntity creature) {
        return plates(helper).stream().min(Comparator.comparingDouble(plate -> plate.distanceToSqr(creature))).orElseThrow();
    }

    /** So many blocks away from the plate that is nearest to this creature. */
    private static Vec3 besideTheIce(GameTestHelper helper, LivingEntity creature, double blocks) {
        Vec3 plate = nearest(helper, creature).position();
        return plate.add(creature.position().subtract(plate).multiply(1, 0, 1).normalize().scale(blocks));
    }

    /** A plate that the hare will run over before it comes to the player. */
    private static RimePlate betweenThem(GameTestHelper helper, ServerPlayer player) {
        List<RimePlate> track = plates(helper);
        return track.get(track.indexOf(nearest(helper, player)) + 3);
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

    /** Runs this once, when its first race has ended in whatever way. */
    private static void whenTheRaceIsOver(GameTestHelper helper, Rimehare hare, Runnable action) {
        boolean[] seen = {false, false};
        helper.onEachTick(() -> {
            seen[0] |= hare.currentAttack() == Rimehare.TRACK;
            if (seen[0] && !seen[1] && hare.currentAttack() == null) {
                seen[1] = true;
                action.run();
            }
        });
    }

    private static Holder<Biome> biome(GameTestHelper helper, ResourceKey<Biome> key) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key);
    }
}
