package dev.spellbeasts.places;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.binder.BinderModule;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/**
 * A Binders' wagon that didn't bring its beast home: high wheels, a cage torn open from inside, and a Catcher who has stayed
 * with it. The box of the driver has a map to the camp it was on its way to.
 *
 * <p>It was going ahead. All its parts are set down with {@link #part}, which knows how the whole wagon lies.
 */
final class WagonPiece extends PlacePiece {
    private static final int HEIGHT = 11;
    /** The wagon has lost a front wheel, lies on its side, has burnt out, or was left here long ago and is sinking in. */
    private static final int LOST_WHEEL = 0;
    private static final int TOPPLED = 1;
    private static final int BURNT = 2;
    // The bed, at the height of the axles. The wheels are one block further out.
    private static final int BED = 2;
    private static final int WEST = 4;
    private static final int EAST = 8;
    private static final int REAR = 2;
    private static final int FRONT = 9;
    private static final int ROOF = 6;
    private static final int STAY_WITHIN = 12;

    WagonPiece(BlockPos corner, Direction facing, int look) {
        super(Places.WAGON, corner, HEIGHT, facing, look);
    }

    WagonPiece(CompoundTag tag) {
        super(Places.WAGON, tag);
    }

    @Override
    protected void build(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        Block planks = look == BURNT ? Blocks.BLACKSTONE : Blocks.SPRUCE_PLANKS;
        Block frame = look == BURNT ? Blocks.SMOOTH_BASALT : Blocks.DARK_OAK_PLANKS;
        ruts(level, chunk, random);
        generateAirBox(level, chunk, WEST - 1, 0, REAR - 1, look == TOPPLED ? SIZE - 1 : EAST + 1, ROOF + 2, FRONT + 1);
        for (int x = WEST; x <= EAST; x++) {
            for (int z = REAR; z <= FRONT; z++) {
                // A few boards are gone.
                if (x == WEST || x == EAST || random.nextInt(6) > 0) {
                    part(level, chunk, planks, x, BED, z);
                }
            }
        }
        cage(level, chunk, random, frame, planks);
        wheel(level, chunk, frame, planks, WEST - 1, REAR + 1);
        wheel(level, chunk, frame, planks, EAST + 1, REAR + 1);
        wheel(level, chunk, frame, planks, EAST + 1, FRONT - 1);
        if (look == LOST_WHEEL) {
            // It has rolled a little further and dug itself in.
            disc(frame, planks, 10, (block, y, z) -> put(level, chunk, block, 1, y - 1, z));
        } else {
            wheel(level, chunk, frame, planks, WEST - 1, FRONT - 1);
        }
        // The bench of the driver, with its foot-board, and boxes for his things under the bed.
        for (int x = WEST; x <= EAST; x++) {
            part(level, chunk, planks, x, BED, FRONT + 1);
            if (x > WEST && x < EAST) {
                part(level, chunk, frame, x, BED + 1, FRONT + 1);
                part(level, chunk, frame, x, BED - 1, REAR + 3);
                part(level, chunk, frame, x, BED - 1, REAR + 4);
            }
        }
        // The shafts, with nothing in them any more.
        for (int x : new int[] {WEST + 1, EAST - 1}) {
            for (int z = FRONT + 1; z < SIZE; z++) {
                part(level, chunk, frame, x, BED - 1, z);
            }
        }
        part(level, chunk, frame, 6, BED - 1, SIZE - 1);
        strewn(level, chunk, random);
        if (look == BURNT) {
            // Its floor still smoulders.
            put(level, chunk, planks, 6, BED, 5);
            put(level, chunk, Blocks.CAMPFIRE, 6, BED + 1, 5);
        } else if (look > BURNT) {
            overgrow(level, chunk, random);
        }
        int beastLevel = Math.min(3, BeastEntity.wildLevel(level, world(1, 0, 6)));
        settle(level, chunk, BinderModule.CATCHER, beastLevel, 1, surface(level, chunk, 1, 6), 6,
                binder -> binder.setHomeTo(world(6, 0, 6), STAY_WITHIN));
    }

    /**
     * Puts a part of the wagon where it belongs.
     *
     * @param x to the right of the driver
     * @param y above the ground, if the wagon stood upright
     * @param z towards the horses
     */
    private void part(WorldGenLevel level, BoundingBox chunk, Block block, int x, int y, int z) {
        switch (look) {
            // Its front has come down on the bare axle.
            case LOST_WHEEL -> put(level, chunk, block, x, z > (REAR + FRONT) / 2 ? y - 1 : y, z);
            case TOPPLED -> put(level, chunk, block, x(y), EAST + 1 - x, z);
            case BURNT -> put(level, chunk, block, x, y, z);
            default -> put(level, chunk, block, x, y - 1, z);
        }
    }

    /** Where the height of a part goes once the wagon lies on its right side. */
    private static int x(int y) {
        return y + 3;
    }

