package dev.spellbeasts.binder;

import dev.spellbeasts.lair.LairTests;
import dev.spellbeasts.places.PlaceTests;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

/** The ruins with their dungeons and the open arenas of the Bookwild, each built on level earth. */
public final class WildSiteTests {
    private static final BlockPos RUIN = new BlockPos(47001, 80, 1);
    private static final BlockPos ARENA = new BlockPos(48001, 80, 1);
    /** Ticks until the land is loaded. */
    private static final int LOADING = 20;
    private static final int RUIN_MIDDLE = RuinPiece.SIZE / 2;
    private static final int ARENA_MIDDLE = WildArenaPiece.SIZE / 2;

    @GameTest(maxTicks = 400)
    public void dungeonHasItsPeopleAndAWayInAndOut(GameTestHelper helper) {
        onLevelEarth(helper, RUIN, RuinPiece.SIZE, level -> {
            RuinPiece ruin = new RuinPiece(RUIN, Direction.EAST);
            BoundingBox box = build(level, ruin);
            BlockPos gate = ruin.world(RUIN_MIDDLE, 0, 3);
            BlockPos archive = ruin.world(RUIN_MIDDLE, -22, 12);

            Set<BlockPos> in = LairTests.walk(level, box, gate);
            List<BlockPos> chests = BlockPos.betweenClosedStream(box).filter(pos -> level.getBlockState(pos).getBlock() instanceof ChestBlock)
                    .map(BlockPos::immutable).toList();
            helper.assertValueEqual(chests.size(), 3, "chests");
            for (BlockPos chest : chests) {
                helper.assertTrue(BlockPos.betweenClosedStream(chest.offset(-2, -1, -2), chest.offset(2, 0, 2)).anyMatch(in::contains), "Nobody gets to the chest at " + chest);
            }
            helper.assertTrue(in.contains(archive), "One should get from the gate down to the archive");
            helper.assertTrue(LairTests.walk(level, box, archive).contains(gate), "One should get from the archive back up to the gate");

            List<Binder> people = level.getEntitiesOfClass(Binder.class, AABB.of(box));
            helper.assertValueEqual(people.size(), 6, "Archivists");
            for (Binder binder : people) {
                helper.assertTrue(binder.getY() < RUIN.getY() - 10, "They should hide below, not at " + binder.position());
                helper.assertTrue(in.contains(binder.blockPosition()), "Nobody gets to the Archivist at " + binder.position());
            }
        });
    }

    @GameTest(maxTicks = 400)
    public void arenaIsClearAndHasTwoWaysOut(GameTestHelper helper) {
        onLevelEarth(helper, ARENA, WildArenaPiece.SIZE, level -> {
            WildArenaPiece arena = new WildArenaPiece(ARENA, Direction.WEST);
            BoundingBox box = build(level, arena);
            for (int x = 0; x < WildArenaPiece.SIZE; x++) {
                for (int z = 0; z < WildArenaPiece.SIZE; z++) {
                    if (Math.hypot(x - ARENA_MIDDLE, z - ARENA_MIDDLE) <= WildArenaPiece.FLOOR) {
                        BlockPos floor = arena.world(x, -8, z);
                        helper.assertTrue(level.getBlockState(floor).isSolidRender(), "A hole in the floor at " + floor);
                        for (int up = 1; up <= 20; up++) {
                            helper.assertTrue(level.isEmptyBlock(floor.above(up)), "Something is in the way at " + floor.above(up));
                        }
                    }
                }
            }
            BlockPos middle = arena.world(ARENA_MIDDLE, -7, ARENA_MIDDLE);
            BlockPos gate = arena.world(ARENA_MIDDLE, 0, 2);
            helper.assertTrue(LairTests.walk(level, box, middle).contains(gate), "The stair should lead out");
            // Close the stair, and only the side that slid down is left.
            BlockPos.betweenClosed(arena.world(ARENA_MIDDLE - 5, -7, 0), arena.world(ARENA_MIDDLE + 5, 3, ARENA_MIDDLE - 20))
                    .forEach(pos -> level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
            helper.assertTrue(LairTests.walk(level, box, middle).contains(arena.world(2, 0, 2)), "The side that slid down should lead out as well");
        });
    }

    @GameTest(maxTicks = 600)
    public void stairsOfTheRuinJoinInEveryDirection(GameTestHelper helper) {
        BlockPos corner = RUIN.offset(0, 0, 300);
        onLevelEarth(helper, corner, RuinPiece.SIZE, level -> {
            for (Direction ahead : Direction.Plane.HORIZONTAL) {
                PlaceTests.stairsJoin(helper, level, "ruin " + ahead + ": ", build(level, new RuinPiece(corner, ahead)));
                ground(level, corner, RuinPiece.SIZE);
            }
        });
    }

    private static void onLevelEarth(GameTestHelper helper, BlockPos corner, int size, Consumer<ServerLevel> test) {
        ServerLevel level = helper.getLevel();
        load(level, corner, size, true);
        helper.runAfterDelay(LOADING, () -> {
            ground(level, corner, size);
            test.accept(level);
            level.getEntities((Entity) null, new AABB(corner).inflate(size + 10)).forEach(Entity::discard);
            load(level, corner, size, false);
            helper.succeed();
        });
    }

    private static BoundingBox build(ServerLevel level, SitePiece piece) {
        BoundingBox box = piece.getBoundingBox();
        piece.postProcess(LairTests.asWhenNew(level), level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), box,
                ChunkPos.containing(box.getCenter()), box.getCenter());
        return box;
    }

    private static void load(ServerLevel level, BlockPos corner, int size, boolean isAwake) {
        ChunkPos first = ChunkPos.containing(corner);
        for (int x = -1; x <= size / 16 + 1; x++) {
            for (int z = -1; z <= size / 16 + 1; z++) {
                level.setChunkForced(first.x() + x, first.z() + z, isAwake);
            }
        }
    }

    /** Level earth, and nothing on it. */
    private static void ground(ServerLevel level, BlockPos corner, int size) {
        for (BlockPos pos : BlockPos.betweenClosed(corner.offset(-1, -28, -1), corner.offset(size, 40, size))) {
            level.setBlock(pos, (pos.getY() < corner.getY() ? Blocks.DIRT : Blocks.AIR).defaultBlockState(), 2);
        }
    }
}
