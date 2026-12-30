package dev.spellbeasts.lair;

import dev.spellbeasts.beast.BeastGroup;
import java.util.Arrays;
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
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * Slabs of ice stand up out of the land like the claws of something that wants to get out. Between them a crevasse goes down in a
 * bend, past the camp of hunters who froze there, to a cave with a frozen pool. Under the ice of the pool lies a skeleton.
 *
 * <p>In a green taiga the slabs are of rock with ice in the cracks, and at sea it all lies in a floe.
 */
final class SnowLair extends LairDesign {
    private static final StructurePieceType PIECE = Lairs.piece("lair_snow", Piece::new);

    SnowLair() {
        super("snow", BeastGroup.SNOW);
    }

    @Override
    protected OptionalInt height(Site site) {
        int[] heights = new int[9];
        for (int i = 0; i < 9; i++) {
            heights[i] = site.surface(-14 + 14 * (i % 3), -8 + 26 * (i / 3));
        }
        Arrays.sort(heights);
        return heights[8] - heights[0] > 8 ? OptionalInt.empty() : OptionalInt.of(heights[4]);
    }

    @Override
    protected int tries() {
        return 6;
    }

    @Override
    public List<LairPiece> pieces(BlockPos door, Direction ahead, Holder<Biome> biome) {
        return List.of(new Piece(door, ahead, biome.is(Biomes.TAIGA) || biome.is(Biomes.OLD_GROWTH_PINE_TAIGA) || biome.is(Biomes.OLD_GROWTH_SPRUCE_TAIGA)));
    }

    static final class Piece extends WildPiece {
        private static final LairPiece.Mix ICE = LairPiece.Mix.of(Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.PACKED_ICE);
        /** Further down it is older and bluer. */
        private static final LairPiece.Mix OLD_ICE = LairPiece.Mix.of(Blocks.PACKED_ICE, Blocks.BLUE_ICE);
        private static final LairPiece.Mix ROCK = LairPiece.Mix.of(Blocks.STONE, Blocks.ANDESITE, Blocks.TUFF);
        private static final LairPiece.Mix MOSSY_ROCK = LairPiece.Mix.of(Blocks.STONE, Blocks.MOSSY_COBBLESTONE, Blocks.ANDESITE, Blocks.COBBLESTONE);
        private static final LairPiece.Mix SNOWY = LairPiece.Mix.of(Blocks.SNOW_BLOCK, Blocks.SNOW_BLOCK, Blocks.PACKED_ICE);
        private static final LairPiece.Mix EARTH = LairPiece.Mix.of(Blocks.DIRT, Blocks.STONE, Blocks.COARSE_DIRT);
        private static final LairPiece.Mix TRODDEN = LairPiece.Mix.of(Blocks.GRAVEL, Blocks.COARSE_DIRT, Blocks.SNOW_BLOCK, Blocks.PACKED_ICE);

        /** The middle, across. */
        private static final int C = 23;
        /** Where the ground begins to fall. */
        private static final int DOOR = 16;
        private static final int LENGTH = 74;
        /** The height of one's feet in the cave. */
        private static final int FLOOR = -14;
        /** The line that the crevasse follows. */
        private static final double[][] CREVASSE = {{C, DOOR - 2}, {C + 2, 23}, {C + 6, 30}, {C + 5, 37}, {C - 1, 42}, {C - 1, 48}};
        /** From here on it has a roof. */
        private static final int ROOFED = 38;
        private static final int CAVE = 56;
        private static final double ACROSS = 13.5;
        private static final double IN = 12.5;
        private static final double UP = 11;

