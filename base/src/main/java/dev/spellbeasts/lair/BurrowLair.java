package dev.spellbeasts.lair;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.quarrymole.QuarrymoleModule;
import dev.spellbeasts.lair.Rooms.Room;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * The burrow of the Quarrymole. A row of molehills leads to a round hole that it broke through the props of an old mine. A tunnel
 * winds down to its den: earth in layers, scraped by its claws, with roots in the roof and the mouths of more tunnels all around.
 */
final class BurrowLair extends LairDesign {
    private static final StructurePieceType PIECE = Lairs.piece("lair_burrow", Piece::new);

    BurrowLair() {
        super("burrow", BeastGroup.CAVES);
    }

    @Override
    protected OptionalInt height(Site site) {
        OptionalInt floor = site.caveFloor(0, 0, 1 + Piece.BELOW, 40 - Piece.ABOVE, 5);
        return floor.isPresent() && site.leadsIntoRock(floor.getAsInt(), Piece.GATE - Piece.DOOR, 15, Piece.LENGTH - Piece.DOOR) ? floor : OptionalInt.empty();
    }

    @Override
    protected List<BeastType<?>> beasts() {
        return List.of(QuarrymoleModule.TYPE);
    }

    @Override
    protected int tries() {
        return 120;
    }

    @Override
    protected int reach() {
        return 24;
    }

    @Override
    public List<LairPiece> pieces(BlockPos door, Direction ahead, Holder<Biome> biome) {
        return List.of(new Piece(door, ahead));
    }

    static final class Piece extends UndergroundPiece {
        static final int BELOW = 10;
        static final int ABOVE = 12;
        /** The middle, across. */
        private static final int C = 22;
        static final int DOOR = 11;
        static final int GATE = 23;
        static final int LENGTH = 75;
        /** The height of one's feet in the den, its middle, ahead, and the nest. */
        private static final int PIT = -6;
        private static final int MIDDLE = 53;
        private static final int NEST = 68;
        /** So much earth lies around it, roots included, or lava in a cave next to it would set them on fire. */
        private static final double SKIN = 5.8;

        private static final Hollow FRONT = new Hollow(C, 18, 12, 10, 12, GATE);
        private static final Mix STONE = Mix.of(Blocks.STONE, Blocks.ANDESITE, Blocks.STONE, Blocks.TUFF);
        /** The ground lies in layers, from the floor of the den up. */
        private static final Mix[] LAYERS = {Mix.of(Blocks.STONE, Blocks.ANDESITE, Blocks.TUFF), Mix.of(Blocks.COARSE_DIRT, Blocks.TUFF, Blocks.STONE),
                Mix.of(Blocks.COARSE_DIRT, Blocks.DIRT, Blocks.ROOTED_DIRT), Mix.of(Blocks.DIRT, Blocks.COARSE_DIRT),
                Mix.of(Blocks.DYED_TERRACOTTA.brown(), Blocks.COARSE_DIRT), Mix.of(Blocks.DIRT, Blocks.ROOTED_DIRT, Blocks.COARSE_DIRT),
                Mix.of(Blocks.ROOTED_DIRT, Blocks.DIRT, Blocks.COARSE_DIRT)};
        // Only what the mole can dig through, or it would have fewer places to come out of.
        private static final Mix TRODDEN = Mix.of(Blocks.COARSE_DIRT, Blocks.DIRT, Blocks.PODZOL);
        private static final Mix SPOIL = Mix.of(Blocks.COARSE_DIRT, Blocks.DIRT, Blocks.ROOTED_DIRT);

