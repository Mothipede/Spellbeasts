package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What only a rare Anvilback does: spin in its shell and stamp three rings. Also the three stones that every one rolls. */
public final class RareAnvilbackTests {
    private static final Attack SPIN = attack("spin");
    private static final Attack QUAKE = attack("quake");
    private static final Attack ROCKSLIDE = attack("rockslide");

    private static Attack attack(String name) {
        return AnvilbackModule.TYPE.attacks().stream().filter(attack -> attack.name().equals(name)).findFirst().orElseThrow();
    }

    /** Three rings hit whoever stands three times, and whoever leaves the ground for each of them never. */
    @GameTest(maxTicks = 130)
    public void eachRingOfTheQuakeHasToBeJumped(GameTestHelper helper) {
        Fixtures.floor(helper);
        BeastEntity beast = rare(helper, MIDDLE);
        ServerPlayer standing = Fixtures.player(helper, MIDDLE.add(3, 0, 0));
        ServerPlayer jumping = Fixtures.player(helper, MIDDLE.add(-3, 0, 0));
        standing.setOnGround(true);
        jumping.setOnGround(true);
        Poses.attack(beast, QUAKE);
        int[] hits = RareGoldwingTests.countHits(helper, standing);
        int[] hitsJumping = RareGoldwingTests.countHits(helper, jumping);
        long[] ticks = {0};
        helper.onEachTick(() -> {
            // A ring is under them 4 ticks after each blow.
            long since = ticks[0]++ - QUAKE.windUp();
            jumping.setOnGround(!(since >= 0 && since < 42 && since % 14 >= 2 && since % 14 < 10));
        });
        helper.runAfterDelay(QUAKE.length() - 2, () -> {
            helper.assertValueEqual(hits[0], 3, "hits on whoever stands");
            helper.assertValueEqual(hitsJumping[0], 0, "hits on whoever jumps");
            Fixtures.leave(jumping);
            finish(helper, beast, standing);
        });
    }

