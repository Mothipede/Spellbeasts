package dev.spellbeasts.boss.oldcinder;

import dev.spellbeasts.beast.emberwolf.Emberwolf;
import dev.spellbeasts.boss.BossTests;
import dev.spellbeasts.boss.Hunter;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.phys.Vec3;

/** Whole fights against Old Cinder. */
public final class OldCinderFightTests {

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = Hunter.AT_MOST)
    public void wholeFight(GameTestHelper helper) {
        fight(helper, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = Hunter.AT_MOST)
    public void wholeFightWellEquipped(GameTestHelper helper) {
        fight(helper, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = Hunter.AT_MOST)
    public void wholeFightWithTheBestSword(GameTestHelper helper) {
        TankShooter hunter = new TankShooter(helper, true);
        hunter.takeBestSword();
        // His phases are short then, so he may not get round to everything.
        hunter.fight(Set.of(OldCinder.LUNGE), () -> {
        });
    }

    private static void fight(GameTestHelper helper, boolean isWellEquipped) {
        TankShooter hunter = new TankShooter(helper, isWellEquipped);
        hunter.fight(Set.of(OldCinder.HOWL, OldCinder.WILDFIRE, OldCinder.LUNGE), () -> helper.assertTrue(
                helper.getLevel().getEntitiesOfClass(Emberwolf.class, hunter.inside(), Entity::isAlive).isEmpty(), "His wolves go with him"));
    }

    /** Waits behind a full tank until he stands under it, shoots it, and hits him while he is open. */
    private static final class TankShooter extends Hunter<OldCinder> {
        /** How long it takes to aim at a tank. */
        private static final int AIMING = 15;

        private int aiming;

        private TankShooter(GameTestHelper helper, boolean isWellEquipped) {
            super(helper, OldCinderModule.TYPE, isWellEquipped);
        }

        @Override
        protected void play() {
            int tank = boss.isOpen() ? -1 : nearestFullTank();
            if (boss.isOpen()) {
                aiming = 0;
                closeIn();
            } else if (tank >= 0) {
                lureUnder(OldCinderArena.TANKS.get(tank));
            }
        }

        private void lureUnder(BlockPos tank) {
            Vec3 drain = lectern.arena().standAt(tank.getX(), 1, tank.getZ());
            // Behind the drain, seen from the middle.
            legs.walkTo(lectern.arena().standAt(0, 1, 0).add(Integer.signum(tank.getX()) * 10.2, 0, Integer.signum(tank.getZ()) * 10.2), 0, false);
            boolean isUnderIt = Math.abs(boss.getX() - drain.x) < 2.3 && Math.abs(boss.getZ() - drain.z) < 2.3;
            aiming = isUnderIt ? aiming + 1 : 0;
            if (aiming == AIMING) {
                aiming = 0;
                // At the nearest edge of the tank, over his back.
                Vec3 from = player.getEyePosition();
                Vec3 edge = new Vec3(Math.clamp(from.x, drain.x - 1.4, drain.x + 1.4), drain.y + 5.1, Math.clamp(from.z, drain.z - 1.4, drain.z + 1.4));
                Arrow arrow = new Arrow(player.level(), player, new ItemStack(Items.ARROW), null);
                arrow.setPos(from);
                arrow.setDeltaMovement(edge.subtract(from).normalize().scale(2));
                player.level().addFreshEntity(arrow);
            }
        }

        private int nearestFullTank() {
            int nearest = -1;
            for (int i = 0; i < OldCinderArena.TANKS.size(); i++) {
                if (isFull(i) && (nearest < 0 || distanceTo(i) < distanceTo(nearest))) {
                    nearest = i;
                }
            }
            return nearest;
        }

        /** Its lever tells the player. */
        private boolean isFull(int tank) {
            BlockPos lever = OldCinderArena.leverOf(OldCinderArena.TANKS.get(tank));
            return !player.level().getBlockState(lectern.arena().at(lever.getX(), lever.getY(), lever.getZ())).getValue(LeverBlock.POWERED);
        }

        private double distanceTo(int tank) {
            BlockPos at = OldCinderArena.TANKS.get(tank);
            return player.position().distanceTo(lectern.arena().standAt(at.getX(), 1, at.getZ()));
        }
    }
}
