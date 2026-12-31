package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.gravemare.GravemareModule;
import dev.spellbeasts.bookwild.BookwildItems;
import dev.spellbeasts.rune.Prize;
import dev.spellbeasts.rune.Rewards;
import dev.spellbeasts.rune.Runes;
import dev.spellbeasts.runesilver.LastLevel;
import dev.spellbeasts.runesilver.Runesilver;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

/** Runesilver: how high its enchantments go, what they do there, and that other gear stays as it is. */
public final class RunesilverTests {
    /** Gives only Smite outside the Nether. */
    private static final BeastType<?> MARE = GravemareModule.TYPE;
    private static final Map<EquipmentSlot, Item> RUNESILVER = Map.of(EquipmentSlot.HEAD, BookwildItems.RUNESILVER_HELMET,
            EquipmentSlot.CHEST, BookwildItems.RUNESILVER_CHESTPLATE, EquipmentSlot.LEGS, BookwildItems.RUNESILVER_LEGGINGS,
            EquipmentSlot.FEET, BookwildItems.RUNESILVER_BOOTS);
    private static final Map<EquipmentSlot, Item> NETHERITE = Map.of(EquipmentSlot.HEAD, Items.NETHERITE_HELMET,
            EquipmentSlot.CHEST, Items.NETHERITE_CHESTPLATE, EquipmentSlot.LEGS, Items.NETHERITE_LEGGINGS,
            EquipmentSlot.FEET, Items.NETHERITE_BOOTS);

