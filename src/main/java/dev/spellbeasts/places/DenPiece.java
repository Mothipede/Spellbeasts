package dev.spellbeasts.places;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.item.BoundBeast;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The den of a beast: a heap of rock with a dark mouth, bones in front of it, and what this kind of beast leaves about. The
 * beast is at home, a level stronger than others here, and by day too. Behind it lies the pack of somebody who came before.
 *
 * <p>The mouth is at low z.
 */
final class DenPiece extends PlacePiece {
    private static final int HEIGHT = 12;
    private static final int MIDDLE = 6;
    /** How far the rock reaches from its middle across, up and ahead, for each look: a mound, a crag, a root-bound hill, a gate. */
    private static final double[][] ROCKS = {{6.4, 6, 5.4}, {5, 10.5, 5.2}, {6.4, 5, 5.4}, {5.4, 5.6, 5.2}};
    private static final double ROCK_MIDDLE = 7.4;
    private static final int STAY_WITHIN = 12;
    /** What tells the beast: two blocks for the walls and the floor. Any other beast only has its bones. */
    private static final Map<String, List<Block>> SIGNS = Map.of(
            "emberwolf", List.of(Blocks.MAGMA_BLOCK, Blocks.COAL_BLOCK),
            "razorback", List.of(Blocks.PACKED_MUD, Blocks.MUDDY_MANGROVE_ROOTS),
            "stormheron", List.of(Blocks.LAPIS_BLOCK, Blocks.PRISMARINE),
            "anvilback", List.of(Blocks.RAW_IRON_BLOCK, Blocks.CRACKED_STONE_BRICKS),
            "mending_stag", List.of(Blocks.MOSS_BLOCK, Blocks.ROOTED_DIRT),
            "goldwing", List.of(Blocks.HAY_BLOCK, Blocks.RAW_GOLD_BLOCK),
            "rimehare", List.of(Blocks.BLUE_ICE, Blocks.PACKED_ICE),
            "leadtoad", List.of(Blocks.MUD, Blocks.DRIED_KELP_BLOCK),
            "hushmoth", List.of(Blocks.BROWN_MUSHROOM_BLOCK, Blocks.MYCELIUM));

    /** What the rock here is made of: mostly the first, some of the second, and the third on top. */
    private record Rock(Block main, Block other, Block cap) {
        static Rock of(Holder<Biome> biome) {
            if (biome.is(BiomeTags.IS_BADLANDS)) {
                return new Rock(Blocks.RED_SANDSTONE, Blocks.TERRACOTTA, Blocks.RED_SAND);
            }
            if (biome.is(Biomes.DESERT)) {
                return new Rock(Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.SAND);
            }
            // Bare in the cold: the snow that falls there is enough, and with more of it a den looks like an igloo.
            return biome.value().getBaseTemperature() < 0.2F ? new Rock(Blocks.STONE, Blocks.ANDESITE, Blocks.STONE)
                    : new Rock(Blocks.STONE, Blocks.MOSSY_COBBLESTONE, Blocks.GRASS_BLOCK);
        }

        /** In patches rather than as a chequered mix. */
        Block at(int x, int y, int z) {
            return Math.floorMod(x / 2 * 7 + y / 2 * 5 + z / 2 * 3, 4) == 0 ? other : main;
        }
    }

    DenPiece(BlockPos corner, Direction facing, int look) {
        super(Places.DEN, corner, HEIGHT, facing, look);
    }

    DenPiece(CompoundTag tag) {
        super(Places.DEN, tag);
    }

