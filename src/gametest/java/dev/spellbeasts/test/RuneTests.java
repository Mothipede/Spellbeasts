package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.gravemare.GravemareModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.rune.Rewards;
import dev.spellbeasts.rune.RuneItems;
import dev.spellbeasts.rune.Runes;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

/** Runes: how they get on an item, what a win does with them, and how they wear away. */
public final class RuneTests {
    private static final BeastType<?> MARE = GravemareModule.TYPE;

    private static Holder<Enchantment> holder(GameTestHelper helper, ResourceKey<Enchantment> key) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
    }

    private static int level(GameTestHelper helper, ItemStack stack, ResourceKey<Enchantment> key) {
        return stack.getEnchantments().getLevel(holder(helper, key));
    }

    private static ItemStack runed(Item item) {
        ItemStack stack = new ItemStack(item);
        Runes.apply(stack);
        return stack;
    }

    @GameTest
    public void anAnvilPutsARuneOnForAFixedPrice(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.giveExperienceLevels(12);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(holder(helper, Enchantments.SHARPNESS), 5);
        sword.enchant(holder(helper, Enchantments.UNBREAKING), 3);
        for (int round = 1; round <= 2; round++) {
            AnvilMenu anvil = new AnvilMenu(1, player.getInventory(), ContainerLevelAccess.NULL);
            anvil.getSlot(0).set(sword);
            anvil.getSlot(1).set(new ItemStack(RuneItems.RUNE, 3));
            helper.assertValueEqual(anvil.getCost(), 5, "price in round " + round);
            helper.assertTrue(anvil.getSlot(2).mayPickup(player), "12 levels are enough");
            ItemStack result = anvil.getSlot(2).remove(1);
            anvil.getSlot(2).onTake(player, result);
            helper.assertValueEqual(Runes.uses(result), 3, "uses");
            helper.assertValueEqual(level(helper, result, Enchantments.SHARPNESS), 5, "Sharpness is kept");
            helper.assertValueEqual(anvil.getSlot(1).getItem().getCount(), 2, "runes left over");
            // As after two wins. The next one costs the same.
            Runes.apply(result);
            Rewards.win(player, MARE, 1);
            sword = result.copy();
            player.getInventory().setItem(0, sword);
            Runes.loseUse(player);
        }
        helper.assertValueEqual(player.experienceLevel, 2, "levels left");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void aRuneOnlyGoesOnGear(GameTestHelper helper) {
        helper.assertTrue(Runes.canHold(new ItemStack(Items.DIAMOND_SWORD)), "sword");
        helper.assertTrue(Runes.canHold(new ItemStack(Items.ELYTRA)), "elytra");
        helper.assertTrue(Runes.canHold(new ItemStack(Items.FISHING_ROD)), "rod");
        helper.assertFalse(Runes.canHold(new ItemStack(Items.DIRT)), "dirt");
        helper.assertFalse(Runes.canHold(new ItemStack(Items.BOOK)), "book");
        helper.assertTrue(Runes.onAnvil(runed(Items.BOW), new ItemStack(RuneItems.RUNE)).isEmpty(), "A fresh rune can't be put on again");
        helper.succeed();
    }

    @GameTest
    public void aWinRaisesOneLevelAndWearsTheRune(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = runed(Items.DIAMOND_SWORD);
        player.getInventory().setItem(0, sword);
        ItemStack plain = new ItemStack(Items.DIAMOND_SWORD);
        player.getInventory().setItem(1, plain);
        for (int win = 1; win <= 3; win++) {
            Rewards.win(player, MARE, 1);
            helper.assertValueEqual(level(helper, sword, Enchantments.SMITE), win, "Smite after a win");
            helper.assertValueEqual(Runes.uses(sword), 3 - win, "uses left");
        }
        helper.assertFalse(Rewards.win(player, MARE, 1), "No rune, no enchantment");
        helper.assertValueEqual(level(helper, sword, Enchantments.SMITE), 3, "Smite without a rune");
        helper.assertFalse(plain.isEnchanted(), "The other sword never had a rune");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void aRareBeastGivesTwoButNeverMoreThanTheLimit(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = runed(Items.DIAMOND_SWORD);
        sword.enchant(holder(helper, Enchantments.SMITE), 2);
        player.getInventory().setItem(0, sword);
        Rewards.win(player, MARE, 2);
        helper.assertValueEqual(level(helper, sword, Enchantments.SMITE), 4, "two levels");
        Rewards.win(player, MARE, 2);
        helper.assertValueEqual(level(helper, sword, Enchantments.SMITE), 5, "the limit");
        helper.assertFalse(Rewards.win(player, MARE, 2), "Nothing more to give");
        helper.assertValueEqual(Runes.uses(sword), 1, "A win that gives nothing takes nothing");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void whatClashesStaysAsItIs(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = runed(Items.DIAMOND_SWORD);
        sword.enchant(holder(helper, Enchantments.SHARPNESS), 1);
        player.getInventory().setItem(0, sword);
        helper.assertFalse(Rewards.win(player, MARE, 1), "Smite clashes with Sharpness");
        // Of Sharpness and Lunge, a sword only takes the first.
        for (int i = 0; i < 3; i++) {
            Rewards.win(player, RazorbackModule.TYPE, 1);
        }
        helper.assertValueEqual(level(helper, sword, Enchantments.SHARPNESS), 4, "Sharpness");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void fourItemsAtMostAndTheOnesInUseFirst(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack held = runed(Items.DIAMOND_PICKAXE);
        ItemStack helmet = runed(Items.DIAMOND_HELMET);
        ItemStack hotbar = runed(Items.DIAMOND_AXE);
        ItemStack packed = runed(Items.DIAMOND_SHOVEL);
        ItemStack last = runed(Items.DIAMOND_HOE);
        player.getInventory().setItem(30, last);
        player.getInventory().setItem(20, packed);
        player.getInventory().setItem(3, hotbar);
        player.getInventory().setItem(0, held);
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        // Blast Protection would only suit the helmet, so it is at its limit already.
        helmet.enchant(holder(helper, Enchantments.BLAST_PROTECTION), 4);
        Rewards.win(player, AnvilbackModule.TYPE, 1);
        for (ItemStack stack : new ItemStack[] {held, helmet, hotbar, packed}) {
            helper.assertValueEqual(level(helper, stack, Enchantments.UNBREAKING), 1, stack.getItem() + "");
        }
        helper.assertFalse(last.isEnchanted(), "The fifth gets nothing");
        helper.assertValueEqual(Runes.uses(last), 3, "uses of the fifth");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void aBigBossRaisesEverythingThatIsThere(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = runed(Items.DIAMOND_SWORD);
        sword.enchant(holder(helper, Enchantments.SHARPNESS), 2);
        sword.enchant(holder(helper, Enchantments.LOOTING), 2);
        player.getInventory().setItem(0, sword);
        helper.assertTrue(Rewards.raiseAll(player, 2), "raised");
        helper.assertValueEqual(level(helper, sword, Enchantments.SHARPNESS), 4, "Sharpness");
        helper.assertValueEqual(level(helper, sword, Enchantments.LOOTING), 3, "Looting");
        helper.assertValueEqual(Runes.uses(sword), 2, "one use for all of it");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void aGrindstoneLeavesTheRune(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = runed(Items.DIAMOND_SWORD);
        sword.enchant(holder(helper, Enchantments.SHARPNESS), 2);
        GrindstoneMenu menu = new GrindstoneMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(Fixtures.middleBlock())));
        menu.getSlot(0).set(sword);
        ItemStack result = menu.getSlot(2).getItem();
        helper.assertFalse(result.isEnchanted(), "The enchantment is gone");
        helper.assertValueEqual(Runes.uses(result), 3, "The rune isn't");
        Fixtures.leave(player);
        helper.succeed();
    }
}
