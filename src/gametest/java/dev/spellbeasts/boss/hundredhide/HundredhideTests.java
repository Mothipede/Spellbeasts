package dev.spellbeasts.boss.hundredhide;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.boss.ArenaLecternBlockEntity;
import dev.spellbeasts.boss.BossTests;
import dev.spellbeasts.boss.BossType;
import dev.spellbeasts.boss.Legs;
import dev.spellbeasts.boss.fatherfathom.FatherFathomModule;
import dev.spellbeasts.boss.grandmothershell.GrandmotherShellModule;
import dev.spellbeasts.boss.longthunder.LongThunderModule;
import dev.spellbeasts.boss.nineswords.NineSwordsModule;
import dev.spellbeasts.boss.oldcinder.OldCinderModule;
import dev.spellbeasts.boss.quietone.TheQuietOneModule;
import dev.spellbeasts.boss.slowwinter.SlowWinterModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Hundredhide's keys, the trick of each of its shapes, the way out of its attacks, and what it leaves. */
public final class HundredhideTests {
    // The keys

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 700)
    public void fourGlowingKeysWakeIt(GameTestHelper helper) {
        ArenaLecternBlockEntity lectern = BossTests.arena(helper, HundredhideModule.TYPE);
        ServerPlayer player = BossTests.playerIn(helper, lectern);
        // Not the first four, because any will do.
        List<BossType<?>> elders = List.of(NineSwordsModule.TYPE, TheQuietOneModule.TYPE, FatherFathomModule.TYPE, SlowWinterModule.TYPE);
        for (int i = 0; i < 4; i++) {
            BlockPos stand = lectern.getBlockPos().relative(Direction.from2DDataValue(i));
            BossType<?> elder = elders.get(i);
            use(player, stand, new ItemStack(elder.key()));
            helper.assertFalse(isFilled(player, stand), "A key that doesn't glow stays out");
            use(player, stand, new ItemStack(Items.STICK));
            helper.assertFalse(isFilled(player, stand), "Nothing else goes in");
            if (i > 0) {
                use(player, stand, BossTests.glowingKey(elders.get(i - 1)));
                helper.assertFalse(isFilled(player, stand), "The same key twice stays out");
            }
            helper.assertTrue(lectern.boss() == null, "It sleeps until all four are there");
            ItemStack key = BossTests.glowingKey(elder);
            use(player, stand, key);
            helper.assertTrue(isFilled(player, stand) && key.isEmpty(), "The key goes into the stand");
        }
        helper.assertTrue(lectern.boss() != null, "All four wake it");
        assertStands(player, lectern, true, "The keys stay while it is awake");
        BlockPos stand = lectern.getBlockPos().north();
        helper.startSequence()
                .thenExecute(() -> player.snapTo(lectern.arena().standAt(0, 1, HundredhideArena.RADIUS + 1).add(0, 5, 0)))
                .thenWaitUntil(() -> helper.assertTrue(lectern.boss() == null, "It sleeps again when nobody is left"))
                .thenExecute(() -> {
                    player.snapTo(lectern.arena().standAt(0, 1, 3));
                    assertStands(player, lectern, true, "The keys stay for the next try");
                    use(player, stand, ItemStack.EMPTY);
                    helper.assertTrue(lectern.boss() != null, "Touching a stand wakes it again");
                    BossTests.leave(player, lectern);
                })
                .thenSucceed();
    }

    /** With a cold sword that has never held a beast. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void theWeaponThatKillsItHoldsEveryBeast(GameTestHelper helper) {
        ArenaLecternBlockEntity lectern = BossTests.arena(helper, HundredhideModule.TYPE);
        ServerPlayer player = BossTests.playerIn(helper, lectern);
        List<BossType<?>> elders = List.of(OldCinderModule.TYPE, GrandmotherShellModule.TYPE, TheQuietOneModule.TYPE, LongThunderModule.TYPE);
        for (int i = 0; i < 4; i++) {
            use(player, lectern.getBlockPos().relative(Direction.from2DDataValue(i)), BossTests.glowingKey(elders.get(i)));
        }
        Hundredhide boss = (Hundredhide) lectern.boss();
        ItemStack sword = Fixtures.hold(player, Items.IRON_SWORD, false);
        var sequence = helper.startSequence();
        for (int phase = 1; phase <= 3; phase++) {
            sequence.thenIdle(BossTests.WAKING).thenExecute(() -> {
                boss.damageCooldownTime = 0;
                BossTests.hit(boss, player, 100000);
            });
        }
        sequence.thenExecute(() -> {
            helper.assertTrue(boss.isDeadOrDying(), "Three phases");
            helper.assertTrue(BeastItems.isOpenToEveryBeast(sword), "The sword has every hide");
            helper.assertValueEqual(BeastItems.capacity(sword), BeastTypes.all().size(), "places in the sword");
            helper.assertValueEqual(Fixtures.count(helper, ModItems.BEAST_ESSENCE), 32, "essence");
            assertStands(player, lectern, false, "The keys are used up");
            BossTests.leave(player, lectern);
        }).thenSucceed();
    }

    private static void use(ServerPlayer player, BlockPos stand, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItemOn(player, player.level(), stack, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(stand), Direction.UP, stand, false));
    }

    private static boolean isFilled(ServerPlayer player, BlockPos stand) {
        BlockState state = player.level().getBlockState(stand);
        return state.is(HundredhideModule.KEY_STAND) && state.getValue(KeyStandBlock.KEY) > 0;
    }

    private static void assertStands(ServerPlayer player, ArenaLecternBlockEntity lectern, boolean filled, String message) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (isFilled(player, lectern.getBlockPos().relative(side)) != filled) {
                throw new AssertionError(message);
            }
        }
    }

    // The wolf

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void inkStopsTheLeapingWolf(GameTestHelper helper) {
        lureIntoInk(helper, Hundredhide.FOLD_LEAP);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void inkStopsTheRunningWolf(GameTestHelper helper) {
        lureIntoInk(helper, Hundredhide.RUN_THROUGH);
    }

    private static void lureIntoInk(GameTestHelper helper, Attack attack) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.attack(attack, 8, 1, 8, 8))
                .thenIdle(attack.windUp())
                .thenExecute(() -> helper.assertFalse(fight.boss.isOpen(), "Not before it is in the ink"))
                .thenIdle(attack.active() + 2)
                .thenExecute(() -> {
                    helper.assertTrue(fight.boss.isOpen(), "The ink soaks it");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void aSplashSoaksOnlyTheWolf(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        PotionContents water = new PotionContents(Potions.WATER);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.setNoAi(true);
                    fight.boss.turnInto(Hundredhide.Shape.TORTOISE);
                    fight.boss.onSplash(water);
                    helper.assertFalse(fight.boss.isOpen(), "Water runs off the shell");
                    fight.boss.turnInto(Hundredhide.Shape.WOLF);
                    fight.boss.onSplash(water);
                    helper.assertTrue(fight.boss.isOpen(), "It soaks the wolf");
                    fight.leave();
                })
                .thenSucceed();
    }

    /** Somebody who only keeps running is where it comes down. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void theLeapHitsWhoeverRunsStraightOn(GameTestHelper helper) {
        leapAtRunner(helper, false);
    }

    /** Nobody aims in the last ticks before the leap, so there is time to turn round. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void theLeapMissesWhoeverTurnsRound(GameTestHelper helper) {
        leapAtRunner(helper, true);
    }

    private static void leapAtRunner(GameTestHelper helper, boolean turnsRound) {
        Fight fight = new Fight(helper);
        Vec3[] goal = new Vec3[1];
        helper.onEachTick(() -> {
            if (goal[0] != null) {
                fight.legs.walkTo(goal[0], 0, false);
            }
        });
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.attack(Hundredhide.FOLD_LEAP, 0, -9, -6, -3);
                    goal[0] = fight.at(12, -3);
                })
                .thenIdle(Hundredhide.FOLD_LEAP.windUp() - 4)
                .thenExecute(() -> goal[0] = fight.at(turnsRound ? -12 : 12, -3))
                .thenIdle(Hundredhide.FOLD_LEAP.active() + 6)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.lost(), turnsRound ? 0F : Hundredhide.FOLD_LEAP.damage(), "damage of the leap");
                    fight.leave();
                })
                .thenSucceed();
    }

    // The tortoise

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void blowsToTheBellyThrowItOnItsBack(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.turnInto(Hundredhide.Shape.TORTOISE);
                    fight.attack(Hundredhide.PAGE_STAMP, 0, -9, 0, -6);
                })
                .thenIdle(5)
                .thenExecute(() -> helper.assertValueEqual(fight.lossFrom(10), 2F, "damage before it shows its belly"))
                .thenIdle(12)
                .thenExecute(() -> {
                    fight.player.snapTo(fight.at(0, -12));
                    helper.assertValueEqual(fight.lossFrom(10), 2F, "damage from behind");
                    fight.player.snapTo(fight.at(0, -6));
                    helper.assertValueEqual(fight.lossFrom(7), 7F, "damage to the belly");
                    helper.assertFalse(fight.boss.isOpen(), "One blow isn't enough");
                    fight.lossFrom(7);
                    helper.assertTrue(fight.boss.isOpen(), "Two are");
                    helper.assertValueEqual(fight.lossFrom(10), 15F, "damage while open, right after a blow");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void tornPagesHitOnTheStrip(GameTestHelper helper) {
        tornPages(helper, 0, -4, 0, -4, Hundredhide.TORN_PAGES.damage());
    }

    /** Into the gap for the first strips, and back for the second ones. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void tornPagesMissWhoeverStepsAsideAndBack(GameTestHelper helper) {
        tornPages(helper, 3.06, -4.61, 0, -4, 0);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void tornPagesHitWhoeverStaysInTheGap(GameTestHelper helper) {
        tornPages(helper, 3.06, -4.61, 3.06, -4.61, Hundredhide.TORN_PAGES.damage());
    }

    private static void tornPages(GameTestHelper helper, double x, double z, double thenX, double thenZ, float damage) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.turnInto(Hundredhide.Shape.TORTOISE);
                    fight.attack(Hundredhide.TORN_PAGES, 0, -12, 0, -4);
                })
                .thenIdle(Hundredhide.TORN_PAGES.windUp() - 5)
                .thenExecute(() -> fight.player.snapTo(fight.at(x, z)))
                .thenIdle(8)
                .thenExecute(() -> fight.player.snapTo(fight.at(thenX, thenZ)))
                .thenIdle(16)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.lost(), damage, "damage of the strips");
                    fight.leave();
                })
                .thenSucceed();
    }

    // The heron

    /** The quill of the fan that was meant for the player is the one that saves them. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void aQuillInTheRingCatchesTheBolt(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.turnInto(Hundredhide.Shape.HERON);
                    fight.attack(Hundredhide.QUILL_FAN, 0, -11, 0, -4);
                })
                .thenIdle(Hundredhide.QUILL_FAN.windUp() + 12)
                .thenExecute(() -> {
                    helper.assertValueEqual(helper.getLevel().getEntitiesOfClass(Quill.class, AABB.of(fight.lectern.arena().bounds()),
                            Quill::isStuck).size(), 3, "quills in the floor");
                    helper.assertValueEqual(fight.lost(), Hundredhide.QUILL_FAN.damage(), "damage of the quill in the middle");
                    fight.player.setHealth(fight.player.getMaxHealth());
                    Poses.idle(fight.boss);
                    Poses.attack(fight.boss, Hundredhide.INK_BOLT);
                })
                .thenIdle(Hundredhide.INK_BOLT.windUp() + 2)
                .thenExecute(() -> {
                    helper.assertTrue(fight.boss.isOpen(), "The bolt runs back through the quill");
                    helper.assertValueEqual(fight.lost(), 0F, "damage of a caught bolt");
                    fight.leave();
                })
                .thenSucceed();
    }

    /** Every place is on exactly one of the two sets of bands, so standing still never works and changing over once does. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void linedPaperCoversEveryPlaceOnce(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.turnInto(Hundredhide.Shape.HERON);
                    fight.attack(Hundredhide.LINED_PAPER, 0, -9, 5, 3);
                })
                .thenIdle(Hundredhide.LINED_PAPER.windUp() + Hundredhide.LINED_PAPER.active() + 2)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.lost(), Hundredhide.LINED_PAPER.damage(), "damage of both sets together");
                    fight.leave();
                })
                .thenSucceed();
    }

    // The shapes

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 500)
    public void changesItsShapeAfterItsTrickWorked(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.onEachTick(() -> fight.player.setHealth(fight.player.getMaxHealth()));
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    helper.assertTrue(fight.boss.shape() == Hundredhide.Shape.WOLF, "It wakes as the wolf");
                    fight.boss.onSplash(new PotionContents(Potions.WATER));
                    helper.assertTrue(fight.boss.isOpen(), "Soaked");
                })
                .thenWaitUntil(() -> helper.assertTrue(fight.boss.currentAttack() == Hundredhide.FOLD, "It folds itself"))
                .thenWaitUntil(() -> helper.assertTrue(fight.boss.shape() == Hundredhide.Shape.TORTOISE, "Into the tortoise"))
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.boss.getBbWidth(), Hundredhide.Shape.TORTOISE.width, "width");
                    fight.leave();
                })
                .thenSucceed();
    }

    /** One player and Hundredhide, awake. */
    private static final class Fight {
        private final ArenaLecternBlockEntity lectern;
        private final ServerPlayer player;
        private final Hundredhide boss;
        private final Legs legs;

        private Fight(GameTestHelper helper) {
            lectern = BossTests.arena(helper, HundredhideModule.TYPE);
            player = BossTests.playerIn(helper, lectern);
            boss = BossTests.wake(lectern, player);
            legs = new Legs(player);
        }

        /** A place on the floor, seen from the middle, with the door at plus z. */
        private Vec3 at(double x, double z) {
            return lectern.arena().standAt(0, 1, 0).add(x, 0, z);
        }

        /** Starts an attack from the first place on a player at the second. */
        private void attack(Attack attack, double x, double z, double playerX, double playerZ) {
            Vec3 from = at(x, z);
            boss.snapTo(from.x, from.y, from.z, 0, 0);
            boss.yBodyRot = 0;
            player.snapTo(at(playerX, playerZ));
            boss.setTarget(player);
            Poses.attack(boss, attack);
        }

        /** Without the pause that the game makes between two blows. */
        private float lossFrom(float damage) {
            float before = boss.getHealth();
            boss.damageCooldownTime = 0;
            BossTests.hit(boss, player, damage);
            return before - boss.getHealth();
        }

        private float lost() {
            return player.getMaxHealth() - player.getHealth();
        }

        private void leave() {
            BossTests.leave(player, lectern);
        }
    }
}
