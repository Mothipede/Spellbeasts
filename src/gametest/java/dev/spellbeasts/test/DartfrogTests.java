package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.dartfrog.Dart;
import dev.spellbeasts.beast.dartfrog.Dartfrog;
import dev.spellbeasts.beast.dartfrog.DartfrogModule;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The Dartfrog's fight. Unless a test says otherwise it looks along positive z and has no will of its own. */
public final class DartfrogTests {
    private static final Attack DARTS = DartfrogModule.TYPE.attacks().get(0);
    private static final Attack LEAP = DartfrogModule.TYPE.attacks().get(1);
    private static final Attack LASH = DartfrogModule.TYPE.attacks().get(2);
    private static final Attack BARRAGE = DartfrogModule.TYPE.attacks().get(3);
    private static final Attack CLAWS = DartfrogModule.TYPE.attacks().get(4);
    private static final Attack SPINES = DartfrogModule.TYPE.attacks().get(5);

    /** Leaves room ahead of it. */
    private static final Vec3 START = new Vec3(4, 2, 1);

    // The trick

    @GameTest(maxTicks = 120)
    public void aHitFromTheFrontBurstsTheSwollenThroat(GameTestHelper helper) {
        Dartfrog frog = frog(helper, START);
        ServerPlayer player = Fixtures.player(helper, START.add(0, 0, 2));
        Poses.attack(frog, BARRAGE);
        helper.runAfterDelay(4, () -> {
            hit(player, frog, 1);
            helper.assertFalse(frog.isOpen(), "The throat isn't full yet");
        });
        helper.runAfterDelay(25, () -> {
            hit(player, frog, 1);
            helper.assertTrue(frog.isOpen(), "It should be open");
        });
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(frog.isOpen(), "It should still be open");
            assertLost(helper, player, 0);
        });
        helper.runAfterDelay(100, () -> {
            helper.assertFalse(frog.isOpen(), "It should be up again");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void aHitFromBehindOrInAnotherAttackDoesNot(GameTestHelper helper) {
        Dartfrog frog = frog(helper, MIDDLE);
        ServerPlayer behind = Fixtures.player(helper, MIDDLE.add(0, 0, -2));
        Poses.attack(frog, BARRAGE);
        helper.runAfterDelay(20, () -> {
            hit(behind, frog, 1);
            helper.assertFalse(frog.isOpen(), "The throat isn't on its back");
            Poses.attack(frog, DARTS);
        });
        helper.runAfterDelay(32, () -> {
            behind.setPos(helper.absoluteVec(MIDDLE.add(1, 0, 1)));
            hit(behind, frog, 1);
            helper.assertFalse(frog.isOpen(), "Only the great spray fills its throat");
            Fixtures.leave(behind);
            helper.succeed();
        });
    }

    // Attacks

    @GameTest(maxTicks = 80)
    public void dartsGoThroughEveryoneAndThroughShields(GameTestHelper helper) {
        Dartfrog frog = frog(helper, START);
        ServerPlayer first = Fixtures.player(helper, START.add(0, 0, 3));
        ServerPlayer second = Fixtures.player(helper, START.add(0, 0, 5.5));
        first.setYRot(180);
        first.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
        first.startUsingItem(InteractionHand.MAIN_HAND);
        Poses.attack(frog, DARTS);
        helper.onEachTick(() -> {
            if (first.isUsingItem()) {
                Fixtures.tick(first, 1);
            }
        });
        helper.runAfterDelay(DARTS.windUp() - 1, () -> {
            helper.assertTrue(first.isBlocking(), "The shield should be up");
            assertLost(helper, first, 0);
        });
        helper.runAfterDelay(DARTS.windUp() + 8, () -> {
            helper.assertTrue(first.getHealth() < 12.1F, "The shield stopped it: " + first.getHealth());
            helper.assertTrue(second.getHealth() < 12.1F, "It should fly on: " + second.getHealth());
            helper.assertTrue(second.hasEffect(MobEffects.POISON), "It should be poisoned");
            Fixtures.leave(first);
            Fixtures.leave(second);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void aWallStopsTheDarts(GameTestHelper helper) {
        Dartfrog frog = frog(helper, START);
        ServerPlayer player = Fixtures.player(helper, START.add(0, 0, 5));
        for (int x = 2; x < 6; x++) {
            helper.setBlock(x, 2, 4, Blocks.STONE);
            helper.setBlock(x, 3, 4, Blocks.STONE);
        }
        Poses.attack(frog, DARTS);
        helper.runAfterDelay(DARTS.length(), () -> {
            assertLost(helper, player, 0);
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(Dart.class, helper.getBounds()).isEmpty(), "A dart was left");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void walkingOffDodgesTheLeapAndStandingStillDoesNot(GameTestHelper helper) {
        Dartfrog frog = frog(helper, START);
        ServerPlayer still = Fixtures.player(helper, START.add(0, 0, 5));
        ServerPlayer walker = Fixtures.player(helper, START.add(-0.5, 0, 5));
        frog.setTarget(still);
        Poses.attack(frog, LEAP);
        int[] ticks = {0};
        helper.onEachTick(() -> {
            if (++ticks[0] > LEAP.windUp() - 6 && ticks[0] < LEAP.windUp() + 10) {
                walker.setPos(walker.position().add(-4.3 / 20, 0, 0));
            }
        });
        helper.runAfterDelay(LEAP.length(), () -> {
            helper.assertTrue(still.getHealth() < 9.1F, "It should have landed there: " + still.getHealth());
            assertLost(helper, walker, 0);
            Fixtures.leave(still);
            Fixtures.leave(walker);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void theLashHitsInFrontAndThenItSpringsBack(GameTestHelper helper) {
        Vec3 at = new Vec3(4, 2, 5);
        Dartfrog frog = frog(helper, at);
        ServerPlayer front = Fixtures.player(helper, at.add(0, 0, 2));
        ServerPlayer behind = Fixtures.player(helper, at.add(2, 0, -1.5));
        Poses.attack(frog, LASH);
        helper.runAfterDelay(LASH.windUp() - 1, () -> assertLost(helper, front, 0));
        helper.runAfterDelay(LASH.windUp() + 3, () -> {
            assertLost(helper, front, 9);
            assertLost(helper, behind, 0);
        });
        helper.runAfterDelay(LASH.length(), () -> {
            double back = helper.absoluteVec(at).z - frog.position().z;
            helper.assertTrue(back > 2.5 && back < 6, "It sprang " + back + " blocks");
            Fixtures.leave(front);
            Fixtures.leave(behind);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void theSprayHitsWhoStandsButNotWhoJumps(GameTestHelper helper) {
        Dartfrog frog = frog(helper, START);
        ServerPlayer stands = Fixtures.player(helper, START.add(-0.5, 0, 3));
        ServerPlayer jumps = Fixtures.player(helper, START.add(1, 0, 3).add(0, 1.1, 0));
        jumps.setNoGravity(true);
        Poses.attack(frog, BARRAGE);
        helper.runAfterDelay(BARRAGE.windUp() - 1, () -> assertLost(helper, stands, 0));
        helper.runAfterDelay(BARRAGE.windUp() + BARRAGE.active() + 5, () -> {
            helper.assertTrue(stands.getHealth() < 10.1F, "It should be hit: " + stands.getHealth());
            assertLost(helper, jumps, 0);
            Fixtures.leave(stands);
            Fixtures.leave(jumps);
            helper.succeed();
        });
    }

    @GameTest
    public void poisonDoesNothingToIt(GameTestHelper helper) {
        Dartfrog frog = frog(helper, MIDDLE);
        frog.addEffect(new MobEffectInstance(MobEffects.POISON, 100));
        helper.assertFalse(frog.hasEffect(MobEffects.POISON), "It is poison itself");
        helper.succeed();
    }

    // The rare one

    @GameTest(maxTicks = 60)
    public void theClawsHitTwice(GameTestHelper helper) {
        Dartfrog frog = frog(helper, START);
        frog.setRare(true);
        ServerPlayer player = Fixtures.player(helper, START.add(0, 0, 2));
        float each = 9 * 1.15F;
        Poses.attack(frog, CLAWS);
        helper.runAfterDelay(CLAWS.windUp() + 3, () -> {
            assertLost(helper, player, each);
            // Or the second would kill.
            player.setHealth(player.getMaxHealth());
        });
        helper.runAfterDelay(CLAWS.windUp() + 14, () -> {
            assertLost(helper, player, each);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void theBonesFlyOutAllRound(GameTestHelper helper) {
        Dartfrog frog = frog(helper, MIDDLE);
        frog.setRare(true);
        ServerPlayer front = Fixtures.player(helper, MIDDLE.add(0, 0, 2));
        ServerPlayer behind = Fixtures.player(helper, MIDDLE.add(0, 0, -2));
        Poses.attack(frog, SPINES);
        helper.runAfterDelay(SPINES.windUp() - 1, () -> assertLost(helper, front, 0));
        helper.runAfterDelay(SPINES.windUp() + 6, () -> {
            assertLost(helper, front, 9 * 1.15F);
            assertLost(helper, behind, 9 * 1.15F);
            Fixtures.leave(front);
            Fixtures.leave(behind);
            helper.succeed();
        });
    }

    // Its own choice

    @GameTest(maxTicks = 2400, skyAccess = true)
    public void anOrdinaryOneUsesItsFourAttacks(GameTestHelper helper) {
        watch(helper, false, Set.of(DARTS, LEAP, LASH, BARRAGE));
    }

    @GameTest(maxTicks = 3600, skyAccess = true)
    public void aRareOneUsesAllSix(GameTestHelper helper) {
        watch(helper, true, Set.copyOf(DartfrogModule.TYPE.attacks()));
    }

    /** The answer to the great spray is to jump or to burst it, and nobody here does that. The log has its numbers. */
    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void itHitsWhoOnlyRunsAbout(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, DartfrogModule.TYPE);
        rates.measure(() -> rates.assertFair("darts", "leap"));
    }

    /** Lets it fight someone who can't die and changes places, until it has used all of these and nothing else. */
    private static void watch(GameTestHelper helper, boolean rare, Set<Attack> expected) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(6, 2, 6));
        BeastEntity frog = helper.spawn(DartfrogModule.TYPE.entity(), new Vec3(1.5, 2, 1.5));
        frog.setBeastLevel(3);
        frog.setRare(rare);
        frog.setTarget(player);
        Set<Attack> seen = new HashSet<>();
        int[] ticks = {0};
        helper.onEachTick(() -> {
            player.setHealth(player.getMaxHealth());
            if (++ticks[0] % 100 == 0) {
                // The corner farthest from it, or the middle.
                Vec3 at = helper.relativeVec(frog.position());
                Vec3 to = ticks[0] % 200 == 0 ? MIDDLE : new Vec3(at.x > 4 ? 1 : 7, 2, at.z > 4 ? 1 : 7);
                player.setPos(helper.absoluteVec(to));
                player.setDeltaMovement(Vec3.ZERO);
            }
            if (frog.currentAttack() != null) {
                seen.add(frog.currentAttack());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(expected.containsAll(seen), "It should not have " + seen);
            helper.assertTrue(seen.size() == expected.size(), "It only used " + seen);
            frog.discard();
            Fixtures.leave(player);
        });
    }

    // Helpers

    private static Dartfrog frog(GameTestHelper helper, Vec3 at) {
        Fixtures.floor(helper);
        // Without goals it carries out what it is told, and nothing else.
        Dartfrog frog = new Dartfrog(DartfrogModule.TYPE.entity(), helper.getLevel()) {
            @Override
            protected void registerGoals() {
            }
        };
        frog.setBeastLevel(3);
        frog.snapTo(helper.absoluteVec(at), 0, 0);
        frog.setYHeadRot(0);
        frog.setYBodyRot(0);
        helper.getLevel().addFreshEntity(frog);
        return frog;
    }

    private static void hit(ServerPlayer player, LivingEntity frog, float damage) {
        frog.hurtServer(player.level(), player.damageSources().playerAttack(player), damage);
    }

    private static void assertLost(GameTestHelper helper, LivingEntity victim, float health) {
        float lost = victim.getMaxHealth() - victim.getHealth();
        helper.assertTrue(Math.abs(lost - health) < 0.1F, "Lost " + lost + " instead of " + health);
    }
}
