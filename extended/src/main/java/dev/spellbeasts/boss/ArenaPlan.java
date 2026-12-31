package dev.spellbeasts.boss;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * What the room of one boss looks like, as a formula, so that it can be built in new chunks and mended before a fight.
 *
 * <p>Coordinates count from the middle of the floor: x and z sideways, with the door at plus z, and y up. The floor is y 0,
 * players stand at y 1, the lectern stands at 0, 1, 0, and the ceiling is one above {@link #height}.
 */
public abstract class ArenaPlan {
    /** The doorway of every arena: blocks to each side of the middle, and up. */
    public static final int DOOR_HALF_WIDTH = 1;
    public static final int DOOR_HEIGHT = 4;

    /** Blocks between the middle and the wall. */
    final int radius;
    /** Blocks between the floor and the ceiling. */
    final int height;

    protected ArenaPlan(int radius, int height) {
        this.radius = radius;
        this.height = height;
    }

    /** Four places in a square round the middle, this far from it along both axes. */
    protected static List<BlockPos> corners(int at, int y) {
        return List.of(new BlockPos(at, y, at), new BlockPos(at, y, -at), new BlockPos(-at, y, -at), new BlockPos(-at, y, at));
    }

    /**
     * The block at this place, or null to leave alone what is there. Always the same for the same place, and null for the
     * same places from all four sides. Asked for everything from one block below the floor up to the ceiling,
     * except the lectern and the doorway.
     */
    protected abstract @Nullable BlockState blockAt(int x, int y, int z);

    /** Whether this place is within the walls, as seen from above. Has to be the same from all four sides. */
    protected boolean covers(double x, double z) {
        return Math.max(Math.abs(x), Math.abs(z)) <= radius + 0.5;
    }
}
