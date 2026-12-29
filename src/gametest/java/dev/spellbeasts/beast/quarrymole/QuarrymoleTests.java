package dev.spellbeasts.beast.quarrymole;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.test.Fixtures;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The Quarrymole's fight: where it comes out, when it hits, and what light does to it. */
public final class QuarrymoleTests {
    /** So much health that a player lives through a whole fight without doing anything. */
    private static final double TOUGH = 1000;
    /** Where {@link #burstingMole} comes out of the far wall of {@link #cave}. */
    private static final BlockPos EXIT = new BlockPos(3, 2, 6);

    // Where it comes out

    @GameTest
    public void tunnelAlwaysHasAFairSpot(GameTestHelper helper) {
        rock(helper, Blocks.STONE);
        carve(helper, 4, 2, 0, 4, 3, 7);
        checkSpots(helper, new Vec3(4.5, 2, 2), 0, 0, EnumSet.noneOf(Direction.class));
        helper.succeed();
    }

    @GameTest
    public void roomHasSpotsInWallsFloorAndCeiling(GameTestHelper helper) {
        rock(helper, Blocks.DEEPSLATE);
        carve(helper, 2, 2, 2, 5, 5, 5);
        Set<Direction> found = EnumSet.noneOf(Direction.class);
        // From two opposite corners, looking across, up and down.
        for (int pitch = -45; pitch <= 45; pitch += 45) {
            checkSpots(helper, new Vec3(2.5, 2, 2.5), -45, pitch, found);
            checkSpots(helper, new Vec3(5.5, 2, 5.5), 135, pitch, found);
        }
        helper.assertValueEqual(found, EnumSet.allOf(Direction.class), "sides it can come out of");
        helper.succeed();
    }