        private static final Room WAY = Rooms.tunnel(new double[] {C, 0, GATE - 3, 3.4}, new double[] {C, 0, GATE + 3, 2.9}, new double[] {C - 7, -2, GATE + 9, 2.7},
                new double[] {C - 7, -4, GATE + 14, 2.8}, new double[] {C - 2, PIT, GATE + 20, 3.4});
        /** Where else it comes and goes: too far up or too dark to follow. x, floor, z on the wall, and which way they go. */
        private static final double[][] HOLES = {{-14, 4, -3, -1, -0.2}, {-12, 3, 7, -0.8, 0.6}, {12, 4, 7, 0.8, 0.6}, {14, 2, -3, 1, -0.2}, {8, 1, -11, 0.5, -0.9}};
        private static final Room DEN = holes(Rooms.dome(C, PIT, MIDDLE, 14.6, 10.5, 13.6, 2.7).and(Rooms.dome(C, PIT, NEST, 4.6, 5, 4.6, 2.4)));
        private static final Room ALL = WAY.and(DEN);

        private static final Layout LAYOUT = new Layout(C, C, BELOW, ABOVE, DOOR, LENGTH - DOOR,
                new BlockPos(C, 0, DOOR), new BlockPos(C, PIT, MIDDLE), 14);

        private static Room holes(Room den) {
            for (double[] hole : HOLES) {
                double x = C + hole[0];
                double z = MIDDLE + hole[2];
                double floor = PIT + hole[1];
                den = den.and(Rooms.tunnel(new double[] {x - hole[3], floor, z - hole[4], 2.9}, new double[] {x + 4 * hole[3], floor + 1, z + 4 * hole[4], 2.1}));
            }
            return den;
        }

        Piece(BlockPos door, Direction ahead) {
            super(PIECE, LAYOUT, door, ahead);
        }

        Piece(CompoundTag tag) {
            super(PIECE, LAYOUT, tag);
        }

        @Override
        Arena arena() {
            return new Arena(C, PIT, MIDDLE, 13, 12.5, 5, 9);
        }

        @Override
        protected void build(WorldGenLevel level, BoundingBox chunk) {
            hollow(level, chunk, STONE, FRONT, BELOW);
            Rooms.carve(this, level, chunk, new int[] {0, -BELOW, GATE - 1, 2 * C, ABOVE, LENGTH}, bumpy(), SKIN, Blocks.AIR.defaultBlockState(),
                    (x, y, z) -> earth(level, chunk, x, y, z));
            floor(level, chunk);
            mouth(level, chunk);
            hills(level, chunk);
            claws(level, chunk);
            lanterns(level, chunk);
            roof(level, chunk);
            nest(level, chunk);
            hoard(level, chunk);
        }

        /** Lumps in the walls, as earth is dug. Only ever smaller than the smooth room, and small at the height of a head, or one could hide behind them. */
        private Room bumpy() {
            return Rooms.bumpy(ALL, (x, y, z) -> (z > MIDDLE - 13 && y > PIT + 4 ? 1.7 : z > GATE + 1 ? 0.5 : 0) * noise(x + y, z - y, 5, 5, 40));
        }

        private void earth(WorldGenLevel level, BoundingBox chunk, int x, int y, int z) {
            double wave = 2.6 * noise(x, z, 9, 9, 41) + 0.06 * (x - C);
            int layer = Math.clamp((int) Math.floor((y - PIT + 1 + wave) / 2), 0, LAYERS.length - 1);
            if (chance(Math.floorDiv(x, 3), Math.floorDiv(y, 2) + 50, Math.floorDiv(z, 3), 17) == 0) {
                // A boulder.
                mix(level, chunk, STONE, x, y, z);
            } else if (chance(Math.floorDiv(x + y, 2), Math.floorDiv(y, 2) + 90, Math.floorDiv(z, 2), 34) == 0) {
                put(level, chunk, Blocks.COPPER_ORE, x, y, z);
            } else {
                mix(level, chunk, LAYERS[layer], x, y, z);
            }
        }

