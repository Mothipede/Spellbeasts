package dev.spellbeasts.lair;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.squid.SquidModule;
import dev.spellbeasts.lair.Rooms.Room;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.KelpBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * The hole of the Inkhook, all of it under water. Eight stone arms curl up from the bed of the sea around the mouth of a crater, and
 * some of them break the surface. One dives in between them into a round cave. Hot springs rise at its walls: they give air, and
 * lift a diver to pockets under the roof where one can breathe.
 *
 * <p>The door is on the bed of the sea, in the middle under the crater.
 */
final class SunkenLair extends LairDesign {
    private static final StructurePieceType PIECE = Lairs.piece("lair_sunken", Piece::new);

    SunkenLair() {
        super("sunken", BeastGroup.WATER);
    }

    @Override
    protected OptionalInt height(Site site) {
        int[][] places = {{0, 0}, {-16, -16}, {16, 16}, {-16, 16}, {16, -16}};
        int[] beds = new int[places.length];
        for (int i = 0; i < places.length; i++) {
            beds[i] = site.ground(places[i][0], places[i][1]);
            int deep = site.seaLevel() - beds[i];
            if (deep < Piece.SHALLOWEST || deep > Piece.DEEPEST) {
                return OptionalInt.empty();
            }
        }
        Arrays.sort(beds);
        return beds[4] - beds[0] > 7 ? OptionalInt.empty() : OptionalInt.of(beds[2]);
    }

    @Override
    protected List<BeastType<?>> beasts() {
        return List.of(SquidModule.TYPE);
    }

    @Override
    protected boolean hasRoomForABoss() {
        return false;
    }

    @Override
    protected boolean isPickedFirst() {
        return true;
    }

    @Override
    protected int tries() {
        return 24;
    }

    @Override
    public List<LairPiece> pieces(BlockPos door, Direction ahead, Holder<Biome> biome) {
        // The sea of every normal world.
        return List.of(new Piece(door, ahead, Math.clamp(63 - door.getY(), Piece.SHALLOWEST, Piece.DEEPEST)));
    }

    static final class Piece extends WildPiece {
        static final int SHALLOWEST = 17;
        static final int DEEPEST = 36;
        /** The middle, across and ahead. */
        private static final int C = 27;
        private static final int FLOOR = -10;
        private static final int RIM = 9;
        /** Where the air in the pockets begins. */
        private static final int AIR = 3;
        /** The ship begins where the room to fight in ends. */
        private static final int SHIP_FROM = C + 13;
        private static final double[] VENTS = {35, 155, 275};

        private static final Mix DEEP = Mix.of(Blocks.TUFF, Blocks.COBBLED_DEEPSLATE, Blocks.ANDESITE, Blocks.STONE);
        private static final Mix PALE = Mix.of(Blocks.ANDESITE, Blocks.STONE, Blocks.TUFF);
        private static final Mix BED = Mix.of(Blocks.GRAVEL, Blocks.TUFF, Blocks.CLAY, Blocks.COBBLED_DEEPSLATE);
        private static final Mix INK = Mix.of(Blocks.BLACKSTONE, Blocks.DYED_TERRACOTTA.black(), Blocks.SMOOTH_BASALT);
        private static final Mix ARM = Mix.of(Blocks.TUFF, Blocks.TUFF, Blocks.ANDESITE, Blocks.POLISHED_TUFF, Blocks.PRISMARINE);
        private static final Mix HULL = Mix.of(Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS, Blocks.SPRUCE_PLANKS);
        private static final BlockState WATER = Blocks.WATER.defaultBlockState();

