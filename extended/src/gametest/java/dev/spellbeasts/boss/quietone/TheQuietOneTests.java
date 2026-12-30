package dev.spellbeasts.boss.quietone;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.boss.Arena;
import dev.spellbeasts.boss.ArenaLecternBlockEntity;
import dev.spellbeasts.boss.Boss;
import dev.spellbeasts.boss.BossTests;
import dev.spellbeasts.hammer.HammersModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.Essence;
import dev.spellbeasts.item.ExtendedItems;
import dev.spellbeasts.test.ExtendedFixtures;
import dev.spellbeasts.test.Fixtures;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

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

    /** Someone who rings any bell and runs to the next while it kisses them has not found it. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void noBellReachesItInAKiss(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.player.snapTo(fight.at(6, 6));
                    fight.boss.snapTo(fight.at(-6, -6));
                    fight.ring(6, 6);
                    helper.assertTrue(fight.boss.currentAttack() == TheQuietOne.KISS, "It comes for the ringer");
                    fight.player.snapTo(fight.at(6, -6));
                })
                .thenExecuteFor(TheQuietOne.KISS.length() - 2, () -> {
                    fight.ring(6, -6);
                    helper.assertFalse(fight.boss.isOpen(), "It isn't found, only near");
                    helper.assertTrue(fight.isReady(6, -6), "The bell should cost nothing");
                })
                .thenExecute(() -> {
                    helper.assertTrue(fight.distanceTo(new BlockPos(6, 0, -6)) < TheQuietOneArena.REACH, "It should have been in reach");
                })
                .thenIdle(4)
                .thenExecute(() -> {
                    fight.ring(6, -6);
                    helper.assertFalse(fight.boss.isOpen(), "It should have darted off after the kiss");
                    helper.assertFalse(fight.isReady(6, -6), "That was another wrong bell");
                    fight.leave();
                })
                .thenSucceed();
    }

    /** Guessing gives back what it wins. Someone who has found it never rings a wrong bell. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void aWrongBellFeedsIt(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.setNoAi(true);
                    fight.boss.snapTo(fight.at(-6, -6));
                    float full = fight.boss.getHealth();
                    fight.boss.setHealth(full - 100);
                    fight.ring(6, 6);
                    helper.assertValueEqual(fight.boss.getHealth(), full - 25, "health after one wrong bell");
                    Poses.idle(fight.boss);
                    fight.ring(6, -6);
                    Poses.idle(fight.boss);
                    fight.ring(-6, 6);
                    helper.assertValueEqual(fight.boss.getHealth(), full, "health after three; it can't get more than it had");
                    Poses.idle(fight.boss);
                    fight.boss.setHealth(full - 100);
                    fight.ring(-6, -6);
                    helper.assertTrue(fight.boss.isOpen(), "The right bell");
                    helper.assertValueEqual(fight.boss.getHealth(), full - 100, "health after the right bell");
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

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void theLecternIsNoShelter(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        Vec3 onTop = fight.at(0, 0).add(0, 0.875, 0);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.start(TheQuietOne.DUST_LINE, fight.at(0, -7), onTop))
                .thenIdle(TheQuietOne.DUST_LINE.windUp() + TheQuietOne.DUST_LINE.active() + 1)
                .thenExecute(() -> {
                    helper.assertTrue(fight.loss() > 0, "The swoop should hit someone on the lectern");
                    helper.assertTrue(fight.boss.position().closerThan(fight.at(0, 7), 3), "It should fly over the lectern, not into it");
                    fight.leave();
                })
                .thenSucceed();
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
    public void kissKeepsUpWithWhoeverRuns(GameTestHelper helper) {
        // The speed of a sprint.
        kiss(helper, 0, 0.28, true);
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
                        () -> {
                            fight.player.snapTo(fight.player.position().add(0, 0, run));
                            // As a client would report it.
                            fight.player.setKnownMovement(new Vec3(0, 0, run));
                        })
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
        ItemStack sword = ExtendedFixtures.hold(fight.player, Items.DIAMOND_SWORD, true);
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

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void aWallAtYourBackIsNoShelter(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.start(TheQuietOne.KISS, fight.at(0, 3), fight.at(0, -13.1));
                    fight.look(0);
                })
                .thenIdle(TheQuietOne.KISS.windUp() + TheQuietOne.KISS.active() + 1)
                .thenExecute(() -> {
                    helper.assertTrue(fight.loss() > 0, "The kiss should find its way");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void theTopOfABellIsNoShelter(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.start(TheQuietOne.KISS, fight.at(0, 0), fight.at(6, 6).add(0, 4, 0));
                    fight.look(0);
                })
                .thenIdle(TheQuietOne.KISS.windUp() + TheQuietOne.KISS.active() + 1)
                .thenExecute(() -> {
                    helper.assertTrue(fight.loss() > 0, "The kiss should reach someone up there");
                    fight.leave();
                })
                .thenSucceed();
    }

    /** Only an ender pearl gets anyone up there, and its other attacks would pass below. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 700)
    public void onTopOfABellOnlyTheKissComes(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        Set<Attack> attacks = new HashSet<>();
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecuteFor(500, () -> {
                    fight.player.snapTo(fight.at(6, 6).add(0, 4, 0));
                    if (fight.boss.currentAttack() != null) {
                        attacks.add(fight.boss.currentAttack());
                    }
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(attacks, Set.of(TheQuietOne.KISS), "attacks");
                    helper.assertTrue(fight.loss() > 0, "And it hurts");
                    fight.leave();
                })
                .thenSucceed();
    }

    /** Pressed into the round wall, a player is still in the room. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void aNicheInTheWallIsInTheRoom(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.player.snapTo(fight.at(9.2, 10.2));
                    helper.assertTrue(fight.lectern.arena().contains(fight.player.position()), "It should count as inside");
                    helper.assertTrue(fight.lossFrom(10) > 0, "Hits from there should count");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void essenceWakesItAgain(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.boss.kill(helper.getLevel()))
                .thenIdle(45)
                .thenExecute(() -> {
                    ItemStack essence = Essence.of(HushmothModule.TYPE, 8);
                    BlockPos lectern = fight.lectern.getBlockPos();
                    // The game takes what is in the hand, not what it is given here.
                    fight.player.setItemInHand(InteractionHand.MAIN_HAND, essence);
                    fight.player.gameMode.useItemOn(fight.player, helper.getLevel(), essence, InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(lectern), Direction.UP, lectern, false));
                    helper.assertTrue(fight.lectern.boss() != null, "It should be awake");
                })
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    helper.assertTrue(((TheQuietOne) fight.lectern.boss()).hushes(fight.player), "The room should be quiet");
                    fight.leave();
                })
                .thenSucceed();
    }

    /** Weak and strong blows in the same moment: the strong one counts in full, whoever comes first. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void aFriendsWeakBlowTakesNothingAway(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        ServerPlayer friend = BossTests.playerIn(helper, fight.lectern);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    Poses.idle(fight.boss);
                    helper.assertTrue(fight.boss.open(100), "It should be open");
                    float before = fight.boss.getHealth();
                    BossTests.hit(fight.boss, friend, 2);
                    BossTests.hit(fight.boss, fight.player, 10);
                    helper.assertValueEqual(before - fight.boss.getHealth(), 15F, "damage of both");
                    Fixtures.leave(friend);
                    fight.leave();
                })
                .thenSucceed();
    }

    /** Someone who knows the trick, but needs three seconds to find it. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 6000)
    public void aWholeFight(GameTestHelper helper) {
        wholeFight(helper, 60, 15, false);
    }

    /** Someone who sees at once where it is, and jumps for every blow. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 6000)
    public void aWholeFightOfAnExpert(GameTestHelper helper) {
        wholeFight(helper, 20, 6, true);
    }

    /**
     * The whole fight as it is played, with nothing arranged: a hunter who looks for it, walks to its bell, rings and hits.
     *
     * @param finds   how many ticks it takes to find out where it hovers
     * @param reacts  how many ticks it takes to run after it has fallen
     * @param crits   whether every blow is a critical hit
     */
    static void wholeFight(GameTestHelper helper, int finds, int reacts, boolean crits) {
        Fight fight = new Fight(helper);
        ItemStack sword = ExtendedFixtures.with(Items.DIAMOND_SWORD, EmberwolfModule.TYPE, 3);
        sword.enchant(helper.getLevel().registryAccess().getOrThrow(Enchantments.SHARPNESS), 5);
        // Heated once, at the campfire by the door.
        BeastItems.heat(sword, helper.getLevel());
        fight.player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        Set<Integer> phases = new HashSet<>();
        Set<Attack> attacks = new HashSet<>();
        int[] openings = new int[1];
        float[] lost = new float[1];
        helper.startSequence()
                .thenWaitUntil(() -> {
                    TheQuietOne boss = fight.boss;
                    if (boss.isAlive()) {
                        Fixtures.tick(fight.player, 1);
                        phases.add(boss.phase());
                        if (boss.currentAttack() != null) {
                            attacks.add(boss.currentAttack());
                        }
                        lost[0] += fight.loss();
                        fight.heal();
                        openings[0] += fight.hunt(finds, reacts, crits) ? 1 : 0;
                    }
                    helper.assertFalse(boss.isAlive(), "It still lives, in phase " + boss.phase() + " with " + boss.getHealth() + " health");
                })
                .thenExecute(() -> {
                    Spellbeasts.LOGGER.info("The Quiet One (found in {} ticks) fell after {} s: opened {} times, {} damage taken, attacks {}",
                            finds, fight.boss.tickCount / 20, openings[0], lost[0], attacks.stream().map(Attack::name).toList());
                    helper.assertTrue(BossTests.isBeaten(fight.lectern), "It should be beaten, not asleep again");
                    helper.assertTrue(phases.containsAll(List.of(1, 2, 3)), "It should go through all phases, not only " + phases);
                    helper.assertTrue(attacks.contains(TheQuietOne.SILK) && attacks.contains(TheQuietOne.FALSE_MOTHS), "Each phase brings something new");
                    helper.assertTrue(openings[0] >= 3, "Bells brought it down " + openings[0] + " times");
                    // Whoever finds it at once and jumps for every blow may bring it down unhurt.
                    helper.assertTrue(crits || lost[0] > 0, "It fights back");
                    helper.assertTrue(BeastItems.isHot(sword, helper.getLevel()), "A sword stays hot for as long as a fight takes");
                    helper.assertTrue(BeastItems.get(sword, HushmothModule.TYPE.id()).elder(), "The hot sword holds the Elder");
                    helper.assertValueEqual(Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE), 16, "essence");
                    helper.assertValueEqual(Fixtures.count(helper, HammersModule.THE_QUIET_ONE), 1, "hammers");
                    helper.assertTrue(BossTests.isDoorOpen(fight.lectern), "The door opens");
                    fight.assertTidy();
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    helper.assertTrue(fight.boss.isRemoved(), "Its body is gone after its last flutter");
                    fight.leave();
                })
                .thenSucceed();
    }

    /** Far away from the other tests, because the game keeps their chunks loaded. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 1500)
    public void nothingStaysInAnUnloadedRoom(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos far = helper.absolutePos(BlockPos.ZERO).offset(-3000, 0, 3000);
        setForced(level, far, true);
        Arena arena = new Arena(TheQuietOneModule.TYPE, far, Direction.SOUTH);
        arena.build(level, arena.bounds());
        Fight fight = new Fight(helper, (ArenaLecternBlockEntity) level.getBlockEntity(far));
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(fight::startDance)
                .thenIdle(TheQuietOne.FALSE_MOTHS.windUp() + TheQuietOne.DANCE_SHOWS + 5)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.falseMoths().size(), 3, "false moths");
                    Fixtures.leave(fight.player);
                    setForced(level, far, false);
                })
                // The chunk stays in memory for a while after nothing needs it any more.
                .thenWaitUntil(() -> helper.assertTrue(fight.lectern.isRemoved(), "The chunk is still loaded"))
                .thenExecute(() -> {
                    helper.assertTrue(fight.boss.isRemoved(), "The boss went with the chunk");
                    setForced(level, far, true);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.falseMoths().size(), 0, "false moths after loading it again");
                    Fight again = new Fight(helper, (ArenaLecternBlockEntity) level.getBlockEntity(far));
                    again.assertTidy();
                    again.leave();
                    setForced(level, far, false);
                })
                .thenSucceed();
    }

    private static void setForced(ServerLevel level, BlockPos middle, boolean forced) {
        ChunkPos chunk = ChunkPos.containing(middle);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                level.setChunkForced(chunk.x() + x, chunk.z() + z, forced);
            }
        }
    }

    /** One player and the Quiet One, awake. */
    private static final class Fight {
        private final GameTestHelper helper;
        private final ArenaLecternBlockEntity lectern;
        private final ServerPlayer player;
        private final TheQuietOne boss;

        /** For {@link #hunt}: where they last saw it and when, how long they have followed it, and how long it has lain on the floor. */
        private Vec3 seen = Vec3.ZERO;
        private int seenAt;
        private int tracked;
        private int down;
        /** When it last lay on the floor. */
        private int gotUp = -TheQuietOne.FEARLESS;
        /** The flames that leaned over last, and when. */
        private List<ClientboundLevelParticlesPacket> flames = List.of();
        private int flamesSeen;

        private Fight(GameTestHelper helper) {
            this(helper, BossTests.arena(helper, TheQuietOneModule.TYPE));
        }

        private Fight(GameTestHelper helper, ArenaLecternBlockEntity lectern) {
            this.helper = helper;
            this.lectern = lectern;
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

        /**
         * One tick of a player who looks for it, walks to its bell, rings, and hits it on the floor. They know no more than
         * what a player sees.
         *
         * @return whether it fell
         */
        private boolean hunt(int finds, int reacts, boolean crits) {
            Vec3 now = findIt();
            if (now != null) {
                seen = now;
                seenAt = boss.tickCount;
            }
            if (boss.isOpen()) {
                gotUp = boss.tickCount;
                // It takes a moment to see where it fell.
                if (++down > reacts) {
                    runTo(boss.position(), 2);
                }
                if (player.isWithinEntityInteractionRange(boss, 0) && player.getAttackStrengthScale(0) >= 1) {
                    player.setOnGround(!crits);
                    player.fallDistance = crits ? 0.5 : 0;
                    player.attack(boss);
                }
                return false;
            }
            down = 0;
            BlockPos bell = TheQuietOneArena.BELLS.stream()
                    .filter(plan -> isReady(plan.getX(), plan.getZ()) && distance(seen, plan) < 6.3)
                    .min(Comparator.comparingDouble(plan -> distance(seen, plan))).orElse(null);
            // After a kiss they have to look for it again, or when nothing showed it for a second.
            boolean isLost = boss.kisses(player) || boss.currentAttack() == Boss.PHASE_CHANGE || boss.tickCount > seenAt + 20;
            tracked = isLost ? 0 : tracked + 1;
            // It takes a moment to find it. Meanwhile they free a bell from the silk, or go to the middle, from
            // where no bell is far.
            if (tracked < finds || bell == null) {
                wrapped().stream().findFirst().ifPresentOrElse(this::tearSilk, () -> runTo(at(0, 0), 2));
                return false;
            }
            runTo(at(bell.getX(), bell.getZ()), 1);
            // Whoever has seen it get up knows that no bell helps for a while.
            if (boss.tickCount < gotUp + TheQuietOne.FEARLESS || !ringByHand(bell)) {
                return false;
            }
            return boss.isOpen();
        }

        /**
         * Where the player thinks it is: where they see it, or where two flames lean away from. Null if neither shows it. The
         * flames come from the packets that a client gets, because a server has no eyes.
         */
        private @Nullable Vec3 findIt() {
            List<ClientboundLevelParticlesPacket> leaning = Fixtures.take(player, ClientboundLevelParticlesPacket.class).stream()
                    .filter(packet -> packet.particle().getType() == ParticleTypes.SMALL_FLAME).toList();
            if (!leaning.isEmpty()) {
                flames = leaning;
                flamesSeen = boss.tickCount;
            }
            // Among its false moths it can be seen, but not told from them. Only the flames do that.
            if (!boss.isInvisible() && !boss.isDancing()) {
                return boss.position();
            }
            if (boss.tickCount > flamesSeen + 6) {
                return null;
            }
            for (ClientboundLevelParticlesPacket one : flames) {
                for (ClientboundLevelParticlesPacket other : flames) {
                    double cross = one.xDist() * other.zDist() - one.zDist() * other.xDist();
                    if (Math.abs(cross) > 0.2) {
                        double back = ((one.x() - other.x()) * other.zDist() - (one.z() - other.z()) * other.xDist()) / cross;
                        return new Vec3(one.x() - one.xDist() * back, 0, one.z() - one.zDist() * back);
                    }
                }
            }
            return null;
        }

        /** Along the floor, from a place in the world to a bell in the plan. */
        private double distance(Vec3 from, BlockPos plan) {
            return from.subtract(at(plan.getX(), plan.getZ())).horizontalDistance();
        }

        /** Rings a bell if the player can reach and see it from here. */
        private boolean ringByHand(BlockPos plan) {
            BlockPos bell = lectern.arena().at(plan.getX(), plan.getY(), plan.getZ());
            BlockHitResult hit = helper.getLevel().clip(new ClipContext(player.getEyePosition(), Vec3.atCenterOf(bell),
                    ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
            if (!player.isWithinBlockInteractionRange(bell, 0) || !hit.getBlockPos().equals(bell)) {
                return false;
            }
            player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            return true;
        }

        private void tearSilk(BlockPos bell) {
            runTo(at(bell.getX(), bell.getZ()), 1);
            if (boss.tickCount % 10 == 0) {
                ringByHand(bell);
            }
        }

        /** One step at a sprint. Walls stop it as they stop a real player, who can't be knocked out of the room through them. */
        private void runTo(Vec3 place, double near) {
            Vec3 before = player.position();
            Vec3 way = place.subtract(player.position()).multiply(1, 0, 1);
            if (way.length() > near) {
                Vec3 step = way.normalize().scale(0.26);
                player.move(MoverType.SELF, step);
                if (player.horizontalCollision) {
                    // Round the lectern or a pillar.
                    player.move(MoverType.SELF, step.yRot((float) Math.PI / 2));
                }
            }
            // A client tells the server this, and it aims by it.
            player.setKnownMovement(player.position().subtract(before));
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
