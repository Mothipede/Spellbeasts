package dev.spellbeasts.lair;

import dev.spellbeasts.beast.BeastGroup;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * The long barrow of a king. Somebody has driven a sword as high as a tower through its roof, down into the tomb. One comes past
 * standing stones to a front of huge slabs. The way in bends round a carved stone and leads down to a hall with a stepped vault
 * and burial shelves, where the light falls in along the blade.
 */
final class PlainsLair extends LairDesign {
    private static final StructurePieceType PIECE = Lairs.piece("lair_plains", Piece::new);

    PlainsLair() {
        super("plains", BeastGroup.PLAINS);
    }

    @Override
    protected OptionalInt height(Site site) {
        return site.level(-13, -12, 13, 48, 7);
    }

    @Override
    protected int tries() {
        return 10;
    }

    @Override
    public List<LairPiece> pieces(BlockPos door, Direction ahead, Holder<Biome> biome) {
        return List.of(new Piece(door, ahead, biome.is(BiomeTags.IS_SAVANNA)));
    }

    /**
     * @param slab the huge stones, which nobody has cut
     * @param wall smaller stones between them
     */
    private record Stone(LairPiece.Mix slab, LairPiece.Mix wall, LairPiece.Mix trodden, LairPiece.Mix floor, Block cut, Block carved, Block stairs, Block half) {
        static final Stone GREY = new Stone(
                LairPiece.Mix.of(Blocks.STONE, Blocks.ANDESITE, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE),
                LairPiece.Mix.of(Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.ANDESITE, Blocks.MOSSY_COBBLESTONE),
                LairPiece.Mix.of(Blocks.DIRT_PATH, Blocks.GRAVEL, Blocks.PACKED_MUD, Blocks.DIRT_PATH),
                LairPiece.Mix.of(Blocks.STONE_BRICKS, Blocks.GRAVEL, Blocks.CRACKED_STONE_BRICKS, Blocks.PACKED_MUD, Blocks.MOSSY_STONE_BRICKS),
                Blocks.POLISHED_ANDESITE, Blocks.CHISELED_STONE_BRICKS, Blocks.COBBLESTONE_STAIRS, Blocks.COBBLESTONE_SLAB);
        static final Stone BROWN = new Stone(
                LairPiece.Mix.of(Blocks.GRANITE, Blocks.POLISHED_GRANITE, Blocks.PACKED_MUD, Blocks.TERRACOTTA),
                LairPiece.Mix.of(Blocks.PACKED_MUD, Blocks.GRANITE, Blocks.MUD_BRICKS, Blocks.GRANITE),
                LairPiece.Mix.of(Blocks.DIRT_PATH, Blocks.PACKED_MUD, Blocks.GRAVEL, Blocks.DIRT_PATH),
                LairPiece.Mix.of(Blocks.MUD_BRICKS, Blocks.PACKED_MUD, Blocks.POLISHED_GRANITE, Blocks.GRAVEL),
                Blocks.POLISHED_GRANITE, Blocks.MUD_BRICKS, Blocks.GRANITE_STAIRS, Blocks.GRANITE_SLAB);
    }

    static final class Piece extends LandPiece {
        private static final int C = 16;
        /** The front of the barrow. */
        private static final int D = 20;
        private static final int LENGTH = 74;
        private static final int FLOOR = -7;
        private static final int HALL = D + 22;
        private static final int HALL_END = HALL + 24;
        /** Half the width of the hall. */
        private static final int WIDE = 10;
        private static final int SWORD = HALL + 18;
        private static final int GUARD = 19;
        private static final Mix BLADE = Mix.of(Blocks.POLISHED_TUFF, Blocks.CUT_COPPER.waxed().exposed(), Blocks.TUFF, Blocks.POLISHED_TUFF);
        private static final Way PASSAGE = new Way(2.5, 4, new double[][] {{C, 0, D - 1}, {C, 0, D + 7}, {C - 8, -3.5, D + 10}, {C - 8, FLOOR, D + 18},
                {C - 8, FLOOR, HALL + 1}});
        private static final Way TRAIL = new Way(1.8, 0, new double[][] {{C - 9, 0, 0}, {C - 6, 0, 8}, {C, 0, 15}, {C, 0, D}});

