package dev.spellbeasts.colosseum;

import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Pieces of the ground that broke off and hang beside the broken side of the colosseum. */
final class FloatingRocks {
    /** Degrees clockwise from the north, how far out, how high, and how wide. */
    private static final double[][] ROCKS = {
        {112, 72, -5, 3.6}, {121, 75, 3, 2.2}, {127, 70, -13, 2.8}, {140, 74, -8, 3.0}, {205, 73, -9, 2.6}, {213, 71, 1, 1.8},
        {222, 74, -4, 3.4}, {236, 73, -14, 2.4}, {63, 73, -12, 2.6}, {300, 74, -15, 2.2}};

    static void addTo(ColosseumPlan plan) {
        for (double[] rock : ROCKS) {
            double angle = rock[0] * Mth.DEG_TO_RAD, size = rock[3];
            int middleX = (int) Math.round(Math.sin(angle) * rock[1]), middleZ = (int) Math.round(-Math.cos(angle) * rock[1]);
            int middleY = (int) rock[2], reach = Mth.ceil(size * 1.8);
            for (int x = -reach; x <= reach; x++) {
                for (int z = -reach; z <= reach; z++) {
                    double wide = Math.sqrt(x * x + z * z) / size + 0.35 * Noise.at(middleX + x, middleY, middleZ + z, 2.5, 40);
                    // Flat on top and pointed below.
                    int deep = (int) Math.floor((1 - wide) * size * 1.7);
                    for (int y = 0; y >= -deep && wide < 1; y--) {
                        if (ColosseumPlan.isInside(middleX + x, middleZ + z)) {
                            Block block = y == 0 ? Blocks.RED_SANDSTONE : y >= -2 ? Blocks.DYED_TERRACOTTA.orange() : Blocks.DYED_TERRACOTTA.red();
                            plan.set(middleX + x, middleY + y, middleZ + z, block.defaultBlockState());
                        }
                    }
                }
            }
        }
    }

    private FloatingRocks() {
    }
}
