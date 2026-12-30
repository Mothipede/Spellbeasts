package dev.spellbeasts.boss.slowwinter;

import dev.spellbeasts.boss.BossTests;
import dev.spellbeasts.boss.Hunter;
import dev.spellbeasts.item.BeastItems;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Whole fights against Slow Winter. */
public final class SlowWinterFightTests {

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = Hunter.AT_MOST)
    public void wholeFight(GameTestHelper helper) {
        fight(helper, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = Hunter.AT_MOST)
    public void wholeFightWellEquipped(GameTestHelper helper) {
        fight(helper, true);
    }

    private static void fight(GameTestHelper helper, boolean isWellEquipped) {
        HotBlade hunter = new HotBlade(helper, isWellEquipped);
        // A hot blow often breaks its coat before the paws come.
        hunter.fight(Set.of(SlowWinter.SLIDE, SlowWinter.KERB), () -> {
            for (int i = 0; i < SlowWinterArena.FIRES.size(); i++) {
                helper.assertTrue(hunter.fires.isBurning(i), "Its fires burn again when it is dead");
            }
        });
    }

    /** Runs to the nearest fire that burns whenever the sword is cold, heats it there, and only hits with a hot one. */
    private static final class HotBlade extends Hunter<SlowWinter> {
        /** From here the fire is within reach, and doesn't burn the feet. */
        private static final double BESIDE = 1.5;

        /** Only to look which of them burn. */
        private final Fires fires;

        private HotBlade(GameTestHelper helper, boolean isWellEquipped) {
            super(helper, SlowWinterModule.TYPE, isWellEquipped);
            fires = new Fires(helper.getLevel(), lectern.arena());
        }

        @Override
        protected boolean isReady(ItemStack sword) {
            return BeastItems.isHot(sword, player.level());
        }

        @Override
        protected void play() {
            if (isReady(player.getMainHandItem())) {
                legs.walkTo(boss.position(), 2.2, false);
                return;
            }
            int fire = nearestFire();
            legs.walkTo(place(fire), BESIDE, false);
            if (distanceTo(fire) < BESIDE + 0.2) {
                FireTrip.heatAt(player, lectern.arena(), fire);
            }
        }

        private int nearestFire() {
            int nearest = -1;
            for (int i = 0; i < SlowWinterArena.FIRES.size(); i++) {
                if (fires.isBurning(i) && (nearest < 0 || distanceTo(i) < distanceTo(nearest))) {
                    nearest = i;
                }
            }
            return nearest;
        }

        private double distanceTo(int fire) {
            return player.position().subtract(place(fire)).horizontalDistance();
        }

        private Vec3 place(int fire) {
            BlockPos at = SlowWinterArena.FIRES.get(fire);
            return lectern.arena().standAt(at.getX(), 1, at.getZ());
        }
    }
}
