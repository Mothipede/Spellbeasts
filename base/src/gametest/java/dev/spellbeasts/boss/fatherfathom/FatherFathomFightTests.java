package dev.spellbeasts.boss.fatherfathom;

import dev.spellbeasts.boss.Arena;
import dev.spellbeasts.boss.BossTests;
import dev.spellbeasts.boss.Hunter;
import java.util.Comparator;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;

/** Whole fights against Father Fathom. */
public final class FatherFathomFightTests {

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = Hunter.AT_MOST)
    public void wholeFight(GameTestHelper helper) {
        fight(helper, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = Hunter.AT_MOST)
    public void wholeFightWellEquipped(GameTestHelper helper) {
        fight(helper, true);
    }

    private static void fight(GameTestHelper helper, boolean isWellEquipped) {
        Spoiler hunter = new Spoiler(helper, isWellEquipped);
        hunter.fight(Set.of(FatherFathom.INK_JET, FatherFathom.DRINK_UP, FatherFathom.INK_RAIN, FatherFathom.SHOT, FatherFathom.GRASP,
                FatherFathom.CRUSH), () -> FatherFathomTests.assertAllClear(helper, hunter.arena()));
    }

    /** Keeps a basin between the two of them, so that the ink has to cross it, and hits him while he chokes. */
    private static final class Spoiler extends Hunter<FatherFathom> {
        private Spoiler(GameTestHelper helper, boolean isWellEquipped) {
            super(helper, FatherFathomModule.TYPE, isWellEquipped);
        }

        private Arena arena() {
            return lectern.arena();
        }

        @Override
        protected void play() {
            if (boss.isOpen()) {
                legs.walkTo(boss.position(), 2.4, false);
                return;
            }
            Vec3 basin = FatherFathomArena.BASINS.stream().map(plan -> arena().standAt(plan.getX(), 1, plan.getZ()))
                    .min(Comparator.comparingDouble(middle -> middle.distanceTo(player.position()))).orElseThrow();
            Vec3 beyond = basin.subtract(boss.position()).multiply(1, 0, 1);
            legs.walkTo(basin.add(beyond.normalize().scale(2.6)), 0, false);
        }
    }
}
