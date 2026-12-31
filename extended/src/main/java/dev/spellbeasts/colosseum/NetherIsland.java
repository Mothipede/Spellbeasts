package dev.spellbeasts.colosseum;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The Nether: dark rock split by glowing cracks, spikes of basalt, a crimson forest and what is left of a fortress. */
final class NetherIsland {
    private static final double HILLS = 2.5;

    static void build(IslandShape island) {
        island.rock(HILLS, 18, (x, down, z, inland) -> {
            double crack = Math.abs(island.noise(x, down * 0.6, z, 6, 6));
            boolean isForest = x + 0.6 * z > 1 + 3 * island.noise(x, 0, z, 5, 7);
            if (down == 1) {
                return isForest ? Blocks.CRIMSON_NYLIUM : crack < 0.09 ? Blocks.MAGMA_BLOCK : island.noise(x, 0, z, 4, 8) > 0.2 ? Blocks.BLACKSTONE : Blocks.NETHERRACK;
            }
            if (crack < 0.06 && !(isForest && down < 4)) {
                return Blocks.MAGMA_BLOCK;
            }
            double layer = down + 3 * island.noise(x, 0, z, 5, 9);
            return layer < 9 ? Blocks.NETHERRACK : layer < 14 ? Blocks.BLACKSTONE : Blocks.BASALT;
        });
        // Basalt, highest at the back and falling away to both sides.
        int[][] spikes = {{-9, -1, 21}, {-12, 2, 14}, {-7, -5, 15}, {-11, -5, 11}, {-13, 5, 8}, {-7, 2, 10}, {-10, -9, 7}};
        for (int[] spike : spikes) {
            spike(island, spike[0], spike[1], spike[2]);
        }
        fungus(island, 3, -10, 13);
        fungus(island, 11, -6, 8);
        fungus(island, 0, 14, 7);
        fortress(island);
        glowstone(island, 4, 2, 4);
        glowstone(island, -6, 5, 3);
        plants(island);
    }

    private static void spike(IslandShape island, int x, int z, int height) {
        int foot = island.top(x, z, HILLS);
        BlockState basalt = Blocks.POLISHED_BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                double reach = 1 - Math.sqrt(dx * dx + dz * dz) / 2.6;
                if (reach > 0) {
                    int up = (int) (height * Math.pow(reach, 0.8) + 2 * island.chance(x + dx, 0, z + dz, 10));
                    for (int y = -4; y < up; y++) {
                        island.set(x + dx, foot + y, z + dz, dx == 0 && dz == 0 ? basalt : Blocks.BASALT.defaultBlockState());
                    }
                }
            }
        }
    }

    private static void fungus(IslandShape island, int x, int z, int height) {
        int foot = island.top(x, z, HILLS);
        Vec3 top = new Vec3(x + 0.5, foot + height, z + 0.5);
        island.log(Blocks.CRIMSON_STEM, new Vec3(x + 0.5, foot - 1, z + 0.5), top, height > 9 ? 1 : 0.5);
        double wide = height * 0.42;
        island.leaves(Blocks.NETHER_WART_BLOCK, top, wide, wide * 0.7);
        // Lights in the cap, and vines from its rim.
        for (int i = 0; i < height; i++) {
            double angle = i * 2.4;
            int lx = x + (int) Math.round(Math.cos(angle) * wide * 0.8), lz = z + (int) Math.round(Math.sin(angle) * wide * 0.8);
            int y = foot + height + (i % 3 - 1);
            if (island.at(lx, y, lz) != null) {
                if (i % 2 == 0) {
                    island.set(lx, y, lz, Blocks.SHROOMLIGHT);
                }
                while (island.at(lx, y, lz) != null) {
                    y--;
                }
                for (int down = 0; down < 2 + i % 4; down++) {
                    island.setIfFree(lx, y - down, lz, (down == 1 + i % 4 ? Blocks.WEEPING_VINES : Blocks.WEEPING_VINES_PLANT).defaultBlockState());
                }
            }
        }
    }

    /** Two pillars and the arch between them, open towards the arena. One pillar is broken off above. */
    private static void fortress(IslandShape island) {
        int foot = Math.min(island.top(4, 0, HILLS), island.top(4, 8, HILLS));
        for (int dx = 0; dx < 3; dx++) {
            int x = 3 + dx;
            for (int dz = 0; dz < 3; dz++) {
                wall(island, x, foot, -1 + dz, 13);
                wall(island, x, foot, 7 + dz, 10 - dz - dx / 2);
            }
            for (int z = 2; z <= 6; z++) {
                island.set(x, foot + 7, z, Blocks.NETHER_BRICKS);
                if (z == 2 || z == 6) {
                    island.set(x, foot + 6, z, Blocks.NETHER_BRICKS);
                }
                if (z < 5) {
                    island.set(x, foot + 8, z, Blocks.RED_NETHER_BRICKS);
                }
            }
        }
    }

    private static void wall(IslandShape island, int x, int foot, int z, int height) {
        for (int y = -4; y < height; y++) {
            island.set(x, foot + y, z, y == 5 || y == 0 ? Blocks.RED_NETHER_BRICKS : Blocks.NETHER_BRICKS);
        }
    }

    private static void glowstone(IslandShape island, int x, int z, int size) {
        int y = 0;
        while (island.at(x, y, z) != null || y > -4) {
            y--;
        }
        for (int dx = -size; dx <= size; dx++) {
            for (int dz = -size; dz <= size; dz++) {
                double far = Math.sqrt(dx * dx + dz * dz) + island.chance(x + dx, y, z + dz, 11);
                int under = y + 3;
                while (island.at(x + dx, under, z + dz) != null) {
                    under--;
                }
                for (int down = 0; down < (size - far) * 1.3 && under < y + 3; down++) {
                    island.setIfFree(x + dx, under - down, z + dz, Blocks.GLOWSTONE.defaultBlockState());
                }
            }
        }
    }

    private static void plants(IslandShape island) {
        for (int x = -24; x <= 24; x++) {
            for (int z = -24; z <= 24; z++) {
                int top = island.top(x, z, HILLS);
                BlockState ground = island.at(x, top - 1, z);
                if (ground != null && ground.is(Blocks.CRIMSON_NYLIUM) && island.chance(x, 0, z, 12) < 0.3) {
                    Block plant = island.chance(x, 1, z, 12) < 0.2 ? Blocks.CRIMSON_FUNGUS : Blocks.CRIMSON_ROOTS;
                    island.setIfFree(x, top, z, plant.defaultBlockState());
                }
            }
        }
    }

    private NetherIsland() {
    }
}