        private void floor(WorldGenLevel level, BoundingBox chunk) {
            for (int x = 0; x <= 2 * C; x++) {
                for (int z = GATE - 1; z <= LENGTH; z++) {
                    if (!isHere(chunk, x, z)) {
                        continue;
                    }
                    int y = 0;
                    while (y > PIT && ALL.isOpen(x, y - 1, z)) {
                        y--;
                    }
                    if (!ALL.isOpen(x, y, z) || ALL.isOpen(x, y - 1, z)) {
                        continue;
                    }
                    double walked = Math.hypot(x - C, z - MIDDLE);
                    if (z < MIDDLE - 12 || walked < 9 + 2 * noise(x, z, 4, 4, 42)) {
                        mix(level, chunk, TRODDEN, x, y - 1, z);
                    } else if (y == PIT && chance(x, 43, z, 5) == 0) {
                        put(level, chunk, chance(x, 44, z, 3) == 0 ? Blocks.BROWN_MUSHROOM : Blocks.LEAF_LITTER, x, y, z);
                    }
                }
            }
        }

        // The way in

        /** The hole goes right through the props of a mine. What it threw out lies in a fan in front of it. */
        private void mouth(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 7; x <= C + 7; x++) {
                for (int y = 0; y <= 9; y++) {
                    double ring = Math.hypot((x - C) / 1.05, y - 1.7) + 0.35 * chance(x, y, 45, 4);
                    if (ring > 3.6 && ring < 6.4) {
                        // Broken outwards: the closer to the hole, the further it stands out.
                        int out = ring < 4.7 ? 2 : 1;
                        for (int z = GATE - out; z <= GATE; z++) {
                            earth(level, chunk, x, y + 1, z);
                        }
                    }
                }
            }
            for (int x = C - 8; x <= C + 8; x++) {
                for (int z = GATE - 9; z < GATE; z++) {
                    // Two heaps, one on each side of the path.
                    double left = 3.4 - 0.85 * Math.hypot(x - C + 6, (z - GATE + 2) * 0.8);
                    double right = 2.7 - 0.8 * Math.hypot(x - C - 6, (z - GATE + 3) * 0.75);
                    int high = (int) Math.round(Math.max(left, right) + 0.5 * noise(x, z, 3, 3, 46));
                    for (int y = 0; y < high && Math.abs(x - C) > 2; y++) {
                        mix(level, chunk, SPOIL, x, y, z);
                    }
                }
            }
            // Snapped props: the left one still stands, the lintel hangs from it, the right one is a stump.
            beam(level, chunk, Blocks.DARK_OAK_LOG, Direction.Axis.Y, C - 4, 0, GATE - 3, C - 4, 6, GATE - 3);
            beam(level, chunk, Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X, C - 6, 7, GATE - 3, C - 1, 7, GATE - 3);
            put(level, chunk, along(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X), C, 6, GATE - 3);
            beam(level, chunk, Blocks.DARK_OAK_LOG, Direction.Axis.Y, C + 4, 0, GATE - 3, C + 4, 2, GATE - 3);
            beam(level, chunk, Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X, C + 5, 3, GATE - 2, C + 7, 3, GATE - 2);
            put(level, chunk, Blocks.DARK_OAK_LOG, C + 4, 3, GATE - 2);
            hang(level, chunk, Blocks.LANTERN, C - 5, 6, GATE - 3);
            put(level, chunk, Blocks.LANTERN, C + 4, 4, GATE - 2);
            for (int[] root : new int[][] {{-2, 5}, {-1, 5}, {1, 5}, {2, 5}, {3, 4}}) {
                put(level, chunk, Blocks.ROOTED_DIRT, C + root[0], 6, GATE - 1);
                put(level, chunk, Blocks.HANGING_ROOTS, C + root[0], 5, GATE - 1);
            }
        }

