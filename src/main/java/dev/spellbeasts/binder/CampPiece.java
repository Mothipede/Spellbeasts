package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.bookwild.Finds;
import dev.spellbeasts.config.SpellbeastsConfig;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * A Binders' camp behind a palisade of sharpened logs: a watchtower on crossed beams with their red flag, tents, chains and
 * hooks, a fire with seats, and a cage on a cart. In some camps a rare beast sits in it.
 *
 * <p>Round the fire in the middle there are four yards. What stands in which of them is what makes the layouts different.
 * Everything in the two front yards looks towards the fire, away from the gate.
 */
public final class CampPiece extends SitePiece {
    static final int SIZE = 25;
    public static final int LOOKS = 4;
    /** Of how many camps one has a beast in its cage. */
    static final int CAPTIVE_ONE_IN = 3;
    private static final int HEIGHT = 17;
    private static final int LAST = SIZE - 1;
    private static final int MIDDLE = SIZE / 2;
    /** A yard is this long and wide. The first begins at {@link #NEAR}, the second at {@link #FAR}, both ways. */
    private static final int YARD = 7;
    private static final int NEAR = 3;
    private static final int FAR = 15;
    /** How far the Binders walk from the fire. */
    private static final int STAY_WITHIN = 18;
    private static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id("chests/binder_camp"));

    /** What can stand in a yard. */
    private enum Part { TENT, TOWER, CART, DESK, HOOKS }

    /** The yards of each layout: front left, front right, back left, back right. */
    private static final Part[][] LAYOUTS = {
            {Part.TENT, Part.TOWER, Part.CART, Part.TENT},
            {Part.CART, Part.DESK, Part.TOWER, Part.TENT},
            {Part.TOWER, Part.TENT, Part.HOOKS, Part.CART},
            {Part.HOOKS, Part.CART, Part.TENT, Part.TOWER}};
    private static final List<BeastGroup> LAND = List.of(BeastGroup.PLAINS, BeastGroup.FOREST, BeastGroup.SWAMP, BeastGroup.SNOW,
            BeastGroup.MOUNTAIN, BeastGroup.DESERT, BeastGroup.JUNGLE);
    private static final List<DyeColor> TENTS = List.of(DyeColor.GRAY, DyeColor.BROWN, DyeColor.LIGHT_GRAY, DyeColor.BLACK);

    /** Whether a rare beast sits in the cage. Otherwise it stands open. */
    private final boolean hasCaptive;

    public CampPiece(BlockPos corner, Direction ahead, int look, boolean hasCaptive) {
        super(BinderModule.CAMP_PIECE, corner, SIZE, HEIGHT, ahead, look);
        this.hasCaptive = hasCaptive;
    }

    CampPiece(CompoundTag tag) {
        super(BinderModule.CAMP_PIECE, tag);
        hasCaptive = tag.getBooleanOr("Captive", false);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putBoolean("Captive", hasCaptive);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunk, ChunkPos chunkPos, BlockPos reference) {
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                if (toEdge(x, z) >= 0) {
                    generateAirBox(level, chunk, x, 0, z, x, HEIGHT - 1, z);
                }
            }
        }
        palisade(level, chunk);
        gate(level, chunk);
        fire(level, chunk);
        stores(level, chunk, random);
        for (int yard = 0; yard < 4; yard++) {
            int x = yard % 2 == 0 ? NEAR : FAR;
            int z = yard < 2 ? NEAR : FAR;
            // Turned round in front, so that its near side is the one at the fire.
            Yard at = new Yard(level, chunk, x, z, yard < 2);
            switch (LAYOUTS[look % LOOKS][yard]) {
                case TENT -> tent(at);
                case TOWER -> tower(at);
                case CART -> cart(at, random);
                case DESK -> desk(at);
                case HOOKS -> hooks(at);
            }
        }
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                int toEdge = toEdge(x, z);
                // Outside the palisade it frays out.
                if (toEdge >= 1 || toEdge == 0 && chance(x, 0, z, 2) == 0 || z == 0 && Math.abs(x - MIDDLE) < 3) {
                    ground(level, chunk, x, z);
                }
            }
        }
        people(level, chunk);
    }

    /** How far inside the outer edge this is, whose corners are cut. The palisade stands at 1. */
    private static int toEdge(int x, int z) {
        int across = Math.min(x, LAST - x);
        int along = Math.min(z, LAST - z);
        return Math.min(Math.min(across, along), across + along - 3);
    }

    // The yards

    /** One of the four yards. Its z runs away from the fire, whichever side of it the yard is on. */
    private final class Yard {
        private final WorldGenLevel level;
        private final BoundingBox chunk;
        private final int x;
        private final int z;
        private final boolean isTurned;

        private Yard(WorldGenLevel level, BoundingBox chunk, int x, int z, boolean isTurned) {
            this.level = level;
            this.chunk = chunk;
            this.x = x;
            this.z = z;
            this.isTurned = isTurned;
        }

        private int z(int along) {
            return z + (isTurned ? YARD - 1 - along : along);
        }

        /** Away from the fire. */
        private Direction away() {
            return isTurned ? BACK : AHEAD;
        }

        private void put(BlockState state, int across, int y, int along) {
            placeBlock(level, state, x + across, y, z(along), chunk);
        }

        private void put(Block block, int across, int y, int along) {
            put(block.defaultBlockState(), across, y, along);
        }

        private void fill(Block block, int x0, int y0, int z0, int x1, int y1, int z1) {
            for (int across = x0; across <= x1; across++) {
                for (int y = y0; y <= y1; y++) {
                    for (int along = z0; along <= z1; along++) {
                        put(block, across, y, along);
                    }
                }
            }
        }

        private void stair(Block stairs, Direction high, Half half, int across, int y, int along) {
            CampPiece.this.stair(level, chunk, stairs, high, half, x + across, y, z(along));
        }

        private BlockPos world(int across, int y, int along) {
            return CampPiece.this.world(x + across, y, z(along));
        }
    }

    /** Seven wide, with room for two. Mended with other cloth here and there, and with the Binders' red at the front. */
    private void tent(Yard at) {
        DyeColor main = TENTS.get(look % LOOKS);
        for (int along = 0; along < 6; along++) {
            for (int step = 0; step < 3; step++) {
                boolean isPatch = chance(at.x + step, step, at.z(along), 7) == 0;
                DyeColor color = along == 0 ? DyeColor.RED : isPatch ? DyeColor.BROWN : main;
                at.stair(Blocks.WOOL_STAIRS.pick(color), Direction.EAST, Half.BOTTOM, step, step, along);
                at.stair(Blocks.WOOL_STAIRS.pick(color), Direction.WEST, Half.BOTTOM, 6 - step, step, along);
                if (step > 0) {
                    // Without these one could look through under the steps.
                    at.stair(Blocks.WOOL_STAIRS.pick(color), Direction.WEST, Half.TOP, step, step - 1, along);
                    at.stair(Blocks.WOOL_STAIRS.pick(color), Direction.EAST, Half.TOP, 6 - step, step - 1, along);
                }
            }
            at.put(Blocks.WOOL.pick(along == 0 ? DyeColor.RED : main), 3, 3, along);
            at.put(Blocks.WOOL_SLAB.pick(DyeColor.RED), 3, 4, along);
        }
        at.fill(Blocks.WOOL.pick(main), 2, 0, 5, 4, 0, 5);
        at.fill(Blocks.WOOL.pick(main), 3, 1, 5, 3, 2, 5);
        // The poles stick out at both ends.
        at.put(Blocks.SPRUCE_FENCE, 3, 5, 0);
        at.put(Blocks.SPRUCE_FENCE, 3, 5, 5);
        BlockState bed = Blocks.STRAW_BED.defaultBlockState().setValue(BedBlock.FACING, at.away());
        for (int across : new int[] {2, 4}) {
            at.put(bed.setValue(BedBlock.PART, BedPart.FOOT), across, 0, 3);
            at.put(bed.setValue(BedBlock.PART, BedPart.HEAD), across, 0, 4);
        }
        at.fill(Blocks.CARPET.pick(DyeColor.RED), 3, 0, 1, 3, 0, 4);
        at.put(Blocks.DECORATED_POT, 2, 0, 2);
        at.put(Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 3, 2, 3);
    }

    /** Legs that stand apart, beams crossed between them, and a flag over the roof that shows above the trees. */
    private void tower(Yard at) {
        int floor = 7;
        for (int across : new int[] {0, 6}) {
            for (int along : new int[] {0, 6}) {
                int inX = across == 0 ? 1 : 5;
                int inZ = along == 0 ? 1 : 5;
                at.fill(Blocks.SPRUCE_LOG, across, 0, along, across, 2, along);
                at.fill(Blocks.SPRUCE_LOG, inX, 2, inZ, inX, floor - 1, inZ);
                at.fill(Blocks.STRIPPED_SPRUCE_LOG, inX, floor + 1, inZ, inX, floor + 3, inZ);
            }
        }
        for (int i = 0; i < 3; i++) {
            for (int side : new int[] {1, 5}) {
                for (int up : new int[] {i, 2 - i}) {
                    at.put(Blocks.STRIPPED_SPRUCE_LOG, 2 + i, 3 + up, side);
                    at.put(Blocks.STRIPPED_SPRUCE_LOG, side, 3 + up, 2 + i);
                }
            }
        }
        for (int across = 0; across < YARD; across++) {
            for (int along = 0; along < YARD; along++) {
                boolean isRim = across == 0 || across == 6 || along == 0 || along == 6;
                boolean isLadder = across == 3 && along == 0;
                if (!isRim) {
                    at.put(Blocks.SPRUCE_PLANKS, across, floor, along);
                } else if (!isLadder) {
                    at.put(Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP), across, floor, along);
                    at.put(Blocks.SPRUCE_FENCE, across, floor + 1, along);
                }
                // The roof, in three steps up to the middle.
                int step = Math.min(Math.min(across, 6 - across), Math.min(along, 6 - along));
                if (step < 3) {
                    at.put(Blocks.WOOL_SLAB.pick(step == 0 ? DyeColor.RED : TENTS.get(look % LOOKS)).defaultBlockState()
                            .setValue(SlabBlock.TYPE, step % 2 == 0 ? SlabType.BOTTOM : SlabType.TOP), across, floor + 4 + step / 2, along);
                }
            }
        }
        at.fill(Blocks.STRIPPED_SPRUCE_LOG, 3, floor + 5, 3, 3, floor + 7, 3);
        at.put(Blocks.SPRUCE_FENCE, 3, floor + 8, 3);
        at.fill(Blocks.WOOL.pick(DyeColor.RED), 4, floor + 7, 3, 6, floor + 8, 3);
        at.put(Blocks.WOOL_SLAB.pick(DyeColor.RED), 7, floor + 7, 3);
        at.put(Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 2, floor + 4, 2);
        // The way up.
        at.fill(Blocks.STRIPPED_SPRUCE_LOG, 3, 0, 1, 3, floor - 1, 1);
        for (int y = 0; y <= floor; y++) {
            at.put(Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, at.away().getOpposite()), 3, y, 0);
        }
        at.fill(Blocks.HAY_BLOCK, 2, 0, 5, 4, 0, 5);
        at.put(Blocks.FLETCHING_TABLE, 5, 0, 4);
        at.put(Blocks.TARGET, 3, 1, 5);
    }

    /** The cage stands on wheels, two steps up. */
    private void cart(Yard at, RandomSource random) {
        for (int across = 1; across <= 5; across++) {
            for (int along = 1; along <= 6; along++) {
                boolean isBeam = across == 1 || across == 5;
                BlockState floor = (isBeam ? Blocks.DARK_OAK_LOG : Blocks.SPRUCE_PLANKS).defaultBlockState();
                if (along > 1) {
                    at.put(isBeam ? floor.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z) : floor, across, 1, along);
                    at.put(Blocks.DARK_OAK_SLAB, across, 5, along);
                }
                boolean isPost = isBeam && (along == 2 || along == 6);
                if (along > 1 && (isBeam || along == 2 || along == 6)) {
                    at.fill(isPost ? Blocks.STRIPPED_DARK_OAK_LOG : Blocks.IRON_BARS, across, 2, along, across, 4, along);
                }
            }
        }
        // A ridge on the roof, with chains over its ends.
        at.fill(Blocks.DARK_OAK_PLANKS, 3, 5, 2, 3, 5, 6);
        for (int along : new int[] {2, 6}) {
            at.put(Blocks.SPRUCE_FENCE, 1, 6, along);
            at.put(Blocks.SPRUCE_FENCE, 5, 6, along);
        }
        for (int along : new int[] {2, 5}) {
            wheel(at, 0, along);
            wheel(at, 6, along);
        }
        // Steps up to the door, held up by a block below the upper one.
        at.stair(Blocks.SPRUCE_STAIRS, at.away(), Half.BOTTOM, 3, 0, 0);
        at.put(Blocks.SPRUCE_PLANKS, 3, 0, 1);
        at.stair(Blocks.SPRUCE_STAIRS, at.away(), Half.BOTTOM, 3, 1, 1);
        BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, at.away()).setValue(DoorBlock.OPEN, !hasCaptive);
        at.put(door, 3, 2, 2);
        at.put(door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3, 3, 2);
        if (!hasCaptive) {
            // It has been gone for a while, or hasn't been caught yet.
            at.put(Blocks.CARPET.pick(DyeColor.YELLOW), 2, 2, 5);
            at.put(Blocks.IRON_CHAIN, 4, 4, 5);
            at.put(Blocks.BONE_BLOCK, 4, 2, 5);
            return;
        }
        BlockPos middle = at.world(3, 2, 4);
        if (at.chunk.isInside(middle)) {
            BeastType<?> type = captive(at.level.getBiome(middle), random);
            settle(at.level, at.chunk, type.entity(), beastLevel(at.level), at.x + 3, 2, at.z(4), captive -> {
                captive.setRare(true);
                captive.shutIn(middle);
            });
        }
    }

    /** Three high and round, with the hub in the middle. */
    private void wheel(Yard at, int across, int middle) {
        for (int up = 0; up <= 2; up++) {
            at.put(up == 1 ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS, across, up, middle);
        }
        for (int side : new int[] {-1, 1}) {
            Direction in = side < 0 == !at.isTurned ? AHEAD : BACK;
            at.stair(Blocks.DARK_OAK_STAIRS, in, Half.TOP, across, 0, middle + side);
            at.stair(Blocks.DARK_OAK_STAIRS, in, Half.BOTTOM, across, 2, middle + side);
            at.put(Blocks.SPRUCE_PLANKS, across, 1, middle + side);
        }
    }

    /** Where the Scribe works, under an awning. His book says where the Binders come from. */
    private void desk(Yard at) {
        for (int across : new int[] {0, 6}) {
            at.fill(Blocks.STRIPPED_SPRUCE_LOG, across, 0, 5, across, 3, 5);
            at.fill(Blocks.SPRUCE_FENCE, across, 0, 1, across, 2, 1);
        }
        for (int across = 0; across < YARD; across++) {
            DyeColor stripe = across % 2 == 0 ? DyeColor.RED : TENTS.get(look % LOOKS);
            // It slopes down to the front.
            for (int along = 0; along <= 5; along++) {
                BlockState cloth = Blocks.WOOL_SLAB.pick(stripe).defaultBlockState();
                at.put(cloth.setValue(SlabBlock.TYPE, along % 4 < 2 ? SlabType.BOTTOM : SlabType.TOP), across, along < 4 ? 3 : 4, along);
            }
            // Slips of paper hang at the front.
            if (across % 2 == 1) {
                at.put(Blocks.IRON_CHAIN, across, 2, 0);
            }
        }
        at.fill(Blocks.BOOKSHELF, 1, 0, 5, 5, 0, 5);
        at.fill(Blocks.BOOKSHELF, 1, 1, 5, 2, 1, 5);
        at.put(Blocks.CHISELED_BOOKSHELF, 4, 1, 5);
        at.put(Finds.candles(3), 3, 1, 5);
        at.put(Blocks.CARTOGRAPHY_TABLE, 1, 0, 3);
        at.put(Blocks.LOOM, 5, 0, 4);
        at.fill(Blocks.CARPET.pick(DyeColor.RED), 2, 0, 2, 4, 0, 3);
        BlockPos book = at.world(3, 0, 4);
        if (at.chunk.isInside(book)) {
            Direction toFire = at.isTurned ? getOrientation() : getOrientation().getOpposite();
            // Only with the add-on is there more behind the page than a story.
            String text = SpellbeastsConfig.isExtended() ? "text" : "camp";
            Finds.lectern(at.level, book, toFire, Component.translatable("book.spellbeasts.binders_ledger.title"),
                    Component.translatable("book.spellbeasts.binders_ledger." + text));
        }
    }

    /** A frame with chains and hooks, an anvil for them, and a straw figure to throw at. */
    private void hooks(Yard at) {
        for (int along : new int[] {1, 5}) {
            for (int across : new int[] {0, 6}) {
                at.fill(Blocks.STRIPPED_SPRUCE_LOG, across, 0, along, across, 4, along);
                at.stair(Blocks.SPRUCE_STAIRS, across == 0 ? Direction.WEST : Direction.EAST, Half.TOP, across == 0 ? 1 : 5, 4, along);
            }
            for (int across = 0; across < YARD; across++) {
                at.put(Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), across, 5, along);
            }
        }
        // Chains of different lengths. At the end of some hangs a cage for something small.
        for (int across = 2; across <= 4; across++) {
            int length = across == 3 ? 3 : 2;
            at.fill(Blocks.IRON_CHAIN, across, 5 - length, 5, across, 4, 5);
            if (across != 2) {
                at.put(Blocks.IRON_BARS, across, 4 - length, 5);
            }
        }
        at.fill(Blocks.IRON_CHAIN, 3, 3, 1, 3, 4, 1);
        at.put(Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 3, 2, 1);
        at.put(Blocks.ANVIL, 1, 0, 3);
        at.put(Blocks.SMITHING_TABLE, 1, 0, 4);
        at.put(Blocks.CAULDRON, 0, 0, 3);
        at.put(Blocks.SPRUCE_FENCE, 5, 0, 3);
        at.put(Blocks.HAY_BLOCK, 5, 1, 3);
        at.put(Blocks.CARVED_PUMPKIN, 5, 2, 3);
        at.put(Blocks.TARGET, 6, 0, 3);
    }

    // Round about

    /** Sharpened logs of all heights. Here and there one has fallen out, and some stretches were never finished. */
    private void palisade(WorldGenLevel level, BoundingBox chunk) {
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                if (toEdge(x, z) != 1 || z == 1 && Math.abs(x - MIDDLE) <= 3) {
                    continue;
                }
                boolean isGap = chance(x / 4 * 4, 1, z / 4 * 4, 5) == 0;
                int top = isGap ? chance(x, 0, z, 3) - 1 : 2 + chance(x, 0, z, 3);
                if (top >= 0) {
                    Block log = chance(x, 2, z, 4) == 0 ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.SPRUCE_LOG;
                    fill(level, chunk, log, x, 0, z, x, top, z);
                    put(level, chunk, Blocks.SPRUCE_FENCE, x, top + 1, z);
                }
                fillColumnDown(level, Blocks.SPRUCE_LOG.defaultBlockState(), x, -1, z, chunk);
            }
        }
    }

    /** Two thick posts and a beam, with black banners and a chain. */
    private void gate(WorldGenLevel level, BoundingBox chunk) {
        for (int side : new int[] {-1, 1}) {
            int post = MIDDLE + 3 * side;
            fill(level, chunk, Blocks.DARK_OAK_LOG, post, 0, 1, post, 6, 1);
            put(level, chunk, Blocks.SPRUCE_FENCE, post, 7, 1);
            put(level, chunk, Blocks.SPRUCE_LOG, post, 0, 2);
            stair(level, chunk, Blocks.SPRUCE_STAIRS, BACK, Half.BOTTOM, post, 1, 2);
            stair(level, chunk, Blocks.DARK_OAK_STAIRS, side < 0 ? Direction.WEST : Direction.EAST, Half.TOP, post - side, 4, 1);
            placeBlock(level, Blocks.WALL_BANNER.pick(DyeColor.BLACK).defaultBlockState().setValue(WallBannerBlock.FACING, BACK), post, 4, 0, chunk);
            // A lamp on each side, inside, where it can't be seen from far away.
            placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), post - side, 3, 1, chunk);
        }
        BlockState beam = Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        generateBox(level, chunk, MIDDLE - 4, 5, 1, MIDDLE + 4, 5, 1, beam, beam, false);
        fill(level, chunk, Blocks.DARK_OAK_SLAB, MIDDLE - 2, 6, 1, MIDDLE + 2, 6, 1);
        put(level, chunk, Blocks.SKELETON_SKULL, MIDDLE, 7, 1);
        put(level, chunk, Blocks.DARK_OAK_PLANKS, MIDDLE, 6, 1);
        put(level, chunk, Blocks.IRON_CHAIN, MIDDLE, 4, 1);
        put(level, chunk, Blocks.IRON_BARS, MIDDLE, 3, 1);
    }

    private void fire(WorldGenLevel level, BoundingBox chunk) {
        for (int x = MIDDLE - 1; x <= MIDDLE + 1; x++) {
            for (int z = MIDDLE - 1; z <= MIDDLE + 1; z++) {
                if (x == MIDDLE && z == MIDDLE) {
                    put(level, chunk, Blocks.CAMPFIRE, x, 0, z);
                } else if (x != MIDDLE && z != MIDDLE) {
                    put(level, chunk, chance(x, 0, z, 2) == 0 ? Blocks.COBBLESTONE_SLAB : Blocks.ANDESITE_SLAB, x, 0, z);
                }
            }
        }
        // A pot over it.
        for (int side : new int[] {-1, 1}) {
            fill(level, chunk, Blocks.SPRUCE_FENCE, MIDDLE + side, 0, MIDDLE, MIDDLE + side, 2, MIDDLE);
        }
        BlockState beam = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        generateBox(level, chunk, MIDDLE - 1, 3, MIDDLE, MIDDLE + 1, 3, MIDDLE, beam.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X),
                beam.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), false);
        put(level, chunk, Blocks.CAULDRON, MIDDLE, 2, MIDDLE);
        // Seats.
        BlockState across = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        generateBox(level, chunk, MIDDLE - 1, 0, MIDDLE + 3, MIDDLE + 1, 0, MIDDLE + 3, across, across, false);
        stair(level, chunk, Blocks.SPRUCE_STAIRS, Direction.WEST, Half.BOTTOM, MIDDLE - 4, 0, MIDDLE);
        stair(level, chunk, Blocks.SPRUCE_STAIRS, Direction.EAST, Half.BOTTOM, MIDDLE + 4, 0, MIDDLE);
        // Crooked lamp posts on the way to the gate.
        fill(level, chunk, Blocks.SPRUCE_FENCE, MIDDLE - 2, 0, 7, MIDDLE - 2, 2, 7);
        fill(level, chunk, Blocks.SPRUCE_FENCE, MIDDLE - 2, 3, 7, MIDDLE - 1, 3, 7);
        placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), MIDDLE - 1, 2, 7, chunk);
    }

    /** At the back, where everyone can see who goes there: their barrel under a small roof, with wood and boxes round it. */
    private void stores(WorldGenLevel level, BoundingBox chunk, RandomSource random) {
        int z = LAST - 4;
        loot(level, chunk, random, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), LOOT, MIDDLE, 0, z);
        for (int side : new int[] {-2, 2}) {
            fill(level, chunk, Blocks.SPRUCE_FENCE, MIDDLE + side, 0, z + 1, MIDDLE + side, 2, z + 1);
            fill(level, chunk, Blocks.SPRUCE_FENCE, MIDDLE + side, 0, z - 1, MIDDLE + side, 1, z - 1);
        }
        for (int x = MIDDLE - 2; x <= MIDDLE + 2; x++) {
            placeBlock(level, Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM), x, 3, z + 1, chunk);
            placeBlock(level, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP), x, 2, z, chunk);
            placeBlock(level, Blocks.SPRUCE_SLAB.defaultBlockState(), x, 2, z - 1, chunk);
        }
        BlockState log = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        generateBox(level, chunk, MIDDLE + 1, 0, z, MIDDLE + 1, 1, z + 1, log, log, false);
        put(level, chunk, Blocks.COMPOSTER, MIDDLE - 1, 0, z);
        put(level, chunk, Blocks.HAY_BLOCK, MIDDLE - 1, 0, z + 1);
        put(level, chunk, Blocks.DECORATED_POT, MIDDLE - 1, 1, z + 1);
    }

    // Creatures

    private void people(WorldGenLevel level, BoundingBox chunk) {
        binder(level, chunk, BinderModule.CATCHER, MIDDLE - 2, MIDDLE - 2);
        binder(level, chunk, BinderModule.CATCHER, MIDDLE + 2, MIDDLE + 5);
        binder(level, chunk, BinderModule.GUARD, MIDDLE + 1, 5);
        binder(level, chunk, BinderModule.SCRIBE, MIDDLE - 2, MIDDLE + 4);
    }

    private void binder(WorldGenLevel level, BoundingBox chunk, EntityType<? extends Binder> type, int x, int z) {
        if (chunk.isInside(world(x, 0, z))) {
            settle(level, chunk, type, beastLevel(level), x, 0, z, binder -> binder.setHomeTo(world(MIDDLE, 0, MIDDLE), STAY_WITHIN));
        }
    }

    /** Not below II, because people come here with good gear. */
    private int beastLevel(WorldGenLevel level) {
        return Math.clamp(BeastEntity.wildLevel(level, world(MIDDLE, 0, MIDDLE)), 2, 3);
    }

    /** A beast whose lair could be around here, above the ground. None of the water, which would lie in its cage like a fish. */
    static BeastType<?> captive(Holder<Biome> biome, RandomSource random) {
        List<BeastType<?>> local = LAND.stream().filter(group -> biome.is(group.biomes()))
                .flatMap(group -> group.beastsIn(biome).stream()).toList();
        List<BeastType<?>> choice = local.isEmpty() ? BeastGroup.PLAINS.beasts() : local;
        return choice.get(random.nextInt(choice.size()));
    }
}
