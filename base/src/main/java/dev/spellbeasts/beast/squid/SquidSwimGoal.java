package dev.spellbeasts.beast.squid;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/** What an Inkhook does while it hunts nobody: it swims about, or finds back into the water. */
final class SquidSwimGoal extends Goal {
    /** One in so many ticks it sets off. */
    private static final int EVERY = 80;
    private static final int GIVES_UP_AFTER = 100;
    private static final int WITHIN = 8;
    private static final double SPEED = 0.1;
    private static final double THERE = 1.5;

    private final Squid squid;
    private Vec3 to = Vec3.ZERO;
    private int ticks;

    SquidSwimGoal(Squid squid) {
        this.squid = squid;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (!squid.isInWater()) {
            return squid.goBackToWater();
        }
        if (squid.getRandom().nextInt(reducedTickDelay(EVERY)) != 0) {
            return false;
        }
        BlockPos around = squid.hasHome() && !squid.isWithinHome() ? squid.getHomePosition() : squid.blockPosition();
        BlockPos next = around.offset(squid.getRandom().nextInt(2 * WITHIN + 1) - WITHIN, squid.getRandom().nextInt(5) - 2,
                squid.getRandom().nextInt(2 * WITHIN + 1) - WITHIN);
        to = Vec3.atBottomCenterOf(next);
        return squid.level().getFluidState(next).is(FluidTags.WATER);
    }

    @Override
    public boolean canContinueToUse() {
        return !squid.isInWater() ? squid.goBackToWater() : ticks < GIVES_UP_AFTER && squid.position().distanceTo(to) > THERE;
    }

    @Override
    public void start() {
        ticks = 0;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        ticks++;
        if (squid.isInWater()) {
            squid.face(to);
            squid.swim(to, THERE / 2, SPEED);
        } else {
            squid.goBackToWater();
        }
    }
}
