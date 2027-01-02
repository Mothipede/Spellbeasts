package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.goldwing.Goldwing;
import dev.spellbeasts.beast.goldwing.GoldwingModule;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * What only a rare Goldwing does: the blades in its three fans of feathers, and a spin with them. Also its three dives in a row.
 * That it goes on diving after it has stolen something is in {@link BaseGoldwingTests}: in the wild it would leave.
 */
public final class RareGoldwingTests {
    static final Attack REAP = attack("reap");
    private static final Attack STORM = attack("storm");
    private static final Attack WHIRL = attack("whirl");

    private static Attack attack(String name) {
        return GoldwingModule.TYPE.attacks().stream().filter(attack -> attack.name().equals(name)).findFirst().orElseThrow();
    }

    /** The first blow ends all three dives. */
    @GameTest(maxTicks = 80)
    public void aHitBetweenTheDivesOpensIt(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(4.5, 2, 5.5));
        Goldwing bird = rare(helper, new Vec3(4.5, 5, 1.5));
        bird.setTarget(player);
        Poses.attack(bird, REAP);
        helper.runAfterDelay(REAP.windUp() + 18, () -> {
            helper.assertFalse(bird.isOpen(), "It opened by itself");
            bird.damageCooldownTime = 0;
            bird.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2);
            helper.assertTrue(bird.isOpen(), "It should be open");
            finish(helper, bird, player);
        });
    }

    /** The first and the last fan leave a gap for one player, and the second one hits exactly there. */
    @GameTest(maxTicks = 100)
    public void theSecondFanFliesThroughTheGaps(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer still = Fixtures.player(helper, new Vec3(4.5, 2, 6.5));
        ServerPlayer between = Fixtures.player(helper, new Vec3(4.5, 2, 6.5));
        Goldwing bird = rare(helper, new Vec3(4.5, 2, 0.5));
        // Not the other one, who is as near.
        helper.onEachTick(() -> bird.setTarget(still));
        bird.setTarget(still);
        between.snapTo(still.position().subtract(bird.position()).yRot((float) Math.toRadians(-9)).add(bird.position()));
        Poses.attack(bird, STORM);
        int[] hitsStill = countHits(helper, still);
        int[] hitsBetween = countHits(helper, between);
        // Not after so many ticks: the bird misses some of them if the server is slow to load the land around it.
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(bird.currentAttack() == null, "The storm goes on")).thenExecute(() -> {
            helper.assertValueEqual(hitsStill[0], 2, "hits on someone straight ahead");
            helper.assertValueEqual(hitsBetween[0], 1, "hits on someone in the gap");
            Fixtures.leave(between);
            finish(helper, bird, still);
        });
    }

    @GameTest(maxTicks = 60)
    public void theWhirlHitsAllRoundButNotFar(GameTestHelper helper) {
        Fixtures.floor(helper);
        Goldwing bird = rare(helper, MIDDLE);
        List<ServerPlayer> near = List.of(Fixtures.player(helper, MIDDLE.add(2, 0, 0)), Fixtures.player(helper, MIDDLE.add(0, 0, -2)));
        ServerPlayer far = Fixtures.player(helper, MIDDLE.add(0, 0, 4.4));
        Poses.attack(bird, WHIRL);
        helper.runAfterDelay(WHIRL.length() - 2, () -> {
            near.forEach(player -> helper.assertTrue(player.getHealth() < player.getMaxHealth(), "The blades should have hit"));
            helper.assertValueEqual(far.getHealth(), far.getMaxHealth(), "health of whoever stepped back");
            near.forEach(Fixtures::leave);
            finish(helper, bird, far);
        });
    }

    @GameTest
    public void isTougher(GameTestHelper helper) {
        BeastEntity bird = Fixtures.beast(helper, GoldwingModule.TYPE, 3, MIDDLE);
        helper.assertValueEqual(bird.getMaxHealth(), Fixtures.healthOf(GoldwingModule.TYPE), "health");
        bird.setRare(true);
        helper.assertValueEqual(bird.getMaxHealth(), Fixtures.healthOf(GoldwingModule.TYPE) * 1.5F, "health of a rare one");
        helper.succeed();
    }

    /** One of level III that looks along positive z, carries out what it is told and decides nothing by itself. */
    static Goldwing rare(GameTestHelper helper, Vec3 at) {
        Goldwing bird = helper.spawnWithNoFreeWill(GoldwingModule.TYPE.entity(), at);
        bird.setBeastLevel(3);
        bird.setRare(true);
        bird.setYBodyRot(0);
        return bird;
    }

    /** Heals the player after every hit, and counts them. */
    static int[] countHits(GameTestHelper helper, ServerPlayer player) {
        int[] hits = {0};
        helper.onEachTick(() -> {
            if (player.getHealth() < player.getMaxHealth()) {
                hits[0]++;
                player.setHealth(player.getMaxHealth());
                player.damageCooldownTime = 0;
            }
        });
        return hits;
    }

    private static void finish(GameTestHelper helper, Goldwing bird, ServerPlayer player) {
        bird.discard();
        Fixtures.leave(player);
        helper.succeed();
    }
}
