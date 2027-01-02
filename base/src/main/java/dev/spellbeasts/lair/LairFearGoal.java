package dev.spellbeasts.lair;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A dog whose owner is in a lair, or in front of it, wants to follow and doesn't dare: it runs up to the way in, stops, growls into
 * it, jumps back, runs away a bit, and begins again, until its owner leaves or the beast is beaten.
 */
public final class LairFearGoal extends Goal {
    private enum Step { RUN_UP, GROWL, RUN_BACK, LOOK_BACK }

    private static final double SPEED = 1.3;
    /** How far from the middle of the way in it stops, to each side, so that several dogs don't stand in each other. */
    private static final int BESIDE = 3;
    private static final int BACK_FROM = 6;
    private static final int BACK_TO = 10;
    /** Dogs swim slowly. */
    private static final int SWIMS_BACK = 4;
    /** How many places it looks at for one that it can run back to. */
    private static final int TRIES = 10;
    /** Not up on a wall or on the bones in front of a lair, so many blocks above the way in. */
    private static final int HIGHEST = 2;
    /** A run that takes longer than this has got stuck, in ticks. Swimming takes the longest. */
    private static final int LONGEST_RUN = 120;
    /** If it hasn't been this near to the way in for so long, it can't get there, and comes as pets do. */
    private static final double NEAR = 4.5;
    /** In a larger pack only about so many growl each time, or nobody would hear anything else. */
    private static final int GROWLING = 4;
    private static final int LOST = 200;

    private final TamableAnimal dog;
    private final LairFear fear;
    private Step step = Step.RUN_UP;
    private int left;
    private int lost;
    private float waterCost;

    public LairFearGoal(TamableAnimal dog) {
        this.dog = dog;
        fear = ((LairFear.Dog) dog).spellbeasts$lairFear();
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return fear.ownersLair() != null && !dog.isOrderedToSit() && !dog.isPassenger() && dog.getTarget() == null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        waterCost = dog.getPathfindingMalus(PathType.WATER);
        dog.setPathfindingMalus(PathType.WATER, 0);
        lost = 0;
        begin(Step.RUN_UP);
    }

    @Override
    public void stop() {
        dog.setPathfindingMalus(PathType.WATER, waterCost);
        dog.getNavigation().stop();
    }

    @Override
    public void tick() {
        StructureStart lair = fear.ownersLair();
        if (lair == null || !(dog.level() instanceof ServerLevel level)) {
            return;
        }
        BlockPos place = Lairs.waitingPlace(lair);
        if (place.closerThan(dog.blockPosition(), NEAR)) {
            lost = 0;
        } else if (++lost > LOST) {
            lost = 0;
            fear.goToTheWayIn(level, lair);
            begin(Step.RUN_UP);
            return;
        }
        boolean isOver = --left <= 0;
        boolean isRunning = step == Step.RUN_UP || step == Step.RUN_BACK;
        if (!isRunning || step == Step.RUN_UP) {
            lookIn(lair, place);
        }
        if (isOver || isRunning && dog.getNavigation().isDone()) {
            switch (step) {
                // From far away it takes more than one run.
                case RUN_UP -> {
                    if (lost == 0) {
                        begin(Step.GROWL);
                    } else if (lost % 10 == 0) {
                        begin(Step.RUN_UP);
                    }
                }
                case GROWL -> begin(Step.RUN_BACK);
                case RUN_BACK -> begin(Step.LOOK_BACK);
                case LOOK_BACK -> begin(Step.RUN_UP);
            }
        }
    }

    private void begin(Step next) {
        step = next;
        StructureStart lair = fear.ownersLair();
        if (lair == null) {
            return;
        }
        BlockPos place = Lairs.waitingPlace(lair);
        Direction ahead = Lairs.ahead(lair);
        RandomSource random = dog.getRandom();
        switch (next) {
            case RUN_UP -> {
                left = LONGEST_RUN;
                if (!run(place.relative(ahead.getClockWise(), random.nextIntBetweenInclusive(-BESIDE, BESIDE)).relative(ahead, random.nextInt(2)), place)) {
                    dog.getNavigation().moveTo(place.getX() + 0.5, place.getY(), place.getZ() + 0.5, 1, SPEED);
                }
            }
            case GROWL -> {
                left = random.nextIntBetweenInclusive(14, 32);
                dog.getNavigation().stop();
                int pack = dog.level().getEntitiesOfClass(dog.getClass(), dog.getBoundingBox().inflate(NEAR * 2)).size();
                if (random.nextInt(Math.max(pack, GROWLING)) < GROWLING) {
                    ((LairFear.Dog) dog).spellbeasts$growl().ifPresent(sound -> dog.playSound(sound.value(), 0.8F, dog.getVoicePitch()));
                }
            }
            case RUN_BACK -> {
                left = LONGEST_RUN;
                if (dog.onGround()) {
                    // Startled, and still with its face to the lair.
                    dog.setDeltaMovement(ahead.getStepX() * -0.28, 0.24, ahead.getStepZ() * -0.28);
                }
                // Straight back if it can. Further to the side with each try, because something may stand in front of the way in.
                for (int i = 0; i < TRIES; i++) {
                    int aside = BESIDE + 2 * i;
                    int away = dog.isInWater() ? SWIMS_BACK : random.nextIntBetweenInclusive(BACK_FROM, BACK_TO) - 2 * i;
                    if (run(place.relative(ahead, -Math.max(0, away))
                            .relative(ahead.getClockWise(), random.nextIntBetweenInclusive(-aside, aside)), place)) {
                        return;
                    }
                }
            }
            case LOOK_BACK -> {
                left = random.nextIntBetweenInclusive(6, 24);
                dog.getNavigation().stop();
            }
        }
    }

    /** @return whether there is a way there along the ground */
    private boolean run(BlockPos to, BlockPos place) {
        Path path = dog.getNavigation().createPath(to, 1);
        if (path == null || !path.canReach()) {
            return false;
        }
        for (int i = 0; i < path.getNodeCount(); i++) {
            if (path.getNode(i).y > Math.max(place.getY(), dog.getBlockY() - HIGHEST) + HIGHEST) {
                return false;
            }
        }
        return dog.getNavigation().moveTo(path, SPEED);
    }

    private void lookIn(StructureStart lair, BlockPos place) {
        Vec3 in = Vec3.atCenterOf(place.relative(Lairs.ahead(lair), 8));
        dog.getLookControl().setLookAt(in.x, dog.getEyeY(), in.z, 30, dog.getMaxHeadXRot());
    }
}
