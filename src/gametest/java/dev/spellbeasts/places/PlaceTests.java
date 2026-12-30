package dev.spellbeasts.places;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.emberwolf.Emberwolf;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.binder.Catcher;
import dev.spellbeasts.map.LairMapItem;
import dev.spellbeasts.places.PlaceStructure.Kind;
import dev.spellbeasts.test.Fixtures;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.phys.AABB;

/** The small places. Each is built in all its looks, far away from the other tests. {@link PlacePictures} finds them in a normal world. */
public final class PlaceTests {
    /** How far around a place the tests look. */
    private static final int MARGIN = 6;
    private static final int GROUND = 80;

    @GameTest(maxTicks = 2000)
    public void huntersHide(GameTestHelper helper) {
        everyLook(helper, Kind.HUNTERS_HIDE, 40000);
    }

    @GameTest(maxTicks = 2000)
    public void beastDen(GameTestHelper helper) {
        everyLook(helper, Kind.BEAST_DEN, 41000);
    }

    @GameTest(maxTicks = 2000)
    public void brokenWagon(GameTestHelper helper) {
        everyLook(helper, Kind.BROKEN_WAGON, 42000);
    }

    @GameTest(maxTicks = 2000)
    public void drownedReadingRoom(GameTestHelper helper) {
        everyLook(helper, Kind.DROWNED_READING_ROOM, 43000);
    }

    @GameTest(maxTicks = 2000)
    public void sunkenReadingRoom(GameTestHelper helper) {
        everyLook(helper, Kind.SUNKEN_READING_ROOM, 44000);
    }

