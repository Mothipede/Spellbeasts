package dev.spellbeasts.lair;

import dev.spellbeasts.beast.BeastGroup;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalInt;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * A witch's cave under the swamp. One goes in through a crooked tent of sticks and hides, and down to a round cave that is half
 * under water. A pond lies on its roof and seeps through, but the roof is closed, or one could shoot the beast from above.
 */
final class SwampLair extends LairDesign {
    private static final StructurePieceType PIECE = Lairs.piece("lair_swamp", Piece::new);
    /**
     * Biomes O' Plenty has only small swamps, mostly between hills or deep under water, so there it searches a wider area. Then its
     * structure set is another one too, in {@code with_biomes_o_plenty}, which leaves room for that.
     */
    private static final boolean SWAMPS_ARE_SMALL = FabricLoader.getInstance().isModLoaded("biomesoplenty");

    SwampLair() {
        super("swamp", BeastGroup.SWAMP);
    }

    @Override
    protected OptionalInt height(Site site) {
        int[] heights = new int[9];
        for (int i = 0; i < 9; i++) {
            int across = -16 + 16 * (i % 3);
            int in = -8 + 24 * (i / 3);
            heights[i] = site.surface(across, in);
            // The bed of a deep lake is too far down.
            if (heights[i] <= site.seaLevel() && site.ground(across, in) < site.seaLevel() - 7) {
                return OptionalInt.empty();
            }
        }
        Arrays.sort(heights);
        return heights[8] - heights[0] > 8 ? OptionalInt.empty() : OptionalInt.of(heights[4]);
    }

    @Override
    protected int tries() {
        return SWAMPS_ARE_SMALL ? 20 : 8;
    }

    @Override
    protected int reach() {
        return SWAMPS_ARE_SMALL ? 24 : 0;
    }

    @Override
    public List<LairPiece> pieces(BlockPos door, Direction ahead, Holder<Biome> biome) {
        return List.of(new Piece(door, ahead, biome.is(Biomes.MANGROVE_SWAMP) ? 1 : biome.is(Biomes.MUSHROOM_FIELDS) ? 2 : 0));
    }

    /** What differs from swamp to swamp: the ground, and what grows there. Without leaves it is a giant mushroom. */
    private record Look(Block turf, Block earth, Block moss, Block log, Block leaves, List<Block> plants) {
        private static final List<Block> GREEN = List.of(Blocks.FERN, Blocks.FERN, Blocks.SHORT_GRASS, Blocks.SHORT_GRASS, Blocks.BLUE_ORCHID, Blocks.BROWN_MUSHROOM);
        static final Look[] ALL = {
                new Look(Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.MOSS_BLOCK, Blocks.OAK_LOG, Blocks.OAK_LEAVES, GREEN),
                new Look(Blocks.MUD, Blocks.MUD, Blocks.MOSS_BLOCK, Blocks.MANGROVE_LOG, Blocks.MANGROVE_LEAVES, GREEN),
                new Look(Blocks.MYCELIUM, Blocks.DIRT, Blocks.MYCELIUM, Blocks.MUSHROOM_STEM, null, List.of(Blocks.BROWN_MUSHROOM, Blocks.BROWN_MUSHROOM, Blocks.RED_MUSHROOM))};
    }

    static final class Piece extends LandPiece {
        private static final Mix TRODDEN = Mix.of(Blocks.PACKED_MUD, Blocks.COARSE_DIRT, Blocks.MUD, Blocks.ROOTED_DIRT);
        private static final Mix EARTH = Mix.of(Blocks.PACKED_MUD, Blocks.ROOTED_DIRT);

        /** The middle, across, and the middle of the cave, ahead. */
        private static final int C = 24;
        private static final int S = 45;
        private static final int DOOR = 9;
        private static final int LENGTH = 67;
        private static final int FLOOR = -14;
        private static final int TENT = C - 4;
        private static final Arena CAVE = new Arena(C, FLOOR, S, 12.5, 12.5, 5, 11, S + 10);
        private static final Way DOWN = new Way(2, 5, new double[][] {{TENT, 0, 10.5}, {TENT, -5, 18.5}, {TENT - 4, -8.3, 24}, {TENT - 1, -10.5, 28}, {C, -12.5, 31}, {C, FLOOR, S - 11}});
        private static final Way TRAIL = new Way(1.8, 0, new double[][] {{C + 1, 0, 0}, {TENT - 1, 0, 5}, {TENT, 0, 11}});
        /** Where water runs in, from the middle of the cave. */
        private static final int[][] FALLS = {{-8, 3}, {7, -5}};

