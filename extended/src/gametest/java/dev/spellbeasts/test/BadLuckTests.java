package dev.spellbeasts.test;

import dev.spellbeasts.beast.gonecat.GoneCatModule;
import dev.spellbeasts.curse.DeathCurse;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The curse of the Gone Cat: a quarter of what is mined or killed drops nothing. */
public final class BadLuckTests {
    private static final int TRIES = 400;

    @GameTest(maxTicks = 60)
    public void aQuarterOfBlocksDropNothing(GameTestHelper helper) {
        ServerPlayer player = cursed(helper);
        BlockPos pos = helper.absolutePos(Fixtures.middleBlock());
        helper.runAfterDelay(21, () -> {
            int empty = 0;
            for (int i = 0; i < TRIES; i++) {
                empty += Block.getDrops(Blocks.DIRT.defaultBlockState(), helper.getLevel(), pos, null, player, ItemStack.EMPTY).isEmpty() ? 1 : 0;
                helper.assertFalse(Block.getDrops(Blocks.DIRT.defaultBlockState(), helper.getLevel(), pos, null, null, ItemStack.EMPTY).isEmpty(),
                        "Only the cursed one has bad luck");
            }
            assertAQuarter(helper, empty);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void aQuarterOfKillsDropNothing(GameTestHelper helper) {
        ServerPlayer player = cursed(helper);
        helper.runAfterDelay(21, () -> {
            int empty = 0;
            for (int i = 0; i < TRIES; i++) {
                Cow cow = helper.spawn(EntityTypes.COW, Fixtures.MIDDLE);
                cow.hurtServer(helper.getLevel(), Fixtures.deadlyBlow(player), 1000);
                cow.discard();
                // Every cow has some beef.
                empty += Fixtures.count(helper, Items.BEEF) == 0 ? 1 : 0;
                helper.killAllEntitiesOfClass(ItemEntity.class);
            }
            assertAQuarter(helper, empty);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    private static ServerPlayer cursed(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        DeathCurse.prolong(player, GoneCatModule.TYPE, 1200);
        return player;
    }

    /** Far more leeway than luck needs. */
    private static void assertAQuarter(GameTestHelper helper, int empty) {
        helper.assertTrue(Math.abs(empty - TRIES / 4) < TRIES / 8, empty + " of " + TRIES + " dropped nothing");
    }
}
