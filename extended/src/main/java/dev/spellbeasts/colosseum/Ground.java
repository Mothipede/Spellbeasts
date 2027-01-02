package dev.spellbeasts.colosseum;

import dev.spellbeasts.bookwild.RuinBlocks;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

/** What the colosseum stands on: the red sand of the arena, the ground around the walls and the rock that floats below it all. */
final class Ground {
    /** Where the forecourt of the south gate ends. */
    static final double COURT_END = 77;
    private static final double COURT_WIDTH = 9;
    /** Whoever steps over this ring wakes the boss. */
    static final double WAKING_RING = 27;
    private static final double INNER_RING = 14;
    private static final double MEDAL = 9;
    private static final int ISLANDS = 6;

    /** The bands of the badlands, from the top down, each two or three blocks thick. */
    private static final Block[] BANDS = {
        Blocks.RED_SANDSTONE, Blocks.DYED_TERRACOTTA.orange(), Blocks.DYED_TERRACOTTA.orange(), Blocks.DYED_TERRACOTTA.white(), Blocks.DYED_TERRACOTTA.orange(), Blocks.TERRACOTTA,
        Blocks.DYED_TERRACOTTA.red(), Blocks.DYED_TERRACOTTA.red(), Blocks.TERRACOTTA, Blocks.DYED_TERRACOTTA.lightGray(), Blocks.TERRACOTTA, Blocks.DYED_TERRACOTTA.brown(),
        Blocks.DYED_TERRACOTTA.brown(), Blocks.DYED_TERRACOTTA.brown()};

    /** The block here, below the floor, or null. @param y below 0, where -1 is what one walks on */
    static @Nullable Block at(int x, int y, int z) {
        double r = Math.sqrt(x * x + z * z);
        double inland = inland(x, z, r);
        if (inland < 0) {
            return null;
        }
        // Steep at the edge, then bulging down to a few hanging tips.
        double depth = 3 + 30 * (1 - Math.pow(1 - Math.min(1, inland / 60), 1.7)) + 5 * Noise.at(x, 0, z, 11, 10)
            + 12 * Math.max(0, Noise.at(x, 0, z, 7, 11) - 0.25) + 2 * Noise.at(x, 0, z, 3, 12);
        depth = Math.min(depth, 1 + inland * 3.2);
        if (-y > Math.max(1, depth)) {
            return null;
        }
        if (y == -1) {
            return surface(x, z, r);
        }
        if (y >= -3) {
            return Blocks.RED_SANDSTONE;
        }
        int band = Mth.floor((-y - 3 + 1.5 * Noise.at(x, 0, z, 18, 13)) / 2.6);
        return BANDS[Math.clamp(band, 0, BANDS.length - 1)];
    }

    /** How far from the edge, or below 0 for beyond it. */
    private static double inland(int x, int z, double r) {
        double ragged = 2.5 * Noise.at(x, 0, z, 9, 14) + 1.2 * Noise.at(x, 0, z, 3, 15);
        double round = 62 - r + ragged;
        double court = z > 0 ? Math.min(COURT_END - z, COURT_WIDTH + 3 - Math.abs(x)) + ragged * 0.6 : -1;
        return Math.max(round, court);
    }

    private static Block surface(int x, int z, double r) {
        // The wind has blown sand over a part of every pavement.
        double sand = Noise.at(x, 0, z, 7, 16) + 0.35 * Noise.at(x, 0, z, 2.5, 17);
        if (r < Walls.INNER_FACE - 1.5) {
            Block inlay = inlay(x, z, r, sand);
            // Between the inlays the sand is thin in places, and the rock shows.
            return inlay != null ? inlay : sand < -0.55 ? Blocks.SMOOTH_RED_SANDSTONE : Blocks.RED_SAND;
        }
        if (r < Walls.OUTER_FACE + 0.5) {
            boolean isKerb = r < Walls.INNER_FACE;
            return isKerb ? Blocks.SMOOTH_SANDSTONE : sand > 0.3 ? Blocks.RED_SAND : Blocks.CUT_RED_SANDSTONE;
        }
        boolean isRoad = z > 0 && Math.abs(x) < 4 + 0.8 * Noise.at(0, 0, z, 3, 18);
        if (isRoad && sand < 0.5) {
            return Math.abs(x) >= 3 ? Blocks.SMOOTH_SANDSTONE : Blocks.CUT_SANDSTONE;
        }
        return sand > -0.3 ? Blocks.RED_SAND : Blocks.RED_SANDSTONE;
    }

    /** Pale stone let into the floor: two rings, a line towards each island, and a star with a point for each in the middle. */
    private static @Nullable Block inlay(int x, int z, double r, double sand) {
        double turn = Math.IEEEremainder(Math.atan2(x, -z) - Math.PI / ISLANDS, Mth.TWO_PI / ISLANDS);
        double aside = Math.abs(Math.sin(turn)) * r, along = Math.cos(turn) * r;
        double toRing = Math.abs(r - WAKING_RING);
        // Always clear of sand, because this is the line that matters.
        if (toRing < 2) {
            return toRing <= 1 ? RuinBlocks.SMOOTH_BLACK_STONE : Blocks.SMOOTH_SANDSTONE;
        }
        if (sand > 0.65 && r > MEDAL + 1) {
            return null;
        }
        if (r > INNER_RING - 1.5 && r < INNER_RING + 1) {
            return Blocks.SMOOTH_SANDSTONE;
        }
        if (r > INNER_RING && r < WAKING_RING) {
            return aside < 1.5 ? Blocks.CUT_SANDSTONE : null;
        }
        if (r < MEDAL + 1) {
            boolean isStar = aside < (MEDAL - along) * 0.45;
            // Or the points to the left and right would end in a long straight edge.
            boolean isStep = Math.abs(x) == 5 && Math.abs(z) >= 2 && Math.abs(z) <= 3;
            return r >= MEDAL || isStar || isStep ? Blocks.SMOOTH_SANDSTONE : RuinBlocks.SMOOTH_BLACK_STONE;
        }
        return null;
    }

    private Ground() {
    }
}
