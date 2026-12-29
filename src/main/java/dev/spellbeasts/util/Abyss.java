package dev.spellbeasts.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Finds the places that nothing comes back from: above lava, and above the void. Works on both sides. */
public final class Abyss {

    /** Whether something that falls from here ends in lava or in the void. */
    public static boolean isBelow(Level level, Vec3 from) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(from).mutable();
        while (pos.getY() >= level.getMinY()) {
            BlockState state = level.getBlockState(pos);
            if (state.getFluidState().is(FluidTags.LAVA)) {
                return true;
            }
            if (!state.getFluidState().isEmpty() || !state.getCollisionShape(level, pos).isEmpty()) {
                return false;
            }
            pos.move(Direction.DOWN);
        }
        return true;
    }

    /** Whether something that is thrown along the ground in this direction may fall into it, up to this many blocks away. */
    public static boolean isOnTheWay(Level level, Vec3 from, Vec3 direction, double distance) {
        Vec3 flat = direction.multiply(1, 0, 1).normalize();
        // One block further, because what lands still slides a little.
        for (int way = 1; way <= distance + 1; way++) {
            if (isBelow(level, from.add(flat.scale(way)))) {
                return true;
            }
        }
        return false;
    }

    private Abyss() {
    }
}
