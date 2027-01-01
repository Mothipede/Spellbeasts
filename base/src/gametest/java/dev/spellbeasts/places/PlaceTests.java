package dev.spellbeasts.places;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastGroup;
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
import net.minecraft.locale.Language;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StairsShape;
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
        everyLook(helper, "hunters_hide", 40000, (level, name, piece) -> {
            hasOneBook(helper, level, name + "notes", piece);
            hasMap(helper, level, name, piece);
            int top = 0;
            while (level.getBlockState(piece.world(6, top, 1)).is(Blocks.LADDER)) {
                top++;
            }
            // At its end one gets in between the rails.
            helper.assertTrue(top > 4 && level.isEmptyBlock(piece.world(6, top, 2)) && level.isEmptyBlock(piece.world(6, top + 1, 2)),
                    name + "the ladder leads nowhere, only " + top + " up");
        });
    }

    @GameTest(maxTicks = 2000)
    public void brokenWagon(GameTestHelper helper) {
        everyLook(helper, "broken_wagon", 42000, (level, name, piece) ->
                helper.assertValueEqual(entities(level, piece.getBoundingBox().inflatedBy(4), Catcher.class).size(), 1, name + "Catchers"));
    }

    @GameTest(maxTicks = 2000)
    public void sunkenReadingRoom(GameTestHelper helper) {
        everyLook(helper, "sunken_reading_room", 44000, (level, name, piece) -> {
            hasOneBook(helper, level, name + "books on a lectern", piece);
            hasMap(helper, level, name, piece);
        });
    }

    /** What only this kind of place has. */
    interface Check {
        void check(ServerLevel level, String name, PlacePiece piece);
    }

    /** @param place its name in {@link Kind} */
    static void everyLook(GameTestHelper helper, String place, int x, Check check) {
        Kind kind = Kind.ALL.get(place);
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
                        PlacePiece piece = kind.maker().make(corner, Direction.from2DDataValue(look), look);
                        String name = place + " " + look + ": ";
                        Map<BlockPos, BlockState> before = land(level, around, kind.inLake());
                        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), around,
                                ChunkPos.containing(corner), corner);
                        staysInside(helper, level, name, piece, before);
                        nothingFloats(helper, level, name, around);
                        check.check(level, name, piece);
                        hasOneStore(helper, level, name, piece);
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
            helper.assertTrue(!isThing(level, pos) || held.contains(pos) || state.is(Blocks.LILY_PAD) && state.canSurvive(level, pos), name + state + " floats at " + pos);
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

    /**
     * Every stair has the shape that the game would give it here. Otherwise it leaves a hole, and turns as soon as somebody touches a
     * block beside it. Only the corner of a wall may be filled where the game wouldn't: with something solid on both of its sides.
     */
    public static void stairsJoin(GameTestHelper helper, ServerLevel level, String name, BoundingBox around) {
        for (BlockPos pos : blocks(around)) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof StairBlock) {
                StairsShape shape = state.getValue(StairBlock.SHAPE);
                Direction facing = state.getValue(StairBlock.FACING);
                boolean isCorner = shape == StairsShape.INNER_LEFT && isWhole(level, pos, facing) && isWhole(level, pos, facing.getCounterClockWise())
                        || shape == StairsShape.INNER_RIGHT && isWhole(level, pos, facing) && isWhole(level, pos, facing.getClockWise());
                if (!isCorner) {
                    helper.assertValueEqual(state, Block.updateFromNeighbourShapes(state, level, pos), name + "the stair at " + pos.immutable());
                }
            }
        }
    }

    private static boolean isWhole(ServerLevel level, BlockPos pos, Direction side) {
        return level.getBlockState(pos.relative(side)).isFaceSturdy(level, pos.relative(side), side.getOpposite());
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
        return !state.isAir() && !state.liquid() && !state.is(Blocks.LIGHT);
    }

    private static RandomizableContainerBlockEntity store(GameTestHelper helper, ServerLevel level, String name, PlacePiece piece) {
        List<BlockPos> stores = BlockPos.betweenClosedStream(piece.getBoundingBox().inflatedBy(4)).map(BlockPos::immutable)
                .filter(pos -> level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity).toList();
        helper.assertValueEqual(stores.size(), 1, name + "stores");
        RandomizableContainerBlockEntity store = (RandomizableContainerBlockEntity) level.getBlockEntity(stores.getFirst());
        store.unpackLootTable(null);
        return store;
    }

    private static void hasOneStore(GameTestHelper helper, ServerLevel level, String name, PlacePiece piece) {
        RandomizableContainerBlockEntity store = store(helper, level, name, piece);
        int stacks = 0;
        for (int slot = 0; slot < store.getContainerSize(); slot++) {
            stacks += store.getItem(slot).isEmpty() ? 0 : 1;
        }
        helper.assertTrue(stacks >= 4, name + "only " + stacks + " stacks");
    }

    private static void hasMap(GameTestHelper helper, ServerLevel level, String name, PlacePiece piece) {
        // Exactly as the game makes them elsewhere.
        helper.assertTrue(store(helper, level, name, piece).hasAnyMatching(stack -> LairMapItem.groupOf(stack) != null
                && ItemStack.isSameItemSameComponents(stack, LairMapItem.of(LairMapItem.groupOf(stack)))), name + "no map to a lair");
    }

    static void hasOneBook(GameTestHelper helper, ServerLevel level, String what, PlacePiece piece) {
        long books = BlockPos.betweenClosedStream(piece.getBoundingBox().inflatedBy(4))
                .filter(pos -> level.getBlockEntity(pos) instanceof LecternBlockEntity lectern && lectern.hasBook()).count();
        helper.assertValueEqual(books, 1L, what);
    }

    static <T extends Entity> List<T> entities(ServerLevel level, BoundingBox box, Class<T> type) {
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
        for (String name : Kind.ALL.keySet()) {
            var structure = registries.lookupOrThrow(Registries.STRUCTURE).getValue(Spellbeasts.id(name));
            helper.assertTrue(structure instanceof PlaceStructure && structure.biomes().size() > 0, name + " is missing or has no biomes");
            var set = sets.stream().filter(candidate -> candidate.structures().stream().anyMatch(entry -> entry.structure().value() == structure))
                    .findFirst().orElseThrow(() -> helper.assertionException("Nothing places " + name));
            // Otherwise two neighbours could look the same.
            helper.assertValueEqual(((PlaceStructure) structure).cell(), ((RandomSpreadStructurePlacement) set.placement()).spacing(), "cell of " + name);
        }
        helper.succeed();
    }

    @GameTest
    public void everyLoreBookHasItsText(GameTestHelper helper) {
        for (int book = 1; book <= 4; book++) {
            for (String part : List.of("title", "1", "2", "3")) {
                String key = "book.spellbeasts.archivists." + book + "." + part;
                helper.assertTrue(Language.getInstance().has(key), key + " is missing");
            }
        }
        helper.succeed();
    }

    /** Whatever lives around a hide, its hunter has seen the tracks. */
    @GameTest
    public void theHunterKnowsEveryBeastOnLand(GameTestHelper helper) {
        helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).listElements().flatMap(biome -> BeastGroup.onLandIn(biome).stream())
                .distinct().forEach(beast -> {
                    for (String part : List.of(".signs", ".hint")) {
                        String key = "journal.spellbeasts." + beast.id().getPath() + part;
                        helper.assertTrue(Language.getInstance().has(key), key + " is missing");
                    }
                });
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
