package dev.spellbeasts.boss.oldcinder;

import dev.spellbeasts.boss.ArenaPlan;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import org.jspecify.annotations.Nullable;

/** A stone kiln, 27 across and 8 high, with blunt corners. Four copper tanks hang from the ceiling over four drains. */
final class OldCinderArena extends ArenaPlan {
    /** The middle of the lowest layer of each tank. */
    static final List<BlockPos> TANKS = List.of(new BlockPos(8, 6, 8), new BlockPos(8, 6, -8), new BlockPos(-8, 6, -8), new BlockPos(-8, 6, 8));
    static final int LEVER_HEIGHT = 2;
    private static final int TANK_HEIGHT = 6;
    /** The blunt corners begin where the distances from the middle along both axes add up to this. */
    static final int CORNER = 21;

    private static final int RADIUS = 13;
    private static final int HEIGHT = 8;

    OldCinderArena() {
        super(RADIUS, HEIGHT);
    }

    /** The post with the lever stands at the corner of the drain that points to the middle, out of the way of the wildfire run. */
    static BlockPos leverOf(BlockPos tank) {
        return new BlockPos(Integer.signum(tank.getX()) * 5, LEVER_HEIGHT, Integer.signum(tank.getZ()) * 5);
    }

    @Override
    protected boolean covers(double x, double z) {
        return super.covers(x, z) && Math.abs(x) + Math.abs(z) <= CORNER + 0.5;
    }

    @Override
    protected @Nullable BlockState blockAt(int x, int y, int z) {
        int ax = Math.abs(x);
        int az = Math.abs(z);
        boolean isDrain = Math.abs(ax - 8) <= 2 && Math.abs(az - 8) <= 2;
        if (y < 0) {
            // What one sees through the grates.
            return isDrain ? Blocks.DEEPSLATE_TILES.defaultBlockState() : null;
        }
        if (y == 0) {
            return isDrain ? Blocks.COPPER_GRATE.waxed().exposed().defaultBlockState() : floor(x, z);
        }
        if (y > HEIGHT) {
            // Warm light from above, where nobody can reach it.
            boolean isLamp = ax == 4 && az == 0 || ax == 0 && az == 4 || ax == 11 && az == 4 || ax == 4 && az == 11;
            return (isLamp ? Blocks.SHROOMLIGHT : Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState();
        }
        if (Math.max(ax, az) > RADIUS || ax + az > CORNER) {
            return wall(ax, y, az);
        }
        boolean isUnderTank = Math.abs(ax - 8) <= 1 && Math.abs(az - 8) <= 1;
        if (isUnderTank && y >= TANK_HEIGHT) {
            // Up to the ceiling, or someone could lie on top of a tank, out of his reach.
            return OldCinderModule.TANK_BLOCK.defaultBlockState();
        }
        if (ax == 5 && az == 5 && y == 1) {
            return Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();
        }
        if (ax == 5 && az == 5 && y == LEVER_HEIGHT) {
            return Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR);
        }
        return Blocks.AIR.defaultBlockState();
    }

    /** Light tuff, so that a black wolf stands out. Only the place where he wakes is burnt black. */
    private static BlockState floor(int x, int z) {
        int fromHisPlace = Math.abs(x) + Math.abs(z + 10);
        int pattern = Math.floorMod(x * 31 + z * 17 + x * z * 7, 5);
        if (fromHisPlace <= 2 || fromHisPlace <= 4 && pattern < 2) {
            return Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState();
        }
        return (pattern == 0 ? Blocks.POLISHED_TUFF : Blocks.TUFF_BRICKS).defaultBlockState();
    }

    private static BlockState wall(int ax, int y, int az) {
        boolean isPillar = Math.min(ax, az) % 4 == 0;
        if (y == 1) {
            return Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        }
        if (y == 5 && isPillar) {
            return Blocks.SHROOMLIGHT.defaultBlockState();
        }
        return (isPillar ? Blocks.POLISHED_BASALT : Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState();
    }
}