    private static Holder<Enchantment> holder(GameTestHelper helper, ResourceKey<Enchantment> key) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
    }

    private static int level(GameTestHelper helper, ItemStack stack, ResourceKey<Enchantment> key) {
        return EnchantmentHelper.getEnchantmentsForCrafting(stack).getLevel(holder(helper, key));
    }

    private static ItemStack with(GameTestHelper helper, Item item, ResourceKey<Enchantment> key, int level) {
        ItemStack stack = new ItemStack(item);
        stack.enchant(holder(helper, key), level);
        return stack;
    }

    private static void win(ServerPlayer player, ItemStack stack, int times) {
        player.getInventory().setItem(0, stack);
        for (int i = 0; i < times; i++) {
            Runes.apply(stack);
            Rewards.win(player, MARE, Prize.RARE);
        }
    }

    @GameTest
    public void beastsRaiseItOnePastTheMaximum(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = new ItemStack(BookwildItems.RUNESILVER_SWORD);
        win(player, sword, 5);
        helper.assertValueEqual(level(helper, sword, Enchantments.SMITE), 6, "Smite on runesilver");
        ItemStack netherite = new ItemStack(Items.NETHERITE_SWORD);
        win(player, netherite, 5);
        helper.assertValueEqual(level(helper, netherite, Enchantments.SMITE), 5, "Smite on netherite");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void theLastLevelComesOnce(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = with(helper, BookwildItems.RUNESILVER_SWORD, Enchantments.SHARPNESS, 6);
        sword.enchant(holder(helper, Enchantments.MENDING), 1);
        ItemStack netherite = with(helper, Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 4);
        ItemStack noRune = with(helper, BookwildItems.RUNESILVER_AXE, Enchantments.SHARPNESS, 6);
        Runes.apply(sword);
        Runes.apply(netherite);
        player.getInventory().setItem(0, sword);
        player.getInventory().setItem(1, netherite);
        player.getInventory().setItem(2, noRune);
        helper.assertTrue(LastLevel.give(player), "the first win");
        helper.assertFalse(LastLevel.give(player), "the second win gives nothing");
        helper.assertValueEqual(level(helper, sword, Enchantments.SHARPNESS), 7, "Sharpness on runesilver");
        helper.assertValueEqual(level(helper, sword, Enchantments.MENDING), 1, "Mending gains nothing from a level");
        helper.assertValueEqual(level(helper, netherite, Enchantments.SHARPNESS), 4, "Sharpness on netherite");
        helper.assertValueEqual(level(helper, noRune, Enchantments.SHARPNESS), 6, "Sharpness without a rune");
        ItemStack later = new ItemStack(BookwildItems.RUNESILVER_SWORD);
        win(player, later, 5);
        helper.assertValueEqual(level(helper, later, Enchantments.SMITE), 7, "Smite on a sword made later");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void clashingEnchantmentsGoTogether(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = with(helper, BookwildItems.RUNESILVER_SWORD, Enchantments.SHARPNESS, 5);
        win(player, sword, 1);
        helper.assertValueEqual(level(helper, sword, Enchantments.SMITE), 2, "Smite beside Sharpness");
        ItemStack netherite = with(helper, Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5);
        win(player, netherite, 1);
        helper.assertValueEqual(level(helper, netherite, Enchantments.SMITE), 0, "Smite beside Sharpness on netherite");
        helper.assertFalse(Runesilver.mixes(new ItemStack(BookwildItems.RUNESILVER_PICKAXE), holder(helper, Enchantments.FORTUNE),
                holder(helper, Enchantments.SILK_TOUCH)), "Fortune and Silk Touch stay apart");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void sharpnessHasItsOwnValues(GameTestHelper helper) {
        // What a sword does, and what Sharpness I to VII add to it.
        float[] adds = {1, 1.5F, 2, 2.5F, 3, 5, 7};
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, MIDDLE);
        for (int i = 0; i < adds.length; i++) {
            ItemStack sword = with(helper, BookwildItems.RUNESILVER_SWORD, Enchantments.SHARPNESS, i + 1);
            helper.assertValueEqual(EnchantmentHelper.modifyDamage(helper.getLevel(), sword, husk, husk.damageSources().generic(), 7), 7 + adds[i],
                    "damage with Sharpness " + (i + 1));
        }
        ItemStack netherite = with(helper, Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 6);
        helper.assertValueEqual(EnchantmentHelper.modifyDamage(helper.getLevel(), netherite, husk, husk.damageSources().generic(), 8), 11.5F,
                "Sharpness VI on netherite, from a hammer");
        helper.succeed();
    }

    /** Magic goes through armor but not through Protection, so what is left shows exactly what Protection blocks. */
    private static void assertBlocks(GameTestHelper helper, Map<EquipmentSlot, Item> armor, int level, int pieces, double percent) {
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, MIDDLE);
        armor.entrySet().stream().sorted(Map.Entry.comparingByKey()).limit(pieces)
                .forEach(piece -> husk.setItemSlot(piece.getKey(), with(helper, piece.getValue(), Enchantments.PROTECTION, level)));
        husk.hurtServer(helper.getLevel(), husk.damageSources().magic(), 10);
        double blocked = 100 - (husk.getMaxHealth() - husk.getHealth()) * 10;
        helper.assertTrue(Math.abs(blocked - percent) < 0.01, pieces + " pieces with Protection " + level + " block " + blocked + "%, not " + percent);
        husk.discard();
    }

    @GameTest
    public void protectionHasItsOwnValues(GameTestHelper helper) {
        assertBlocks(helper, RUNESILVER, 4, 4, 64);
        assertBlocks(helper, RUNESILVER, 5, 1, 21.25);
        assertBlocks(helper, RUNESILVER, 5, 3, 63.75);
        assertBlocks(helper, RUNESILVER, 5, 4, 85);
        assertBlocks(helper, RUNESILVER, 6, 1, 22.5);
        assertBlocks(helper, RUNESILVER, 6, 4, 90);
        assertBlocks(helper, NETHERITE, 4, 4, 64);
        assertBlocks(helper, NETHERITE, 6, 4, 80);
        helper.succeed();
    }

    private static ItemStack combine(ServerPlayer player, ItemStack input, ItemStack addition) {
        AnvilMenu anvil = new AnvilMenu(1, player.getInventory(), ContainerLevelAccess.NULL);
        anvil.getSlot(0).set(input);
        anvil.getSlot(1).set(addition);
        return anvil.getSlot(2).getItem();
    }

    @GameTest
    public void anAnvilKeepsHigherLevelsButNeverMakesThem(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Item sword = BookwildItems.RUNESILVER_SWORD;
        ItemStack five = with(helper, sword, Enchantments.SHARPNESS, 5);
        ItemStack six = with(helper, sword, Enchantments.SHARPNESS, 6);
        ItemStack book = with(helper, Items.ENCHANTED_BOOK, Enchantments.SHARPNESS, 5);
        helper.assertValueEqual(level(helper, combine(player, five, book), Enchantments.SHARPNESS), 5, "V and V");
        helper.assertValueEqual(level(helper, combine(player, six, book), Enchantments.SHARPNESS), 6, "VI and a book");
        helper.assertValueEqual(level(helper, combine(player, six, six.copy()), Enchantments.SHARPNESS), 6, "VI and VI");
        helper.assertValueEqual(level(helper, combine(player, five, six), Enchantments.SHARPNESS), 6, "V and VI");
        ItemStack smite = with(helper, Items.ENCHANTED_BOOK, Enchantments.SMITE, 5);
        ItemStack both = combine(player, six, smite);
        helper.assertValueEqual(level(helper, both, Enchantments.SMITE), 5, "Smite from a book beside Sharpness");
        helper.assertValueEqual(level(helper, both, Enchantments.SHARPNESS), 6, "Sharpness beside the new Smite");
        helper.assertTrue(combine(player, with(helper, Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5), smite).isEmpty(), "Netherite doesn't mix");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void theMetalIsAsStrongAsDiamond(GameTestHelper helper) {
        Map<Item, Item> pairs = Map.of(BookwildItems.RUNESILVER_SWORD, Items.DIAMOND_SWORD, BookwildItems.RUNESILVER_AXE, Items.DIAMOND_AXE,
                BookwildItems.RUNESILVER_SPEAR, Items.DIAMOND_SPEAR, BookwildItems.RUNESILVER_PICKAXE, Items.DIAMOND_PICKAXE,
                BookwildItems.RUNESILVER_SHOVEL, Items.DIAMOND_SHOVEL, BookwildItems.RUNESILVER_HOE, Items.DIAMOND_HOE,
                BookwildItems.RUNESILVER_HELMET, Items.DIAMOND_HELMET, BookwildItems.RUNESILVER_CHESTPLATE, Items.DIAMOND_CHESTPLATE,
                BookwildItems.RUNESILVER_LEGGINGS, Items.DIAMOND_LEGGINGS, BookwildItems.RUNESILVER_BOOTS, Items.DIAMOND_BOOTS);
        pairs.forEach((runesilver, diamond) -> {
            for (DataComponentType<?> component : List.of(DataComponents.ATTRIBUTE_MODIFIERS, DataComponents.MAX_DAMAGE, DataComponents.KINETIC_WEAPON)) {
                // Only spears have the last one.
                helper.assertTrue(Objects.equals(new ItemStack(runesilver).get(component), new ItemStack(diamond).get(component)),
                        component + " of " + runesilver);
            }
        });
        helper.succeed();
    }
}
