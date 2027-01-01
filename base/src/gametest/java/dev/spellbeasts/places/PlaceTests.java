package dev.spellbeasts.places;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.emberwolf.Emberwolf;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.test.Fixtures;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** What has to be true of everything the mod builds into the land. The tests of the lairs, camps and holds ask for it. */
public final class PlaceTests {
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
}