    /** The plough throws people back, and that of a rare one is hot. */
    @GameTest(maxTicks = 60)
    public void thePloughScoopsUpAndBurns(GameTestHelper helper) {
        Fixtures.floor(helper);
        BeastEntity beast = rare(helper, new Vec3(4, 2, 1.5));
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 4.3));
        Poses.attack(beast, AnvilbackModule.TYPE.attacks().get(1));
        helper.succeedWhen(() -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "It should have been hit");
            helper.assertTrue(player.isOnFire(), "It should burn");
            Vec3 motion = player.getDeltaMovement();
            helper.assertTrue(motion.y > 0.2 && motion.z > 0.2, "It should fly up and back, not " + motion);
            beast.discard();
            Fixtures.leave(player);
        });
    }

    /** The hammer goes deeper with each blow. */
    @GameTest(maxTicks = 130)
    public void eachBlowOfTheQuakeIsHarder(GameTestHelper helper) {
        Fixtures.floor(helper);
        BeastEntity beast = rare(helper, MIDDLE);
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(3, 0, 0));
        player.setOnGround(true);
        Poses.attack(beast, QUAKE);
        List<Float> hits = new ArrayList<>();
        helper.onEachTick(() -> {
            if (player.getHealth() < player.getMaxHealth()) {
                hits.add(player.getMaxHealth() - player.getHealth());
                player.setHealth(player.getMaxHealth());
                player.damageCooldownTime = 0;
            }
        });
        helper.runAfterDelay(QUAKE.length() - 2, () -> {
            helper.assertTrue(hits.size() == 3 && hits.get(0) < hits.get(1) && hits.get(1) < hits.get(2), "Three blows, each harder, not " + hits);
            finish(helper, beast, player);
        });
    }

    @GameTest(maxTicks = 100)
    public void thereIsRoomBetweenTheStones(GameTestHelper helper) {
        Fixtures.floor(helper);
        BeastEntity beast = rare(helper, new Vec3(4, 2, 0.5));
        ServerPlayer ahead = Fixtures.player(helper, new Vec3(4, 2, 6.8));
        ServerPlayer between = Fixtures.player(helper, new Vec3(4, 2, 0.5).add(new Vec3(0, 0, 6.6).yRot((float) Math.toRadians(12))));
        Poses.attack(beast, ROCKSLIDE);
        helper.runAfterDelay(ROCKSLIDE.windUp() - 1, () ->
                helper.assertValueEqual(helper.getEntities(AnvilbackModule.BOULDER).size(), 3, "stones"));
        helper.runAfterDelay(ROCKSLIDE.length() - 2, () -> {
            helper.assertTrue(ahead.getHealth() < ahead.getMaxHealth(), "The middle stone should have hit");
            helper.assertValueEqual(between.getHealth(), between.getMaxHealth(), "health between two stones");
            Fixtures.leave(between);
            finish(helper, beast, ahead);
        });
    }

    /** It rushes at someone, who steps aside, and comes back for them. Its head is inside, so nothing hurts it much. */
    @GameTest(maxTicks = 140, structure = HitRates.GROUND)
    public void spinsBackAtWhoeverDodgedOnce(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, 43, 1, 43).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        BeastEntity beast = rare(helper, new Vec3(22, 2, 15));
        ServerPlayer player = Fixtures.player(helper, new Vec3(22, 2, 21));
        beast.setTarget(player);
        Poses.attack(beast, SPIN);
        int[] hits = RareGoldwingTests.countHits(helper, player);
        helper.runAfterDelay(SPIN.windUp() - 4, () -> player.snapTo(helper.absoluteVec(new Vec3(26, 2, 21))));
        helper.runAfterDelay(SPIN.windUp() + 13, () -> {
            helper.assertValueEqual(hits[0], 0, "hits on whoever stepped aside");
            double gone = beast.position().distanceTo(helper.absoluteVec(new Vec3(22, 2, 15)));
            helper.assertTrue(gone > 6, "It only went " + gone + " blocks");
            float before = beast.getHealth();
            beast.damageCooldownTime = 0;
            beast.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 10);
            helper.assertTrue(before - beast.getHealth() < 1.5F, "Its head should be inside the shell");
        });
        helper.runAfterDelay(SPIN.length() - 2, () -> {
            helper.assertTrue(hits[0] >= 1, "One of the other rushes should have hit someone who stands still");
            finish(helper, beast, player);
        });
    }

    /** Left to itself, from near and from afar, a rare one uses all it knows and an ordinary one only what all can do. */
    @GameTest(maxTicks = 5000, structure = HitRates.GROUND)
    public void onlyARareOneUsesThem(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, 43, 1, 43).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity rare = helper.spawn(AnvilbackModule.TYPE.entity(), new Vec3(10, 2, 22));
        BeastEntity ordinary = helper.spawn(AnvilbackModule.TYPE.entity(), new Vec3(34, 2, 22));
        rare.setBeastLevel(3);
        rare.setRare(true);
        ordinary.setBeastLevel(3);
        Set<Attack> used = new HashSet<>();
        helper.onEachTick(() -> {
            player.setHealth(player.getMaxHealth());
            BeastEntity beast = helper.getTick() / 100 % 2 == 0 ? rare : ordinary;
            // It only quakes when someone is near, and needs them far away for the other two.
            boolean near = beast == rare ? !used.contains(QUAKE) : helper.getTick() % 500 > 250;
            player.snapTo(beast.position().add(0, 0, beast.getZ() > helper.absoluteVec(new Vec3(0, 0, 22)).z ? near ? -2.5 : -9 : near ? 2.5 : 9));
            rare.setTarget(player);
            ordinary.setTarget(player);
            if (rare.currentAttack() != null) {
                used.add(rare.currentAttack());
            }
            helper.assertFalse(ordinary.currentAttack() != null && AnvilbackModule.TYPE.rareAttacks().contains(ordinary.currentAttack()), "An ordinary one used a rare attack");
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(used.containsAll(AnvilbackModule.TYPE.rareAttacks()), "It has only used " + used);
            ordinary.discard();
            rare.discard();
            Fixtures.leave(player);
        });
    }

    private static BeastEntity rare(GameTestHelper helper, Vec3 at) {
        BeastEntity beast = helper.spawnWithNoFreeWill(AnvilbackModule.TYPE.entity(), at);
        beast.setBeastLevel(3);
        beast.setRare(true);
        beast.setYBodyRot(0);
        return beast;
    }

    private static void finish(GameTestHelper helper, BeastEntity beast, ServerPlayer player) {
        beast.discard();
        Fixtures.leave(player);
        helper.succeed();
    }
}