        private final boolean isSavanna;
        private final Stone stone;

        Piece(BlockPos door, Direction ahead, boolean isSavanna) {
            super(PIECE, door, ahead, C, C, -FLOOR + 4, 30, D, LENGTH - D);
            this.isSavanna = isSavanna;
            stone = isSavanna ? Stone.BROWN : Stone.GREY;
        }

        Piece(CompoundTag tag) {
            super(PIECE, tag);
            isSavanna = tag.getBooleanOr("Savanna", false);
            stone = isSavanna ? Stone.BROWN : Stone.GREY;
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putBoolean("Savanna", isSavanna);
        }

        @Override
        public BlockPos entrance() {
            return new BlockPos(C, 0, D - 4);
        }

        @Override
        public BlockPos home() {
            return new BlockPos(C, FLOOR, HALL + 9);
        }

        @Override
        public int homeRadius() {
            return 14;
        }

        @Override
        protected void build(WorldGenLevel level, BoundingBox chunk) {
            for (int x = 0; x <= 2 * C; x++) {
                for (int z = 0; z <= LENGTH; z++) {
                    shape(level, chunk, x, z, ground(x, z), top(x, z), Blocks.GRASS_BLOCK, Blocks.DIRT);
                }
            }
            trail(level, chunk, stone.trodden, TRAIL);
            avenue(level, chunk);
            shells(level, chunk);
            front(level, chunk);
            wayHollow(level, chunk, stone.floor, stone.half, PASSAGE, stone.cut.defaultBlockState());
            passage(level, chunk);
            hall(level, chunk);
            graves(level, chunk);
            dais(level, chunk);
            crack(level, chunk);
            sword(level, chunk);
            camp(level, chunk);
        }

        // The land

        /** Where the barrow begins: its front is bent like the horns of a bull. */
        private static int frontAt(int x) {
            return D + 1 - (int) (6 * Mth.square(Math.max(0, Math.abs(x - C) - 3) / 11.0));
        }

        @Override
        protected int top(int x, int z) {
            int ground = ground(x, z);
            if (ground == ELSEWHERE) {
                return ELSEWHERE;
            }
            // Level in front of the door, and more and more like the land was further away from it.
            double away = z <= D + 2 ? away(x, z, C - 7, 9, C + 7, D + 8) : Integer.MAX_VALUE;
            int top = (int) Math.clamp(ground, -away * 0.6, away * 0.6);
            int front = frontAt(x);
            if (z > front) {
                double along = (z - front) / 48.0;
                double wide = Mth.lerp(along, 15.5, 11);
                double across = (x - C) / wide;
                double end = Math.max(0, z - D - 38) / 13.0;
                double away2 = across * across + end * end;
                if (away2 < 1) {
                    top = Math.max(top, (int) Math.round(Mth.lerp(along, 9.4, 6.4) * Math.pow(1 - away2, 0.55) + 1.4 * noise(x, z, 4, 1) - 0.7));
                }
            }
            // The burial shelves must stay covered.
            if (z >= HALL - 2 && z <= HALL_END + 2) {
                top = Math.max(top, -1 - Math.max(0, Math.abs(x - C) - 14));
            }
            return top;
        }

        /** Stones along the way, two by two. One has fallen, one has lost its head. */
        private void avenue(WorldGenLevel level, BoundingBox chunk) {
            int[][] stones = {{2, 1, 4}, {13, 2, 5}, {4, 8, 5}, {15, 8, 2}, {23, 5, 3}, {8, 14, 3}, {28, 11, 4}};
            for (int[] at : stones) {
                menhir(level, chunk, at[0], at[1], at[2]);
            }
            Paint slab = stones(level, chunk, stone.slab);
            limb(chunk, slab, new double[] {21, -0.4, 9, 1.1}, new double[] {24, -0.2, 13, 1.1});
        }