        private static final Room CAVE = Rooms.dome(C, FLOOR, C, 15.6, 13, 15.6, 2.7);
        private static final Room MOUTH = (x, y, z) -> y < 0 ? 99 : Math.hypot(x - C, z - C) - 4.6 - 0.35 * Math.max(0, y - 5);
        /** The hull of the ship that it pulled in lies in here, open towards the cave. */
        private static final Room SHIP = (x, y, z) -> {
            double in = z - SHIP_FROM;
            double wide = in < 0 || in > 11 ? 0.01 : 4.6 * Math.sqrt(1 - Math.pow(in / 11.5, 2));
            double keel = FLOOR + 3.2 * Math.pow(Math.min(1.4, Math.abs(x - C) / wide), 3);
            return Math.max(Math.max(Math.abs(x - C) - wide, Math.max(-in, in - 11)), Math.max(Math.round(keel) - y, y - FLOOR - 6));
        };
        private static final Room ALL = CAVE.and(MOUTH).and(SHIP);

        private static final Layout LAYOUT = new Layout(C, C, 13, 42, C, C, new BlockPos(C, RIM + 1, C), new BlockPos(C, FLOOR + 3, C), 15);

        /** From the bed to the surface. */
        private final int depth;

        Piece(BlockPos door, Direction ahead, int depth) {
            super(PIECE, LAYOUT, door, ahead);
            this.depth = depth;
        }

        Piece(CompoundTag tag) {
            super(PIECE, LAYOUT, tag);
            depth = tag.getIntOr("Depth", SHALLOWEST);
        }

        /** Nobody who can't dive waits on the bed of the sea. */
        @Override
        BlockPos waitingPlace() {
            return inWorld(entrance()).atY(inWorld(BlockPos.ZERO).getY() + depth - 1);
        }

        @Override
        boolean isPastTheWayIn(BlockPos pos) {
            return pos.getY() < waitingPlace().getY() - 2;
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putInt("Depth", depth);
        }

        @Override
        Arena arena() {
            return new Arena(C, FLOOR, C, 14, 14, 5, 12);
        }

        @Override
        protected void build(WorldGenLevel level, BoundingBox chunk) {
            crater(level, chunk);
            arms(level, chunk);
            Rooms.carve(this, level, chunk, new int[] {0, FLOOR - 3, 0, 2 * C, RIM + 1, 2 * C}, this::rough, 2.5, WATER, (x, y, z) -> rock(level, chunk, x, y, z));
            floor(level, chunk);
            ship(level, chunk);
            vents(level, chunk);
            light(level, chunk);
            plants(level, chunk);
        }

        private double rough(int x, int y, int z) {
            double away = ALL.away(x, y, z);
            boolean isShip = z > SHIP_FROM && Math.abs(x - C) < 8;
            // Hardly at the foot of the wall, or one could stand behind a lump.
            return y > FLOOR + 1 && !isShip ? away + (y > FLOOR + 4 ? 1.6 : 0.7) * noise(x + y, z - y, 6, 60) : away;
        }

        /** In tilted layers. */
        private void rock(WorldGenLevel level, BoundingBox chunk, int x, int y, int z) {
            int layer = Math.floorDiv(y + Math.floorDiv(x, 8) + Math.floorDiv(z, 11), 3);
            mix(level, chunk, Math.floorMod(layer, 3) == 0 ? PALE : DEEP, x, y, z);
        }

        // Outside

        private double top(int x, int z) {
            double out = Math.hypot(x - C, z - C) + 3 * (noise(x, z, 6, 61) - 0.5);
            double top = out < 15 ? RIM + 1.4 * (noise(x, z, 4, 62) - 0.5) - 0.3 * Math.max(0, 7 - out) : RIM - 0.95 * (out - 15);
            // In ledges.
            double part = top / 3 - Math.floor(top / 3);
            return top > 8 ? top : 3 * (Math.floor(top / 3) + Math.max(0, (part - 0.55) / 0.45));
        }

