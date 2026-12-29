package dev.spellbeasts.boss.grandmothershell;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.boss.BossTests;
import dev.spellbeasts.boss.Hunter;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;

/** Whole fights against Grandmother Shell. */
public final class GrandmotherShellFightTests {

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = Hunter.AT_MOST)
    public void wholeFight(GameTestHelper helper) {
        fight(helper, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = Hunter.AT_MOST)
    public void wholeFightWellEquipped(GameTestHelper helper) {
        fight(helper, true);
    }

    private static void fight(GameTestHelper helper, boolean isWellEquipped) {
        Set<Attack> expected = new HashSet<>(Set.of(GrandmotherShell.STAMP, GrandmotherShell.PLOUGH, GrandmotherShell.KNEEL));
        if (!isWellEquipped) {
            // With the best gear one opening can end a phase, and then she has no time to shake anyone off.
            expected.add(GrandmotherShell.BUCK);
        }
        new Climber(helper, isWellEquipped).fight(expected, () -> {
        });
    }

    /** Keeps a rested plate between the two of them, and climbs on her back when it has caught her. */
    private static final class Climber extends Hunter<GrandmotherShell> {
        private static final double KNEELING_HEIGHT = 1.9;

        private Climber(GameTestHelper helper, boolean isWellEquipped) {
            super(helper, GrandmotherShellModule.TYPE, isWellEquipped);
        }

        @Override
        protected void play() {
            // A test player doesn't fall by itself.
            player.setOnGround(true);
            double floor = lectern.arena().standAt(0, 1, 0).y;
            Vec3 toHer = boss.position().subtract(player.position()).multiply(1, 0, 1);
            if (boss.isOpen()) {
                walkTo(boss.position(), 0.5);
                if (player.getY() < boss.getY() + 1.5 && boss.getBoundingBox().inflate(0.5, 0, 0.5).intersects(player.getBoundingBox())) {
                    // The jump from the kerb.
                    player.setPos(boss.getX(), boss.getY() + KNEELING_HEIGHT, boss.getZ());
                }
                return;
            }
            if (player.getY() > floor + 1.5) {
                // Down again before she bucks.
                Vec3 away = toHer.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : toHer.normalize().scale(-1);
                player.setPos(boss.getX() + away.x * 2.5, floor, boss.getZ() + away.z * 2.5);
            }
            nearestRestedPlate().ifPresent(plate -> {
                Vec3 beyond = plate.subtract(boss.position()).multiply(1, 0, 1).normalize();
                walkTo(plate.add(beyond.scale(4.5)), 0);
            });
        }

        private Optional<Vec3> nearestRestedPlate() {
            return GrandmotherShellArena.PLATES.stream()
                    .filter(plate -> !player.level().getBlockState(lectern.arena().at(plate.getX(), 0, plate.getZ())).getValue(PlateBlock.SUNK))
                    .map(plate -> lectern.arena().standAt(plate.getX(), 1, plate.getZ()))
                    .min(Comparator.comparingDouble(plate -> plate.distanceTo(player.position())));
        }
    }
}