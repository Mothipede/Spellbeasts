package dev.spellbeasts.boss.fatherfathom;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.rattlequill.RattlequillModule;
import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.boss.Arena;
import dev.spellbeasts.boss.ArenaLecternBlockEntity;
import dev.spellbeasts.boss.BossTests;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.test.ExtendedFixtures;
import dev.spellbeasts.test.Fixtures;
import dev.spellbeasts.test.Legs;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Father Fathom's trick, the way out of each of his attacks, and what running straight on is worth. */
public final class FatherFathomTests {
    /** The basin in the corner to the left of the door, as he sees it from the middle. */
    private static final BlockPos BASIN = FatherFathomArena.BASINS.getFirst();

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void chokesOnItsOwnInk(GameTestHelper helper) {
        Scene scene = new Scene(helper);
        // Its jet has to cross the basin to get to the player.
        Vec3 beyond = scene.place(BASIN.getX() + 2, BASIN.getZ() + 2);
        scene.player.snapTo(beyond);
        scene.start(FatherFathom.INK_JET, 3, 3);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(scene.isBlack(BASIN), "The basin is still clear"))
                .thenIdle(FatherFathom.INK_JET.length())
                .thenExecute(() -> Poses.attack(scene.boss, FatherFathom.DRINK_UP))
                .thenWaitUntil(() -> helper.assertTrue(scene.boss.isOpen(), "It doesn't choke"))
                .thenExecute(() -> {
                    helper.assertFalse(scene.isBlack(BASIN), "It has drunk the ink");
                    float before = scene.boss.getHealth();
                    scene.boss.damageCooldownTime = 0;
                    BossTests.hit(scene.boss, scene.player, 10);
                    helper.assertValueEqual(before - scene.boss.getHealth(), 15F, "damage while it is open");
                    scene.end();
                })
                .thenSucceed();
    }

    /** A Rattlequill in the armour hurts him back, and that can be the end of him in the middle of his own rain. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 1200)
    public void diesOfWhatItsOwnRainHits(GameTestHelper helper) {
        Scene scene = new Scene(helper);
        scene.player.setItemSlot(EquipmentSlot.CHEST, ExtendedFixtures.with(Items.DIAMOND_CHESTPLATE, RattlequillModule.TYPE, 5));
        helper.startSequence()
                .thenWaitUntil(() -> {
                    scene.player.setHealth(scene.player.getMaxHealth());
                    if (scene.boss.phase() < 3) {
                        scene.boss.damageCooldownTime = 0;
                        BossTests.hit(scene.boss, scene.player, 10000);
                    }
                    helper.assertValueEqual(scene.boss.phase(), 3, "phase");
                })
                .thenExecute(() -> {
                    Poses.idle(scene.boss);
                    scene.boss.setTarget(scene.player);
                    scene.boss.setHealth(0.5F);
                    Poses.attack(scene.boss, FatherFathom.INK_RAIN);
                })
                .thenWaitUntil(() -> {
                    scene.player.setHealth(scene.player.getMaxHealth());
                    helper.assertTrue(scene.boss.isDeadOrDying(), "Nothing has pricked him yet");
                })
                .thenExecuteAfter(5, scene::end)
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void clearWaterBecomesAFlood(GameTestHelper helper) {
        Scene scene = new Scene(helper);
        scene.start(FatherFathom.DRINK_UP, 3, 3);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(scene.boss.currentAttack() == FatherFathom.FLOOD, "No flood yet"))
                .thenExecute(() -> {
                    helper.assertFalse(scene.boss.isOpen(), "Clear water does it no harm");
                    scene.end();
                })
                .thenSucceed();
    }

    /** Stands still, then runs to the gap that he shows, as fast as a player sprints. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void theGapInTheFloodIsInReach(GameTestHelper helper) {
        Scene scene = new Scene(helper);
        scene.player.snapTo(scene.place(0, 5));
        scene.start(FatherFathom.FLOOD, 0, -6);
        int[] ticks = {0};
        scene.eachTickUntilItsEnd(FatherFathom.FLOOD, () -> {
            // Nobody reacts at once.
            if (++ticks[0] < 16) {
                scene.legs.walkTo(scene.player.position(), 0, false);
                return;
            }
            Vec3 goal = scene.player.position();
            for (double side = 0; side < 12; side += 0.25) {
                Vec3 left = scene.left(side);
                Vec3 right = scene.left(-side);
                if (scene.isDry(left) || scene.isDry(right)) {
                    goal = scene.isDry(left) ? left : right;
                    break;
                }
            }
            scene.legs.walkTo(goal, 0, false);
        }, () -> helper.assertValueEqual(scene.hits, 0, "hits on someone who ran to the gap"));
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void theFloodHitsWhoeverStays(GameTestHelper helper) {
        Scene scene = new Scene(helper);
        scene.player.snapTo(scene.place(0, 5));
        scene.start(FatherFathom.FLOOD, 0, -6);
        scene.eachTickUntilItsEnd(FatherFathom.FLOOD, () -> {
        }, () -> helper.assertValueEqual(scene.hits, 1, "hits"));
    }

    /** Runs round him from the front, as someone with a sword would. The wave rises behind him. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void behindHimItIsNotDry(GameTestHelper helper) {
        Scene scene = new Scene(helper);
        scene.player.snapTo(scene.place(1.7, -2.5));
        scene.start(FatherFathom.FLOOD, 0, -6);
        int[] ticks = {0};
        scene.eachTickUntilItsEnd(FatherFathom.FLOOD, () -> scene.legs.walkTo(++ticks[0] < 14 ? scene.place(1.7, -6) : scene.place(0, -9), 0, false),
                () -> helper.assertValueEqual(scene.hits, 1, "hits"));
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void sweepIsJumped(GameTestHelper helper) {
        sweep(helper, true, 0);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void sweepHitsWhoeverStands(GameTestHelper helper) {
        sweep(helper, false, 1);
    }

    private static void sweep(GameTestHelper helper, boolean jumps, int hits) {
        Scene scene = new Scene(helper);
        scene.player.snapTo(scene.place(0, 6));
        scene.start(FatherFathom.SWEEP_LEFT, 0, 2);
        int[] ticks = {0};
        // The arm is in front of him in the middle of the sweep.
        int jump = FatherFathom.SWEEP_LEFT.windUp() + FatherFathom.SWEEP_LEFT.active() / 2 - 5;
        scene.eachTickUntilItsEnd(FatherFathom.SWEEP_LEFT, () -> {
            scene.legs.walkTo(scene.player.position(), 0, jumps && ++ticks[0] >= jump && ticks[0] <= jump + 2);
        }, () -> helper.assertValueEqual(scene.hits, hits, "hits"));
    }

    /** A jump over the ring, and then away before the arms come down. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void graspIsJumpedAndLeft(GameTestHelper helper) {
        Scene scene = new Scene(helper);
        scene.player.snapTo(scene.place(0, 6));
        scene.start(FatherFathom.GRASP, 0, 1);
        int[] ticks = {0};
        // It gets to 5 blocks after three eighths of its time.
        int jump = FatherFathom.GRASP.windUp() + FatherFathom.GRASP.active() * 3 / 8 - 5;
        scene.eachTickUntilItsEnd(FatherFathom.CRUSH, () -> {
            boolean isJumping = ++ticks[0] >= jump && ticks[0] <= jump + 2;
            Vec3 goal = ticks[0] > jump + 8 ? scene.place(0, 11) : scene.player.position();
            scene.legs.walkTo(goal, 0, isJumping);
        }, () -> helper.assertValueEqual(scene.hits, 0, "hits"));
    }

    /** Runs across his view without looking. This is what the aim ahead is for. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void theJetHitsWhoeverRunsStraightOn(GameTestHelper helper) {
        runAcross(helper, FatherFathom.INK_JET, false, 1);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void theJetMissesWhoeverTurnsRound(GameTestHelper helper) {
        runAcross(helper, FatherFathom.INK_JET, true, 0);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void theShotHitsWhoeverRunsStraightOn(GameTestHelper helper) {
        runAcross(helper, FatherFathom.SHOT, false, 1);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void theShotMissesWhoeverTurnsRound(GameTestHelper helper) {
        runAcross(helper, FatherFathom.SHOT, true, 0);
    }

    private static void runAcross(GameTestHelper helper, Attack attack, boolean turns, int hits) {
        Scene scene = new Scene(helper);
        scene.player.snapTo(scene.place(-9, 3));
        scene.start(attack, 0, -5);
        int[] ticks = {0};
        scene.eachTickUntilItsEnd(attack, () -> {
            // Just after the aim has settled.
            boolean isBack = turns && ++ticks[0] > attack.windUp() - 5;
            Vec3 before = scene.player.position();
            scene.legs.walkTo(scene.place(isBack ? -10 : 10, 3), 0, false);
            // A real player's game tells the server this. He aims by it.
            scene.player.setKnownMovement(scene.player.position().subtract(before));
        }, () -> helper.assertValueEqual(scene.hits, hits, "hits"));
    }

    @GameTest(structure = BossTests.STRUCTURE)
    public void everyoneCanStandInABasin(GameTestHelper helper) {
        ArenaLecternBlockEntity lectern = BossTests.arena(helper, FatherFathomModule.TYPE);
        assertAllClear(helper, lectern.arena());
        for (BlockPos plan : FatherFathomArena.BASINS) {
            BlockPos water = lectern.arena().at(plan.getX(), plan.getY(), plan.getZ());
            helper.assertTrue(helper.getLevel().getBlockState(water.below()).is(Blocks.SEA_LANTERN), "It is only one deep");
            helper.assertTrue(helper.getLevel().getBlockState(water.above()).isAir(), "The water ends at the floor");
        }
        helper.succeed();
    }

    @GameTest
    public void itsOwnerBreathesUnderWater(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(2, 1, 2, 6, 5, 6)) {
            boolean isInside = pos.getX() > 2 && pos.getX() < 6 && pos.getZ() > 2 && pos.getZ() < 6 && pos.getY() > 1;
            helper.setBlock(pos, isInside ? Blocks.WATER : Blocks.STONE);
        }
        ServerPlayer player = Fixtures.player(helper, new Vec3(4.5, 2, 4.5));
        ItemStack helmet = new ItemStack(Items.DIAMOND_HELMET);
        BeastItems.put(helmet, new BoundBeast(FatherFathomModule.TYPE.beast().id(), BoundBeast.MAX_LEVEL, true));
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        player.setAirSupply(100);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    Fixtures.tick(player, 1);
                    helper.assertTrue(player.hasEffect(MobEffects.CONDUIT_POWER), "No breath yet");
                })
                .thenExecute(() -> {
                    int before = player.getAirSupply();
                    Fixtures.tick(player, 5);
                    helper.assertTrue(player.getAirSupply() > before, "The air comes back");
                    Fixtures.leave(player);
                })
                .thenSucceed();
    }

    /** Every basin is full of clear water. */
    static void assertAllClear(GameTestHelper helper, Arena arena) {
        for (BlockPos plan : FatherFathomArena.BASINS) {
            helper.assertTrue(arena.boss() == FatherFathomModule.TYPE
                    && helper.getLevel().getBlockState(arena.at(plan.getX(), plan.getY(), plan.getZ())).is(Blocks.WATER), "Clear water in " + plan);
        }
    }

    /** One attack of an awake Father Fathom on one player in his arena. */
    private static final class Scene {
        private final GameTestHelper helper;
        private final ArenaLecternBlockEntity lectern;
        private final ServerPlayer player;
        private final FatherFathom boss;
        private final Legs legs;
        private int hits;
        private boolean hasStarted;

        private Scene(GameTestHelper helper) {
            this.helper = helper;
            lectern = BossTests.arena(helper, FatherFathomModule.TYPE);
            player = BossTests.playerIn(helper, lectern);
            boss = BossTests.wake(lectern, player);
            legs = new Legs(player);
        }

        private Vec3 place(double x, double z) {
            return lectern.arena().standAt(0, 1, 0).add(x, 0, z);
        }

        private boolean isBlack(BlockPos basin) {
            return helper.getLevel().getBlockState(lectern.arena().at(basin.getX(), basin.getY(), basin.getZ())).is(BookwildBlocks.INK);
        }

        /** Lets him attack from this place, in the plan's coordinates, as soon as he has woken into his first phase. */
        private void start(Attack attack, double x, double z) {
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertValueEqual(boss.phase(), 1, "phase"))
                    .thenExecute(() -> {
                        Poses.idle(boss);
                        boss.snapTo(place(x, z), 0, 0);
                        boss.setTarget(player);
                        Poses.attack(boss, attack);
                        hasStarted = true;
                    });
        }

        /** The place this far to his left, in front of him at the player's distance. */
        private Vec3 left(double blocks) {
            Vec3 ahead = Vec3.directionFromRotation(0, boss.yBodyRot);
            double along = player.position().subtract(boss.position()).dot(ahead);
            return boss.position().add(ahead.scale(along)).add(new Vec3(ahead.z, 0, -ahead.x).scale(blocks));
        }

        private boolean isDry(Vec3 place) {
            Vec3 ahead = Vec3.directionFromRotation(0, boss.yBodyRot);
            return boss.isInGap(place.subtract(boss.position()).dot(new Vec3(ahead.z, 0, -ahead.x)), FatherFathom.GAP_HALF - 0.6)
                    && place.subtract(place(0, 0)).horizontalDistance() < FatherFathomArena.RADIUS;
        }

        /** Moves the player every tick and counts what hits them, until this attack is over. */
        private void eachTickUntilItsEnd(Attack attack, Runnable moves, Runnable afterwards) {
            boolean[] state = new boolean[2];
            helper.onEachTick(() -> {
                if (!hasStarted || state[1]) {
                    return;
                }
                hits += player.getHealth() < player.getMaxHealth() ? 1 : 0;
                player.setHealth(player.getMaxHealth());
                Fixtures.tick(player, 1);
                moves.run();
                state[0] |= boss.currentAttack() == attack;
                if (state[0] && boss.currentAttack() != attack) {
                    state[1] = true;
                    afterwards.run();
                    end();
                    helper.succeed();
                }
            });
        }

        private void end() {
            BossTests.leave(player, lectern);
        }
    }
}
