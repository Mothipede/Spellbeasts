package dev.spellbeasts.lair;

import dev.spellbeasts.beast.BeastGroup;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * A crag of tilted slabs with the face of an old giant carved into it. Worn stairs lead up between the two halves of its beard and
 * through its mouth. Behind it is a cave that has burst open to the sky on one side. A broken watchtower on crossed beams stands
 * next to the stairs.
 */
final class MountainLair extends LairDesign {
    private static final StructurePieceType PIECE = Lairs.piece("lair_mountain", Piece::new);

    MountainLair() {
        super("mountain", BeastGroup.MOUNTAIN);
    }

    /** The land may rise as it likes behind the face, but mustn't fall away. */
    @Override
    protected OptionalInt height(Site site) {
        OptionalInt height = site.level(-7, -10, 7, 0, 9);
        if (height.isEmpty()) {
            return height;
        }
        for (int[] at : new int[][] {{0, 28}, {-13, 14}, {13, 14}, {-13, 42}, {13, 42}}) {
            int above = site.surface(at[0], at[1]) - height.getAsInt();
            if (above < -7 || above > 40) {
                return OptionalInt.empty();
            }
        }
        return height;
    }

    @Override
    protected int tries() {
        return 8;
    }

    @Override
    public List<LairPiece> pieces(BlockPos door, Direction ahead, Holder<Biome> biome) {
        Kind kind = biome.is(Biomes.FROZEN_PEAKS) || biome.is(Biomes.JAGGED_PEAKS) || biome.is(Biomes.SNOWY_SLOPES) || biome.is(Biomes.GROVE) ? Kind.SNOW
                : biome.is(Biomes.STONY_PEAKS) ? Kind.STONE : biome.is(Biomes.WINDSWEPT_GRAVELLY_HILLS) ? Kind.GRAVEL : Kind.GRASS;
        return List.of(new Piece(door, ahead, kind));
    }

    /** What lies on top of the rock, and what makes it different from plain stone. The ordinals are saved. */
    private enum Kind {
        GRASS(Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.ANDESITE),
        SNOW(Blocks.SNOW_BLOCK, Blocks.SNOW_BLOCK, Blocks.PACKED_ICE),
        STONE(Blocks.STONE, Blocks.STONE, Blocks.CALCITE),
        GRAVEL(Blocks.GRAVEL, Blocks.STONE, Blocks.ANDESITE);

        final Block surface;
        final Block under;
        final Block vein;

        Kind(Block surface, Block under, Block vein) {
            this.surface = surface;
            this.under = under;
            this.vein = vein;
        }
    }

    static final class Piece extends LandPiece {
        private static final int C = 19;
        /** The lowest step. */
        private static final int D = 12;
        /** The wall that the face is carved out of. */
        private static final int F = D + 9;
        private static final int LENGTH = 63;
        /** The cave lies higher than the door. */
        private static final int FLOOR = 4;
        private static final int HX = C + 1;
        private static final int HZ = F + 23;
        private static final int THRONE = HZ + 11;
        private static final Arena CAVE = new Arena(HX, FLOOR, HZ, 13, 15, 5, 11, THRONE);
        /** Tilted slabs of rock: middle, direction in degrees, half the length and width, height in the middle, and how much it rises for each block. */
        private static final double[][] SLABS = {{9, 47, 78, 13, 4.2, 20, 0.42}, {21, 52, 60, 10, 4, 24, 0.4}, {30, 40, 70, 13, 3.6, 16, 0.45},
                {6, 31, 85, 9, 4, 11, 0.4}, {33, 27, 100, 5, 3, 8, -0.5}, {15, 41, 80, 8, 3.2, 23, 0.35}};

