package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.boss.BossType;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * One room of a fortress, 9x9 and 5 high inside. All are the same size and have their ways in the middle of a wall, so any of
 * them fits behind any other, and one can leave it ahead or to either side. What makes a room is in its four corners; the
 * cross between the ways stays free.
 *
 * <p>Height 0 lies below the floor, for the basins.
 */
final class RoomPiece extends FortressPiece {
    /** What a room is for. */
    enum Kind {
        GUARDROOM, LIBRARY, CELLS, POOLS, STORE
    }

    private static final int LAST = 10;
    private static final int MIDDLE = LAST / 2;
    private static final int FLOOR = 1;
    private static final int CEILING = 7;
    /** The middles of the corners, 3x3 each. */
    private static final int[] CORNERS = {2, LAST - 2};
    /** The Elder's own kind is at its strongest here. */
    private static final int KIN_LEVEL = 6;
    private static final int STAY_WITHIN = 9;
    private static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id("chests/fortress"));

    private final Kind kind;
    private final Direction exit;

    /**
     * @param wayIn the lowest free block in the middle of the way in, inside its wall
     * @param ahead from there into the room
     * @param exit  the side with the way out, not the one behind
     */
    RoomPiece(Fortress fortress, Kind kind, BlockPos wayIn, Direction ahead, Direction exit) {
        super(Fortresses.ROOM, fortress, box(wayIn, ahead), ahead);
        this.kind = kind;
        this.exit = exit;
    }

    RoomPiece(CompoundTag tag) {
        super(Fortresses.ROOM, tag);
        kind = Kind.valueOf(tag.getStringOr("Kind", Kind.STORE.name()).toUpperCase(Locale.ROOT));
        exit = Direction.from2DDataValue(tag.getIntOr("Exit", 0));
    }

    private static BoundingBox box(BlockPos wayIn, Direction ahead) {
        Direction side = ahead.getClockWise();
        return BoundingBox.fromCorners(wayIn.relative(side, -MIDDLE).below(FLOOR + 1),
                wayIn.relative(side, MIDDLE).relative(ahead, LAST).above(CEILING - FLOOR - 1));
    }

    /** The lowest free block in the middle of the way out, inside its wall. */
    static BlockPos wayOut(BlockPos wayIn, Direction ahead, Direction exit) {
        return wayIn.relative(ahead, MIDDLE).relative(exit, MIDDLE);
    }

    Kind kind() {
        return kind;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Kind", kind.name().toLowerCase(Locale.ROOT));
        tag.putInt("Exit", exit.get2DDataValue());
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunk, ChunkPos chunkPos, BlockPos reference) {
        masonry(level, chunk, fortress.wall, fortress.worn, 0, 0, 0, LAST, CEILING, LAST);
        generateAirBox(level, chunk, 1, FLOOR + 1, 1, LAST - 1, CEILING - 1, LAST - 1);
        masonry(level, chunk, fortress.floor, fortress.worn, 1, FLOOR, 1, LAST - 1, FLOOR, LAST - 1);
        for (int along : new int[] {3, LAST - 3}) {
            for (int wall : new int[] {0, LAST}) {
                fill(level, chunk, fortress.pillar, along, FLOOR + 1, wall, along, CEILING - 1, wall);
                fill(level, chunk, fortress.pillar, wall, FLOOR + 1, along, wall, CEILING - 1, along);
                // As in the arena.
                put(level, chunk, lamp(), along, FLOOR + 4, wall);
                put(level, chunk, lamp(), wall, FLOOR + 4, along);
            }
        }
        inlay(level, chunk);
        fill(level, chunk, fortress.trim, MIDDLE - 1, CEILING, MIDDLE - 1, MIDDLE + 1, CEILING, MIDDLE + 1);
        put(level, chunk, lamp(), MIDDLE, CEILING, MIDDLE);
        generateAirBox(level, chunk, MIDDLE - 1, FLOOR + 1, 0, MIDDLE + 1, FLOOR + 4, 0);
        arch(level, chunk, fortress.stairs, true, MIDDLE, FLOOR + 4, 0);
        wayOut(level, chunk);
        webs(level, chunk);
        switch (kind) {
            case GUARDROOM -> guardroom(level, chunk, random);
            case LIBRARY -> library(level, chunk, random);
            case CELLS -> cells(level, chunk);
            case POOLS -> pools(level, chunk);
            case STORE -> store(level, chunk, random);
        }
    }

    /** A border in the floor around the middle, a cornice, and a grid of beams under the ceiling, so that a room is more than a box of bricks. */
    private void inlay(WorldGenLevel level, BoundingBox chunk) {
        masonry(level, chunk, fortress.wall, fortress.worn, 3, FLOOR, 3, LAST - 3, FLOOR, LAST - 3);
        masonry(level, chunk, fortress.floor, fortress.worn, 4, FLOOR, 4, LAST - 4, FLOOR, LAST - 4);
        put(level, chunk, fortress.trim, MIDDLE, FLOOR, MIDDLE);
        int top = CEILING - 1;
        ledge(level, chunk, fortress.stairs, Half.TOP, true, top, 1, 1, LAST - 1, LAST - 1);
        BlockState across = fortress.pillar.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        BlockState along = across.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        for (int at : new int[] {3, LAST - 3}) {
            generateBox(level, chunk, at, top, 1, at, top, LAST - 1, along, along, false);
            generateBox(level, chunk, 1, top, at, LAST - 1, top, at, across, across, false);
            // What carries their ends.
            stair(level, chunk, fortress.stairs, Direction.WEST, Half.TOP, 1, top - 1, at);
            stair(level, chunk, fortress.stairs, Direction.EAST, Half.TOP, LAST - 1, top - 1, at);
            stair(level, chunk, fortress.stairs, BACK, Half.TOP, at, top - 1, 1);
            stair(level, chunk, fortress.stairs, AHEAD, Half.TOP, at, top - 1, LAST - 1);
        }
    }

    /** In some of the upper corners, out of the way. */
    private void webs(WorldGenLevel level, BoundingBox chunk) {
        for (int x : new int[] {1, LAST - 1}) {
            for (int z : new int[] {1, LAST - 1}) {
                if (chance(x, CEILING, z, 3) == 0) {
                    put(level, chunk, Blocks.COBWEB, x, CEILING - 2, z);
                }
            }
        }
    }

    private void wayOut(WorldGenLevel level, BoundingBox chunk) {
        if (exit == getOrientation()) {
            generateAirBox(level, chunk, MIDDLE - 1, FLOOR + 1, LAST, MIDDLE + 1, FLOOR + 4, LAST);
            arch(level, chunk, fortress.stairs, true, MIDDLE, FLOOR + 4, LAST);
        } else {
            // Whichever way a piece is turned, x runs east or south.
            int wall = exit.getAxisDirection() == Direction.AxisDirection.POSITIVE ? LAST : 0;
            generateAirBox(level, chunk, wall, FLOOR + 1, MIDDLE - 1, wall, FLOOR + 4, MIDDLE + 1);
            arch(level, chunk, fortress.stairs, false, wall, FLOOR + 4, MIDDLE);
        }
    }

    // The rooms

    /** Where the guards sit, sleep and mend their gear. */
    private void guardroom(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        // A long table with seats on both sides.
        BlockState board = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        for (int z : new int[] {8, 9}) {
            placeBlock(level, board, 2, FLOOR + 1, z, chunk);
            seat(level, chunk, 1, z, Direction.WEST);
            seat(level, chunk, 3, z, Direction.EAST);
        }
        candles(level, chunk, 2, FLOOR + 2, 9);
        put(level, chunk, Blocks.FLOWER_POT, 2, FLOOR + 2, 8);
        // The workshop, with hooks for the tools.
        put(level, chunk, Blocks.SMITHING_TABLE, 9, FLOOR + 1, 9);
        placeBlock(level, Blocks.GRINDSTONE.defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR), 8, FLOOR + 1, 9, chunk);
        put(level, chunk, Blocks.ANVIL, 9, FLOOR + 1, 7);
        for (int z = 7; z <= 9; z++) {
            hook(level, chunk, 9, FLOOR + 3, z, Direction.WEST);
        }
        // Two beds with a box between them.
        bed(level, chunk, 9, 1);
        bed(level, chunk, 7, 1);
        put(level, chunk, Blocks.BARREL, 8, FLOOR + 1, 1);
        candles(level, chunk, 8, FLOOR + 2, 1);
        loot(level, chunk, random, 1, 1);
        put(level, chunk, Blocks.HAY_BLOCK, 1, FLOOR + 1, 2);
        put(level, chunk, Blocks.DECORATED_POT, 2, FLOOR + 1, 1);
        BlockState banner = Blocks.WALL_BANNER.pick(DyeColor.RED).defaultBlockState();
        placeBlock(level, banner.setValue(WallBannerBlock.FACING, AHEAD), 2, FLOOR + 4, 1, chunk);
        placeBlock(level, banner.setValue(WallBannerBlock.FACING, AHEAD), 8, FLOOR + 4, 1, chunk);
        binder(level, chunk, BinderModule.GUARD, MIDDLE, 7);
        binder(level, chunk, BinderModule.CATCHER, 7, MIDDLE);
    }

    /** With its head at the wall behind. */
    private void bed(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        BlockState bed = Blocks.STRAW_BED.defaultBlockState().setValue(BedBlock.FACING, BACK);
        placeBlock(level, bed.setValue(BedBlock.PART, BedPart.HEAD), x, FLOOR + 1, z, chunk);
        placeBlock(level, bed.setValue(BedBlock.PART, BedPart.FOOT), x, FLOOR + 1, z + 1, chunk);
    }

    private void hook(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, Direction facing) {
        placeBlock(level, Blocks.TRIPWIRE_HOOK.defaultBlockState().setValue(TripWireHookBlock.FACING, facing), x, y, z, chunk);
    }

    private void seat(WorldGenLevel level, BoundingBox chunk, int x, int z, Direction back) {
        placeBlock(level, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, back), x, FLOOR + 1, z, chunk);
    }

    /** Shelves in every corner, for the Scribes. */
    private void library(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        for (int cornerX : CORNERS) {
            for (int cornerZ : CORNERS) {
                int wallX = cornerX == CORNERS[0] ? 1 : LAST - 1;
                int wallZ = cornerZ == CORNERS[0] ? 1 : LAST - 1;
                fill(level, chunk, Blocks.BOOKSHELF, wallX, FLOOR + 1, cornerZ - 1, wallX, FLOOR + 3, cornerZ + 1);
                fill(level, chunk, Blocks.BOOKSHELF, cornerX - 1, FLOOR + 1, wallZ, cornerX + 1, FLOOR + 3, wallZ);
                put(level, chunk, fortress.trim, wallX, FLOOR + 3, wallZ);
            }
        }
        // A reading place in one half, on a rug that keeps the feet warm.
        fill(level, chunk, Blocks.CARPET.pick(DyeColor.RED), 4, FLOOR + 1, 4, LAST - 4, FLOOR + 1, LAST - 4);
        put(level, chunk, Blocks.LECTERN, 3, FLOOR + 1, 7);
        put(level, chunk, Blocks.CARTOGRAPHY_TABLE, 2, FLOOR + 1, 2);
        candles(level, chunk, 2, FLOOR + 2, 2);
        // Books that nobody has put back.
        put(level, chunk, Blocks.BOOKSHELF, 7, FLOOR + 1, 2);
        candles(level, chunk, 7, FLOOR + 2, 2);
        put(level, chunk, Blocks.DECORATED_POT, 2, FLOOR + 1, 8);
        loot(level, chunk, random, 8, 8);
        binder(level, chunk, BinderModule.SCRIBE, MIDDLE, 8);
        binder(level, chunk, BinderModule.CATCHER, 7, MIDDLE);
    }

    private void candles(WorldGenLevel level, BoundingBox chunk, int x, int y, int z) {
        placeBlock(level, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true), x, y, z, chunk);
    }

    /** Two cages in opposite corners with beasts of the Elder's own kind, and the Guard who watches them. */
    private void cells(WorldGenLevel level, BoundingBox chunk) {
        cage(level, chunk, 2, 8);
        cage(level, chunk, 8, 2);
        put(level, chunk, Blocks.BARREL, 1, FLOOR + 1, 1);
        for (int up = 2; up < CEILING - FLOOR; up++) {
            put(level, chunk, Blocks.IRON_CHAIN, 2, FLOOR + up, 2);
            put(level, chunk, Blocks.IRON_CHAIN, 8, FLOOR + up, 8);
        }
        put(level, chunk, Blocks.CAULDRON, 9, FLOOR + 1, 9);
        put(level, chunk, Blocks.BONE_BLOCK, 9, FLOOR + 1, 8);
        put(level, chunk, Blocks.SKELETON_SKULL, 9, FLOOR + 2, 8);
        for (int z : new int[] {1, 3}) {
            hook(level, chunk, 1, FLOOR + 3, z, Direction.EAST);
        }
        binder(level, chunk, BinderModule.GUARD, MIDDLE, MIDDLE);
    }

    /** A {@link dev.spellbeasts.beast.Cage} in a corner. Two of its sides are the walls of the room. */
    private void cage(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        // Straw and dirt on the floor.
        masonry(level, chunk, Blocks.PACKED_MUD, List.of(Blocks.HAY_BLOCK, Blocks.GRAVEL), x - 1, FLOOR, z - 1, x + 1, FLOOR, z + 1);
        // The two sides towards the middle of the room.
        int barsX = x < MIDDLE ? x + 2 : x - 2;
        int barsZ = z < MIDDLE ? z + 2 : z - 2;
        fill(level, chunk, Blocks.IRON_BARS, barsX, FLOOR + 1, z - 1, barsX, FLOOR + 3, z + 1);
        fill(level, chunk, Blocks.IRON_BARS, x - 1, FLOOR + 1, barsZ, x + 1, FLOOR + 3, barsZ);
        fill(level, chunk, fortress.pillar, barsX, FLOOR + 1, barsZ, barsX, FLOOR + 3, barsZ);
        fill(level, chunk, fortress.trim, Math.min(barsX, x - 1), FLOOR + 4, Math.min(barsZ, z - 1),
                Math.max(barsX, x + 1), FLOOR + 4, Math.max(barsZ, z + 1));
        // It opens towards the middle of the room.
        BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, x < MIDDLE ? Direction.WEST : Direction.EAST);
        placeBlock(level, door, barsX, FLOOR + 1, z, chunk);
        placeBlock(level, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), barsX, FLOOR + 2, z, chunk);
        BossType<?> boss = Fortresses.boss(fortress);
        settle(level, chunk, boss.beast().entity(), KIN_LEVEL, x, FLOOR + 1, z, captive -> captive.shutIn(world(x, FLOOR + 1, z)));
    }

    /** Four basins with a lamp over each, and a Scribe behind them. */
    private void pools(WorldGenLevel level, BoundingBox chunk) {
        for (int x : CORNERS) {
            for (int z : CORNERS) {
                fill(level, chunk, pool(), x - 1, FLOOR, z - 1, x + 1, FLOOR, z + 1);
                put(level, chunk, Blocks.IRON_CHAIN, x, CEILING - 1, z);
                placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), x, CEILING - 2, z, chunk);
                // A stump with candles in the outer corner.
                int outerX = x < MIDDLE ? 1 : LAST - 1;
                int outerZ = z < MIDDLE ? 1 : LAST - 1;
                fill(level, chunk, fortress.trim, outerX, FLOOR, outerZ, outerX, FLOOR + 1, outerZ);
                candles(level, chunk, outerX, FLOOR + 2, outerZ);
            }
        }
        binder(level, chunk, BinderModule.SCRIBE, MIDDLE, 8);
        binder(level, chunk, BinderModule.GUARD, MIDDLE, MIDDLE);
    }

    /** Barrels, crates and sacks in heaps, pots, and hooks along the walls. */
    private void store(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        int[][] stacks = {{1, 1, 3}, {2, 1, 2}, {1, 2, 2}, {2, 2, 1}, {9, 1, 2}, {9, 2, 1}, {9, 3, 1}, {1, 9, 2}, {1, 8, 1}, {3, 9, 1}, {9, 8, 3}, {8, 9, 2}, {7, 9, 1}};
        for (int[] stack : stacks) {
            for (int up = 1; up <= stack[2]; up++) {
                stored(level, chunk, stack[0], FLOOR + up, stack[1]);
            }
        }
        put(level, chunk, Blocks.DECORATED_POT, 2, FLOOR + 1, 9);
        put(level, chunk, Blocks.DECORATED_POT, 8, FLOOR + 1, 8);
        put(level, chunk, Blocks.COMPOSTER, 1, FLOOR + 1, 7);
        candles(level, chunk, 2, FLOOR + 2, 2);
        for (int z = 1; z <= 3; z++) {
            hook(level, chunk, 9, FLOOR + 3, z, Direction.WEST);
        }
        loot(level, chunk, random, 9, 9);
        loot(level, chunk, random, 8, 1);
        binder(level, chunk, BinderModule.CATCHER, MIDDLE, 7);
    }

    private void stored(WorldGenLevel level, BoundingBox chunk, int x, int y, int z) {
        BlockState barrel = Blocks.BARREL.defaultBlockState();
        placeBlock(level, switch (chance(x, y, z, 6)) {
            case 0, 1 -> Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
            case 2 -> Blocks.HAY_BLOCK.defaultBlockState();
            // Lying, with the lid to the front.
            case 3 -> barrel.setValue(BarrelBlock.FACING, z < MIDDLE ? AHEAD : BACK);
            default -> barrel.setValue(BarrelBlock.FACING, x < MIDDLE ? Direction.EAST : Direction.WEST);
        }, x, y, z, chunk);
    }

    // What stands and lives in them

    /** A barrel with something in it. It is the one that opens upwards. */
    private void loot(WorldGenLevel level, BoundingBox chunk, RandomSource random, int x, int z) {
        loot(level, chunk, random, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), LOOT, x, FLOOR + 1, z);
    }

    private void binder(WorldGenLevel level, BoundingBox chunk, EntityType<? extends Binder> type, int x, int z) {
        settle(level, chunk, type, BeastEntity.wildLevel(level, world(x, FLOOR + 1, z)), x, FLOOR + 1, z,
                binder -> {
                    binder.setHomeTo(world(MIDDLE, FLOOR + 1, MIDDLE), STAY_WITHIN);
                    binder.standGuard();
                });
    }
}
