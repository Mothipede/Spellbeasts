package dev.spellbeasts.beast.mothershell;

import dev.spellbeasts.beast.BossChecks;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Grandmother Shell out of her arena. What she does there is tested with Extended. */
public final class MotherShellTests {
    private static final String GROUND = "spellbeasts_test:running_ground";
    private static final Vec3 PLACE = new Vec3(22, 2, 12);
    private static final int AFTER_ITS_RUN = MotherShell.PLOUGH.windUp() + MotherShell.PLOUGH.active() + 20;

    private static MotherShell onAField(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, 43, 1, 43).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        MotherShell beast = helper.spawn(MotherShellModule.TYPE.entity(), PLACE);
        beast.removeFreeWill();
        return beast;
    }

    @GameTest(structure = GROUND, maxTicks = 160, skyAccess = true)
    public void onlyABlowFromAboveCracksHerWhenSheIsStuck(GameTestHelper helper) {
        MotherShell beast = onAField(helper);
        ServerLevel level = helper.getLevel();
        Poses.attack(beast, MotherShell.PLOUGH);
        helper.runAtTickTime(AFTER_ITS_RUN, () -> {
            ServerPlayer player = Fixtures.player(helper, PLACE.add(8, 0, 0));
            helper.assertTrue(beast.currentAttack() == MotherShell.STUCK, "She should be stuck, not in " + beast.currentAttack());
            player.setOnGround(true);
            beast.hurtServer(level, level.damageSources().playerAttack(player), 6);
            helper.assertFalse(beast.isOpen(), "That one hit the shell");
            player.setOnGround(false);
            player.fallDistance = 0.5;
            beast.hurtServer(level, level.damageSources().playerAttack(player), 6);
            helper.assertTrue(beast.isOpen(), "That one went into the crack");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = GROUND, maxTicks = 160, skyAccess = true)
    public void sheIsNotStuckWhenSheHitsSomebody(GameTestHelper helper) {
        MotherShell beast = onAField(helper);
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, PLACE.add(0, 0, 7));
        beast.setTarget(golem);
        Poses.attack(beast, MotherShell.PLOUGH);
        helper.runAtTickTime(AFTER_ITS_RUN, () -> {
            helper.assertTrue(golem.getHealth() < golem.getMaxHealth(), "She should have hit it");
            helper.assertFalse(beast.currentAttack() == MotherShell.STUCK, "Her tusks should be free");
            helper.succeed();
        });
    }

    @GameTest(structure = GROUND, maxTicks = 5000, skyAccess = true)
    public void sheUsesAllHerAttacks(GameTestHelper helper) {
        BossChecks.usesAllItsAttacks(helper, MotherShellModule.TYPE, new Vec3(22, 2, 22));
    }
}