        /** Slabs: where they stand, which way they lean, in degrees from the right to ahead, how far for each block up, how high, wide and thick they are. */
        private static final double[][] SLABS = {
                {C - 9, 25, 20, 0.52, 23, 10.5, 4}, {C + 17, 27, 192, 0.56, 19, 9.5, 3.8}, {C - 11, 14, -50, 0.5, 14, 8.5, 3.6}, {C + 11, 15, 220, 0.4, 10, 6, 3},
                {C - 13, 39, 40, 0.35, 15, 8.5, 3.4}, {C + 14, 41, 150, 0.4, 14, 8, 3.4}, {C - 3, 68, 90, 0.25, 9, 9, 3}, {C + 19, 35, 0, 0.5, 7, 5, 2.6},
                {C - 17, 29, 180, 0.5, 8, 5, 2.6}};
        /** Where the hunters had their tent and their fire: from and to. */
        private static final int[] CAMP = {C - 17, 4, C - 7, 8};
        private static final double[][] WAY = {{C - 5, 1}, {C - 3, 8}, {C, DOOR}};

        private static final Layout LAYOUT = new Layout(C, C, 21, 26, DOOR, LENGTH - DOOR,
                new BlockPos(C, 0, DOOR - 2), new BlockPos(C, FLOOR, CAVE), 14);

        private final boolean isGreen;

        Piece(BlockPos door, Direction ahead, boolean isGreen) {
            super(PIECE, LAYOUT, door, ahead);
            this.isGreen = isGreen;
        }

        Piece(CompoundTag tag) {
            super(PIECE, LAYOUT, tag);
            isGreen = tag.getBooleanOr("Green", false);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putBoolean("Green", isGreen);
        }

        @Override
        protected void build(WorldGenLevel level, BoundingBox chunk) {
            floe(level, chunk);
            slabs(level, chunk);
            skins(level, chunk);
            crevasse(level, chunk);
            cave(level, chunk);
            pool(level, chunk);
            icicles(level, chunk);
            hoard(level, chunk);
            bridge(level, chunk);
            camp(level, chunk);
            banners(level, chunk);
        }

        /** Over water a sheet of ice, thicker towards the middle. On land heaps of snow round the slabs, and level ground at the camp. */
        private void floe(WorldGenLevel level, BoundingBox chunk) {
            for (int x = 0; x <= 2 * C; x++) {
                for (int z = 0; z <= LENGTH; z++) {
                    int ground = ground(x, z);
                    if (ground == ELSEWHERE) {
                        continue;
                    }
                    Block turf = !isGreen ? Blocks.SNOW_BLOCK : noise(x, z, 5, 80) > 0.55 ? Blocks.PODZOL : Blocks.GRASS_BLOCK;
                    int inside = Math.min(Math.min(x, 2 * C - x), Math.min(z, LENGTH - z));
                    double edge = inside - 7 * noise(x, z, 6, 81);
                    double way = fromLine(WAY, x, z);
                    double camp = away(x, z, CAMP[0], CAMP[1], CAMP[2], CAMP[3]);
                    double yard = Math.min(way - 2.5, camp * (0.4 + 1.2 * noise(x, z, 6, 78)));
                    // At its edges it is as high as the land around, or the cut would be seen as a straight step.
                    int highest = Math.max(camp > 0 ? ground - inside : 0, Math.max(0, (int) Math.round(yard * 0.7)));
                    // At sea it may be an iceberg, and its top would be left hanging in the air. There one only gets a way through.
                    boolean isBerg = ground > 12;
                    for (int y = highest; y < (isBerg ? yard < 1 ? 5 : 0 : ground); y++) {
                        put(level, chunk, Blocks.AIR, x, y, z);
                    }
                    if (highest < ground && !isBerg) {
                        put(level, chunk, turf, x, highest - 1, z);
                        ground = highest;
                    } else if (ground < -1 && edge > 0) {
                        int thick = 1 + (int) Math.min(6, edge / 2);
                        mix(level, chunk, isGreen ? EARTH : ICE, x, ground > -6 ? ground : -thick, z, x, -2, z);
                        put(level, chunk, !isGreen && noise(x, z, 5, 82) > 0.7 ? Blocks.PACKED_ICE : turf, x, -1, z);
                        ground = 0;
                    } else if (ground < 0 && yard < 1) {
                        put(level, chunk, turf, x, ground, z);
                        ground++;
                    }
                    if (way < 1.7 + 0.8 * noise(x, z, 3, 79) && z < DOOR && z > 0) {
                        mix(level, chunk, TRODDEN, x, ground - 1, z);
                    }
                    double off = fromLine(CREVASSE, x, z);
                    double heap = 3.4 * noise(x, z, 5, 83) - Math.max(0, off - 8) * 0.45 - (off < 4 ? 3 : 0) - Math.max(0, 4 - yard);
                    if (heap > 0.4 && z > 10 && ground >= -1) {
                        int full = (int) heap;
                        mix(level, chunk, isGreen ? MOSSY_ROCK : SNOWY, x, ground - 1, z, x, ground + full - 1, z);
                        if (!isGreen) {
                            put(level, chunk, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + (int) ((heap - full) * 7)), x, ground + full, z);
                        } else if (noise(x, z, 4, 84) < 0.45) {
                            put(level, chunk, Blocks.MOSS_CARPET, x, ground + full, z);
                        }
                    }
                }
            }
        }

