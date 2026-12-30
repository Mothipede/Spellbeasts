package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The Keymaster's hold: a black hall with a high middle and two low aisles, lit red. Over its door looks out the pale head of a
 * crowned statue with a blindfold. He waits in the middle, and behind him a rare beast sits in a cage that only his key opens.
 *
 * <p>The pillars between the middle and the aisles are what one hides behind from his keys.
 */
public final class HoldPiece extends SitePiece {
    static final int SIZE = 31;
    private static final int HEIGHT = 20;
    private static final int MIDDLE = SIZE / 2;
    // The outer walls. The floor lies one above the ground.
    private static final int WEST = 5;
    private static final int EAST = 25;
    private static final int FRONT = 6;
    private static final int REAR = 29;
    /** The rows of pillars, which carry the walls of the high middle. */
    private static final int PILLARS_WEST = 9;
    private static final int PILLARS_EAST = 21;
    private static final int[] BAYS = {9, 13, 17, 21};
    /** The eaves of the aisles and of the middle. */
    private static final int LOW = 6;
    private static final int HIGH = 10;
    /** The middle of the cage. */
    private static final BlockPos CAGE = new BlockPos(MIDDLE, 2, 26);
    private static final List<Block> WORN = List.of(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS,
            Blocks.BLACKSTONE, Blocks.POLISHED_BLACKSTONE);
    private static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id("chests/keymaster_hold"));

    public HoldPiece(BlockPos corner, Direction ahead) {
        super(BinderModule.HOLD_PIECE, corner, SIZE, HEIGHT, ahead, 0);
    }

    HoldPiece(CompoundTag tag) {
        super(BinderModule.HOLD_PIECE, tag);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunk, ChunkPos chunkPos, BlockPos reference) {
        generateAirBox(level, chunk, WEST - 2, 0, 0, EAST + 2, HEIGHT - 1, SIZE - 1);
        base(level, chunk);
        walls(level, chunk);
        roofs(level, chunk);
        face(level, chunk);
        statue(level, chunk);
        court(level, chunk);
        inside(level, chunk, random);
        cage(level, chunk, random);
        BlockPos stands = world(MIDDLE, 1, 16);
        if (chunk.isInside(stands)) {
            settle(level, chunk, BinderModule.KEYMASTER, Keymaster.LEVEL, MIDDLE, 1, 16, Keymaster::keepHold);
        }
    }

    private void stone(WorldGenLevel level, BoundingBox chunk, int x0, int y0, int z0, int x1, int y1, int z1) {
        masonry(level, chunk, Blocks.POLISHED_BLACKSTONE_BRICKS, WORN, x0, y0, z0, x1, y1, z1);
    }

    /** A step all round, and foundations wherever the land falls away. */
    private void base(WorldGenLevel level, BoundingBox chunk) {
        for (int x = WEST - 1; x <= EAST + 1; x++) {
            for (int z = FRONT - 1; z <= REAR + 1; z++) {
                boolean isStep = x < WEST || x > EAST || z > REAR;
                if (isStep) {
                    Direction in = x < WEST ? Direction.EAST : x > EAST ? Direction.WEST : BACK;
                    stair(level, chunk, chance(x, 0, z, 4) == 0 ? Blocks.BLACKSTONE_STAIRS : Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, in, Half.BOTTOM, x, 0, z);
                } else {
                    stone(level, chunk, x, 0, z, x, 0, z);
                }
                fillColumnDown(level, Blocks.BLACKSTONE.defaultBlockState(), x, -1, z, chunk);
            }
        }
    }

    private void walls(WorldGenLevel level, BoundingBox chunk) {
        stone(level, chunk, WEST, 1, FRONT, WEST, LOW - 1, REAR);
        stone(level, chunk, EAST, 1, FRONT, EAST, LOW - 1, REAR);
        for (int z : new int[] {FRONT, REAR}) {
            for (int x = WEST; x <= EAST; x++) {
                stone(level, chunk, x, 1, z, x, roofAt(x) - 1, z);
            }
        }
        for (int x : new int[] {PILLARS_WEST, PILLARS_EAST}) {
            Direction out = x < MIDDLE ? Direction.WEST : Direction.EAST;
            stone(level, chunk, x, LOW, FRONT, x, HIGH - 1, REAR);
            fill(level, chunk, Blocks.CHISELED_POLISHED_BLACKSTONE, x, LOW, FRONT + 1, x, LOW, REAR - 1);
            for (int z : BAYS) {
                fill(level, chunk, Blocks.POLISHED_BASALT, x, 1, z, x, LOW - 1, z);
                fill(level, chunk, Blocks.CHISELED_POLISHED_BLACKSTONE, x, 1, z, x, 1, z);
                stair(level, chunk, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, out.getOpposite(), Half.TOP, x + out.getStepX(), LOW - 1, z);
                stair(level, chunk, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, out, Half.TOP, x - out.getStepX(), LOW - 1, z);
                stair(level, chunk, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, BACK, Half.TOP, x, LOW - 1, z + 1);
                stair(level, chunk, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, AHEAD, Half.TOP, x, LOW - 1, z - 1);
            }
            // Red windows high up, one pair over every arch.
            for (int z = 10; z <= 26; z += 4) {
                fill(level, chunk, Blocks.STAINED_GLASS.pick(DyeColor.RED), x, HIGH - 2, z, x, HIGH - 1, z + 1);
            }
        }
        // Buttresses outside, and slits between them.
        for (int x : new int[] {WEST - 1, EAST + 1}) {
            Direction in = x < WEST ? Direction.EAST : Direction.WEST;
            int wall = x < WEST ? WEST : EAST;
            for (int z = 7; z <= 27; z += 4) {
                stone(level, chunk, x, 0, z, x, 3, z);
                stair(level, chunk, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, in, Half.BOTTOM, x, 4, z);
                if (z < 27) {
                    fill(level, chunk, Blocks.IRON_BARS, wall, 3, z + 2, wall, 4, z + 2);
                }
            }
        }
        // Behind the cage the last light of the day falls in.
        fill(level, chunk, Blocks.STAINED_GLASS.pick(DyeColor.RED), MIDDLE - 1, 7, REAR, MIDDLE + 1, 12, REAR);
        put(level, chunk, Blocks.STAINED_GLASS.pick(DyeColor.RED), MIDDLE, 13, REAR);
    }

    /** The height of the roof over this row. */
    private static int roofAt(int x) {
        int in = Math.min(x - WEST, EAST - x);
        return in < 4 ? LOW + in / 2 : HIGH + 1 + in - 4;
    }

    private void roofs(WorldGenLevel level, BoundingBox chunk) {
        for (int z = FRONT - 1; z < SIZE; z++) {
            for (int step = 0; step < 4; step++) {
                BlockState slab = (chance(step, 0, z, 6) == 0 ? Blocks.COBBLED_DEEPSLATE_SLAB : Blocks.DEEPSLATE_TILE_SLAB).defaultBlockState()
                        .setValue(SlabBlock.TYPE, step % 2 == 0 ? SlabType.BOTTOM : SlabType.TOP);
                if (z >= FRONT) {
                    placeBlock(level, slab, WEST + step, LOW + step / 2, z, chunk);
                    placeBlock(level, slab, EAST - step, LOW + step / 2, z, chunk);
                }
            }
            for (int step = 0; step < 7; step++) {
                int x = PILLARS_WEST - 1 + step;
                int y = HIGH + step;
                Block tiles = chance(x, y, z, 6) == 0 ? Blocks.COBBLED_DEEPSLATE_STAIRS : Blocks.DEEPSLATE_TILE_STAIRS;
                stair(level, chunk, tiles, Direction.EAST, Half.BOTTOM, x, y, z);
                stair(level, chunk, tiles, Direction.WEST, Half.BOTTOM, 2 * MIDDLE - x, y, z);
                if (step > 0) {
                    stair(level, chunk, Blocks.DEEPSLATE_TILE_STAIRS, Direction.WEST, Half.TOP, x, y - 1, z);
                    stair(level, chunk, Blocks.DEEPSLATE_TILE_STAIRS, Direction.EAST, Half.TOP, 2 * MIDDLE - x, y - 1, z);
                }
            }
            put(level, chunk, Blocks.DEEPSLATE_TILES, MIDDLE, HIGH + 6, z);
            put(level, chunk, z % 4 == 1 ? Blocks.POLISHED_BLACKSTONE_BRICK_WALL : Blocks.DEEPSLATE_TILE_SLAB, MIDDLE, HIGH + 7, z);
        }
        // Beams across, where the lights hang.
        for (int z : BAYS) {
            BlockState beam = Blocks.POLISHED_BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
            generateBox(level, chunk, PILLARS_WEST + 1, HIGH, z, PILLARS_EAST - 1, HIGH, z, beam, beam, false);
        }
    }

    /** Two horned towers beside the door, the door itself, and steps up to it. */
    private void face(WorldGenLevel level, BoundingBox chunk) {
        for (int side : new int[] {-1, 1}) {
            int x = MIDDLE + 6 * side;
            stone(level, chunk, x, 0, FRONT - 1, x, 13, FRONT - 1);
            stone(level, chunk, x + side, 0, FRONT - 1, x + side, 11, FRONT - 1);
            stair(level, chunk, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, side < 0 ? Direction.EAST : Direction.WEST, Half.BOTTOM, x + side, 12, FRONT - 1);
            // The horns lean outwards.
            fill(level, chunk, Blocks.POLISHED_BLACKSTONE_BRICK_WALL, x, 14, FRONT - 1, x, 15, FRONT - 1);
            fill(level, chunk, Blocks.POLISHED_BLACKSTONE_BRICK_WALL, x + side, 13, FRONT - 1, x + side, 14, FRONT - 1);
            placeBlock(level, Blocks.WALL_BANNER.pick(DyeColor.RED).defaultBlockState().setValue(WallBannerBlock.FACING, BACK), x, 9, FRONT - 2, chunk);
            stone(level, chunk, MIDDLE + 2 * side, 1, FRONT - 1, MIDDLE + 2 * side, 5, FRONT - 1);
            put(level, chunk, Blocks.CHISELED_POLISHED_BLACKSTONE, MIDDLE + 2 * side, 3, FRONT - 1);
            fill(level, chunk, Blocks.IRON_CHAIN, MIDDLE + 4 * side, 5, FRONT - 1, MIDDLE + 4 * side, 9, FRONT - 1);
            placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), MIDDLE + 4 * side, 4, FRONT - 1, chunk);
            stair(level, chunk, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, AHEAD, Half.TOP, MIDDLE + 4 * side, 10, FRONT - 1);
        }
        generateAirBox(level, chunk, MIDDLE - 1, 1, FRONT - 1, MIDDLE + 1, 4, FRONT);
        for (int z : new int[] {FRONT - 1, FRONT}) {
            arch(level, chunk, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, true, MIDDLE, 4, z);
        }
        for (int x = MIDDLE - 3; x <= MIDDLE + 3; x++) {
            stair(level, chunk, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, AHEAD, Half.BOTTOM, x, 0, FRONT - 2);
        }
        for (int x = WEST; x <= EAST; x++) {
            if (Math.abs(x - MIDDLE) > 3 && Math.abs(x - MIDDLE) != 6 && Math.abs(x - MIDDLE) != 7) {
                stair(level, chunk, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, AHEAD, Half.BOTTOM, x, 0, FRONT - 1);
            }
        }
    }

    /** Head and shoulders of pale stone. A red band over the eyes and a crown of dark spikes. */
    private void statue(WorldGenLevel level, BoundingBox chunk) {
        int near = FRONT - 3;
        int far = FRONT - 1;
        // What it stands on.
        for (int x = MIDDLE - 3; x <= MIDDLE + 3; x++) {
            stair(level, chunk, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, AHEAD, Half.TOP, x, 5, far - 1);
            put(level, chunk, Blocks.POLISHED_BLACKSTONE_BRICKS, x, 5, far);
            fill(level, chunk, Blocks.POLISHED_BLACKSTONE, x, 6, near, x, 6, far);
        }
        fill(level, chunk, Blocks.CALCITE, MIDDLE - 2, 7, near + 1, MIDDLE + 2, 7, far);
        for (int side : new int[] {-1, 1}) {
            Direction in = side < 0 ? Direction.EAST : Direction.WEST;
            for (int z = near + 1; z <= far; z++) {
                stair(level, chunk, Blocks.CALCITE_STAIRS, in, Half.BOTTOM, MIDDLE + 3 * side, 7, z);
                stair(level, chunk, Blocks.CALCITE_STAIRS, in, Half.BOTTOM, MIDDLE + 2 * side, 8, z);
            }
        }
        for (int x = MIDDLE - 2; x <= MIDDLE + 2; x++) {
            stair(level, chunk, Blocks.CALCITE_STAIRS, AHEAD, Half.BOTTOM, x, 7, near);
        }
        fill(level, chunk, Blocks.POLISHED_CALCITE, MIDDLE - 1, 8, near + 1, MIDDLE + 1, 8, far);
        fill(level, chunk, Blocks.POLISHED_CALCITE, MIDDLE - 1, 9, near, MIDDLE + 1, 12, far);
        // The chin, and the nose under the band.
        for (int x = MIDDLE - 1; x <= MIDDLE + 1; x++) {
            stair(level, chunk, Blocks.POLISHED_CALCITE_STAIRS, AHEAD, Half.TOP, x, 9, near);
        }
        stair(level, chunk, Blocks.POLISHED_CALCITE_STAIRS, AHEAD, Half.BOTTOM, MIDDLE, 10, near - 1);
        fill(level, chunk, Blocks.CONCRETE.pick(DyeColor.RED), MIDDLE - 1, 11, near, MIDDLE + 1, 11, far);
        fill(level, chunk, Blocks.WOOL.pick(DyeColor.RED), MIDDLE + 2, 10, far, MIDDLE + 2, 11, far);
        // A crack through the forehead.
        put(level, chunk, Blocks.CALCITE, MIDDLE + 1, 12, near);
        for (int x = MIDDLE - 1; x <= MIDDLE + 1; x++) {
            for (int z = near; z <= far; z++) {
                if (x != MIDDLE || z != near + 1) {
                    put(level, chunk, Blocks.GILDED_BLACKSTONE, x, 13, z);
                    if ((x + z) % 2 == (MIDDLE + near + 1) % 2 || x == MIDDLE) {
                        put(level, chunk, Blocks.POLISHED_BLACKSTONE_WALL, x, 14, z);
                    }
                }
            }
        }
        put(level, chunk, Blocks.POLISHED_BLACKSTONE_WALL, MIDDLE, 15, near);
    }

    /** What lies before the door: a worn way, two bowls of fire and the stumps of a colonnade. */
    private void court(WorldGenLevel level, BoundingBox chunk) {
        for (int x = WEST - 2; x <= EAST + 2; x++) {
            for (int z = 0; z < FRONT - 1; z++) {
                int aside = Math.abs(x - MIDDLE);
                if (z < FRONT - 2 || aside > 3) {
                    if (aside <= 2 || chance(x, 0, z, 10) < 11 - aside) {
                        ground(level, chunk, x, z);
                        if (aside < 5 && chance(x, 1, z, 3) == 0) {
                            put(level, chunk, chance(x, 2, z, 2) == 0 ? Blocks.BLACKSTONE : Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, x, -1, z);
                        }
                    }
                }
            }
        }
        for (int side : new int[] {-1, 1}) {
            int bowl = MIDDLE + 5 * side;
            pillar(level, chunk, bowl, 2, 2);
            put(level, chunk, Blocks.CAMPFIRE, bowl, 2, 2);
            pillar(level, chunk, MIDDLE + 9 * side, 1, side < 0 ? 4 : 1);
            pillar(level, chunk, MIDDLE + 9 * side, 4, side < 0 ? 2 : 3);
        }
        // The rest of one of them lies where it fell.
        BlockState fallen = Blocks.POLISHED_BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        generateBox(level, chunk, MIDDLE + 6, 0, 0, MIDDLE + 8, 0, 0, fallen, fallen, false);
    }

    private void pillar(WorldGenLevel level, BoundingBox chunk, int x, int z, int height) {
        put(level, chunk, Blocks.CHISELED_POLISHED_BLACKSTONE, x, 0, z);
        if (height > 1) {
            fill(level, chunk, Blocks.POLISHED_BASALT, x, 1, z, x, height - 1, z);
        }
        fillColumnDown(level, Blocks.BLACKSTONE.defaultBlockState(), x, -1, z, chunk);
    }

    private void inside(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        // The floor, darker in the aisles, with a worn red carpet up to the cage.
        fill(level, chunk, Blocks.POLISHED_DEEPSLATE, PILLARS_WEST + 1, 0, FRONT + 1, PILLARS_EAST - 1, 0, REAR - 1);
        for (int z = FRONT + 1; z <= 22; z++) {
            for (int x = MIDDLE - 1; x <= MIDDLE + 1; x++) {
                if (chance(x, 1, z, 7) > 0) {
                    put(level, chunk, Blocks.CARPET.pick(DyeColor.RED), x, 1, z);
                }
            }
        }
        for (int z : BAYS) {
            for (int side : new int[] {-1, 1}) {
                int pillar = MIDDLE + 6 * side;
                Direction in = side < 0 ? Direction.EAST : Direction.WEST;
                if (z == 9 || z == 17) {
                    placeBlock(level, Blocks.WALL_BANNER.pick(DyeColor.RED).defaultBlockState().setValue(WallBannerBlock.FACING, in), pillar - side, 9, z, chunk);
                }
                placeBlock(level, Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.FACING, in), pillar - side, 3, z, chunk);
                placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), pillar + 2 * side, LOW, z, chunk);
            }
            int length = z % 8 == 1 ? 3 : 2;
            fill(level, chunk, Blocks.IRON_CHAIN, MIDDLE, HIGH - length, z, MIDDLE, HIGH - 1, z);
            placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), MIDDLE, HIGH - length - 1, z, chunk);
        }
        // All the keys he has ever had, along both outer walls.
        for (int x : new int[] {WEST + 1, EAST - 1}) {
            Direction in = x < MIDDLE ? Direction.EAST : Direction.WEST;
            for (int z = FRONT + 2; z < REAR - 3; z++) {
                boolean isSlit = z % 4 == 1;
                for (int y = 2; y <= 4; y++) {
                    if (!isSlit && chance(x, y, z, 3) > 0) {
                        placeBlock(level, Blocks.TRIPWIRE_HOOK.defaultBlockState().setValue(TripWireHookBlock.FACING, in), x, y, z, chunk);
                    }
                }
            }
        }
        // In the corners beside the cage: what he keeps, and what he has taken from others.
        loot(level, chunk, random, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, BACK), LOOT, WEST + 2, 1, REAR - 1);
        put(level, chunk, Blocks.ANVIL, EAST - 2, 1, REAR - 1);
        put(level, chunk, Blocks.SMITHING_TABLE, EAST - 1, 1, REAR - 1);
        put(level, chunk, Blocks.CAULDRON, EAST - 1, 1, REAR - 2);
        put(level, chunk, Blocks.DECORATED_POT, WEST + 1, 1, REAR - 1);
        put(level, chunk, Blocks.DECORATED_POT, WEST + 1, 1, REAR - 2);
    }

    /** On a step, with bars as thick as they come and light from both sides. */
    private void cage(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        int x = CAGE.getX();
        int z = CAGE.getZ();
        fill(level, chunk, Blocks.POLISHED_BLACKSTONE, x - 3, 1, z - 2, x + 3, 1, z + 2);
        for (int across = x - 3; across <= x + 3; across++) {
            stair(level, chunk, Blocks.POLISHED_BLACKSTONE_STAIRS, AHEAD, Half.BOTTOM, across, 1, z - 3);
        }
        fill(level, chunk, Blocks.IRON_BARS, x - 2, 2, z - 2, x + 2, 4, z + 2);
        generateAirBox(level, chunk, x - 1, 2, z - 1, x + 1, 4, z + 1);
        for (int side : new int[] {-2, 2}) {
            for (int end : new int[] {-2, 2}) {
                fill(level, chunk, Blocks.CHISELED_POLISHED_BLACKSTONE, x + side, 2, z + end, x + side, 4, z + end);
                put(level, chunk, Blocks.POLISHED_BLACKSTONE_WALL, x + side, 6, z + end);
            }
            fill(level, chunk, Blocks.SHROOMLIGHT, x + side * 3 / 2, 2, z + 2, x + side * 3 / 2, 3, z + 2);
            fill(level, chunk, Blocks.STAINED_GLASS.pick(DyeColor.RED), x + side * 3 / 2, 2, z + 1, x + side * 3 / 2, 3, z + 1);
        }
        fill(level, chunk, Blocks.POLISHED_BLACKSTONE_BRICKS, x - 2, 5, z - 2, x + 2, 5, z + 2);
        fill(level, chunk, Blocks.IRON_CHAIN, x, 6, z, x, HIGH + 5, z);
        BlockState door = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, AHEAD);
        placeBlock(level, door, x, 2, z - 2, chunk);
        placeBlock(level, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), x, 3, z - 2, chunk);
        BlockPos middle = world(x, 2, z);
        if (chunk.isInside(middle)) {
            BeastType<?> type = CampPiece.captive(level.getBiome(middle), random);
            settle(level, chunk, type.entity(), Math.clamp(BeastEntity.wildLevel(level, middle), 3, 4), x, 2, z, captive -> {
                captive.setRare(true);
                captive.lockIn(middle);
            });
        }
    }
}
