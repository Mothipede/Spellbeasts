package dev.spellbeasts.beast.thousandshard;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.test.Fixtures;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Thousandshard and the crystals it leaves in the ground. */
public final class ThousandshardTests {
    private static final String GROUND = "spellbeasts_test:running_ground";
    private static final Vec3 PLACE = new Vec3(22, 2, 16);

    private static Thousandshard onAField(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, 43, 1, 43).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        Thousandshard beast = helper.spawn(ThousandshardModule.TYPE.entity(), PLACE);
        beast.removeFreeWill();
        return beast;
    }

    private static LivingEntity prey(GameTestHelper helper, Thousandshard beast, double far) {
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, PLACE.add(0, 0, far));
        beast.setTarget(golem);
        return golem;
    }

    @GameTest(structure = GROUND, maxTicks = 100, skyAccess = true)
    public void aCrystalInTheWayOfItsBiteOpensIt(GameTestHelper helper) {
        Thousandshard beast = onAField(helper);
        LivingEntity golem = prey(helper, beast, 6);
        StandingShard shard = StandingShard.grow(beast, helper.absoluteVec(PLACE.add(0, 0, 3.4)), false);
        beast.shards().add(shard);
        Poses.attack(beast, Thousandshard.BITE);
        helper.runAtTickTime(30, () -> {
            helper.assertTrue(beast.isOpen(), "Its fangs should be stuck");
            helper.assertTrue(shard.isRemoved(), "The crystal should be broken");
            helper.assertValueEqual(golem.getHealth(), golem.getMaxHealth(), "health of whoever stands behind it");
            helper.succeed();
        });
    }

    @GameTest(structure = GROUND, maxTicks = 200, skyAccess = true)
    public void itsCrystalsStandInTheGroundUntilItSings(GameTestHelper helper) {
        Thousandshard beast = onAField(helper);
        LivingEntity golem = prey(helper, beast, 7);
        Poses.attack(beast, Thousandshard.VOLLEY);
        helper.runAtTickTime(62, () -> {
            helper.assertTrue(beast.isBare(), "Its back should be bare");
            helper.assertValueEqual(beast.shards().size(), Thousandshard.SHOTS, "crystals in the ground");
            helper.assertTrue(golem.getHealth() < golem.getMaxHealth(), "The first one falls on its prey");
            golem.setHealth(golem.getMaxHealth());
            Poses.attack(beast, Thousandshard.SING);
        });
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(beast.shards().isEmpty() && !beast.isBare(), "They should have burst, and grown again on its back");
            helper.assertTrue(golem.getHealth() < golem.getMaxHealth(), "One stood beside its prey");
            helper.succeed();
        });
    }

    @GameTest(structure = GROUND, maxTicks = 100, skyAccess = true)
    public void itComesUpUnderItsPrey(GameTestHelper helper) {
        Thousandshard beast = onAField(helper);
        LivingEntity golem = prey(helper, beast, 12);
        ServerLevel level = helper.getLevel();
        Poses.attack(beast, Thousandshard.BURROW);
        helper.runAtTickTime(30, () -> {
            float health = beast.getHealth();
            beast.hurtServer(level, level.damageSources().generic(), 10);
            helper.assertValueEqual(beast.getHealth(), health, "health under the ground");
        });
        helper.runAtTickTime(54, () -> {
            helper.assertTrue(beast.distanceTo(golem) < 3, "It should be where its prey is, not " + beast.distanceTo(golem) + " away");
            helper.assertTrue(golem.getHealth() < golem.getMaxHealth(), "It should have hit it");
            helper.succeed();
        });
    }

    @GameTest(structure = GROUND, maxTicks = 60, skyAccess = true)
    public void aBlowOnItsLongBackHurtsIt(GameTestHelper helper) {
        Thousandshard beast = onAField(helper);
        ServerLevel level = helper.getLevel();
        helper.runAtTickTime(10, () -> {
            List<TailPiece> tail = level.getEntitiesOfClass(TailPiece.class, beast.getBoundingBox().inflate(6));
            helper.assertValueEqual(tail.size(), 3, "pieces that can be hit");
            tail.getFirst().hurtServer(level, level.damageSources().generic(), 10);
            helper.assertTrue(beast.getHealth() < beast.getMaxHealth(), "It should have felt that");
            beast.discard();
        });
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(level.getEntitiesOfClass(TailPiece.class, helper.getBounds()).isEmpty(), "Its back should be gone with it");
            helper.succeed();
        });
    }

    /** With somebody who comes and goes, it does all it can. */
    @GameTest(structure = GROUND, maxTicks = 3000, skyAccess = true)
    public void itUsesAllItsAttacks(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, 43, 1, 43).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        ServerPlayer player = Fixtures.player(helper, PLACE.add(0, 0, 4));
        Thousandshard beast = helper.spawn(ThousandshardModule.TYPE.entity(), PLACE);
        beast.setBeastLevel(3);
        Set<Attack> seen = new HashSet<>();
        RandomSource random = RandomSource.create(3);
        helper.onEachTick(() -> {
            player.setHealth(20);
            beast.setTarget(player);
            if (beast.currentAttack() == null) {
                Vec3 side = Vec3.directionFromRotation(0, beast.yBodyRot + random.nextInt(4) * 90);
                player.snapTo(helper.absoluteVec(PLACE).add(side.scale(random.nextInt(10))));
            } else {
                seen.add(beast.currentAttack());
            }
        });
        helper.succeedWhen(() -> {
            List<String> missing = ThousandshardModule.TYPE.attacks().stream().filter(attack -> !seen.contains(attack)).map(Attack::name).toList();
            helper.assertTrue(missing.isEmpty(), "Not yet: " + missing);
            Fixtures.leave(player);
        });
    }
}
