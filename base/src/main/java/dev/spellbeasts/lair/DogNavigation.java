package dev.spellbeasts.lair;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;

/** Finds ways around the lairs that a dog is afraid of, as if they were solid rock. */
public final class DogNavigation extends GroundPathNavigation {
    public DogNavigation(Mob dog, Level level) {
        super(dog, level);
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        nodeEvaluator = new WalkNodeEvaluator() {
            private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();

            @Override
            public PathType getPathType(PathfindingContext context, int x, int y, int z) {
                return ((LairFear.Dog) mob).spellbeasts$lairFear().forbids(at.set(x, y, z)) ? PathType.BLOCKED : super.getPathType(context, x, y, z);
            }
        };
        return new PathFinder(nodeEvaluator, maxVisitedNodes);
    }
}
