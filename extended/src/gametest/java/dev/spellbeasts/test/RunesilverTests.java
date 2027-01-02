package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.gravemare.GravemareModule;
import dev.spellbeasts.bookwild.BookwildItems;
import dev.spellbeasts.bookwild.CaveBlocks;
import dev.spellbeasts.bookwild.RunerootBlock;
import dev.spellbeasts.rune.Prize;
import dev.spellbeasts.rune.Rewards;
import dev.spellbeasts.rune.Runes;
import dev.spellbeasts.runesilver.EnchantmentStats;
import dev.spellbeasts.runesilver.LastLevel;
import dev.spellbeasts.runesilver.Runesilver;
import dev.spellbeasts.runesilver.RunesilverTridentItem;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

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

    private static final Map<Item, Item> FROM_DIAMOND = Map.of(Items.DIAMOND_SWORD, BookwildItems.RUNESILVER_SWORD, Items.DIAMOND_AXE, BookwildItems.RUNESILVER_AXE,
            Items.DIAMOND_SPEAR, BookwildItems.RUNESILVER_SPEAR, Items.DIAMOND_PICKAXE, BookwildItems.RUNESILVER_PICKAXE,
            Items.DIAMOND_SHOVEL, BookwildItems.RUNESILVER_SHOVEL, Items.DIAMOND_HOE, BookwildItems.RUNESILVER_HOE,
            Items.DIAMOND_HELMET, BookwildItems.RUNESILVER_HELMET, Items.DIAMOND_CHESTPLATE, BookwildItems.RUNESILVER_CHESTPLATE,
            Items.DIAMOND_LEGGINGS, BookwildItems.RUNESILVER_LEGGINGS, Items.DIAMOND_BOOTS, BookwildItems.RUNESILVER_BOOTS);

    /** What each of these is made with, and what comes out. Roots are for what is made of wood. */
    private record Upgrade(Item from, Item with, Item to) {
    }

    private static final List<Upgrade> WEAPONS = List.of(new Upgrade(Items.TRIDENT, BookwildItems.RUNESILVER_INGOT, BookwildItems.RUNESILVER_TRIDENT),
            new Upgrade(Items.MACE, BookwildItems.RUNESILVER_INGOT, BookwildItems.RUNESILVER_MACE),
            new Upgrade(Items.BOW, CaveBlocks.RUNEROOT.asItem(), BookwildItems.RUNEROOT_BOW),
            new Upgrade(Items.CROSSBOW, CaveBlocks.RUNEROOT.asItem(), BookwildItems.RUNEROOT_CROSSBOW),
            new Upgrade(Items.SHIELD, CaveBlocks.RUNEROOT.asItem(), BookwildItems.RUNESILVER_SHIELD));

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
    public void theLastLevelRaisesTheLimitOfAllGear(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack old = with(helper, BookwildItems.RUNESILVER_SWORD, Enchantments.SMITE, 2);
        old.enchant(holder(helper, Enchantments.SHARPNESS), 6);
        ItemStack noRune = with(helper, BookwildItems.RUNESILVER_AXE, Enchantments.SHARPNESS, 2);
        Runes.apply(old);
        player.getInventory().setItem(0, old);
        player.getInventory().setItem(1, noRune);
        helper.assertTrue(LastLevel.give(player), "the first win");
        helper.assertFalse(LastLevel.give(player), "the second win gives nothing");
        helper.assertValueEqual(level(helper, old, Enchantments.SMITE), 5, "The win gives three levels");
        helper.assertValueEqual(level(helper, old, Enchantments.SHARPNESS), 7, "but no more than the new limit");
        helper.assertValueEqual(level(helper, noRune, Enchantments.SHARPNESS), 2, "and nothing without a rune");
        win(player, old, 3);
        helper.assertValueEqual(level(helper, old, Enchantments.SMITE), 7, "Smite on runesilver");
        ItemStack netherite = new ItemStack(Items.NETHERITE_SWORD);
        win(player, netherite, 5);
        helper.assertValueEqual(level(helper, netherite, Enchantments.SMITE), 6, "Smite on netherite");
        ItemStack book = with(helper, Items.ENCHANTED_BOOK, Enchantments.SMITE, 4);
        win(player, book, 2);
        helper.assertValueEqual(level(helper, book, Enchantments.SMITE), 5, "Smite on a book");
        helper.assertValueEqual(Runesilver.highest(old, holder(helper, Enchantments.MENDING)), 1, "Mending gains nothing from a level");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void fortuneAndSilkTouchShareAPickaxe(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack pickaxe = combine(player, with(helper, BookwildItems.RUNESILVER_PICKAXE, Enchantments.FORTUNE, 4),
                with(helper, Items.ENCHANTED_BOOK, Enchantments.SILK_TOUCH, 1));
        helper.assertValueEqual(level(helper, pickaxe, Enchantments.FORTUNE), 4, "Fortune beside Silk Touch");
        helper.assertValueEqual(level(helper, pickaxe, Enchantments.SILK_TOUCH), 1, "Silk Touch beside Fortune");
        player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
        BlockPos ore = new BlockPos(5, 2, 5);
        for (int i = 0; i < 10; i++) {
            helper.setBlock(ore, Blocks.DIAMOND_ORE);
            player.gameMode.destroyBlock(helper.absolutePos(ore));
        }
        int diamonds = Fixtures.count(helper, Items.DIAMOND);
        helper.assertTrue(diamonds > 10, "Fortune should give more than 10 diamonds from 10 ores, not " + diamonds);
        helper.assertValueEqual(Fixtures.count(helper, Items.DIAMOND_ORE), 0, "ores without sneaking");
        player.setShiftKeyDown(true);
        helper.setBlock(ore, Blocks.DIAMOND_ORE);
        player.gameMode.destroyBlock(helper.absolutePos(ore));
        helper.assertValueEqual(Fixtures.count(helper, Items.DIAMOND_ORE), 1, "ores while sneaking");
        helper.assertValueEqual(Fixtures.count(helper, Items.DIAMOND), diamonds, "diamonds after sneaking");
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
                "Sharpness VI on netherite, by the game's count");
        helper.succeed();
    }

    /** The number that the tooltip starts with. */
    private static double stat(GameTestHelper helper, ItemStack stack, ResourceKey<Enchantment> key) {
        var text = EnchantmentStats.describe(stack, holder(helper, key), level(helper, stack, key));
        return Double.parseDouble((String) ((TranslatableContents) text.getContents()).getArgs()[0]);
    }

    @GameTest
    public void tooltipsTellTheRealNumbers(GameTestHelper helper) {
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, MIDDLE);
        var sources = husk.damageSources();
        for (int level = 1; level <= 7; level++) {
            for (Item item : List.of(BookwildItems.RUNESILVER_SWORD, Items.NETHERITE_SWORD)) {
                for (var key : List.of(Enchantments.SHARPNESS, Enchantments.SMITE)) {
                    ItemStack sword = with(helper, item, key, level);
                    helper.assertValueEqual(stat(helper, sword, key),
                            (double) EnchantmentHelper.modifyDamage(helper.getLevel(), sword, husk, sources.generic(), 0), key + " " + level + " on " + item);
                }
            }
            for (Item item : List.of(BookwildItems.RUNESILVER_BOOTS, Items.NETHERITE_BOOTS)) {
                var against = Map.of(Enchantments.PROTECTION, sources.magic(), Enchantments.FIRE_PROTECTION, sources.lava(),
                        Enchantments.FEATHER_FALLING, sources.fall());
                for (var one : against.entrySet()) {
                    ItemStack boots = with(helper, item, one.getKey(), level);
                    husk.setItemSlot(EquipmentSlot.FEET, boots);
                    double blocks = 4 * EnchantmentHelper.getDamageProtection(helper.getLevel(), husk, one.getValue());
                    helper.assertTrue(Math.abs(stat(helper, boots, one.getKey()) - blocks) < 0.01, one.getKey() + " " + level + " on " + item + " blocks " + blocks);
                }
            }
        }
        helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements().filter(one -> one.key().identifier().getNamespace().equals("minecraft"))
                .forEach(one -> helper.assertTrue(EnchantmentStats.describe(new ItemStack(Items.DIAMOND_SWORD), one, 1) != null, "no stats for " + one.key()));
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
        ItemStack netherite = with(helper, Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 6);
        helper.assertValueEqual(level(helper, combine(player, netherite, book), Enchantments.SHARPNESS), 6, "Netherite keeps the level of the last win");
        helper.assertValueEqual(level(helper, combine(player, new ItemStack(Items.NETHERITE_SWORD), with(helper, Items.ENCHANTED_BOOK, Enchantments.SHARPNESS, 6)),
                Enchantments.SHARPNESS), 5, "but takes none from a book");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void theMetalIsAsStrongAsDiamond(GameTestHelper helper) {
        FROM_DIAMOND.forEach((diamond, runesilver) -> {
            for (DataComponentType<?> component : List.of(DataComponents.ATTRIBUTE_MODIFIERS, DataComponents.MAX_DAMAGE, DataComponents.KINETIC_WEAPON)) {
                // Only spears have the last one.
                helper.assertTrue(Objects.equals(new ItemStack(runesilver).get(component), new ItemStack(diamond).get(component)),
                        component + " of " + runesilver);
            }
        });
        helper.succeed();
    }

    private static ItemStack smith(GameTestHelper helper, Item template, ItemStack gear, Item ingot) {
        SmithingRecipeInput input = new SmithingRecipeInput(new ItemStack(template), gear, new ItemStack(ingot));
        return helper.getLevel().getServer().getRecipeManager().getRecipeFor(RecipeType.SMITHING, input, helper.getLevel())
                .map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    @GameTest
    public void aRunesilverUpgradeTurnsDiamondIntoRunesilver(GameTestHelper helper) {
        Item ingot = BookwildItems.RUNESILVER_INGOT;
        FROM_DIAMOND.forEach((diamond, runesilver) -> {
            ItemStack worn = with(helper, diamond, Enchantments.UNBREAKING, 3);
            worn.setDamageValue(50);
            ItemStack upgraded = smith(helper, BookwildItems.RUNESILVER_UPGRADE, worn, ingot);
            helper.assertTrue(upgraded.is(runesilver), runesilver + " from " + diamond + ", not " + upgraded);
            helper.assertValueEqual(level(helper, upgraded, Enchantments.UNBREAKING), 3, "enchantment kept on " + runesilver);
            helper.assertValueEqual(upgraded.getDamageValue(), 50, "wear of " + runesilver);
            helper.assertFalse(Runes.isRuned(upgraded), "It has nothing to do with runes");
        });
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        helper.assertTrue(smith(helper, Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, sword, ingot).isEmpty(), "The netherite upgrade is only for netherite");
        helper.assertTrue(smith(helper, BookwildItems.RUNESILVER_UPGRADE, sword, Items.NETHERITE_INGOT).isEmpty(), "and the runesilver one only for runesilver");
        for (Item other : List.of(Items.IRON_SWORD, Items.NETHERITE_SWORD)) {
            helper.assertTrue(smith(helper, BookwildItems.RUNESILVER_UPGRADE, new ItemStack(other), ingot).isEmpty(), "Only diamond, not " + other);
        }
        helper.assertValueEqual(new ItemStack(BookwildItems.RUNESILVER_UPGRADE).getHoverName().getString(), "Runesilver Upgrade", "name");
        helper.assertValueEqual(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE).getHoverName().getString(), "Netherite Upgrade", "the game's own name");
        helper.succeed();
    }

    @GameTest
    public void weaponsAreUpgradedWithAnIngotOrARuneroot(GameTestHelper helper) {
        for (Upgrade one : WEAPONS) {
            ItemStack worn = with(helper, one.from, Enchantments.UNBREAKING, 3);
            worn.setDamageValue(50);
            ItemStack upgraded = smith(helper, BookwildItems.RUNESILVER_UPGRADE, worn, one.with);
            helper.assertTrue(upgraded.is(one.to), one.to + " from " + one.from + ", not " + upgraded);
            helper.assertValueEqual(level(helper, upgraded, Enchantments.UNBREAKING), 3, "enchantment kept on " + one.to);
            helper.assertValueEqual(upgraded.getDamageValue(), 50, "wear of " + one.to);
            Item other = one.with == CaveBlocks.RUNEROOT.asItem() ? BookwildItems.RUNESILVER_INGOT : CaveBlocks.RUNEROOT.asItem();
            helper.assertTrue(smith(helper, BookwildItems.RUNESILVER_UPGRADE, worn, other).isEmpty(), one.from + " needs " + one.with + ", not " + other);
            for (DataComponentType<?> component : List.of(DataComponents.ATTRIBUTE_MODIFIERS, DataComponents.MAX_DAMAGE, DataComponents.TOOL, DataComponents.WEAPON,
                    DataComponents.BLOCKS_ATTACKS, DataComponents.BREAK_SOUND, DataComponents.EQUIPPABLE)) {
                helper.assertTrue(Objects.equals(new ItemStack(one.to).get(component), new ItemStack(one.from).get(component)), component + " of " + one.to);
            }
            // Every enchantment that the game allows on the old one goes on the new one.
            helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements().filter(enchantment -> enchantment.key().identifier().getNamespace().equals("minecraft"))
                    .forEach(enchantment -> helper.assertValueEqual(enchantment.value().canEnchant(new ItemStack(one.to)), enchantment.value().canEnchant(new ItemStack(one.from)),
                            enchantment.key() + " on " + one.to));
        }
        helper.succeed();
    }

    @GameTest
    public void runerootSticksOfOlderVersionsAreRuneroots(GameTestHelper helper) {
        JsonObject saved = new JsonObject();
        saved.addProperty("id", "spellbeasts:runeroot_stick");
        saved.addProperty("count", 5);
        ItemStack loaded = ItemStack.CODEC.parse(helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE), saved).getOrThrow();
        helper.assertTrue(loaded.is(CaveBlocks.RUNEROOT.asItem()) && loaded.getCount() == 5, "5 roots, not " + loaded);
        helper.assertTrue(new ItemStack(BookwildItems.RUNEROOT_BOW).isValidRepairItem(loaded), "They repair a bow");
        helper.succeed();
    }

    @GameTest
    public void weaponsGoPastTheMaximumToo(GameTestHelper helper) {
        Map<ResourceKey<Enchantment>, Item> weapons = Map.of(Enchantments.POWER, BookwildItems.RUNEROOT_BOW, Enchantments.QUICK_CHARGE, BookwildItems.RUNEROOT_CROSSBOW,
                Enchantments.LOYALTY, BookwildItems.RUNESILVER_TRIDENT, Enchantments.DENSITY, BookwildItems.RUNESILVER_MACE,
                Enchantments.UNBREAKING, BookwildItems.RUNESILVER_SHIELD);
        weapons.forEach((key, item) -> helper.assertValueEqual(Runesilver.highest(new ItemStack(item), holder(helper, key)), holder(helper, key).value().getMaxLevel() + 2,
                key + " on " + item));
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack bow = combine(player, with(helper, BookwildItems.RUNEROOT_BOW, Enchantments.INFINITY, 1), with(helper, Items.ENCHANTED_BOOK, Enchantments.MENDING, 1));
        helper.assertValueEqual(level(helper, bow, Enchantments.MENDING), 1, "Mending beside Infinity");
        helper.assertValueEqual(level(helper, bow, Enchantments.INFINITY), 1, "Infinity beside Mending");
        // Quick Charge takes a quarter of a second off for each level, so the last one leaves nothing.
        int[] ticks = {20, 15, 10, 5, 1};
        for (int i = 0; i < ticks.length; i++) {
            ItemStack crossbow = with(helper, BookwildItems.RUNEROOT_CROSSBOW, Enchantments.QUICK_CHARGE, i + 1);
            helper.assertValueEqual(CrossbowItem.getChargeDuration(crossbow, player), ticks[i], "ticks with Quick Charge " + (i + 1));
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Holds the trident ready for a second and lets go. Returns whether it flies, or null if the player can't even raise it. */
    private static @Nullable Boolean isThrown(GameTestHelper helper, ServerPlayer player, ItemStack trident) {
        player.setItemInHand(InteractionHand.MAIN_HAND, trident);
        player.stopUsingItem();
        trident.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        if (!player.isUsingItem()) {
            return null;
        }
        trident.releaseUsing(helper.getLevel(), player, trident.getUseDuration(player) - 20);
        player.stopUsingItem();
        List<ThrownTrident> flying = helper.getLevel().getEntitiesOfClass(ThrownTrident.class, player.getBoundingBox().inflate(4));
        flying.forEach(one -> helper.assertTrue(RunesilverTridentItem.isRunesilver(one), "It looks like runesilver in the air"));
        flying.forEach(ThrownTrident::discard);
        return !flying.isEmpty();
    }

    @GameTest
    public void riptideGoesWithLoyalty(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack both = combine(player, with(helper, BookwildItems.RUNESILVER_TRIDENT, Enchantments.RIPTIDE, 3), with(helper, Items.ENCHANTED_BOOK, Enchantments.LOYALTY, 3));
        helper.assertValueEqual(level(helper, both, Enchantments.LOYALTY), 3, "Loyalty beside Riptide");
        ItemStack riptide = with(helper, BookwildItems.RUNESILVER_TRIDENT, Enchantments.RIPTIDE, 3);
        helper.assertValueEqual(isThrown(helper, player, both.copy()), true, "With both, it is thrown where it is dry");
        helper.assertTrue(isThrown(helper, player, riptide.copy()) == null, "With only Riptide it does nothing where it is dry, as in the game");
        helper.setBlock(BlockPos.containing(MIDDLE), Blocks.WATER);
        Fixtures.tick(player, 2);
        helper.assertTrue(player.isInWater(), "The player should be in water");
        helper.assertValueEqual(isThrown(helper, player, both.copy()), false, "In water it pulls the player along");
        player.setShiftKeyDown(true);
        helper.assertValueEqual(isThrown(helper, player, both.copy()), true, "but not while sneaking");
        helper.assertValueEqual(isThrown(helper, player, riptide.copy()), false, "With only Riptide, sneaking changes nothing");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void rootedRockIsMinedLikeRunesilverOre(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BlockPos rock = new BlockPos(5, 2, 5);
        for (ItemStack tool : List.of(new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.NETHERITE_AXE), new ItemStack(Items.NETHERITE_PICKAXE),
                new ItemStack(BookwildItems.RUNESILVER_PICKAXE), with(helper, Items.NETHERITE_PICKAXE, Enchantments.SILK_TOUCH, 1))) {
            helper.setBlock(rock, CaveBlocks.ROOTED_ROCK);
            player.setItemInHand(InteractionHand.MAIN_HAND, tool);
            player.gameMode.destroyBlock(helper.absolutePos(rock));
        }
        helper.assertValueEqual(Fixtures.count(helper, CaveBlocks.RUNEROOT.asItem()), 2, "roots, one from netherite and one from runesilver");
        helper.assertValueEqual(Fixtures.count(helper, CaveBlocks.ROOTED_ROCK.asItem()), 1, "blocks, only with Silk Touch");
        for (int i = 0; i < 20; i++) {
            helper.setBlock(rock, CaveBlocks.ROOTED_ROCK);
            player.setItemInHand(InteractionHand.MAIN_HAND, with(helper, Items.NETHERITE_PICKAXE, Enchantments.FORTUNE, 3));
            player.gameMode.destroyBlock(helper.absolutePos(rock));
        }
        int more = Fixtures.count(helper, CaveBlocks.RUNEROOT.asItem()) - 2;
        helper.assertTrue(more > 20, "Fortune should give more than 20 roots from 20 blocks, not " + more);
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void rootsInTheRockJoin(GameTestHelper helper) {
        BlockPos low = new BlockPos(5, 2, 5);
        for (int i = 0; i < 3; i++) {
            helper.setBlock(low.above(i), CaveBlocks.ROOTED_ROCK);
        }
        assertJoined(helper, low, true, false);
        assertJoined(helper, low.above(), true, true);
        assertJoined(helper, low.above(2), false, true);
        helper.setBlock(low.above(), Blocks.AIR);
        assertJoined(helper, low, false, false);
        assertJoined(helper, low.above(2), false, false);
        helper.succeed();
    }

    private static void assertJoined(GameTestHelper helper, BlockPos pos, boolean up, boolean down) {
        helper.assertBlockProperty(pos, BlockStateProperties.UP, up);
        helper.assertBlockProperty(pos, BlockStateProperties.DOWN, down);
    }

    /** Uses a runeroot on one side of a block, as a right click does. */
    private static void put(GameTestHelper helper, ServerPlayer player, BlockPos on, Direction side) {
        BlockPos pos = helper.absolutePos(on);
        ItemStack root = new ItemStack(CaveBlocks.RUNEROOT);
        player.setItemInHand(InteractionHand.MAIN_HAND, root);
        root.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos).relative(side, 0.5), side, pos, false)));
    }

    @GameTest
    public void placedRunerootBreaksLikePlanks(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BlockPos pos = helper.absolutePos(new BlockPos(5, 2, 5));
        for (Item tool : List.of(Items.AIR, Items.DIAMOND_AXE, Items.DIAMOND_PICKAXE, Items.SHEARS)) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(tool));
            float root = CaveBlocks.RUNEROOT.defaultBlockState().getDestroyProgress(player, helper.getLevel(), pos);
            helper.assertValueEqual(root, Blocks.OAK_PLANKS.defaultBlockState().getDestroyProgress(player, helper.getLevel(), pos), "part broken in a tick with " + tool);
            helper.assertTrue(player.hasCorrectToolForDrops(CaveBlocks.RUNEROOT.defaultBlockState()), "It drops with " + tool);
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void runerootHangsOnWalls(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        // A wall of two blocks that hangs in the air, and a root on each, and one more below where the wall has ended.
        BlockPos wall = new BlockPos(5, 5, 5), root = wall.north();
        helper.setBlock(wall, Blocks.STONE);
        helper.setBlock(wall.below(), Blocks.STONE);
        put(helper, player, wall, Direction.NORTH);
        put(helper, player, wall.below(), Direction.NORTH);
        put(helper, player, root.below(), Direction.DOWN);
        for (int i = 0; i < 3; i++) {
            helper.assertBlockPresent(CaveBlocks.RUNEROOT, root.below(i));
            helper.assertBlockProperty(root.below(i), RunerootBlock.FACING, Direction.NORTH);
            assertJoined(helper, root.below(i), i > 0, i < 2);
        }
        put(helper, player, wall, Direction.UP);
        helper.assertBlockProperty(wall.above(), RunerootBlock.FACING, Direction.UP);
        // Without the wall all of them drop.
        helper.setBlock(wall, Blocks.AIR);
        helper.setBlock(wall.below(), Blocks.AIR);
        helper.runAfterDelay(5, () -> {
            helper.assertBlockNotPresent(CaveBlocks.RUNEROOT, root);
            helper.assertBlockNotPresent(CaveBlocks.RUNEROOT, root.below(2));
            helper.assertValueEqual(Fixtures.count(helper, CaveBlocks.RUNEROOT.asItem()), 4, "roots that dropped");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void dungeonsOfTheBookwildHoldRunesilverUpgrades(GameTestHelper helper) {
        LootParams params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
        LootTable chest = helper.getLevel().getServer().reloadableRegistries()
                .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id("chests/archivist_ruin")));
        int found = 0;
        for (int i = 1; i <= 100; i++) {
            List<ItemStack> loot = chest.getRandomItems(params, i);
            helper.assertTrue(loot.stream().anyMatch(stack -> !stack.is(BookwildItems.RUNESILVER_UPGRADE)), "The chest holds its usual things too");
            found += loot.stream().filter(stack -> stack.is(BookwildItems.RUNESILVER_UPGRADE)).mapToInt(ItemStack::getCount).sum();
        }
        helper.assertTrue(found > 30 && found < 70, "About every second chest holds one, not " + found + " of 100");
        helper.succeed();
    }
}
