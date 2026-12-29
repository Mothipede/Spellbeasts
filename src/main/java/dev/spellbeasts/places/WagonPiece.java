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
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * A Binders' wagon that didn't bring its beast home: high wheels, a cage torn open from inside, the bones of the horse still in
 * the shafts, and a Catcher who has made himself a bed beside it. The box of the driver has a map to the camp it was on its way to.
 *
 * <p>It was going ahead. All its parts are set down with {@link #part}, which knows how the whole wagon lies. Nothing of it may
 * depend on the random source, or a piece of canvas could be left hanging in the air.
 */
final class WagonPiece extends PlacePiece {
    private static final int HEIGHT = 11;
    /** The wagon has lost a front wheel, lies on its side, has burnt out, or was left here long ago and is sinking in. */
    private static final int LOST_WHEEL = 0;
    private static final int TOPPLED = 1;
    private static final int BURNT = 2;
    private static final int OLD = 3;
    // The bed, at the height of the axles. The wheels are one block further out.
    private static final int BED = 2;
    private static final int WEST = 4;
    private static final int EAST = 8;
    private static final int REAR = 1;
    private static final int FRONT = 8;
    /** The hoop between the first and the last. Behind it the west side has held, before it everything is torn out. */
    private static final int HOOP = 4;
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
        Block beam = look == BURNT ? Blocks.POLISHED_BASALT : Blocks.DARK_OAK_LOG;
        generateAirBox(level, chunk, WEST - 1, 0, 0, look == TOPPLED ? SIZE - 2 : EAST + 1, ROOF + 2, SIZE - 1);
        trail(level, chunk, random);
        bed(level, chunk, planks, frame, beam);
        cage(level, chunk, frame);
        for (int z = REAR; z <= FRONT; z++) {
            canvas(level, chunk, z);
        }
        wheel(level, chunk, frame, planks, WEST - 1, REAR + 1);
        wheel(level, chunk, frame, planks, EAST + 1, REAR + 1);
        wheel(level, chunk, frame, planks, EAST + 1, FRONT - 1);
        if (look == LOST_WHEEL) {
            // It has rolled a little further and dug itself in.
            disc(frame, planks, 10, (block, y, z) -> put(level, chunk, block, 1, y - 1, z));
        } else {
            wheel(level, chunk, frame, planks, WEST - 1, FRONT - 1);
        }
        horse(level, chunk, beam);
        shelter(level, chunk);
        strewn(level, chunk, random);
        if (look == BURNT) {
            // Its floor still smoulders.
            put(level, chunk, planks, 6, BED, 5);
            put(level, chunk, Blocks.CAMPFIRE, 6, BED + 1, 5);
        } else if (look == OLD) {
            overgrow(level, chunk);
        }
        int beastLevel = Math.min(3, BeastEntity.wildLevel(level, world(1, 0, 6)));
        settle(level, chunk, BinderModule.CATCHER, beastLevel, 2, surface(level, chunk, 2, 7), 7,
                binder -> binder.setHomeTo(world(6, 0, 6), STAY_WITHIN));
    }

    /** Like the other {@code part}, for blocks without a direction. */
    private void part(WorldGenLevel level, BoundingBox chunk, Block block, int x, int y, int z) {
        part(level, chunk, block.defaultBlockState(), x, y, z);
    }

    /**
     * Puts a part of the wagon where it belongs.
     *
     * @param x to the right of the driver
     * @param y above the ground, if the wagon stood upright
     * @param z towards the horses
     */
    private void part(WorldGenLevel level, BoundingBox chunk, BlockState state, int x, int y, int z) {
        switch (look) {
            // Its front has come down on the bare axle.
            case LOST_WHEEL -> placeBlock(level, state, x, z > (REAR + FRONT) / 2 ? y - 1 : y, z, chunk);
            // On its right side, so its height runs across.
            case TOPPLED -> placeBlock(level, state, y + 3, EAST + 1 - x, z, chunk);
            case BURNT -> placeBlock(level, state, x, y, z, chunk);
            default -> placeBlock(level, state, x, y - 1, z, chunk);
        }
    }

    /** The floor between two long beams, the bench of the driver, and a box for his things under it. */
    private void bed(WorldGenLevel level, BoundingBox chunk, Block planks, Block frame, Block beam) {
        BlockState along = beam.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        for (int z = REAR; z <= FRONT + 1; z++) {
            for (int x = WEST; x <= EAST; x++) {
                if (x == WEST || x == EAST) {
                    part(level, chunk, along, x, BED, z);
                } else if (z == REAR + 1 || z == FRONT - 1) {
                    // The axles.
                    part(level, chunk, frame, x, BED, z);
                } else if (z > FRONT || chance(x, BED, z, 6) > 0) {
                    // A few boards are gone.
                    part(level, chunk, planks, x, BED, z);
                }
            }
        }
        for (int x = WEST + 1; x < EAST; x++) {
            part(level, chunk, frame, x, BED + 1, FRONT + 1);
            part(level, chunk, frame, x, BED - 1, REAR + 3);
        }
    }

    private void cage(WorldGenLevel level, BoundingBox chunk, Block frame) {
        for (int y = BED + 1; y < ROOF; y++) {
            for (int z = REAR; z <= FRONT; z++) {
                boolean isPost = z == REAR || z == FRONT;
                part(level, chunk, isPost || z == HOOP ? frame : Blocks.IRON_BARS, EAST, y, z);
                if (isPost) {
                    part(level, chunk, frame, WEST, y, z);
                } else if (z < HOOP && (z == HOOP - 1 || chance(WEST, y, z, 3) > 0)) {
                    // Before the hoop it came out. The last bars are whole, because they hold the end of the hoop.
                    part(level, chunk, Blocks.IRON_BARS, WEST, y, z);
                }
            }
            for (int x = WEST + 1; x < EAST; x++) {
                part(level, chunk, Blocks.IRON_BARS, x, y, REAR);
                part(level, chunk, Blocks.IRON_BARS, x, y, FRONT);
            }
        }
        if (look != TOPPLED) {
            // The Binders' black on the back, and a chain that has kept nothing in.
            placeBlock(level, Blocks.WALL_BANNER.pick(DyeColor.BLACK).defaultBlockState().setValue(WallBannerBlock.FACING, BACK),
                    (WEST + EAST) / 2, look == OLD ? ROOF - 2 : ROOF - 1, REAR - 1, chunk);
            part(level, chunk, Blocks.IRON_CHAIN, WEST + 1, ROOF, HOOP);
            part(level, chunk, Blocks.IRON_CHAIN, WEST + 1, ROOF - 1, HOOP);
        }
    }

    /** One slice of the round cover, on hoops. Of the burnt one only the hoops and a few rags beside them are left. */
    private void canvas(WorldGenLevel level, BoundingBox chunk, int z) {
        boolean isHoop = z == REAR || z == HOOP || z == FRONT;
        for (int x = WEST; x <= EAST; x++) {
            // Whole only above the side that held.
            boolean isTorn = z > HOOP && z < FRONT && x < WEST + 3 - z % 2;
            boolean isNextToHoop = z == HOOP - 1 || z == HOOP + 1 || z == FRONT - 1;
            if (isTorn || look == BURNT && !isHoop && !(isNextToHoop && x > WEST + 2 && chance(x, ROOF, z, 2) == 0)) {
                continue;
            }
            DyeColor color = look == BURNT ? DyeColor.BLACK : z == REAR || z == FRONT ? DyeColor.RED : isHoop ? DyeColor.GRAY : DyeColor.LIGHT_GRAY;
            Block cloth = look == BURNT && isHoop ? Blocks.SMOOTH_BASALT : Blocks.WOOL.pick(color);
            boolean isSide = x == WEST || x == EAST;
            if (!isSide) {
                part(level, chunk, cloth, x, ROOF + 1, z);
            } else if (look == TOPPLED || look == BURNT) {
                part(level, chunk, cloth, x, ROOF, z);
            } else {
                part(level, chunk, cloth, x, ROOF, z);
                // Rounds off the shoulder.
                part(level, chunk, Blocks.WOOL_STAIRS.pick(color).defaultBlockState()
                        .setValue(StairBlock.FACING, x == WEST ? Direction.EAST : Direction.WEST), x, ROOF + 1, z);
            }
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

    /** The shafts, and between them what is left of the horse. */
    private void horse(WorldGenLevel level, BoundingBox chunk, Block beam) {
        BlockState shaft = beam.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        for (int x : new int[] {WEST, EAST}) {
            for (int z = FRONT + 2; z < SIZE; z++) {
                part(level, chunk, shaft, x, BED - 1, z);
            }
        }
        int middle = (WEST + EAST) / 2;
        BlockState spine = Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        for (int z = FRONT + 2; z < SIZE - 1; z++) {
            drop(level, chunk, spine, middle, z);
            // Ribs, sunk in on one side.
            drop(level, chunk, Blocks.CALCITE_SLAB.defaultBlockState(), middle + 1, z);
        }
        drop(level, chunk, Blocks.SKELETON_SKULL.defaultBlockState(), middle, SIZE - 1);
    }

    /** Where the Catcher sleeps: a piece of the canvas on sticks. */
    private void shelter(WorldGenLevel level, BoundingBox chunk) {
        int y = surface(level, chunk, 1, 4);
        generateAirBox(level, chunk, 0, y, 3, 2, y + 2, 6);
        for (int z : new int[] {3, 6}) {
            fill(level, chunk, Blocks.SPRUCE_FENCE, 2, y, z, 2, y + 1, z);
            put(level, chunk, Blocks.SPRUCE_FENCE, 0, y, z);
            for (int x : new int[] {0, 2}) {
                fillColumnDown(level, Blocks.SPRUCE_LOG.defaultBlockState(), x, y - 1, z, chunk);
            }
        }
        for (int z = 3; z <= 6; z++) {
            DyeColor color = z == 3 ? DyeColor.RED : DyeColor.LIGHT_GRAY;
            BlockState cloth = Blocks.WOOL_SLAB.pick(color).defaultBlockState();
            placeBlock(level, cloth, 2, y + 2, z, chunk);
            placeBlock(level, cloth.setValue(SlabBlock.TYPE, SlabType.TOP), 1, y + 1, z, chunk);
            placeBlock(level, cloth, 0, y + 1, z, chunk);
        }
        BlockState bed = Blocks.STRAW_BED.defaultBlockState().setValue(BedBlock.FACING, BACK);
        placeBlock(level, bed.setValue(BedBlock.PART, BedPart.HEAD), 1, y, 4, chunk);
        placeBlock(level, bed.setValue(BedBlock.PART, BedPart.FOOT), 1, y, 5, chunk);
        for (int z : new int[] {4, 5}) {
            fillColumnDown(level, Blocks.PACKED_MUD.defaultBlockState(), 1, y - 1, z, chunk);
        }
    }

    /** The ruts behind the wheels, and the way the beast took once it was out. */
    private void trail(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        for (int x : new int[] {WEST - 1, EAST + 1}) {
            tread(level, chunk, random, x, 0);
        }
        for (int x = 0; x <= WEST; x++) {
            tread(level, chunk, random, x, 7);
            if (chance(x, 0, 8, 3) > 0) {
                tread(level, chunk, random, x, 8);
            }
        }
    }

    private void strewn(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        // The driver's box, thrown off.
        loot(level, chunk, random, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), Places.loot("broken_wagon"),
                1, surface(level, chunk, 1, 1), 1);
        put(level, chunk, Blocks.LANTERN, 1, surface(level, chunk, 1, 1), 1);
        drop(level, chunk, Blocks.HAY_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z), 0, 1);
        drop(level, chunk, Blocks.DECORATED_POT.defaultBlockState(), 2, 0);
        // Bent bars and the end of a chain where it broke out, and rags of the canvas along its way.
        drop(level, chunk, Blocks.IRON_BARS.defaultBlockState(), 2, 8);
        drop(level, chunk, Blocks.IRON_CHAIN.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), 0, 8);
        drop(level, chunk, Blocks.CARPET.pick(DyeColor.LIGHT_GRAY).defaultBlockState(), 0, 9);
        drop(level, chunk, Blocks.CARPET.pick(DyeColor.RED).defaultBlockState(), 0, 7);
        if (look != LOST_WHEEL) {
            // A crate that burst, where otherwise the wheel lies.
            drop(level, chunk, Blocks.COMPOSTER.defaultBlockState(), 1, 11);
            drop(level, chunk, Blocks.SPRUCE_SLAB.defaultBlockState(), 2, 10);
            drop(level, chunk, Blocks.SPRUCE_TRAPDOOR.defaultBlockState(), 0, 12);
        }
        for (int[] at : new int[][] {{11, 3}, {10, 11}, {12, 8}}) {
            drop(level, chunk, Blocks.SPRUCE_SLAB.defaultBlockState(), at[0], at[1]);
        }
    }

    /** Moss on whatever lies on top, webs in the corners, and grass that has come up through the shafts. */
    private void overgrow(WorldGenLevel level, BoundingBox chunk) {
        for (int x = WEST - 1; x <= EAST + 1; x++) {
            for (int z = 0; z <= FRONT + 1; z++) {
                int y = ROOF + 2;
                while (y > 0 && !getBlock(level, x, y - 1, z, chunk).isSolid()) {
                    y--;
                }
                if (chance(x, 0, z, 5) < 3 && getBlock(level, x, y, z, chunk).isAir()) {
                    put(level, chunk, Blocks.MOSS_CARPET, x, y, z);
                }
            }
        }
        put(level, chunk, Blocks.COBWEB, EAST - 1, BED, REAR + 1);
        put(level, chunk, Blocks.COBWEB, EAST - 1, ROOF - 1, FRONT - 1);
        for (int[] at : new int[][] {{5, 12}, {7, 12}, {3, 11}, {10, 9}, {10, 2}}) {
            drop(level, chunk, Blocks.FERN.defaultBlockState(), at[0], at[1]);
        }
    }
}
