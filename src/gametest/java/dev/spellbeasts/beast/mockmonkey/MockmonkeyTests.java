package dev.spellbeasts.beast.mockmonkey;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.test.Fixtures;
import dev.spellbeasts.util.Later;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

/** The Mockmonkey's fight, as its sheet in {@code docs/FIGHTS.md} describes it. */
public final class MockmonkeyTests {
    /** 24 x 8 x 24 blocks of air. */
    private static final String ARENA = "spellbeasts_test:arena";
    private static final int SIZE = 24;
    private static final Vec3 CENTRE = new Vec3(12.5, 2, 12.5);
    /** Where a monkey sits on a perch made by {@link #perch}: 4 above the player. */
    private static final int HIGH = 6;

    // Stone

    @GameTest(structure = ARENA, maxTicks = 60)
    public void aStoneHitsWhoStandsStill(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Mockmonkey monkey = monkey(helper, player, perch(helper, 12, 3));
        long start = helper.getTick();
        Poses.attack(monkey, Mockmonkey.STONE);
        helper.onEachTick(() -> {
            if (player.getHealth() < 20) {
                long tick = helper.getTick() - start;
                helper.assertTrue(tick >= Mockmonkey.STONE.windUp() + 6, "It hit at tick " + tick);
                helper.assertValueEqual(player.getHealth(), 12F, "health after the stone");
                done(helper, player);
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void steppingAsideDodgesAStone(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Mockmonkey monkey = monkey(helper, player, perch(helper, 12, 3));
        long start = helper.getTick();
        Poses.attack(monkey, Mockmonkey.STONE);
        helper.onEachTick(() -> {
            // At walking speed, from the moment it leaves the hand.
            long steps = Math.max(0, helper.getTick() - start - Mockmonkey.STONE.windUp() - Mockmonkey.RELEASE);
            stand(helper, player, CENTRE.add(Math.min(steps, 15) * 0.215, 0, 0));
        });
        helper.runAfterDelay(Mockmonkey.STONE.length(), () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health after stepping aside");
            helper.assertTrue(helper.getEntities(MockmonkeyModule.STONE).isEmpty(), "The stone should have burst");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 100)
    public void aStoneThrownFarStillArrives(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        stand(helper, player, new Vec3(12.5, 2, 21.5));
        Poses.attack(monkey(helper, player, perch(helper, 12, 2)), Mockmonkey.STONE);
        helper.succeedWhen(() -> {
            helper.assertTrue(player.getHealth() < 20, "19 blocks are within its reach");
            Fixtures.leave(player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 1600)
    public void theyThrowThreeAtOnceToBothSides(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        List<Mockmonkey> troop = List.of(monkey(helper, player, perch(helper, 6, 4)), monkey(helper, player, perch(helper, 12, 3)),
                monkey(helper, player, perch(helper, 18, 4)));
        helper.onEachTick(() -> player.setHealth(20));
        helper.succeedWhen(() -> {
            List<MonkeyStone> stones = helper.getEntities(MockmonkeyModule.STONE).stream().filter(stone -> stone.tickCount <= 2).toList();
            helper.assertValueEqual(stones.size(), 3, "stones thrown together");
            helper.assertTrue(troop.stream().filter(monkey -> monkey.currentAttack() == Mockmonkey.THREE).count() >= 2, "It takes at least two");
            // Where they come down, from the way they fly along the ground.
            List<Double> misses = new ArrayList<>();
            for (MonkeyStone stone : stones) {
                Vec3 to = player.position().subtract(stone.position()).multiply(1, 0, 1);
                Vec3 way = stone.getDeltaMovement().multiply(1, 0, 1).normalize();
                misses.add(Math.abs(to.cross(way).y));
            }
            misses.sort(null);
            helper.assertTrue(misses.get(0) < 0.3, "One should come down on the player, not " + misses.get(0) + " beside");
            helper.assertTrue(misses.get(1) > 1 && misses.get(2) > 1, "The others should come down beside the player: " + misses);
            Fixtures.leave(player);
        });
    }

    // Drop

    @GameTest(structure = ARENA, maxTicks = 100)
    public void itDropsOnWhoStandsBelow(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Mockmonkey monkey = overhead(helper, player);
        helper.succeedWhen(() -> {
            helper.assertTrue(player.getHealth() < 20, "It should have landed on the player");
            helper.assertValueEqual(player.getHealth(), 7F, "health after the drop");
            helper.assertTrue(monkey.currentAttack() == Mockmonkey.DROP, "That was the drop");
            Fixtures.leave(player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 100)
    public void steppingAwayDodgesTheDrop(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Mockmonkey monkey = overhead(helper, player);
        double[] hanging = {0};
        helper.onEachTick(() -> {
            if (monkey.currentAttack() == Mockmonkey.DROP) {
                hanging[0] = Math.max(hanging[0], 1);
                stand(helper, player, CENTRE.add(3, 0, 0));
            }
            if (hanging[0] == 1 && monkey.onGround() && monkey.getY() < helper.absolutePos(new BlockPos(0, 3, 0)).getY()) {
                helper.assertTrue(monkey.currentAttack() == Mockmonkey.DROP, "It should still be getting up");
                helper.assertValueEqual(player.getHealth(), 20F, "health");
                helper.assertValueEqual(monkey.getHealth(), monkey.getMaxHealth(), "It never takes damage from a fall. Its health");
                done(helper, player);
            }
        });
    }

    // Its claws

    @GameTest(structure = ARENA, maxTicks = 60)
    public void itPouncesOnWhoStandsStillAndStaysDown(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Mockmonkey monkey = monkey(helper, player, perch(helper, 12, 5));
        Poses.attack(monkey, Mockmonkey.POUNCE);
        helper.runAfterDelay(Mockmonkey.POUNCE.windUp() - 1, () -> helper.assertValueEqual(player.getHealth(), 20F, "health during the wind-up"));
        helper.runAfterDelay(Mockmonkey.POUNCE.length() + 2, () -> {
            helper.assertValueEqual(player.getHealth(), 8F, "health after the leap");
            helper.assertTrue(helper.relativeVec(monkey.position()).y < 2.5, "It should be on the ground now");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void steppingAsideDodgesThePounce(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Mockmonkey monkey = monkey(helper, player, perch(helper, 12, 5));
        Poses.attack(monkey, Mockmonkey.POUNCE);
        // At walking speed, from the moment its aim is fixed.
        helper.onEachTick(() -> stand(helper, player, CENTRE.add(Math.clamp(helper.getTick() - 9, 0, 14) * 0.215, 0, 0)));
        helper.runAfterDelay(Mockmonkey.POUNCE.windUp() + Mockmonkey.POUNCE.active() + 2, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health after stepping aside");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void aShieldThrowsItOnItsBack(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        // Looks at it.
        player.snapTo(player.getX(), player.getY(), player.getZ(), 180, 0);
        player.setYHeadRot(180);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
        player.startUsingItem(InteractionHand.MAIN_HAND);
        Mockmonkey monkey = monkey(helper, player, perch(helper, 12, 5));
        helper.onEachTick(() -> Fixtures.tick(player, 1));
        helper.runAfterDelay(8, () -> Poses.attack(monkey, Mockmonkey.POUNCE));
        helper.succeedWhen(() -> {
            helper.assertTrue(monkey.isOpen(), "It should lie on its back");
            helper.assertValueEqual(player.getHealth(), 20F, "health behind the shield");
            Fixtures.leave(player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 40)
    public void itRakesWhoStandsBeforeIt(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Mockmonkey monkey = monkey(helper, player, CENTRE.add(0, 0, -2));
        Poses.attack(monkey, Mockmonkey.RAKE);
        helper.runAfterDelay(Mockmonkey.RAKE.windUp() + 4, () -> {
            helper.assertValueEqual(player.getHealth(), 11F, "health after the claws");
            done(helper, player);
        });
    }

    // The liana

    @GameTest(structure = ARENA, maxTicks = 70)
    public void itSwingsThroughWhoStandsStill(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        canopy(helper);
        Mockmonkey monkey = monkey(helper, player, perch(helper, 12, 5));
        Poses.attack(monkey, Mockmonkey.SWING);
        helper.runAfterDelay(Mockmonkey.SWING.windUp() + 4, () -> helper.assertValueEqual(player.getHealth(), 20F, "health while it is still high up"));
        helper.runAfterDelay(Mockmonkey.SWING.length() + 2, () -> {
            helper.assertValueEqual(player.getHealth(), 9F, "health after its feet");
            Vec3 at = helper.relativeVec(monkey.position());
            helper.assertTrue(at.z > 14 && at.y < 2.5, "It should be on the ground on the other side, not at " + at);
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 70)
    public void steppingAsideDodgesTheSwing(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        canopy(helper);
        Mockmonkey monkey = monkey(helper, player, perch(helper, 12, 5));
        Poses.attack(monkey, Mockmonkey.SWING);
        // At walking speed, from the moment its aim is fixed.
        helper.onEachTick(() -> stand(helper, player, CENTRE.add(Math.clamp(helper.getTick() - 9, 0, 14) * 0.215, 0, 0)));
        helper.runAfterDelay(Mockmonkey.SWING.length(), () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health after stepping aside");
            done(helper, player);
        });
    }

    /** The game otherwise puts a roof over each test, and that would do. */
    @GameTest(structure = ARENA, maxTicks = 60, skyAccess = true)
    public void underTheOpenSkyItCannotSwing(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Vec3 perch = perch(helper, 12, 5);
        Mockmonkey monkey = monkey(helper, player, perch);
        Poses.attack(monkey, Mockmonkey.SWING);
        helper.runAfterDelay(Mockmonkey.SWING.windUp() + 2, () -> {
            helper.assertTrue(monkey.currentAttack() != Mockmonkey.SWING, "There is nothing to hang from");
            helper.assertTrue(helper.relativeVec(monkey.position()).distanceTo(perch) < 0.3, "It should have stayed where it was");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 90)
    public void aBlowKnocksItOffItsLiana(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        canopy(helper);
        Mockmonkey monkey = monkey(helper, player, perch(helper, 12, 5));
        Poses.attack(monkey, Mockmonkey.SWING);
        helper.onEachTick(() -> {
            if (!monkey.isOpen() && monkey.currentAttack() == Mockmonkey.SWING && !monkey.isWindingUp() && monkey.distanceTo(player) < 3.5) {
                monkey.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1);
                helper.assertTrue(monkey.isOpen(), "It should have lost its hold");
            }
        });
        helper.runAfterDelay(Mockmonkey.SWING.windUp() + Mockmonkey.SWING.active(), () -> {
            helper.assertTrue(monkey.isOpen() && helper.relativeVec(monkey.position()).y < 2.5, "It should lie on the ground");
            helper.assertValueEqual(player.getHealth(), 20F, "health");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void aShieldThrowsItOffItsLiana(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        canopy(helper);
        player.snapTo(player.getX(), player.getY(), player.getZ(), 180, 0);
        player.setYHeadRot(180);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
        player.startUsingItem(InteractionHand.MAIN_HAND);
        Mockmonkey monkey = monkey(helper, player, perch(helper, 12, 5));
        helper.onEachTick(() -> Fixtures.tick(player, 1));
        helper.runAfterDelay(8, () -> Poses.attack(monkey, Mockmonkey.SWING));
        helper.succeedWhen(() -> {
            helper.assertTrue(monkey.isOpen(), "It should lie on its back");
            helper.assertValueEqual(player.getHealth(), 20F, "health behind the shield");
            Fixtures.leave(player);
        });
    }

    // Rare ones

    @GameTest(structure = ARENA, maxTicks = 90)
    public void aRareOneThrowsTheArrowsOutOfItsBack(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Mockmonkey monkey = monkey(helper, player, perch(helper, 12, 3));
        monkey.setRare(true);
        helper.assertValueEqual(monkey.arrows(), Mockmonkey.ARROWS, "arrows in its back");
        Poses.attack(monkey, Mockmonkey.BARRAGE);
        helper.onEachTick(() -> {
            player.setHealth(20);
            helper.assertTrue(helper.getEntities(MockmonkeyModule.STONE).stream().allMatch(MonkeyStone::isArrow), "It should throw arrows");
        });
        helper.runAfterDelay(Mockmonkey.BARRAGE.windUp() + Mockmonkey.BARRAGE.active(), () -> {
            helper.assertValueEqual(monkey.arrows(), Mockmonkey.ARROWS - 3, "arrows left");
            Arrow arrow = new Arrow(player.level(), player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            monkey.hurtServer(helper.getLevel(), helper.getLevel().damageSources().arrow(arrow, player), 1);
            helper.assertValueEqual(monkey.arrows(), Mockmonkey.ARROWS - 2, "arrows after another one hit it");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 70)
    public void aRareOneShakesTheGroundAroundIt(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Mockmonkey monkey = monkey(helper, player, perch(helper, 12, 5));
        monkey.setRare(true);
        Poses.attack(monkey, Mockmonkey.SLAM);
        // Two blocks beside the place where it lands, which would be enough against a pounce.
        helper.runAfterDelay(16, () -> stand(helper, player, CENTRE.add(2, 0, 0)));
        helper.runAfterDelay(Mockmonkey.SLAM.windUp() + Mockmonkey.SLAM.active() + 3, () -> {
            helper.assertTrue(Math.abs(player.getHealth() - (20 - 14 * 1.15F)) < 0.01F, "health after the blow: " + player.getHealth());
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void aRareOneThrowsThreeInARow(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Mockmonkey monkey = monkey(helper, player, perch(helper, 12, 3));
        monkey.setRare(true);
        Poses.attack(monkey, Mockmonkey.BARRAGE);
        List<Long> thrown = new ArrayList<>();
        helper.onEachTick(() -> {
            player.setHealth(20);
            if (monkey.currentAttack() == Mockmonkey.BARRAGE && helper.getEntities(MockmonkeyModule.STONE).stream().anyMatch(stone -> stone.tickCount == 1)) {
                thrown.add(helper.getTick());
            }
        });
        helper.runAfterDelay(Mockmonkey.BARRAGE.windUp() + Mockmonkey.BARRAGE.active(), () -> {
            helper.assertValueEqual(thrown.size(), 3, "stones");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void aRareOneStrikesThreeTimes(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Mockmonkey monkey = monkey(helper, player, CENTRE.add(0, 0, -2));
        monkey.setRare(true);
        int[] hits = {0};
        helper.onEachTick(() -> {
            hits[0] += player.getHealth() < 20 ? 1 : 0;
            player.setHealth(20);
            player.damageCooldownTime = 0;
        });
        Poses.attack(monkey, Mockmonkey.FRENZY);
        helper.runAfterDelay(Mockmonkey.FRENZY.windUp() + Mockmonkey.FRENZY.active() + 1, () -> {
            helper.assertValueEqual(hits[0], 3, "blows that hit who stands still");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA)
    public void aRareTroopIsRareAltogether(GameTestHelper helper) {
        floor(helper);
        Mockmonkey first = helper.spawn(MockmonkeyModule.TYPE.entity(), CENTRE);
        first.setBeastLevel(3);
        first.setRare(true);
        Poses.appear(first);
        List<Mockmonkey> troop = helper.getEntities(MockmonkeyModule.TYPE.entity());
        helper.assertTrue(troop.size() == 3 && troop.stream().allMatch(Mockmonkey::isRare), "All three should be rare");
        helper.succeed();
    }

    @GameTest(structure = ARENA, maxTicks = 3000)
    public void onlyARareOneHasTheRareAttacks(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Mockmonkey usual = monkey(helper, player, perch(helper, 8, 6));
        Mockmonkey rare = monkey(helper, player, perch(helper, 16, 6));
        rare.setRare(true);
        Set<Attack> seen = new HashSet<>();
        helper.succeedWhen(() -> {
            player.setHealth(20);
            Attack now = usual.currentAttack();
            helper.assertFalse(now != null && MockmonkeyModule.TYPE.rareAttacks().contains(now), "An ordinary one doesn't know " + now);
            if (rare.currentAttack() != null && MockmonkeyModule.TYPE.rareAttacks().contains(rare.currentAttack())) {
                seen.add(rare.currentAttack());
            }
            helper.assertTrue(seen.size() >= 2, "The rare one used only " + seen);
            Fixtures.leave(player);
        });
    }

    // Copying

    @GameTest(structure = ARENA, maxTicks = 140)
    public void jumpingWhileItWobblesMakesItFall(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Mockmonkey monkey = monkey(helper, player, perch(helper, 12, 5));
        Poses.attack(monkey, Mockmonkey.WOBBLE);
        helper.runAfterDelay(10, () -> jump(player));
        int[] openTicks = {0};
        helper.onEachTick(() -> {
            if (monkey.isOpen()) {
                openTicks[0]++;
                helper.assertTrue(helper.relativeVec(monkey.position()).y < 2.1, "It should lie on the ground");
            } else if (openTicks[0] > 0) {
                helper.assertTrue(Math.abs(openTicks[0] - Mockmonkey.OPEN) <= 1, "Open for " + openTicks[0] + " ticks");
                helper.assertValueEqual(monkey.getHealth(), monkey.getMaxHealth(), "health after the fall");
                done(helper, player);
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void atAnyOtherTimeItLandsAndRages(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Vec3 perch = perch(helper, 12, 5);
        Mockmonkey monkey = monkey(helper, player, perch);
        rest(monkey);
        helper.runAfterDelay(3, () -> jump(player));
        boolean[] jumped = {false};
        helper.onEachTick(() -> {
            helper.assertFalse(monkey.isOpen(), "It should not fall");
            jumped[0] |= monkey.currentAttack() == Mockmonkey.JUMP;
            if (jumped[0] && monkey.currentAttack() == Mockmonkey.RAGE) {
                helper.assertTrue(helper.relativeVec(monkey.position()).distanceTo(perch) < 0.3, "It should land where it was");
                done(helper, player);
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void onlyTheFirstJumpCounts(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Mockmonkey monkey = monkey(helper, player, perch(helper, 12, 5));
        // One attack after the other, so that it copies nothing in between.
        Poses.attack(monkey, Mockmonkey.RAGE);
        helper.runAfterDelay(5, () -> jump(player));
        helper.runAfterDelay(12, () -> Poses.attack(monkey, Mockmonkey.WOBBLE));
        helper.runAfterDelay(20, () -> jump(player));
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(monkey.currentAttack() == Mockmonkey.WOBBLE, "Holding the key should do nothing");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 40)
    public void itSneaksWhenThePlayerSneaks(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Mockmonkey monkey = monkey(helper, player, perch(helper, 12, 5));
        player.setShiftKeyDown(true);
        helper.runAfterDelay(2, () -> helper.assertFalse(monkey.isShiftKeyDown(), "Not at once"));
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(monkey.isShiftKeyDown(), "It should sneak");
            player.setShiftKeyDown(false);
        });
        helper.runAfterDelay(24, () -> {
            helper.assertFalse(monkey.isShiftKeyDown(), "It should stand up again");
            done(helper, player);
        });
    }

    // Hops

    @GameTest(structure = ARENA, maxTicks = 950)
    public void theyHopInTurnsAndWobble(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        for (int i = 6; i <= 18; i++) {
            // One ring round the player, so that no perch hides the player from another.
            perch(helper, i, 6);
            perch(helper, i, 18);
            perch(helper, 6, i);
            perch(helper, 18, i);
        }
        List<Mockmonkey> troop = List.of(monkey(helper, player, perch(helper, 6, 6)), monkey(helper, player, perch(helper, 18, 6)),
                monkey(helper, player, perch(helper, 6, 18)));
        Map<Mockmonkey, Attack> before = new HashMap<>();
        Map<Mockmonkey, Integer> hops = new HashMap<>();
        long[] last = {-1000};
        double[] furthest = {0};
        List<Vec3> starts = troop.stream().map(Mockmonkey::position).toList();
        helper.onEachTick(() -> {
            player.setHealth(20);
            for (Mockmonkey monkey : troop) {
                Attack now = monkey.currentAttack();
                if (now == Mockmonkey.HOP && before.get(monkey) != Mockmonkey.HOP) {
                    helper.assertTrue(helper.getTick() - last[0] >= Mockmonkey.HOP_EVERY, "Only " + (helper.getTick() - last[0]) + " ticks between two hops");
                    last[0] = helper.getTick();
                    hops.merge(monkey, 1, Integer::sum);
                }
                if (before.get(monkey) == Mockmonkey.HOP && now != Mockmonkey.HOP) {
                    helper.assertTrue(now == Mockmonkey.WOBBLE, "It should wobble after a hop");
                    helper.assertTrue(Perches.isPerch(helper.getLevel(), monkey.blockPosition()), "It should land on a perch, not at " + helper.relativePos(monkey.blockPosition()));
                }
                before.put(monkey, now);
                furthest[0] = Math.max(furthest[0], monkey.position().distanceTo(starts.get(troop.indexOf(monkey))));
            }
            // An attack and the turns of the others may come before each hop.
            if (hops.size() == 3 && hops.values().stream().allMatch(count -> count >= 2) && furthest[0] > 2) {
                done(helper, player);
            }
        });
    }

    /** One that retreats, for example, never comes to its hop. */
    @GameTest(structure = ARENA, maxTicks = 500)
    public void oneThatNeverHopsDoesNotStopTheOthers(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        monkey(helper, player, perch(helper, 8, 5)).setNoAi(true);
        Mockmonkey monkey = monkey(helper, player, perch(helper, 14, 5));
        int[] hops = {0};
        boolean[] wasHopping = {false};
        helper.succeedWhen(() -> {
            player.setHealth(20);
            boolean isHopping = monkey.currentAttack() == Mockmonkey.HOP;
            hops[0] += isHopping && !wasHopping[0] ? 1 : 0;
            wasHopping[0] = isHopping;
            helper.assertTrue(hops[0] >= 2, "It hopped " + hops[0] + " times");
            Fixtures.leave(player);
        });
    }

    /** Under the open sky, because swinging would take the time that it needs for the rest. */
    @GameTest(structure = ARENA, maxTicks = 2400, skyAccess = true)
    public void theLastOneHopsAndThrowsWhenItIsWeak(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Mockmonkey monkey = monkey(helper, player, perch(helper, 12, 5));
        monkey.setHealth(monkey.getMaxHealth() * 0.2F);
        Map<Attack, Integer> starts = new HashMap<>();
        Attack[] before = {null};
        helper.succeedWhen(() -> {
            player.setHealth(20);
            Attack now = monkey.currentAttack();
            if (now != before[0] && now != null) {
                starts.merge(now, 1, Integer::sum);
            }
            before[0] = now;
            // It may hop a few times in a row, but nine times out of ten it throws in between.
            int thrown = starts.getOrDefault(Mockmonkey.STONE, 0) + starts.getOrDefault(Mockmonkey.THREE, 0);
            helper.assertTrue(thrown >= 3 && starts.getOrDefault(Mockmonkey.THREE, 0) >= 1 && starts.getOrDefault(Mockmonkey.HOP, 0) >= 3,
                    "It should do both, and throw all three alone: " + thrown + " throws, " + starts.get(Mockmonkey.HOP) + " hops");
            Fixtures.leave(player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void overWaterItFallsIn(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        BlockPos.betweenClosed(7, 0, 0, 17, 0, 10).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        BlockPos.betweenClosed(7, 1, 0, 17, 1, 10).forEach(pos -> helper.setBlock(pos, Blocks.WATER));
        Mockmonkey monkey = monkey(helper, player, perch(helper, 12, 5));
        Poses.attack(monkey, Mockmonkey.WOBBLE);
        helper.runAfterDelay(10, () -> jump(player));
        helper.succeedWhen(() -> {
            helper.assertTrue(monkey.isOpen() && monkey.isInWater(), "It should lie in the water");
            Fixtures.leave(player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 200)
    public void onTheOnlyPerchItHopsOnTheSpot(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Vec3 perch = perch(helper, 12, 5);
        Mockmonkey monkey = monkey(helper, player, perch);
        boolean[] hopped = {false};
        helper.succeedWhen(() -> {
            hopped[0] |= monkey.currentAttack() == Mockmonkey.HOP;
            helper.assertTrue(hopped[0] && monkey.currentAttack() == Mockmonkey.WOBBLE, "It should hop and wobble");
            helper.assertTrue(helper.relativeVec(monkey.position()).distanceTo(perch) < 0.3, "It should stay in its tree");
            Fixtures.leave(player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 200)
    public void withoutTreesTheyHopOnTheGroundAndFallThereToo(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Mockmonkey monkey = monkey(helper, player, new Vec3(12.5, 2, 4.5));
        boolean[] jumped = {false};
        helper.succeedWhen(() -> {
            if (monkey.currentAttack() == Mockmonkey.WOBBLE && !jumped[0]) {
                jumped[0] = true;
                jump(player);
            }
            helper.assertTrue(monkey.isOpen(), "It should have fallen on its back");
            Fixtures.leave(player);
        });
    }

    // The arrow

    @GameTest(structure = ARENA, maxTicks = 120)
    public void theFirstArrowComesBackAndIsNeverLost(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Mockmonkey monkey = monkey(helper, player, perch(helper, 12, 5));
        Arrow arrow = shootAt(player, monkey);
        boolean[] caught = {false};
        helper.onEachTick(() -> {
            caught[0] |= monkey.currentAttack() == Mockmonkey.CATCH;
            if (caught[0] && !arrow.isNoPhysics()) {
                // Out of its way, so that it can still be picked up.
                stand(helper, player, CENTRE.add(5, 0, 0));
            }
            // On the last tick the game may already have cleared the arena.
            helper.assertTrue(helper.getTick() >= 95 || !arrow.isRemoved(), "The arrow is gone");
        });
        helper.runAfterDelay(15, () -> helper.assertTrue(caught[0], "It should have caught the arrow"));
        helper.runAfterDelay(80, () -> {
            helper.assertValueEqual(monkey.getHealth(), monkey.getMaxHealth(), "health after the first arrow");
            helper.assertTrue(arrow.getOwner() == monkey && !arrow.isNoPhysics(), "It should have thrown it");
            helper.assertTrue(arrow.pickup == AbstractArrow.Pickup.ALLOWED, "The arrow is still the player's to pick up");
            shootAt(player, monkey);
        });
        helper.runAfterDelay(95, () -> {
            helper.assertFalse(arrow.isRemoved(), "The arrow is gone at the end");
            helper.assertTrue(monkey.getHealth() < monkey.getMaxHealth(), "The second arrow should hit");
            done(helper, player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void theArrowItThrowsHits(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        shootAt(player, monkey(helper, player, perch(helper, 12, 5)));
        helper.succeedWhen(() -> {
            helper.assertTrue(player.getHealth() < 20, "The player stood still");
            helper.assertTrue(player.getLastDamageSource().getDirectEntity() instanceof Arrow, "It should be the arrow that hit");
            Fixtures.leave(player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 80)
    public void aStrongArrowComesBackWeaker(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        shootAt(player, monkey(helper, player, perch(helper, 12, 5))).setBaseDamage(100);
        helper.succeedWhen(() -> {
            helper.assertTrue(player.getHealth() < 20, "The player stood still");
            helper.assertTrue(player.getHealth() > 14, "It should do no more than an ordinary arrow, not " + (20 - player.getHealth()));
            Fixtures.leave(player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void theArrowFallsWhenTheMonkeyIsGone(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Mockmonkey killed = monkey(helper, player, perch(helper, 8, 5));
        Mockmonkey gone = monkey(helper, player, perch(helper, 16, 5));
        List<Arrow> arrows = List.of(shootAt(player, killed), shootAt(player, gone));
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(arrows.stream().allMatch(Arrow::isNoPhysics), "Both should be holding an arrow");
            killed.kill(helper.getLevel());
            gone.discard();
        });
        helper.runAfterDelay(40, () -> {
            for (Arrow arrow : arrows) {
                helper.assertTrue(arrow.isAlive() && !arrow.isNoPhysics() && helper.relativeVec(arrow.position()).y < 5.5,
                        "The arrow should have fallen");
                helper.assertTrue(arrow.pickup == AbstractArrow.Pickup.ALLOWED, "It is still the player's to pick up");
            }
            done(helper, player);
        });
    }

    // The troop

    @GameTest(structure = ARENA)
    public void threeAppearOnThreePerches(GameTestHelper helper) {
        floor(helper);
        List<Vec3> perches = List.of(perch(helper, 8, 8), perch(helper, 16, 8), perch(helper, 12, 16));
        List<Mockmonkey> troop = troop(helper, 5);
        helper.assertValueEqual(troop.size(), 3, "monkeys");
        for (Vec3 perch : perches) {
            helper.assertTrue(troop.stream().anyMatch(monkey -> helper.relativeVec(monkey.position()).distanceTo(perch) < 0.1), "Nobody sits on " + perch);
        }
        helper.assertTrue(troop.stream().allMatch(monkey -> monkey.beastLevel() == 5), "They should have one level");
        helper.succeed();
    }

    @GameTest(structure = ARENA)
    public void theyOnlyLiveWhereThreePerchesAre(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        BlockPos ground = helper.absolutePos(BlockPos.containing(CENTRE));
        perch(helper, 8, 8);
        perch(helper, 16, 8);
        // Too low, and too far away.
        helper.setBlock(14, 3, 14, Blocks.OAK_LOG);
        perch(helper, 23, 23);
        helper.assertFalse(MockmonkeyModule.TYPE.spawns().fits(helper.getLevel(), ground, player), "Two perches aren't enough");
        perch(helper, 12, 16);
        helper.assertTrue(MockmonkeyModule.TYPE.spawns().fits(helper.getLevel(), ground, player), "Three are");
        done(helper, player);
    }

    @GameTest(structure = ARENA)
    public void onlyTheLastOneHasThePower(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        ItemStack sword = Fixtures.hold(player, Items.IRON_SWORD, true);
        List<Mockmonkey> troop = troop(helper, 3);
        for (int i = 0; i < 2; i++) {
            helper.assertTrue(troop.stream().noneMatch(Mockmonkey::holdsPower), "Nobody holds it yet");
            Fixtures.kill(player, troop.get(i));
            helper.assertFalse(BeastItems.hasBeasts(sword), "Nothing to take yet");
            helper.assertValueEqual(Fixtures.messages(player).size(), i + 1, "explanations");
        }
        Fixtures.kill(player, troop.get(2));
        helper.assertValueEqual(BeastItems.level(player.getMainHandItem(), MockmonkeyModule.TYPE.id()), 3, "level in the sword");
        helper.assertValueEqual(Fixtures.count(helper, ModItems.BEAST_ESSENCE), 0, "essence");
        done(helper, player);
    }

    /** One of them has the power wherever it is. The player learns why the other two gave nothing. */
    @GameTest(structure = ARENA)
    public void farFromItsTroopItSaysWhyItGivesNothing(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Fixtures.hold(player, Items.IRON_SWORD, true);
        List<Mockmonkey> troop = troop(helper, 3);
        for (int i = 0; i < 3; i++) {
            troop.get(i).setNoAi(true);
            troop.get(i).setPos(troop.get(i).position().add(0, 40 * i, 0));
        }
        troop.forEach(monkey -> Fixtures.kill(player, monkey));
        Component reason = Component.translatable("spellbeasts.mockmonkey.not_the_last");
        helper.assertValueEqual(Fixtures.messages(player).stream().filter(reason::equals).count(), 2L, "explanations");
        helper.assertValueEqual(BeastItems.level(player.getMainHandItem(), MockmonkeyModule.TYPE.id()), 3, "level in the sword");
        done(helper, player);
    }

    @GameTest(structure = ARENA)
    public void aTroopLeavesEssenceOnce(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Fixtures.hold(player, Items.IRON_SWORD, false);
        List<Mockmonkey> troop = troop(helper, 3);
        Fixtures.kill(player, troop.get(0));
        Fixtures.kill(player, troop.get(1));
        helper.assertValueEqual(Fixtures.count(helper, ModItems.BEAST_ESSENCE), 0, "essence from the first two");
        Fixtures.kill(player, troop.get(2));
        helper.assertTrue(Fixtures.count(helper, ModItems.BEAST_ESSENCE) >= 4, "The last one should leave it");
        done(helper, player);
    }

    /** Somebody might lead them so far apart that each is the last one where it is. */
    @GameTest(structure = ARENA)
    public void aTroopHasOnePowerHoweverFarApart(GameTestHelper helper) {
        floor(helper);
        List<Mockmonkey> troop = troop(helper, 3);
        List<Mockmonkey> loaded = troop.stream().map(monkey -> reload(helper, monkey)).toList();
        troop.forEach(Mockmonkey::discard);
        // None of them is in the world, so nobody is near.
        helper.assertValueEqual(loaded.stream().filter(Mockmonkey::holdsPower).count(), 1L, "powers");
        helper.succeed();
    }

    @GameTest(structure = ARENA)
    public void thePowerStaysWhenItsMonkeyDespawns(GameTestHelper helper) {
        floor(helper);
        List<Mockmonkey> troop = troop(helper, 3);
        // Whoever has it goes first, and then the next one.
        for (int left = 3; left > 1; left--) {
            troop.stream().filter(Mockmonkey::isAlive).findFirst().orElseThrow().discard();
        }
        helper.assertValueEqual(troop.stream().filter(monkey -> monkey.isAlive() && monkey.holdsPower()).count(), 1L, "powers");
        helper.succeed();
    }

    @GameTest(structure = ARENA)
    public void aBookTakesOnlyTheLastOne(GameTestHelper helper) {
        floor(helper);
        List<Mockmonkey> troop = troop(helper, 2);
        troop.forEach(monkey -> monkey.setHealth(1));
        helper.assertTrue(Poses.catchInBook(troop.get(0)) == null, "There are two more");
        troop.get(1).kill(helper.getLevel());
        troop.get(2).kill(helper.getLevel());
        helper.assertTrue(Poses.catchInBook(troop.get(0)) != null, "Now it is the last one");
        helper.succeed();
    }

    @GameTest(structure = ARENA)
    public void angerOneAndAllCome(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        List<Mockmonkey> troop = troop(helper, 2);
        troop.get(1).setTarget(player);
        helper.assertTrue(troop.stream().allMatch(monkey -> monkey.getTarget() == player), "All three should be after the player");
        done(helper, player);
    }

    @GameTest(structure = ARENA)
    public void theyLeaveCocoaAndMelons(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Fixtures.hold(player, Items.IRON_SWORD, false);
        for (int i = 0; i < 40; i++) {
            Fixtures.kill(player, Fixtures.beast(helper, MockmonkeyModule.TYPE, 1, CENTRE.add(3, 0, 0)));
        }
        int beans = Fixtures.count(helper, Items.COCOA_BEANS);
        int melons = Fixtures.count(helper, Items.MELON_SLICE);
        // On average 20 and 40. Far less likely to fail by chance than once in 10,000 runs.
        helper.assertTrue(beans > 5 && beans < 35, beans + " cocoa beans");
        helper.assertTrue(melons > 18 && melons < 62, melons + " melon slices");
        done(helper, player);
    }

    // The helper

    @GameTest(structure = ARENA, maxTicks = 140)
    public void aHelperPeltsTheTargetAndNobodyElse(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Wolf pet = helper.spawnWithNoFreeWill(EntityTypes.WOLF, new BlockPos(12, 2, 10));
        pet.tame(player);
        Mob husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new BlockPos(12, 2, 8));
        Mockmonkey monkey = MockmonkeyModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        monkey.startHelping(player, 1, 1000);
        // The pet stands between them.
        Vec3 at = helper.absoluteVec(new Vec3(12.5, 2, 14.5));
        monkey.snapTo(at.x, at.y, at.z, 180, 0);
        helper.getLevel().addFreshEntity(monkey);
        player.setLastHurtMob(husk);
        List<Long> throwsAt = new ArrayList<>();
        helper.onEachTick(() -> {
            husk.setHealth(husk.getMaxHealth());
            if (helper.getEntities(MockmonkeyModule.STONE).stream().anyMatch(stone -> stone.tickCount == 1)) {
                throwsAt.add(helper.getTick());
            }
        });
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(throwsAt.size() >= 3, "It threw only " + throwsAt.size() + " times");
            long pause = throwsAt.get(2) - throwsAt.get(1);
            helper.assertTrue(Math.abs(pause - 30) <= 2, "It should throw every 30 ticks, not " + pause);
            helper.assertTrue(husk.getLastHurtByPlayer() == player, "The husk should have been hit in the player's name");
            helper.assertValueEqual(pet.getHealth(), pet.getMaxHealth(), "health of the pet");
            helper.assertValueEqual(player.getHealth(), 20F, "health of its owner");
            done(helper, player);
        });
    }

    // Help

    /** A floor with a player in the middle. */
    private static ServerPlayer arena(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = Fixtures.player(helper, CENTRE);
        player.setOnGround(true);
        return player;
    }

    private static void floor(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, SIZE - 1, 1, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
    }

    /** Hangs one log in the air. Returns where a monkey sits on it. */
    private static Vec3 perch(GameTestHelper helper, int x, int z) {
        helper.setBlock(x, HIGH - 1, z, Blocks.JUNGLE_LOG);
        return new Vec3(x + 0.5, HIGH, z + 0.5);
    }

    /** Leaves high over the player, for a liana to hang from. */
    private static void canopy(GameTestHelper helper) {
        BlockPos.betweenClosed(11, 7, 11, 13, 7, 13).forEach(pos -> helper.setBlock(pos, Blocks.JUNGLE_LEAVES));
    }

    private static void stand(GameTestHelper helper, ServerPlayer player, Vec3 at) {
        Vec3 pos = helper.absoluteVec(at);
        player.snapTo(pos.x, pos.y, pos.z, 0, 0);
    }

    /** One monkey of level III that is after the player. */
    private static Mockmonkey monkey(GameTestHelper helper, ServerPlayer player, Vec3 at) {
        Mockmonkey monkey = helper.spawn(MockmonkeyModule.TYPE.entity(), at);
        monkey.setBeastLevel(3);
        monkey.setTarget(player);
        return monkey;
    }

    /** One on a branch right above the player. */
    private static Mockmonkey overhead(GameTestHelper helper, ServerPlayer player) {
        BlockPos.betweenClosed(10, HIGH, 10, 14, HIGH, 14).forEach(pos -> helper.setBlock(pos, Blocks.JUNGLE_WOOD));
        return monkey(helper, player, CENTRE.add(0.3, HIGH - 1, 0));
    }

    /** Three that have just appeared. */
    private static List<Mockmonkey> troop(GameTestHelper helper, int level) {
        Mockmonkey first = helper.spawn(MockmonkeyModule.TYPE.entity(), CENTRE);
        first.setBeastLevel(level);
        Poses.appear(first);
        return new ArrayList<>(helper.getEntities(MockmonkeyModule.TYPE.entity()));
    }

    private static Mockmonkey reload(GameTestHelper helper, Mockmonkey monkey) {
        TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        monkey.saveWithoutId(saved);
        Mockmonkey loaded = MockmonkeyModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.LOAD);
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved.buildResult()));
        return loaded;
    }

    /** What the server sees of a jump: the key goes down, and then the player is off the ground. */
    private static void jump(ServerPlayer player) {
        player.connection.handlePlayerInput(new ServerboundPlayerInputPacket(new Input(false, false, false, false, true, false, false)));
        player.setOnGround(false);
        // Down again soon.
        Later.run(3, () -> player.setOnGround(true));
    }

    /** Keeps it from attacking and hopping for 10 ticks. */
    private static void rest(Mockmonkey monkey) {
        Poses.attack(monkey, Mockmonkey.RAGE);
        Poses.idle(monkey);
    }

    /** Shoots an arrow that flies straight at the monkey, whose hands are free. */
    private static Arrow shootAt(ServerPlayer player, Mockmonkey monkey) {
        rest(monkey);
        Arrow arrow = new Arrow(player.level(), player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
        Vec3 way = monkey.getBoundingBox().getCenter().subtract(arrow.position());
        arrow.shoot(way.x, way.y, way.z, 2.5F, 0);
        player.level().addFreshEntity(arrow);
        return arrow;
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        Fixtures.leave(player);
        helper.succeed();
    }
}
