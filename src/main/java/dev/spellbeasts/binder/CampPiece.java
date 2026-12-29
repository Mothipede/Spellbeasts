package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.Fighter;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * A Binders' camp: two tents, a campfire, a barrel, a rack of chains, and a cage with a beast in it. A Catcher and a Guard
 * live there, from level II on with a Scribe.
 *
 * <p>Coordinates are those of the piece before it is turned: the tents stand at its low z side and look to the fire, the
 * cage and the barrel are on the other side. Height 0 is the first block above the ground.
 */
public final class CampPiece extends StructurePiece {
    static final int SIZE = 13;
    private static final int HEIGHT = 5;
    private static final ResourceKey<LootTable> BARREL_LOOT =
            ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id("chests/binder_camp"));

    private static final BlockPos FIRE = new BlockPos(7, 0, 6);
    private static final BlockPos BARREL = new BlockPos(8, 0, 9);
    private static final BlockPos CAGE = new BlockPos(2, 0, 10);
    /** How far the Binders walk from the fire. */
    private static final int STAY_WITHIN = 14;
    /** If the ground is further down than this anywhere, it is no slope but a ravine. */
    private static final int DEEPEST = 6;

    CampPiece(int west, int floor, int north, Direction facing) {
        super(BinderModule.CAMP_PIECE, 0, makeBoundingBox(west, floor, north, facing, SIZE, HEIGHT, SIZE));
        setOrientation(facing);
    }

    CampPiece(CompoundTag tag) {
        super(BinderModule.CAMP_PIECE, tag);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
    }

    /** Called once, because the camp lies in a single chunk. */
    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunk, ChunkPos chunkPos, BlockPos reference) {
        if (isOverARavine(level, chunk)) {
            return;
        }
        generateAirBox(level, chunk, 0, 0, 0, SIZE - 1, HEIGHT - 1, SIZE - 1);
        tent(level, chunk, 0);
        tent(level, chunk, 8);
        cage(level, chunk);
        fire(level, chunk);
        stores(level, chunk, random);
        ground(level, chunk, random);
        people(level);
    }

    /** Ravines are cut into the land only after the place for the camp was chosen, so this can't be asked any earlier. */
    private boolean isOverARavine(WorldGenLevel level, BoundingBox chunk) {
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                int depth = 1;
                while (depth <= DEEPEST && isReplaceableByStructures(getBlock(level, x, -depth, z, chunk))) {
                    depth++;
                }
                if (depth > DEEPEST) {
                    return true;
                }
            }
        }
        return false;
    }

    // Blocks

    private void put(WorldGenLevel level, BoundingBox chunk, Block block, int x, int y, int z) {
        placeBlock(level, block.defaultBlockState(), x, y, z, chunk);
    }

    /** Five wide and four deep, of coat-coloured wool with the Binders' red at the front and along the top. */
    private void tent(WorldGenLevel level, BoundingBox chunk, int x) {
        for (int z = 0; z < 4; z++) {
            DyeColor color = z == 3 ? DyeColor.RED : DyeColor.GRAY;
            BlockState left = Blocks.WOOL_STAIRS.pick(color).defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
            BlockState right = left.setValue(StairBlock.FACING, Direction.WEST);
            placeBlock(level, left, x, 0, z, chunk);
            placeBlock(level, left, x + 1, 1, z, chunk);
            placeBlock(level, right, x + 3, 1, z, chunk);
            placeBlock(level, right, x + 4, 0, z, chunk);
            put(level, chunk, Blocks.WOOL_SLAB.pick(DyeColor.RED), x + 2, 2, z);
        }
        Block back = Blocks.WOOL.pick(DyeColor.GRAY);
        generateBox(level, chunk, x + 1, 0, 0, x + 3, 0, 0, back.defaultBlockState(), back.defaultBlockState(), false);
        put(level, chunk, back, x + 2, 1, 0);
        BlockState bed = Blocks.STRAW_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        placeBlock(level, bed.setValue(BedBlock.PART, BedPart.FOOT), x + 2, 0, 2, chunk);
        placeBlock(level, bed.setValue(BedBlock.PART, BedPart.HEAD), x + 2, 0, 1, chunk);
    }

    private void cage(WorldGenLevel level, BoundingBox chunk) {
        BlockState post = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        BlockState bars = Blocks.IRON_BARS.defaultBlockState();
        BlockState planks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        int west = CAGE.getX() - 2;
        int north = CAGE.getZ() - 2;
        generateBox(level, chunk, west, 0, north, west + 4, 2, north + 4, bars, bars, false);
        generateAirBox(level, chunk, west + 1, 0, north + 1, west + 3, 2, north + 3);
        generateBox(level, chunk, west, 3, north, west + 4, 3, north + 4, planks, planks, false);
        for (int x = west; x <= west + 4; x += 4) {
            for (int z = north; z <= north + 4; z += 4) {
                generateBox(level, chunk, x, 0, z, x, 2, z, post, post, false);
            }
        }
        BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        placeBlock(level, door, CAGE.getX(), 0, north, chunk);
        placeBlock(level, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), CAGE.getX(), 1, north, chunk);
    }

    private void fire(WorldGenLevel level, BoundingBox chunk) {
        put(level, chunk, Blocks.CAMPFIRE, FIRE.getX(), 0, FIRE.getZ());
        BlockState log = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        BlockState lying = log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        generateBox(level, chunk, 6, 0, 4, 7, 0, 4, lying, lying, false);
        placeBlock(level, log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z), 9, 0, 6, chunk);
    }

    private void stores(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        placeBlock(level, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), BARREL.getX(), 0, BARREL.getZ(), chunk);
        RandomizableContainer.setBlockEntityLootTable(level, random, world(BARREL), BARREL_LOOT);
        // The rack: two posts and a beam, with chains and a lantern hanging from it.
        for (int x : new int[] {8, 12}) {
            generateBox(level, chunk, x, 0, 11, x, 1, 11, Blocks.SPRUCE_FENCE.defaultBlockState(), Blocks.SPRUCE_FENCE.defaultBlockState(), false);
        }
        BlockState beam = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        generateBox(level, chunk, 8, 2, 11, 12, 2, 11, beam, beam, false);
        put(level, chunk, Blocks.IRON_CHAIN, 9, 1, 11);
        put(level, chunk, Blocks.IRON_CHAIN, 11, 1, 11);
        placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 10, 1, 11, chunk);
    }

    /** Trodden earth that frays out at the edges, on solid ground. */
    private void ground(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                boolean isEdge = x == 0 || z == 0 || x == SIZE - 1 || z == SIZE - 1;
                boolean isCovered = getBlock(level, x, 0, z, chunk).isSolid();
                BlockState below = getBlock(level, x, -1, z, chunk);
                boolean isFirm = below.isSolid();
                if (Math.abs(x - CAGE.getX()) <= 1 && Math.abs(z - CAGE.getZ()) <= 1) {
                    put(level, chunk, Blocks.SPRUCE_PLANKS, x, -1, z);
                } else if (x == BARREL.getX() && z == BARREL.getZ()) {
                    // So that nobody quickly digs his way to it from below, where the Binders don't see him.
                    put(level, chunk, Blocks.COBBLED_DEEPSLATE, x, -1, z);
                } else if (!isFirm || !isEdge || random.nextBoolean()) {
                    // A path under a block would turn into dirt. No kind of dirt, because the trees come after the camp.
                    put(level, chunk, isCovered || random.nextInt(4) == 0 ? Blocks.PACKED_MUD : Blocks.DIRT_PATH, x, -1, z);
                }
                fillColumnDown(level, Blocks.DIRT.defaultBlockState(), x, -2, z, chunk);
            }
        }
    }

    // Creatures

    private void people(WorldGenLevel level) {
        int beastLevel = Math.min(3, BeastEntity.wildLevel(level, world(FIRE)));
        settle(level, BinderModule.CATCHER, new BlockPos(6, 0, 7), beastLevel);
        settle(level, BinderModule.GUARD, new BlockPos(6, 0, 10), beastLevel);
        if (beastLevel >= 2) {
            settle(level, BinderModule.SCRIBE, new BlockPos(10, 0, 7), beastLevel);
        }
        place(level, captive(level).entity(), CAGE, beastLevel, captive -> captive.shutIn(world(CAGE)));
    }

    private void settle(WorldGenLevel level, EntityType<? extends Binder> type, BlockPos at, int beastLevel) {
        place(level, type, at, beastLevel, binder -> {
            binder.setPersistenceRequired();
            binder.setHomeTo(world(FIRE), STAY_WITHIN);
        });
    }

    /**
     * Puts one creature into the world.
     *
     * @param prepare everything else that has to be set. A world that is being made saves a creature the moment it is added,
     *                so whatever is set later is lost
     */
    private <T extends Fighter> void place(WorldGenLevel level, EntityType<T> type, BlockPos at, int beastLevel, Consumer<T> prepare) {
        T mob = type.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (mob != null) {
            BlockPos pos = world(at);
            mob.setBeastLevel(beastLevel);
            mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextInt(360), 0);
            // Like packmates, so that a beast in a cage brings no pack.
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.REINFORCEMENT, null);
            prepare.accept(mob);
            level.addFreshEntityWithPassengers(mob);
        }
    }

    /** A beast that lives around here, or if there is none, any that could walk in from somewhere. */
    private BeastType<?> captive(WorldGenLevel level) {
        List<BeastType<?>> all = BeastTypes.all().stream().filter(type -> type.spawns() != null && !type.curse()).toList();
        Holder<Biome> biome = level.getBiome(world(CAGE));
        List<BeastType<?>> local = all.stream().filter(type -> biome.is(type.biomes()) && !type.underground()).toList();
        List<BeastType<?>> choice = local.isEmpty() ? all : local;
        return choice.get(level.getRandom().nextInt(choice.size()));
    }

    /** From the coordinates of the piece to those of the world. */
    private BlockPos world(BlockPos pos) {
        return getWorldPos(pos.getX(), pos.getY(), pos.getZ()).immutable();
    }
}
