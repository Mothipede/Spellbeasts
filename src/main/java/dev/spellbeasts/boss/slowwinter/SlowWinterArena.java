package dev.spellbeasts.boss.slowwinter;

import dev.spellbeasts.boss.ArenaPlan;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * A round den of ice and spruce, 27 across and 8 high. Four campfires stand in rings of stone, far enough apart that the bear's
 * breath reaches only one of them at a time. The floor is grey, so that white frost can be read on it.
 */
final class SlowWinterArena extends ArenaPlan {
    static final int RADIUS = 13;
    private static final int HEIGHT = 8;
    private static final int FIRE_AT = 6;
    static final List<BlockPos> FIRES = List.of(new BlockPos(FIRE_AT, 1, FIRE_AT), new BlockPos(FIRE_AT, 1, -FIRE_AT),
            new BlockPos(-FIRE_AT, 1, -FIRE_AT), new BlockPos(-FIRE_AT, 1, FIRE_AT));

    private static final int PILLARS = 12;

    SlowWinterArena() {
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
        if (y < 0 || !covers(Math.max(ax - 1, 0), Math.max(az - 1, 0))) {
            return null;
        }
        return block(ax, y, az).defaultBlockState();
    }

    private Block block(int ax, int y, int az) {
        if (y > HEIGHT) {
            boolean isLamp = ax == 4 && az == 4 || Math.min(ax, az) == 0 && Math.max(ax, az) == 9;
            return isLamp ? Blocks.SEA_LANTERN : Blocks.PACKED_ICE;
        }
        if (!covers(ax, az)) {
            return y == 0 ? Blocks.STONE_BRICKS : wall(ax, y, az);
        }
        int toFire = Math.max(Math.abs(ax - FIRE_AT), Math.abs(az - FIRE_AT));
        if (y == 0) {
            return floor(ax, az, toFire);
        }
        return y == 1 && toFire == 0 ? Blocks.CAMPFIRE : Blocks.AIR;
    }

    /** Dark stone round each fire shows from afar where they are, also while one is out. */
    private static Block floor(int ax, int az, int toFire) {
        if (toFire <= 1) {
            return Blocks.COBBLED_DEEPSLATE;
        }
        return Math.floorMod(ax * 31 + az * 17 + ax * az * 7, 5) == 0 ? Blocks.STONE : Blocks.ANDESITE;
    }

    /** Spruce posts with a lamp each hold the ice back. */
    private static Block wall(int ax, int y, int az) {
        double turn = Math.atan2(az, ax) / Math.TAU * PILLARS;
        if (Math.abs(turn - Math.round(turn)) < 0.14) {
            return y == 5 ? Blocks.SEA_LANTERN : Blocks.STRIPPED_SPRUCE_LOG;
        }
        return y <= 2 ? Blocks.SPRUCE_PLANKS : Blocks.PACKED_ICE;
    }
}
