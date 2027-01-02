package dev.spellbeasts.beast.mendingstag;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.Blocks;

/** Lowers the head and eats grass now and then, until it has had enough or someone comes near. */
final class GrazeGoal extends Goal {
    /** How close a player may come before it stops eating and looks up. */
    static final int SHY_RANGE = 7;
    /** How long the head takes to go down. */
    static final int HEAD_DOWN_TICKS = 12;

    private final MendingStag stag;
    private int ticksLeft;

    GrazeGoal(MendingStag stag) {
        this.stag = stag;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return stag.getRandom().nextInt(reducedTickDelay(80)) == 0 && stag.getNavigation().isDone() && isInPeace()
                && stag.level().getBlockState(stag.getOnPos()).is(Blocks.GRASS_BLOCK);
    }

    @Override
    public boolean canContinueToUse() {
        return ticksLeft > 0 && isInPeace();
    }

    private boolean isInPeace() {
        return stag.onGround() && stag.getTarget() == null && !stag.wasHurtRecently()
                && stag.level().getNearestPlayer(stag, SHY_RANGE) == null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        ticksLeft = 100 + stag.getRandom().nextInt(200);
        stag.setGrazing(true);
    }

    @Override
    public void tick() {
        if (--ticksLeft % 35 == 0) {
            stag.playSound(MendingStagModule.GRAZE, 0.5F, 1);
        }
    }

    @Override
    public void stop() {
        stag.setGrazing(false);
    }
}
