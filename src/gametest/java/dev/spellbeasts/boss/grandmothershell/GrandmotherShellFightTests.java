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

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = Hunter.AT_MOST)
    public void wholeFightWithTheBestSword(GameTestHelper helper) {
        Climber hunter = new Climber(helper, true);
        hunter.takeBestSword();
        hunter.fight(Set.of(GrandmotherShell.PLOUGH, GrandmotherShell.KNEEL), () -> {
        });
    }

    private static void fight(GameTestHelper helper, boolean isWellEquipped) {
        // No stamp, because that only comes for someone near her, and this player may keep away.
        Set<Attack> expected = new HashSet<>(Set.of(GrandmotherShell.PLOUGH, GrandmotherShell.KNEEL));
        if (!isWellEquipped) {
            // With the best gear one opening can end a phase, and then she has no time to shake anyone off.
            expected.add(GrandmotherShell.BUCK);
        }
        new Climber(helper, isWellEquipped).fight(expected, () -> {
        });
    }

    /** Keeps a rested plate between the two of them, and climbs on her back when it has caught her. */
    private static final class Climber extends Hunter<GrandmotherShell> {
        private final Climbing climbing;

        private Climber(GameTestHelper helper, boolean isWellEquipped) {
            super(helper, GrandmotherShellModule.TYPE, isWellEquipped);
            climbing = new Climbing(legs, player, boss, lectern.arena().standAt(0, 1, 0).y);
        }

        @Override
        protected void play() {
            if (boss.isOpen() || boss.currentAttack() == GrandmotherShell.KNEEL) {
                climbing.tick();
                return;
            }
            // Also the way down from her back while she trembles.
            Vec3 goal = nearestRestedPlate().map(plate -> {
                Vec3 beyond = plate.subtract(boss.position()).multiply(1, 0, 1).normalize();
                return plate.add(beyond.scale(4.5));
            }).orElse(player.position());
            legs.walkTo(goal, 0, false);
        }
        private Optional<Vec3> nearestRestedPlate() {
            return GrandmotherShellArena.PLATES.stream()
                    .filter(plate -> !player.level().getBlockState(lectern.arena().at(plate.getX(), 0, plate.getZ())).getValue(PlateBlock.SUNK))
                    .map(plate -> lectern.arena().standAt(plate.getX(), 1, plate.getZ()))
                    .min(Comparator.comparingDouble(plate -> plate.distanceTo(player.position())));
        }
    }
}