        private static final Mix ROCK = Mix.of(Blocks.STONE, Blocks.COBBLESTONE, Blocks.ANDESITE, Blocks.TUFF, Blocks.COBBLESTONE);
        /** Inside, where no weather gets at it. */
        private static final Mix CAVE_ROCK = Mix.of(Blocks.STONE, Blocks.ANDESITE);
        private static final Mix CAVE_FLOOR = Mix.of(Blocks.STONE, Blocks.ANDESITE, Blocks.GRAVEL);
        private static final Mix SKIN = Mix.of(Blocks.ANDESITE, Blocks.POLISHED_ANDESITE, Blocks.STONE, Blocks.POLISHED_ANDESITE);
        private static final Mix LIGHT = Mix.of(Blocks.POLISHED_ANDESITE, Blocks.POLISHED_DIORITE, Blocks.ANDESITE);
        private static final Mix BEARD = Mix.of(Blocks.COBBLED_DEEPSLATE, Blocks.TUFF, Blocks.TUFF_BRICKS, Blocks.COBBLED_DEEPSLATE);
        private static final Mix STEPS = Mix.of(Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.COBBLESTONE, Blocks.MOSSY_STONE_BRICKS);
        private static final Mix TRODDEN = Mix.of(Blocks.GRAVEL, Blocks.COBBLESTONE, Blocks.PACKED_MUD, Blocks.GRAVEL);
        private static final Way STAIRS = new Way(2.5, 5, new double[][] {{C, 0, D - 1}, {C, FLOOR, F - 1}, {C, FLOOR, F + 1}});
        private static final Way THROAT = new Way(2.5, 5, new double[][] {{C, FLOOR, F}, {C, FLOOR, F + 4}, {C - 7, FLOOR, F + 6},
                {C - 9, FLOOR, F + 9.5}, {C - 5, FLOOR, F + 14}});
        private static final Way TRAIL = new Way(1.9, 0, new double[][] {{C + 9, 0, 0}, {C + 6, 0, 5}, {C, 0, D}});

        private static final List<String> FACE = List.of(
                "s1 s1 s1 s0",
                "s2 s2 s2 s2 s1 s0 s0",
                "s3 s3 s3 s3 s2 s2 s1 s0",
                "s3 l3 l3 s3 s3 s2 s2 s1",
                "l3 l3 l3 l3 s3 s3 s2 s1 s0",
                "s3 b4 b4 b4 b4 b3 s2 s1 s0",
                "s4 b4 b5 b5 b5 b4 b3 s1 s0",
                "l4 s3 s0 s0 s0 s1 s2 s1 s0",
                "l5 s3 s0 s0 s0 s1 s2 s1 s0",
                "l5 s4 s1 s1 s2 l3 s3 s1 s0",
                "l6 s5 s2 s3 l4 l4 s3 s1 s0",
                "l6 s5 s3 s3 s3 s3 s2 s1 s0",
                "b3 b4 b5 b5 b4 b3 b2 b1 s0",
                "b2 b3 b4 b5 b5 b4 b2 b1 s0",
                ".. .. .. b4 b5 b4 b3 b1 s0",
                ".. .. .. b3 b4 b5 b3 b1 s0",
                ".. .. .. b3 b4 b4 b3 b2 s0",
                ".. .. .. b2 b4 b4 b2 b1 s0",
                ".. .. .. b2 b3 b3 b2 b1 s0",
                ".. .. .. b2 b3 b3 b1 s0 s0",
                ".. .. .. b1 b2 b2 b1 s0 s0",
                ".. .. .. b1 b2 b1 b1 s0 s0");
        private static final int CROWN = 22;
        private static final int EYES = 14;

        private static final Layout LAYOUT = new Layout(C, C, 9, 34, D, LENGTH - D,
                new BlockPos(C, 0, D - 2), new BlockPos(HX, FLOOR, HZ - 2), 15);

        private final Kind kind;

        Piece(BlockPos door, Direction ahead, Kind kind) {
            super(PIECE, LAYOUT, door, ahead);
            this.kind = kind;
        }

        Piece(CompoundTag tag) {
            super(PIECE, LAYOUT, tag);
            kind = Kind.values()[Math.clamp(tag.getIntOr("Kind", 0), 0, Kind.values().length - 1)];
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putInt("Kind", kind.ordinal());
        }

        @Override
        Arena arena() {
            return CAVE;
        }

