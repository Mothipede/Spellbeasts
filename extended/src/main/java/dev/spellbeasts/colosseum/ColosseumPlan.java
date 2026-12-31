package dev.spellbeasts.colosseum;

import java.lang.ref.SoftReference;
import java.util.ArrayDeque;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Every block of the colosseum, worked out once and forgotten when the game needs the memory. Counts from the middle of its floor. */
final class ColosseumPlan {
    static final int REACH = 80;
    static final int LOWEST = -52;
    static final int HIGHEST = 46;
    private static final int SIDE = 2 * REACH + 1;
    private static final int HEIGHT = HIGHEST - LOWEST;

    private static SoftReference<ColosseumPlan> last = new SoftReference<>(null);

    private final @Nullable BlockState[] blocks = new BlockState[SIDE * SIDE * HEIGHT];

    static synchronized ColosseumPlan get() {
        ColosseumPlan plan = last.get();
        if (plan == null) {
            plan = new ColosseumPlan();
            last = new SoftReference<>(plan);
        }
        return plan;
    }

    private ColosseumPlan() {
        IntStream.rangeClosed(-REACH, REACH).parallel().forEach(x -> {
            for (int z = -REACH; z <= REACH; z++) {
                for (int y = LOWEST; y < HIGHEST; y++) {
                    blocks[index(x, y, z)] = work(x, y, z);
                }
            }
        });
        dropLooseBlocks();
        FloatingRocks.addTo(this);
    }

    /** The walls break at random, which leaves crumbs that hang in the air. Whatever isn't joined to the ground goes. */
    private void dropLooseBlocks() {
        boolean[] holds = new boolean[blocks.length];
        ArrayDeque<BlockPos> next = new ArrayDeque<>();
        for (BlockPos pos : BlockPos.betweenClosed(-REACH, -1, -REACH, REACH, -1, REACH)) {
            if (at(pos.getX(), -1, pos.getZ()) != null) {
                next.add(pos.immutable());
            }
        }
        while (!next.isEmpty()) {
            BlockPos pos = next.pop();
            for (Direction side : Direction.values()) {
                BlockPos beside = pos.relative(side);
                int x = beside.getX(), y = beside.getY(), z = beside.getZ();
                if (y >= 0 && y < HIGHEST && isInside(x, z) && at(x, y, z) != null && !holds[index(x, y, z)]) {
                    holds[index(x, y, z)] = true;
                    next.push(beside);
                }
            }
        }
        for (int i = 0; i < blocks.length; i++) {
            if (!holds[i] && i % HEIGHT >= -LOWEST) {
                blocks[i] = null;
            }
        }
    }

    void set(int x, int y, int z, BlockState state) {
        blocks[index(x, y, z)] = state;
    }

    @Nullable BlockState at(int x, int y, int z) {
        return blocks[index(x, y, z)];
    }

    static boolean isInside(int x, int z) {
        return Math.abs(x) <= REACH && Math.abs(z) <= REACH;
    }

    private static int index(int x, int y, int z) {
        return ((x + REACH) * SIDE + z + REACH) * HEIGHT + y - LOWEST;
    }

    private static @Nullable BlockState work(int x, int y, int z) {
        if (y < 0) {
            Block ground = Ground.at(x, y, z);
            return ground == null ? null : ground.defaultBlockState();
        }
        int eighths = 0;
        int[] count = new int[Stone.values().length];
        Stone most = null;
        for (int i = 0; i < 8; i++) {
            // The middle of the arena is the middle of a block.
            double px = x - 0.25 + (i & 1) * 0.5, py = y + 0.25 + (i >> 2) * 0.5, pz = z - 0.25 + (i >> 1 & 1) * 0.5;
            Stone stone = Walls.at(px, py, pz);
            stone = stone == null ? Rubble.at(px, py, pz) : stone;
            if (stone != null) {
                eighths |= 1 << i;
                count[stone.ordinal()]++;
                most = most == null || count[stone.ordinal()] > count[most.ordinal()] ? stone : most;
            }
        }
        return most == null ? null : most.shaped(eighths);
    }
}
