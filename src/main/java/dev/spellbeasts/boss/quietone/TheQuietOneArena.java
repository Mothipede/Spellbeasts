package dev.spellbeasts.boss.quietone;

import dev.spellbeasts.boss.ArenaPlan;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * A round reading room, 27 across and 8 high. A bell hangs in each quarter, and a pale ring in the floor shows how far it
 * reaches. The lamp over a bell burns while the bell can be rung.
 */
final class TheQuietOneArena extends ArenaPlan {
    /** From the middle to each bell, along both axes. */
    private static final int BELL_AT = 6;
    private static final int BELL_HEIGHT = 3;
    static final List<BlockPos> BELLS = List.of(new BlockPos(BELL_AT, BELL_HEIGHT, BELL_AT), new BlockPos(BELL_AT, BELL_HEIGHT, -BELL_AT),
            new BlockPos(-BELL_AT, BELL_HEIGHT, -BELL_AT), new BlockPos(-BELL_AT, BELL_HEIGHT, BELL_AT));
    /** How far along the floor a bell reaches. The ring on the floor is one block wide with this in its middle. */
    static final double REACH = 6.5;

    private static final int RADIUS = 13;
    private static final int HEIGHT = 8;
    /** The two pillars stand this far from the middle, to the left and right of the door. */
    private static final int PILLAR_AT = 10;

    /** Where candles stand. */
    static final List<BlockPos> CANDLES = findCandles();

    TheQuietOneArena() {
        super(RADIUS, HEIGHT);
    }

    private static List<BlockPos> findCandles() {
        List<BlockPos> found = new ArrayList<>();
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                if (candlesAt(Math.abs(x), Math.abs(z)) > 0) {
                    found.add(new BlockPos(x, 1, z));
                }
            }
        }
        return List.copyOf(found);
    }

    /** So many, and so placed, that the moth always has a flame nearby that leans away from it. */
    private static int candlesAt(int ax, int az) {
        int far = Math.max(ax, az);
        int near = Math.min(ax, az);
        if (far == 4 && near == 0 || far == 10 && near == 4) {
            return 3;
        }
        if (far == 9 && near == 9) {
            return 4;
        }
        // In the dark corners behind the pillars.
        return ax == 12 && az == 0 ? 2 : 0;
    }

    @Override
    protected boolean covers(double x, double z) {
        return x * x + z * z <= (RADIUS + 0.5) * (RADIUS + 0.5);
    }

    @Override
    protected @Nullable BlockState blockAt(int x, int y, int z) {
        int ax = Math.abs(x);
        int az = Math.abs(z);
        boolean isInside = covers(x, z);
        if (y < 0 || !isInside && !covers(Math.max(ax - 1, 0), Math.max(az - 1, 0))) {
            return null;
        }
        if (!isInside) {
            return wall(ax, y, az).defaultBlockState();
        }
        if (y == 0) {
            boolean isRing = Math.abs(Math.hypot(ax - BELL_AT, az - BELL_AT) - REACH) < 0.5;
            return (isRing ? Blocks.PALE_OAK_PLANKS : Blocks.DARK_OAK_PLANKS).defaultBlockState();
        }
        if (y > HEIGHT) {
            return Blocks.DARK_OAK_PLANKS.defaultBlockState();
        }
        if (Math.abs(ax - PILLAR_AT) <= 1 && az <= 1) {
            boolean isCorner = ax != PILLAR_AT && az == 1;
            return (isCorner ? Blocks.DARK_OAK_LOG : Blocks.BOOKSHELF).defaultBlockState();
        }
        if (ax == BELL_AT && az == BELL_AT && y >= BELL_HEIGHT) {
            return bell(y);
        }
        int candles = y == 1 ? candlesAt(ax, az) : 0;
        return candles == 0 ? Blocks.AIR.defaultBlockState()
                : Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, candles).setValue(CandleBlock.LIT, true);
    }

    /** A bell under its lamp, on a chain from the ceiling. */
    private static BlockState bell(int y) {
        return switch (y - BELL_HEIGHT) {
            case 0 -> TheQuietOneModule.BELL_BLOCK.defaultBlockState();
            case 1 -> Blocks.COPPER_BULB.waxed().weathered().defaultBlockState().setValue(CopperBulbBlock.LIT, true);
            default -> Blocks.IRON_CHAIN.defaultBlockState();
        };
    }

    /** Shelves between posts, on a wooden base. */
    private static Block wall(int ax, int y, int az) {
        if (Math.min(ax, az) % 5 == 2) {
            return Blocks.DARK_OAK_LOG;
        }
        return y <= 1 || y >= HEIGHT ? Blocks.DARK_OAK_PLANKS : Blocks.BOOKSHELF;
    }
}