        /** It leans a little, is wider at its foot, and goes deep down, whatever the land is like. */
        private void menhir(WorldGenLevel level, BoundingBox chunk, int x, int z, int height) {
            int lean = chance(x, 31, z, 2) == 0 ? -1 : 1;
            mix(level, chunk, stone.slab, x, -4, z, x + 1, height - 1, z);
            mix(level, chunk, stone.slab, x, -4, z + 1, x + 1, height / 2, z + 1);
            mix(level, chunk, stone.slab, lean > 0 ? x + 1 : x, height, z);
            stair(level, chunk, stone.stairs, lean > 0 ? Direction.EAST : Direction.WEST, Half.BOTTOM, lean > 0 ? x : x + 1, height, z);
            if (isHere(chunk, x, z + 1)) {
                put(level, chunk, stone.half, x + chance(x, 32, z, 2), height / 2 + 1, z + 1);
            }
        }

        // The front

        /** All the rock and masonry, which the rooms are then cut out of. */
        private void shells(WorldGenLevel level, BoundingBox chunk) {
            wayShell(level, chunk, stone.wall, PASSAGE, 2);
            for (int x = C - WIDE - 5; x <= C + WIDE + 5; x++) {
                int across = Math.abs(x - C);
                for (int z = HALL - 2; z <= HALL_END + 2; z++) {
                    // The burial shelves need more room, but not over their whole length.
                    if (isHere(chunk, x, z) && (across <= WIDE + 2 || grave(z) <= 2)) {
                        int high = across > WIDE + 2 ? FLOOR + 4 : Math.min(vault(across) + 1, top(x, z) - 2);
                        mix(level, chunk, stone.wall, x, FLOOR - 2, z, x, high, z);
                    }
                }
            }
        }

        private void front(WorldGenLevel level, BoundingBox chunk) {
            // Slabs on edge, lower and lower to both sides. Some have broken.
            int[][] slabs = {{3, 5, 7, 7}, {6, 7, 6, 4}, {8, 9, 5, 5}, {10, 12, 4, 3}, {13, 14, 3, 1}};
            for (int side : new int[] {-1, 1}) {
                for (int[] slab : slabs) {
                    int high = slab[side < 0 ? 2 : 3];
                    int z = frontAt(C + side * (slab[0] + slab[1]) / 2 + (side < 0 ? 1 : 0));
                    for (int across = slab[0]; across <= slab[1]; across++) {
                        int x = C + side * across;
                        boolean isGap = across == slab[1];
                        int top = isGap ? high - 2 : high - (across == slab[0] && slab[0] > 3 ? 1 : 0);
                        mix(level, chunk, isGap ? stone.wall : stone.slab, x, -4, z, x, top - 1, z + 1);
                        if (!isGap) {
                            mix(level, chunk, stone.slab, x, -4, z - 1, x, top - 2 - chance(x, 33, z, 2), z - 1);
                            if (chance(x, 34, z, 2) == 0) {
                                put(level, chunk, stone.half, x, top, z);
                            }
                        }
                    }
                }
                // The two at the door stand out.
                for (int across = 3; across <= 4; across++) {
                    mix(level, chunk, stone.slab, C + side * across, -3, D - 2, C + side * across, 4, D + 1);
                }
                put(level, chunk, stone.carved, C + side * 3, 2, D - 2);
                put(level, chunk, stone.carved, C + side * 3, 3, D - 2);
            }
            // The slab across the door, with a second one on top that has slipped.
            mix(level, chunk, stone.slab, C - 6, 5, D - 2, C + 5, 6, D + 2);
            for (int x = C - 5; x <= C + 4; x++) {
                stair(level, chunk, stone.stairs, AHEAD, Half.TOP, x, 5, D - 3);
            }
            put(level, chunk, stone.half, C + 5, 7, D - 1);
            mix(level, chunk, stone.slab, C - 4, 7, D - 1, C + 2, 8, D + 1);
            for (int z = D - 1; z <= D + 1; z++) {
                stair(level, chunk, stone.stairs, Direction.WEST, Half.BOTTOM, C + 3, 7, z);
                stair(level, chunk, stone.stairs, Direction.EAST, Half.BOTTOM, C - 5, 7, z);
            }
            put(level, chunk, stone.half, C - 2, 9, D);
            put(level, chunk, stone.half, C - 1, 9, D);
            // The mark of the king, in old red paint.
            int[][] mark = {{-2, 6}, {-1, 5}, {0, 6}, {1, 5}, {2, 6}};
            for (int[] at : mark) {
                put(level, chunk, Blocks.DYED_TERRACOTTA.red(), C + at[0], at[1], D - 2);
            }
            for (int z = D - 2; z <= D + 2; z++) {
                generateAirBox(level, chunk, C - 2, 0, z, C + 2, 4, z);
                mix(level, chunk, stone.floor, C - 2, -1, z, C + 2, -1, z);
            }
            for (int side : new int[] {-1, 1}) {
                stake(level, chunk, C + side * 6, D - 6, 2 + (side + 1) / 2, side < 0 ? 1 : 15);
            }
            stake(level, chunk, C + 9, D - 7, 2, 14);
        }

