package dev.spellbeasts.boss.hundredhide;

import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.boss.ArenaPlan;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * A round sheet of paper under the open sky, 33 across with its rim. Flat and pale, so that every mark shows. The only cover
 * is the lectern with its four stands; four pools of ink lie between the middle and the rim.
 */
final class HundredhideArena extends ArenaPlan {
    static final int RADIUS = 15;
    /** The heron is 3.4 tall, and the wolf leaps a block high. */
    private static final int HEIGHT = 8;
    private static final int RIM_HEIGHT = 4;
    private static final int LAMPS = 12;

    /** How far the middle of each pool is from the middle of the arena, along both axes. */
    static final int POOL_AT = 8;
    private static final int POOL_HALF_WIDTH = 2;

    /** Round the lectern, in the order of the Elders' numbers. */
    private static final List<BlockPos> STANDS = List.of(new BlockPos(-1, 1, 0), new BlockPos(0, 1, -1), new BlockPos(1, 1, 0), new BlockPos(0, 1, 1));

    HundredhideArena() {
        super(RADIUS, HEIGHT);
    }

    @Override
    protected boolean covers(double x, double z) {
        return x * x + z * z <= (RADIUS + 0.5) * (RADIUS + 0.5);
    }

    @Override
    protected @Nullable BlockState blockAt(int x, int y, int z) {
        double distance = Math.sqrt(x * x + z * z);
        boolean isInside = covers(x, z);
        // The land around the rim and above it is none of our business.
        if (y < 0 || y > (isInside ? HEIGHT : RIM_HEIGHT) || distance > RADIUS + 1.7) {
            return null;
        }
        if (y == 0) {
            return floor(x, z, distance);
        }
        if (!isInside) {
            return rim(x, y, z);
        }
        int stand = STANDS.indexOf(new BlockPos(x, y, z)) + 1;
        return stand > 0 ? HundredhideModule.KEY_STAND.defaultBlockState().setValue(KeyStandBlock.ELDER, stand) : Blocks.AIR.defaultBlockState();
    }

    private static BlockState floor(int x, int z, double distance) {
        if (Math.max(Math.abs(Math.abs(x) - POOL_AT), Math.abs(Math.abs(z) - POOL_AT)) <= POOL_HALF_WIDTH) {
            return HundredhideModule.INK_POOL.defaultBlockState();
        }
        return (distance < 3 ? BookwildBlocks.PAGE_BLOCK : BookwildBlocks.PRESSED_PAPER).defaultBlockState();
    }

    private static BlockState rim(int x, int y, int z) {
        double turn = Math.atan2(z, x) / Math.TAU * LAMPS;
        if (y == RIM_HEIGHT - 1 && Math.abs(turn - Math.round(turn)) < 0.12) {
            return Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
        }
        return (y == RIM_HEIGHT ? BookwildBlocks.PRESSED_PAPER : BookwildBlocks.PAGE_BLOCK).defaultBlockState();
    }
}