    private void cage(WorldGenLevel level, BoundingBox chunk, RandomSource random, Block frame, Block planks) {
        int middle = (REAR + FRONT) / 2;
        for (int z = REAR; z <= FRONT; z++) {
            boolean isPost = z == REAR || z == FRONT || z == middle;
            for (int y = BED + 1; y < ROOF; y++) {
                part(level, chunk, isPost ? frame : Blocks.IRON_BARS, EAST, y, z);
                // On this side it came out.
                if (isPost && z != middle) {
                    part(level, chunk, frame, WEST, y, z);
                } else if (z < middle && (random.nextInt(3) > 0 || y == ROOF - 1 && z == middle - 1)) {
                    // The last one always, because it holds the end of the middle hoop.
                    part(level, chunk, Blocks.IRON_BARS, WEST, y, z);
                }
            }
            canvas(level, chunk, random, z, isPost ? frame : null);
        }
        for (int x = WEST + 1; x < EAST; x++) {
            for (int y = BED + 1; y <= ROOF; y++) {
                part(level, chunk, Blocks.IRON_BARS, x, y, REAR);
                part(level, chunk, Blocks.IRON_BARS, x, y, FRONT);
            }
        }
    }

    /** Round over the top, on hoops. Of the burnt one only the hoops are left. @param hoop what holds it up here, if anything */
    private void canvas(WorldGenLevel level, BoundingBox chunk, RandomSource random, int z, @Nullable Block hoop) {
        for (int x = WEST; x <= EAST; x++) {
            // Whole only above the side that held.
            boolean isTorn = z > REAR + 2 && x < WEST + 3 && (hoop == null || x == WEST + 1);
            boolean isSide = x == WEST || x == EAST;
            if (isTorn || look == BURNT && hoop == null && random.nextInt(4) > 0) {
                continue;
            }
            Block cloth = Blocks.WOOL.pick(z == REAR || z == FRONT ? DyeColor.RED : DyeColor.LIGHT_GRAY);
            part(level, chunk, look == BURNT ? hoop == null ? Blocks.WOOL.pick(DyeColor.BLACK) : hoop : hoop != null && isSide ? hoop : cloth,
                    x, isSide ? ROOF : ROOF + 1, z);
        }
    }

    private void wheel(WorldGenLevel level, BoundingBox chunk, Block frame, Block planks, int x, int middle) {
        disc(frame, planks, middle, (block, y, z) -> part(level, chunk, block, x, y, z));
    }

    /** Five high and nearly round, with a rim, a hub, four spokes and holes between them. Only so does it look like a wheel from afar. */
    private static void disc(Block rim, Block spokes, int middle, Setter setter) {
        for (int up = -2; up <= 2; up++) {
            for (int along = -2; along <= 2; along++) {
                boolean isRim = Math.max(Math.abs(up), Math.abs(along)) == 2;
                if (Math.abs(up * along) != 4 && (isRim || up * along == 0)) {
                    setter.put(isRim || up == 0 && along == 0 ? rim : spokes, BED + up, middle + along);
                }
            }
        }
    }

    /** Puts a part of a wheel somewhere. */
    private interface Setter {
        void put(Block block, int y, int z);
    }

    /** The tracks of the wheels behind it. */
    private void ruts(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        for (int x : new int[] {WEST - 1, EAST + 1}) {
            for (int z = 0; z < REAR; z++) {
                tread(level, chunk, random, x, z);
            }
        }
    }

    private void strewn(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        // The driver's box, thrown off.
        loot(level, chunk, random, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), Places.loot("broken_wagon"),
                1, surface(level, chunk, 1, 3), 3);
        put(level, chunk, Blocks.LANTERN, 1, surface(level, chunk, 1, 3), 3);
        for (int[] at : new int[][] {{2, 5}, {0, 5}, {0, 7}}) {
            if (random.nextInt(3) > 0) {
                drop(level, chunk, Blocks.IRON_CHAIN.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), at[0], at[1]);
            }
        }
        drop(level, chunk, Blocks.HAY_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z), 1, 1);
        drop(level, chunk, Blocks.IRON_BARS.defaultBlockState(), 2, 4);
        // Broken boards, a torn-off piece of the canvas, and a crate that burst.
        drop(level, chunk, Blocks.SPRUCE_SLAB.defaultBlockState(), 2, 7);
        drop(level, chunk, Blocks.SPRUCE_SLAB.defaultBlockState(), 0, 9);
        drop(level, chunk, Blocks.SPRUCE_TRAPDOOR.defaultBlockState(), 2, 11);
        for (int[] at : new int[][] {{0, 6}, {1, 7}, {1, 8}}) {
            drop(level, chunk, Blocks.CARPET.pick(DyeColor.LIGHT_GRAY).defaultBlockState(), at[0], at[1]);
        }
        drop(level, chunk, Blocks.COMPOSTER.defaultBlockState(), 1, 12);
        drop(level, chunk, Blocks.DECORATED_POT.defaultBlockState(), 0, 12);
    }

    private void overgrow(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        for (int x = WEST - 1; x <= EAST + 1; x++) {
            for (int z = REAR; z <= FRONT; z++) {
                int y = ROOF + 2;
                while (y > 0 && !getBlock(level, x, y - 1, z, chunk).isSolid()) {
                    y--;
                }
                if (random.nextInt(5) < 3) {
                    put(level, chunk, Blocks.MOSS_CARPET, x, y, z);
                }
            }
        }
        put(level, chunk, Blocks.COBWEB, EAST - 1, 3, REAR + 1);
        put(level, chunk, Blocks.COBWEB, EAST - 1, 2, FRONT - 1);
    }
}