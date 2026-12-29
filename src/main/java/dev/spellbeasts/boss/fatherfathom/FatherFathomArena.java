package dev.spellbeasts.boss.fatherfathom;

import dev.spellbeasts.boss.ArenaPlan;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * An old cistern, round, 27 across and 8 high, with four basins in a pale floor on which ink stands out. Lamps lie under the
 * water, so everyone sees from afar which basin is clear and which is black.
 */
final class FatherFathomArena extends ArenaPlan {
    static final int RADIUS = 13;
    private static final int HEIGHT = 8;
    private static final int BASIN_AT = 7;
    /** The middles of the water in the basins, in the same layer as the floor. */
    static final List<BlockPos> BASINS = List.of(new BlockPos(BASIN_AT, 0, BASIN_AT), new BlockPos(BASIN_AT, 0, -BASIN_AT),
            new BlockPos(-BASIN_AT, 0, -BASIN_AT), new BlockPos(-BASIN_AT, 0, BASIN_AT));
    /** Blocks of water from the middle of a basin to its rim. It is only one deep, so that anyone can stand and breathe in it. */
    static final int BASIN_HALF = 1;

    private static final int PILLARS = 12;

    FatherFathomArena() {
        super(RADIUS, HEIGHT);
    }

    @Override
    protected boolean covers(double x, double z) {
        return x * x + z * z <= (RADIUS + 0.5) * (RADIUS + 0.5);
    }

    @Override
    protected @Nullable BlockState blockAt(int x, int y, int z) {
        int ax = Math.abs(x);
        int az = Math.abs(z);
        int toBasin = Math.max(Math.abs(ax - BASIN_AT), Math.abs(az - BASIN_AT));
        // Below the floor there are only the bottoms of the basins.
        if (y < 0 && toBasin > BASIN_HALF || !covers(Math.max(ax - 1, 0), Math.max(az - 1, 0))) {
            return null;
        }
        return block(ax, y, az, toBasin).defaultBlockState();
    }

    private Block block(int ax, int y, int az, int toBasin) {
        if (y < 0) {
            return Blocks.SEA_LANTERN;
        }
        if (y > HEIGHT) {
            boolean isLamp = ax == 5 && az == 5 || Math.min(ax, az) == 0 && Math.max(ax, az) == 9;
            return isLamp ? Blocks.VERDANT_FROGLIGHT : Blocks.DARK_PRISMARINE;
        }
        if (!covers(ax, az)) {
            return y == 0 ? Blocks.DARK_PRISMARINE : wall(ax, y, az);
        }
        return y == 0 ? floor(ax, az, toBasin) : Blocks.AIR;
    }

    private static Block floor(int ax, int az, int toBasin) {
        if (toBasin <= BASIN_HALF) {
            return Blocks.WATER;
        }
        boolean isRing = Math.round(Math.hypot(ax, az)) == 4;
        return toBasin == BASIN_HALF + 1 ? Blocks.DARK_PRISMARINE : isRing ? Blocks.PRISMARINE_BRICKS : Blocks.CALCITE;
    }

    /** Dark pillars with a lamp each, and rougher stone between them where the water once stood. */
    private static Block wall(int ax, int y, int az) {
        double turn = Math.atan2(az, ax) / Math.TAU * PILLARS;
        if (Math.abs(turn - Math.round(turn)) < 0.14) {
            return y == 5 ? Blocks.VERDANT_FROGLIGHT : Blocks.DARK_PRISMARINE;
        }
        return y <= 3 ? Blocks.PRISMARINE : Blocks.PRISMARINE_BRICKS;
    }
}
