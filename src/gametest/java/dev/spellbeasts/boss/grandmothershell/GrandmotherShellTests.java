package dev.spellbeasts.boss.grandmothershell;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.boss.ArenaLecternBlockEntity;
import dev.spellbeasts.boss.BossTests;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MoverType;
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

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void laterOnlyThePloughTakesHerOntoAPlate(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    BossTests.hit(fight.boss, fight.player, 10000);
                    // A blow to the shell doesn't end a phase, so finish it from the front.
                    fight.place(0, -4);
                    fight.lossFrom(0, 0, 10000);
                })
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.boss.phase(), 2, "phase");
                    fight.place(7, -4);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertFalse(fight.isSunk(7, -4), "She minds the plates now");
                    fight.place(0, 1);
                    fight.player.snapTo(fight.at(0, 13));
                    fight.boss.setTarget(fight.player);
                    Poses.attack(fight.boss, GrandmotherShell.PLOUGH);
                })
                .thenIdle(GrandmotherShell.PLOUGH.windUp() + 20)
                .thenExecute(() -> {
                    helper.assertTrue(fight.isSunk(0, 8), "The plough takes her onto one");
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

        private void leave() {
            BossTests.leave(player, lectern);
        }
    }
}
