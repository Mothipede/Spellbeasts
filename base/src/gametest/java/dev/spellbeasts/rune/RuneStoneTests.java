package dev.spellbeasts.rune;

import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The stone that makes a rune of four fragments. */
public final class RuneStoneTests {
    private static void use(ServerPlayer player, BlockPos pos) {
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static BlockPos stone(GameTestHelper helper) {
        Fixtures.floor(helper);
        BlockPos pos = helper.absolutePos(Fixtures.middleBlock());
        helper.getLevel().setBlockAndUpdate(pos, RuneItems.STONE.defaultBlockState());
        return pos;
    }

    @GameTest(maxTicks = 100)
    public void fourFragmentsMakeARune(GameTestHelper helper) {
        BlockPos pos = stone(helper);
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE.add(3, 0, 0));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RuneItems.FRAGMENT, 6));
        for (int i = 0; i < 6; i++) {
            use(player, pos);
        }
        helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "fragments left, because the stone is busy");
        helper.assertValueEqual(Fixtures.count(helper, RuneItems.RUNE), 0, "runes before it is done");
        helper.runAfterDelay(RuneStoneBlock.TAKES + 2, () -> {
            helper.assertValueEqual(Fixtures.count(helper, RuneItems.RUNE), 1, "runes");
            use(player, pos);
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "fragments, because it takes more now");
            helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1)).forEach(ItemEntity::discard);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void fragmentsComeBack(GameTestHelper helper) {
        BlockPos pos = stone(helper);
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE.add(3, 0, 0));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RuneItems.FRAGMENT, 3));
        for (int i = 0; i < 3; i++) {
            use(player, pos);
        }
        helper.assertTrue(player.getMainHandItem().isEmpty(), "All three should lie on the stone");
        use(player, pos);
        helper.assertValueEqual(player.getInventory().countItem(RuneItems.FRAGMENT), 1, "fragments taken back");
        helper.getLevel().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        helper.assertValueEqual(Fixtures.count(helper, RuneItems.FRAGMENT), 2, "fragments that fall out of a broken stone");
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1)).forEach(ItemEntity::discard);
        Fixtures.leave(player);
        helper.succeed();
    }
}