        private static final Layout LAYOUT = new Layout(C, C, 18, 24, DOOR, LENGTH - DOOR, new BlockPos(TENT, 0, 6), new BlockPos(C, FLOOR, S), 15);

        private final int kind;
        private final Look look;

        Piece(BlockPos door, Direction ahead, int kind) {
            super(PIECE, LAYOUT, door, ahead);
            this.kind = kind;
            look = Look.ALL[kind];
        }

        Piece(CompoundTag tag) {
            super(PIECE, LAYOUT, tag);
            kind = tag.getIntOr("Look", 0);
            look = Look.ALL[kind];
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putInt("Look", kind);
        }

        @Override
        Arena arena() {
            return CAVE;
        }

        @Override
        protected void build(WorldGenLevel level, BoundingBox chunk) {
            for (int x = 0; x <= 2 * C; x++) {
                for (int z = 0; z <= LENGTH; z++) {
                    shape(level, chunk, x, z, ground(x, z), top(x, z), look.turf, look.earth);
                }
            }
            CAVE.shell(this, level, chunk, EARTH, 2, this::top);
            wayShell(level, chunk, EARTH, DOWN, 2);
            pond(level, chunk);
            trail(level, chunk, TRODDEN, TRAIL);
            tent(level, chunk, TENT, 15, 4.6, 10, DyeColor.BROWN);
            tent(level, chunk, C + 13, S - 13, 3, 7, DyeColor.LIGHT_GRAY);
            tent(level, chunk, C - 14, S - 3, 3, 7, DyeColor.BROWN);
            posts(level, chunk);
            cave(level, chunk);
            wayHollow(level, chunk, TRODDEN, Blocks.DARK_OAK_SLAB, DOWN, null);
            wayLight(level, chunk, DOWN, TENT - 3, 23);
            wayLight(level, chunk, DOWN, C - 1, 30);
        }

        @Override
        protected int top(int x, int z) {
            int ground = ground(x, z);
            if (ground == ELSEWHERE) {
                return ELSEWHERE;
            }
            double away = Math.max(0, Math.min(away(x, z, TENT - 6, 4, C + 5, S), Math.hypot(x - C, z - S) - 18));
            return (int) Math.clamp(ground, Math.round(-away * 0.5), Math.round(away * 0.5));
        }

        private void plant(WorldGenLevel level, BoundingBox chunk, int x, int y, int z) {
            int kind = chance(x, 21, z, 3 * look.plants.size());
            if (kind < look.plants.size()) {
                put(level, chunk, look.plants.get(kind), x, y, z);
            }
        }

        /** Mushrooms stand out more than grass does: half as many, and no clumps of them. */
        private boolean isLoneMushroom(int x, int z) {
            return hasMushroom(x, z) && !hasMushroom(x - 1, z) && !hasMushroom(x - 1, z - 1) && !hasMushroom(x, z - 1) && !hasMushroom(x + 1, z - 1);
        }

        private boolean hasMushroom(int x, int z) {
            return chance(x, 22, z, 2) == 0 && chance(x, 21, z, 3 * look.plants.size()) < look.plants.size();
        }

        // Above

