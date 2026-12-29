package dev.spellbeasts.beast;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The cage in a Binders' camp: a room of 3x3x3 with bars and a door around it. As soon as anyone opens the door or makes a
 * hole, that whole side falls out, because most beasts don't fit through a door.
 */
public final class Cage {
    /** From the middle of the room to its walls. */
    private static final int TO_WALL = 2;
    private static final int HEIGHT = 3;

    /**
     * Drops the first side that has a hole.
     *
     * @param middle the middle of the room, at the height of the beast's feet
     * @return whether there was one
     */
    static boolean breakOpen(ServerLevel level, BlockPos middle) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (hasHole(level, middle, side)) {
                for (BlockPos pos : wall(middle, side)) {
                    level.destroyBlock(pos, false);
                }
                return true;
            }
        }
        return false;
    }

    /** Whether this block is part of the cage: its walls, its floor, its roof or what is inside. */
    static boolean holds(BlockPos middle, BlockPos pos) {
        return Math.abs(pos.getX() - middle.getX()) <= TO_WALL && Math.abs(pos.getZ() - middle.getZ()) <= TO_WALL
                && pos.getY() >= middle.getY() - 1 && pos.getY() <= middle.getY() + HEIGHT;
    }

    /** Opens its door, of whatever wood or metal it is. */
    static void openDoor(ServerLevel level, BlockPos middle) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            for (BlockPos pos : wall(middle, side)) {
                BlockState state = level.getBlockState(pos);
                if (state.getBlock() instanceof DoorBlock door) {
                    door.setOpen(null, level, state, pos, true);
                }
            }
        }
    }

    private static boolean hasHole(ServerLevel level, BlockPos middle, Direction side) {
        for (BlockPos pos : wall(middle, side)) {
            BlockState state = level.getBlockState(pos);
            if (state.getCollisionShape(level, pos).isEmpty() || state.getValueOrElse(BlockStateProperties.OPEN, false)) {
                return true;
            }
        }
        return false;
    }

    private static Iterable<BlockPos> wall(BlockPos middle, Direction side) {
        BlockPos foot = middle.relative(side, TO_WALL);
        Direction along = side.getClockWise();
        return BlockPos.betweenClosed(foot.relative(along, -1), foot.relative(along, 1).above(HEIGHT - 1));
    }

    private Cage() {
    }
}