    private static void everyLook(GameTestHelper helper, Kind kind, int x) {
        ServerLevel level = helper.getLevel();
        BlockPos corner = new BlockPos(x + 1, GROUND, 1);
        BoundingBox around = new BoundingBox(corner.getX(), GROUND - 12, corner.getZ(), corner.getX() + PlacePiece.SIZE - 1, GROUND + 24,
                corner.getZ() + PlacePiece.SIZE - 1).inflatedBy(MARGIN);
        around.intersectingChunks().forEach(chunk -> level.setChunkForced(chunk.x(), chunk.z(), true));
        helper.startSequence()
                .thenWaitUntil(() -> Fixtures.assertInTime(helper, around.intersectingChunks().allMatch(chunk -> level.areEntitiesLoaded(chunk.pack())),
                        "The land isn't there yet"))
                .thenExecute(() -> {
                    for (int look = 0; look < PlacePiece.LOOKS; look++) {
                        // Each look the other way round, so that all four directions are tried as well.
                        PlacePiece piece = kind.maker.make(corner, Direction.from2DDataValue(look), look);
                        String name = kind.getSerializedName() + " " + look + ": ";
                        Map<BlockPos, BlockState> before = land(level, around, kind.isInLake());
                        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), around,
                                ChunkPos.containing(corner), corner);
                        staysInside(helper, level, name, piece, before);
                        nothingFloats(helper, level, name, around);
                        holdsWhatItShould(helper, level, name, kind, piece);
                        var context = StructurePieceSerializationContext.fromLevel(level);
                        var saved = piece.createTag(context);
                        helper.assertValueEqual(piece.getType().load(context, saved).createTag(context), saved, name + "after a restart");
                    }
                })
                .thenExecute(() -> {
                    entities(level, around, Entity.class).forEach(Entity::discard);
                    around.intersectingChunks().forEach(chunk -> level.setChunkForced(chunk.x(), chunk.z(), false));
                })
                .thenSucceed();
    }

    /** Clears everything and makes a gentle slope of earth, or a lake. Returns what lies there now. */
    private static Map<BlockPos, BlockState> land(ServerLevel level, BoundingBox around, boolean isLake) {
        entities(level, around, Entity.class).forEach(Entity::discard);
        Map<BlockPos, BlockState> land = new HashMap<>();
        for (BlockPos pos : blocks(around)) {
            int top = isLake ? GROUND + 1 : GROUND + Math.floorDiv(pos.getX() - around.getCenter().getX(), 6);
            BlockState state = pos.getY() < top ? Blocks.DIRT.defaultBlockState()
                    : isLake && pos.getY() < GROUND + ReadingRoomPiece.DEPTH ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
            level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            land.put(pos.immutable(), state);
        }
        return land;
    }

    /** The world only lets a place build in its own chunk, so whatever reaches out of it would be cut off. */
    private static void staysInside(GameTestHelper helper, ServerLevel level, String name, PlacePiece piece, Map<BlockPos, BlockState> before) {
        BoundingBox box = piece.getBoundingBox();
        before.forEach((pos, state) -> {
            boolean isInside = pos.getX() >= box.minX() && pos.getX() <= box.maxX() && pos.getZ() >= box.minZ() && pos.getZ() <= box.maxZ();
            BlockState now = level.getBlockState(pos);
            helper.assertTrue(isInside || now == state || now.liquid(), name + now + " reaches out at " + pos);
        });
    }

    /** Everything has to touch something that touches the ground, if only at a corner, and chains and lanterns what they hang from. */
    public static void nothingFloats(GameTestHelper helper, ServerLevel level, String name, BoundingBox around) {
        Set<BlockPos> held = new HashSet<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        BlockPos start = new BlockPos(around.minX(), around.minY(), around.minZ());
        held.add(start);
        open.add(start);
        while (!open.isEmpty()) {
            BlockPos at = open.poll();
            for (BlockPos next : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                if (around.isInside(next) && isThing(level, next) && held.add(next.immutable())) {
                    open.add(next.immutable());
                }
            }
        }
        for (BlockPos pos : blocks(around)) {
            BlockState state = level.getBlockState(pos);
            helper.assertTrue(!isThing(level, pos) || held.contains(pos), name + state + " floats at " + pos);
            helper.assertTrue(!(state.getBlock() instanceof LanternBlock) || state.canSurvive(level, pos), name + "nothing holds the lantern at " + pos);
            // One that lies on the ground needs no holding.
            if (state.getBlock() instanceof ChainBlock && (state.getValue(ChainBlock.AXIS) == Direction.Axis.Y || !isThing(level, pos.below()))) {
                for (Direction end : Direction.values()) {
                    // Only the lower end of one that hangs down may be free.
                    helper.assertTrue(end == Direction.DOWN || end.getAxis() != state.getValue(ChainBlock.AXIS) || holdsChain(level, pos.relative(end), end.getAxis()),
                            name + "the chain at " + pos + " ends in the air, " + end);
                }
            }
        }
    }

    private static boolean holdsChain(ServerLevel level, BlockPos pos, Direction.Axis axis) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof ChainBlock ? state.getValue(ChainBlock.AXIS) == axis : isThing(level, pos);
    }

    private static Iterable<BlockPos> blocks(BoundingBox box) {
        return BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
    }

    private static boolean isThing(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.isAir() && !state.liquid();
    }

    private static void holdsWhatItShould(GameTestHelper helper, ServerLevel level, String name, Kind kind, PlacePiece piece) {
        BoundingBox box = piece.getBoundingBox().inflatedBy(4);
        List<BlockPos> stores = BlockPos.betweenClosedStream(box).map(BlockPos::immutable)
                .filter(pos -> level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity).toList();
        helper.assertValueEqual(stores.size(), 1, name + "stores");
        RandomizableContainerBlockEntity store = (RandomizableContainerBlockEntity) level.getBlockEntity(stores.getFirst());
        store.unpackLootTable(null);
        if (kind == Kind.HUNTERS_HIDE || kind == Kind.SUNKEN_READING_ROOM) {
            // Exactly as the game makes them elsewhere, or it would show the wrong colour.
            helper.assertTrue(store.hasAnyMatching(stack -> LairMapItem.groupOf(stack) != null
                    && ItemStack.isSameItemSameComponents(stack, LairMapItem.of(LairMapItem.groupOf(stack)))), name + "no map to a lair");
        }
        int stacks = 0;
        for (int slot = 0; slot < store.getContainerSize(); slot++) {
            stacks += store.getItem(slot).isEmpty() ? 0 : 1;
        }
        helper.assertTrue(stacks >= 4, name + "only " + stacks + " stacks");
        long books = BlockPos.betweenClosedStream(box).filter(pos -> level.getBlockEntity(pos) instanceof LecternBlockEntity lectern && lectern.hasBook()).count();
        List<BeastEntity> beasts = entities(level, box, BeastEntity.class);
        switch (kind) {
            case HUNTERS_HIDE -> {
                helper.assertValueEqual(books, 1L, name + "notes");
                int top = 0;
                while (level.getBlockState(piece.world(6, top, 1)).is(Blocks.LADDER)) {
                    top++;
                }
                // At its end one gets in between the rails.
                helper.assertTrue(top > 4 && level.isEmptyBlock(piece.world(6, top, 2)) && level.isEmptyBlock(piece.world(6, top + 1, 2)),
                        name + "the ladder leads nowhere, only " + top + " up");
            }
            case BEAST_DEN -> {
                helper.assertTrue(beasts.size() == 1 && beasts.getFirst().isPersistenceRequired() && beasts.getFirst().hasHome(), name + "at home are " + beasts);
                for (int z = 2; z <= 8; z++) {
                    for (int y = 0; y < 3; y++) {
                        helper.assertTrue(level.isEmptyBlock(piece.world(6, y, z)), name + "something bars the den at " + piece.world(6, y, z));
                    }
                }
            }
            case BROKEN_WAGON -> helper.assertValueEqual(entities(level, box, Catcher.class).size(), 1, name + "Catchers");
            case DROWNED_READING_ROOM, SUNKEN_READING_ROOM -> helper.assertValueEqual(books, 1L, name + "books on a lectern");
        }
    }

    private static <T extends Entity> List<T> entities(ServerLevel level, BoundingBox box, Class<T> type) {
        return level.getEntitiesOfClass(type, AABB.of(box));
    }

    /** Without its pack an Emberwolf could never howl, and so never be beaten by its trick. */
    @GameTest
    public void theOwnerOfADenCallsItsPackWhenTheFightBegins(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE.add(2, 0, 2));
        BeastEntity wolf = Fixtures.beast(helper, EmberwolfModule.TYPE, 3, Fixtures.MIDDLE);
        wolf.liveInDen(wolf.blockPosition(), 8);
        helper.assertValueEqual(helper.getLevel().getEntitiesOfClass(Emberwolf.class, helper.getBounds()).size(), 1, "wolves before the fight");
        wolf.setTarget(player);
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(Emberwolf.class, helper.getBounds().inflate(2)).size() > 2, "Its pack should come");
            Fixtures.leave(player);
        });
    }

    /** The data of a structure is only read when a world starts, and a mistake in it leaves the structure out. */
    @GameTest
    public void dataFitsTheCode(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var sets = registries.lookupOrThrow(Registries.STRUCTURE_SET);
        for (Kind kind : Kind.values()) {
            String name = kind.getSerializedName();
            var structure = registries.lookupOrThrow(Registries.STRUCTURE).getValue(Spellbeasts.id(name));
            helper.assertTrue(structure instanceof PlaceStructure && structure.biomes().size() > 0, name + " is missing or has no biomes");
            var set = sets.stream().filter(candidate -> candidate.structures().stream().anyMatch(entry -> entry.structure().value() == structure))
                    .findFirst().orElseThrow(() -> helper.assertionException("Nothing places " + name));
            // Otherwise two neighbours could look the same.
            helper.assertValueEqual(((PlaceStructure) structure).cell(), ((RandomSpreadStructurePlacement) set.placement()).spacing(), "cell of " + name);
            if (kind == Kind.BEAST_DEN) {
                structure.biomes().forEach(biome -> helper.assertFalse(BeastTypes.onLandIn(biome).isEmpty(), "No beast lives in " + biome));
            }
        }
        helper.succeed();
    }

    @GameTest
    public void neighboursLookDifferent(GameTestHelper helper) {
        int cell = 26;
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                int look = PlaceStructure.look(new ChunkPos(x * cell + 5, z * cell + 9), cell);
                for (int nextX = -1; nextX <= 1; nextX++) {
                    for (int nextZ = -1; nextZ <= 1; nextZ++) {
                        int other = PlaceStructure.look(new ChunkPos((x + nextX) * cell, (z + nextZ) * cell + 20), cell);
                        helper.assertTrue(nextX == 0 && nextZ == 0 ? other == look : other != look, "Two of the same look side by side");
                    }
                }
            }
        }
        helper.succeed();
    }
}