        /** A pond, one block deep, with a bank of moss, which lies on the roof of the cave, and an old tree with its roots in it. */
        private void pond(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 18; x <= C + 18; x++) {
                for (int z = S - 18; z <= S + 18; z++) {
                    if (!isHere(chunk, x, z)) {
                        continue;
                    }
                    double out = Math.hypot(x - C, z - S + 1) + 3 * noise(x, z, 5, 35);
                    int y = top(x, z);
                    if (out < 7.5) {
                        for (int up = y; up < 4; up++) {
                            put(level, chunk, Blocks.AIR, x, up, z);
                        }
                        put(level, chunk, Blocks.WATER, x, -1, z);
                        // Hides the roof of the cave. Turf would turn into dirt here.
                        put(level, chunk, noise(x, z, 3, 36) > 0.5 ? Blocks.MOSS_BLOCK : Blocks.DIRT, x, -2, z);
                        if (chance(x, 5, z, 5) == 0) {
                            put(level, chunk, Blocks.LILY_PAD, x, 0, z);
                        }
                    } else if (y != ELSEWHERE && out < 18) {
                        if (out < 9.5 || noise(x, z, 4, 78) > 0.55) {
                            put(level, chunk, look.moss, x, y - 1, z);
                        }
                        if (look.leaves != null || isLoneMushroom(x, z)) {
                            plant(level, chunk, x, y, z);
                        } else {
                            // Not seen or felt by anybody, but the patches of mushrooms that the world grows afterwards need air.
                            put(level, chunk, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 0), x, y, z);
                        }
                    }
                }
            }
            double x = C + 10;
            double z = S + 5;
            Paint bark = look.leaves == null ? stones(level, chunk, Mix.of(look.log)) : logs(level, chunk, look.log);
            for (double[] to : new double[][] {{-5, -2}, {-4, 3}, {1, 5}, {4, -1}, {-1, -5}}) {
                limb(chunk, bark, new double[] {x, 1.5, z, 0.8}, new double[] {x + to[0] * 0.55, 0.4, z + to[1] * 0.55, 0.6}, new double[] {x + to[0], -1, z + to[1], 0.5});
            }
            limb(chunk, bark, new double[] {x, -2, z, 1.5}, new double[] {x - 1, 5, z, 1.1}, new double[] {x - 4, 10, z - 1, 0.8}, new double[] {x - 6, 13, z - 2, 0.6});
            if (look.leaves == null) {
                for (int ring = 0; ring < 3; ring++) {
                    for (int atX = C - 2; atX <= C + 10; atX++) {
                        for (int atZ = S - 3; atZ <= S + 9; atZ++) {
                            if (Math.hypot(atX - x + 6, atZ - z + 2) < 5.5 - 1.6 * ring) {
                                put(level, chunk, Blocks.BROWN_MUSHROOM_BLOCK, atX, 14 + ring, atZ);
                            }
                        }
                    }
                }
                return;
            }
            for (double[] tip : new double[][] {{-6, 14, -2, 4.4}, {-1, 12, 4, 3.6}, {0, 11, -5, 3.6}}) {
                limb(chunk, bark, new double[] {x - 2.5, 8, z, 0.6}, new double[] {x + tip[0], tip[1], z + tip[2], 0.5});
                clump(level, chunk, look.leaves, x + tip[0], tip[1], z + tip[2], tip[3], 2);
            }
        }

        /** Four sticks that cross at the top, and hides over them. It opens towards the way in. */
        private void tent(WorldGenLevel level, BoundingBox chunk, int x, int z, double radius, double peak, DyeColor hide) {
            for (int atX = x - 5; atX <= x + 5; atX++) {
                for (int atZ = z - 5; atZ <= z + 5; atZ++) {
                    if (Math.hypot(atX - x, atZ - z) < radius + 1 && isHere(chunk, atX, atZ)) {
                        for (int y = 0; y < peak; y++) {
                            put(level, chunk, Blocks.AIR, atX, y, atZ);
                        }
                        mix(level, chunk, TRODDEN, atX, -1, atZ);
                    }
                }
            }
            Tents.build(this, level, chunk, x, 0, z, new Tents.Shape(radius, 0, peak, 1, Math.PI), (out, angle, atX, up, atZ) -> up < 1 ? DyeColor.GRAY : hide);
            for (int i = 0; i < 4; i++) {
                int sideX = i < 2 ? -1 : 1;
                int sideZ = i % 3 == 0 ? -1 : 1;
                double foot = (radius + 1) * 0.75;
                double top = peak + 0.6 * (i % 2);
                limb(chunk, logs(level, chunk, Blocks.DARK_OAK_WOOD), new double[] {x + sideX * foot, 0, z + sideZ * foot, 0.5}, new double[] {x, top, z, 0.5},
                        new double[] {x - sideX * 2, top + 2.5, z - sideZ * 2, 0.5});
            }
            if (radius < 4) {
                put(level, chunk, Blocks.LANTERN, x, 0, z + 1);
            }
        }

        /** Posts with a lantern, on both sides of the trail. */
        private void posts(WorldGenLevel level, BoundingBox chunk) {
            for (int side : new int[] {-1, 1}) {
                int x = TENT + side * 6;
                int y = top(x, 7);
                if (y != ELSEWHERE) {
                    put(level, chunk, log(Blocks.DARK_OAK_LOG, Direction.Axis.Y), x, y, 7);
                    put(level, chunk, Blocks.DARK_OAK_FENCE, x, y + 1, 7);
                    put(level, chunk, Blocks.DARK_OAK_FENCE, x, y + 2, 7);
                    put(level, chunk, Blocks.LANTERN, x, y + 3, 7);
                }
            }
        }

        // Below

        private void cave(WorldGenLevel level, BoundingBox chunk) {
            CAVE.hollow(this, level, chunk, Mix.of(Blocks.MUD), null);
            for (int x = C - 13; x <= C + 13; x++) {
                for (int z = S - 13; z <= S + 13; z++) {
                    if (isHere(chunk, x, z) && CAVE.isIn(x, z)) {
                        roof(level, chunk, x, z);
                        if (z < CAVE.end()) {
                            bog(level, chunk, x, z);
                        }
                    }
                }
            }
            // Layers that rise and fall a little.
            CAVE.rim(this, level, chunk, (x, z, out) -> {
                for (int up = 0; up <= CAVE.ceiling(x, z) - FLOOR; up++) {
                    double height = up + 2.4 * noise(x, z, 6, 41);
                    put(level, chunk, height > 4.6 ? Blocks.PACKED_MUD : height > 3.2 ? Blocks.MUD : noise(x, z, 4, 43) > 0.5 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE, x, FLOOR + up, z);
                }
            });
            for (int[] fall : FALLS) {
                int x = C + fall[0];
                int z = S + fall[1];
                int top = CAVE.ceiling(x, z);
                put(level, chunk, Blocks.WATER, x, top + 1, z);
                for (int y = top; y >= FLOOR; y--) {
                    put(level, chunk, Blocks.WATER.defaultBlockState().setValue(BlockStateProperties.LEVEL, 8), x, y, z);
                }
            }
            for (int x = -7; x <= 7; x += 7) {
                for (int z = -7; z <= 7; z += 7) {
                    put(level, chunk, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 14), C + x, FLOOR + 1, S + z);
                }
            }
            shelf(level, chunk);
        }

        /** Moss and roots, and under the pond the roots of the tree, from which it drips. */
        private void roof(WorldGenLevel level, BoundingBox chunk, int x, int z) {
            int y = CAVE.ceiling(x, z);
            boolean isUnderPond = Math.hypot(x - C, z - S + 1) < 4.5;
            put(level, chunk, isUnderPond ? look.log : noise(x, z, 5, 33) > 0.55 ? look.moss : Blocks.ROOTED_DIRT, x, y, z);
            if (chance(x, 7, z, 22) == 0 && z < CAVE.end()) {
                for (int down = 1; down <= 3; down++) {
                    put(level, chunk, (down == 3 ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).defaultBlockState().setValue(BlockStateProperties.BERRIES, true), x, y - down, z);
                }
            } else if (chance(x, 8, z, isUnderPond ? 3 : 7) == 0) {
                put(level, chunk, Blocks.HANGING_ROOTS, x, y - 1, z);
            }
        }

        /** Islands of mud in water that is only half a block deep: in deeper water beasts would swim on the spot. */
        private void bog(WorldGenLevel level, BoundingBox chunk, int x, int z) {
            double wet = noise(x, z, 6, 50) + 0.25 * (CAVE.out(x, z) - 0.5);
            for (int[] fall : FALLS) {
                wet += Math.hypot(x - C - fall[0], z - S - fall[1]) < 3 ? 1 : 0;
            }
            if (wet > 0.45) {
                put(level, chunk, Blocks.MOSSY_COBBLESTONE_SLAB.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true), x, FLOOR - 1, z);
                if (chance(x, 5, z, 5) == 0 && !isHome(x, z)) {
                    put(level, chunk, Blocks.LILY_PAD, x, FLOOR, z);
                }
            } else if (wet < 0.39) {
                put(level, chunk, noise(x, z, 3, 51) > 0.5 ? look.moss : look.turf, x, FLOOR - 1, z);
                plant(level, chunk, x, FLOOR, z);
            }
        }

        /** What the witch has left behind. */
        private void shelf(WorldGenLevel level, BoundingBox chunk) {
            BlockState beam = log(Blocks.DARK_OAK_LOG, Direction.Axis.X);
            CAVE.sill(this, level, chunk, Mix.of(Blocks.PACKED_MUD), beam, Blocks.DARK_OAK_STAIRS);
            int y = CAVE.sill();
            put(level, chunk, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3), C - 3, y, S + 11);
            put(level, chunk, Blocks.BREWING_STAND, C + 3, y, S + 11);
            put(level, chunk, Blocks.LANTERN, C, y, S + 11);
            candles(level, chunk, Blocks.CANDLE, C - 5, y, S + 10, 3);
            candles(level, chunk, Blocks.CANDLE, C + 5, y, S + 10, 4);
            candles(level, chunk, Blocks.CANDLE, C + 2, y, S + 10, 2);
        }
    }
}
