package dev.spellbeasts.test;

import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.binder.Fortress;
import dev.spellbeasts.binder.FortressCommands;
import dev.spellbeasts.binder.FortressKeymaster;
import dev.spellbeasts.binder.KeyHallPiece;
import dev.spellbeasts.item.ExtendedItems;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What Extended adds to {@link CampTests}. */
public final class CampExtendedTests {
    private static final BlockPos HALL = new BlockPos(24008, 80, 8);

    @GameTest(maxTicks = 200)
    public void keyHallIsOpenOnBothSidesAndHasOneKeymaster(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CampTests.load(level, HALL, true);
        helper.runAfterDelay(CampTests.LOADING, () -> {
            FortressCommands.buildHall(level, Fortress.THE_QUIET_ONE, HALL, Direction.SOUTH);
            List<FortressKeymaster> keymasters = CampTests.at(level, HALL, FortressKeymaster.class);
            helper.assertValueEqual(keymasters.size(), 1, "Keymasters");
            helper.assertValueEqual(keymasters.getFirst().fortress(), Fortress.THE_QUIET_ONE, "fortress");
            helper.assertValueEqual(keymasters.getFirst().getMaxHealth(), 140F, "health");
            for (BlockPos way : List.of(HALL, KeyHallPiece.wayOut(HALL, Direction.SOUTH))) {
                for (BlockPos pos : BlockPos.betweenClosed(way.offset(-1, 0, 0), way.offset(1, 3, 0))) {
                    // Only the arch at the top may round off the corners.
                    boolean isCorner = pos.getY() == way.getY() + 3 && pos.getX() != way.getX();
                    helper.assertTrue(level.isEmptyBlock(pos) || isCorner && level.getBlockState(pos).is(BlockTags.STAIRS),
                            "Something is in the way at " + pos.immutable());
                }
                helper.assertFalse(level.isEmptyBlock(way.offset(2, 0, 0)) || level.isEmptyBlock(way.offset(-2, 0, 0))
                        || level.isEmptyBlock(way.above(4)) || level.isEmptyBlock(way.below()), "The way should have a frame");
            }
            CampTests.clear(level, HALL);
            helper.succeed();
        });
    }

    @GameTest
    public void keymastersDropAChainedBook(GameTestHelper helper) {
        CampTests.drops(helper, BinderModule.KEYMASTER, CampTests.kill(helper), ExtendedItems.CHAINED_BOOK, 40, 40);
    }
}
