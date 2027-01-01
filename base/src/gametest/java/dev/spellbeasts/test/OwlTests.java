package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.owl.Owl;
import dev.spellbeasts.beast.owl.OwlModule;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

/** The Hooktalon's fight: that one can duck under it, but not too early, and what only a rare one does. */
public final class OwlTests {
    private static final Vec3 PLAYER = new Vec3(4.5, 2, 6.5);
    private static final Vec3 IN_THE_AIR = new Vec3(4.5, 6, 1.5);
    private static final Vec3 ON_THE_GROUND = new Vec3(4.5, 2, 4.5);
    /** The aim of a swoop is fixed at tick 16, and the dive begins at 22. */
    private static final int AFTER_THE_AIM = 18;
    private static final int DIVE_IS_OVER = 38;

    @GameTest(maxTicks = 60)
    public void swoopHitsWhoStands(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER);
        Owl owl = begin(helper, IN_THE_AIR, player, "swoop", false);
        helper.runAfterDelay(DIVE_IS_OVER, () -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "The dive should have hurt");
            helper.assertFalse(owl.isOpen(), "It is open after a dive that worked");
            finish(helper, owl, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void duckingInTimeOpensIt(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER);
        Owl owl = begin(helper, IN_THE_AIR, player, "swoop", false);
        duck(helper, player, AFTER_THE_AIM);
        helper.runAfterDelay(DIVE_IS_OVER, () -> {
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health of one who ducked");
            helper.assertTrue(owl.isOpen(), "It should have tumbled");
            helper.assertFalse(owl.isNoGravity(), "It still hangs in the air");
            finish(helper, owl, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void duckingTooEarlyIsNoHelp(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER);
        Owl owl = begin(helper, IN_THE_AIR, player, "swoop", false);
        duck(helper, player, 5);
        helper.runAfterDelay(DIVE_IS_OVER, () -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "It should have come in low");
            helper.assertFalse(owl.isOpen(), "It is open");
            finish(helper, owl, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void swoopMissesWhoStepsAside(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER);
        Owl owl = begin(helper, IN_THE_AIR, player, "swoop", false);
        helper.runAfterDelay(AFTER_THE_AIM, () -> player.snapTo(player.position().add(-3, 0, 0)));
        helper.runAfterDelay(DIVE_IS_OVER, () -> {
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health");
            helper.assertFalse(owl.isOpen(), "Only ducking opens it");
            finish(helper, owl, player);
        });
    }

    @GameTest
    public void talonsHurtInFrontOnly(GameTestHelper helper) {
        ServerPlayer front = player(helper, PLAYER);
        ServerPlayer behind = player(helper, new Vec3(4.5, 2, 2.5));
        Owl owl = begin(helper, ON_THE_GROUND, front, "talons", false);
        helper.runAfterDelay(11, () -> helper.assertValueEqual(front.getHealth(), front.getMaxHealth(), "health before the kick"));
        helper.runAfterDelay(19, () -> {
            helper.assertTrue(front.getHealth() < front.getMaxHealth(), "The kick should have hit");
            helper.assertValueEqual(behind.getHealth(), behind.getMaxHealth(), "health behind it");
            finish(helper, owl, front, behind);
        });
    }

    @GameTest(maxTicks = 60)
    public void shoutHurtsAndThrowsBack(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER);
        Owl owl = begin(helper, ON_THE_GROUND, player, "shout", false);
        helper.runAfterDelay(22, () -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "The shout should have hurt");
            helper.assertTrue(player.getDeltaMovement().z > 0.5, "It should throw one away from it, not " + player.getDeltaMovement());
            finish(helper, owl, player);
        });
    }

    @GameTest(maxTicks = 100)
    public void whoeverHitsItUnderItsWingsGetsTheClaws(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER);
        Owl owl = begin(helper, ON_THE_GROUND, player, "mantle", false);
        DamageSource blow = helper.getLevel().damageSources().playerAttack(player);
        float full = owl.getHealth();
        helper.runAfterDelay(20, () -> {
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health of one who only looks at it");
            owl.hurtServer(helper.getLevel(), blow, 8);
            helper.assertValueEqual(owl.getHealth(), full - 2, "health of the owl under its wings");
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "Its claws should have hurt");
        });
        helper.runAfterDelay(54, () -> {
            float left = owl.getHealth();
            player.setHealth(player.getMaxHealth());
            owl.damageCooldownTime = 0;
            owl.hurtServer(helper.getLevel(), blow, 8);
            helper.assertValueEqual(owl.getHealth(), left - 8, "health of the owl after it has opened them");
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health of one who waited");
            finish(helper, owl, player);
        });
    }

    // The rare one

    /** Up by the shoulders, and then the fall. */
    @GameTest(maxTicks = 240, skyAccess = true)
    public void snatchCarriesItsPreyUp(GameTestHelper helper) {
        carried(helper, 0, 5.5, 8);
    }

    @GameTest(maxTicks = 240)
    public void whoSneaksGetsOutOfItsClaws(GameTestHelper helper) {
        carried(helper, 8, 1, 3.5);
    }

    /** Lets it snatch a player who sneaks this many ticks later, or never, and checks how high they got. */
    private static void carried(GameTestHelper helper, int sneakAfter, double least, double most) {
        ServerPlayer player = player(helper, PLAYER);
        double ground = player.getY();
        Owl owl = begin(helper, IN_THE_AIR, player, "snatch", true);
        int[] held = {0};
        double[] highest = {0};
        helper.onEachTick(() -> {
            highest[0] = Math.max(highest[0], player.getY() - ground);
            if (player.getVehicle() == owl) {
                helper.assertTrue(player.getY() > ground - 0.1, "It pushes them into the ground: " + (player.getY() - ground));
                if (++held[0] == sneakAfter) {
                    player.setShiftKeyDown(true);
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "The snatch should have hurt");
            helper.assertTrue(held[0] > 0, "It didn't take the player along");
            helper.assertFalse(player.isPassenger(), "It never let go");
            helper.assertTrue(highest[0] > least && highest[0] < most, "The player got " + highest[0] + " blocks up");
            helper.assertFalse(owl.isNoGravity(), "It should come down, too");
            owl.discard();
            Fixtures.leave(player);
        });
    }

    /** It comes while they can't see. */
    @GameTest(structure = HitRates.GROUND, maxTicks = 200, skyAccess = true)
    public void takesOffOnceItHasBlindedSomebody(GameTestHelper helper) {
        for (int x = 0; x < 44; x++) {
            for (int z = 0; z < 44; z++) {
                helper.setBlock(x, 1, z, net.minecraft.world.level.block.Blocks.STONE);
            }
        }
        ServerPlayer player = Fixtures.player(helper, new Vec3(22, 2, 28));
        player.snapTo(player.getX(), player.getY(), player.getZ(), 180, 0);
        Owl owl = begin(helper, new Vec3(22, 2, 22), player, "stare", true);
        boolean[] dived = {false};
        helper.onEachTick(() -> {
            player.setHealth(player.getMaxHealth());
            dived[0] |= player.hasEffect(MobEffects.BLINDNESS) && owl.currentAttack() != null && owl.currentAttack().name().equals("swoop");
        });
        helper.runAfterDelay(150, () -> {
            helper.assertTrue(dived[0], "It should have dived at somebody who is blind");
            finish(helper, owl, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void stareBlindsOnlyWhoLooks(GameTestHelper helper) {
        ServerPlayer looks = player(helper, PLAYER);
        looks.snapTo(looks.getX(), looks.getY(), looks.getZ(), 180, 0);
        ServerPlayer looksAway = player(helper, PLAYER.add(1, 0, 0));
        looksAway.snapTo(looksAway.getX(), looksAway.getY(), looksAway.getZ(), 0, 0);
        Owl owl = begin(helper, new Vec3(4.5, 2, 1.5), looks, "stare", true);
        helper.runAfterDelay(33, () -> {
            helper.assertTrue(looks.hasEffect(MobEffects.BLINDNESS) && looks.getHealth() < looks.getMaxHealth(), "It should blind who looks");
            helper.assertFalse(looksAway.hasEffect(MobEffects.BLINDNESS), "It blinds one who looks away");
            helper.assertValueEqual(looksAway.getHealth(), looksAway.getMaxHealth(), "health of one who looks away");
            finish(helper, owl, looks, looksAway);
        });
    }

    @GameTest(maxTicks = 60)
    public void whoeverWalksOutOfTheStareIsSafe(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER);
        player.snapTo(player.getX(), player.getY(), player.getZ(), 180, 0);
        Owl owl = begin(helper, new Vec3(4.5, 2, 1.5), player, "stare", true);
        helper.runAfterDelay(14, () -> player.snapTo(player.getX() + 2.5, player.getY(), player.getZ(), 150, 0));
        helper.runAfterDelay(33, () -> {
            helper.assertFalse(player.hasEffect(MobEffects.BLINDNESS), "It blinds one beside its cone of light");
            finish(helper, owl, player);
        });
    }

    /** Lets both fight by themselves for a while. Each must use all it has, and the ordinary one nothing else. */
    @GameTest(structure = HitRates.GROUND, maxTicks = 3000, skyAccess = true)
    public void ordinaryOneFightsInTheAirAndOnFoot(GameTestHelper helper) {
        fight(helper, false, Set.of("swoop", "talons", "shout", "passes", "mantle"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = 6000, skyAccess = true)
    public void rareOneUsesAllItsAttacks(GameTestHelper helper) {
        fight(helper, true, Set.of("swoop", "talons", "shout", "snatch", "stare", "carry", "passes", "mantle"));
    }

    private static void fight(GameTestHelper helper, boolean rare, Set<String> expected) {
        for (int x = 0; x < 44; x++) {
            for (int z = 0; z < 44; z++) {
                helper.setBlock(x, 1, z, net.minecraft.world.level.block.Blocks.STONE);
            }
        }
        ServerPlayer player = Fixtures.player(helper, new Vec3(22, 2, 22));
        Vec3 stand = player.position();
        Owl owl = helper.spawn(OwlModule.TYPE.entity(), new Vec3(22, 2, 30));
        owl.setBeastLevel(3);
        owl.setRare(rare);
        Set<String> seen = new HashSet<>();
        boolean[] flew = {false};
        helper.onEachTick(() -> {
            player.setHealth(player.getMaxHealth());
            player.snapTo(stand);
            owl.setTarget(player);
            flew[0] |= owl.getY() > stand.y + 3;
            if (owl.currentAttack() != null) {
                seen.add(owl.currentAttack().name());
            }
            helper.assertTrue(expected.containsAll(seen), "It isn't rare, but uses " + seen);
        });
        helper.runAfterDelay(rare ? 5000 : 2800, () -> {
            helper.assertValueEqual(seen, expected, "attacks");
            helper.assertTrue(flew[0], "It never flew");
            finish(helper, owl, player);
        });
    }

    /** The main attack hits somebody who only runs about, and misses who heeds its warning. */
    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void isFairToAMovingPlayer(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, OwlModule.TYPE);
        rates.measure(() -> rates.assertFair("swoop"));
    }

    // The rest

    @GameTest
    public void rareOneIsTougher(GameTestHelper helper) {
        BeastEntity owl = Fixtures.beast(helper, OwlModule.TYPE, 3, PLAYER);
        helper.assertValueEqual(owl.getMaxHealth(), Fixtures.healthOf(OwlModule.TYPE), "health");
        owl.setRare(true);
        helper.assertValueEqual(owl.getMaxHealth(), Fixtures.healthOf(OwlModule.TYPE) * 1.5F, "health of a rare one");
        helper.assertValueEqual(OwlModule.TYPE.group(), BeastGroup.FOREST, "where it lives");
        helper.assertValueEqual(OwlModule.TYPE.gives(), List.of(Enchantments.PROTECTION), "what a win gives");
        helper.succeed();
    }

    @GameTest(maxTicks = 60)
    public void fallsWhenItDiesInTheAir(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER);
        Owl owl = begin(helper, IN_THE_AIR, player, "swoop", false);
        owl.setNoGravity(true);
        helper.runAfterDelay(5, () -> owl.kill(helper.getLevel()));
        helper.runAfterDelay(8, () -> {
            helper.assertFalse(owl.isNoGravity(), "It hangs dead in the air");
            finish(helper, owl, player);
        });
    }

    @GameTest
    public void dropsFeathersAndBones(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = player(helper, PLAYER);
        for (int i = 0; i < 40; i++) {
            BeastEntity owl = Fixtures.beast(helper, OwlModule.TYPE, 1, PLAYER);
            Fixtures.kill(player, owl);
            owl.discard();
        }
        int feathers = Fixtures.count(helper, Items.FEATHER);
        int bones = Fixtures.count(helper, Items.BONE);
        helper.assertTrue(feathers > 110 && feathers < 170, feathers + " feathers from 40 owls, not about 140");
        helper.assertTrue(bones > 55 && bones < 105, bones + " bones from 40 owls, not about 80");
        Fixtures.leave(player);
        helper.succeed();
    }

    private static ServerPlayer player(GameTestHelper helper, Vec3 at) {
        Fixtures.floor(helper);
        return Fixtures.player(helper, at);
    }

    /** An owl that has just begun this attack on this player. */
    private static Owl begin(GameTestHelper helper, Vec3 at, ServerPlayer target, String name, boolean rare) {
        Owl owl = helper.spawn(OwlModule.TYPE.entity(), at);
        owl.setBeastLevel(3);
        owl.setRare(rare);
        owl.snapTo(owl.getX(), owl.getY(), owl.getZ(), 0, 0);
        owl.setTarget(target);
        Attack attack = owl.attacks().stream().filter(one -> one.name().equals(name)).findFirst().orElseThrow();
        Poses.attack(owl, attack);
        return owl;
    }

    /** From this tick on the player sneaks. One without a client has to be ticked by hand to get smaller. */
    private static void duck(GameTestHelper helper, ServerPlayer player, int tick) {
        helper.runAfterDelay(tick, () -> player.setShiftKeyDown(true));
        helper.onEachTick(player::doTick);
    }

    private static void finish(GameTestHelper helper, Owl owl, ServerPlayer... players) {
        owl.discard();
        for (ServerPlayer player : players) {
            Fixtures.leave(player);
        }
        helper.succeed();
    }
}
