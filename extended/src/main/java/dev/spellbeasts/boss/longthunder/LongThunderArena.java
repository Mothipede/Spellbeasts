package dev.spellbeasts.boss.longthunder;

import dev.spellbeasts.boss.Arena;
import dev.spellbeasts.boss.ArenaPlan;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** A flat roof under the open sky, 29 across, with a low wall. Four rods stand on it, each with a small cloud above. */
final class LongThunderArena extends ArenaPlan {
    static final int RODS = 4;
    static final int RADIUS = 14;
    /** The bird flies 5 up and is 3.4 tall. */
    static final int HEIGHT = 10;

    private static final int WALL_HEIGHT = 4;
    private static final int CLOUD_HEIGHT = 7;
    /** Once around. The first belongs to rod 1. */
    private static final List<BlockPos> RODS_AT = List.of(new BlockPos(-6, 1, -6), new BlockPos(6, 1, -6), new BlockPos(6, 1, 6), new BlockPos(-6, 1, 6));

    LongThunderArena() {
        super(RADIUS, HEIGHT);
    }

    /** Where this rod stands in the world. */
    static BlockPos rod(Arena arena, int number) {
        BlockPos rod = RODS_AT.get(number - 1);
        return arena.at(rod.getX(), rod.getY(), rod.getZ());
    }

    static BlockPos cloud(Arena arena, int number) {
        return rod(arena, number).above(CLOUD_HEIGHT - 1);
    }

    @Override
    protected @Nullable BlockState blockAt(int x, int y, int z) {
        int ax = Math.abs(x);
        int az = Math.abs(z);
        if (y < 0) {
            return null;
        }
        if (y == 0) {
            return floor(ax, az);
        }
        if (Math.max(ax, az) > RADIUS) {
            return y <= WALL_HEIGHT ? wall(Math.min(ax, az), y) : null;
        }
        if (y > HEIGHT) {
            return null;
        }
        int rod = RODS_AT.indexOf(new BlockPos(x, 1, z)) + 1;
        if (rod > 0 && y == 1) {
            return LongThunderModule.ROD.defaultBlockState().setValue(StormRodBlock.NUMBER, rod);
        }
        if (rod > 0 && y == CLOUD_HEIGHT) {
            return LongThunderModule.CLOUD.defaultBlockState().setValue(StormRodBlock.NUMBER, rod);
        }
        return Blocks.AIR.defaultBlockState();
    }

    /** Dark enough that every mark shows. Copper runs from each rod to the middle, the way the bolt goes. */
    private static BlockState floor(int ax, int az) {
        if (ax == az && ax <= 6) {
            return Blocks.CUT_COPPER.waxed().weathered().defaultBlockState();
        }
        Block stone = (ax / 3 + az / 3) % 2 == 0 ? Blocks.TUFF_BRICKS : Blocks.POLISHED_TUFF;
        return stone.defaultBlockState();
    }

    /** @param along how far from the middle of this wall */
    private static BlockState wall(int along, int y) {
        boolean isPillar = along % 5 == 0;
        if (isPillar && y == 3) {
            // Light for the night, too high to stand in the way of a mark.
            return Blocks.SEA_LANTERN.defaultBlockState();
        }
        return (isPillar || y == WALL_HEIGHT ? Blocks.CHISELED_TUFF_BRICKS : Blocks.TUFF_BRICKS).defaultBlockState();
    }
}
