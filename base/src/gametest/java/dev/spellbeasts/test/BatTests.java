package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.bat.Bat;
import dev.spellbeasts.beast.bat.BatModule;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.Vec3;

/** The Shriekwing's fight: a scream that comes back opens it, and what only a rare one does. */
public final class BatTests {
    private static final Vec3 PLAYER = new Vec3(4.5, 2, 6.5);
    private static final Vec3 BAT = new Vec3(4.5, 3, 1.5);
    /** The aim of a shriek is fixed at tick 17, and it comes out at 26. */
    private static final int AFTER_THE_AIM = 19;
    private static final int SCREAM_IS_OVER = 35;

    @GameTest(maxTicks = 60)
    public void shriekHurtsAndSlows(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER);
        wall(helper, 8);
        Bat bat = begin(helper, BAT, player, "shriek", false);
        helper.runAfterDelay(SCREAM_IS_OVER, () -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "The scream should have hurt");
            helper.assertTrue(player.hasEffect(MobEffects.SLOWNESS), "The scream should slow");
            helper.assertFalse(bat.isOpen(), "It heard its scream though it hit somebody");
            finish(helper, bat, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void shriekAgainstAPillarOpensIt(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER);
        Bat bat = begin(helper, BAT, player, "shriek", false);
        helper.runAfterDelay(AFTER_THE_AIM, () -> wall(helper, 5));
        helper.runAfterDelay(SCREAM_IS_OVER, () -> {
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health behind a pillar");
            helper.assertTrue(bat.isOpen(), "Its own scream should have opened it");
            helper.assertFalse(bat.isNoGravity(), "It still hangs in the air");
            finish(helper, bat, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void steppingAsideBeforeAWallOpensIt(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER);
        wall(helper, 8);
        Bat bat = begin(helper, BAT, player, "shriek", false);
        helper.runAfterDelay(AFTER_THE_AIM, () -> player.snapTo(player.position().add(2.5, 0, 0)));
        helper.runAfterDelay(SCREAM_IS_OVER, () -> {
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health beside the scream");
            helper.assertTrue(bat.isOpen(), "Its own scream should have opened it");
            finish(helper, bat, player);
        });
    }

    /** On a wide field: a small one has a wall around it. */
    @GameTest(structure = HitRates.GROUND, maxTicks = 60)
    public void steppingAsideWithoutAWallOnlyMisses(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER);
        Bat bat = begin(helper, BAT, player, "shriek", false);
        helper.runAfterDelay(AFTER_THE_AIM, () -> player.snapTo(player.position().add(2.5, 0, 0)));
        helper.runAfterDelay(SCREAM_IS_OVER, () -> {
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health beside the scream");
            helper.assertFalse(bat.isOpen(), "Nothing threw its scream back");
            finish(helper, bat, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void swoopHitsWhoStandsAndMissesWhoStepsAside(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER);
        ServerPlayer aside = player(helper, PLAYER.add(3, 0, 0));
        Bat bat = begin(helper, BAT, player, "swoop", false);
        helper.runAfterDelay(34, () -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "The swoop should have hurt");
            helper.assertValueEqual(aside.getHealth(), aside.getMaxHealth(), "health 3 blocks beside it");
            finish(helper, bat, player, aside);
        });
    }

    @GameTest(maxTicks = 60)
    public void clapThrowsBack(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER);
        Bat bat = begin(helper, new Vec3(4.5, 2.5, 4.6), player, "clap", false);
        helper.runAfterDelay(14, () -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "The clap should have hurt");
            helper.assertTrue(player.getDeltaMovement().z > 0.4, "It should throw one away from it, not " + player.getDeltaMovement());
            finish(helper, bat, player);
        });
    }

