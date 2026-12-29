package dev.spellbeasts.boss.quietone;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.boss.ArenaLecternBlockEntity;
import dev.spellbeasts.boss.BossTests;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.test.Fixtures;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The Quiet One's bells, the answer to each of its attacks, and that nothing of its fight stays behind. */
public final class TheQuietOneTests {
    /** It sleeps 200 ticks after the last player is gone. */
    static final int ASLEEP_AFTER = 210;

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 900)
    public void bellBringsItDown(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.setNoAi(true);
                    fight.boss.snapTo(fight.at(-6, -6));
                    helper.assertTrue(fight.boss.isInvisible(), "It can't be seen");
                    helper.assertValueEqual(fight.lossFrom(10), 4F, "damage while hidden");
                    fight.ring(6, 6);
                    helper.assertFalse(fight.boss.isOpen(), "It is too far from this bell");
                    helper.assertTrue(fight.boss.currentAttack() == TheQuietOne.KISS, "And now it knows who rang");
                    helper.assertFalse(fight.isReady(6, 6), "The bell is wasted");
                    Poses.idle(fight.boss);
                    // Just out of reach, then just within.
                    fight.boss.snapTo(fight.at(-6, 0.7));
                    fight.ring(-6, -6);
                    helper.assertFalse(fight.boss.isOpen(), "The ring on the floor is the border");
                    Poses.idle(fight.boss);
                    fight.boss.snapTo(fight.at(6, 0.3));
                    fight.ring(6, -6);
                    helper.assertTrue(fight.boss.isOpen(), "This bell brings it down");
                    helper.assertFalse(fight.boss.isInvisible(), "Now everyone can see it");
                    fight.boss.damageCooldownTime = 0;
                    helper.assertValueEqual(fight.lossFrom(10), 15F, "damage while open");
                })
                .thenIdle(95)
                .thenExecute(() -> helper.assertTrue(fight.boss.isOpen(), "Open for 100 ticks"))
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertFalse(fight.boss.isOpen(), "Not longer");
                    fight.boss.snapTo(fight.at(-6, 3));
                    fight.ring(-6, 6);
                    helper.assertFalse(fight.boss.isOpen(), "It has only just got up");
                    helper.assertTrue(fight.isReady(-6, 6), "Then ringing costs nothing");
                })
                .thenIdle(Bells.REST - 115)
                .thenExecute(() -> {
                    fight.boss.snapTo(fight.at(6, 0));
                    fight.ring(6, -6);
                    helper.assertFalse(fight.boss.isOpen() || fight.isReady(6, -6), "A bell rests for 20 seconds");
                })
                .thenIdle(15)
                .thenExecute(() -> {
                    helper.assertTrue(fight.isReady(6, -6), "Its lamp burns again");
                    fight.ring(6, -6);
                    helper.assertTrue(fight.boss.isOpen(), "It works again");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void shootingABellWorksToo(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.setNoAi(true);
                    fight.boss.snapTo(fight.at(-6, -3));
                    // From below, where a vanilla bell doesn't care.
                    Vec3 below = fight.at(-6, -6).add(0, 0.5, 0);
                    Arrow arrow = new Arrow(helper.getLevel(), below.x, below.y, below.z, new ItemStack(Items.ARROW), null);
                    arrow.setDeltaMovement(0, 1.5, 0);
                    helper.getLevel().addFreshEntity(arrow);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertTrue(fight.boss.isOpen(), "The arrow rang the bell");
                    fight.leave();
                })
                .thenSucceed();
    }

    /** Left to itself it goes on from place to place and always gives someone the time to find it. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 900)
    public void staysInReachOfABellBetweenAttacks(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        int[] ticks = new int[2];
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecuteFor(700, () -> {
                    // Whatever it does, nobody dies here.
                    fight.heal();
                    helper.assertTrue(fight.lectern.arena().contains(fight.boss.position()), "It stays in its room");
                    if (fight.boss.currentAttack() == null) {
                        ticks[0]++;
                        ticks[1] += TheQuietOneArena.BELLS.stream().anyMatch(bell -> fight.distanceTo(bell) <= TheQuietOneArena.REACH) ? 1 : 0;
                    }
                })
                .thenExecute(() -> {
                    helper.assertTrue(ticks[0] > 200, "It should hover between attacks, but did only for " + ticks[0] + " ticks");
                    helper.assertTrue(ticks[1] > ticks[0] * 0.7, "In reach only for " + ticks[1] + " of " + ticks[0] + " ticks");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void dustLineHits(GameTestHelper helper) {
        dustLine(helper, 2, -7, 2, 3, 0, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void dustLineCanBeSidestepped(GameTestHelper helper) {
        dustLine(helper, 2, -7, 2, 3, 2, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void dustLineStopsAtAPillar(GameTestHelper helper) {
        dustLine(helper, 2, 0, 12, 0.4, 0, false);
    }

    /** It aims from one place at a player in another, who steps aside when the aim no longer follows. */
    private static void dustLine(GameTestHelper helper, double fromX, double fromZ, double x, double z, double dodge, boolean hits) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.start(TheQuietOne.DUST_LINE, fight.at(fromX, fromZ), fight.at(x, z));
                    helper.assertFalse(fight.boss.isInvisible(), "It shows itself to attack");
                })
                .thenIdle(TheQuietOne.DUST_LINE.windUp() - 4)
                .thenExecute(() -> {
                    fight.assertUnhurt("Nothing hurts during the wind-up");
                    fight.player.snapTo(fight.at(x + dodge, z));
                })
                .thenIdle(TheQuietOne.DUST_LINE.active() + 5)
                .thenExecute(() -> {
                    if (hits) {
                        helper.assertTrue(fight.loss() > 0, "The swoop should hit");
                    } else {
                        fight.assertUnhurt("The swoop should miss");
                    }
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void kissComesFromBehind(GameTestHelper helper) {
        kiss(helper, 0, 0, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void kissBreaksOffWhenYouTurnRound(GameTestHelper helper) {
        kiss(helper, 180, 0, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void kissMissesWhoeverRuns(GameTestHelper helper) {
        // The speed of a sprint.
        kiss(helper, 0, 0.28, false);
    }

    /** The player looks to the door, and does something about it 5 ticks after the second heartbeat. */
    private static void kiss(GameTestHelper helper, float turn, double run, boolean hits) {
        Fight fight = new Fight(helper);
        int reactsAt = TheQuietOne.SECOND_BEAT + 5;
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.start(TheQuietOne.KISS, fight.at(0, 9), fight.at(4, -6));
                    fight.look(0);
                })
                .thenIdle(TheQuietOne.SECOND_BEAT)
                .thenExecute(() -> {
                    Vec3 way = fight.boss.position().subtract(fight.player.position());
                    helper.assertTrue(way.z < -1.5 && way.length() < 3, "It should be behind the player, not at " + way);
                })
                .thenIdle(reactsAt - TheQuietOne.SECOND_BEAT)
                .thenExecute(() -> fight.look(turn))
                .thenExecuteFor(TheQuietOne.KISS.windUp() + TheQuietOne.KISS.active() - reactsAt,
                        () -> fight.player.snapTo(fight.player.position().add(0, 0, run)))
                .thenIdle(2)
                .thenExecute(() -> {
                    if (hits) {
                        helper.assertTrue(fight.loss() > 0, "The kiss should hit");
                        helper.assertTrue(fight.player.hasEffect(MobEffects.DARKNESS), "And darken the view");
                    } else {
                        fight.assertUnhurt("The kiss should miss");
                        helper.assertFalse(fight.boss.isInvisible(), "It is there for everyone to see");
                    }
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 500)
    public void theDarkHalfBites(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        int all = TheQuietOneArena.CANDLES.size();
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.countLit(), all, "candles that burn");
                    fight.start(TheQuietOne.SNUFF, fight.at(0, -1), fight.at(8, 0.5));
                })
                .thenIdle(TheQuietOne.SNUFF.windUp() - 3)
                .thenExecute(() -> helper.assertValueEqual(fight.countLit(), all, "candles during the wind-up"))
                .thenIdle(48)
                .thenExecute(() -> {
                    helper.assertTrue(fight.countLit() < all * 0.6, "Half the candles are out");
                    helper.assertValueEqual(fight.loss(), 4F, "health lost in 45 ticks of darkness");
                    fight.heal();
                    // Under the lamp of a bell that is ready.
                    fight.player.snapTo(fight.at(6, 6));
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    fight.assertUnhurt("Under a lamp it is safe");
                    fight.player.snapTo(fight.at(-7, 0));
                })
                .thenIdle(40)
                .thenExecute(() -> fight.assertUnhurt("In the other half it is safe"))
                .thenIdle(TheQuietOne.SNUFF.active() - 120)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.countLit(), all, "candles that burn afterwards");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void aBellInTheDarkBringsTheLightBack(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.start(TheQuietOne.SNUFF, fight.at(0, -1), fight.at(8, 0.5)))
                .thenIdle(TheQuietOne.SNUFF.windUp() + 10)
                .thenExecute(() -> {
                    fight.ring(-6, 6);
                    helper.assertTrue(fight.boss.currentAttack() == TheQuietOne.SNUFF, "A bell in the light doesn't end it");
                    fight.ringNearestTo(fight.boss.position());
                    helper.assertTrue(fight.boss.isOpen(), "It hovered near this one");
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.countLit(), TheQuietOneArena.CANDLES.size(), "candles that burn");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void silkSilencesABell(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.start(TheQuietOne.SILK, fight.at(0, -1), fight.at(0, 3)))
                .thenIdle(TheQuietOne.SILK.windUp() + TheQuietOne.SILK.active() + 2)
                .thenExecute(() -> {
                    List<BlockPos> wrapped = fight.wrapped();
                    helper.assertValueEqual(wrapped.size(), 1, "wrapped bells");
                    BlockPos bell = wrapped.getFirst();
                    fight.boss.setNoAi(true);
                    Poses.idle(fight.boss);
                    fight.boss.snapTo(fight.at(bell.getX(), bell.getZ() * 0.5));
                    helper.assertFalse(fight.isReady(bell.getX(), bell.getZ()), "Its lamp is out");
                    for (int blow = 1; blow <= Bells.BLOWS; blow++) {
                        helper.assertValueEqual(fight.wrapped().size(), 1, "wrapped bells before blow " + blow);
                        fight.ring(bell.getX(), bell.getZ());
                        helper.assertFalse(fight.boss.isOpen(), "Silk makes no sound");
                    }
                    helper.assertTrue(fight.isReady(bell.getX(), bell.getZ()), "Three blows free it");
                    fight.ring(bell.getX(), bell.getZ());
                    helper.assertTrue(fight.boss.isOpen(), "It rings again");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void hitsStopTheSilk(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.start(TheQuietOne.SILK, fight.at(0, -1), fight.at(0, 3)))
                .thenIdle(20)
                .thenExecute(() -> helper.assertValueEqual(fight.lossFrom(20), 8F, "damage"))
                .thenIdle(2)
                .thenExecute(() -> helper.assertTrue(fight.boss.currentAttack() == TheQuietOne.SILK, "8 health are not enough"))
                .thenIdle(20)
                .thenExecute(() -> fight.lossFrom(6))
                .thenIdle(2)
                .thenExecute(() -> helper.assertTrue(fight.boss.currentAttack() != TheQuietOne.SILK, "10 are"))
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.wrapped().size(), 0, "wrapped bells");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 500)
    public void theRealOneCanBeFoundInTheDance(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(fight::startDance)
                .thenIdle(TheQuietOne.FALSE_MOTHS.windUp() + 5)
                .thenExecute(() -> {
                    helper.assertTrue(fight.boss.isInvisible(), "First there is only dust");
                    helper.assertValueEqual(fight.falseMoths().size(), 0, "false moths before the dance");
                })
                .thenIdle(TheQuietOne.DANCE_SHOWS)
                .thenExecute(() -> {
                    List<FalseMoth> moths = fight.falseMoths();
                    helper.assertValueEqual(moths.size(), 3, "false moths");
                    helper.assertFalse(fight.boss.isInvisible(), "The real one circles with them in plain sight");
                    Vec3 middle = fight.at(0, 0);
                    double round = fight.boss.position().subtract(middle).horizontalDistance();
                    for (FalseMoth moth : moths) {
                        helper.assertTrue(Math.abs(moth.position().subtract(middle).horizontalDistance() - round) < 0.3, "All are as far from the middle");
                        helper.assertTrue(Math.abs(moth.getY() - fight.boss.getY()) < 0.1, "All fly as high");
                        helper.assertTrue(moth.distanceTo(fight.boss) > 7, "They keep apart");
                    }
                    var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
                    helper.assertFalse(moths.getFirst().save(output), "A false moth is never saved");
                    // The wrong one.
                    int others = fight.countOthers();
                    moths.getFirst().hurtServer(helper.getLevel(), fight.player.damageSources().playerAttack(fight.player), 1);
                    helper.assertTrue(moths.getFirst().isRemoved(), "One blow bursts it");
                    helper.assertTrue(fight.player.hasEffect(MobEffects.DARKNESS), "And costs the view");
                    helper.assertValueEqual(fight.countOthers(), others, "things in the room; it must drop nothing");
                    // The right one.
                    fight.ringNearestTo(fight.boss.position());
                    helper.assertTrue(fight.boss.isOpen(), "The bell above the real one brings it down");
                    helper.assertValueEqual(fight.falseMoths().size(), 0, "false moths after the bell");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 500)
    public void aWrongGuessEndsTheDance(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(fight::startDance)
                .thenIdle(TheQuietOne.FALSE_MOTHS.windUp() + TheQuietOne.DANCE_SHOWS + 5)
                .thenExecute(() -> {
                    // The bell on the other side.
                    fight.ringNearestTo(fight.at(0, 0).scale(2).subtract(fight.boss.position()));
                    helper.assertFalse(fight.boss.isOpen(), "It isn't there");
                    helper.assertValueEqual(fight.falseMoths().size(), 0, "false moths after the bell");
                    helper.assertTrue(fight.boss.currentAttack() == TheQuietOne.KISS, "It comes for the ringer");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 500)
    public void eachFalseMothSwoopsOnceAndIsGone(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        int swoop = TheQuietOne.DUST_LINE.windUp() + TheQuietOne.DUST_LINE.active() + 5;
        int first = TheQuietOne.FALSE_LINES[0];
        int second = TheQuietOne.FALSE_LINES[1];
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(fight::startDance)
                .thenIdle(TheQuietOne.FALSE_MOTHS.windUp() + first + swoop)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.loss(), 6F, "health lost to the first one");
                    helper.assertValueEqual(fight.falseMoths().size(), 2, "false moths after the first swoop");
                    fight.heal();
                })
                .thenIdle(second - first - swoop + TheQuietOne.DUST_LINE.windUp() - 1)
                .thenExecute(() -> {
                    FalseMoth swooping = fight.falseMoths().stream().filter(FalseMoth::isSwooping).findFirst().orElseThrow();
                    fight.player.snapTo(fight.player.position().add(Vec3.directionFromRotation(0, swooping.getYRot() + 90).scale(2.2)));
                })
                .thenIdle(TheQuietOne.DUST_LINE.active() + 5)
                .thenExecute(() -> fight.assertUnhurt("The second one can be sidestepped"))
                .thenIdle(TheQuietOne.DANCE_ENDS - second - TheQuietOne.DUST_LINE.windUp() - TheQuietOne.DUST_LINE.active())
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.falseMoths().size(), 0, "false moths after the dance");
                    helper.assertFalse(fight.boss.isDancing(), "The real one hides again");
                    fight.leave();
                })
                .thenSucceed();
    }

    // Ways for a fight to end early. Each comes when the room is as far from its usual state as it gets.

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 700)
    public void tidiesUpWhenThePlayerDies(GameTestHelper helper) {
        endsInDance(helper, fight -> fight.player.hurtServer(helper.getLevel(), fight.player.damageSources().genericKill(), 10000), true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 700)
    public void tidiesUpWhenThePlayerLeaves(GameTestHelper helper) {
        endsInDance(helper, fight -> fight.player.snapTo(fight.player.position().add(0, 20, 0)), true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 700)
    public void tidiesUpWhenThePlayerLogsOut(GameTestHelper helper) {
        endsInDance(helper, fight -> Fixtures.leave(fight.player), true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 700)
    public void tidiesUpWhenItsChunkUnloads(GameTestHelper helper) {
        endsInDance(helper, fight -> fight.boss.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK), false);
    }

    /** @param sleeps whether the lectern sends it back to sleep, after a while */
    private static void endsInDance(GameTestHelper helper, Consumer<Fight> end, boolean sleeps) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.start(TheQuietOne.SILK, fight.at(0, -1), fight.at(0, 3)))
                .thenIdle(TheQuietOne.SILK.length() - 5)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.wrapped().size(), 1, "wrapped bells");
                    fight.startDance();
                })
                .thenIdle(TheQuietOne.FALSE_MOTHS.windUp() + TheQuietOne.DANCE_SHOWS + 5)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.falseMoths().size(), 3, "false moths");
                    end.accept(fight);
                })
                .thenIdle(sleeps ? ASLEEP_AFTER : 2)
                .thenExecute(() -> {
                    helper.assertTrue(fight.boss.isRemoved(), "It is gone");
                    fight.assertTidy();
                    if (fight.player.hasDisconnected()) {
                        fight.boss.discard();
                    } else {
                        fight.leave();
                    }
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 500)
    public void theDarkEndsWithTheFight(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.start(TheQuietOne.SNUFF, fight.at(0, -1), fight.at(8, 0.5)))
                .thenIdle(TheQuietOne.SNUFF.windUp() + 10)
                .thenExecute(() -> {
                    helper.assertTrue(fight.countLit() < TheQuietOneArena.CANDLES.size(), "Candles are out");
                    fight.boss.discard();
                    fight.assertTidy();
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 500)
    public void aHotSwordTakesTheElder(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        ItemStack sword = Fixtures.hold(fight.player, Items.DIAMOND_SWORD, true);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.lossFrom(10000))
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.lossFrom(10000))
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.boss.phase(), 3, "phase");
                    fight.startDance();
                })
                .thenIdle(TheQuietOne.FALSE_MOTHS.windUp() + TheQuietOne.DANCE_SHOWS + 5)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.falseMoths().size(), 3, "false moths");
                    BeastItems.heat(sword, helper.getLevel());
                    fight.lossFrom(10000);
                    helper.assertTrue(fight.boss.isDeadOrDying(), "It dies");
                    helper.assertTrue(BeastItems.get(sword, HushmothModule.TYPE.id()).elder(), "The sword holds the Elder");
                    helper.assertValueEqual(BeastItems.level(sword, HushmothModule.TYPE.id()), 7, "its level");
                    helper.assertFalse(fight.boss.isInvisible(), "Its end can be seen");
                    fight.assertTidy();
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 500)
    public void goesOnWithTheSecondPlayer(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        ServerPlayer second = BossTests.playerIn(helper, fight.lectern);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.start(TheQuietOne.SNUFF, fight.at(0, -1), fight.at(8, 0.5));
                    second.snapTo(fight.at(7, -0.5));
                })
                .thenIdle(TheQuietOne.SNUFF.windUp() + 25)
                .thenExecute(() -> {
                    helper.assertTrue(second.getHealth() < second.getMaxHealth() && fight.loss() > 0, "The dark bites both");
                    fight.player.hurtServer(helper.getLevel(), fight.player.damageSources().genericKill(), 10000);
                    second.snapTo(fight.at(-7, 0));
                })
                .thenIdle(TheQuietOne.SNUFF.active())
                .thenExecute(() -> {
                    helper.assertTrue(second.isAlive() && fight.lectern.boss() == fight.boss, "The fight goes on");
                    helper.assertTrue(fight.boss.getTarget() == second, "It turns to the one who is left");
                    helper.assertValueEqual(fight.countLit(), TheQuietOneArena.CANDLES.size(), "candles that burn");
                    Fixtures.leave(second);
                    fight.leave();
                })
                .thenSucceed();
    }

    /** One player and the Quiet One, awake. */
    private static final class Fight {
        private final GameTestHelper helper;
        private final ArenaLecternBlockEntity lectern;
        private final ServerPlayer player;
        private final TheQuietOne boss;

        private Fight(GameTestHelper helper) {
            this.helper = helper;
            lectern = BossTests.arena(helper, TheQuietOneModule.TYPE);
            player = BossTests.playerIn(helper, lectern);
            boss = BossTests.wake(lectern, player);
        }

        /** A place on the floor, seen from the middle, with the door at plus z. */
        private Vec3 at(double x, double z) {
            return lectern.arena().standAt(0, 1, 0).add(x, 0, z);
        }

        /** It attacks the player from here, right now. */
        private void start(Attack attack, Vec3 from, Vec3 playerAt) {
            player.snapTo(playerAt);
            Vec3 to = playerAt.subtract(from);
            float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
            boss.snapTo(from.x, from.y + 0.5, from.z, yaw, 0);
            boss.yBodyRot = yaw;
            boss.setTarget(player);
            Poses.attack(boss, attack);
        }

        private void startDance() {
            start(TheQuietOne.FALSE_MOTHS, at(0, -5), at(0, 1.5));
        }

        private void look(float yaw) {
            player.setYRot(yaw);
            player.setYHeadRot(yaw);
        }

        private double distanceTo(BlockPos plan) {
            return boss.position().subtract(at(plan.getX(), plan.getZ())).horizontalDistance();
        }

        private void ring(int x, int z) {
            BlockPos bell = lectern.arena().at(x, TheQuietOneArena.BELLS.getFirst().getY(), z);
            player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(bell), Direction.DOWN, bell, false));
        }

        private void ringNearestTo(Vec3 place) {
            BlockPos nearest = TheQuietOneArena.BELLS.stream().min(Comparator.comparingDouble(
                    bell -> place.subtract(at(bell.getX(), bell.getZ())).horizontalDistance())).orElseThrow();
            ring(nearest.getX(), nearest.getZ());
        }

        /** Whether the lamp over a bell burns. */
        private boolean isReady(int x, int z) {
            BlockPos lamp = lectern.arena().at(x, TheQuietOneArena.BELLS.getFirst().getY() + 1, z);
            return helper.getLevel().getBlockState(lamp).getValue(CopperBulbBlock.LIT);
        }

        /** The bells in silk, in the plan's coordinates. */
        private List<BlockPos> wrapped() {
            return TheQuietOneArena.BELLS.stream().filter(plan -> helper.getLevel()
                    .getBlockState(lectern.arena().at(plan.getX(), plan.getY(), plan.getZ())).getValue(QuietBellBlock.SILK)).toList();
        }

        private int countLit() {
            return (int) TheQuietOneArena.CANDLES.stream().filter(plan -> CandleBlock.isLit(
                    helper.getLevel().getBlockState(lectern.arena().at(plan.getX(), plan.getY(), plan.getZ())))).count();
        }

        private List<FalseMoth> falseMoths() {
            return helper.getLevel().getEntitiesOfClass(FalseMoth.class, AABB.of(lectern.arena().bounds()));
        }

        private int countOthers() {
            return helper.getLevel().getEntitiesOfClass(Entity.class, AABB.of(lectern.arena().bounds()),
                    entity -> !(entity instanceof FalseMoth)).size();
        }

        private void assertTidy() {
            helper.assertValueEqual(falseMoths().size(), 0, "false moths left");
            helper.assertValueEqual(countLit(), TheQuietOneArena.CANDLES.size(), "candles that burn");
            helper.assertValueEqual(wrapped().size(), 0, "wrapped bells");
            helper.assertTrue(TheQuietOneArena.BELLS.stream().allMatch(bell -> isReady(bell.getX(), bell.getZ())), "All lamps burn");
        }

        private float lossFrom(float damage) {
            float before = boss.getHealth();
            BossTests.hit(boss, player, damage);
            return before - boss.getHealth();
        }

        private float loss() {
            return player.getMaxHealth() - player.getHealth();
        }

        private void heal() {
            player.setHealth(player.getMaxHealth());
        }

        private void assertUnhurt(String message) {
            helper.assertValueEqual(loss(), 0F, message);
        }

        private void leave() {
            BossTests.leave(player, lectern);
        }
    }
}