        @Override
        protected void build(WorldGenLevel level, BoundingBox chunk) {
            crag(level, chunk);
            trail(level, chunk, TRODDEN, TRAIL);
            wayShell(level, chunk, ROCK, THROAT, 2);
            CAVE.shell(this, level, chunk, CAVE_ROCK, 2, this::top);
            face(level, chunk);
            wayHollow(level, chunk, STEPS, Blocks.STONE_BRICK_SLAB, STAIRS, null);
            wayHollow(level, chunk, STEPS, Blocks.STONE_BRICK_SLAB, THROAT, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y));
            CAVE.hollow(this, level, chunk, CAVE_ROCK, null);
            gash(level, chunk);
            eyes(level, chunk);
            cave(level, chunk);
            stairs(level, chunk);
            tower(level, chunk);
            camp(level, chunk);
        }

        // The rock

        /** How thick the layers of the rock are. Each juts out or lies back a bit, so that there are ledges and no smooth walls. */
        private static final int LAYER = 3;

        /** The height of the crag here, or a very low one if there is none. */
        private double crag(int x, int z) {
            double high = -100;
            // The mass that holds the cave.
            double away = Math.hypot(x - HX, z - HZ);
            int around = Mth.floor(Math.atan2(x - HX, z - HZ) * 14);
            for (int layer = 7; layer >= -3 && high < -99; layer--) {
                double wide = layer < 0 ? 17.5 : 17.5 * Math.cbrt(1 - layer * LAYER / 24.0);
                // Never less than the cave needs.
                if (away < Math.min(wide + 2.6 * noise(around, layer * 7, 5, 1) - 0.4, 18.4)) {
                    high = (layer + 1) * LAYER;
                }
            }
            // The head. It lies back into the rock at both sides.
            int across = Math.abs(x - C);
            if (across <= 14 && z <= F + 12 && z >= F + Math.max(0, across - 8) * 0.7 + (across > 8 ? 2 * noise(x, z, 3, 11) : 0)) {
                high = Math.max(high, across <= 8 ? CROWN + 1 - across / 4 : LAYER * Math.ceil((20 - (across - 8) * 2.2 + 3 * noise(x, z, 4, 12)) / LAYER));
            }
            for (double[] slab : SLABS) {
                double cos = Math.cos(Math.toRadians(slab[2]));
                double sin = Math.sin(Math.toRadians(slab[2]));
                double along = (x - slab[0]) * cos + (z - slab[1]) * sin;
                double beside = (z - slab[1]) * cos - (x - slab[0]) * sin;
                // Worn off in steps at the edges.
                double edge = Math.max(Math.abs(along) - slab[3] + 3, 1.4 * (Math.abs(beside) - slab[4] + 2)) + 2.5 * noise(x, z, 4, 2) - 1;
                if (edge < 3) {
                    double top = slab[5] + slab[6] * Math.min(along, slab[3] - 2) - 0.35 * beside;
                    high = Math.max(high, edge <= 0 ? top : 2 * Math.round((top - 2.6 * edge * edge) / 2));
                }
            }
            return high;
        }

        @Override
        protected int top(int x, int z) {
            int ground = ground(x, z);
            if (ground == ELSEWHERE) {
                return ELSEWHERE;
            }
            if (z < F) {
                int step = Math.clamp((z - D + 1) / 2, 0, FLOOR);
                double away = away(x, z, C - 7, 5, C + 7, F);
                ground = (int) Math.round(Math.clamp(ground, step - away * 0.7, step + away));
            }
            return z < F && Math.abs(x - C) <= 9 ? ground : Math.max(ground, (int) Math.round(crag(x, z)));
        }

        private void crag(WorldGenLevel level, BoundingBox chunk) {
            for (int x = 0; x <= 2 * C; x++) {
                for (int z = 0; z <= LENGTH; z++) {
                    int from = ground(x, z);
                    int to = top(x, z);
                    if (from == ELSEWHERE) {
                        continue;
                    }
                    if (to <= from + 2) {
                        shape(level, chunk, x, z, from, to, kind.surface, kind.under);
                        continue;
                    }
                    for (int y = from - 1; y < to; y++) {
                        // Layers that all dip the same way.
                        int layer = Math.floorMod(y + Mth.floor(0.3 * x - 0.2 * z + 2 * noise(x, z, 6, 4)), 9);
                        if (layer == 0) {
                            put(level, chunk, kind.vein, x, y, z);
                        } else if (layer == 4) {
                            put(level, chunk, chance(x, y, z, 3) == 0 ? Blocks.COBBLESTONE : Blocks.ANDESITE, x, y, z);
                        } else {
                            mix(level, chunk, ROCK, x, y, z);
                        }
                    }
                    if (noise(x, z, 4, 5) > (kind == Kind.SNOW ? 0.12 : 0.4)) {
                        put(level, chunk, kind.surface, x, to - 1, z);
                        put(level, chunk, kind.under, x, to - 2, z);
                    }
                }
            }
        }