    @GameTest(maxTicks = 60)
    public void leapFallsShortWhereYouCanNotDodge(GameTestHelper helper) {
        rock(helper, Blocks.STONE);
        carve(helper, 4, 2, 0, 4, 3, 6);
        // At the end of a tunnel one block wide, looking at the rock.
        ServerPlayer player = tough(helper, new Vec3(4.5, 2, 6.5));
        Quarrymole mole = mole(helper, new Vec3(4.5, 2, 0.5));
        mole.onAppear(helper.getLevel());
        mole.setTarget(player);
        helper.assertTrue(BurstSpot.find(mole, player, true, List.of()) == null, "There is no fair place in front of you");
        BurstSpot last = null;
        for (int i = 0; i < 100; i++) {
            BurstSpot spot = BurstSpot.find(mole, player, false, List.of());
            if (spot != null) {
                last = spot;
                helper.assertTrue(helper.relativeVec(spot.exit()).z < 1.4, "Too near: " + helper.relativeVec(spot.exit()));
            }
        }
        helper.assertTrue(last != null, "It should find a place farther away");
        mole.startBurst(player, last, false);
        helper.runAfterDelay(34, () -> {
            helper.assertFalse(mole.isHidden(), "It should be out");
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health of a player who couldn't dodge");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void neverComesOutOfPlanksOrThinWalls(GameTestHelper helper) {
        rock(helper, Blocks.OAK_PLANKS);
        carve(helper, 2, 2, 2, 6, 5, 6);
        // One layer of stone with planks behind it. The mole wouldn't fit in there.
        for (int x = 2; x <= 6; x++) {
            helper.setBlock(x, 3, 7, Blocks.STONE);
        }
        Quarrymole mole = mole(helper, new Vec3(4.5, 2, 4.5));
        ServerPlayer player = Fixtures.player(helper, new Vec3(4.5, 2, 2.5));
        for (int i = 0; i < 50; i++) {
            helper.assertTrue(BurstSpot.find(mole, player, false, List.of()) == null, "Found a spot in planks or a thin wall");
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void neverComesOutOverLava(GameTestHelper helper) {
        rock(helper, Blocks.STONE);
        carve(helper, 1, 3, 1, 6, 5, 6);
        for (int x = 1; x <= 6; x++) {
            for (int z = 2; z <= 6; z++) {
                helper.setBlock(x, 2, z, Blocks.LAVA);
            }
        }
        Quarrymole mole = mole(helper, new Vec3(3.5, 3, 1.5));
        ServerPlayer player = Fixtures.player(helper, new Vec3(3.5, 3, 1.5));
        for (int i = 0; i < 50; i++) {
            BurstSpot spot = BurstSpot.find(mole, player, true, List.of());
            helper.assertTrue(spot == null || helper.relativeVec(spot.exit()).z < 2, "It would fall into lava");
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void neverLeapsPastYouIntoLava(GameTestHelper helper) {
        rock(helper, Blocks.STONE);
        carve(helper, 1, 3, 1, 6, 5, 6);
        for (int x = 1; x <= 6; x++) {
            helper.setBlock(x, 2, 1, Blocks.LAVA);
            helper.setBlock(x, 2, 2, Blocks.LAVA);
        }
        Quarrymole mole = mole(helper, new Vec3(3.5, 3, 5.5));
        ServerPlayer player = Fixtures.player(helper, new Vec3(3.5, 3, 3.5));
        for (int i = 0; i < 50; i++) {
            BurstSpot spot = BurstSpot.find(mole, player, true, List.of());
            if (spot != null) {
                Vec3 exit = helper.relativeVec(spot.exit());
                Vec3 landing = exit.add(new Vec3(3.5, 3, 3.5).subtract(exit).multiply(1, 0, 1).normalize().scale(4));
                helper.assertTrue(landing.z >= 3 || landing.x < 1 || landing.x > 7, "From " + exit + " it would land in lava");
            }
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Looks for many spots and checks each by its own means, not with the code under test. */
    private static void checkSpots(GameTestHelper helper, Vec3 at, float yaw, float pitch, Set<Direction> found) {
        Quarrymole mole = mole(helper, at);
        ServerPlayer player = Fixtures.player(helper, at);
        player.snapTo(player.position(), yaw, pitch);
        int count = 0;
        for (int i = 0; i < 200; i++) {
            BurstSpot spot = BurstSpot.find(mole, player, true, List.of());
            if (spot == null) {
                continue;
            }
            count++;
            found.add(spot.face());
            double distance = spot.exit().distanceTo(player.position());
            helper.assertTrue(distance >= 2 && distance <= 5, "Distance " + distance);
            helper.assertTrue(helper.getLevel().getBlockState(spot.rock()).is(Blocks.STONE)
                    || helper.getLevel().getBlockState(spot.rock()).is(Blocks.DEEPSLATE), "Not natural rock");
            AABB body = mole.getDimensions(mole.getPose()).makeBoundingBox(spot.exit());
            helper.assertTrue(helper.getLevel().noCollision(body), "It can't stand at " + helper.relativeVec(spot.exit()));
            mole.setPos(spot.exit());
            helper.assertTrue(player.hasLineOfSight(mole), "The player can't see " + helper.relativeVec(spot.exit()));
        }
        // It looks again every half second, so finding one most of the time is enough to never wait long. The lines are
        // random: 200 tries keep plain bad luck from failing this.
        helper.assertTrue(count >= 120, "Found a spot only " + count + " times out of 200, looking " + yaw + "/" + pitch);
        mole.discard();
        Fixtures.leave(player);
    }

    // The fight

    @GameTest(maxTicks = 1200)
    public void wholeFightChangesNoBlockAndNeverSticks(GameTestHelper helper) {
        rock(helper, Blocks.STONE);
        carve(helper, 1, 2, 1, 6, 4, 6);
        List<BlockState> before = blocks(helper);
        ServerPlayer player = tough(helper, new Vec3(3.5, 2, 3.5));
        Quarrymole mole = mole(helper, new Vec3(5.5, 2, 5.5));
        mole.setPersistenceRequired();
        mole.setTarget(player);
        int[] bursts = {0};
        boolean[] wasHidden = {false};
        helper.onEachTick(() -> {
            if (mole.isRemoved() || player.isRemoved()) {
                return;
            }
            if (wasHidden[0] && !mole.isHidden()) {
                bursts[0]++;
            }
            wasHidden[0] = mole.isHidden();
            if (!mole.isHidden()) {
                helper.assertTrue(helper.getLevel().noCollision(mole, mole.getBoundingBox().deflate(0.01)), "It is stuck in the rock");
                helper.assertTrue(helper.getBounds().inflate(0.1).contains(mole.position()), "It left the cave");
            }
        });
        helper.runAtTickTime(1100, () -> {
            helper.assertTrue(bursts[0] >= 3, "It came out only " + bursts[0] + " times");
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "It never hit a player who stood still");
            helper.assertValueEqual(mole.getHealth(), mole.getMaxHealth(), "its health, because the rock must not hurt it");
            helper.assertValueEqual(blocks(helper), before, "blocks after the fight");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void burstHitsWhoeverStaysInItsLine(GameTestHelper helper) {
        burst(helper, false);
    }

    @GameTest(maxTicks = 80)
    public void burstMissesWhoeverStepsAside(GameTestHelper helper) {
        burst(helper, true);
    }

    /** Lets it burst out of the end of a cave at a player 3 blocks away, who may step aside when the aim has locked. */
    private static void burst(GameTestHelper helper, boolean dodge) {
        ServerPlayer player = cave(helper);
        Quarrymole mole = burstingMole(helper, player);
        helper.runAfterDelay(16, () -> {
            helper.assertTrue(mole.isHidden() && !mole.isPickable(), "It should still be in the rock");
            helper.assertFalse(mole.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 5), "Nothing can hurt it there");
            if (dodge) {
                player.snapTo(player.position().add(2, 0, 0));
            }
        });
        helper.runAfterDelay(19, () -> helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health before it is out"));
        helper.runAfterDelay(23, () -> helper.assertFalse(mole.isHidden(), "It should be out"));
        helper.runAfterDelay(34, () -> {
            helper.assertValueEqual(player.getHealth() < player.getMaxHealth(), !dodge, "whether it hit");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void blockInItsWayStopsTheBurst(GameTestHelper helper) {
        ServerPlayer player = cave(helper);
        Quarrymole mole = burstingMole(helper, player);
        helper.runAfterDelay(10, () -> helper.setBlock(EXIT, Blocks.COBBLESTONE));
        helper.runAfterDelay(26, () -> {
            helper.assertTrue(mole.isHidden() && mole.currentAttack() == null, "It should have stayed in the rock");
            helper.assertBlockPresent(Blocks.COBBLESTONE, EXIT);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void weakItCracksThreeSpots(GameTestHelper helper) {
        ServerPlayer player = cave(helper);
        Quarrymole mole = burstingMole(helper, player);
        helper.assertValueEqual(mole.spots.size(), 1, "cracks at full health");
        // Only now, because players in the tests next door make it healthier when it gets its target.
        mole.setHealth(mole.getMaxHealth() / 5);
        int three = 0;
        for (int i = 0; i < 20; i++) {
            mole.startBurst(player, mole.spots.getFirst(), true);
            three += mole.spots.size() == 3 ? 1 : 0;
            for (BurstSpot spot : mole.spots) {
                helper.assertTrue(mole.spots.stream().filter(other -> other.surface().distanceTo(spot.surface()) < 2).count() == 1,
                        "Two cracks are too close together");
            }
        }
        // In a cave this small it may fail to find a place for all three. It worked 1969 times out of 2000, so bad luck fails
        // this less than once in a million runs.
        helper.assertTrue(three >= 14, "It cracked three spots only " + three + " times out of 20");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 160)
    public void waitsFiveSecondsBeforeItsFirstAttack(GameTestHelper helper) {
        ServerPlayer player = cave(helper);
        Quarrymole mole = mole(helper, new Vec3(4.5, 2, 6.5));
        mole.onAppear(helper.getLevel());
        mole.setTarget(player);
        helper.onEachTick(() -> {
            if (helper.getTick() < Quarrymole.WARNING) {
                helper.assertTrue(mole.isHidden() && mole.currentAttack() == null, "It attacked without a warning");
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(mole.currentAttack() == Quarrymole.BURST, "It never attacked");
            Fixtures.leave(player);
        });
    }

    @GameTest(maxTicks = 80)
    public void rakesTwiceUpClose(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = tough(helper, new Vec3(4, 2, 5.5));
        Quarrymole mole = mole(helper, new Vec3(4, 2, 4));
        mole.setYBodyRot(0);
        mole.setTarget(player);
        Poses.attack(mole, Quarrymole.RAKE);
        float[] after = new float[2];
        helper.runAfterDelay(11, () -> helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health in the wind-up"));
        helper.runAfterDelay(20, () -> after[0] = player.getHealth());
        helper.runAfterDelay(44, () -> {
            after[1] = player.getHealth();
            helper.assertTrue(after[0] < player.getMaxHealth(), "The first blow missed");
            helper.assertTrue(after[1] < after[0], "The second blow missed");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void moundRunsOnlyThroughEarthAndThrows(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = tough(helper, new Vec3(1.5, 2, 6.5));
        Quarrymole mole = mole(helper, new Vec3(1.5, 2, 1.5));
        mole.setOnGround(true);
        helper.assertTrue(mole.pickAttack(player, 5) == Quarrymole.MOUND_RUN, "It should run through stone");
        helper.setBlock(1, 1, 4, Blocks.OAK_PLANKS);
        helper.assertTrue(mole.pickAttack(player, 5) == null, "Planks are in the way");
        helper.setBlock(1, 1, 4, Blocks.STONE);
        mole.setTarget(player);
        Poses.attack(mole, Quarrymole.MOUND_RUN);
        helper.succeedWhen(() -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "It missed");
            helper.assertTrue(player.getDeltaMovement().y > 0.4, "It should throw the player up");
            Fixtures.leave(player);
        });
    }

    @GameTest(maxTicks = 260)
    public void digsInAfterThreeSecondsInTheOpen(GameTestHelper helper) {
        ServerPlayer player = cave(helper);
        Quarrymole mole = burstingMole(helper, player);
        int[] at = new int[2];
        helper.onEachTick(() -> {
            if (at[0] == 0 && !mole.isHidden()) {
                at[0] = (int) helper.getTick();
            } else if (at[0] != 0 && at[1] == 0 && mole.isHidden()) {
                at[1] = (int) helper.getTick();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(at[1] != 0, "It is still out");
            // The leap and its daze, 60 ticks of fighting, up to one pair of blows, and the digging.
            int out = at[1] - at[0];
            helper.assertTrue(out >= 100 && out <= 190, "It was out for " + out + " ticks");
            Fixtures.leave(player);
        });
    }

    @GameTest
    public void playerOnAPillarIsInReachWhereItCanDig(GameTestHelper helper) {
        Fixtures.floor(helper);
        for (int y = 2; y < 6; y++) {
            helper.setBlock(5, y, 5, Blocks.OAK_PLANKS);
        }
        ServerPlayer player = Fixtures.player(helper, new Vec3(5.5, 6, 5.5));
        Quarrymole mole = mole(helper, new Vec3(1.5, 2, 1.5));
        mole.setOnGround(true);
        helper.setBlock(1, 0, 1, Blocks.STONE);
        helper.assertTrue(mole.canReach(player), "It can come at the player through the rock");
        helper.setBlock(1, 1, 1, Blocks.OAK_PLANKS);
        helper.assertFalse(mole.canReach(player), "It can't dig through planks");
        Fixtures.leave(player);
        helper.succeed();
    }

    // What only a rare one does

    @GameTest(maxTicks = 100)
    public void fissureLeavesRoomBetweenItsLines(GameTestHelper helper) {
        Fixtures.floor(helper);
        List<BlockState> before = blocks(helper);
        ServerPlayer ahead = tough(helper, new Vec3(4.5, 2, 5));
        // Nearly 5 blocks away, halfway between two lines.
        ServerPlayer between = tough(helper, new Vec3(5.9, 2, 5.5));
        Quarrymole mole = mole(helper, new Vec3(4.5, 2, 1));
        mole.setYBodyRot(0);
        mole.setTarget(ahead);
        Poses.attack(mole, Quarrymole.FISSURE);
        helper.runAfterDelay(Quarrymole.FISSURE.windUp() + Quarrymole.CRACKS_FOR, () ->
                helper.assertValueEqual(ahead.getHealth(), ahead.getMaxHealth(), "health while the ground only cracks"));
        helper.runAfterDelay(Quarrymole.FISSURE.windUp() + Quarrymole.FISSURE.active(), () -> {
            helper.assertTrue(ahead.getHealth() < ahead.getMaxHealth(), "It missed whoever stayed");
            helper.assertValueEqual(between.getHealth(), between.getMaxHealth(), "health between the lines");
            helper.assertValueEqual(blocks(helper), before, "blocks afterwards");
            mole.discard();
            Fixtures.leave(ahead);
            Fixtures.leave(between);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void upheavalHitsWhoeverStays(GameTestHelper helper) {
        upheaval(helper, false);
    }

    @GameTest(maxTicks = 100)
    public void upheavalMissesWhoeverLeavesTheCracks(GameTestHelper helper) {
        upheaval(helper, true);
    }

    /** @param leaves whether the player walks off once the ground cracks */
    private static void upheaval(GameTestHelper helper, boolean leaves) {
        Fixtures.floor(helper);
        ServerPlayer player = tough(helper, new Vec3(2.5, 2, 5.5));
        Quarrymole mole = mole(helper, new Vec3(2.5, 2, 1));
        mole.setTarget(player);
        Poses.attack(mole, Quarrymole.UPHEAVAL);
        int locked = Quarrymole.UPHEAVAL.windUp() + Quarrymole.FOLLOWS_BELOW;
        int[] tick = {0};
        helper.onEachTick(() -> {
            // No faster than a player walks, and a quarter of a second late.
            if (leaves && ++tick[0] > locked + 5 && tick[0] < locked + 20) {
                player.setPos(player.position().add(4.3 / 20, 0, 0));
            }
        });
        helper.runAfterDelay(locked, () -> helper.assertTrue(mole.isHidden(), "It should be under the ground"));
        helper.runAfterDelay(Quarrymole.UPHEAVAL.windUp() + Quarrymole.UPHEAVAL.active() + 2, () -> {
            helper.assertFalse(mole.isHidden(), "It should be out");
            helper.assertValueEqual(player.getHealth() < player.getMaxHealth(), !leaves, "whether it hit");
            mole.discard();
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void onlyARareOneSplitsTheGroundAndDives(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        Fixtures.floor(helper);
        ServerPlayer player = tough(helper, new Vec3(4, 2, 6));
        Quarrymole mole = mole(helper, new Vec3(4, 2, 1));
        mole.setOnGround(true);
        // It has been out for long enough, so it wants to get back into the ground.
        helper.assertTrue(mole.pickAttack(player, 5) == Quarrymole.DIG_IN, "An ordinary one digs in");
        helper.assertTrue(mole.pickAttack(player, 5) == Quarrymole.DIG_IN, "Every time");
        mole.setRare(true);
        helper.assertValueEqual(mole.getMaxHealth(), 172.5F, "health of a rare one");
        helper.assertTrue(mole.pickAttack(player, 5) == Quarrymole.UPHEAVAL, "A rare one dives");
        helper.assertTrue(mole.pickAttack(player, 5) == Quarrymole.DIG_IN, "But only every second time");
        mole.stayOut();
        helper.assertTrue(mole.pickAttack(player, 5) == Quarrymole.FISSURE, "In the open it splits the ground");
        helper.assertTrue(mole.pickAttack(player, 5) != Quarrymole.FISSURE, "But not twice in a row");
        mole.discard();
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 300)
    public void comesUpInALairBuiltOfPlanks(GameTestHelper helper) {
        rock(helper, Blocks.OAK_PLANKS);
        carve(helper, 1, 2, 1, 6, 4, 6);
        ServerPlayer player = tough(helper, new Vec3(3.5, 2, 3.5));
        Quarrymole mole = mole(helper, new Vec3(5.5, 2, 5.5));
        mole.setHomeTo(mole.blockPosition(), 16);
        mole.hide();
        mole.setTarget(player);
        helper.succeedWhen(() -> {
            helper.assertTrue(!mole.isHidden() && player.getHealth() < player.getMaxHealth(), "It should come up and fight on foot");
            mole.discard();
            Fixtures.leave(player);
        });
    }

    @GameTest(maxTicks = 300)
    public void healsWhereItCanNotComeOut(GameTestHelper helper) {
        rock(helper, Blocks.OAK_PLANKS);
        carve(helper, 1, 2, 1, 6, 4, 6);
        ServerPlayer player = tough(helper, new Vec3(3.5, 2, 3.5));
        Quarrymole mole = mole(helper, new Vec3(5.5, 2, 5.5));
        mole.hide();
        mole.setTarget(player);
        mole.setHealth(mole.getMaxHealth() / 2);
        float before = mole.getHealth();
        helper.runAfterDelay(190, () -> helper.assertValueEqual(mole.getHealth(), before, "health at first"));
        helper.succeedWhen(() -> {
            helper.assertTrue(mole.getHealth() > before, "It should heal");
            helper.assertTrue(mole.isHidden() && !mole.isRemoved(), "It should wait in the rock");
            Fixtures.leave(player);
        });
    }

    // Light

    @GameTest(maxTicks = 120)
    public void lightInItsFaceOpensItAfterHalfASecond(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = tough(helper, new Vec3(4, 2, 1));
        Quarrymole mole = lookedAt(helper, player);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.LANTERN));
        helper.runAfterDelay(8, () -> helper.assertFalse(mole.isOpen(), "Too soon"));
        helper.runAfterDelay(13, () -> helper.assertTrue(mole.isOpen(), "The lantern should have opened it"));
        helper.runAfterDelay(68, () -> helper.assertTrue(mole.isOpen(), "It should stay open for 60 ticks"));
        helper.runAfterDelay(76, () -> {
            helper.assertFalse(mole.isOpen(), "It should have closed again");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void torchInTheHandIsNotEnough(GameTestHelper helper) {
        noLight(helper, Items.TORCH, 0);
    }

    @GameTest(maxTicks = 40)
    public void lightMustBeNear(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = tough(helper, new Vec3(4, 2, 0.2));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LANTERN));
        // 6.8 blocks away.
        Quarrymole mole = mole(helper, new Vec3(4, 2, 7));
        mole.removeFreeWill();
        player.lookAt(EntityAnchorArgument.Anchor.EYES, mole.getEyePosition());
        helper.runAfterDelay(30, () -> {
            helper.assertFalse(mole.isOpen(), "The light is too far away");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void spectatorsLightDoesNothing(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = tough(helper, new Vec3(4, 2, 1));
        player.setGameMode(GameType.SPECTATOR);
        Quarrymole mole = lookedAt(helper, player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LANTERN));
        helper.runAfterDelay(30, () -> {
            helper.assertFalse(mole.isOpen(), "A spectator can't take part");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void lightMustPointAtIt(GameTestHelper helper) {
        noLight(helper, Items.LANTERN, 90);
    }

    /** A player with this item, turned this far away from the mole, must not open it. */
    private static void noLight(GameTestHelper helper, Item item, float turn) {
        Fixtures.floor(helper);
        ServerPlayer player = tough(helper, new Vec3(4, 2, 1));
        Quarrymole mole = lookedAt(helper, player);
        player.setYRot(turn);
        player.setYHeadRot(turn);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        helper.runAfterDelay(30, () -> {
            helper.assertFalse(mole.isOpen(), "It should not mind");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** A mole in the open, 3 blocks in front of a player who looks at it. */
    private static Quarrymole lookedAt(GameTestHelper helper, ServerPlayer player) {
        Quarrymole mole = mole(helper, new Vec3(4, 2, 4));
        player.lookAt(EntityAnchorArgument.Anchor.EYES, mole.getEyePosition());
        return mole;
    }

    @GameTest(maxTicks = 60)
    public void lampWhereItComesOutOpensIt(GameTestHelper helper) {
        ServerPlayer player = cave(helper);
        Quarrymole mole = burstingMole(helper, player);
        helper.setBlock(EXIT.above(), Blocks.GLOWSTONE);
        helper.runAfterDelay(24, () -> {
            helper.assertTrue(mole.isOpen(), "The lamp should have opened it");
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health of the player");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void lightIsReadFromTheBlock(GameTestHelper helper) {
        for (Item item : List.of(Items.LANTERN, Items.GLOWSTONE, Items.SEA_LANTERN, Items.JACK_O_LANTERN, Items.SHROOMLIGHT,
                Items.CAMPFIRE, Items.LAVA_BUCKET, Items.OCHRE_FROGLIGHT, Items.BEACON)) {
            helper.assertTrue(Quarrymole.lightOf(new ItemStack(item)) >= Quarrymole.BRIGHT_ITEM, item + " is bright");
        }
        for (Item item : List.of(Items.STONE, Items.TORCH, Items.SOUL_TORCH, Items.REDSTONE_TORCH, Items.WATER_BUCKET, Items.CANDLE, Items.IRON_SWORD, Items.AIR)) {
            helper.assertTrue(Quarrymole.lightOf(new ItemStack(item)) < Quarrymole.BRIGHT_ITEM, item + " is not bright");
        }
        helper.assertValueEqual(Quarrymole.lightOf(LightBlock.setLightOnStack(new ItemStack(Items.LIGHT), 5)), 5, "a light block set to 5");
        helper.succeed();
    }

    // What it leaves behind

    @GameTest
    public void leavesEssenceOrFillsTheHotTool(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        Fixtures.hold(player, Items.IRON_SWORD, false);
        Fixtures.kill(player, Fixtures.beast(helper, QuarrymoleModule.TYPE, 3, Fixtures.MIDDLE));
        helper.assertTrue(Fixtures.count(helper, ModItems.BEAST_ESSENCE) >= 4, "essence");
        ItemStack hot = Fixtures.hold(player, Items.IRON_PICKAXE, true);
        Fixtures.kill(player, Fixtures.beast(helper, QuarrymoleModule.TYPE, 2, Fixtures.MIDDLE));
        helper.assertValueEqual(BeastItems.level(hot, QuarrymoleModule.TYPE.id()), 2, "level in the hot pickaxe");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void dropsRawMetal(GameTestHelper helper) {
        checkDrops(helper, new ItemStack(Items.IRON_SWORD), 0);
    }

    @GameTest
    public void lootingAddsRawMetal(GameTestHelper helper) {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(helper.getLevel().registryAccess().getOrThrow(Enchantments.LOOTING), 3);
        checkDrops(helper, sword, 3);
    }

    /** Kills 40 and expects 1 to 3 raw iron and 0 or 1 raw gold from each, with up to this many more of both. */
    private static void checkDrops(GameTestHelper helper, ItemStack sword, int more) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        int[] iron = new int[40];
        int[] gold = new int[40];
        for (int i = 0; i < iron.length; i++) {
            Fixtures.kill(player, Fixtures.beast(helper, QuarrymoleModule.TYPE, 1, Fixtures.MIDDLE));
            iron[i] = Fixtures.count(helper, Items.RAW_IRON);
            gold[i] = Fixtures.count(helper, Items.RAW_GOLD);
            helper.killAllEntitiesOfClass(ItemEntity.class);
        }
        Arrays.sort(iron);
        Arrays.sort(gold);
        String found = "raw iron " + Arrays.toString(iron) + ", raw gold " + Arrays.toString(gold);
        helper.assertTrue(iron[0] >= 1 && iron[39] <= 3 + more && gold[39] <= 1 + more, "Too few or too many: " + found);
        helper.assertTrue(gold[0] < gold[39] && iron[0] < iron[39], "Always the same: " + found);
        helper.assertTrue(more == 0 || iron[39] > 3 && gold[39] > 1, "Looting adds nothing: " + found);
        Fixtures.leave(player);
        helper.succeed();
    }
    @GameTest
    public void staysHiddenThroughSavingAndLoading(GameTestHelper helper) {
        Quarrymole mole = mole(helper, Fixtures.MIDDLE);
        mole.onAppear(helper.getLevel());
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        mole.saveWithoutId(output);
        Quarrymole loaded = QuarrymoleModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.LOAD);
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), output.buildResult()));
        helper.assertTrue(loaded.isHidden(), "It should still be hidden");
        helper.assertValueEqual(loaded.beastLevel(), 3, "level");
        mole.discard();
        helper.succeed();
    }

    @GameTest(maxTicks = 100)
    public void comesUpAgainWithNobodyToFight(GameTestHelper helper) {
        rock(helper, Blocks.STONE);
        carve(helper, 2, 2, 2, 5, 4, 5);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4.5, 2, 4.5));
        // A helper, because a wild one would hear the players in the tests next door.
        Quarrymole mole = helperMole(helper, player, new Vec3(3.5, 2, 3.5));
        mole.hide();
        helper.succeedWhen(() -> {
            helper.assertTrue(!mole.isHidden() && mole.currentAttack() == null, "It should stand in the cave again");
            mole.discard();
            Fixtures.leave(player);
        });
    }

    @GameTest
    public void twentyFourStonesCallIt(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        Fixtures.hold(player, Items.IRON_PICKAXE, false);
        BlockPos pos = Fixtures.middleBlock().east();
        for (int i = 0; i < MinedStone.ENOUGH; i++) {
            helper.assertFalse(MinedStone.hasMinedEnough(player), "Too soon, after " + i);
            helper.setBlock(pos, Blocks.OAK_PLANKS);
            player.gameMode.destroyBlock(helper.absolutePos(pos));
            helper.setBlock(pos, Blocks.DEEPSLATE);
            player.gameMode.destroyBlock(helper.absolutePos(pos));
        }
        helper.assertTrue(MinedStone.hasMinedEnough(player), "24 blocks of stone are enough");
        Fixtures.leave(player);
        helper.succeed();
    }

    // Helping

    @GameTest(maxTicks = 160)
    public void helperBurstsUnderItsTargetAndHoldsIt(GameTestHelper helper) {
        rock(helper, Blocks.OAK_PLANKS);
        carve(helper, 1, 2, 1, 6, 5, 6);
        ServerPlayer player = tough(helper, new Vec3(2, 2, 2));
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(5.5, 2, 5.5));
        Quarrymole mole = helperMole(helper, player, new Vec3(3.5, 2, 2.5));
        player.setLastHurtMob(husk);
        helper.succeedWhen(() -> {
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "It never hit the husk");
            helper.assertTrue(husk.hasEffect(MobEffects.SLOWNESS), "It should hold the husk");
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health of its owner");
            mole.discard();
            Fixtures.leave(player);
        });
    }

    @GameTest(maxTicks = 500)
    public void helperBurstsEveryFiveSeconds(GameTestHelper helper) {
        rock(helper, Blocks.OAK_PLANKS);
        carve(helper, 1, 2, 1, 6, 5, 6);
        ServerPlayer player = tough(helper, new Vec3(2, 2, 2));
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(4.5, 2, 4.5));
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(TOUGH);
        husk.setHealth((float) TOUGH);
        Quarrymole mole = helperMole(helper, player, new Vec3(3.5, 2, 2.5));
        player.setLastHurtMob(husk);
        List<Integer> hits = new ArrayList<>();
        float[] health = {husk.getHealth()};
        helper.onEachTick(() -> {
            if (husk.getHealth() < health[0]) {
                hits.add((int) helper.getTick());
            }
            health[0] = husk.getHealth();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hits.size() == 3, "Hits so far: " + hits);
            for (int i = 1; i < 3; i++) {
                int pause = hits.get(i) - hits.get(i - 1);
                helper.assertTrue(pause >= 90 && pause <= 125, "Hits at " + hits);
            }
            mole.discard();
            Fixtures.leave(player);
        });
    }

    // Setting the scene

    /** Fills the whole test with one block. */
    private static void rock(GameTestHelper helper, Block block) {
        fill(helper, 0, 0, 0, 7, 7, 7, block);
    }

    /** Fills this part of the test with air. */
    private static void carve(GameTestHelper helper, int x1, int y1, int z1, int x2, int y2, int z2) {
        fill(helper, x1, y1, z1, x2, y2, z2, Blocks.AIR);
    }

    private static void fill(GameTestHelper helper, int x1, int y1, int z1, int x2, int y2, int z2, Block block) {
        for (BlockPos pos : BlockPos.betweenClosed(x1, y1, z1, x2, y2, z2)) {
            helper.setBlock(pos, block);
        }
    }

    /** Every block of the test, to compare before and after. */
    private static List<BlockState> blocks(GameTestHelper helper) {
        List<BlockState> states = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 7, 7)) {
            states.add(helper.getBlockState(pos));
        }
        return states;
    }

    /** A cave of stone, with a player near one end who looks at the other. */
    private static ServerPlayer cave(GameTestHelper helper) {
        rock(helper, Blocks.STONE);
        carve(helper, 1, 2, 1, 6, 4, 6);
        return tough(helper, new Vec3(3.5, 2, 2.5));
    }

    /** A level III mole with its own will. */
    private static Quarrymole mole(GameTestHelper helper, Vec3 at) {
        BeastEntity mole = helper.spawn(QuarrymoleModule.TYPE.entity(), at);
        mole.setBeastLevel(3);
        return (Quarrymole) mole;
    }

    /** A mole that is about to burst out of the far wall of {@link #cave}, straight at the player. */
    private static Quarrymole burstingMole(GameTestHelper helper, ServerPlayer player) {
        Quarrymole mole = mole(helper, new Vec3(3.5, 2, 6.5));
        mole.onAppear(helper.getLevel());
        mole.setTarget(player);
        mole.startBurst(player, new BurstSpot(helper.absolutePos(EXIT.south()), Direction.NORTH), true);
        return mole;
    }

    /** A level III mole from the player's book. */
    private static Quarrymole helperMole(GameTestHelper helper, ServerPlayer player, Vec3 at) {
        Quarrymole mole = QuarrymoleModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        mole.snapTo(helper.absoluteVec(at));
        mole.startHelping(player, 3, 400);
        helper.getLevel().addFreshEntity(mole);
        return mole;
    }

    /** A player who can take any number of hits. */
    private static ServerPlayer tough(GameTestHelper helper, Vec3 at) {
        ServerPlayer player = Fixtures.player(helper, at);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(TOUGH);
        player.setHealth((float) TOUGH);
        return player;
    }
}
