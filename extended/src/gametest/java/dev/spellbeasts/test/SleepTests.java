package dev.spellbeasts.test;

import com.mojang.authlib.GameProfile;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.test.HuntTests.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

/** The owners of the lairs sleep in the morning. This test has an environment of its own, because it changes the clock. */
public final class SleepTests {
    /** They hear a player by how they move, and the first blow counts double. */
    @GameTest(environment = "spellbeasts_test:morning", maxTicks = 3600)
    public void ownersOfLairsSleepInTheMorning(GameTestHelper helper) {
        Field field = new Field(helper, 18, 7);
        List<BeastEntity> beasts = new ArrayList<>();
        List<ServerPlayer> players = new ArrayList<>();
        BeastEntity[] summoned = {null};
        float[] lost = {0, 0};
        List<Consumer<ServerPlayer>> ways = List.of(player -> player.setShiftKeyDown(true), player -> { }, player -> player.setSprinting(true));
        int[] ranges = {4, 10, 16};
        helper.startSequence().thenWaitUntil(field::assertReady).thenExecute(() -> BeastTypes.all().stream().filter(type -> BeastTraits.of(type).sleeps())
                .forEach(type -> beasts.add(owner(helper, type, field.middle(beasts.size() * 30 - 90, 0))))).thenExecuteAfter(10, () -> {
            helper.assertTrue(beasts.stream().noneMatch(BeastEntity::isAsleep), "Asleep by night");
            beasts.set(0, reload(beasts.getFirst()));
            // All tests share this clock, but no other one runs in this environment.
            var server = helper.getLevel().getServer();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 23500");
            summoned[0] = beast(helper, StormheronModule.TYPE, field.middle(0, 70));
        }).thenWaitUntil(() -> beasts.forEach(beast -> helper.assertTrue(beast.isAsleep(), beast + " is still awake"))).thenExecute(() -> {
            helper.assertFalse(summoned[0].isAsleep(), "One without a lair never sleeps");
            for (int i = 0; i < ways.size(); i++) {
                ServerPlayer player = Fixtures.player(helper.getLevel(), beasts.get(i).position().add(0, 0, ranges[i] + 1),
                        new GameProfile(UUID.randomUUID(), "tester"));
                ways.get(i).accept(player);
                players.add(player);
            }
        }).thenExecuteAfter(12, () -> {
            for (int i = 0; i < ways.size(); i++) {
                helper.assertTrue(beasts.get(i).isAsleep(), beasts.get(i) + " noticed from too far away");
                players.get(i).setPos(beasts.get(i).position().add(0, 0, ranges[i] - 1));
            }
        }).thenExecuteAfter(8, () -> {
            for (int i = 0; i < ways.size(); i++) {
                helper.assertFalse(beasts.get(i).isAsleep(), beasts.get(i) + " didn't notice");
            }
            helper.assertTrue(beasts.getLast().isAsleep(), "Nobody has disturbed this one");
            lost[0] = hit(players.getFirst(), beasts.getLast(), 3);
            helper.assertFalse(beasts.getLast().isAsleep(), "It should wake up");
        }).thenExecuteAfter(25, () -> {
            lost[1] = hit(players.getFirst(), beasts.getLast(), 3);
            helper.assertTrue(lost[1] > 0 && Math.abs(lost[0] - 2 * lost[1]) < 0.01, "First " + lost[0] + ", then " + lost[1]);
            field.close(players.toArray(ServerPlayer[]::new));
        }).thenSucceed();
    }

    private static BeastEntity owner(GameTestHelper helper, BeastType<?> type, Vec3 pos) {
        BeastEntity beast = beast(helper, type, pos);
        beast.liveInDen(beast.blockPosition(), 12);
        return beast;
    }

    /** One with all its senses, as if it had been here for a while. */
    private static BeastEntity beast(GameTestHelper helper, BeastType<?> type, Vec3 pos) {
        BeastEntity beast = type.entity().create(helper.getLevel(), EntitySpawnReason.LOAD);
        beast.setBeastLevel(3);
        beast.setPersistenceRequired();
        beast.snapTo(pos);
        helper.getLevel().addFreshEntity(beast);
        return beast;
    }

    /** What happens to it when its chunk is unloaded and loaded again. */
    private static BeastEntity reload(BeastEntity beast) {
        ServerLevel level = (ServerLevel) beast.level();
        TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        beast.saveWithoutId(saved);
        beast.discard();
        BeastEntity again = beast.beastType().entity().create(level, EntitySpawnReason.LOAD);
        again.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved.buildResult()));
        level.addFreshEntity(again);
        return again;
    }

    /** Hits it, and returns how much health it lost. */
    private static float hit(ServerPlayer player, BeastEntity beast, float damage) {
        float before = beast.getHealth();
        beast.hurtServer(player.level(), player.damageSources().playerAttack(player), damage);
        return before - beast.getHealth();
    }
}
