package dev.spellbeasts.beast;

import dev.spellbeasts.beast.gonecat.GoneCatModule;
import dev.spellbeasts.test.Fixtures;
import dev.spellbeasts.util.ModStats;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/**
 * The cursed night of {@code docs/FIGHTS.md}. In this package because the rules it checks are nobody else's business.
 *
 * <p>These run in environments of their own, where it is night. The one that lets the sun rise has one to itself.
 */
public final class CursedNightTests {
    private static final String CURSED = "spellbeasts_test:cursed_night";
    private static final long DAY = 24000;

    /** With a hot item, but not with a cold one. */
    @GameTest
    public void catchesAreCounted(GameTestHelper helper) {
        ServerPlayer player = visitor(helper);
        Fixtures.hold(player, Items.IRON_SWORD, false);
        Fixtures.kill(player, Fixtures.beast(helper, GoneCatModule.TYPE, 1, Fixtures.MIDDLE.add(2, 0, 0)));
        int cold = player.getStats().getValue(Stats.CUSTOM.get(ModStats.BEASTS_CAUGHT));
        Fixtures.hold(player, Items.IRON_SWORD, true);
        Fixtures.kill(player, Fixtures.beast(helper, GoneCatModule.TYPE, 1, Fixtures.MIDDLE.add(2, 0, 0)));
        int hot = player.getStats().getValue(Stats.CUSTOM.get(ModStats.BEASTS_CAUGHT));
        helper.assertValueEqual(cold, 0, "catches after a cold kill");
        helper.assertValueEqual(hot, 1, "catches after a hot kill");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(environment = CURSED)
    public void needsThreeCatchesAndThreeNights(GameTestHelper helper) {
        ServerPlayer player = visitor(helper);
        player.awardStat(ModStats.BEASTS_CAUGHT, 2);
        helper.assertFalse(CursedNight.isDue(player), "Two catches are too few");
        player.awardStat(ModStats.BEASTS_CAUGHT);
        helper.assertTrue(CursedNight.isDue(player), "Three catches should do");
        long now = helper.getLevel().getDefaultClockTime();
        CursedNight.start(player);
        // All within one tick, so that no other test notices.
        helper.setTime(now + 2 * DAY);
        boolean tooEarly = CursedNight.isDue(player);
        helper.setTime(now + 3 * DAY);
        boolean third = CursedNight.isDue(player);
        helper.setTime(now);
        helper.assertFalse(tooEarly, "Not two nights later");
        helper.assertTrue(third, "Again three nights later");
        player.kill(helper.getLevel());
        Fixtures.leave(player);
        helper.succeed();
    }

    /** The dice are thrown once a night, whatever an operator or a bed does to the clock. */
    @GameTest(environment = CURSED)
    public void eachNightBeginsOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long now = level.getDefaultClockTime();
        // The game may have asked already.
        CursedNight.hasNightBegun(level);
        boolean stopped = CursedNight.hasNightBegun(level);
        // All within one tick, so that no other test notices.
        helper.setTime(now / DAY * DAY + DAY + 6000);
        boolean noon = CursedNight.hasNightBegun(level);
        helper.setTime(now / DAY * DAY + DAY + 18000);
        boolean jumped = CursedNight.hasNightBegun(level);
        boolean again = CursedNight.hasNightBegun(level);
        helper.setTime(now);
        CursedNight.hasNightBegun(level);
        helper.assertFalse(stopped, "Not again while the clock stands still");
        helper.assertFalse(noon, "Not by day");
        helper.assertTrue(jumped, "Also when the clock jumps to midnight");
        helper.assertFalse(again, "Not twice in that night");
        helper.succeed();
    }

    /** Goes through what the game calls every tick, first with no chance and then with a certain one. */
    @GameTest(environment = CURSED)
    public void nightfallCursesOnlyWhoIsDue(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer due = visitor(helper);
        due.awardStat(ModStats.BEASTS_CAUGHT, 3);
        ServerPlayer beginner = Fixtures.player(helper, Fixtures.MIDDLE);
        level.removeAttached(CursedNight.LAST_NIGHTFALL);
        CursedNight.tick(level, 0);
        boolean spared = !CursedNight.isCursed(due);
        CursedNight.tick(level, 1);
        boolean onlyOnce = !CursedNight.isCursed(due);
        level.removeAttached(CursedNight.LAST_NIGHTFALL);
        CursedNight.tick(level, 1);
        helper.assertTrue(spared, "Not without a chance");
        helper.assertTrue(onlyOnce, "The dice are thrown once a night");
        helper.assertTrue(CursedNight.isCursed(due), "Nightfall should curse who is due");
        helper.assertFalse(CursedNight.isCursed(beginner), "It should spare who has caught nothing");
        due.kill(level);
        Fixtures.leave(due);
        Fixtures.leave(beginner);
        helper.succeed();
    }

    /** By logging out. The curse must not go for the friend who stands there. */
    @GameTest(environment = CURSED, maxTicks = 300)
    public void itLeavesWithWhoLogsOut(GameTestHelper helper) {
        ServerPlayer player = visitor(helper);
        leaveBehind(helper, player, () -> Fixtures.leave(player));
    }

