package dev.spellbeasts.beast;

import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.test.Fixtures;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;

/** The cursed night of {@code docs/FIGHTS.md}. In this package because the rules it checks are nobody else's business. */
public final class CursedNightTests {
    private static final int DAY = 24000;
    private static final int MIDNIGHT = 18000;
    private static final int FIFTH_NIGHT = 4 * DAY + MIDNIGHT;

    @GameTest
    public void everyFifthNightIsCursed(GameTestHelper helper) {
        int[] cursed = IntStream.range(0, 15).filter(day -> CursedNight.isCursed(day * DAY + MIDNIGHT)).toArray();
        helper.assertTrue(Arrays.equals(cursed, new int[] {4, 9, 14}), "Cursed: " + Arrays.toString(cursed));
        helper.assertFalse(CursedNight.isCursed(4 * DAY + 6000), "Not by day");
        helper.succeed();
    }

    /** At the same hour, by the clock that both share. */
    @GameTest(environment = "spellbeasts_test:second_night", maxTicks = 400)
    public void onlyTheRuneWildsAreCursed(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        ServerLevel wilds = helper.getLevel().getServer().getLevel(BookwildModule.DIMENSION);
        helper.setTime(FIFTH_NIGHT);
        helper.runAfterDelay(5, () -> {
            helper.assertFalse(player.hasAttached(CursedNight.CURSED), "Nights at home are never cursed");
            player.teleportTo(wilds, 0, 100, 0, Set.of(), 0, 0, true);
        });
        helper.runAfterDelay(15, () -> {
            helper.assertTrue(player.hasAttached(CursedNight.CURSED), "This one should be, in the Rune Wilds");
            helper.setTime(5 * DAY + 100);
        });
        helper.runAfterDelay(25, () -> {
            helper.assertFalse(player.hasAttached(CursedNight.CURSED), "It should end in the morning");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(environment = "spellbeasts_test:cursed_night", maxTicks = 300)
    public void aClingerComesAndGoesWithTheNight(GameTestHelper helper) {
        ServerPlayer player = visitor(helper);
        BeastEntity[] clinger = {null};
        int[] cameAt = {0};
        helper.onEachTick(() -> {
            if (clinger[0] == null) {
                clinger[0] = CursedNight.send(player);
                cameAt[0] = (int) helper.getTick();
                if (clinger[0] != null) {
                    double distance = clinger[0].distanceTo(player);
                    helper.assertTrue(clinger[0].beastType() == ClingerModule.TYPE && clinger[0].getTarget() == player, "A Clinger should hunt the player");
                    helper.assertTrue(distance > 20 && distance < 45, "It appeared " + distance + " blocks away");
                    helper.assertTrue(player.getAttachedOrElse(CursedNight.NEXT, 0L) > helper.getLevel().getGameTime() + 1000, "The next one should take a while");
                }
            } else if (helper.getTick() > cameAt[0] + 2 && helper.getLevel().getGameTime() % 20 == 0) {
                CursedNight.tick(helper.getLevel(), false);
                helper.assertTrue(clinger[0].isRemoved(), "It should be gone in the morning");
                Fixtures.leave(player);
                helper.succeed();
            }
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
