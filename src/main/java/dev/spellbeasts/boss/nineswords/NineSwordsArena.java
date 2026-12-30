package dev.spellbeasts.boss.nineswords;

import dev.spellbeasts.boss.ArenaPlan;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * A round den under old trees, 27 across and 7 high: trodden earth between roots as thick as a wall. There is nothing in it
 * to use or to hide behind.
 */
final class NineSwordsArena extends ArenaPlan {
    static final int RADIUS = 13;
    private static final int HEIGHT = 7;
    /** Trunks that stand in the wall, all the way round. */
    private static final int TRUNKS = 12;

    NineSwordsArena() {
        super(RADIUS, HEIGHT);
    }

    @Override
    protected boolean covers(double x, double z) {
        return x * x + z * z <= (RADIUS + 0.5) * (RADIUS + 0.5);
    }

    @Override
    protected @Nullable BlockState blockAt(int x, int y, int z) {
        double distance = Math.sqrt(x * x + z * z);
        // The ground around the round wall is none of our business.
        if (y < 0 || distance > RADIUS + 2.5) {
            return null;
        }
        return block(x, y, z, distance).defaultBlockState();
    }

    private Block block(int x, int y, int z, double distance) {
        if (y > HEIGHT) {
            return ceiling(x, z, distance);
        }
        if (!covers(x, z)) {
            return wall(x, y, z);
        }
        if (y == 0) {
            return floor(x, z, distance);
        }
        // The ends of the roots hang from the ceiling, too high to be in anyone's way.
        return y == HEIGHT && !isLamp(x, z) && scatter(x, z, 5) == 0 ? Blocks.HANGING_ROOTS : Blocks.AIR;
    }

    /** Pale where the bull runs its rounds, darker in the middle and along the wall. */
    private static Block floor(int x, int z, double distance) {
        boolean isPath = distance > 5 && distance < 11;
        if (scatter(x, z, 9) == 0) {
            return Blocks.ROOTED_DIRT;
        }
        return isPath ? Blocks.PACKED_MUD : Blocks.DIRT;
    }

    private static Block wall(int x, int y, int z) {
        // The trunks lean a little, or it would look like a hall with pillars.
        double turn = Math.atan2(z, x) / Math.TAU * TRUNKS + y * 0.06;
        double beside = Math.abs(turn - Math.round(turn));
        if (beside < 0.2) {
            // Glowing knots at the height of its flanks, where one has to see which hilt is loose.
            return y == 3 && beside < 0.08 ? Blocks.SHROOMLIGHT : Blocks.DARK_OAK_WOOD;
        }
        return scatter(x + y * 3, z - y * 5, 3) == 0 ? Blocks.PACKED_MUD : Blocks.ROOTED_DIRT;
    }

    private static Block ceiling(int x, int z, double distance) {
        if (isLamp(x, z)) {
            return Blocks.SHROOMLIGHT;
        }
        // Thick roots run from the middle to the trunks.
        double turn = Math.atan2(z, x) / Math.TAU * TRUNKS / 2;
        boolean isRoot = distance < 1.5 || Math.abs(turn - Math.round(turn)) * distance < 0.9;
        return isRoot ? Blocks.DARK_OAK_WOOD : Blocks.ROOTED_DIRT;
    }

    private static boolean isLamp(int x, int z) {
        int ax = Math.abs(x);
        int az = Math.abs(z);
        return ax == 5 && az == 5 || ax == 10 && az == 4 || ax == 4 && az == 10 || Math.min(ax, az) == 0 && Math.max(ax, az) == 7;
    }

    /** A number from 0 up to but not including this many, always the same for the same place. */
    private static int scatter(int x, int z, int many) {
        return Math.floorMod(x * 31 + z * 17 + x * z * 7, many);
    }
}