        private void crater(WorldGenLevel level, BoundingBox chunk) {
            for (int x = 0; x <= 2 * C; x++) {
                for (int z = 0; z <= 2 * C; z++) {
                    int ground = ground(x, z);
                    if (ground == ELSEWHERE) {
                        continue;
                    }
                    int top = (int) Math.round(top(x, z));
                    for (int y = Math.max(ground - 1, FLOOR - 2); y < top; y++) {
                        rock(level, chunk, x, y, z);
                    }
                    if (top > ground && !MOUTH.isOpen(x, top, z)) {
                        double growth = noise(x, z, 5, 63);
                        if (growth > 0.66) {
                            put(level, chunk, growth > 0.8 ? Blocks.PRISMARINE : Blocks.MOSSY_COBBLESTONE, x, top - 1, z);
                        }
                    }
                }
            }
        }

        /** Last of all, because whatever is built into kelp makes it sprout anew. */
        private void plants(WorldGenLevel level, BoundingBox chunk) {
            for (int x = 0; x <= 2 * C; x++) {
                for (int z = 0; z <= 2 * C; z++) {
                    if (!isHere(chunk, x, z)) {
                        continue;
                    }
                    int top = (int) Math.round(top(x, z));
                    if (top > ground(x, z) && !MOUTH.isOpen(x, top, z)) {
                        plant(level, chunk, x, top, z, noise(x, z, 5, 63) > 0.4 ? 4 : 11);
                    }
                    if (Math.hypot(x - C, z - C) > 12 && z < C + 9 && CAVE.away(x, FLOOR, z) <= 0) {
                        plant(level, chunk, x, FLOOR, z, 3);
                    }
                }
            }
        }

        /** Seagrass, kelp or a few pickles. */
        private void plant(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, int oneIn) {
            if (chance(x, 64, z, oneIn) > 0) {
                return;
            }
            if (!getBlock(level, x, y, z, chunk).is(Blocks.WATER) || !getBlock(level, x, y - 1, z, chunk).isSolid()) {
                return;
            }
            int kind = chance(x, 65, z, 8);
            if (kind < 5) {
                put(level, chunk, Blocks.SEAGRASS, x, y, z);
            } else if (kind == 5) {
                pickles(level, chunk, x, y, z);
            } else {
                int high = 2 + chance(x, 66, z, 4);
                for (int i = 0; i < high; i++) {
                    if (!getBlock(level, x, y + i, z, chunk).is(Blocks.WATER)) {
                        return;
                    }
                }
                for (int i = 0; i < high; i++) {
                    // Fully grown, so that it stays as it is.
                    put(level, chunk, i == high - 1 ? Blocks.KELP.defaultBlockState().setValue(KelpBlock.AGE, KelpBlock.MAX_AGE) : Blocks.KELP_PLANT.defaultBlockState(), x, y + i, z);
                }
            }
        }

        private void pickles(WorldGenLevel level, BoundingBox chunk, int x, int y, int z) {
            put(level, chunk, Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, 2 + chance(x, 67, z, 3)), x, y, z);
        }

        /** How high each arm reaches, in parts of the way to the surface. More than 1 breaks it, and 0 is a stump. */
        private static final double[] REACH = {1.12, 0.62, 0.86, 1.2, 0.55, 0, 1.06, 0.72};

        private void arms(WorldGenLevel level, BoundingBox chunk) {
            for (int i = 0; i < REACH.length; i++) {
                double angle = Math.toRadians(20 + 45 * i + 6 * (i % 3));
                double high = REACH[i] == 0 ? RIM + 4 : Math.max(RIM + 7, Math.min(REACH[i] * depth, depth + 5));
                // Out and up, and then it rolls in at the tip. Distance from the middle, height and thickness.
                double[][] arm = {{17, 0, 3.4}, {18.5, RIM - 1, 3}, {19.3, RIM + 0.45 * (high - RIM), 2.5}, {17, RIM + 0.8 * (high - RIM), 2}, {13.5, high - 1, 1.7},
                        {10.6, high - 2, 1.45}, {9.8, high - 4.6, 1.2}, {11.6, high - 6, 1}, {13, high - 4.8, 0.8}};
                int parts = REACH[i] == 0 ? 2 : arm.length - 1;
                for (double at = 0; at <= parts; at += 0.06) {
                    int from = Math.min((int) at, parts - 1);
                    double part = at - from;
                    double out = spline(arm, from, part, 0);
                    double y = spline(arm, from, part, 1);
                    double thick = spline(arm, from, part, 2);
                    // It turns to one side on its way up.
                    double turn = angle + 0.05 * at * (i % 2 == 0 ? 1 : -1);
                    ball(level, chunk, ARM, C + out * Math.cos(turn), y, C + out * Math.sin(turn), thick);
                }
                suckers(level, chunk, arm, parts, angle, i);
            }
        }