    @Override
    protected void build(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        Holder<Biome> biome = level.getBiome(world(MIDDLE, 0, MIDDLE));
        List<BeastType<?>> local = BeastTypes.onLandIn(biome);
        if (local.isEmpty()) {
            return;
        }
        BeastType<?> beast = local.get(random.nextInt(local.size()));
        Rock rock = Rock.of(biome);
        heap(level, chunk, random, rock);
        switch (look) {
            case 2 -> deadTree(level, chunk, Wood.of(biome));
            case 3 -> gate(level, chunk, rock);
            default -> { }
        }
        hollow(level, chunk, random);
        traces(level, chunk, random, SIGNS.getOrDefault(beast.id().getPath(), List.of(Blocks.BONE_BLOCK)));
        loot(level, chunk, random, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, BACK), Places.loot("beast_den"), MIDDLE + 2, 0, 9);
        int beastLevel = Math.min(BoundBeast.MAX_LEVEL, BeastEntity.wildLevel(level, world(MIDDLE, 0, 2)) + 1);
        settle(level, chunk, beast.entity(), beastLevel, MIDDLE, Math.max(0, surface(level, chunk, MIDDLE, 2)), 2,
                owner -> owner.setHomeTo(world(MIDDLE, 0, 4), STAY_WITHIN));
    }

    private void heap(WorldGenLevel level, BoundingBox chunk, RandomSource random, Rock rock) {
        double[] size = ROCKS[look];
        int shape = random.nextInt(100);
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                double across = Math.pow((x - MIDDLE) / size[0], 2) + Math.pow((z - ROCK_MIDDLE) / size[2], 2);
                // Whole blocks of rock stand out or sink in. The same for a whole column, or stones would hang in the air.
                double bump = Math.floorMod((x + shape) / 3 * 5 + (z + shape) / 2 * 11, 4) - 1.5;
                double height = across >= 1 ? 0 : size[1] * Math.sqrt(1 - across) + bump;
                int top = (int) Math.round(height);
                if (top < 1) {
                    continue;
                }
                if (x >= MIDDLE - 2 && x <= MIDDLE + 2 && z >= 4 && z <= 10) {
                    // Always a roof over the room.
                    top = Math.max(top, 5);
                }
                for (int y = 0; y < top; y++) {
                    put(level, chunk, y == top - 1 && across < 0.75 ? rock.cap() : rock.at(x, y, z), x, y, z);
                }
                fillColumnDown(level, rock.main().defaultBlockState(), x, -1, z, chunk);
            }
        }
    }

    /** A tree that died on top of the hill: a leaning trunk with bare limbs, and roots down to both sides of the mouth. */
    private void deadTree(WorldGenLevel level, BoundingBox chunk, Wood wood) {
        int[][] trunk = {{6, 4, 8}, {6, 5, 8}, {6, 6, 8}, {5, 7, 8}, {5, 8, 8}, {5, 9, 7}, {4, 10, 7}, {4, 11, 7}};
        int[][] limbs = {{7, 7, 8}, {8, 8, 8}, {9, 9, 8}, {4, 9, 8}, {3, 9, 9}, {5, 10, 6}, {5, 11, 5}};
        int[][] roots = {{4, 4, 7}, {4, 4, 6}, {3, 3, 5}, {3, 2, 4}, {3, 1, 3}, {3, 0, 2}, {8, 4, 7}, {8, 4, 6}, {9, 3, 5}, {9, 2, 4}, {9, 1, 3}, {9, 0, 2}};
        for (int[][] part : new int[][][] {trunk, limbs, roots}) {
            for (int[] at : part) {
                put(level, chunk, wood.bark(), at[0], at[1], at[2]);
            }
        }
        for (int x : new int[] {3, 9}) {
            fillColumnDown(level, wood.bark().defaultBlockState(), x, -1, 2, chunk);
        }
    }

    /** Two tall stones that lean together over the mouth. */
    private void gate(WorldGenLevel level, BoundingBox chunk, Rock rock) {
        for (int side : new int[] {-1, 1}) {
            for (int y = 0; y < 8; y++) {
                int x = MIDDLE + side * (y < 3 ? 4 : y < 5 ? 3 : y < 7 ? 2 : 1);
                fill(level, chunk, rock.at(x, y, 0), x, y, 2, x, y, 3);
                if (y < 4) {
                    put(level, chunk, rock.other(), x - side, y, 3);
                }
            }
            for (int z = 2; z <= 3; z++) {
                fillColumnDown(level, rock.main().defaultBlockState(), MIDDLE + side * 4, -1, z, chunk);
                fillColumnDown(level, rock.main().defaultBlockState(), MIDDLE + side * 3, -1, z, chunk);
            }
        }
    }

    /** A way in, three wide and three high, and a room behind it that is wide enough to fight in and narrower at the top. */
    private void hollow(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        generateAirBox(level, chunk, MIDDLE - 1, 0, 1, MIDDLE + 1, 2, 9);
        generateAirBox(level, chunk, MIDDLE - 2, 0, 6, MIDDLE + 2, 1, 9);
        generateAirBox(level, chunk, MIDDLE - 1, 3, 5, MIDDLE + 1, 3, 7);
        for (int x = MIDDLE - 2; x <= MIDDLE + 2; x++) {
            for (int z = 2; z <= 9; z++) {
                if (z >= 6 || Math.abs(x - MIDDLE) < 2) {
                    Block floor = random.nextInt(3) == 0 ? Blocks.GRAVEL : Blocks.PACKED_MUD;
                    put(level, chunk, floor, x, -1, z);
                    fillColumnDown(level, Blocks.COBBLESTONE.defaultBlockState(), x, -2, z, chunk);
                }
            }
        }
    }

    /** Bones before the mouth, and the signs of the beast at its sides and where it sleeps. */
    private void traces(WorldGenLevel level, BoundingBox chunk, RandomSource random, List<Block> signs) {
        BlockState bone = Blocks.BONE_BLOCK.defaultBlockState();
        drop(level, chunk, bone.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), 3, 1);
        drop(level, chunk, bone.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), 2, 1);
        drop(level, chunk, bone, 10, 0);
        drop(level, chunk, bone, 10, 0);
        for (int x = MIDDLE - 2; x <= MIDDLE + 2; x++) {
            for (int z = 0; z < 2; z++) {
                if (random.nextInt(4) > 0) {
                    tread(level, chunk, random, x, z);
                }
            }
        }
        Block first = signs.getFirst();
        Block second = signs.getLast();
        // Set into the walls of the way in and the floor of the room, so that they never bar the way.
        put(level, chunk, first, MIDDLE - 2, 0, 3);
        put(level, chunk, first, MIDDLE + 2, 1, 4);
        put(level, chunk, second, MIDDLE - 2, 1, 4);
        put(level, chunk, second, MIDDLE + 2, 0, 3);
        for (int[] at : new int[][] {{4, 9}, {5, 9}, {4, 8}, {6, 9}, {7, 7}}) {
            put(level, chunk, random.nextInt(3) == 0 ? second : first, at[0], -1, at[1]);
        }
        put(level, chunk, first, MIDDLE - 2, 0, 9);
        placeBlock(level, bone.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), MIDDLE - 1, 0, 9, chunk);
    }
}