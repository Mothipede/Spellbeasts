package dev.spellbeasts.boss.grandmothershell;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.boss.ArenaLecternBlockEntity;
import dev.spellbeasts.boss.BossTests;
import dev.spellbeasts.boss.Legs;
import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/** Grandmother Shell's plates, her back, and the answer to each of her attacks. */
public final class GrandmotherShellTests {
    /** Seen from the middle, a line towards the door that passes the lectern and the plates. */
    private static final double FREE_LINE = 2.2;

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void plateClampsHerAndHerBackIsTheWeakSpot(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        Vec3[] stood = new Vec3[1];
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.place(0, -4);
                    helper.assertValueEqual(fight.lossFrom(0, 0, 10), 4F, "damage to her head");
                    helper.assertValueEqual(fight.lossFrom(0, -8, 10), 1F, "damage to her shell");
                    fight.place(7, -4);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(fight.boss.currentAttack() == GrandmotherShell.KNEEL, "The plate catches her");
                    helper.assertTrue(fight.isSunk(7, -4), "The plate sinks");
                    helper.assertFalse(fight.boss.isOpen(), "She needs a moment to go down");
                })
                .thenIdle(GrandmotherShell.KNEEL.length())
                .thenExecute(() -> {
                    helper.assertTrue(fight.boss.isOpen(), "Clamped, she is open");
                    helper.assertTrue(Math.abs(fight.boss.getBbHeight() - 1.9F) < 0.01F, "She is on her knees, not " + fight.boss.getBbHeight());
                    helper.assertValueEqual(fight.lossFrom(7, -1, 10), 4F, "damage from the ground, even now");
                    fight.player.snapTo(fight.boss.position().add(0, 2.3, 0));
                    // A test player only falls when told to.
                    fight.player.move(MoverType.SELF, new Vec3(0, -1, 0));
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    stood[0] = fight.player.position();
                    helper.assertTrue(Math.abs(stood[0].y - fight.boss.getY() - 1.9) < 0.05, "Her shell is a floor");
                    fight.boss.damageCooldownTime = 0;
                    float before = fight.boss.getHealth();
                    BossTests.hit(fight.boss, fight.player, 10);
                    helper.assertValueEqual(before - fight.boss.getHealth(), 15F, "damage from on top");
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(fight.player.position().distanceTo(stood[0]) < 0.05, "Nothing pushes the player off");
                    helper.assertValueEqual(fight.player.getHealth(), fight.player.getMaxHealth(), "health on her back");
                })
                // Open for 100 ticks, then the wind-up of the buck.
                .thenIdle(45 + GrandmotherShell.BUCK.windUp())
                .thenExecute(() -> {
                    helper.assertTrue(fight.player.getHealth() < fight.player.getMaxHealth(), "She bucks off whoever stays");
                    helper.assertFalse(fight.boss.isOpen(), "She is up again");
                    helper.assertTrue(fight.isSunk(7, -4), "The plate rests");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void canBeClimbedAfterWalkingOntoAPlate(GameTestHelper helper) {
        isCaughtAndClimbed(helper, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void canBeClimbedAfterChargingOntoAPlate(GameTestHelper helper) {
        isCaughtAndClimbed(helper, true);
    }

    /** She comes over the kerb on her own feet and a little off the middle, and the player gets up by jumping. */
    private static void isCaughtAndClimbed(GameTestHelper helper, boolean charges) {
        Fight fight = new Fight(helper);
        double floor = fight.at(0, 0).y;
        Climbing climbing = new Climbing(new Legs(fight.player), fight.player, fight.boss, floor);
        boolean[] walks = new boolean[1];
        helper.onEachTick(() -> {
            fight.player.setHealth(fight.player.getMaxHealth());
            if (fight.boss.isOpen() || fight.boss.currentAttack() == GrandmotherShell.KNEEL) {
                walks[0] = false;
                climbing.tick();
            } else if (walks[0]) {
                // At her usual speed.
                fight.boss.move(MoverType.SELF, new Vec3(0, 0, 0.085));
            }
        });
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    if (charges) {
                        fight.endPhase();
                    }
                })
                .thenIdle(charges ? BossTests.WAKING : 1)
                .thenExecute(() -> {
                    fight.place(1.2, 1);
                    fight.player.snapTo(fight.at(1.2, 13));
                    fight.boss.setTarget(fight.player);
                    if (charges) {
                        Poses.attack(fight.boss, GrandmotherShell.PLOUGH);
                    } else {
                        walks[0] = true;
                    }
                })
                .thenWaitUntil(() -> helper.assertTrue(fight.boss.isOpen(), "A plate catches her"))
                .thenExecute(() -> {
                    Vec3 off = fight.boss.position().subtract(fight.at(0, 8));
                    helper.assertTrue(off.horizontalDistance() < 0.1 && Math.abs(off.y + 0.125) < 0.02, "She kneels down on the plate, not " + off + " from it");
                })
                .thenIdle(50)
                .thenExecute(() -> {
                    helper.assertTrue(Math.abs(fight.player.getY() - fight.boss.getY() - 1.9) < 0.05, "The player stands on her back, not at "
                            + (fight.player.getY() - floor) + " over the floor");
                    float before = fight.boss.getHealth();
                    fight.boss.damageCooldownTime = 0;
                    BossTests.hit(fight.boss, fight.player, 10);
                    helper.assertValueEqual(before - fight.boss.getHealth(), 15F, "damage from on top");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 600)
    public void risingPlateLiftsWhoeverStandsOnIt(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        Legs legs = new Legs(fight.player);
        helper.onEachTick(() -> {
            fight.player.setHealth(fight.player.getMaxHealth());
            legs.walkTo(fight.player.position(), 0, false);
        });
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.place(7, -4))
                .thenIdle(GrandmotherShell.PLATE_RESTS - 5)
                .thenExecute(() -> {
                    helper.assertTrue(fight.isSunk(7, -4), "The plate still rests");
                    fight.boss.snapTo(fight.at(7, -4).add(0, -0.125, 0));
                    fight.player.snapTo(fight.at(9.2, -2).add(0, -0.125, 0));
                })
                .thenIdle(25)
                .thenExecute(() -> {
                    double floor = fight.at(0, 0).y;
                    helper.assertTrue(fight.player.getY() > floor - 0.2, "The player doesn't fall through the floor");
                    helper.assertTrue(fight.boss.getY() > floor - 0.2 && fight.boss.position().distanceTo(fight.at(7, -4)) < 4, "Nor does she");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void friendsBlowsDontProtectTheCrack(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        ServerPlayer friend = BossTests.playerIn(helper, fight.lectern);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.place(7, -4))
                .thenWaitUntil(() -> helper.assertTrue(fight.boss.isOpen(), "The plate catches her"))
                .thenExecute(() -> {
                    fight.player.snapTo(fight.boss.position().add(0, 1.9, 0));
                    // On her shell and on her head.
                    for (double z : new double[] {-7, -1}) {
                        friend.snapTo(fight.at(7, z));
                        fight.boss.damageCooldownTime = 0;
                        BossTests.hit(fight.boss, friend, 20);
                        float before = fight.boss.getHealth();
                        BossTests.hit(fight.boss, fight.player, 10);
                        helper.assertValueEqual(before - fight.boss.getHealth(), 15F, "damage from on top, after a harder blow from the ground");
                    }
                    Fixtures.leave(friend);
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void laterSheGoesRoundThePlates(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(fight::endPhase)
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.boss.phase(), 2, "phase");
                    fight.place(7, -4);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertFalse(fight.isSunk(7, -4), "On foot, no plate catches her now");
                    // Straight ahead lies the plate in front of the door.
                    fight.place(-6, 8);
                    Path path = fight.boss.getNavigation().createPath(BlockPos.containing(fight.at(6, 8)), 1);
                    helper.assertTrue(path != null && path.canReach(), "She finds a way");
                    for (int i = 0; i < path.getNodeCount(); i++) {
                        Vec3 off = path.getEntityPosAtNode(fight.boss, i).subtract(fight.at(0, 8));
                        helper.assertTrue(Math.abs(off.x) >= 1.5 || Math.abs(off.z) >= 1.5, "Her way leads round the plate, not over " + off);
                    }
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void sweepHits(GameTestHelper helper) {
        // Her right, when she looks to the south, is the west.
        attack(helper, GrandmotherShell.HEAD_SWEEP, FREE_LINE, 0, 0.2, -1.5, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void sweepMissesHerOtherSide(GameTestHelper helper) {
        attack(helper, GrandmotherShell.HEAD_SWEEP, FREE_LINE, 0, 5.7, -2.5, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void ploughHits(GameTestHelper helper) {
        attack(helper, GrandmotherShell.PLOUGH, FREE_LINE, 3, FREE_LINE, 3, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void ploughCanBeSidestepped(GameTestHelper helper) {
        attack(helper, GrandmotherShell.PLOUGH, FREE_LINE, 3, 5.2, 3, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void stampHits(GameTestHelper helper) {
        attack(helper, GrandmotherShell.STAMP, FREE_LINE, 2, FREE_LINE, 2, true);
    }

    /** Behind a plate her charge can't reach anyone, so the stamp has to come often enough that nobody can rest there. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 3000)
    public void everyThirdAttackNearHerIsAStamp(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        Attack[] before = new Attack[1];
        int[] stamps = new int[1];
        int[] others = new int[1];
        int[] mostOthers = new int[1];
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenWaitUntil(() -> {
                    fight.player.setHealth(fight.player.getMaxHealth());
                    Attack now = fight.boss.currentAttack();
                    if (now == null) {
                        // Six blocks apart before each attack, where she can choose any of them.
                        fight.place(FREE_LINE, -4);
                        fight.player.snapTo(fight.at(FREE_LINE, 2));
                        fight.boss.setTarget(fight.player);
                    }
                    if (now != before[0]) {
                        before[0] = now;
                        if (now == GrandmotherShell.STAMP) {
                            stamps[0]++;
                            others[0] = 0;
                        } else if (now != null) {
                            mostOthers[0] = Math.max(mostOthers[0], ++others[0]);
                        }
                    }
                    helper.assertTrue(stamps[0] >= 4, "Only " + stamps[0] + " stamps");
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(mostOthers[0], 2, "attacks between two stamps");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void stampEndsAfterTenBlocks(GameTestHelper helper) {
        attack(helper, GrandmotherShell.STAMP, FREE_LINE, 2, FREE_LINE, 12.5, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void stonesHit(GameTestHelper helper) {
        attack(helper, GrandmotherShell.STONES, FREE_LINE, 2, FREE_LINE, 2, true);
    }

    /** She attacks a player at the first place, who goes to the second one when the aim no longer follows. */
    private static void attack(GameTestHelper helper, Attack attack, double x, double z, double dodgeX, double dodgeZ, boolean hits) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.place(FREE_LINE, -4);
                    fight.player.snapTo(fight.at(x, z));
                    fight.player.setOnGround(true);
                    fight.boss.setTarget(fight.player);
                    Poses.attack(fight.boss, attack);
                })
                .thenIdle(attack.windUp() - 4)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.player.getHealth(), fight.player.getMaxHealth(), "health during the wind-up");
                    fight.player.snapTo(fight.at(dodgeX, dodgeZ));
                })
                .thenIdle(attack.active() + 5)
                .thenExecute(() -> {
                    boolean isHurt = fight.player.getHealth() < fight.player.getMaxHealth();
                    helper.assertValueEqual(isHurt, hits, attack.name() + " hits");
                    fight.leave();
                })
                .thenSucceed();
    }

    /** One player and Grandmother Shell, awake. */
    private static final class Fight {
        private final GameTestHelper helper;
        private final ArenaLecternBlockEntity lectern;
        private final ServerPlayer player;
        private final GrandmotherShell boss;

        private Fight(GameTestHelper helper) {
            this.helper = helper;
            lectern = BossTests.arena(helper, GrandmotherShellModule.TYPE);
            player = BossTests.playerIn(helper, lectern);
            boss = BossTests.wake(lectern, player);
        }

        /** A place on the floor, seen from the middle, with the door at plus z. */
        private Vec3 at(double x, double z) {
            return lectern.arena().standAt(0, 1, 0).add(x, 0, z);
        }

        /** Puts her here, looking to the door. */
        private void place(double x, double z) {
            boss.snapTo(at(x, z), 0, 0);
            boss.yBodyRot = 0;
        }

        private boolean isSunk(int x, int z) {
            return helper.getLevel().getBlockState(lectern.arena().at(x, 0, z)).getValue(PlateBlock.SUNK);
        }

        /** What a blow from this place takes. */
        private float lossFrom(double x, double z, float damage) {
            player.snapTo(at(x, z));
            boss.damageCooldownTime = 0;
            float before = boss.getHealth();
            BossTests.hit(boss, player, damage);
            return before - boss.getHealth();
        }

        /** From the front, because her shell takes too little of it. */
        private void endPhase() {
            place(0, -4);
            lossFrom(0, 0, 10000);
        }

        private void leave() {
            BossTests.leave(player, lectern);
        }
    }
}
