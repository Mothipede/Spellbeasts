package dev.spellbeasts.boss.slowwinter;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.rimehare.RimehareModule;
import dev.spellbeasts.beast.rimehare.RimeharePower;
import dev.spellbeasts.boss.ArenaLecternBlockEntity;
import dev.spellbeasts.boss.BossTests;
import dev.spellbeasts.boss.Runner;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Slow Winter's coat of ice, its fires, and the answer to each of its attacks. */
public final class SlowWinterTests {

    // The trick

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void onlyHeatBreaksTheCoat(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        ItemStack sword = Fixtures.hold(fight.player, Items.IRON_SWORD, false);
        ItemStack spare = new ItemStack(Items.IRON_AXE);
        fight.player.getInventory().setItem(20, spare);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.setNoAi(true);
                    fight.assertLoses(10, 3.5F, "through the coat");
                    helper.assertFalse(fight.boss.isOpen(), "A cold sword doesn't break it");
                    BeastItems.heat(sword, helper.getLevel());
                    BeastItems.heat(spare, helper.getLevel());
                    fight.assertLoses(10, 3.5F, "the coat stops the hot blow that breaks it, too");
                    helper.assertTrue(fight.boss.isOpen(), "A hot one does");
                    fight.assertLoses(10, 15, "without the coat");
                })
                .thenIdle(90)
                .thenExecute(() -> helper.assertTrue(fight.boss.isOpen() && BeastItems.isHot(sword, helper.getLevel()),
                        "Open for five seconds, and the sword stays hot for the last blow"))
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertFalse(fight.boss.isOpen(), "Not longer");
                    helper.assertFalse(BeastItems.isHot(sword, helper.getLevel()) || BeastItems.isHot(spare, helper.getLevel()),
                            "Everything went cold when it got up, in the pack too");
                    fight.assertLoses(10, 3.5F, "the coat has grown again");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void anArrowFromAHotBowBreaksItToo(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        ItemStack bow = Fixtures.hold(fight.player, Items.BOW, true);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.setNoAi(true);
                    fight.put(0, -7);
                    Vec3 from = fight.at(3, -7).add(0, 1, 0);
                    Arrow arrow = new Arrow(helper.getLevel(), fight.player, new ItemStack(Items.ARROW), bow);
                    arrow.setPos(from);
                    arrow.setDeltaMovement(-1.5, 0, 0);
                    helper.getLevel().addFreshEntity(arrow);
                })
                .thenIdle(6)
                .thenExecute(() -> {
                    helper.assertTrue(fight.boss.isOpen(), "The arrow breaks the coat");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void aFireHeatsInTheMiddleOfTheFight(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        ItemStack sword = Fixtures.hold(fight.player, Items.IRON_SWORD, false);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.setNoAi(true);
                    fight.player.snapTo(fight.at(4.4, 4.4));
                    FireTrip.heatAt(fight.player, fight.lectern.arena(), 0);
                    helper.assertTrue(BeastItems.isHot(sword, helper.getLevel()), "The arena is protected, but its fires can be used");
                    fight.leave();
                })
                .thenSucceed();
    }

    // The fires

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 900)
    public void breathBlowsAFireOutForAWhile(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        ItemStack sword = Fixtures.hold(fight.player, Items.IRON_SWORD, true);
        Fires fires = new Fires(helper.getLevel(), fight.lectern.arena());
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    // The player stands between it and the fire at 6, 6.
                    fight.put(6, 0);
                    fight.player.snapTo(fight.at(6, 3.5));
                    fight.boss.setTarget(fight.player);
                    Poses.attack(fight.boss, SlowWinter.BREATH);
                })
                .thenIdle(SlowWinter.BREATH.windUp() + 12)
                .thenExecute(() -> {
                    helper.assertFalse(fires.isBurning(0), "The fire in front of it is out");
                    helper.assertTrue(fires.isBurning(1) && fires.isBurning(2) && fires.isBurning(3), "The others burn");
                    helper.assertTrue(fight.player.getHealth() < fight.player.getMaxHealth(), "The breath hurts");
                    helper.assertFalse(BeastItems.isHot(sword, helper.getLevel()), "It cools what it hits");
                    fight.boss.setNoAi(true);
                })
                .thenIdle(Fires.OUT_FOR - 40)
                .thenExecute(() -> helper.assertFalse(fires.isBurning(0), "It stays out for a while"))
                .thenIdle(80)
                .thenExecute(() -> {
                    helper.assertTrue(fires.isBurning(0), "Then it flares up by itself");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE)
    public void theLastFireNeverGoesOut(GameTestHelper helper) {
        ArenaLecternBlockEntity lectern = BossTests.arena(helper, SlowWinterModule.TYPE);
        Fires fires = new Fires(helper.getLevel(), lectern.arena());
        // From the middle, all round.
        for (int turn = 0; turn < 8; turn++) {
            fires.blowOut(lectern.arena().standAt(0, 1, 0), Vec3.directionFromRotation(0, turn * 45), 9, 50);
        }
        helper.assertValueEqual(burning(fires), 1, "fires that still burn");
        fires.reset();
        helper.assertValueEqual(burning(fires), 4, "fires after the fight");
        helper.succeed();
    }

    private static int burning(Fires fires) {
        int burning = 0;
        for (int i = 0; i < SlowWinterArena.FIRES.size(); i++) {
            burning += fires.isBurning(i) ? 1 : 0;
        }
        return burning;
    }

    // Its attacks

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void pawHits(GameTestHelper helper) {
        attack(helper, SlowWinter.PAW, 0, -4, 0, -4, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void pawHitsWhoeverOnlyStepsBack(GameTestHelper helper) {
        attack(helper, SlowWinter.PAW, 0, -4, 0, -2.3, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void pawMissesTheFlank(GameTestHelper helper) {
        attack(helper, SlowWinter.PAW, 0, -4, 3, -8, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void slideCanBeSidestepped(GameTestHelper helper) {
        attack(helper, SlowWinter.SLIDE, 0, -2, 2.6, -2, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void breathMissesWhoeverRunsRoundIt(GameTestHelper helper) {
        attack(helper, SlowWinter.BREATH, 0, -3, 0, -11, false);
    }

    /** Somebody who runs across in a straight line and never looks: the slide has to be aimed at where they will be. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void slideHitsWhoeverJustRunsOn(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        Vec3 end = fight.at(9, -1);
        Runner runner = new Runner(fight.player, Runner.Way.RUNS_AWAY, fight.at(0, 0), SlowWinterArena.RADIUS);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.put(0, -8);
                    fight.player.snapTo(fight.at(-6, -1));
                    fight.boss.setTarget(fight.player);
                    Poses.attack(fight.boss, SlowWinter.SLIDE);
                    helper.onEachTick(() -> {
                        if (!fight.player.hasDisconnected()) {
                            runner.walkTo(end);
                        }
                    });
                })
                .thenIdle(SlowWinter.SLIDE.windUp() + SlowWinter.SLIDE.active() + 2)
                .thenExecute(() -> {
                    helper.assertTrue(fight.player.getHealth() < fight.player.getMaxHealth(), "Running on is no answer");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void slideComesBackFromTheWallInPhaseTwo(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> BossTests.hit(fight.boss, fight.player, 10000))
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.boss.phase(), 2, "phase");
                    helper.assertValueEqual(fight.boss.options(fight.player, 6), List.of(SlowWinter.KERB), "what the phase begins with");
                    // Three blocks in front of the wall, with nothing in the way.
                    fight.put(-8, 0);
                    fight.player.snapTo(fight.at(-11, 0));
                    fight.boss.setTarget(fight.player);
                    Poses.attack(fight.boss, SlowWinter.SLIDE);
                })
                .thenWaitUntil(() -> helper.assertTrue(fight.boss.currentAttack() == SlowWinter.REBOUND, "It turns at the wall"))
                .thenExecute(fight::leave)
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void kerbStandsInTheWayAndMelts(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        AABB arena = AABB.of(fight.lectern.arena().bounds());
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.put(0, -8);
                    fight.player.snapTo(fight.at(0, -3));
                    fight.boss.setTarget(fight.player);
                    Poses.attack(fight.boss, SlowWinter.KERB);
                })
                .thenIdle(SlowWinter.KERB.length() + 1)
                .thenExecute(() -> {
                    List<IceKerb> kerbs = helper.getLevel().getEntitiesOfClass(IceKerb.class, arena);
                    helper.assertTrue(kerbs.size() >= 3, "Most of a wall of five, not " + kerbs.size());
                    helper.assertTrue(kerbs.stream().allMatch(kerb -> kerb.distanceTo(fight.player) < 5), "It is close behind the player");
                    helper.assertFalse(helper.getLevel().noCollision(fight.player, kerbs.getFirst().getBoundingBox().deflate(0.1)), "Nobody walks through it");
                    helper.assertTrue(fight.boss.currentAttack() == SlowWinter.SLIDE, "The slide follows at once");
                    kerbs.getFirst().hurtServer(helper.getLevel(), fight.player.damageSources().playerAttack(fight.player), 1);
                    helper.assertTrue(kerbs.getFirst().isRemoved(), "A blow breaks a piece");
                    fight.boss.setNoAi(true);
                })
                .thenIdle(IceKerb.STANDS_FOR + 2)
                .thenExecute(() -> {
                    helper.assertTrue(helper.getLevel().getEntitiesOfClass(IceKerb.class, arena).isEmpty(), "The rest melts by itself");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void shardsHitWhoeverStandsStill(GameTestHelper helper) {
        attack(helper, SlowWinter.SHAKE, 0, -1, 0, -1, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void shardsLeaveItsBackFree(GameTestHelper helper) {
        attack(helper, SlowWinter.SHAKE, 0, -1, 0, -11, false);
    }

    // The Elder

    @GameTest
    public void theIceJumpsToTheNextOne(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        BeastItems.put(sword, new BoundBeast(RimehareModule.TYPE.id(), BoundBeast.MAX_LEVEL, true));
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        LivingEntity first = helper.spawnWithNoFreeWill(EntityTypes.HUSK, Fixtures.MIDDLE.add(1, 0, 0));
        LivingEntity second = helper.spawnWithNoFreeWill(EntityTypes.HUSK, Fixtures.MIDDLE.add(1, 0, 2));
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, Fixtures.MIDDLE.add(-1, 0, 0));
        // Level VII freezes with the second hit and shatters with the third.
        for (int i = 0; i < 3; i++) {
            helper.assertFalse(RimeharePower.isFrozenSolid(second), "Only when the ice breaks");
            first.damageCooldownTime = 0;
            first.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
        }
        helper.assertFalse(RimeharePower.isFrozenSolid(first), "The ice of the first is broken");
        helper.assertTrue(RimeharePower.isFrozenSolid(second), "It has jumped to the next one");
        helper.assertFalse(RimeharePower.isFrozenSolid(cow), "But not to a cow");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** It attacks a player at the first place, who goes to the second one when the aim no longer follows. */
    private static void attack(GameTestHelper helper, Attack attack, double x, double z, double dodgeX, double dodgeZ, boolean hits) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.put(0, -7);
                    fight.player.snapTo(fight.at(x, z));
                    fight.boss.setTarget(fight.player);
                    Poses.attack(fight.boss, attack);
                })
                .thenIdle(attack.windUp() - 4)
                .thenExecute(() -> {
                    fight.assertUnhurt("Nothing hurts during the wind-up");
                    fight.player.snapTo(fight.at(dodgeX, dodgeZ));
                })
                .thenIdle(attack.active() + 5)
                .thenExecute(() -> {
                    if (hits) {
                        helper.assertTrue(fight.player.getHealth() < fight.player.getMaxHealth(), attack.name() + " should hit");
                    } else {
                        fight.assertUnhurt(attack.name() + " should miss");
                    }
                    fight.leave();
                })
                .thenSucceed();
    }

    /** One player and Slow Winter, awake. */
    private static final class Fight {
        private final GameTestHelper helper;
        private final ArenaLecternBlockEntity lectern;
        private final ServerPlayer player;
        private final SlowWinter boss;

        private Fight(GameTestHelper helper) {
            this.helper = helper;
            lectern = BossTests.arena(helper, SlowWinterModule.TYPE);
            player = BossTests.playerIn(helper, lectern);
            boss = BossTests.wake(lectern, player);
        }

        /** A place on the floor, seen from the middle, with the door at plus z. */
        private Vec3 at(double x, double z) {
            return lectern.arena().standAt(0, 1, 0).add(x, 0, z);
        }

        /** Puts the bear here, looking to the door. */
        private void put(double x, double z) {
            Vec3 place = at(x, z);
            boss.snapTo(place.x, place.y, place.z, 0, 0);
            boss.yBodyRot = 0;
        }

        private void assertLoses(float damage, float expected, String message) {
            boss.damageCooldownTime = 0;
            float before = boss.getHealth();
            BossTests.hit(boss, player, damage);
            float lost = before - boss.getHealth();
            helper.assertTrue(Math.abs(lost - expected) < 0.01F, "It lost " + lost + " and not " + expected + ": " + message);
        }

        private void assertUnhurt(String message) {
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), message);
        }

        private void leave() {
            BossTests.leave(player, lectern);
        }
    }
}
