package dev.spellbeasts.test;

import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.binder.Keymaster;
import dev.spellbeasts.power.Targets;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.UUIDUtil;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.BinderTests.binder;
import static dev.spellbeasts.test.BinderTests.hit;
import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** The Keymaster, and above all that a beast he has pulled out always comes back, and only once. */
public final class KeymasterTests {
    static Keymaster keymaster(GameTestHelper helper, Vec3 at) {
        Fixtures.floor(helper);
        Keymaster keymaster = binder(helper, BinderModule.KEYMASTER, at);
        keymaster.finalizeSpawn(helper.getLevel(), helper.getLevel().getCurrentDifficultyAt(keymaster.blockPosition()),
                EntitySpawnReason.COMMAND, null);
        return keymaster;
    }

    static <T extends Entity> List<T> near(GameTestHelper helper, Class<T> type) {
        return helper.getLevel().getEntitiesOfClass(type, helper.getBounds().inflate(3));
    }

    /** Beats a champion with whatever the player holds. */
    static void beat(ServerPlayer player, LivingEntity champion) {
        champion.hurtServer(player.level(), player.damageSources().playerAttack(player), 10000);
    }

    /** In Peaceful there is no Turnkey, so there his health has nothing to stop for. */
    @GameTest
    public void canBeBeatenInPeaceful(GameTestHelper helper) {
        Keymaster keymaster = keymaster(helper, MIDDLE.add(0, 0, -2));
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 2));
        BinderTests.inPeaceful(helper, () -> {
            beat(player, keymaster);
            return null;
        });
        helper.assertFalse(keymaster.isAlive(), "He should be beaten");
        keymaster.discard();
        Fixtures.leave(player);
        helper.succeed();
    }

    // The fight itself

    /** Of a boss, that is: no throws, and half as much damage again while he is open. */
    @GameTest
    public void hasTheRulesOfABoss(GameTestHelper helper) {
        Keymaster keymaster = keymaster(helper, MIDDLE.add(0, 0, -2));
        keymaster.setNoAi(true);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 2));
        Targets.toss(keymaster, new Vec3(0, 0, -1), 1);
        helper.assertValueEqual(keymaster.getDeltaMovement(), Vec3.ZERO, "movement after a throw");
        helper.assertFalse(Targets.canControl(keymaster), "No power should hold him");
        keymaster.open(100);
        hit(player, keymaster);
        helper.assertValueEqual(keymaster.getMaxHealth() - keymaster.getHealth(), 7.5F, "damage of a blow of 5 while he is open");
        keymaster.discard();
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Each of them gets a key when he dies, even if the world was closed in between. */
    @GameTest
    public void remembersEveryoneWhoFought(GameTestHelper helper) {
        Keymaster keymaster = keymaster(helper, MIDDLE.add(0, 0, -2));
        ServerPlayer first = Fixtures.player(helper, MIDDLE.add(0, 0, 2));
        ServerPlayer second = Fixtures.player(helper, MIDDLE.add(1, 0, 2));
        ServerPlayer watches = Fixtures.player(helper, MIDDLE.add(2, 0, 2));
        hit(first, keymaster);
        // The game lets nobody be hurt twice within half a second, unless it hurts more.
        beat(second, keymaster);
        TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        keymaster.saveWithoutId(saved);
        List<UUID> fighters = TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved.buildResult())
                .read("Fighters", UUIDUtil.CODEC.listOf()).orElseThrow();
        helper.assertValueEqual(Set.copyOf(fighters), Set.of(first.getUUID(), second.getUUID()), "those who get a key");
        keymaster.kill(helper.getLevel());
        helper.assertTrue(Fixtures.has(first, "wheres_the_fire") && Fixtures.has(second, "wheres_the_fire"), "Advancement for both");
        helper.assertFalse(Fixtures.has(watches, "wheres_the_fire"), "Watching is no fight");
        List.of(first, second, watches).forEach(Fixtures::leave);
        helper.succeed();
    }

    @GameTest(maxTicks = 100)
    public void keysHitWhoStaysAndMissBetweenThem(GameTestHelper helper) {
        Keymaster keymaster = keymaster(helper, MIDDLE.add(0, 0, -3));
        ServerPlayer stays = Fixtures.player(helper, MIDDLE.add(0, 0, 3));
        // Six blocks away, halfway between the middle key and the next.
        ServerPlayer between = Fixtures.player(helper, MIDDLE.add(6 * Math.tan(Math.toRadians(8)), 0, 3));
        keymaster.setTarget(stays);
        Poses.attack(keymaster, Keymaster.KEY_FAN);
        helper.runAfterDelay(Keymaster.KEY_FAN.windUp() + 12, () -> {
            helper.assertValueEqual(stays.getMaxHealth() - stays.getHealth(), 6F, "damage");
            helper.assertValueEqual(between.getHealth(), between.getMaxHealth(), "health between two keys");
            keymaster.discard();
            Fixtures.leave(stays);
            Fixtures.leave(between);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void sweepPassesBelowWhoJumps(GameTestHelper helper) {
        Keymaster keymaster = keymaster(helper, MIDDLE);
        ServerPlayer stands = Fixtures.player(helper, MIDDLE.add(0, 0, 3));
        ServerPlayer jumps = Fixtures.player(helper, MIDDLE.add(3, 0, 0));
        keymaster.setTarget(stands);
        Poses.attack(keymaster, Keymaster.CHAIN_SWEEP);
        helper.runAfterDelay(Keymaster.CHAIN_SWEEP.windUp() - 2, () -> {
            helper.assertValueEqual(stands.getHealth(), stands.getMaxHealth(), "health during the wind-up");
            // As high as a jump, for as long as the chain hurts.
            jumps.setNoGravity(true);
            jumps.setPos(jumps.position().add(0, 1, 0));
        });
        helper.runAfterDelay(Keymaster.CHAIN_SWEEP.windUp() + 8, () -> {
            helper.assertValueEqual(stands.getMaxHealth() - stands.getHealth(), 8F, "damage");
            helper.assertValueEqual(jumps.getHealth(), jumps.getMaxHealth(), "health of the one who jumped");
            keymaster.discard();
            Fixtures.leave(stands);
            Fixtures.leave(jumps);
            helper.succeed();
        });
    }
}