    /** Whoever stands in it is hit once, and whoever goes round it isn't. */
    @GameTest(maxTicks = 80)
    public void theWailFillsWhatIsInFrontOfIt(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER);
        Bat bat = begin(helper, BAT, player, "wail", false);
        LivingEntity beside = helper.spawnWithNoFreeWill(EntityTypes.COW, new Vec3(2, 2, 1.5));
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "The wail should have hurt");
            helper.assertValueEqual(beside.getHealth(), beside.getMaxHealth(), "health of the one beside it");
            finish(helper, bat, player);
        });
    }

    // The rare one

    @GameTest(maxTicks = 90)
    public void echoHitsThreeTimes(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER);
        Bat bat = begin(helper, BAT, player, "echo", true);
        int[] hits = {0};
        helper.onEachTick(() -> {
            if (player.getHealth() < player.getMaxHealth()) {
                hits[0]++;
                player.setHealth(player.getMaxHealth());
            }
        });
        helper.runAfterDelay(62, () -> {
            helper.assertValueEqual(hits[0], 3, "screams that hit one who stands still");
            finish(helper, bat, player);
        });
    }

    @GameTest(maxTicks = 100)
    public void dropHitsTheMarkedPlace(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER);
        Bat bat = begin(helper, BAT, player, "drop", true);
        double[] highest = {0};
        helper.onEachTick(() -> highest[0] = Math.max(highest[0], bat.getY() - player.getY()));
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(highest[0] > 3, "It should climb over one's head, but only got to " + highest[0]);
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "The drop should have hurt");
            finish(helper, bat, player);
        });
    }

    @GameTest(maxTicks = 100)
    public void dropMissesWhoLeaves(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER);
        Bat bat = begin(helper, BAT, player, "drop", true);
        helper.runAfterDelay(30, () -> player.snapTo(player.position().add(3.4, 0, 0)));
        helper.runAfterDelay(50, () -> {
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health beside the marked place");
            helper.assertTrue(bat.getY() - player.getY() < 1, "It should sit on the ground, within reach");
            finish(helper, bat, player);
        });
    }

    /** Lets both fight by themselves for a while. Each must use all it has, and the ordinary one nothing else. */
    @GameTest(structure = HitRates.GROUND, maxTicks = 3000, skyAccess = true)
    public void ordinaryOneFights(GameTestHelper helper) {
        fight(helper, false, Set.of("shriek", "swoop", "echo", "wail"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = 6000, skyAccess = true)
    public void rareOneUsesAllItsAttacks(GameTestHelper helper) {
        fight(helper, true, Set.of("shriek", "swoop", "echo", "wail", "drop"));
    }

    private static void fight(GameTestHelper helper, boolean rare, Set<String> expected) {
        for (int x = 0; x < 44; x++) {
            for (int z = 0; z < 44; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
        ServerPlayer player = Fixtures.player(helper, new Vec3(22, 2, 22));
        Vec3 stand = player.position();
        Bat bat = helper.spawn(BatModule.TYPE.entity(), new Vec3(22, 2, 30));
        bat.setBeastLevel(3);
        bat.setRare(rare);
        Set<String> seen = new HashSet<>();
        helper.onEachTick(() -> {
            player.setHealth(player.getMaxHealth());
            player.snapTo(stand);
            bat.setTarget(player);
            if (bat.currentAttack() != null) {
                seen.add(bat.currentAttack().name());
            }
            helper.assertFalse(!rare && seen.contains("drop"), "It isn't rare, but uses " + seen);
        });
        helper.runAfterDelay(rare ? 5000 : 1500, () -> {
            // Whether it claps depends on how close its dives end.
            helper.assertTrue(seen.containsAll(expected), "It only uses " + seen);
            finish(helper, bat, player);
        });
    }

    /** The main attacks hit somebody who only runs about, and miss who heeds their warning. */
    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void isFairToAMovingPlayer(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, BatModule.TYPE);
        rates.measure(() -> rates.assertFair("shriek", "swoop"));
    }

    @GameTest
    public void rareOneIsTougher(GameTestHelper helper) {
        BeastEntity bat = Fixtures.beast(helper, BatModule.TYPE, 3, PLAYER);
        helper.assertValueEqual(bat.getMaxHealth(), Fixtures.healthOf(BatModule.TYPE), "health");
        bat.setRare(true);
        helper.assertValueEqual(bat.getMaxHealth(), Fixtures.healthOf(BatModule.TYPE) * BatModule.TYPE.rareHealth(), "health of a rare one");
        helper.assertValueEqual(BatModule.TYPE.group(), BeastGroup.DEEP_CAVES, "where it lives");
        helper.assertValueEqual(BatModule.TYPE.gives(), List.of(Enchantments.SWEEPING_EDGE), "what a win gives");
        helper.succeed();
    }

    private static ServerPlayer player(GameTestHelper helper, Vec3 at) {
        Fixtures.floor(helper);
        return Fixtures.player(helper, at);
    }

    /** Three blocks wide and four high, across its way. */
    private static void wall(GameTestHelper helper, int z) {
        for (int x = 3; x <= 5; x++) {
            for (int y = 2; y <= 5; y++) {
                helper.setBlock(x, y, z, Blocks.STONE);
            }
        }
    }

    /** A bat that has just begun this attack on this player. */
    private static Bat begin(GameTestHelper helper, Vec3 at, ServerPlayer target, String name, boolean rare) {
        Bat bat = helper.spawn(BatModule.TYPE.entity(), at);
        bat.setBeastLevel(3);
        bat.setRare(rare);
        bat.snapTo(bat.getX(), bat.getY(), bat.getZ(), 0, 0);
        bat.setNoGravity(true);
        bat.setTarget(target);
        Attack attack = bat.attacks().stream().filter(one -> one.name().equals(name)).findFirst().orElseThrow();
        Poses.attack(bat, attack);
        return bat;
    }

    private static void finish(GameTestHelper helper, Bat bat, ServerPlayer... players) {
        bat.discard();
        for (ServerPlayer player : players) {
            Fixtures.leave(player);
        }
        helper.succeed();
    }
}