        /** A warning. */
        private void stake(WorldGenLevel level, BoundingBox chunk, int x, int z, int height, int turn) {
            int y = top(x, z);
            if (y != ELSEWHERE) {
                fill(level, chunk, Blocks.SPRUCE_FENCE, x, y, z, x, y + height - 1, z);
                put(level, chunk, skull(turn), x, y + height, z);
            }
        }

        /** One comes straight to a stone with a picture, and has to go round it. */
        private void passage(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 1; x <= C + 1; x++) {
                for (int y = 0; y <= 2; y++) {
                    put(level, chunk, x == C || y == 1 ? stone.carved : stone.cut, x, y, D + 9);
                }
            }
            put(level, chunk, Blocks.DYED_TERRACOTTA.red(), C, 1, D + 9);
            hang(level, chunk, C - 1, 3, D + 6);
            put(level, chunk, Blocks.COBWEB, C + 2, 3, D + 6);
            put(level, chunk, Blocks.DECORATED_POT, C + 2, 0, D + 7);
            put(level, chunk, skull(3), C - 10, FLOOR, D + 19);
            wayLight(level, chunk, PASSAGE, C - 9, D + 14);
        }

        // The hall

        /** The lowest block of the vault, so many blocks from the middle. Each layer juts out a bit further than the one below. */
        private static int vault(int across) {
            return FLOOR + 9 - (int) (Math.max(0, Math.min(across, WIDE) - 2) * 0.65);
        }

