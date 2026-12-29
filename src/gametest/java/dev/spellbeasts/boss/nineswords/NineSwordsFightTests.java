package dev.spellbeasts.boss.nineswords;

import dev.spellbeasts.boss.BossTests;
import dev.spellbeasts.boss.Hunter;
import java.util.Set;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;

/** Whole fights against Nine Swords. */
public final class NineSwordsFightTests {

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = Hunter.AT_MOST)
    public void wholeFight(GameTestHelper helper) {
        fight(helper, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = Hunter.AT_MOST)
    public void wholeFightWellEquipped(GameTestHelper helper) {
        fight(helper, true);
    }

    private static void fight(GameTestHelper helper, boolean isWellEquipped) {
        Puller hunter = new Puller(helper, isWellEquipped);
        hunter.fight(Set.of(NineSwords.TUSK_LEFT, NineSwords.TUSK_RIGHT, NineSwords.TUSK_HIGH, NineSwords.BRISTLE_RAIN, NineSwords.GALLOP,
                NineSwords.OLD_IRON), () -> { });
    }

    /** Stays close, and pulls every blade as soon as it is loose. */
    private static final class Puller extends Hunter<NineSwords> {
        /** How long a person needs to see that a hilt wobbles. */
        private static final int NOTICES = 10;
        private static final double ARM = 3;

        private int looseFor;

        private Puller(GameTestHelper helper, boolean isWellEquipped) {
            super(helper, NineSwordsModule.TYPE, isWellEquipped);
        }

        @Override
        protected void play() {
            legs.walkTo(boss.position(), 2.2, false);
            looseFor = IntStream.range(0, NineSwords.BLADES).anyMatch(boss::isLoose) ? looseFor + 1 : 0;
            boolean isNear = boss.getBoundingBox().distanceToSqr(player.getEyePosition()) < ARM * ARM;
            if (looseFor > NOTICES && isNear) {
                player.interactOn(boss, InteractionHand.MAIN_HAND, Vec3.ZERO);
            }
        }
    }
}