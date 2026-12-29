package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Hunts;
import dev.spellbeasts.beast.SpawnRule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Beasts that appear by themselves, and the command. */
public final class HuntTests {

    @GameTest
    public void surfaceSpotsAreFreeAndFarEnough(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        for (int i = 0; i < 20; i++) {
            BlockPos pos = Hunts.surfaceNear(player, 5, 12);
            if (pos == null) {
                continue;
            }
            double distance = Math.sqrt(pos.distToCenterSqr(player.getX(), pos.getY(), player.getZ()));
            helper.assertTrue(distance > 3.5 && distance < 13.5, "A spot " + distance + " blocks away");
            helper.assertTrue(helper.getLevel().isEmptyBlock(pos), "Not free");
            helper.assertFalse(helper.getLevel().isEmptyBlock(pos.below()), "Nothing to stand on");
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void timesOfDay(GameTestHelper helper) {
        long now = helper.getLevel().getDefaultClockTime() % 24000;
        helper.assertTrue(SpawnRule.isBetween(helper.getLevel(), (int) now, (int) now + 1), "Now is now");
        helper.assertFalse(SpawnRule.isBetween(helper.getLevel(), (int) now + 1, (int) now), "All day but now");
        helper.succeed();
    }

    @GameTest
    public void commandIsOnlyForOperators(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.level().getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack(), "spellbeasts give emberwolf");
        helper.assertValueEqual(player.getInventory().countItem(ModItems.BEAST_BOOK), 0, "books");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void commandSummonsHeatsAndGives(GameTestHelper helper) {
        Fixtures.floor(helper);
        // At the edge: the beast comes 6 blocks ahead, and outside of the test the world may not be loaded.
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 1));
        ItemStack sword = Fixtures.hold(player, Items.IRON_SWORD, false);
        Fixtures.run(player, "spellbeasts heat");
        helper.assertTrue(BeastItems.isHot(player.getMainHandItem(), helper.getLevel()), "heat");
        Fixtures.run(player, "spellbeasts give emberwolf 4");
        helper.assertValueEqual(BeastItems.beasts(sword).getFirst().level(), 4, "level in the sword");
        player.getInventory().setItem(player.getInventory().getSelectedSlot(), ItemStack.EMPTY);
        Fixtures.run(player, "spellbeasts give emberwolf");
        helper.assertValueEqual(player.getInventory().countItem(ModItems.BEAST_BOOK), 1, "books");
        Fixtures.run(player, "spellbeasts summon emberwolf 5");
        BeastEntity beast = helper.getLevel().getEntitiesOfClass(BeastEntity.class, player.getBoundingBox().inflate(9)).getFirst();
        helper.assertValueEqual(beast.beastLevel(), 5, "level of the summoned beast");
        beast.discard();
        Fixtures.run(player, "spellbeasts kit");
        helper.assertValueEqual(player.getInventory().countItem(Items.CAMPFIRE), 4, "campfires");
        Fixtures.leave(player);
        helper.succeed();
    }
}
