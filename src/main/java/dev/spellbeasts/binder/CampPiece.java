package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.bookwild.Finds;
import dev.spellbeasts.places.PlacePiece;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * A Binders' camp: tents, a campfire, a barrel, a rack of chains, and a cage with a beast in it. A red flag, or the red roof of
 * its look-out, shows above the trees. A Catcher and a Guard live there, from level II on with a Scribe.
 *
 * <p>Coordinates are those of the piece before it is turned: the tents stand at its low z side and look to the fire, the
 * cage and the barrel are on the other side. What stands beside the first tent depends on the look.
 */
public final class CampPiece extends PlacePiece {
    private static final int HEIGHT = 11;
    /** Two tents, and in place of one of them a look-out or the Scribe's desk, or a yard to practise in. */
    private static final int LOOK_OUT = 1;
    private static final int DESK = 2;
    private static final int YARD = 3;
    private static final List<DyeColor> TENTS = List.of(DyeColor.GRAY, DyeColor.BROWN, DyeColor.LIGHT_GRAY, DyeColor.BLACK);
    private static final ResourceKey<LootTable> BARREL_LOOT =
            ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id("chests/binder_camp"));

    private static final BlockPos FIRE = new BlockPos(7, 0, 6);
    private static final BlockPos BARREL = new BlockPos(8, 0, 9);
    private static final BlockPos CAGE = new BlockPos(2, 0, 10);
    /** How far the Binders walk from the fire. */
    private static final int STAY_WITHIN = 14;

    public CampPiece(BlockPos corner, Direction facing, int look) {
        super(BinderModule.CAMP_PIECE, corner, HEIGHT, facing, look);
    }

    CampPiece(CompoundTag tag) {
        super(BinderModule.CAMP_PIECE, tag);
    }

    @Override
    protected void build(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        generateAirBox(level, chunk, 0, 0, 0, SIZE - 1, HEIGHT - 1, SIZE - 1);
        if (look == DESK) {
            desk(level, chunk);
        } else {
            tent(level, chunk, 0);
        }
        if (look == LOOK_OUT) {
            lookOut(level, chunk);
        } else {
            tent(level, chunk, 8);
            flag(level, chunk, 6, 8, 1);
        }
        if (look == YARD) {
            yard(level, chunk);
        }
        palisade(level, chunk);
        cage(level, chunk);
        fire(level, chunk);
        stores(level, chunk, random);
        ground(level, chunk, random);
        people(level, chunk, random);
    }

    // Blocks

    /** Pointed stakes at the back and along one side, with gaps where they got bored. */
    private void palisade(WorldGenLevel level, BoundingBox chunk) {
        for (int x = 5; x <= 7; x++) {
            stake(level, chunk, x, 0);
        }
        for (int z = 5; z <= 10; z++) {
            if (z != 8 && look != YARD) {
                stake(level, chunk, 12, z);
            }
            if (z < 8 && look != YARD) {
                stake(level, chunk, 0, z);
            }
        }
    }

    /** Every second one is a trunk, and there are only poles between them, so that it doesn't look like a wall. */
    private void stake(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        int top = chance(x, 0, z, 2);
        if ((x + z) % 2 == 0) {
            fill(level, chunk, Blocks.SPRUCE_LOG, x, 0, z, x, top, z);
            put(level, chunk, Blocks.SPRUCE_FENCE, x, top + 1, z);
        } else {
            fill(level, chunk, Blocks.SPRUCE_FENCE, x, 0, z, x, 1 - top, z);
        }
    }

    /** A mast with the Binders' red on it, up to this height. */
    private void flag(WorldGenLevel level, BoundingBox chunk, int x, int top, int z) {
        fill(level, chunk, Blocks.STRIPPED_SPRUCE_LOG, x, 0, z, x, 3, z);
        fill(level, chunk, Blocks.SPRUCE_FENCE, x, 4, z, x, top, z);
        fill(level, chunk, Blocks.WOOL.pick(DyeColor.RED), x + 1, top - 1, z, x + 3, top, z);
        // Frayed by the wind.
        put(level, chunk, Blocks.WOOL_SLAB.pick(DyeColor.RED), x + 4, top - 1, z);
    }

    /** A platform on posts in place of the second tent, with a lamp under its roof that can be seen at night. */
    private void lookOut(WorldGenLevel level, BoundingBox chunk) {
        for (int x : new int[] {9, 12}) {
            for (int z : new int[] {0, 3}) {
                fill(level, chunk, Blocks.STRIPPED_SPRUCE_LOG, x, 0, z, x, 4, z);
                fill(level, chunk, Blocks.SPRUCE_FENCE, x, 6, z, x, 8, z);
            }
        }
        fill(level, chunk, Blocks.SPRUCE_PLANKS, 9, 5, 0, 12, 5, 3);
        for (int i = 1; i <= 2; i++) {
            put(level, chunk, Blocks.SPRUCE_FENCE, 9 + i, 6, 0);
            put(level, chunk, Blocks.SPRUCE_FENCE, 9, 6, i);
            put(level, chunk, Blocks.SPRUCE_FENCE, 12, 6, i);
        }
        put(level, chunk, Blocks.SPRUCE_FENCE, 11, 6, 3);
        for (int x = 8; x < SIZE; x++) {
            boolean isRim = x == 8 || x == SIZE - 1;
            fill(level, chunk, Blocks.WOOL_SLAB.pick(isRim ? DyeColor.RED : TENTS.get(look)), x, 9, 0, x, 9, 4);
        }
        placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 11, 8, 1, chunk);
        fill(level, chunk, Blocks.WOOL_SLAB.pick(DyeColor.RED), 8, 9, 4, SIZE - 1, 9, 4);
        fill(level, chunk, Blocks.STRIPPED_SPRUCE_LOG, 10, 0, 3, 10, 4, 3);
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, AHEAD);
        generateBox(level, chunk, 10, 0, 4, 10, 5, 4, ladder, ladder, false);
    }

    /** Where the Scribe works, under an awning in place of the first tent. His book says where the Binders come from. */
    private void desk(WorldGenLevel level, BoundingBox chunk) {
        for (int x : new int[] {0, 4}) {
            fill(level, chunk, Blocks.SPRUCE_FENCE, x, 0, 0, x, 2, 0);
            fill(level, chunk, Blocks.SPRUCE_FENCE, x, 0, 3, x, 2, 3);
        }
        for (int x = 0; x <= 4; x++) {
            fill(level, chunk, Blocks.WOOL_SLAB.pick(x % 2 == 0 ? DyeColor.RED : TENTS.get(look)), x, 3, 0, x, 3, 3);
        }
        fill(level, chunk, Blocks.BOOKSHELF, 1, 0, 0, 3, 0, 0);
        put(level, chunk, Blocks.BOOKSHELF, 1, 1, 0);
        placeBlock(level, Finds.candles(3), 3, 1, 0, chunk);
        put(level, chunk, Blocks.CARTOGRAPHY_TABLE, 1, 0, 1);
        BlockPos book = world(3, 0, 2);
        if (chunk.isInside(book)) {
            Finds.lectern(level, book, getOrientation(), Component.translatable("book.spellbeasts.binders_ledger.title"),
                    Component.translatable("book.spellbeasts.binders_ledger.text"));
        }
    }

    /** Straw figures to hit and shoot at, and a stone to sharpen things on. */
    private void yard(WorldGenLevel level, BoundingBox chunk) {
        for (int z : new int[] {5, 7}) {
            put(level, chunk, Blocks.SPRUCE_FENCE, 0, 0, z);
            put(level, chunk, z == 5 ? Blocks.TARGET : Blocks.HAY_BLOCK, 0, 1, z);
        }
        put(level, chunk, Blocks.CARVED_PUMPKIN, 0, 2, 7);
        put(level, chunk, Blocks.SMITHING_TABLE, 12, 0, 5);
        put(level, chunk, Blocks.ANVIL, 12, 0, 7);
    }

    /** Five wide and four deep, of plain wool with the Binders' red at the front and along the top. */
    private void tent(WorldGenLevel level, BoundingBox chunk, int x) {
        for (int z = 0; z < 4; z++) {
            DyeColor color = z == 3 ? DyeColor.RED : TENTS.get(look);
            BlockState left = Blocks.WOOL_STAIRS.pick(color).defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
            BlockState right = left.setValue(StairBlock.FACING, Direction.WEST);
            placeBlock(level, left, x, 0, z, chunk);
            placeBlock(level, left, x + 1, 1, z, chunk);
            placeBlock(level, right, x + 3, 1, z, chunk);
            placeBlock(level, right, x + 4, 0, z, chunk);
            put(level, chunk, Blocks.WOOL_SLAB.pick(DyeColor.RED), x + 2, 2, z);
        }
        Block back = Blocks.WOOL.pick(TENTS.get(look));
        generateBox(level, chunk, x + 1, 0, 0, x + 3, 0, 0, back.defaultBlockState(), back.defaultBlockState(), false);
        put(level, chunk, back, x + 2, 1, 0);
        // One sleeps with the head at the back of the tent.
        BlockState bed = Blocks.STRAW_BED.defaultBlockState().setValue(BedBlock.FACING, BACK);
        placeBlock(level, bed.setValue(BedBlock.PART, BedPart.FOOT), x + 2, 0, 2, chunk);
        placeBlock(level, bed.setValue(BedBlock.PART, BedPart.HEAD), x + 2, 0, 1, chunk);
        // What he owns.
        put(level, chunk, Blocks.DECORATED_POT, x + 1, 0, 1);
        put(level, chunk, Blocks.CARPET.pick(DyeColor.RED), x + 1, 0, 2);
        put(level, chunk, Blocks.LANTERN, x + 3, 0, 1);
        put(level, chunk, Blocks.CARPET.pick(DyeColor.RED), x + 3, 0, 2);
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
        // A low roof with a rim, and a lamp beside the door to watch it by.
        generateBox(level, chunk, west + 1, 4, north + 1, west + 3, 4, north + 3, Blocks.SPRUCE_SLAB.defaultBlockState(), Blocks.SPRUCE_SLAB.defaultBlockState(), false);
        for (int x : new int[] {west, west + 4}) {
            put(level, chunk, Blocks.SPRUCE_FENCE, x, 4, north);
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
        // A pot over the fire, which stays open to the sides.
        for (int z : new int[] {FIRE.getZ() - 1, FIRE.getZ() + 1}) {
            fill(level, chunk, Blocks.SPRUCE_FENCE, FIRE.getX(), 0, z, FIRE.getX(), 2, z);
        }
        BlockState beam = log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        generateBox(level, chunk, FIRE.getX(), 3, FIRE.getZ() - 1, FIRE.getX(), 3, FIRE.getZ() + 1, beam, beam, false);
        put(level, chunk, Blocks.IRON_CHAIN, FIRE.getX(), 2, FIRE.getZ());
        put(level, chunk, Blocks.CAULDRON, FIRE.getX(), 1, FIRE.getZ());
    }

    private void stores(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        loot(level, chunk, random, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), BARREL_LOOT, BARREL.getX(), 0, BARREL.getZ());
        // Bins and sacks behind the rack, and a table with tools. No second barrel, because one would expect something in it.
        for (int x = 7; x < SIZE; x++) {
            int kind = chance(x, 0, 12, 4);
            put(level, chunk, kind == 0 ? Blocks.HAY_BLOCK : kind == 1 ? Blocks.COMPOSTER : kind == 2 ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.AIR, x, 0, 12);
        }
        put(level, chunk, Blocks.STRIPPED_SPRUCE_LOG, 12, 0, 12);
        put(level, chunk, Blocks.HAY_BLOCK, 12, 1, 12);
        placeBlock(level, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP), 11, 0, 8, chunk);
        put(level, chunk, Blocks.FLOWER_POT, 11, 1, 8);
        put(level, chunk, Blocks.STONECUTTER, 11, 0, 9);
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

    private void people(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        int beastLevel = Math.min(3, BeastEntity.wildLevel(level, world(FIRE)));
        binder(level, chunk, BinderModule.CATCHER, 6, 7, beastLevel);
        binder(level, chunk, BinderModule.GUARD, 6, 10, beastLevel);
        if (beastLevel >= 2) {
            binder(level, chunk, BinderModule.SCRIBE, 10, 7, beastLevel);
        }
        settle(level, chunk, captive(level, random).entity(), beastLevel, CAGE.getX(), 0, CAGE.getZ(), captive -> captive.shutIn(world(CAGE)));
    }

    private void binder(WorldGenLevel level, BoundingBox chunk, EntityType<? extends Binder> type, int x, int z, int beastLevel) {
        settle(level, chunk, type, beastLevel, x, 0, z, binder -> binder.setHomeTo(world(FIRE), STAY_WITHIN));
    }

    /** A beast that lives around here, or if there is none, any that could walk in from somewhere. */
    private BeastType<?> captive(WorldGenLevel level, RandomSource random) {
        List<BeastType<?>> local = BeastTypes.onLandIn(level.getBiome(world(CAGE)));
        List<BeastType<?>> choice = !local.isEmpty() ? local
                : BeastTypes.all().stream().filter(type -> type.spawns() != null && !type.curse()).toList();
        return choice.get(random.nextInt(choice.size()));
    }

    private BlockPos world(BlockPos pos) {
        return world(pos.getX(), pos.getY(), pos.getZ());
    }
}