        /** They lead from the cave to the hole, bigger and bigger. */
        private void hills(WorldGenLevel level, BoundingBox chunk) {
            way(level, chunk, FRONT, TRODDEN, C - 2, 5, C, GATE - 2, 3.2);
            for (double[] hill : new double[][] {{-5, 6, 1.5}, {4, 9, 1.9}, {-6, 12, 2.4}, {8, 14, 2.1}}) {
                for (int x = (int) (C + hill[0] - 4); x <= C + hill[0] + 4; x++) {
                    for (int z = (int) hill[1] - 4; z <= hill[1] + 4; z++) {
                        double high = hill[2] + 0.6 - 0.9 * Math.hypot(x - C - hill[0], z - hill[1]);
                        for (int y = 0; y < Math.round(high) && isLevel(FRONT, x, z); y++) {
                            mix(level, chunk, SPOIL, x, y, z);
                        }
                    }
                }
            }
            lie(level, chunk, FRONT, Blocks.RAIL.defaultBlockState(), C + 2, 13);
            lie(level, chunk, FRONT, Blocks.BARREL.defaultBlockState(), C + 9, 18);
        }

        // The den

        /** Rows of four grooves that run slanting down the walls. */
        private void claws(WorldGenLevel level, BoundingBox chunk) {
            for (double angle : new double[] {28, 62, 118, 152, 205, 335}) {
                double cos = Math.cos(Math.toRadians(angle));
                double sin = Math.sin(Math.toRadians(angle));
                for (int claw = 0; claw < 4; claw++) {
                    for (int step = 0; step < 5; step++) {
                        double turn = (claw * 2 + step * 0.7 - 4) / 14;
                        double toX = cos - turn * sin;
                        double toZ = sin + turn * cos;
                        int y = PIT + 6 - step + claw % 2;
                        for (double out = 11; out < 17; out += 0.4) {
                            int x = (int) Math.round(C + out * toX);
                            int z = (int) Math.round(MIDDLE + out * toZ);
                            if (!bumpy().isOpen(x, y, z)) {
                                put(level, chunk, Blocks.AIR, x, y, z);
                                break;
                            }
                        }
                    }
                }
            }
        }

        /** Thick roots that cross the roof, thin ones that hang from it, and berries that give a little light. */
        private void roof(WorldGenLevel level, BoundingBox chunk) {
            for (double[] root : new double[][] {{-13, 1, -5, 9, 5.5, 4}, {-6, 5, 10, 5, 4.5, -11}, {3, 5, 8, 13, 1, -1}}) {
                for (int i = 0; i <= 60; i++) {
                    double part = i / 60.0;
                    double x = C + root[0] + part * (root[3] - root[0]) + 1.6 * Math.sin(part * 7);
                    double z = MIDDLE + root[2] + part * (root[5] - root[2]) + 1.3 * Math.cos(part * 6);
                    int atX = (int) Math.round(x);
                    int atZ = (int) Math.round(z);
                    int top = top(atX, atZ);
                    if (top >= PIT + 5) {
                        put(level, chunk, along(Blocks.OAK_WOOD, Math.abs(root[3] - root[0]) > Math.abs(root[5] - root[2]) ? Direction.Axis.X : Direction.Axis.Z), atX, top, atZ);
                        put(level, chunk, Blocks.OAK_WOOD, atX, top + 1, atZ);
                    }
                }
            }
            for (int x = C - 15; x <= C + 15; x++) {
                // Not near the mouth, or a fire out there would follow them in.
                for (int z = GATE + 11; z <= NEST + 4; z++) {
                    int top = isHere(chunk, x, z) ? top(x, z) : PIT;
                    if (top < PIT + 4 && !(z < MIDDLE - 13 && top > PIT)) {
                        continue;
                    }
                    int kind = chance(x, 47, z, 100);
                    boolean isFree = isFree(level, chunk, x, top, z) && getBlock(level, x, top + 1, z, chunk).isSolid();
                    if (isFree && kind < 16) {
                        put(level, chunk, Blocks.ROOTED_DIRT, x, top + 1, z);
                        put(level, chunk, Blocks.HANGING_ROOTS, x, top, z);
                    } else if (isFree && kind < 19 && top >= PIT + 7) {
                        int length = 1 + chance(x, 48, z, 3);
                        for (int i = 0; i <= length; i++) {
                            BlockState vine = (i == length ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).defaultBlockState();
                            put(level, chunk, vine.setValue(CaveVines.BERRIES, i == length), x, top - i, z);
                        }
                    }
                }
            }
        }

