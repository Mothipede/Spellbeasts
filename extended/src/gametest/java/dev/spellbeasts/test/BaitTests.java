package dev.spellbeasts.test;

import com.mojang.authlib.GameProfile;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.quarrymole.Quarrymole;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.test.HuntTests.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Beasts that eat and sleep. Bait is smelled from 64 blocks away, so these tests have a field each, and environments of
 * their own to keep them away from the beasts of all other tests.
 */
public final class BaitTests {
    /** Longer than the bait has to lie before it calls anyone. */
    private static final int CALLED = 130;

    @GameTest(environment = "spellbeasts_test:bait", maxTicks = 3600)
    public void everyBeastEatsItsBaitOnce(GameTestHelper helper) {
        Field field = new Field(helper, 14, 5);
        ServerPlayer player = field.player(0, 0);
        // Nobody attacks what can't be hurt. They would before the bait calls them.
        player.setPermanentlyInvulnerable(true);
        // Straight up, because a Hushmoth that is looked at doesn't move.
        player.snapTo(player.position(), 0, -90);
        List<BeastType<?>> types = new ArrayList<>(BeastTypes.all());
        types.removeIf(type -> BeastTraits.of(type).bait() == null);
        List<BeastEntity> beasts = new ArrayList<>();
        List<ItemEntity> baits = new ArrayList<>();
        Set<BeastEntity> seenEating = new HashSet<>();
        helper.startSequence().thenWaitUntil(() -> assertReady(helper, field)).thenExecute(() -> {
            for (int i = 0; i < types.size(); i++) {
                // The player has to be within 64 blocks of all their bait.
                int x = (i / 2) * 18 - 54;
                int side = i % 2 == 0 ? 1 : -1;
                BeastEntity beast = beast(helper, types.get(i), field.middle(x, side * 34));
                if (beast instanceof Quarrymole) {
                    // Goes into the rock, as in the wild.
                    Poses.appear(beast);
                }
                beasts.add(beast);
                baits.add(bait(player, BeastTraits.of(types.get(i)).bait(), 2, field.middle(x, side * 22)));
            }
        }).thenWaitUntil(() -> {
            beasts.stream().filter(Poses::isEating).forEach(seenEating::add);
            for (int i = 0; i < types.size(); i++) {
                helper.assertValueEqual(baits.get(i).getItem().getCount(), 1, "left by " + types.get(i).id());
            }
        }).thenExecuteAfter(CALLED, () -> {
            helper.assertValueEqual(seenEating.size(), types.size(), "beasts seen eating");
            helper.assertTrue(baits.stream().allMatch(bait -> bait.isAlive() && bait.getItem().getCount() == 1), "They are not hungry any more");
            field.close(player);
        }).thenSucceed();
    }

    /** The whole pack comes. The first blow counts double, but only that one, and no blow is a kill by itself. */
    @GameTest(environment = "spellbeasts_test:bait", maxTicks = 3200)
    public void onlyTheFirstBlowIsDouble(GameTestHelper helper) {
        Field field = new Field(helper, 15, 4);
        ServerPlayer player = field.player(-12, 0);
        player.setPermanentlyInvulnerable(true);
        BeastEntity[] beasts = new BeastEntity[3];
        float[] lost = new float[2];
        helper.startSequence().thenWaitUntil(() -> assertReady(helper, field)).thenExecute(() -> {
            for (int i = 0; i < 2; i++) {
                beasts[i] = beast(helper, EmberwolfModule.TYPE, field.middle(6, i * 3));
            }
            // Out of the way of the wolves.
            beasts[2] = beast(helper, RazorbackModule.TYPE, field.middle(0, 30));
            bait(player, BeastTraits.of(EmberwolfModule.TYPE).bait(), 5, field.middle(0, 0));
            bait(player, BeastTraits.of(RazorbackModule.TYPE).bait(), 5, field.middle(0, 26));
        }).thenWaitUntil(() -> {
            for (BeastEntity beast : beasts) {
                helper.assertTrue(Poses.isEating(beast), beast + " doesn't eat yet");
            }
        }).thenExecute(() -> {
            lost[0] = hit(player, beasts[0], 3);
            float health = beasts[2].getMaxHealth();
            float hard = hit(player, beasts[2], health * 0.7F);
            helper.assertTrue(beasts[2].isAlive() && hard < health * 0.96F, "A hard blow took " + hard + " of " + health);
            helper.assertFalse(Poses.isEating(beasts[0]) || Poses.isEating(beasts[2]), "They should look up");
        }).thenExecuteAfter(25, () -> {
            lost[1] = hit(player, beasts[0], 3);
            helper.assertTrue(lost[1] > 0 && Math.abs(lost[0] - 2 * lost[1]) < 0.01, "First " + lost[0] + ", then " + lost[1]);
            field.close(player);
        }).thenSucceed();
    }