    @GameTest(environment = CURSED, maxTicks = 300)
    public void itLeavesWithWhoGoesToTheNether(GameTestHelper helper) {
        ServerPlayer player = visitor(helper);
        leaveBehind(helper, player, () -> {
            ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
            helper.assertTrue(player.teleportTo(nether, 0, 100, 0, Set.of(), 0, 0, true), "The player should get there");
            helper.assertTrue(CursedNight.isCursed(player), "It should come again if they return this night");
            Fixtures.leave(player);
        });
    }

    private static void leaveBehind(GameTestHelper helper, ServerPlayer player, Runnable leave) {
        ServerPlayer friend = Fixtures.player(helper, Fixtures.MIDDLE.add(1, 0, 0));
        CursedNight.start(player);
        helper.onEachTick(() -> {
            BeastEntity curse = CursedNight.follower(player);
            if (curse != null) {
                leave.run();
                helper.assertTrue(curse.isRemoved(), "It should be gone");
                Fixtures.leave(friend);
                helper.succeed();
            }
        });
    }

    @GameTest(environment = CURSED, maxTicks = 300)
    public void whoeverKillsTheCurseLiftsIt(GameTestHelper helper) {
        ServerPlayer player = visitor(helper);
        CursedNight.start(player);
        int[] killedAt = {0};
        helper.onEachTick(() -> {
            BeastEntity curse = CursedNight.follower(player);
            if (killedAt[0] == 0 && curse != null) {
                double distance = curse.distanceTo(player);
                helper.assertTrue(curse.beastType().curse() && curse.beastLevel() >= 2, "It should be a curse of level II or higher");
                helper.assertTrue(distance > 20 && distance < 45, "It appeared " + distance + " blocks away");
                helper.assertTrue(curse.getTarget() == player, "It should hunt the player");
                Fixtures.kill(player, curse);
                killedAt[0] = (int) helper.getTick();
            } else if (killedAt[0] > 0 && helper.getTick() == killedAt[0] + 60) {
                helper.assertFalse(CursedNight.isCursed(player), "The night should be an ordinary one again");
                helper.assertTrue(curse == null, "There should be no second one");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(environment = CURSED, maxTicks = 300)
    public void itLeavesWhenItHasGotItsPrey(GameTestHelper helper) {
        ServerPlayer player = visitor(helper);
        CursedNight.start(player);
        helper.onEachTick(() -> {
            BeastEntity curse = CursedNight.follower(player);
            if (curse != null) {
                player.kill(helper.getLevel());
                helper.assertTrue(curse.isRemoved() && !CursedNight.isCursed(player), "It should be gone, and the night over");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    /**
     * One is near its prey again soon after they got away: the same one, or another if the place where it was left is not
     * loaded any more. It ends with the night, as after sleeping.
     */
    @GameTest(environment = "spellbeasts_test:second_night", maxTicks = 400)
    public void itFollowsUntilSunrise(GameTestHelper helper) {
        ServerPlayer player = visitor(helper);
        CursedNight.start(player);
        BeastEntity[] last = {null};
        int[] leftAt = {0};
        int[] sunriseAt = {0};
        helper.onEachTick(() -> {
            player.setHealth(20);
            int now = (int) helper.getTick();
            BeastEntity curse = CursedNight.follower(player);
            if (leftAt[0] == 0 && curse != null) {
                leftAt[0] = now;
                curse.snapTo(player.getX() + 70, player.getY(), player.getZ());
            } else if (sunriseAt[0] == 0 && leftAt[0] > 0 && now > leftAt[0] + 1 && curse != null && curse.distanceTo(player) < 45) {
                int near = helper.getLevel().getEntitiesOfClass(BeastEntity.class, player.getBoundingBox().inflate(60),
                        // An ordinary hunt may have begun this evening as well.
                        beast -> beast.beastType().curse()).size();
                helper.assertValueEqual(near, 1, "curses near the player");
                last[0] = curse;
                helper.setTime(helper.getLevel().getDefaultClockTime() / DAY * DAY + DAY + 10);
                sunriseAt[0] = now;
            } else if (sunriseAt[0] > 0 && now == sunriseAt[0] + 25) {
                helper.assertTrue(last[0].isRemoved() && !CursedNight.isCursed(player), "It should be over at sunrise");
                Fixtures.leave(player);
                helper.succeed();
            }
            helper.assertTrue(now < 350, "Appeared at " + leftAt[0] + ", sunrise at " + sunriseAt[0] + ", cursed: "
                    + CursedNight.isCursed(player) + ", follower: " + curse);
        });
    }

    /** A player who has the ground around loaded, as in a real game. The test server only loads the place of the test. */
    private static ServerPlayer visitor(GameTestHelper helper) {
        ChunkPos here = ChunkPos.containing(helper.absolutePos(Fixtures.middleBlock()));
        ChunkPos.rangeClosed(here, 3).forEach(chunk -> helper.getLevel().setChunkForced(chunk.x(), chunk.z(), true));
        Fixtures.floor(helper);
        return Fixtures.player(helper, Fixtures.MIDDLE);
    }
}