        private void face(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 8; x <= C + 8; x++) {
                mix(level, chunk, SKIN, x, 0, F, x, CROWN - Math.abs(x - C) / 3, F);
            }
            relief(chunk, FACE, C, CROWN, F, (stone, x, y, z) -> mix(level, chunk, stone == 'b' ? BEARD : stone == 'l' ? LIGHT : SKIN, x, y, z));
            // What hangs down from the moustache in front of the mouth.
            for (int side : new int[] {-1, 1}) {
                stair(level, chunk, Blocks.COBBLED_DEEPSLATE_STAIRS, side < 0 ? Direction.WEST : Direction.EAST, Half.TOP, C + side * 2, 8, F - 3);
                stair(level, chunk, Blocks.COBBLED_DEEPSLATE_STAIRS, side < 0 ? Direction.WEST : Direction.EAST, Half.TOP, C + side * 2, 8, F - 2);
            }
            // A crack from the crown through the right eye, where a piece has broken off.
            int[][] crack = {{2, 22}, {2, 21}, {3, 20}, {3, 19}, {4, 18}, {3, 17}, {4, 17}, {4, 16}, {5, 13}, {5, 12}, {6, 11}, {6, 12}};
            for (int[] at : crack) {
                int out = Character.digit(FACE.get(CROWN - at[1]).charAt(at[0] * 3 + 1), 10);
                put(level, chunk, Blocks.AIR, C + at[0], at[1], F - out);
                put(level, chunk, Blocks.COBBLED_DEEPSLATE, C + at[0], at[1], F - out + 1);
            }
        }

        /** Deep holes. In one of them somebody keeps candles burning. */
        private void eyes(WorldGenLevel level, BoundingBox chunk) {
            for (int side : new int[] {-1, 1}) {
                for (int across = 2; across <= 4; across++) {
                    int x = C + side * across;
                    generateAirBox(level, chunk, x, EYES, F - 1, x, EYES + 1, F + 1);
                    fill(level, chunk, Blocks.COBBLED_DEEPSLATE, x, EYES, F + 2, x, EYES + 1, F + 2);
                    fill(level, chunk, Blocks.COBBLED_DEEPSLATE, x, EYES - 1, F, x, EYES - 1, F + 1);
                    if (side < 0) {
                        candles(level, chunk, Blocks.DYED_CANDLE.orange(), x, EYES, F, 5 - across);
                        candles(level, chunk, Blocks.DYED_CANDLE.orange(), x, EYES, F + 1, 4);
                    }
                }
            }
        }

        /** Where the roof and a part of the wall have come down. Through here the wind gets in, and the sky. */
        private void gash(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C + 1; x <= 2 * C; x++) {
                for (int z = HZ - 4; z <= HZ + 11; z++) {
                    int top = top(x, z);
                    if (top == ELSEWHERE) {
                        continue;
                    }
                    // A lens that points to the outside.
                    double half = 5 - 0.012 * Mth.square(x - C - 9) + 1.5 * noise(x, z, 3, 6);
                    double beside = Math.abs(z - HZ - 4 - 0.12 * (x - C));
                    if (beside > half || x < C + 3 && beside > half - 3) {
                        continue;
                    }
                    int lowest = FLOOR + 7 + (int) Math.round(3 * Math.max(0, beside - half + 2) / 2) + chance(x / 2, 62, z / 2, 2);
                    for (int y = lowest; y < top; y++) {
                        put(level, chunk, Blocks.AIR, x, y, z);
                    }
                    if (lowest < top && Math.hypot(x - HX, z - HZ) > 13) {
                        put(level, chunk, kind.surface, x, lowest - 1, z);
                    }
                }
            }
        }

        // Inside

        private void cave(WorldGenLevel level, BoundingBox chunk) {
            for (int x = HX - 13; x <= HX + 13; x++) {
                for (int z = HZ - 15; z <= HZ + 15; z++) {
                    if (!isHere(chunk, x, z) || !CAVE.isIn(x, z)) {
                        continue;
                    }
                    // What has come down under the gash was trodden into the floor.
                    double heap = 5.5 - 0.75 * Math.hypot(x - HX - 12, (z - HZ - 5) * 0.8) + noise(x, z, 2, 8) * 1.4;
                    if (heap > 0) {
                        put(level, chunk, Blocks.COBBLESTONE, x, FLOOR - 1, z);
                    } else {
                        ground(level, chunk, CAVE_FLOOR, x, FLOOR - 1, z);
                    }
                    if (heap >= 2) {
                        put(level, chunk, kind == Kind.SNOW ? Blocks.SNOW : Blocks.MOSS_CARPET, x, FLOOR, z);
                    }
                    // Stones that hang from the ceiling, away from the light.
                    int kinds = chance(x, 64, z, 14);
                    int ceiling = x < HX + 2 && kinds < 2 ? ceiling(level, chunk, x, FLOOR + 1, z, 12) : ELSEWHERE;
                    if (ceiling > FLOOR + 6) {
                        mix(level, chunk, CAVE_ROCK, x, ceiling - 1, z);
                        if (kinds == 0) {
                            put(level, chunk, Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN), x, ceiling - 2, z);
                        }
                    }
                }
            }
            // A twisted tree has grown out of the wall towards the light.
            Paint trunk = logs(level, chunk, Blocks.SPRUCE_LOG);
            limb(chunk, trunk, new double[] {HX + 12.5, FLOOR + 5, HZ + 7, 1.1}, new double[] {HX + 9, FLOOR + 6, HZ + 7, 0.9}, new double[] {HX + 7, FLOOR + 8, HZ + 5, 0.7},
                    new double[] {HX + 6, FLOOR + 12, HZ + 4, 0.6});
            limb(chunk, trunk, new double[] {HX + 9, FLOOR + 6, HZ + 7, 0.6}, new double[] {HX + 2, FLOOR + 7, HZ + 6, 0.5});
            clump(level, chunk, Blocks.SPRUCE_LEAVES, HX + 6, FLOOR + 12, HZ + 4, 2.7, 1.7);
            clump(level, chunk, Blocks.SPRUCE_LEAVES, HX + 2, FLOOR + 8, HZ + 6, 1.8, 1.2);
            clump(level, chunk, Blocks.SPRUCE_LEAVES, HX + 8, FLOOR + 8, HZ + 6, 1.8, 1.1);
            // Rags for the wind, on a chain from wall to wall. Any higher it would end in the gash.
            for (int x = HX - 13; x <= HX + 13; x++) {
                int z = HZ + 2;
                int y = FLOOR + 6;
                if (isHere(chunk, x, z) && isFree(level, chunk, x, y, z)) {
                    put(level, chunk, log(Blocks.IRON_CHAIN, Direction.Axis.X), x, y, z);
                    if ((x - HX) % 3 == 0) {
                        boolean isLong = (x - HX) % 2 == 0;
                        fill(level, chunk, isLong ? Blocks.WOOL.orange() : Blocks.WOOL.white(), x, y - (isLong ? 2 : 1), z, x, y - 1, z);
                    }
                }
            }
            throne(level, chunk);
            nest(level, chunk);
            put(level, chunk, skull(7), HX - 9, FLOOR, HZ + 2);
            wayLight(level, chunk, THROAT, C - 1, F + 3);
            wayLight(level, chunk, THROAT, C - 9, F + 9);
            candles(level, chunk, Blocks.DYED_CANDLE.orange(), HX + 5, FLOOR, HZ - 9, 3);
            hang(level, chunk, HX - 9, FLOOR + 4, HZ - 1);
            candles(level, chunk, Blocks.DYED_CANDLE.orange(), HX - 10, FLOOR, HZ + 3, 2);
        }

        /** The seat of whoever had the face made, with what is left of its owner. */
        private void throne(WorldGenLevel level, BoundingBox chunk) {
            int y = CAVE.sill();
            int z0 = THRONE + 1;
            CAVE.sill(this, level, chunk, Mix.of(Blocks.STONE_BRICKS), Blocks.POLISHED_ANDESITE.defaultBlockState(), Blocks.STONE_BRICK_STAIRS);
            fill(level, chunk, Blocks.POLISHED_ANDESITE, HX - 1, y, z0 + 1, HX + 1, y + 3, z0 + 1);
            put(level, chunk, Blocks.CHISELED_STONE_BRICKS, HX, y + 3, z0 + 1);
            put(level, chunk, Blocks.POLISHED_ANDESITE_SLAB, HX - 1, y + 4, z0 + 1);
            put(level, chunk, Blocks.POLISHED_ANDESITE_SLAB, HX, y, z0);
            put(level, chunk, skull(1), HX, y, THRONE);
            for (int side : new int[] {-1, 1}) {
                stair(level, chunk, Blocks.POLISHED_ANDESITE_STAIRS, side < 0 ? Direction.WEST : Direction.EAST, Half.BOTTOM, HX + side, y, z0);
                put(level, chunk, Blocks.STONE_BRICKS, HX + side * 3, y, z0);
                candles(level, chunk, Blocks.DYED_CANDLE.orange(), HX + side * 3, y + 1, z0, 3);
            }
        }

        /** On a ledge in the wall, too high to reach from the floor. */
        private void nest(WorldGenLevel level, BoundingBox chunk) {
            int x0 = HX - 9;
            int z0 = HZ - 1;
            for (int x = x0 - 3; x <= x0 + 3; x++) {
                for (int z = z0 - 3; z <= z0 + 3; z++) {
                    double away = Math.hypot(x - x0, z - z0);
                    if (!isHere(chunk, x, z) || away > 3.2) {
                        continue;
                    }
                    int y = FLOOR + 6;
                    // The rock under it, wider and wider towards the wall.
                    for (int down = 1; down <= 2 && x - x0 <= 3 - 2 * down; down++) {
                        mix(level, chunk, ROCK, x, y - down, z);
                    }
                    put(level, chunk, away > 2.1 ? Blocks.MANGROVE_ROOTS : Blocks.HAY_BLOCK, x, y, z);
                    if (away > 2.1 && chance(x, 67, z, 3) > 0) {
                        put(level, chunk, log(Blocks.STRIPPED_SPRUCE_LOG, Math.abs(x - x0) > Math.abs(z - z0) ? Direction.Axis.Z : Direction.Axis.X), x, y, z);
                    }
                }
            }
        }

        // Outside

        /** Broken walls on both sides of the steps, and a light where somebody still goes. */
        private void stairs(WorldGenLevel level, BoundingBox chunk) {
            for (int z = D; z < F - 3; z++) {
                for (int side : new int[] {-1, 1}) {
                    int x = C + side * 3;
                    int step = Math.clamp((z - D + 1) / 2, 0, FLOOR);
                    int high = step + chance(x, 68, z, 3);
                    mix(level, chunk, STEPS, x, -2, z, x, high - 1, z);
                    if (chance(x, 69, z, 3) > 0) {
                        put(level, chunk, Blocks.STONE_BRICK_SLAB, x, Math.max(high, 0), z);
                    }
                }
            }
            for (int side : new int[] {-1, 1}) {
                int x = C + side * 3;
                int high = side < 0 ? 4 : 2;
                mix(level, chunk, STEPS, x, -3, D - 1, x, high - 1, D - 1);
                put(level, chunk, Blocks.CHISELED_STONE_BRICKS, x, 1, D - 1);
                put(level, chunk, side < 0 ? Blocks.LANTERN : Blocks.STONE_BRICK_SLAB, x, high, D - 1);
            }
        }

        private void tower(WorldGenLevel level, BoundingBox chunk) {
            int x0 = 3;
            int x1 = 9;
            int z0 = 5;
            int z1 = 11;
            int floor = 14;
            Paint log = logs(level, chunk, Blocks.SPRUCE_LOG);
            Paint beam = logs(level, chunk, Blocks.STRIPPED_SPRUCE_LOG);
            // Crossed beams on all sides, between legs that lean inwards.
            for (int from = 0; from < floor - 1; from += 7) {
                int to = Math.min(from + 7, floor);
                limb(chunk, beam, new double[] {x0, from, z0, 0.5}, new double[] {x1, to, z0, 0.5});
                limb(chunk, beam, new double[] {x1, from, z0, 0.5}, new double[] {x0, to, z0, 0.5});
                limb(chunk, beam, new double[] {x0, from, z0, 0.5}, new double[] {x0, to, z1, 0.5});
                limb(chunk, beam, new double[] {x0, from, z1, 0.5}, new double[] {x0, to, z0, 0.5});
                if (from == 0) {
                    limb(chunk, beam, new double[] {x1, from, z0, 0.5}, new double[] {x1, to, z1, 0.5});
                    limb(chunk, beam, new double[] {x0, from, z1, 0.5}, new double[] {x1, to, z1, 0.5});
                }
            }
            for (int[] leg : new int[][] {{x0, z0, floor}, {x1, z0, floor}, {x0, z1, floor}, {x1, z1, 8}}) {
                limb(chunk, log, new double[] {leg[0], -7, leg[1], 0.5}, new double[] {leg[0], leg[2], leg[1], 0.5});
                mix(level, chunk, STEPS, leg[0], -7, leg[1], leg[0], 0, leg[1]);
            }
            // The platform. The corner over the broken leg has come down.
            for (int x = x0 - 1; x <= x1 + 1; x++) {
                for (int z = z0 - 1; z <= z1 + 1; z++) {
                    if (!isPlatform(x, z, x1, z1)) {
                        continue;
                    }
                    boolean isEdge = isEdge(x, z, x0, z0, x1, z1);
                    boolean isHatch = x == x0 + 1 && z == z0 + 1;
                    if (!isHatch) {
                        put(level, chunk, isEdge ? log(Blocks.STRIPPED_SPRUCE_LOG, x == x0 - 1 || x == x1 + 1 ? Direction.Axis.Z : Direction.Axis.X)
                                : (chance(x, 70, z, 4) == 0 ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS).defaultBlockState(), x, floor, z);
                    }
                    if (isEdge) {
                        rail(level, chunk, Blocks.SPRUCE_FENCE, (atX, atZ) -> isEdge(atX, atZ, x0, z0, x1, z1) && isPlatform(atX, atZ, x1, z1)
                                || atX == x0 && (atZ == z0 || atZ == z1) || atX == x1 && atZ == z0, x, floor + 1, z);
                    }
                }
            }
            for (int y = -1; y <= floor; y++) {
                // On the inside of a leg.
                put(level, chunk, Blocks.SPRUCE_LOG, x0 + 1, y, z0);
                put(level, chunk, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, AHEAD), x0 + 1, y, z0 + 1);
            }
            // The roof stands on three posts, and hangs down where the fourth was.
            fill(level, chunk, Blocks.SPRUCE_LOG, x0, floor + 1, z0, x0, floor + 4, z0);
            fill(level, chunk, Blocks.SPRUCE_LOG, x1, floor + 1, z0, x1, floor + 3, z0);
            fill(level, chunk, Blocks.SPRUCE_LOG, x0, floor + 1, z1, x0, floor + 4, z1);
            for (int ring = 0; ring <= 4; ring++) {
                for (int x = x0 - 1 + ring; x <= x1 + 1 - ring; x++) {
                    for (int z = z0 - 1 + ring; z <= z1 + 1 - ring; z++) {
                        boolean isEdge = x == x0 - 1 + ring || x == x1 + 1 - ring || z == z0 - 1 + ring || z == z1 + 1 - ring;
                        if (!isEdge || isBroken(x - x1, z - z1, noise(x, z, 2, 10), ring)) {
                            continue;
                        }
                        Direction up = z == z0 - 1 + ring ? AHEAD : z == z1 + 1 - ring ? BACK : x == x0 - 1 + ring ? Direction.EAST : Direction.WEST;
                        int y = floor + 4 + ring - (x > x1 - 1 ? 1 : 0);
                        if (ring == 4) {
                            put(level, chunk, Blocks.DARK_OAK_PLANKS, x, y, z);
                        } else {
                            // Around the corner, if the roof goes on there.
                            int next = up == AHEAD ? z + 1 : z - 1;
                            boolean isLeft = x == x0 - 1 + ring;
                            boolean isCorner = up.getAxis() == Direction.Axis.Z && (isLeft || x == x1 + 1 - ring) && !isBroken(x - x1, next - z1, noise(x, next, 2, 10), ring);
                            put(level, chunk, (chance(x, 72, z, 4) == 0 ? Blocks.SPRUCE_STAIRS : Blocks.DARK_OAK_STAIRS).defaultBlockState().setValue(StairBlock.FACING, up)
                                    .setValue(StairBlock.SHAPE, !isCorner ? StairsShape.STRAIGHT : isLeft == (up == AHEAD) ? StairsShape.OUTER_RIGHT : StairsShape.OUTER_LEFT), x, y, z);
                            if (y < floor + 4 + ring) {
                                put(level, chunk, Blocks.DARK_OAK_SLAB, x, y + 1, z);
                            }
                        }
                    }
                }
            }
            // A crane with a hook, and what is left of a flag.
            limb(chunk, beam, new double[] {x0, floor + 3, z0, 0.5}, new double[] {x0, floor + 3, z0 - 5, 0.5});
            put(level, chunk, Blocks.IRON_CHAIN, x0, floor + 2, z0 - 5);
            put(level, chunk, Blocks.IRON_CHAIN, x0, floor + 1, z0 - 5);
            put(level, chunk, Blocks.IRON_CHAIN, x0, floor, z0 - 5);
            hang(level, chunk, x0, floor - 1, z0 - 5);
            limb(chunk, log, new double[] {x0, floor + 5, z0, 0.5}, new double[] {x0, floor + 11, z0, 0.5});
            for (int[] rag : new int[][] {{1, 10}, {1, 9}, {2, 10}, {2, 9}, {3, 9}, {3, 8}, {4, 9}}) {
                put(level, chunk, Blocks.WOOL.orange(), x0 + rag[0], floor + rag[1], z0);
            }
        }

        private boolean isPlatform(int x, int z, int x1, int z1) {
            return Math.hypot(x - x1 - 1, z - z1 - 1) + 1.5 * noise(x, z, 2, 9) >= 5.2;
        }

        private static boolean isEdge(int x, int z, int x0, int z0, int x1, int z1) {
            return x >= x0 - 1 && x <= x1 + 1 && z >= z0 - 1 && z <= z1 + 1 && (x == x0 - 1 || x == x1 + 1 || z == z0 - 1 || z == z1 + 1);
        }

        /** Whether a piece of the roof of the watchtower is gone, so far from the post that broke. */
        private static boolean isBroken(int x, int z, double noise, int ring) {
            return Math.hypot(x - 1, z - 1) + 1.5 * noise < 6 - ring * 0.5;
        }

        private void camp(WorldGenLevel level, BoundingBox chunk) {
            // What has fallen from the tower.
            for (int[] at : new int[][] {{12, 8}, {13, 9}, {11, 13}}) {
                lie(level, chunk, log(Blocks.STRIPPED_SPRUCE_LOG, at[0] % 2 == 0 ? Direction.Axis.X : Direction.Axis.Z), at[0], at[1]);
            }
            lie(level, chunk, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false), C + 6, 9);
            lie(level, chunk, log(Blocks.SPRUCE_LOG, Direction.Axis.Z), C + 8, 9);
            lie(level, chunk, Blocks.BARREL, C + 8, 11);
            lie(level, chunk, skull(2), C + 5, 11);
            // Cairns along the trail.
            for (int[] at : new int[][] {{C + 12, 2, 2}, {C + 3, 2, 1}, {C + 3, 6, 2}}) {
                int y = top(at[0], at[1]);
                if (y != ELSEWHERE) {
                    mix(level, chunk, ROCK, at[0], y, at[1], at[0], y + at[2] - 1, at[1]);
                    put(level, chunk, at[2] == 2 ? Blocks.ANDESITE_SLAB : Blocks.COBBLESTONE_SLAB, at[0], y + at[2], at[1]);
                }
            }
        }
    }
}