    /** A pack comes to meat by night, and only one in five minutes. */
    @GameTest(environment = "spellbeasts_test:night", maxTicks = 3600)
    public void baitBringsABeastThatFits(GameTestHelper helper) {
        Field field = new Field(helper, 16, 6);
        ServerPlayer player = field.player(0, 0);
        player.setPermanentlyInvulnerable(true);
        helper.startSequence().thenWaitUntil(() -> assertReady(helper, field))
                .thenExecute(() -> {
                    // While it waited, the roll may have brought one.
                    field.beasts().forEach(BeastEntity::discard);
                    bait(player, BeastTraits.of(EmberwolfModule.TYPE).bait(), 5, field.middle(8, 0));
                })
                .thenExecuteAfter(80, () -> helper.assertTrue(field.beasts().isEmpty(), "Too early"))
                .thenWaitUntil(() -> helper.assertFalse(field.beasts().isEmpty(), "No beast came"))
                .thenExecute(() -> {
                    BeastEntity beast = field.beasts().getFirst();
                    double distance = beast.distanceTo(player);
                    helper.assertTrue(distance > 38 && distance < 66, "It came " + distance + " blocks away");
                    helper.assertTrue(beast.beastType() == EmberwolfModule.TYPE, "It should be the one that likes mutton");
                }).thenExecuteAfter(5, () -> field.beasts().forEach(BeastEntity::discard))
                .thenExecuteAfter(100, () -> {
                    helper.assertTrue(field.beasts().isEmpty(), "Another one in the same five minutes");
                    field.close(player);
                }).thenSucceed();
    }

    /** Or whoever has found its map would come to an empty den. */
    @GameTest(environment = "spellbeasts_test:bait", maxTicks = 3200)
    public void theOwnerOfADenOnlyEatsAtHome(GameTestHelper helper) {
        Field field = new Field(helper, 19, 5);
        ServerPlayer player = field.player(0, 0);
        player.setPermanentlyInvulnerable(true);
        BeastEntity[] owner = new BeastEntity[1];
        helper.startSequence().thenWaitUntil(() -> assertReady(helper, field)).thenExecute(() -> {
            owner[0] = beast(helper, RazorbackModule.TYPE, field.middle(30, 0));
            owner[0].liveInDen(owner[0].blockPosition(), 12);
            bait(player, BeastTraits.of(RazorbackModule.TYPE).bait(), 5, field.middle(12, 0));
        }).thenExecuteAfter(CALLED * 2, () -> {
            helper.assertTrue(owner[0].isWithinHome(), "It was lured away");
            bait(player, BeastTraits.of(RazorbackModule.TYPE).bait(), 5, field.middle(24, 0));
        }).thenWaitUntil(() -> helper.assertTrue(Poses.isEating(owner[0]), "It doesn't eat at home"))
                .thenExecute(() -> field.close(player)).thenSucceed();
    }

