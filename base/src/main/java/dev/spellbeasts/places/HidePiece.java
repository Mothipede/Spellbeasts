package dev.spellbeasts.places;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * An old hunter's hide over a trodden run with a feeding place and a target to shoot at: a look-out on stilts, a platform in a
 * tree, a canvas on a heap of boulders, or an old tower that is coming down. His notes on a beast from around here lie open up
 * there, and in his barrel is a map to where one lives.
 *
 * <p>The ladder is at the back, at low z, and the view goes ahead.
 */
final class HidePiece extends PlacePiece {
    private static final int HEIGHT = 16;
    /** How high the floor lies, for each look. */
    private static final int[] FLOORS = {7, 6, 4, 6};
    // The corner posts.
    private static final int WEST = 4;
    private static final int EAST = 8;
    private static final int REAR = 2;
    private static final int FRONT = 6;
    private static final int MIDDLE = 6;
    private static final List<Block> ROCKS = List.of(Blocks.STONE, Blocks.STONE, Blocks.ANDESITE, Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE);

    HidePiece(BlockPos corner, Direction facing, int look) {
        super(Places.HIDE, corner, HEIGHT, facing, look);
    }

    HidePiece(CompoundTag tag) {
        super(Places.HIDE, tag);
    }

    @Override
    protected void build(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        Wood wood = Wood.of(level.getBiome(world(MIDDLE, 0, MIDDLE)));
        int floor = FLOORS[look];
        run(level, chunk, random);
        tower(level, chunk, wood, floor);
        switch (look) {
            case 0 -> gable(level, chunk, wood, floor + 3, false);
            case 1 -> tree(level, chunk, wood, floor);
            case 2 -> canvas(level, chunk, floor + 3);
            default -> gable(level, chunk, wood, floor + 3, true);
        }
        if (look == 2) {
            boulders(level, chunk, floor);
        } else {
            under(level, chunk, wood, floor);
        }
        if (look == 3) {
            decay(level, chunk, wood, floor);
        }
        inside(level, chunk, random, floor + 1);
        fire(level, chunk, wood);
    }

