package dev.spellbeasts.boss.oldcinder;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.emberwolf.Emberwolf;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.boss.ArenaLecternBlockEntity;
import dev.spellbeasts.boss.BossTests;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Old Cinder's tanks, and the answer to each of its attacks. */
public final class OldCinderTests {

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 900)
    public void waterOpensIt(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.setNoAi(true);
                    fight.boss.snapTo(fight.at(8, 8));
                    helper.assertValueEqual(fight.lossFrom(10), 4F, "damage while dry");
                    fight.pull(8, 8);
                    helper.assertTrue(fight.isPulled(8, 8), "The lever works although the arena is protected");
                })
                .thenIdle(OldCinder.WATER_AFTER - 3)
                .thenExecute(() -> helper.assertFalse(fight.boss.isOpen(), "The water needs a moment"))
                .thenIdle(6)
                .thenExecute(() -> {
                    helper.assertTrue(fight.boss.isOpen(), "The water puts it out");
                    fight.boss.damageCooldownTime = 0;
                    helper.assertValueEqual(fight.lossFrom(10), 15F, "damage while open");
                })
                .thenIdle(OldCinder.PUT_OUT_FOR - 10)
                .thenExecute(() -> helper.assertTrue(fight.boss.isOpen(), "Open for as long as it says"))
                .thenIdle(15)
                .thenExecute(() -> {
                    helper.assertFalse(fight.boss.isOpen(), "Not longer");
                    fight.pull(8, 8);
                })
                .thenIdle(70)
                .thenExecute(() -> {
                    helper.assertFalse(fight.boss.isOpen(), "An empty tank does nothing");
                    helper.assertTrue(fight.isPulled(8, 8), "Its lever stays down");
                })
                .thenIdle(OldCinder.REFILL - 80 - OldCinder.PUT_OUT_FOR)
                .thenExecute(() -> {
                    helper.assertFalse(fight.isPulled(8, 8), "The lever comes up when the tank is full");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void shootingATankWorksToo(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.setNoAi(true);
                    // Beside the drain, not on it.
                    fight.boss.snapTo(fight.at(-4, -8));
                    Vec3 below = fight.at(-8, -8).add(0, 2, 0);
                    Arrow arrow = new Arrow(helper.getLevel(), below.x, below.y, below.z, new ItemStack(Items.ARROW), null);
                    arrow.setDeltaMovement(0, 1.5, 0);
                    helper.getLevel().addFreshEntity(arrow);
                })
                .thenIdle(OldCinder.WATER_AFTER + 20)
                .thenExecute(() -> {
                    helper.assertTrue(fight.isPulled(-8, -8), "The arrow tipped the tank");
                    helper.assertFalse(fight.boss.isOpen(), "It has to stand on the drain");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void lungeHits(GameTestHelper helper) {
        attack(helper, OldCinder.LUNGE, 0, 0, 0, 0, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void lungeCanBeSidestepped(GameTestHelper helper) {
        attack(helper, OldCinder.LUNGE, 0, 0, 3.2, 0, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void laterItLeapsTwice(GameTestHelper helper) {
        leapsAgain(helper, 3, true);
    }

    /** Whoever has lured him there needs the time to tip the tank. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void itStaysOnADrain(GameTestHelper helper) {
        leapsAgain(helper, 8, false);
    }

    /** In phase 2 it leaps along this line towards the door. At 8 its way ends on a drain. */
    private static void leapsAgain(GameTestHelper helper, double x, boolean again) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> BossTests.hit(fight.boss, fight.player, 10000))
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    Vec3 from = fight.at(x, -3);
                    fight.boss.snapTo(from.x, from.y, from.z, 0, 0);
                    fight.boss.yBodyRot = 0;
                    fight.player.snapTo(fight.at(x, 11.5));
                    fight.boss.setTarget(fight.player);
                    Poses.attack(fight.boss, OldCinder.LUNGE);
                })
                .thenIdle(OldCinder.LUNGE.windUp() + OldCinder.LUNGE.active() + 4)
                .thenExecute(() -> {
                    helper.assertTrue(fight.boss.currentAttack() == OldCinder.LUNGE, "It is still busy with the leap");
                    helper.assertValueEqual(fight.boss.isWindingUp(), again, "It crouches again at " + fight.boss.position().subtract(fight.at(0, 0)));
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void swipeHits(GameTestHelper helper) {
        attack(helper, OldCinder.SWIPE, 0, -4, 0, -4, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void swipeMissesTheFlank(GameTestHelper helper) {
        attack(helper, OldCinder.SWIPE, 0, -4, 3, -7.5, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void tailHits(GameTestHelper helper) {
        attack(helper, OldCinder.TAIL, 0, -10, 0, -10, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void tailMissesTheFront(GameTestHelper helper) {
        attack(helper, OldCinder.TAIL, 0, -10, 0, -4, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void breathHits(GameTestHelper helper) {
        attack(helper, OldCinder.BREATH, 0, -2, 0, -2, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void breathMissesWhoeverRunsRoundIt(GameTestHelper helper) {
        // Its 40 ticks turn it by 80 degrees, so its back stays safe.
        attack(helper, OldCinder.BREATH, 0, -2, 0, -11.5, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void lungeReachesTheLectern(GameTestHelper helper) {
        attackOnLectern(helper, OldCinder.LUNGE, 7);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void swipeReachesTheLectern(GameTestHelper helper) {
        attackOnLectern(helper, OldCinder.SWIPE, 3);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void breathReachesTheLectern(GameTestHelper helper) {
        attackOnLectern(helper, OldCinder.BREATH, 6);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void wildfireGoesRoundThenThrough(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        int crosses = OldCinder.WILDFIRE.windUp() + 40;
        Villager[] villager = new Villager[1];
        ServerPlayer builder = BossTests.playerIn(helper, fight.lectern);
        builder.setGameMode(GameType.CREATIVE);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.snapTo(fight.at(0, -8));
                    fight.player.snapTo(fight.at(1, 1));
                    Poses.attack(fight.boss, OldCinder.WILDFIRE);
                })
                .thenIdle(crosses - 5)
                .thenExecute(() -> {
                    fight.assertUnhurt("The middle is safe while it runs round the wall");
                    // To the side of the line of sparks, between the middle and the wall.
                    fight.player.snapTo(fight.at(6, 0));
                })
                .thenIdle(OldCinder.WILDFIRE.length() - crosses)
                .thenExecute(() -> {
                    fight.assertUnhurt("Beside the line is safe while it crosses");
                    helper.assertTrue(fight.lectern.arena().contains(fight.boss.position()), "It stays in the arena");
                    helper.assertTrue(fight.boss.position().distanceTo(fight.at(0, -11)) < 2.5, "It ends where it began, not at "
                            + fight.boss.position().subtract(fight.at(0, 0)));
                    // The trail still burns in the middle.
                    fight.player.snapTo(fight.at(0, 2));
                    villager[0] = EntityTypes.VILLAGER.create(helper.getLevel(), EntitySpawnReason.COMMAND);
                    villager[0].snapTo(fight.at(0, 2));
                    helper.getLevel().addFreshEntity(villager[0]);
                    builder.snapTo(fight.at(0, 2));
                })
                .thenIdle(6)
                .thenExecute(() -> {
                    helper.assertTrue(fight.player.isOnFire(), "The trail burns");
                    helper.assertFalse(villager[0].isOnFire() || builder.isOnFire(), "But no villager, and nobody in Creative");
                    villager[0].discard();
                    Fixtures.leave(builder);
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void howlCallsTwoWolvesThatGoWithIt(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        AABB arena = AABB.of(fight.lectern.arena().bounds());
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    helper.assertTrue(fight.boss.options(fight.player, 6).size() > 1, "In phase 1 it fights alone");
                    BossTests.hit(fight.boss, fight.player, 10000);
                })
                .thenWaitUntil(() -> helper.assertTrue(fight.boss.currentAttack() == OldCinder.HOWL, "The howl comes first in phase 2"))
                .thenIdle(OldCinder.HOWL.windUp() - 2)
                .thenExecute(() -> helper.assertValueEqual(fight.wolves(arena).size(), 0, "wolves during the wind-up"))
                .thenIdle(4)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.wolves(arena).size(), 2, "wolves");
                    helper.assertFalse(fight.wolves(arena).stream().anyMatch(Emberwolf::isLeader), "None of them has a power to take");
                    helper.assertFalse(fight.boss.options(fight.player, 6).contains(OldCinder.HOWL), "It howls once in a phase");
                    // The tanks put them out too.
                    fight.wolves(arena).getFirst().snapTo(fight.at(8, 8));
                    fight.pull(8, 8);
                })
                .thenIdle(OldCinder.WATER_AFTER + 5)
                .thenExecute(() -> {
                    helper.assertTrue(fight.wolves(arena).stream().anyMatch(Emberwolf::isSoaked), "The water soaks a wolf");
                    fight.boss.kill(helper.getLevel());
                    helper.assertValueEqual(fight.wolves(arena).size(), 0, "wolves after its death");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void waterOnlyDelaysTheHowl(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> BossTests.hit(fight.boss, fight.player, 10000))
                .thenWaitUntil(() -> helper.assertTrue(fight.boss.currentAttack() == OldCinder.HOWL, "He howls"))
                .thenExecute(() -> {
                    fight.boss.open(20);
                    helper.assertTrue(fight.boss.isOpen() && fight.boss.currentAttack() == null, "Water stops the howl");
                })
                .thenWaitUntil(() -> helper.assertValueEqual(fight.wolves(AABB.of(fight.lectern.arena().bounds())).size(), 2, "wolves in the end"))
                .thenExecute(fight::leave)
                .thenSucceed();
    }

    @GameTest
    public void wolfLeftBehindByARestartGoes(GameTestHelper helper) {
        // What the game does when it loads a wolf that was saved in the middle of a fight.
        Emberwolf wolf = EmberwolfModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.LOAD);
        wolf.snapTo(helper.absoluteVec(Fixtures.MIDDLE));
        wolf.addTag(OldCinder.CALLED);
        helper.getLevel().addFreshEntity(wolf);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(wolf.isRemoved(), "It has no boss any more");
            helper.succeed();
        });
    }

    /** It attacks a player who has climbed the lectern, from this far away. */
    private static void attackOnLectern(GameTestHelper helper, Attack attack, double distance) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.snapTo(fight.at(0, -distance), 0, 0);
                    fight.boss.yBodyRot = 0;
                    fight.player.snapTo(fight.at(0, 0).add(0, 1, 0));
                    fight.boss.setTarget(fight.player);
                    Poses.attack(fight.boss, attack);
                })
                .thenIdle(attack.windUp() + attack.active())
                .thenExecute(() -> {
                    helper.assertTrue(fight.player.getHealth() < fight.player.getMaxHealth(), attack.name() + " should reach the lectern");
                    fight.leave();
                })
                .thenSucceed();
    }

    /** It attacks a player at the first place, who goes to the second one when the aim no longer follows. */
    private static void attack(GameTestHelper helper, Attack attack, double x, double z, double dodgeX, double dodgeZ, boolean hits) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.snapTo(fight.at(0, -7).x, fight.at(0, -7).y, fight.at(0, -7).z, 0, 0);
                    fight.boss.yBodyRot = 0;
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

    /** One player and Old Cinder, awake. */
    private static final class Fight {
        private final GameTestHelper helper;
        private final ArenaLecternBlockEntity lectern;
        private final ServerPlayer player;
        private final OldCinder boss;

        private Fight(GameTestHelper helper) {
            this.helper = helper;
            lectern = BossTests.arena(helper, OldCinderModule.TYPE);
            player = BossTests.playerIn(helper, lectern);
            boss = BossTests.wake(lectern, player);
        }

        /** A place on the floor, seen from the middle, with the door at plus z. */
        private Vec3 at(double x, double z) {
            return lectern.arena().standAt(0, 1, 0).add(x, 0, z);
        }

        private BlockPos lever(int x, int z) {
            BlockPos lever = OldCinderArena.leverOf(new BlockPos(x, 0, z));
            return lectern.arena().at(lever.getX(), lever.getY(), lever.getZ());
        }

        private void pull(int x, int z) {
            BlockPos lever = lever(x, z);
            player.gameMode.useItemOn(player, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(lever), Direction.UP, lever, false));
        }

        private boolean isPulled(int x, int z) {
            return helper.getLevel().getBlockState(lever(x, z)).getValue(LeverBlock.POWERED);
        }

        private float lossFrom(float damage) {
            float before = boss.getHealth();
            BossTests.hit(boss, player, damage);
            return before - boss.getHealth();
        }

        private List<Emberwolf> wolves(AABB arena) {
            return helper.getLevel().getEntitiesOfClass(Emberwolf.class, arena, Emberwolf::isAlive);
        }

        private void assertUnhurt(String message) {
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), message);
        }

        private void leave() {
            BossTests.leave(player, lectern);
        }
    }
}