    @GameTest(environment = "spellbeasts_test:bait", maxTicks = 3200)
    public void baitBringsNothingAtTheWrongTime(GameTestHelper helper) {
        Field field = new Field(helper, 17, 6);
        ServerPlayer player = field.player(0, 0);
        helper.startSequence().thenWaitUntil(() -> assertReady(helper, field)).thenExecute(() -> {
            helper.assertTrue(helper.getLevel().getDefaultClockTime() % 24000 < 12000, "It should be day");
            bait(player, BeastTraits.of(EmberwolfModule.TYPE).bait(), 5, field.middle(8, 0));
        }).thenExecuteAfter(CALLED * 2, () -> {
            helper.assertTrue(field.beasts().isEmpty(), "A wolf by day");
            field.close(player);
        }).thenSucceed();
    }

    /** Whoever came by night lies down at sunrise, and hears a player by how they move. */
    @GameTest(environment = "spellbeasts_test:morning", maxTicks = 3600)
    public void beastsSleepAtSunrise(GameTestHelper helper) {
        Field field = new Field(helper, 18, 7);
        List<BeastEntity> beasts = new ArrayList<>();
        List<ServerPlayer> players = new ArrayList<>();
        BeastEntity[] late = new BeastEntity[2];
        List<Consumer<ServerPlayer>> ways = List.of(player -> player.setShiftKeyDown(true), player -> { }, player -> player.setSprinting(true));
        int[] ranges = {4, 10, 16};
        helper.startSequence().thenWaitUntil(() -> assertReady(helper, field)).thenExecute(() -> BeastTypes.all().stream().filter(type -> BeastTraits.of(type).sleeps())
                .forEach(type -> beasts.add(beast(helper, type, field.middle(beasts.size() * 30 - 90, 0))))).thenExecuteAfter(10, () -> {
            helper.assertTrue(beasts.stream().noneMatch(BeastEntity::isAsleep), "Asleep by night");
            beasts.set(0, reload(beasts.getFirst()));
            // All tests share this clock, but no other one runs in this environment.
            var server = helper.getLevel().getServer();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 23500");
            late[0] = beast(helper, StormheronModule.TYPE, field.middle(0, 70));
            late[1] = beast(helper, StormheronModule.TYPE, field.middle(0, -70));
            late[1].liveInDen(late[1].blockPosition(), 12);
        }).thenWaitUntil(() -> beasts.forEach(beast -> helper.assertTrue(beast.isAsleep(), beast + " is still awake")))
                .thenWaitUntil(() -> helper.assertTrue(late[1].isAsleep(), "The owner of a den sleeps every morning")).thenExecute(() -> {
            helper.assertFalse(late[0].isAsleep(), "One that came in the morning isn't tired");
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
            field.close(players.toArray(ServerPlayer[]::new));
        }).thenSucceed();
    }

    /** The field is loaded, and no beast will come by itself in the next minute and a half. */
    private static void assertReady(GameTestHelper helper, Field field) {
        field.assertReady();
        long sinceRoll = helper.getLevel().getGameTime() % 3600;
        // Not at once, because a beast that the roll brings needs a moment until its pack is there too.
        helper.assertTrue(sinceRoll > 20 && sinceRoll < 1800, "The roll every 3 minutes would get in the way");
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

    /** Lies there as if this player had thrown it. */
    private static ItemEntity bait(ServerPlayer player, Item item, int count, Vec3 pos) {
        ItemEntity bait = new ItemEntity(player.level(), pos.x, pos.y, pos.z, new ItemStack(item, count));
        bait.setDeltaMovement(Vec3.ZERO);
        bait.setThrower(player);
        player.level().addFreshEntity(bait);
        return bait;
    }

    /** Hits it, and returns how much health it lost. */
    private static float hit(ServerPlayer player, BeastEntity beast, float damage) {
        float before = beast.getHealth();
        beast.hurtServer(player.level(), player.damageSources().playerAttack(player), damage);
        return before - beast.getHealth();
    }
}
