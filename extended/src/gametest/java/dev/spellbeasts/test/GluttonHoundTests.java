package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.gluttonhound.GluttonHound;
import dev.spellbeasts.beast.gluttonhound.GluttonHoundModule;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Arena.CENTRE;

/** The Glutton Hound's fight, as {@code docs/FIGHTS.md} describes it. */
public final class GluttonHoundTests {
    private static final Attack GULP = Arena.attack(GluttonHoundModule.TYPE, "gulp");
    private static final Attack BELLY_FLOP = Arena.attack(GluttonHoundModule.TYPE, "belly_flop");
    private static final Attack INHALE = Arena.attack(GluttonHoundModule.TYPE, "inhale");
    private static final Attack WHIRL = Arena.attack(GluttonHoundModule.TYPE, "whirl");

    // The fight

    /** It hits and it breathes in, and that is all: no food matters to it, neither in a hotbar nor on the ground. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 160)
    public void doesNotCareAboutFood(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        player.getInventory().setItem(0, new ItemStack(Items.BREAD, 10));
        GluttonHound hound = Arena.hunter(helper, GluttonHoundModule.TYPE, player, CENTRE.add(0, 0, -2.5));
        hound.setHealth(40);
        ItemEntity beef = drop(helper, new ItemStack(Items.COOKED_BEEF, 3), CENTRE.add(1, 0, -1.5));
        Vec3 beefAt = beef.position();
        Poses.attack(hound, GULP);
        long start = helper.getTick();
        boolean[] hasGulped = {false};
        helper.onEachTick(() -> {
            helper.assertTrue(player.getHealth() == 20 || helper.getTick() - start >= GULP.windUp(), "It hit too soon");
            if (hasGulped[0]) {
                // It would breathe them to death, and then the bread would lie on the ground.
                player.setHealth(20);
            }
        });
        helper.runAfterDelay(GULP.length() - 1, () -> {
            Fixtures.assertTook(helper, player, GluttonHoundModule.TYPE, 10, "health after the gulp");
            Poses.attack(hound, INHALE);
            hasGulped[0] = true;
        });
        helper.runAfterDelay(GULP.length() + INHALE.length(), () -> {
            helper.assertValueEqual(player.getInventory().countItem(Items.BREAD), 10, "bread in the hotbar");
            helper.assertTrue(beef.isAlive() && beef.getItem().getCount() == 3 && beef.position().distanceTo(beefAt) < 0.3, "The beef should lie where it was");
            helper.assertValueEqual(hound.getHealth(), 40F, "its health");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** The chain reaches who stays at its back, and nobody who backs off in time. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void whirlHitsWhoStaysBehindIt(GameTestHelper helper) {
        ServerPlayer stays = Arena.enter(helper);
        ServerPlayer leaves = Fixtures.player(helper, CENTRE.add(1, 0, 0));
        GluttonHound hound = Arena.hunter(helper, GluttonHoundModule.TYPE, stays, CENTRE.add(0, 0, 2.4));
        lookSouth(hound);
        Poses.attack(hound, WHIRL);
        helper.runAfterDelay(WHIRL.windUp() - 2, () -> {
            helper.assertValueEqual(stays.getHealth(), 20F, "health before the chain flies");
            Arena.stand(helper, leaves, CENTRE.add(1, 0, -2));
        });
        helper.runAfterDelay(WHIRL.length() - 1, () -> {
            Fixtures.assertTook(helper, stays, GluttonHoundModule.TYPE, 9, "health of the one who stayed");
            helper.assertValueEqual(leaves.getHealth(), 20F, "health of the one who backed off");
            Fixtures.leave(stays);
            Fixtures.leave(leaves);
            helper.succeed();
        });
    }

    /** To run round it is right while it breathes in. To stay there afterwards is not. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 140)
    public void whirlsAtWhoStaysBehindItAfterABreath(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        GluttonHound hound = Arena.hunter(helper, GluttonHoundModule.TYPE, player, CENTRE.add(0, 0, -6));
        lookSouth(hound);
        Poses.attack(hound, INHALE);
        helper.runAfterDelay(INHALE.windUp() + INHALE.active(), () -> Arena.stand(helper, player, CENTRE.add(0, 0, -8.4)));
        helper.runAfterDelay(INHALE.length() + 3, () -> {
            helper.assertValueEqual(hound.currentAttack(), WHIRL, "its answer");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    private static void lookSouth(GluttonHound hound) {
        hound.setYRot(0);
        hound.setYHeadRot(0);
        hound.setYBodyRot(0);
    }

    /** It lands five blocks on, and hits those around that spot: not the one it jumped over. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void bellyFlopHitsWhereItLands(GameTestHelper helper) {
        ServerPlayer under = Arena.enter(helper);
        ServerPlayer close = Fixtures.player(helper, CENTRE.add(0, 0, -5));
        GluttonHound hound = Arena.hunter(helper, GluttonHoundModule.TYPE, under, CENTRE.add(0, 0, -5.5));
        Poses.attack(hound, BELLY_FLOP);
        long start = helper.getTick();
        helper.onEachTick(() -> helper.assertTrue(under.getHealth() == 20 || helper.getTick() - start >= BELLY_FLOP.windUp(), "It hit too soon"));
        helper.runAfterDelay(BELLY_FLOP.windUp() + BELLY_FLOP.active() + 2, () -> {
            double flown = helper.relativeVec(hound.position()).z - (CENTRE.z - 5.5);
            helper.assertTrue(Math.abs(flown - 5) < 0.8, "It hopped " + flown + " blocks and not 5");
            Fixtures.assertTook(helper, under, GluttonHoundModule.TYPE, 14, "health under it");
            helper.assertValueEqual(close.getHealth(), 20F, "health of the one it jumped over");
            Fixtures.leave(under);
            Fixtures.leave(close);
            helper.succeed();
        });
    }

    /** Pulls creatures in front of it, but not through a wall and not from behind. */
    @GameTest(structure = Arena.STRUCTURE, maxTicks = 100)
    public void inhalePullsFromTheFront(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        GluttonHound hound = Arena.hunter(helper, GluttonHoundModule.TYPE, player, CENTRE.add(0, 0, -6));
        BlockPos.betweenClosed(13, 2, 9, 15, 4, 9).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        // Some that would stroll could walk away as fast as they are pulled.
        LivingEntity pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, CENTRE.add(-0.5, 0, 0));
        LivingEntity behind = helper.spawnWithNoFreeWill(EntityTypes.PIG, CENTRE.add(0, 0, -10));
        LivingEntity covered = helper.spawnWithNoFreeWill(EntityTypes.PIG, CENTRE.add(2.5, 0, -1.5));
        pig.setHealth(10);
        Vec3 behindAt = behind.position();
        Vec3 coveredAt = covered.position();
        Poses.attack(hound, INHALE);
        double pigAt = pig.distanceTo(hound);
        helper.runAfterDelay(INHALE.windUp() + INHALE.active(), () -> {
            helper.assertTrue(pig.isDeadOrDying() || pig.distanceTo(hound) < pigAt - 1.5, "The pig should have been pulled in");
            helper.assertTrue(behind.position().distanceTo(behindAt) < 0.3, "Behind it nothing should move");
            helper.assertTrue(covered.position().distanceTo(coveredAt) < 0.3, "Behind a wall nothing should move");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE, maxTicks = 60)
    public void inhaleHurtsAtTheMouth(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        GluttonHound hound = Arena.hunter(helper, GluttonHoundModule.TYPE, player, CENTRE.add(0, 0, -1.8));
        Poses.attack(hound, INHALE);
        helper.runAfterDelay(INHALE.windUp() - 1, () -> helper.assertValueEqual(player.getHealth(), 20F, "health in the wind-up"));
        helper.runAfterDelay(INHALE.windUp() + 25, () -> {
            Fixtures.assertTook(helper, player, GluttonHoundModule.TYPE, 11, "health at the mouth");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = Arena.STRUCTURE)
    public void leavesBones(GameTestHelper helper) {
        ServerPlayer player = Arena.enter(helper);
        Arena.checkDrops(helper, player, GluttonHoundModule.TYPE, Items.BONE, 3);
        Fixtures.leave(player);
        helper.succeed();
    }

    // Helpers

    private static ItemEntity drop(GameTestHelper helper, ItemStack stack, Vec3 at) {
        Vec3 pos = helper.absoluteVec(at);
        ItemEntity item = new ItemEntity(helper.getLevel(), pos.x, pos.y, pos.z, stack, 0, 0, 0);
        // The test's own player must not pick it up.
        item.setPickUpDelay(10000);
        helper.getLevel().addFreshEntity(item);
        return item;
    }
}