        /** Two lanterns that the miners left, or nobody would dare to go on. */
        private void lanterns(WorldGenLevel level, BoundingBox chunk) {
            for (int[] at : new int[][] {{C - 6, GATE + 9}, {C - 6, GATE + 15}}) {
                int top = top(at[0], at[1]);
                put(level, chunk, Blocks.PACKED_MUD, at[0], top + 1, at[1]);
                hang(level, chunk, Blocks.LANTERN, at[0], top, at[1]);
            }
        }

        /** The highest free block of this column, or the floor in the rock. */
        private int top(int x, int z) {
            Room room = bumpy();
            for (int y = ABOVE - 2; y > PIT; y--) {
                if (room.isOpen(x, y, z)) {
                    return y;
                }
            }
            return PIT;
        }

        /** A bowl of moss, straw and leaves. It sleeps on what it took. */
        private void nest(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 5; x <= C + 5; x++) {
                for (int z = NEST - 5; z <= NEST + 5; z++) {
                    double out = Math.hypot(x - C, z - NEST);
                    if (out > 4.9 || !ALL.isOpen(x, PIT, z)) {
                        continue;
                    }
                    int kind = chance(x, 49, z, 6);
                    Block straw = kind < 4 ? Blocks.HAY_BLOCK : Blocks.PODZOL;
                    put(level, chunk, straw, x, PIT - 1, z);
                    if (out > 3 && z > NEST - 3) {
                        put(level, chunk, kind < 2 ? Blocks.PODZOL : Blocks.MOSS_BLOCK, x, PIT, z);
                        if (kind % 2 == 0) {
                            put(level, chunk, Blocks.MOSS_CARPET, x, PIT + 1, z);
                        }
                    } else if (kind < 3 && x != C) {
                        put(level, chunk, Blocks.LEAF_LITTER, x, PIT, z);
                    }
                }
            }
            loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, BACK), Lairs.LOOT, C, PIT, NEST + 2);
            candles(level, chunk, Blocks.CANDLE, C - 2, PIT, NEST + 1, 3);
            candles(level, chunk, Blocks.CANDLE, C + 2, PIT, NEST + 2, 2);
        }

        /** Taken from miners, against the walls where nobody stumbles over it. */
        private void hoard(WorldGenLevel level, BoundingBox chunk) {
            put(level, chunk, Blocks.BARREL, C + 5, PIT, MIDDLE + 11);
            put(level, chunk, Blocks.BARREL, C + 6, PIT, MIDDLE + 11);
            put(level, chunk, Blocks.LANTERN, C + 7, PIT, MIDDLE + 10);
            put(level, chunk, Blocks.LANTERN, C - 6, PIT, MIDDLE + 11);
            put(level, chunk, skull(Blocks.SKELETON_SKULL, 9), C - 7, PIT, MIDDLE + 10);
            cart(level, chunk, Blocks.COARSE_DIRT.defaultBlockState(), C - 12, PIT, MIDDLE + 3);
            for (int[] lichen : new int[][] {{-14, -7}, {14, 5}, {-10, 10}, {10, -9}, {0, -13}}) {
                glow(level, chunk, C + lichen[0], MIDDLE + lichen[1]);
            }
        }

        /** Lichen on the floor at the foot of the wall. */
        private void glow(WorldGenLevel level, BoundingBox chunk, int x, int z) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (bumpy().isOpen(x + dx, PIT, z + dz) && isFree(level, chunk, x + dx, PIT, z + dz) && getBlock(level, x + dx, PIT - 1, z + dz, chunk).isSolid()) {
                        put(level, chunk, Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true), x + dx, PIT, z + dz);
                    }
                }
            }
        }
    }
}
