package dev.spellbeasts.boss.hundredhide;

import dev.spellbeasts.boss.BossTests;
import dev.spellbeasts.boss.Hunter;
import dev.spellbeasts.item.BeastItems;
import java.util.Comparator;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;

/** Whole fights against Hundredhide. */
public final class HundredhideFightTests {
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = Hunter.AT_MOST)
    public void wholeFight(GameTestHelper helper) {
        fight(helper, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = Hunter.AT_MOST)
    public void wholeFightWellEquipped(GameTestHelper helper) {
        fight(helper, true);
    }

    private static void fight(GameTestHelper helper, boolean isWellEquipped) {
        // The others depend on the distance and on which shapes the last phase brings.
        new Reader(helper, isWellEquipped).fight(Set.of(Hundredhide.FOLD, Hundredhide.FOLD_LEAP, Hundredhide.RUN_THROUGH,
                Hundredhide.PAGE_STAMP, Hundredhide.QUILL_FAN, Hundredhide.INK_BOLT), () -> { });
    }

    /** Knows the trick of every shape: waits in the ink for the wolf, hits the tortoise's belly, and stands by a quill for the heron. */
    private static final class Reader extends Hunter<Hundredhide> {
        private Reader(GameTestHelper helper, boolean isWellEquipped) {
            super(helper, HundredhideModule.TYPE, isWellEquipped);
        }

        @Override
        protected void play() {
            Vec3 quill = nearestQuill();
            if (!boss.isOpen() && boss.shape() == Hundredhide.Shape.WOLF) {
                legs.walkTo(lectern.arena().standAt(HundredhideArena.POOL_AT, 1, HundredhideArena.POOL_AT), 0.2, false);
            } else if (!boss.isOpen() && boss.shape() == Hundredhide.Shape.HERON && quill != null) {
                legs.walkTo(quill, 0.5, false);
            } else {
                legs.walkTo(boss.position(), 2.2, false);
            }
        }

        private Vec3 nearestQuill() {
            return helper.getLevel().getEntitiesOfClass(Quill.class, inside(), Quill::isStuck).stream().map(Quill::position)
                    .min(Comparator.comparingDouble((Vec3 at) -> player.distanceToSqr(at))).orElse(null);
        }

        @Override
        protected void assertSpoils() {
            assertDrops(32, 8, 16);
            helper.assertTrue(BeastItems.isOpenToEveryBeast(sword), "The sword can hold every beast");
        }
    }
}
