package dev.spellbeasts.beast.mendingstag;

import java.util.EnumSet;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.Blocks;

/** Lowers the head and eats grass now and then, until it has had enough or someone comes near. */
final class GrazeGoal<T extends PathfinderMob & GrazeGoal.Grazer> extends Goal {
    /** How close a player may come before it stops eating and looks up. */
    static final int SHY_RANGE = 7;
    /** How long the head takes to go down. */
    static final int HEAD_DOWN_TICKS = 12;

    /** Something that can show that it is grazing. */
    interface Grazer {
        void setGrazing(boolean isGrazing);
    }

    private final T grazer;
    private int ticksLeft;

    GrazeGoal(T grazer) {
        this.grazer = grazer;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return grazer.getRandom().nextInt(reducedTickDelay(80)) == 0 && grazer.getNavigation().isDone() && isInPeace()
                && grazer.level().getBlockState(grazer.getOnPos()).is(Blocks.GRASS_BLOCK);
    }

    @Override
    public boolean canContinueToUse() {
        return ticksLeft > 0 && isInPeace();
    }

    private boolean isInPeace() {
        return grazer.onGround() && grazer.getTarget() == null && !grazer.wasHurtRecently()
                && grazer.level().getNearestPlayer(grazer, SHY_RANGE) == null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        ticksLeft = 100 + grazer.getRandom().nextInt(200);
        grazer.setGrazing(true);
    }

    @Override
    public void tick() {
        if (--ticksLeft % 35 == 0) {
            grazer.playSound(MendingStagModule.GRAZE, 0.5F, 1);
        }
    }

    @Override
    public void stop() {
        grazer.setGrazing(false);
    }
}