        // The slabs

        private void slabs(WorldGenLevel level, BoundingBox chunk) {
            for (int i = 0; i < SLABS.length; i++) {
                slab(level, chunk, SLABS[i], i);
            }
        }

        /** A thick sheet that leans over, with a slanted end and broken edges. */
        private void slab(WorldGenLevel level, BoundingBox chunk, double[] slab, int number) {
            double cos = Math.cos(Math.toRadians(slab[2]));
            double sin = Math.sin(Math.toRadians(slab[2]));
            double lean = slab[3];
            double high = slab[4];
            double wide = slab[5] / 2;
            int reach = Mth.ceil(wide + slab[6]);
            for (int y = -7; y <= high; y++) {
                // It gets narrower and thinner towards its end.
                double part = Math.max(0, y / high);
                double thick = slab[6] / 2 * (1.15 - 0.5 * part) * Math.sqrt(1 + lean * lean);
                int middleX = (int) Math.round(slab[0] + cos * lean * y);
                int middleZ = (int) Math.round(slab[1] + sin * lean * y);
                for (int x = middleX - reach; x <= middleX + reach; x++) {
                    for (int z = middleZ - reach; z <= middleZ + reach; z++) {
                        if (!isHere(chunk, x, z)) {
                            continue;
                        }
                        double over = (x - slab[0]) * cos + (z - slab[1]) * sin - lean * y;
                        double along = (z - slab[1]) * cos - (x - slab[0]) * sin;
                        // The end is cut off at a slant, so that it has a point, and the sides have steps in them.
                        double end = high - (number % 2 == 0 ? wide + along : wide - along) * 1.25;
                        double narrow = wide * (1.05 - 0.3 * part) - 0.9 * Math.floorMod(Math.floorDiv(y, 4) + number, 2);
                        if (Math.abs(over) > thick || Math.abs(along) > narrow || y > end) {
                            continue;
                        }
                        boolean isTop = y + 1 > end;
                        boolean isUpperSide = over < 0.9 - thick;
                        double cover = noise(x + y, z, 4, 86);
                        if (isGreen) {
                            // Rock in layers, with ice left in the cracks and moss where it is flat.
                            boolean isCrack = Math.floorMod(y * 2 + (int) Math.round(along) + number * 3, 11) == 0;
                            if (isCrack) {
                                put(level, chunk, Blocks.PACKED_ICE, x, y, z);
                            } else if ((isTop || isUpperSide) && cover > 0.5 && y > 0) {
                                put(level, chunk, Blocks.MOSS_BLOCK, x, y, z);
                            } else {
                                mix(level, chunk, Math.floorMod(Math.floorDiv(y, 3) + number, 2) == 0 ? ROCK : MOSSY_ROCK, x, y, z);
                            }
                        } else if (y > 0 && (isTop || isUpperSide && cover > 0.42)) {
                            put(level, chunk, Blocks.SNOW_BLOCK, x, y, z);
                        } else {
                            // Veins of blue run through it at a slant.
                            boolean isVein = Math.floorMod(y * 2 + (int) Math.round(along) + number * 3, 11) < 3;
                            put(level, chunk, isVein ? Blocks.BLUE_ICE : Blocks.PACKED_ICE, x, y, z);
                        }
                    }
                }
            }
        }