    /** The way that beasts take past the hide, in a bow from one side to the other, with bait and a target on it. */
    private void run(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        for (int x = 0; x < SIZE; x++) {
            int z = 9 + Math.abs(x - MIDDLE) / 3;
            tread(level, chunk, random, x, z);
            if (random.nextInt(3) > 0) {
                tread(level, chunk, random, x, z + 1);
            }
        }
        drop(level, chunk, Blocks.HAY_BLOCK.defaultBlockState(), MIDDLE + 1, 11);
        drop(level, chunk, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), MIDDLE - 1, 12);
        // A straw figure to practise on from above.
        drop(level, chunk, Blocks.HAY_BLOCK.defaultBlockState(), 10, 11);
        drop(level, chunk, Blocks.TARGET.defaultBlockState(), 10, 11);
    }

    private void tower(WorldGenLevel level, BoundingBox chunk, Wood wood, int floor) {
        BlockState beam = wood.log().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        generateAirBox(level, chunk, WEST - 1, floor + 1, REAR - 1, EAST + 1, floor + 3, FRONT + 1);
        for (int z : new int[] {REAR, FRONT}) {
            generateBox(level, chunk, WEST - 1, floor - 1, z, EAST + 1, floor - 1, z, beam, beam, false);
            for (int x : new int[] {WEST, EAST}) {
                fill(level, chunk, wood.log(), x, 0, z, x, floor + 2, z);
                fillColumnDown(level, wood.log().defaultBlockState(), x, -1, z, chunk);
            }
            // Struts between the posts and the beam.
            strut(level, chunk, wood, WEST + 1, floor - 2, z, Direction.WEST);
            strut(level, chunk, wood, EAST - 1, floor - 2, z, Direction.EAST);
        }
        fill(level, chunk, wood.planks(), WEST, floor, REAR, EAST, floor, FRONT);
        // A rail all round, solid on the side towards the run.
        for (int z = REAR + 1; z < FRONT; z++) {
            put(level, chunk, wood.fence(), WEST, floor + 1, z);
            put(level, chunk, wood.fence(), EAST, floor + 1, z);
        }
        for (int x = WEST + 1; x < EAST; x++) {
            put(level, chunk, wood.planks(), x, floor + 1, FRONT);
            if (x != MIDDLE) {
                put(level, chunk, wood.fence(), x, floor + 1, REAR);
            }
        }
        fill(level, chunk, wood.log(), MIDDLE, 0, REAR, MIDDLE, floor - 1, REAR);
        fillColumnDown(level, wood.log().defaultBlockState(), MIDDLE, -1, REAR, chunk);
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, BACK);
        int foot = Math.max(surface(level, chunk, MIDDLE, REAR - 1), 0);
        generateBox(level, chunk, MIDDLE, foot, REAR - 1, MIDDLE, floor, REAR - 1, ladder, ladder, false);
        // The ground may lie deeper behind the tower.
        for (int y = foot - 1; y >= surface(level, chunk, MIDDLE, REAR - 1); y--) {
            placeBlock(level, ladder, MIDDLE, y, REAR - 1, chunk);
        }
    }

    /** What keeps the tower from swaying, and all that has piled up below it. */
    private void under(WorldGenLevel level, BoundingBox chunk, Wood wood, int floor) {
        for (int x : new int[] {WEST, EAST}) {
            // Slanting from post to post along both sides.
            for (int z = REAR + 1; z < FRONT; z++) {
                put(level, chunk, wood.fence(), x, floor - 1 - Math.min(z - REAR, 2), z);
            }
            Direction out = x == WEST ? Direction.WEST : Direction.EAST;
            for (int z : new int[] {REAR, FRONT}) {
                // A stone at the foot of each post.
                put(level, chunk, Blocks.COBBLESTONE, x, 0, z);
                stair(level, chunk, Blocks.COBBLESTONE_STAIRS, out.getOpposite(), Half.BOTTOM, x + out.getStepX(), 0, z);
            }
        }
        // Boards over the front of the rail, with a gap.
        for (int x = WEST; x <= EAST; x++) {
            if (x != MIDDLE + 1) {
                board(level, chunk, wood.trapdoor(), AHEAD, x, floor + 1, FRONT + 1);
            }
        }
        // Firewood on one side, stores on the other.
        BlockState log = wood.log().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        for (int z = REAR + 1; z < FRONT; z++) {
            drop(level, chunk, log, WEST + 1, z);
            if (z != FRONT - 1) {
                drop(level, chunk, log, WEST + 1, z);
            }
        }
        // No second barrel, because one would expect something in it.
        drop(level, chunk, Blocks.COMPOSTER.defaultBlockState(), EAST - 1, FRONT - 1);
        drop(level, chunk, Blocks.FLETCHING_TABLE.defaultBlockState(), EAST - 1, FRONT - 2);
        drop(level, chunk, Blocks.HAY_BLOCK.defaultBlockState(), EAST - 1, REAR + 1);
        // Skins hung up to dry under the floor.
        for (int x : new int[] {MIDDLE - 1, MIDDLE + 1}) {
            put(level, chunk, Blocks.IRON_CHAIN, x, floor - 1, MIDDLE - 2);
            put(level, chunk, Blocks.WOOL.pick(x < MIDDLE ? DyeColor.BROWN : DyeColor.LIGHT_GRAY), x, floor - 2, MIDDLE - 2);
        }
    }

    private void strut(WorldGenLevel level, BoundingBox chunk, Wood wood, int x, int y, int z, Direction post) {
        placeBlock(level, wood.stairs().defaultBlockState().setValue(StairBlock.FACING, post).setValue(StairBlock.HALF, Half.TOP), x, y, z, chunk);
    }

    /** A pitched roof, with one broken end if it is old. */
    private void gable(WorldGenLevel level, BoundingBox chunk, Wood wood, int roof, boolean isOld) {
        BlockState left = wood.stairs().defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
        BlockState right = left.setValue(StairBlock.FACING, Direction.WEST);
        for (int z = REAR - 1; z <= FRONT + 1; z++) {
            int gone = !isOld || z > REAR + 1 ? 0 : 3 - (z - REAR + 1);
            for (int step = 0; step < 3 - gone; step++) {
                placeBlock(level, left, WEST - 1 + step, roof + step, z, chunk);
                // Holes that never leave a piece alone in the air.
                if (!isOld || (z + step) % 4 != 1) {
                    placeBlock(level, right, EAST + 1 - step, roof + step, z, chunk);
                }
            }
            if (gone == 0) {
                put(level, chunk, wood.planks(), MIDDLE, roof + 2, z);
                put(level, chunk, wood.slab(), MIDDLE, roof + 3, z);
            }
        }
        for (int z : isOld ? new int[] {FRONT} : new int[] {REAR, FRONT}) {
            fill(level, chunk, wood.planks(), WEST, roof, z, EAST, roof, z);
            fill(level, chunk, wood.planks(), WEST + 1, roof + 1, z, EAST - 1, roof + 1, z);
        }
    }

    /**
     * A living tree goes up through one corner, with a crown over everything. From further away there is only a tree with a
     * light in it.
     */
    private void tree(WorldGenLevel level, BoundingBox chunk, Wood wood, int floor) {
        BlockState leaves = wood.leaves().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        int crown = floor + 6;
        for (int x = 0; x < 11; x++) {
            for (int z = 0; z < 11; z++) {
                for (int y = floor + 4; y < HEIGHT; y++) {
                    // Flat like the crown of an old tree, and thinner towards the outside.
                    double out = Math.hypot(Math.hypot(x - 4.5, z - 5.5), (y - crown) * 1.7);
                    if (out < 4.6 || out < 5.6 && chance(x, y, z, 3) > 0) {
                        placeBlock(level, leaves, x, y, z, chunk);
                    }
                }
            }
        }
        for (int x : new int[] {WEST, WEST + 1}) {
            for (int z : new int[] {FRONT - 1, FRONT}) {
                fill(level, chunk, wood.log(), x, 0, z, x, crown + 1, z);
                fillColumnDown(level, wood.log().defaultBlockState(), x, -1, z, chunk);
            }
        }
        // Roots, a branch that holds the crown, and lights in it.
        for (int[] root : new int[][] {{3, 5}, {3, 6}, {4, 7}, {5, 7}, {6, 6}}) {
            drop(level, chunk, wood.bark().defaultBlockState(), root[0], root[1]);
        }
        BlockState branch = wood.log().defaultBlockState();
        generateBox(level, chunk, 1, crown, 5, WEST - 1, crown, 5, branch.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X),
                branch.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), false);
        generateBox(level, chunk, 5, crown, 2, 5, crown, 4, branch.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z),
                branch.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z), false);
        placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 2, crown - 1, 5, chunk);
        placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 5, crown - 1, 3, chunk);
    }

    /** The posts stand in a heap of boulders, which hides everything but the canvas on top. */
    private void boulders(WorldGenLevel level, BoundingBox chunk, int floor) {
        for (int y = 0; y < floor; y++) {
            for (int x = WEST - 2; x <= EAST + 2; x++) {
                for (int z = REAR; z <= FRONT + 2; z++) {
                    // How far this is outside of the tower. The heap gets wider towards the ground.
                    int out = Math.max(Math.max(WEST - x, x - EAST), z - FRONT);
                    boolean isLadder = x == MIDDLE && z == REAR;
                    if (!isLadder && out <= (floor - y) / 2 && (out <= 0 || chance(x, y / 2, z, 4) > 0)) {
                        put(level, chunk, ROCKS.get(chance(x / 2, y / 2, z / 2, ROCKS.size())), x, y, z);
                        if (y == 0) {
                            fillColumnDown(level, Blocks.STONE.defaultBlockState(), x, -1, z, chunk);
                        }
                    }
                }
            }
        }
    }

    /** What the years do: webs, and boards that came down with the back of the roof. */
    private void decay(WorldGenLevel level, BoundingBox chunk, Wood wood, int floor) {
        put(level, chunk, Blocks.COBWEB, WEST + 1, floor + 3, FRONT - 1);
        put(level, chunk, Blocks.COBWEB, EAST - 1, floor + 3, FRONT - 1);
        put(level, chunk, Blocks.AIR, WEST, floor + 1, REAR + 2);
        put(level, chunk, Blocks.AIR, EAST, floor + 1, FRONT - 2);
        drop(level, chunk, wood.slab().defaultBlockState(), 3, 1);
        drop(level, chunk, wood.stairs().defaultBlockState().setValue(StairBlock.FACING, Direction.WEST), 9, 1);
        drop(level, chunk, wood.planks().defaultBlockState(), 10, 2);
        drop(level, chunk, wood.slab().defaultBlockState(), 10, 4);
    }

    /** A sheet of canvas that slopes down to the back. */
    private void canvas(WorldGenLevel level, BoundingBox chunk, int roof) {
        for (int z = REAR - 1; z <= FRONT + 1; z++) {
            for (int x = WEST - 1; x <= EAST + 1; x++) {
                Block cloth = (x - WEST + 1) % 3 == 0 ? Blocks.WOOL.pick(DyeColor.GREEN) : Blocks.WOOL.pick(DyeColor.WHITE);
                put(level, chunk, cloth, x, roof + (z - REAR + 1) / 2, z);
            }
        }
        // What holds up its higher end.
        for (int x : new int[] {WEST, EAST}) {
            fill(level, chunk, Blocks.OAK_FENCE, x, roof, FRONT, x, roof + 1, FRONT);
        }
    }

    private void inside(WorldGenLevel level, BoundingBox chunk, RandomSource random, int y) {
        loot(level, chunk, random, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), Places.loot("hunters_hide"), WEST + 1, y, REAR + 1);
        put(level, chunk, Blocks.LANTERN, WEST + 1, y + 1, REAR + 1);
        // Somewhere to wait for the night.
        BlockState bed = Blocks.STRAW_BED.defaultBlockState().setValue(BedBlock.FACING, BACK);
        placeBlock(level, bed.setValue(BedBlock.PART, BedPart.HEAD), EAST - 1, y, REAR + 1, chunk);
        placeBlock(level, bed.setValue(BedBlock.PART, BedPart.FOOT), EAST - 1, y, REAR + 2, chunk);
        // Only from data that is there already, because the world is still being made.
        List<BeastType<?>> local = BeastGroup.onLandIn(level.getBiome(world(MIDDLE, 0, MIDDLE)));
        BlockPos desk = world(EAST - 1, y, FRONT - 1);
        if (!local.isEmpty() && chunk.isInside(desk)) {
            BeastType<?> beast = local.get(random.nextInt(local.size()));
            // Its tracks, but not its name. Finding out which beast that is belongs to the hunt.
            String notes = "journal.spellbeasts." + beast.id().getPath();
            lectern(level, desk, getOrientation().getOpposite(), Component.translatable("book.spellbeasts.hunters_notes.title"),
                    Component.translatable("book.spellbeasts.hunters_notes.text",
                            Component.translatable(notes + ".signs"), Component.translatable(notes + ".hint")));
        }
    }

    /** Beside the tower. It heats a weapon, and the hay under it makes a smoke that stands high above the trees. */
    private void fire(WorldGenLevel level, BoundingBox chunk, Wood wood) {
        int y = surface(level, chunk, 1, 5);
        generateAirBox(level, chunk, 0, y, 3, 2, y + 2, 6);
        put(level, chunk, Blocks.HAY_BLOCK, 1, y - 1, 5);
        placeBlock(level, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, true), 1, y, 5, chunk);
        drop(level, chunk, wood.log().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), 1, 3);
        drop(level, chunk, wood.log().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), 0, 3);
    }
}