        /** Pale rings in two rows, on the inner side of the curl. */
        private void suckers(WorldGenLevel level, BoundingBox chunk, double[][] arm, int parts, double angle, int i) {
            for (double at = 1; at <= parts - 0.4; at += at < 3 ? 0.3 : 0.45) {
                int from = Math.min((int) at, parts - 1);
                double part = at - from;
                double alongOut = spline(arm, from, Math.min(1, part + 0.05), 0) - spline(arm, from, part, 0);
                double alongUp = spline(arm, from, Math.min(1, part + 0.05), 1) - spline(arm, from, part, 1);
                double length = Math.max(0.001, Math.hypot(alongOut, alongUp));
                double thick = spline(arm, from, part, 2);
                double out = spline(arm, from, part, 0) - alongUp / length * thick * 0.9;
                double y = spline(arm, from, part, 1) + alongOut / length * thick * 0.9;
                double turn = angle + 0.05 * at * (i % 2 == 0 ? 1 : -1);
                for (int row : thick > 1.6 ? new int[] {-1, 1} : new int[] {0}) {
                    put(level, chunk, Blocks.CALCITE, (int) Math.round(C + out * Math.cos(turn) - row * Math.sin(turn)), (int) Math.round(y),
                            (int) Math.round(C + out * Math.sin(turn) + row * Math.cos(turn)));
                }
            }
        }

        /** A smooth line through all points of it. */
        private static double spline(double[][] line, int from, double part, int value) {
            double before = line[Math.max(0, from - 1)][value];
            double start = line[from][value];
            double end = line[from + 1][value];
            double after = line[Math.min(line.length - 1, from + 2)][value];
            return Mth.catmullrom((float) part, (float) before, (float) start, (float) end, (float) after);
        }

        // Inside

