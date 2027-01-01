package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.item.BeastTrophies;
import dev.spellbeasts.rune.Runes;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What a beaten beast gives, and where it ends up. */
public final class WinTests {
    @GameTest
    public void aWinRaisesAnEnchantmentAndGivesATrophy(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = Fixtures.hold(player, Items.IRON_SWORD);
        Runes.apply(sword);
        Fixtures.kill(player, Fixtures.beast(helper, EmberwolfModule.TYPE, 3, MIDDLE.add(1, 0, 0)));
        helper.assertFalse(sword.getEnchantments().isEmpty(), "No enchantment");
        helper.assertValueEqual(player.getInventory().countItem(BeastTrophies.ITEM), 1, "trophies");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void lootFromAboveLavaLandsAtTheKillersFeet(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, new Vec3(1.5, 5, 1.5));
        Fixtures.hold(player, Items.IRON_SWORD);
        helper.setBlock(6, 1, 6, Blocks.LAVA);
        BeastEntity beast = Fixtures.beast(helper, AnvilbackModule.TYPE, 3, new Vec3(6.5, 5, 6.5));
        Fixtures.kill(player, beast);
        List<ItemEntity> loot = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1));
        helper.assertTrue(loot.stream().anyMatch(item -> item.getItem().is(Items.IRON_INGOT)), "There should be iron");
        // Before it runs into the test next door.
        helper.setBlock(6, 1, 6, Blocks.STONE);
        for (ItemEntity item : loot) {
            helper.assertTrue(item.position().distanceTo(player.position()) < 0.01, "Loot lies at " + helper.relativeVec(item.position()));
            helper.assertFalse(item.hasPickUpDelay(), "The killer should have it at once");
        }
        Fixtures.leave(player);
        helper.succeed();
    }
}