        // The crevasse

        /** The height of the feet of whoever stands in it there. */
        private static int bottom(int z) {
            return z < DOOR ? 0 : Math.max(FLOOR, -(int) Math.round((z - DOOR) * 0.6));
        }

        /** Half as wide as it is at this height. */
        private double width(int x, int z, int up) {
            return 2.3 + 0.13 * up + 1.3 * (noise(x, z + up, 4, 87) - 0.5);
        }

        /** Around all rooms ice or rock that keeps out water and caves. */
        private void skins(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 8; x <= C + 14; x++) {
                for (int z = DOOR; z <= 50; z++) {
                    double off = fromLine(CREVASSE, x, z);
                    if (off > 7.5 || !isHere(chunk, x, z)) {
                        continue;
                    }
                    int bottom = bottom(z);
                    int top = Math.max(-1, ground(x, z) - 1);
                    for (int y = bottom - 3; y <= top; y++) {
                        if (off < width(x, z, Math.max(0, y - bottom)) + 2.6) {
                            mix(level, chunk, y < -7 ? OLD_ICE : isGreen && y > -4 ? ROCK : ICE, x, y, z);
                        }
                    }
                }
            }
            shell(level, chunk, OLD_ICE, C, FLOOR, CAVE, ACROSS, UP, IN, 3);
        }

        private void crevasse(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 8; x <= C + 14; x++) {
                for (int z = DOOR - 1; z <= 50; z++) {
                    double off = fromLine(CREVASSE, x, z);
                    if (off > 7.5 || !isHere(chunk, x, z)) {
                        continue;
                    }
                    int bottom = bottom(z);
                    int top = z >= ROOFED ? bottom + 5 : Math.max(4, ground(x, z) + 3);
                    for (int y = bottom; y <= top; y++) {
                        double half = width(x, z, y - bottom) - (z >= ROOFED ? Math.max(0, y - bottom - 2) * 0.7 : 0);
                        if (off < half && !(y > 3 && z < ROOFED)) {
                            put(level, chunk, Blocks.AIR, x, y, z);
                        }
                    }
                    if (off < width(x, z, 0) && z >= DOOR) {
                        mix(level, chunk, SNOWY, x, bottom - 1, z);
                        // Snow lies against the next step, and makes it lower.
                        if (z > DOOR && z < ROOFED && bottom(z - 1) > bottom) {
                            put(level, chunk, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 4), x, bottom, z);
                        } else if (off > 1.6 && chance(x, 88, z, 4) == 0) {
                            put(level, chunk, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + chance(x, 89, z, 3)), x, bottom, z);
                        }
                    }
                }
            }
            hang(level, chunk, Blocks.SOUL_LANTERN, C + 3, bottom(41) + 3, 40);
            fill(level, chunk, Blocks.IRON_CHAIN, C + 3, bottom(41) + 4, 40, C + 3, bottom(41) + 6, 40);
        }

        // The cave

        private void cave(WorldGenLevel level, BoundingBox chunk) {
            hollow(level, chunk, C, FLOOR, CAVE, ACROSS, UP, IN);
            for (int x = C - 14; x <= C + 14; x++) {
                for (int z = CAVE - 13; z <= CAVE + 13; z++) {
                    if (Math.hypot((x - C) / ACROSS, (z - CAVE) / IN) <= 1) {
                        mix(level, chunk, SNOWY, x, FLOOR - 1, z);
                    }
                }
            }
            // Meltwater has cut a shaft, and daylight falls through it onto the pool. Snow comes in too.
            for (int x = C - 6; x <= C + 6; x++) {
                for (int z = CAVE - 6; z <= CAVE + 6; z++) {
                    int ground = ground(x, z);
                    if (ground == ELSEWHERE) {
                        continue;
                    }
                    double off = Math.hypot(x - C, z - CAVE) + 0.8 * (noise(x, z, 3, 90) - 0.5);
                    if (off < 5) {
                        mix(level, chunk, isGreen ? ROCK : ICE, x, -4, z, x, Math.max(0, ground - 1), z);
                    }
                    for (int y = FLOOR + 7; y < Math.max(ground, 1) + 4; y++) {
                        // Wider at the bottom and at the rim.
                        if (off < 2.6 + Math.max(0, -y - 3) * 0.5 + Math.max(0, y - Math.max(ground, 0) + 1) * 0.7) {
                            put(level, chunk, Blocks.AIR, x, y, z);
                        }
                    }
                }
            }
        }

        /** Clear ice over a pine that fell into the water, with its roots. */
        private void pool(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 10; x <= C + 10; x++) {
                for (int z = CAVE - 9; z <= CAVE + 9; z++) {
                    double part = Math.hypot((x - C) / 8.6, (z - CAVE) / 7.6) + 0.25 * (noise(x, z, 4, 91) - 0.5);
                    if (part >= 1 || !isHere(chunk, x, z)) {
                        continue;
                    }
                    put(level, chunk, part > 0.86 ? Blocks.PACKED_ICE : Blocks.ICE, x, FLOOR - 1, z);
                    put(level, chunk, Blocks.ICE, x, FLOOR - 2, z);
                    put(level, chunk, Blocks.BLUE_ICE, x, FLOOR - 3, z);
                }
            }
            for (int along = -6; along <= 6; along++) {
                int bend = (int) Math.round(1.6 * Math.sin(along * 0.45));
                put(level, chunk, log(Blocks.SPRUCE_LOG, Direction.Axis.X), C + along, FLOOR - 2, CAVE + bend);
                if (along >= -2 && along <= 4 && along % 2 == 0) {
                    int length = along == 4 || along == -2 ? 2 : 3;
                    for (int side : new int[] {-1, 1}) {
                        for (int i = 1; i <= length; i++) {
                            put(level, chunk, log(Blocks.SPRUCE_LOG, Direction.Axis.Z), C + along - (i == length ? 1 : 0), FLOOR - 2, CAVE + bend + side * i);
                        }
                    }
                }
            }
            for (int i = 0; i < 3; i++) {
                for (int side = -1; side <= 1; side++) {
                    if (!(i == 1 && side != 0) || i == 0) {
                        put(level, chunk, Blocks.SPRUCE_WOOD, C + 6 + i, FLOOR - 2, CAVE + 1 + side);
                    }
                }
            }
        }

        /** Pillars of ice from floor to ceiling along the walls, and points that hang down between them. */
        private void icicles(WorldGenLevel level, BoundingBox chunk) {
            for (int[] at : new int[][] {{-10, -4, 2}, {10, -5, 2}, {-9, 6, 2}, {10, 5, 2}, {-4, 10, 1}, {5, 10, 1}}) {
                for (int up = -1; up <= 10; up++) {
                    // Thin in the middle, where the drop from above met the one from below.
                    double radius = at[2] * (0.55 + 0.9 * Math.abs(up - 4.5) / 6);
                    int half = Mth.ceil(radius);
                    for (int x = -half; x <= half; x++) {
                        for (int z = -half; z <= half; z++) {
                            if (Math.hypot(x, z) <= radius) {
                                put(level, chunk, Math.floorMod(up + x, 5) == 0 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE, C + at[0] + x, FLOOR + up, CAVE + at[1] + z);
                            }
                        }
                    }
                }
            }
            for (int x = C - 12; x <= C + 12; x++) {
                for (int z = CAVE - 11; z <= CAVE + 11; z++) {
                    if (chance(x, 92, z, 13) != 0 || !isHere(chunk, x, z)) {
                        continue;
                    }
                    double flat = Mth.square((x - C) / ACROSS) + Mth.square((z - CAVE) / IN);
                    if (flat > 0.85 || flat < 0.17) {
                        continue;
                    }
                    int ceiling = FLOOR + (int) Math.floor(UP * Math.sqrt(1 - flat)) + 1;
                    int length = 1 + chance(x, 93, z, 3);
                    for (int y = ceiling; y >= Math.max(ceiling - length, FLOOR + 4); y--) {
                        put(level, chunk, y > ceiling - length ? Blocks.PACKED_ICE.defaultBlockState()
                                : Blocks.ICE_CRYSTAL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.DOWN), x, y, z);
                    }
                }
            }
        }

        /** At the far end stands the sled of the hunters, with everything on it. Whatever pulled it is gone. */
        private void hoard(WorldGenLevel level, BoundingBox chunk) {
            int z = CAVE + 9;
            mix(level, chunk, ICE, C - 3, FLOOR - 1, z - 1, C + 3, FLOOR - 1, z + 1);
            generateAirBox(level, chunk, C - 3, FLOOR, z - 1, C + 3, FLOOR + 3, z + 1);
            for (int x = C - 2; x <= C + 2; x++) {
                put(level, chunk, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X), x, FLOOR, z);
                put(level, chunk, Blocks.SPRUCE_SLAB, x, FLOOR, z + 1);
            }
            stair(level, chunk, Blocks.SPRUCE_STAIRS, Direction.WEST, Half.TOP, C + 3, FLOOR, z);
            loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, BACK), Lairs.LOOT, C, FLOOR + 1, z);
            put(level, chunk, Blocks.BARREL, C + 1, FLOOR + 1, z);
            put(level, chunk, Blocks.WOOL.brown(), C - 1, FLOOR + 1, z);
            put(level, chunk, Blocks.SOUL_LANTERN, C + 1, FLOOR + 2, z);
            put(level, chunk, Blocks.CARPET.white(), C - 1, FLOOR + 2, z);
            skull(level, chunk, C - 2, FLOOR + 1, z, 7);
            for (int[] at : new int[][] {{-8, -8}, {8, -8}, {-12, 1}, {12, 0}, {-7, 9}, {8, 8}}) {
                put(level, chunk, Blocks.PACKED_ICE_BRICKS, C + at[0], FLOOR, CAVE + at[1]);
                put(level, chunk, Blocks.SOUL_LANTERN, C + at[0], FLOOR + 1, CAVE + at[1]);
            }
            put(level, chunk, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Z), C - 9, FLOOR, CAVE + 1);
            put(level, chunk, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X), C + 9, FLOOR, CAVE - 1);
            skull(level, chunk, C + 9, FLOOR, CAVE + 1, 13);
        }

        // Those who came before

        /** Rope and boards over the crevasse. The middle has fallen in. */
        private void bridge(WorldGenLevel level, BoundingBox chunk) {
            int z = 27;
            for (int x = C - 4; x <= C + 13; x++) {
                int from = x - C - 4;
                if (from >= -1 && from <= 2) {
                    continue;
                }
                int y = Math.abs(from) > 4 ? 0 : -1;
                put(level, chunk, chance(x, 94, z, 2) == 0 ? Blocks.SPRUCE_SLAB : Blocks.DARK_OAK_SLAB, x, y + 1, z);
                put(level, chunk, Blocks.SPRUCE_SLAB, x, y + 1, z + 1);
            }
            for (int x : new int[] {C - 4, C + 12}) {
                fill(level, chunk, Blocks.STRIPPED_SPRUCE_LOG, x, -3, z - 1, x, 3, z - 1);
                fill(level, chunk, Blocks.STRIPPED_SPRUCE_LOG, x, -3, z + 2, x, 3, z + 2);
            }
        }

        private void camp(WorldGenLevel level, BoundingBox chunk) {
            // A tent of hides, with snow on it.
            int x = C - 15;
            int z = 4;
            int y = 0;
            for (int along = 0; along < 5; along++) {
                for (int across = -2; across <= 2; across++) {
                    foot(level, chunk, isGreen ? Blocks.COARSE_DIRT : Blocks.SNOW_BLOCK, x + across, -1, z + along);
                    generateAirBox(level, chunk, x + across, y, z + along, x + across, y + 4, z + along);
                    int side = Math.abs(across);
                    if (side == 0) {
                        put(level, chunk, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Z), x, y + 3, z + along);
                        put(level, chunk, Blocks.SNOW, x, y + 4, z + along);
                    } else if (!(side == 1 && along == 3 && across > 0)) {
                        Block hide = chance(x + across, 95, z + along, 3) == 0 ? Blocks.WOOL_STAIRS.lightGray() : Blocks.WOOL_STAIRS.brown();
                        stair(level, chunk, hide, across < 0 ? Direction.EAST : Direction.WEST, Half.BOTTOM, x + across, y + 3 - side, z + along);
                        if (side == 2) {
                            put(level, chunk, Blocks.WOOL.brown(), x + across, y, z + along);
                        }
                    }
                }
            }
            for (int along : new int[] {0, 4}) {
                fill(level, chunk, Blocks.SPRUCE_FENCE, x, y, z + along, x, y + 1, z + along);
                put(level, chunk, fence(Blocks.SPRUCE_FENCE, Direction.WEST, Direction.EAST), x, y + 2, z + along);
            }
            put(level, chunk, Blocks.CARPET.lightGray(), x + 1, y, z + 2);
            put(level, chunk, Blocks.CARPET.lightGray(), x + 1, y, z + 3);
            put(level, chunk, Blocks.BARREL, x - 1, y, z + 3);
            // The fire went out, and froze.
            int fireX = x + 6;
            int fireZ = z + 2;
            for (int acrossX = -2; acrossX <= 2; acrossX++) {
                for (int along = -2; along <= 2; along++) {
                    foot(level, chunk, isGreen ? Blocks.COARSE_DIRT : Blocks.SNOW_BLOCK, fireX + acrossX, -1, fireZ + along);
                    generateAirBox(level, chunk, fireX + acrossX, 0, fireZ + along, fireX + acrossX, 3, fireZ + along);
                }
            }
            put(level, chunk, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false), fireX, 0, fireZ);
            put(level, chunk, log(Blocks.SPRUCE_LOG, Direction.Axis.X), fireX, 0, fireZ + 2);
            put(level, chunk, log(Blocks.SPRUCE_LOG, Direction.Axis.X), fireX + 1, 0, fireZ + 2);
            put(level, chunk, log(Blocks.SPRUCE_LOG, Direction.Axis.Z), fireX - 2, 0, fireZ);
            // One of them still sits there, in a block of ice.
            put(level, chunk, Blocks.PACKED_ICE, fireX + 2, 0, fireZ - 1);
            skull(level, chunk, fireX + 2, 1, fireZ - 1, 4);
            put(level, chunk, Blocks.LANTERN, fireX + 1, 1, fireZ + 2);
        }

        /** They marked the way for those who were to follow. */
        private void banners(WorldGenLevel level, BoundingBox chunk) {
            int[][] poles = {{C - 5, 12, 3, 7}, {C + 5, 13, 4, 9}, {C - 9, 1, 3, 6}, {C + 8, 5, 3, 8}};
            for (int[] pole : poles) {
                int ground = ground(pole[0], pole[1]);
                if (ground == ELSEWHERE) {
                    continue;
                }
                int y = Math.max(ground, 0);
                foot(level, chunk, Blocks.PACKED_ICE, pole[0], y - 1, pole[1]);
                put(level, chunk, Blocks.PACKED_ICE, pole[0], y, pole[1]);
                fill(level, chunk, Blocks.SPRUCE_FENCE, pole[0], y + 1, pole[1], pole[0], y + pole[2] - 1, pole[1]);
                put(level, chunk, Blocks.BANNER.lightBlue().defaultBlockState().setValue(BannerBlock.ROTATION, pole[3]), pole[0], y + pole[2], pole[1]);
            }
        }
    }
}
