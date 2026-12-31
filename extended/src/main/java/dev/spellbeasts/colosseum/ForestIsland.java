package dev.spellbeasts.colosseum;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Forests, jungles and grasslands: a clump of trees under one old giant, with vines that hang over the edge. */
final class ForestIsland {
    private static final double HILLS = 2.2;

    static void build(IslandShape island) {
        island.rock(HILLS, 17, (x, down, z, inland) -> {
            double patch = island.noise(x, 0, z, 5, 6);
            if (down == 1) {
                return patch > 0.45 ? Blocks.MOSS_BLOCK : patch < -0.55 ? Blocks.PODZOL : Blocks.GRASS_BLOCK;
            }
            if (down <= 3 + patch) {
                return patch > 0.3 ? Blocks.ROOTED_DIRT : Blocks.DIRT;
            }
            double layer = down + 2 * island.noise(x, 0, z, 6, 7);
            return layer < 8 ? patch > 0.2 ? Blocks.MOSSY_COBBLESTONE : Blocks.STONE : layer < 13 ? Blocks.STONE : Blocks.ANDESITE;
        });
        giant(island);
        tree(island, 11, 7, 9, Blocks.OAK_LOG, Blocks.OAK_LEAVES);
        tree(island, 6, -11, 11, Blocks.JUNGLE_LOG, Blocks.JUNGLE_LEAVES);
        tree(island, -12, 6, 8, Blocks.BIRCH_LOG, Blocks.BIRCH_LEAVES);
        tree(island, -4, 14, 7, Blocks.OAK_LOG, Blocks.OAK_LEAVES);
        tree(island, -7, -13, 7, Blocks.BIRCH_LOG, Blocks.BIRCH_LEAVES);
        plants(island);
        vines(island);
    }

    /** Leans over, with roots that grip the ground and branches on all sides. */
    private static void giant(IslandShape island) {
        int foot = island.top(-3, -2, HILLS);
        Vec3 start = new Vec3(-3, foot - 1, -2), bend = new Vec3(-4, foot + 9, -1), top = new Vec3(-1, foot + 18, 1);
        island.log(Blocks.DARK_OAK_LOG, start, bend, 2.1);
        island.log(Blocks.DARK_OAK_LOG, bend, top, 1.3);
        for (int i = 0; i < 6; i++) {
            double angle = i * Math.PI / 3 + 0.4;
            Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            island.log(Blocks.DARK_OAK_WOOD, start.add(0, 3, 0), start.add(out.scale(5.5)).add(0, 0.5, 0), 0.8);
            Vec3 from = i % 2 == 0 ? bend.lerp(top, 0.3) : bend.lerp(top, 0.75);
            Vec3 end = from.add(out.scale(7)).add(0, 3 + i % 3, 0);
            island.log(Blocks.DARK_OAK_LOG, from, end, 0.7);
            island.leaves(Blocks.DARK_OAK_LEAVES, end, 4.2, 2.6);
        }
        island.leaves(Blocks.DARK_OAK_LEAVES, top.add(0, 2, 0), 5.5, 3.5);
    }

    private static void tree(IslandShape island, int x, int z, int height, Block log, Block leaves) {
        int foot = island.top(x, z, HILLS);
        Vec3 top = new Vec3(x + 0.5, foot + height, z + 0.5);
        island.log(log, new Vec3(x + 0.5, foot - 1, z + 0.5), top, 0.5);
        island.leaves(leaves, top.add(0, 0.5, 0), 3.1, 2.4);
        island.leaves(leaves, top.add(1.5, -2, -1), 2.3, 1.5);
        island.leaves(leaves, top.add(-1, -2.5, 1.5), 2.1, 1.4);
    }

    private static void plants(IslandShape island) {
        List<Block> flowers = List.of(Blocks.POPPY, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY);
        for (int x = -24; x <= 24; x++) {
            for (int z = -24; z <= 24; z++) {
                int top = island.top(x, z, HILLS);
                BlockState ground = island.at(x, top - 1, z);
                if (island.inland(x, z) < 0 || ground == null || !(ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.MOSS_BLOCK) || ground.is(Blocks.PODZOL))) {
                    continue;
                }
                double chance = island.chance(x, 0, z, 8), meadow = island.noise(x, 0, z, 4, 9);
                if (chance < 0.3 + 0.35 * meadow) {
                    island.setIfFree(x, top, z, (ground.is(Blocks.PODZOL) ? Blocks.FERN : Blocks.SHORT_GRASS).defaultBlockState());
                } else if (meadow > 0.35 && chance > 0.9) {
                    island.setIfFree(x, top, z, flowers.get(Math.min(2, (int) ((chance - 0.9) * 30))).defaultBlockState());
                }
            }
        }
    }

    /** Down from the edge of the ground and from the lowest leaves. */
    private static void vines(IslandShape island) {
        for (BlockPos pos : BlockPos.betweenClosed(-24, -5, -24, 24, 24, 24)) {
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            if (island.at(x, y, z) != null) {
                continue;
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockState beside = island.at(x + side.getStepX(), y, z + side.getStepZ());
                if (beside == null || !beside.is(Blocks.GRASS_BLOCK) && !beside.is(Blocks.DIRT) && !beside.is(Blocks.MOSS_BLOCK) && !beside.is(Blocks.ROOTED_DIRT)
                    && !beside.is(Blocks.DARK_OAK_LEAVES) && !beside.is(Blocks.JUNGLE_LEAVES)) {
                    continue;
                }
                if (island.chance(x, y, z, 10) < (y > 3 ? 0.10 : 0.28)) {
                    BlockState vine = Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(side), true);
                    int length = 3 + (int) (9 * island.chance(x, 0, z, 11));
                    for (int down = 0; down < length && island.at(x, y - down, z) == null; down++) {
                        island.set(x, y - down, z, vine);
                    }
                    break;
                }
            }
        }
    }

    private ForestIsland() {
    }
}
