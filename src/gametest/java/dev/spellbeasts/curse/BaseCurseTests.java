package dev.spellbeasts.curse;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.rune.Runes;
import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The death curse in the game as players get it. */
public final class BaseCurseTests {
    /** Every rune loses one use, also on what lies on the ground now, and a win lifts the curse and still gives its reward. */
    @GameTest
    public void deathCostsAUseAndAWinLiftsTheCurse(GameTestHelper helper) {
        if (SpellbeastsConfig.isExtended()) {
            helper.succeed();
            return;
        }
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        ItemStack sword = Fixtures.hold(player, Items.DIAMOND_SWORD, false);
        Runes.apply(sword);
        ItemStack axe = new ItemStack(Items.DIAMOND_AXE);
        Runes.apply(axe);
        player.getInventory().setItem(20, axe);
        BeastEntity boar = Fixtures.beast(helper, RazorbackModule.TYPE, 3, Fixtures.MIDDLE);
        player = DeathCurseTests.respawn(player, () -> { }, helper);
        helper.assertTrue(DeathCurse.of(player).isEmpty(), "Dying otherwise costs nothing");
        for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2))) {
            helper.assertValueEqual(Runes.uses(item.getItem()), Runes.USES, "uses after another death");
            player.getInventory().add(item.getItem().copy());
            item.discard();
        }
        ServerPlayer again = player;
        ItemStack runedBook = new ItemStack(Items.BOOK);
        Runes.apply(runedBook);
        again.getInventory().setItem(21, runedBook);
        again.hurtServer(again.level(), boar.damageSources().mobAttack(boar), 100);
        ItemStack found = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2)).stream()
                .map(ItemEntity::getItem).filter(stack -> stack.is(Items.DIAMOND_SWORD)).findFirst().orElseThrow();
        helper.assertValueEqual(Runes.uses(found), Runes.USES - 1, "uses after dying to a beast");
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2)).stream()
                .anyMatch(item -> item.getItem().is(Items.ENCHANTED_BOOK) && !Runes.isRuned(item.getItem())), "The book lies there, cursed");
        player = DeathCurseTests.respawn(again, () -> { }, helper);
        helper.assertValueEqual(DeathCurse.of(player).size(), 1, "curses");
        player.getInventory().setSelectedItem(found.copy());
        Fixtures.kill(player, boar);
        helper.assertTrue(DeathCurse.of(player).isEmpty() && player.getActiveEffects().isEmpty(), "The win should lift it");
        helper.assertTrue(player.getMainHandItem().isEnchanted(), "The win should go into the rune");
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2)).forEach(ItemEntity::discard);
        Fixtures.leave(player);
        helper.succeed();
    }
}