        private void hall(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - WIDE; x <= C + WIDE; x++) {
                int across = Math.abs(x - C);
                Direction out = x < C ? Direction.WEST : Direction.EAST;
                for (int z = HALL; z <= HALL_END; z++) {
                    if (!isHere(chunk, x, z)) {
                        continue;
                    }
                    for (int y = FLOOR; y < vault(across); y++) {
                        put(level, chunk, Blocks.AIR, x, y, z);
                    }
                    mix(level, chunk, stone.floor, x, FLOOR - 1, z);
                    if (vault(across + 1) < vault(across) && across < WIDE) {
                        stair(level, chunk, stone.stairs, out, Half.TOP, x, vault(across) - 1, z);
                    }
                    // Ribs of cut stone, from the floor up to the top.
                    if ((z - HALL) % 6 == 3) {
                        put(level, chunk, stone.cut, x, vault(across) - 1, z);
                        if (across == WIDE) {
                            fill(level, chunk, stone.cut, x, FLOOR, z, x, vault(across) - 1, z);
                        } else if (across == WIDE - 1) {
                            stair(level, chunk, stone.stairs, out, Half.TOP, x, vault(across) - 2, z);
                            stair(level, chunk, stone.stairs, out, Half.BOTTOM, x, FLOOR, z);
                        }
                    }
                }
            }
            // A worn strip of finer stone from the door to the tomb.
            for (int z = HALL + 2; z < SWORD - 3; z++) {
                for (int x = C - 2; x <= C + 2; x++) {
                    if (chance(x, 35, z, 5) > 0) {
                        put(level, chunk, Math.abs(x - C) == 2 ? stone.carved : stone.cut, x, FLOOR - 1, z);
                    }
                }
            }
            pillar(level, chunk, C - 7, HALL + 6, 9);
            pillar(level, chunk, C + 6, HALL + 6, 2);
            pillar(level, chunk, C - 7, HALL + 12, 3);
            pillar(level, chunk, C + 6, HALL + 12, 9);
            // The two that fell lie where they came down.
            Paint slab = stones(level, chunk, stone.slab);
            limb(chunk, slab, new double[] {C + 5, FLOOR + 0.4, HALL + 3.5, 1.1}, new double[] {C + 0.5, FLOOR + 0.3, HALL + 1.5, 1.1});
            limb(chunk, slab, new double[] {C - 8.5, FLOOR + 0.4, HALL + 15.5, 1.1}, new double[] {C - 6, FLOOR + 0.3, HALL + 18.5, 1.1});
            hang(level, chunk, C - 4, vault(4) - 3, HALL + 9, 2);
            candles(level, chunk, Blocks.CANDLE, C + 3, FLOOR, HALL, 3);
            candles(level, chunk, Blocks.CANDLE, C + 4, FLOOR, HALL, 1);
            hang(level, chunk, C + 7, vault(7) - 2, HALL + 3, 1);
        }

        /** An upright slab two blocks wide. @param height how much of it still stands */
        private void pillar(WorldGenLevel level, BoundingBox chunk, int x, int z, int height) {
            for (int atX = x; atX <= x + 1; atX++) {
                for (int atZ = z; atZ <= z + 1; atZ++) {
                    int full = vault(Math.abs(atX - C)) - FLOOR;
                    int high = height >= full ? full : height - chance(atX, 36, atZ, 2);
                    mix(level, chunk, stone.slab, atX, FLOOR, atZ, atX, FLOOR + high - 1, atZ);
                    if (high < full && chance(atX, 37, atZ, 2) == 0) {
                        put(level, chunk, stone.half, atX, FLOOR + high, atZ);
                    }
                }
            }
            if (height > 3) {
                put(level, chunk, stone.carved, x < C ? x + 1 : x, FLOOR + 3, z);
                put(level, chunk, stone.carved, x < C ? x + 1 : x, FLOOR + 3, z + 1);
                ledge(level, chunk, stone.stairs, Half.BOTTOM, false, FLOOR, x - 1, z - 1, x + 2, z + 2);
            }
        }

        /** How far it is from here to the middle of the nearest shelf, along the hall. */
        private static int grave(int z) {
            return Math.abs(Math.floorMod(z - HALL + 3, 6) - 3);
        }

        /** Between the ribs lie those who served him, in shelves in the walls. */
        private void graves(WorldGenLevel level, BoundingBox chunk) {
            for (int side : new int[] {-1, 1}) {
                for (int z = HALL + 6; z <= HALL_END - 6; z += 6) {
                    int x = C + side * (WIDE + 1);
                    int deep = x + side;
                    generateAirBox(level, chunk, Math.min(x, deep), FLOOR + 1, z - 1, Math.max(x, deep), FLOOR + 3, z + 1);
                    fill(level, chunk, stone.cut, Math.min(x, deep), FLOOR, z - 1, Math.max(x, deep), FLOOR, z + 1);
                    for (int along : new int[] {-2, 2}) {
                        put(level, chunk, stone.cut, x, FLOOR + 2, z + along);
                    }
                    stair(level, chunk, stone.stairs, AHEAD, Half.TOP, x, FLOOR + 3, z + 1);
                    stair(level, chunk, stone.stairs, BACK, Half.TOP, x, FLOOR + 3, z - 1);
                    int kind = chance(x, 38, z, 3);
                    put(level, chunk, skull(side < 0 ? 12 : 4), x, FLOOR + 1, z - 1);
                    if (kind == 0) {
                        // Still closed.
                        fill(level, chunk, Blocks.SPRUCE_SLAB, Math.min(x, deep), FLOOR + 1, z, Math.max(x, deep), FLOOR + 1, z + 1);
                        candles(level, chunk, Blocks.CANDLE, deep, FLOOR + 1, z - 1, 2);
                    } else if (kind == 1) {
                        put(level, chunk, log(Blocks.BONE_BLOCK, Direction.Axis.Z), deep, FLOOR + 1, z);
                        put(level, chunk, Blocks.COBWEB, deep, FLOOR + 2, z + 1);
                    } else {
                        put(level, chunk, Blocks.DECORATED_POT, x, FLOOR + 1, z + 1);
                        put(level, chunk, Blocks.WOOL_SLAB.red(), deep, FLOOR + 1, z);
                    }
                }
            }
        }

        /** Two steps up to the tomb that the sword has split. */
        private void dais(WorldGenLevel level, BoundingBox chunk) {
            mix(level, chunk, stone.floor, C - 5, FLOOR, SWORD - 2, C + 5, FLOOR, HALL_END);
            for (int x = C - 5; x <= C + 5; x++) {
                stair(level, chunk, stone.stairs, AHEAD, Half.BOTTOM, x, FLOOR, SWORD - 3);
            }
            for (int side : new int[] {-1, 1}) {
                for (int z = SWORD - 2; z <= HALL_END; z++) {
                    stair(level, chunk, stone.stairs, side < 0 ? Direction.EAST : Direction.WEST, Half.BOTTOM, C + side * 6, FLOOR, z);
                }
                // The lid, broken in two, with the king's things around it.
                for (int x = 1; x <= 3; x++) {
                    for (int z = SWORD - 1; z <= SWORD + 2; z++) {
                        put(level, chunk, x == 3 || Math.abs(z - SWORD - 0.5) > 1 ? stone.cut : stone.carved, C + side * x, FLOOR + 1, z);
                        if (x > 1 || side < 0) {
                            put(level, chunk, stone.half, C + side * x, FLOOR + 2, z);
                        }
                    }
                }
                candles(level, chunk, Blocks.DYED_CANDLE.red(), C + side * 4, FLOOR + 1, SWORD - 2, 3);
                candles(level, chunk, Blocks.DYED_CANDLE.red(), C + side * 5, FLOOR + 1, SWORD - 1, 2);
                put(level, chunk, Blocks.DECORATED_POT, C + side * 4, FLOOR + 1, HALL_END);
            }
            put(level, chunk, log(Blocks.BONE_BLOCK, Direction.Axis.X), C + 1, FLOOR + 2, SWORD);
            put(level, chunk, skull(1), C + 2, FLOOR + 3, SWORD - 1);
            loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, BACK), Lairs.LOOT, C, FLOOR + 1, HALL_END);
            put(level, chunk, Blocks.DYED_TERRACOTTA.red(), C, FLOOR + 3, HALL_END + 1);
            put(level, chunk, stone.carved, C - 1, FLOOR + 3, HALL_END + 1);
            put(level, chunk, stone.carved, C + 1, FLOOR + 3, HALL_END + 1);
        }

        /** The hole that the sword has made. The light falls through it on the tomb. */
        private void crack(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 5; x <= C + 7; x++) {
                for (int z = SWORD - 4; z <= SWORD + 5; z++) {
                    int top = top(x, z);
                    if (top == ELSEWHERE) {
                        continue;
                    }
                    double away = Mth.square((x - C - 1) / 4.6) + Mth.square((z - SWORD - 0.5) / 3.2) + 0.5 * noise(x, z, 2, 3);
                    if (away < 1) {
                        for (int y = vault(Math.abs(x - C)) - 1; y <= top; y++) {
                            put(level, chunk, Blocks.AIR, x, y, z);
                        }
                    } else if (away < 1.5) {
                        mix(level, chunk, stone.wall, x, vault(Math.abs(x - C)), z, x, top - 1, z);
                    }
                }
            }
            // What came down with it.
            for (int[] at : new int[][] {{-8, -1, 2}, {-9, 0, 2}, {-8, 1, 1}, {7, 2, 1}, {8, 3, 2}, {8, 2, 1}, {9, 3, 1}, {-7, 2, 1}}) {
                mix(level, chunk, stone.wall, C + at[0], FLOOR, SWORD + at[1], C + at[0], FLOOR + at[2] - 1, SWORD + at[1]);
                put(level, chunk, chance(at[0], 39, at[1], 2) == 0 ? stone.half : Blocks.MOSS_CARPET, C + at[0], FLOOR + at[2], SWORD + at[1]);
            }
        }

        private void sword(WorldGenLevel level, BoundingBox chunk) {
            for (int y = FLOOR; y <= GUARD + 9; y++) {
                int x = C + Math.round((y - FLOOR) * 0.13F);
                if (y < GUARD) {
                    int half = Math.min(2, y - FLOOR);
                    for (int across = -half; across <= half; across++) {
                        for (int z = SWORD; z <= SWORD + 1; z++) {
                            if (across == 0 && half == 2) {
                                put(level, chunk, Blocks.POLISHED_DEEPSLATE, x + across, y, z);
                            } else if (Math.abs(across) == 2) {
                                // Notches.
                                if (chance(across, y, 41, 7) > 0) {
                                    put(level, chunk, Blocks.POLISHED_ANDESITE, x + across, y, z);
                                }
                            } else {
                                mix(level, chunk, BLADE, x + across, y, z);
                            }
                        }
                    }
                } else if (y <= GUARD + 1) {
                    // Bent down at both ends.
                    for (int across = -6; across <= 6; across++) {
                        int down = Math.abs(across) >= 5 ? 1 : 0;
                        Block copper = Math.abs(across) % 3 == 2 ? Blocks.CHISELED_COPPER.waxed().weathered() : Blocks.CUT_COPPER.waxed().exposed();
                        fill(level, chunk, copper, x + across, y - down, SWORD - (across == 0 ? 1 : 0), x + across, y - down, SWORD + 1 + (across == 0 ? 1 : 0));
                    }
                } else if (y <= GUARD + 6) {
                    Block grip = (y - GUARD) % 2 == 0 ? Blocks.STRIPPED_DARK_OAK_LOG : Blocks.DARK_OAK_LOG;
                    fill(level, chunk, grip, x, y, SWORD, x + 1, y, SWORD + 1);
                } else {
                    int half = y == GUARD + 8 ? 1 : 0;
                    fill(level, chunk, Blocks.CUT_COPPER.waxed().exposed(), x - half, y, SWORD - half, x + 1 + half, y, SWORD + 1 + half);
                }
            }
            // The rags of a banner.
            int x = C + 3;
            int[][] rags = {{-5, 6}, {-4, 4}, {-3, 2}, {4, 3}, {5, 1}};
            for (int[] rag : rags) {
                fill(level, chunk, Blocks.WOOL.red(), x + rag[0], GUARD - 1 - rag[1], SWORD, x + rag[0], GUARD - 1, SWORD);
            }
        }

        // Those who came before

        /** A cart that got no further, and the fire of those who pulled it. */
        private void camp(WorldGenLevel level, BoundingBox chunk) {
            BlockState fire = Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false);
            lie(level, chunk, fire, C + 5, 11);
            lie(level, chunk, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X), C + 5, 9);
            lie(level, chunk, Blocks.HAY_BLOCK, C + 3, 12);
            // The land here is level.
            int x = C - 7;
            int z = 11;
            for (int atX = x; atX <= x + 1; atX++) {
                for (int atZ = z; atZ <= z + 2; atZ++) {
                    put(level, chunk, atZ == z + 2 ? Blocks.SPRUCE_PLANKS : Blocks.SPRUCE_SLAB, atX, 0, atZ);
                }
            }
            put(level, chunk, Blocks.BARREL, x, 1, z + 2);
            board(level, chunk, Blocks.DARK_OAK_TRAPDOOR, Direction.WEST, x - 1, 0, z + 2);
            board(level, chunk, Blocks.DARK_OAK_TRAPDOOR, Direction.EAST, x + 2, 0, z + 2);
            board(level, chunk, Blocks.DARK_OAK_TRAPDOOR, Direction.EAST, x + 2, 0, z);
            put(level, chunk, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Z), x + 1, 0, z - 1);
            put(level, chunk, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Z), x + 1, 0, z - 2);
            // One wheel has come off.
            put(level, chunk, Blocks.DARK_OAK_TRAPDOOR, x - 2, 0, z);
        }
    }
}