        private void floor(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 16; x <= C + 16; x++) {
                for (int z = C - 16; z <= C + 16; z++) {
                    if (!isHere(chunk, x, z) || CAVE.away(x, FLOOR, z) > 0) {
                        continue;
                    }
                    double out = Math.hypot(x - C, z - C);
                    mix(level, chunk, out < 5 + 7 * noise(x, z, 5, 68) ? INK : BED, x, FLOOR - 1, z);
                }
            }
        }

        /** Half of a ship, stern first. Its ribs stand open to the cave, and at the far end lies what the captain left. */
        private void ship(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 6; x <= C + 6; x++) {
                for (int z = SHIP_FROM; z <= 2 * C; z++) {
                    for (int y = FLOOR - 1; y <= FLOOR + 7 && isHere(chunk, x, z); y++) {
                        // As if it went on into the cave, or there would be a wall across its open end.
                        double away = z == SHIP_FROM ? 99 : SHIP.away(x, y, z);
                        // Each plank has snapped somewhere else, and holds on to the rest of the ship.
                        boolean isRagged = z < SHIP_FROM + 1 + chance(x, y, 74, 4);
                        if (away > 0 && away <= 1.05 && y < FLOOR + 7 && !isRagged) {
                            mix(level, chunk, HULL, x, y, z);
                        } else if (away <= 0 && away > -1 && z % 3 == 0 && z > SHIP_FROM + 1 && y < FLOOR + 6 && y > FLOOR) {
                            // Ribs, each against the planks behind it.
                            put(level, chunk, Blocks.STRIPPED_SPRUCE_WOOD, x, y, z);
                        } else if (y == FLOOR + 6 && away <= 1.05 && away > 0 - 1 && z % 3 == 0) {
                            put(level, chunk, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X), x, y, z);
                        } else if (y == FLOOR + 7 && away <= 1.5 && z > SHIP_FROM + 4 && chance(x, 69, z, 6) > 0) {
                            mix(level, chunk, HULL, x, y, z);
                        }
                    }
                }
            }
            BlockState chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, BACK).setValue(BlockStateProperties.WATERLOGGED, true);
            loot(level, chunk, chest, Lairs.LOOT, C, FLOOR + 1, C + 20);
            mix(level, chunk, HULL, C - 1, FLOOR, C + 19, C + 1, FLOOR, C + 21);
            put(level, chunk, Blocks.BARREL, C - 2, FLOOR + 1, C + 18);
            pickles(level, chunk, C + 1, FLOOR + 1, C + 19);
            pickles(level, chunk, C - 1, FLOOR + 1, C + 19);
        }

        private void vents(WorldGenLevel level, BoundingBox chunk) {
            BlockState bubbles = Blocks.BUBBLE_COLUMN.defaultBlockState().setValue(BubbleColumnBlock.DRAG_DOWN, false);
            for (double degrees : VENTS) {
                int x = C + (int) Math.round(11.5 * Math.cos(Math.toRadians(degrees)));
                int z = C + (int) Math.round(11.5 * Math.sin(Math.toRadians(degrees)));
                for (int dx = -4; dx <= 4; dx++) {
                    for (int dz = -4; dz <= 4; dz++) {
                        double out = Math.hypot(dx, dz);
                        for (int y = 0; y <= RIM - 1; y++) {
                            double wide = y < AIR + 2 ? 2.4 : y == AIR + 2 ? 1.5 : -1;
                            if (y >= AIR && out > wide && out <= wide + 1.6 || y >= AIR + 3 && out <= 2.5) {
                                rock(level, chunk, x + dx, y, z + dz);
                            } else if (out <= wide) {
                                put(level, chunk, y < AIR ? WATER : Blocks.AIR.defaultBlockState(), x + dx, y, z + dz);
                            }
                        }
                        // The chimney at its foot.
                        if (out > 0 && out < 2.3 && chance(x + dx, 70, z + dz, 5) > 0) {
                            put(level, chunk, out < 1.2 ? Blocks.SMOOTH_BASALT : Blocks.BLACKSTONE, x + dx, FLOOR - (out < 1.2 ? 0 : 1), z + dz);
                        }
                    }
                }
                put(level, chunk, Blocks.SOUL_SAND, x, FLOOR, z);
                for (int y = FLOOR + 1; y < AIR; y++) {
                    put(level, chunk, bubbles, x, y, z);
                }
                put(level, chunk, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 11), x, AIR + 2, z);
            }
            // One beside the crater, up to the surface, to be seen from a boat.
            int x = C + 9;
            put(level, chunk, Blocks.SOUL_SAND, x, RIM, C + 2);
            for (int y = RIM + 1; y < depth; y++) {
                put(level, chunk, bubbles, x, y, C + 2);
            }
        }

        /** As much as would fall through the mouth on a clear day. */
        private void light(WorldGenLevel level, BoundingBox chunk) {
            BlockState light = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.WATERLOGGED, true);
            for (int[] at : new int[][] {{-4, 4, 0, 15}, {4, 4, 0, 15}, {0, 4, -4, 15}, {-13, FLOOR, -4, 12}, {13, FLOOR, -4, 12}, {-12, FLOOR, 6, 12}, {12, FLOOR, 6, 12}, {0, FLOOR, -13, 12}, {0, -8, 18, 13}}) {
                put(level, chunk, light.setValue(LightBlock.LEVEL, at[3]), C + at[0], at[1], C + at[2]);
            }
        }
    }
}
