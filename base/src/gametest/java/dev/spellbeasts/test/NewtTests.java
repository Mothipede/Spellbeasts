package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.newt.Newt;
import dev.spellbeasts.beast.newt.NewtModule;
import dev.spellbeasts.beast.newt.NewtTail;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The Stitchnewt's fight. Unless a test says otherwise it looks along positive z and has no will of its own. */
public final class NewtTests {
    private static final Attack SNAP = NewtModule.TYPE.attacks().get(0);
    private static final Attack SWEEP = NewtModule.TYPE.attacks().get(1);
    private static final Attack SLIDE = NewtModule.TYPE.attacks().get(2);
    private static final Attack ARCH = NewtModule.TYPE.attacks().get(3);
    private static final Attack FLAIL = NewtModule.TYPE.attacks().get(4);
    private static final Attack CAST = NewtModule.TYPE.attacks().get(5);
    private static final int WITHOUT_TAIL = 320;

    /** Leaves room ahead of it. */
    private static final Vec3 START = new Vec3(4, 2, 1);

    // The tail

    @GameTest(maxTicks = 100)
    public void twoBlowsFromBehindTakeTheTailOff(GameTestHelper helper) {
        Newt newt = newt(helper, MIDDLE);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, -2));
        hit(player, newt, 7);
        helper.assertTrue(newt.hasTail() && !newt.isOpen(), "One blow isn't enough");
        helper.runAfterDelay(15, () -> {
            hit(player, newt, 7);
            helper.assertFalse(newt.hasTail(), "The second blow should take it off");
            helper.assertTrue(newt.isOpen(), "It should be open");
            helper.assertValueEqual(tails(helper).size(), 1, "tails on the ground");
        });
        helper.runAfterDelay(15 + 58, () -> helper.assertTrue(newt.isOpen(), "60 ticks open"));
        helper.runAfterDelay(15 + 63, () -> {
            helper.assertFalse(newt.isOpen(), "It should be up again");
            done(helper, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void blowsFromTheFrontLeaveTheTailOn(GameTestHelper helper) {
        Newt newt = newt(helper, MIDDLE);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0.5, 0, 2));
        for (int i = 0; i < 3; i++) {
            helper.runAfterDelay(1 + 12 * i, () -> hit(player, newt, 12));
        }
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(newt.getHealth() < newt.getMaxHealth() - 30, "The blows should have landed");
            helper.assertTrue(newt.hasTail() && !newt.isOpen(), "Nobody touched its tail");
            done(helper, player);
        });
    }

    @GameTest
    public void anArrowFromBehindCountsToo(GameTestHelper helper) {
        Newt newt = newt(helper, MIDDLE);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, -3));
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), null);
        arrow.setPos(newt.position().add(0, 0.5, -1.5));
        newt.hurtServer(helper.getLevel(), player.damageSources().arrow(arrow, player), 12);
        helper.assertFalse(newt.hasTail(), "The arrow should take it off");
        done(helper, player);
    }

    @GameTest(maxTicks = 420)
    public void itHealsOnlyWithItsTailAndGrowsItBack(GameTestHelper helper) {
        Newt newt = newt(helper, MIDDLE);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, -2));
        newt.setHealth(50);
        // Three times 1 %.
        float expected = newt.getMaxHealth() * 0.03F;
        helper.runAfterDelay(61, () -> {
            float healed = newt.getHealth() - 50;
            helper.assertTrue(Math.abs(healed - expected) < 0.3, "It healed " + healed);
            hit(player, newt, 12);
            helper.assertFalse(newt.hasTail(), "The tail should be off");
            newt.setHealth(50);
        });
        helper.runAfterDelay(61 + WITHOUT_TAIL - 10, () -> {
            helper.assertValueEqual(newt.getHealth(), 50F, "health without a tail");
            helper.assertTrue(newt.tail() > 0.5 && !newt.hasTail(), "One should see it grow");
        });
        helper.runAfterDelay(61 + WITHOUT_TAIL + 25, () -> {
            helper.assertTrue(newt.hasTail(), "It should be back");
            helper.assertTrue(newt.getHealth() > 50, "It should heal again");
            done(helper, player);
        });
    }

    // Its attacks

    @GameTest(maxTicks = 60)
    public void theSnapBitesWhoIsInFront(GameTestHelper helper) {
        ServerPlayer near = Fixtures.player(helper, MIDDLE.add(0, 0, 2));
        ServerPlayer beside = Fixtures.player(helper, MIDDLE.add(2.2, 0, 0));
        attack(helper, newt(helper, MIDDLE), SNAP, () -> {
            assertLost(helper, near, 10);
            assertLost(helper, beside, 0);
            done(helper, near, beside);
        });
    }

    @GameTest(maxTicks = 80)
    public void itBreathesPoisonAtWhoIsInFront(GameTestHelper helper) {
        Attack breath = NewtModule.TYPE.attacks().getLast();
        ServerPlayer front = Fixtures.player(helper, MIDDLE.add(0, 0, 3));
        ServerPlayer behind = Fixtures.player(helper, MIDDLE.add(0, 0, -2));
        attack(helper, newt(helper, MIDDLE), breath, () -> {
            helper.assertTrue(front.getHealth() < 20 && front.hasEffect(MobEffects.POISON), "It should be hurt and poisoned");
            assertLost(helper, behind, 0);
            done(helper, front, behind);
        });
    }

    @GameTest(maxTicks = 60)
    public void theSweepGoesAllRound(GameTestHelper helper) {
        ServerPlayer behind = Fixtures.player(helper, MIDDLE.add(0, 0, -3));
        ServerPlayer front = Fixtures.player(helper, MIDDLE.add(1, 0, 2));
        ServerPlayer away = Fixtures.player(helper, MIDDLE.add(-3, 0, 3));
        attack(helper, newt(helper, MIDDLE), SWEEP, () -> {
            assertLost(helper, behind, 11);
            assertLost(helper, front, 11);
            assertLost(helper, away, 0);
            done(helper, behind, front, away);
        });
    }

    @GameTest(maxTicks = 80)
    public void theSlideMissesWhoStepsAside(GameTestHelper helper) {
        Newt newt = newt(helper, START);
        // It must not slide out of the test.
        BlockPos.betweenClosed(0, 2, 7, 7, 4, 7).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        ServerPlayer stays = Fixtures.player(helper, START.add(0, 0, 3));
        ServerPlayer aside = Fixtures.player(helper, START.add(1.8, 0, 3));
        attack(helper, newt, SLIDE, () -> {
            assertLost(helper, stays, 11);
            assertLost(helper, aside, 0);
            helper.assertTrue(helper.relativeVec(newt.position()).z > 3.5, "It should have slid to the wall");
            helper.assertTrue(helper.relativeVec(newt.position()).z < 7, "It should stop at the wall");
            done(helper, stays, aside);
        });
    }

    @GameTest(maxTicks = 80)
    public void theArchPoisonsWhoStaysNear(GameTestHelper helper) {
        ServerPlayer near = Fixtures.player(helper, MIDDLE.add(0, 0, -3));
        ServerPlayer away = Fixtures.player(helper, MIDDLE.add(3.3, 0, 3.3));
        Newt newt = newt(helper, MIDDLE);
        Poses.attack(newt, ARCH);
        helper.runAfterDelay(ARCH.windUp() - 1, () -> assertLost(helper, near, 0));
        helper.runAfterDelay(ARCH.windUp() + 3, () -> {
            helper.assertTrue(near.hasEffect(MobEffects.POISON), "It should be poisoned");
            helper.assertFalse(away.hasEffect(MobEffects.POISON), "Too far away for poison");
            assertLost(helper, away, 0);
            done(helper, near, away);
        });
    }

    // The rare one

    @GameTest(maxTicks = 80)
    public void theFlailHitsTwice(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 2.5));
        // Nobody survives two of these without armour.
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        player.setHealth(100);
        Newt newt = newt(helper, MIDDLE);
        newt.setRare(true);
        newt.setTarget(player);
        attack(helper, newt, FLAIL, () -> {
            float lost = 100 - player.getHealth();
            // 15 % more than usual, twice.
            helper.assertTrue(Math.abs(lost - 2 * 7 * 1.15F) < 0.1, "It lost " + lost);
            done(helper, player);
        });
    }

    @GameTest(maxTicks = 120)
    public void thrownTailsBurstWhereTheyLand(GameTestHelper helper) {
        Newt newt = newt(helper, START);
        newt.setRare(true);
        ServerPlayer stays = Fixtures.player(helper, START.add(0, 0, 5));
        ServerPlayer steps = Fixtures.player(helper, START.add(0.5, 0, 5));
        newt.setTarget(stays);
        Poses.attack(newt, CAST);
        int lands = CAST.windUp() + 15;
        helper.runAfterDelay(lands + 5, () -> {
            helper.assertValueEqual(tails(helper).size(), 3, "thrown tails");
            assertLost(helper, stays, 0);
            Vec3 away = helper.absoluteVec(START.add(-2, 0, 0));
            steps.snapTo(away.x, away.y, away.z, 0, 0);
        });
        helper.runAfterDelay(lands + 35, () -> {
            helper.assertTrue(stays.hasEffect(MobEffects.POISON), "It should be poisoned");
            helper.assertTrue(stays.getHealth() < stays.getMaxHealth() - 9, "It should be hurt");
            assertLost(helper, steps, 0);
            helper.assertValueEqual(tails(helper).size(), 0, "tails left");
            done(helper, stays, steps);
        });
    }

    @GameTest
    public void aRareOneLosesAllThreeTails(GameTestHelper helper) {
        Newt newt = newt(helper, MIDDLE);
        newt.setRare(true);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, -2));
        hit(player, newt, 20);
        helper.assertTrue(newt.isOpen(), "It should be open");
        helper.assertValueEqual(tails(helper).size(), 3, "tails on the ground");
        done(helper, player);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = 6000, skyAccess = true)
    public void onlyARareOneFlailsAndCasts(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, 43, 1, 43).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        ServerPlayer player = Fixtures.player(helper, new Vec3(22, 2, 22));
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        Newt newt = helper.spawn(NewtModule.TYPE.entity(), new Vec3(28, 2, 22));
        newt.setBeastLevel(3);
        newt.setTarget(player);
        Set<String> seen = new HashSet<>();
        helper.onEachTick(() -> {
            player.setHealth(1000);
            if (newt.currentAttack() != null) {
                seen.add(newt.currentAttack().name());
            }
            // It throws from a little further away.
            if (newt.tickCount % 200 == 0) {
                Vec3 place = helper.absoluteVec(new Vec3(newt.tickCount % 400 == 0 ? 14 : 30, 2, 22));
                player.snapTo(place.x, place.y, place.z, 0, 0);
            }
        });
        helper.runAfterDelay(800, () -> {
            helper.assertTrue(seen.contains("slide") && !seen.contains("flail") && !seen.contains("cast"), "A usual one used " + seen);
            newt.setRare(true);
        });
        helper.runAfterDelay(5900, () -> {
            helper.assertTrue(seen.contains("flail") && seen.contains("cast"), "A rare one used only " + seen);
            done(helper, player);
        });
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void someoneWhoHeedsItsWarningsGetsAway(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, NewtModule.TYPE);
        // Together: the slide alone hits nearly everyone who never looks, and the poison hardly anyone who keeps moving.
        rates.measure(() -> rates.assertFair("slide", "arch"));
    }

    @GameTest
    public void itGivesMendingInTheSwamps(GameTestHelper helper) {
        helper.assertTrue(BeastGroup.SWAMP.beasts().contains(NewtModule.TYPE), "It should live in the swamp's lairs");
        helper.assertValueEqual(NewtModule.TYPE.gives(), List.of(Enchantments.MENDING), "enchantments");
        Newt newt = newt(helper, MIDDLE);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 2));
        Fixtures.kill(player, newt);
        helper.assertTrue(Fixtures.count(helper, Items.SLIME_BALL) > 0, "It should leave slime");
        done(helper, player);
    }

    // Helpers

    private static Newt newt(GameTestHelper helper, Vec3 at) {
        Fixtures.floor(helper);
        Newt newt = new Newt(NewtModule.TYPE.entity(), helper.getLevel()) {
            @Override
            protected void registerGoals() {
            }
        };
        newt.setBeastLevel(3);
        newt.snapTo(helper.absoluteVec(at), 0, 0);
        newt.setYHeadRot(0);
        newt.setYBodyRot(0);
        // Until its first tick the game thinks that it is in the air.
        newt.setOnGround(true);
        helper.getLevel().addFreshEntity(newt);
        return newt;
    }

    /** Lets it carry this attack out, and checks after its active part. */
    private static void attack(GameTestHelper helper, Newt newt, Attack attack, Runnable check) {
        Poses.attack(newt, attack);
        helper.runAfterDelay(attack.windUp() + attack.active() + 2, check);
    }

    private static void hit(ServerPlayer player, Newt newt, float damage) {
        newt.damageCooldownTime = 0;
        newt.hurtServer(player.level(), player.damageSources().playerAttack(player), damage);
    }

    private static List<NewtTail> tails(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(NewtTail.class, helper.getBounds().inflate(1));
    }

    private static void assertLost(GameTestHelper helper, ServerPlayer player, float expected) {
        float lost = player.getMaxHealth() - player.getHealth();
        helper.assertTrue(Math.abs(lost - expected) < 0.1, "It lost " + lost + " and not " + expected);
    }

    private static void done(GameTestHelper helper, ServerPlayer... players) {
        tails(helper).forEach(Entity::discard);
        for (ServerPlayer player : players) {
            Fixtures.leave(player);
        }
        helper.succeed();
    }
}
