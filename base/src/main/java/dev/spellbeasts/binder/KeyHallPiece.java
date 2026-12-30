package dev.spellbeasts.binder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The hall in which a Keymaster waits: 17x17 and 7 high inside, with four pillars to hide behind.
 *
 * <p><b>Placing it.</b> It goes between the rooms of a fortress and the arena. Give the constructor the lowest middle block
 * of the way in, and the direction in which one walks through the hall. Both ways, in and on to the arena, are open, 3 wide
 * and 4 high, in the middle of two opposite walls. {@link #wayOut} is the lowest middle block of the second one: put the
 * arena's opening directly behind it, one further in the same direction. The floor lies one below both. With walls and
 * floor the piece is {@value #OUTSIDE} blocks long and wide and 9 high. A lit campfire stands inside, to the side of the way out.
 *
 * <p>It fills chunk by chunk like every piece, and brings its Keymaster along.
 */
public final class KeyHallPiece extends FortressPiece {
    private static final int INSIDE = 17;
    private static final int OUTSIDE = INSIDE + 2;
    private static final int LAST = OUTSIDE - 1;
    private static final int MIDDLE = LAST / 2;
    private static final int CEILING = 8;
    private static final int BAND = 5;
    private static final int WAY_HEIGHT = 4;


    /**
     * @param wayIn the lowest free block in the middle of the way in, inside its wall
     * @param ahead from there through the hall towards the arena
     */
    public KeyHallPiece(Fortress fortress, BlockPos wayIn, Direction ahead) {
        super(BinderModule.KEY_HALL, fortress, box(wayIn, ahead), ahead);
    }

    KeyHallPiece(CompoundTag tag) {
        super(BinderModule.KEY_HALL, tag);
    }

    private static BoundingBox box(BlockPos wayIn, Direction ahead) {
        Direction side = ahead.getClockWise();
        return BoundingBox.fromCorners(wayIn.relative(side, -MIDDLE).below(),
                wayIn.relative(side, MIDDLE).relative(ahead, LAST).above(CEILING - 1));
    }

    /** The lowest free block in the middle of the way to the arena, inside the wall, for a hall placed like this. */
    public static BlockPos wayOut(BlockPos wayIn, Direction ahead) {
        return wayIn.relative(ahead, LAST);
    }

    /** In the coordinates of the piece, z runs from the way in (0) to the way out, and height 0 is the floor. */
    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunk, ChunkPos chunkPos, BlockPos reference) {
        masonry(level, chunk, fortress.wall, fortress.worn, 0, 0, 0, LAST, CEILING, LAST);
        fill(level, chunk, fortress.trim, 0, BAND, 0, LAST, BAND, LAST);
        generateAirBox(level, chunk, 1, 1, 1, LAST - 1, CEILING - 1, LAST - 1);
        floor(level, chunk);
        for (int x : new int[] {5, 12}) {
            for (int z : new int[] {5, 12}) {
                fill(level, chunk, fortress.pillar, x, 1, z, x + 1, CEILING - 1, z + 1);
                fill(level, chunk, fortress.trim, x, 1, z, x + 1, 1, z + 1);
                // It spreads out under the ceiling.
                ledge(level, chunk, fortress.stairs, Half.TOP, false, CEILING - 1, x - 1, z - 1, x + 2, z + 2);
                Direction inwards = x < MIDDLE ? Direction.EAST : Direction.WEST;
                placeBlock(level, Blocks.WALL_BANNER.pick(DyeColor.RED).defaultBlockState().setValue(WallBannerBlock.FACING, inwards),
                        x < MIDDLE ? x + 2 : x - 1, 4, z, chunk);
            }
        }
        for (int z : new int[] {0, LAST}) {
            generateAirBox(level, chunk, MIDDLE - 1, 1, z, MIDDLE + 1, WAY_HEIGHT, z);
            arch(level, chunk, fortress.stairs, true, MIDDLE, WAY_HEIGHT, z);
        }
        ledge(level, chunk, fortress.stairs, Half.TOP, true, CEILING - 1, 1, 1, LAST - 1, LAST - 1);
        keys(level, chunk);
        lights(level, chunk);
        placeBlock(level, Blocks.CAMPFIRE.defaultBlockState(), MIDDLE + 3, 1, LAST - 1, chunk);
        keymaster(level, chunk);
    }

    /** Plain, with a ring round the place where he waits. */
    private void floor(WorldGenLevel level, BoundingBox chunk) {
        for (int x = 1; x < LAST; x++) {
            for (int z = 1; z < LAST; z++) {
                boolean isRing = Math.max(Math.abs(x - MIDDLE), Math.abs(z - MIDDLE)) == 2;
                if (isRing) {
                    put(level, chunk, fortress.trim, x, 0, z);
                } else {
                    masonry(level, chunk, fortress.floor, fortress.worn, x, 0, z, x, 0, z);
                }
            }
        }
    }

    /** Hooks full of keys along both side walls, over a row of boxes. */
    private void keys(WorldGenLevel level, BoundingBox chunk) {
        for (int z = 6; z <= LAST - 6; z++) {
            for (int x : new int[] {1, LAST - 1}) {
                Direction inwards = x == 1 ? Direction.EAST : Direction.WEST;
                for (int y = 2; y <= 4; y++) {
                    if (chance(x, y, z, 4) > 0) {
                        placeBlock(level, Blocks.TRIPWIRE_HOOK.defaultBlockState().setValue(TripWireHookBlock.FACING, inwards), x, y, z, chunk);
                    }
                }
                if (chance(x, 0, z, 2) == 0) {
                    placeBlock(level, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, inwards), x, 1, z, chunk);
                }
            }
        }
    }

    /** Lanterns on chains, bright enough that nothing else spawns here. */
    private void lights(WorldGenLevel level, BoundingBox chunk) {
        BlockState lantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        for (int x : new int[] {3, MIDDLE, LAST - 3}) {
            for (int z : new int[] {3, MIDDLE, LAST - 3}) {
                placeBlock(level, Blocks.IRON_CHAIN.defaultBlockState(), x, CEILING - 1, z, chunk);
                placeBlock(level, lantern, x, CEILING - 2, z, chunk);
            }
        }
    }

    private void keymaster(WorldGenLevel level, BoundingBox chunk) {
        BlockPos pos = getWorldPos(MIDDLE, 1, MIDDLE).immutable();
        // Only one of the chunks has the middle in it.
        if (chunk.isInside(pos)) {
            Keymaster keymaster = BinderModule.KEYMASTER.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
            if (keymaster != null) {
                // Looks at whoever comes in.
                keymaster.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, getOrientation().getOpposite().toYRot(), 0);
                keymaster.setFortress(fortress);
                keymaster.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
                level.addFreshEntityWithPassengers(keymaster);
            }
        }
    }
}
