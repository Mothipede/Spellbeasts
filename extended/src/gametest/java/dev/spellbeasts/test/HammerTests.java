package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.bookwild.BookwildItems;
import dev.spellbeasts.config.ExtendedConfig;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.hammer.BlockTiers;
import dev.spellbeasts.hammer.EnchantingOffers;
import dev.spellbeasts.hammer.HammersModule;
import dev.spellbeasts.hammer.Tempering;
import dev.spellbeasts.hammer.TieredBlock;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.ExtendedItems;
import io.netty.buffer.Unpooled;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/**
 * What each hammer does and what each tier changes. Tiers count for the whole world, so every test sets the ones it needs,
 * does its work in the same tick and puts them back.
 */
public final class HammerTests {
    private static final BeastType<?> WOLF = EmberwolfModule.TYPE;
    private static final BlockPos TABLE = new BlockPos(4, 2, 4);

    // Hammers

    @GameTest
    public void elderHammerRaisesOneKind(GameTestHelper helper) {
        tiers(helper, 0, 0, 0, 0);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        helper.assertTrue(strike(helper, player, HammersModule.OLD_CINDER, Blocks.ANVIL), "The first blow uses up the hammer");
        assertTiers(helper, 1, 0, 0, 0);
        helper.assertTrue(Fixtures.has(player, "everyone_heard_that"), "Advancement");
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "The blow must not open the anvil");
        helper.assertTrue(strike(helper, player, HammersModule.LONG_THUNDER, Blocks.DAMAGED_ANVIL), "A worn anvil counts too");
        assertTiers(helper, 2, 0, 0, 0);
        helper.assertFalse(strike(helper, player, HammersModule.THE_QUIET_ONE, Blocks.ANVIL), "A finished kind doesn't use up the hammer");
        assertTiers(helper, 2, 0, 0, 0);
        strike(helper, player, HammersModule.GRANDMOTHER_SHELL, Blocks.SMITHING_TABLE);
        strike(helper, player, HammersModule.GRANDMOTHER_SHELL, Blocks.ENCHANTING_TABLE);
        strike(helper, player, HammersModule.GRANDMOTHER_SHELL, Blocks.GRINDSTONE);
        assertTiers(helper, 2, 1, 1, 1);
        helper.assertFalse(strike(helper, player, HammersModule.OLD_CINDER, Blocks.STONE), "Other blocks don't take a hammer");
        finish(helper, player);
    }

    @GameTest
    public void hundredhideHammerRaisesAll(GameTestHelper helper) {
        tiers(helper, 1, 0, 2, 0);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        helper.assertTrue(strike(helper, player, HammersModule.HUNDREDHIDE, Blocks.ENCHANTING_TABLE), "Used up: other kinds can still rise");
        assertTiers(helper, 2, 1, 2, 1);
        helper.assertTrue(strike(helper, player, HammersModule.HUNDREDHIDE, Blocks.GRINDSTONE), "Used up again");
        assertTiers(helper, 2, 2, 2, 2);
        helper.assertFalse(strike(helper, player, HammersModule.HUNDREDHIDE, Blocks.GRINDSTONE), "Everything is finished");
        finish(helper, player);
    }

    /** The restart itself is in {@link HammerPictures}, because only a client test can close a world and open it again. */
    @GameTest
    public void tiersReachThoseWhoJoinLater(GameTestHelper helper) {
        tiers(helper, 2, 1, 0, 1);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BlockTiers.Sync joined = Fixtures.sent(player, BlockTiers.Sync.class).getLast();
        helper.assertValueEqual(joined.tiers().get(TieredBlock.ANVIL), 2, "anvil tier sent at the join");
        helper.assertValueEqual(joined.tiers().get(TieredBlock.SMITHING_TABLE), 1, "smithing tier sent at the join");
        BlockTiers.set(helper.getLevel().getServer(), TieredBlock.GRINDSTONE, 2);
        BlockTiers.Sync changed = Fixtures.sent(player, BlockTiers.Sync.class).getLast();
        helper.assertValueEqual(changed.tiers().get(TieredBlock.GRINDSTONE), 2, "grindstone tier sent after a change");
        RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        BlockTiers.Sync.STREAM_CODEC.encode(wire, changed);
        helper.assertValueEqual(BlockTiers.Sync.STREAM_CODEC.decode(wire), changed, "tiers after the network");
        // The client's half: what it does with that packet, and when it leaves the server again.
        BlockTiers.forget();
        helper.assertFalse(BlockTiers.isKnown(), "Nothing is known without the packet");
        assertTiers(helper, 0, 0, 0, 0);
        changed.receive();
        helper.assertTrue(BlockTiers.isKnown(), "Known after the packet");
        assertTiers(helper, 2, 1, 0, 2);
        finish(helper, player);
    }

    // Anvil

    @GameTest
    public void anvilTierOne(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.giveExperienceLevels(100);
        ItemStack worked = new ItemStack(Items.DIAMOND_SWORD);
        worked.set(DataComponents.REPAIR_COST, 63);
        ItemStack book = book(helper, Enchantments.SHARPNESS, 3);

        tiers(helper, 0, 0, 0, 0);
        helper.assertTrue(AnvilBlock.damage(Blocks.ANVIL.defaultBlockState()).is(Blocks.CHIPPED_ANVIL), "Vanilla anvils wear");
        helper.assertTrue(combine(helper, player, worked, book).isEmpty(), "Vanilla: Too Expensive");

        tiers(helper, 1, 0, 0, 0);
        helper.assertTrue(AnvilBlock.damage(Blocks.ANVIL.defaultBlockState()).is(Blocks.ANVIL), "Never wears");
        helper.assertTrue(AnvilBlock.damage(Blocks.DAMAGED_ANVIL.defaultBlockState()).is(Blocks.DAMAGED_ANVIL), "Never breaks");
        helper.assertValueEqual(level(helper, combine(helper, player, worked, book), Enchantments.SHARPNESS), 3, "level on the expensive sword");
        int cost = ((AnvilMenu) player.containerMenu).getCost();
        helper.assertTrue(cost > 40, "The price is still the real one, got " + cost);
        player.containerMenu.clicked(2, 0, ContainerInput.PICKUP, player);
        helper.assertTrue(player.containerMenu.getCarried().is(Items.DIAMOND_SWORD), "The player gets the sword");
        helper.assertValueEqual(player.experienceLevel, 100 - cost, "levels left");
        helper.assertTrue(helper.getBlockState(TABLE).is(Blocks.ANVIL), "The anvil is as new");

        ItemStack pumpkins = new ItemStack(Items.CARVED_PUMPKIN, 2);
        helper.assertTrue(combine(helper, player, pumpkins, book(helper, Enchantments.BINDING_CURSE, 1)).isEmpty(), "One book must not enchant a stack");
        helper.assertValueEqual(level(helper, combine(helper, player, book, book), Enchantments.SHARPNESS), 4, "two books below the limit");
        ItemStack best = book(helper, Enchantments.SHARPNESS, 5);
        helper.assertValueEqual(level(helper, combine(helper, player, best, best), Enchantments.SHARPNESS), 5, "tier 1 stops at the limit");
        finish(helper, player);
    }

    @GameTest
    public void anvilTierTwo(GameTestHelper helper) {
        tiers(helper, 2, 0, 0, 0);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sharp = book(helper, Enchantments.SHARPNESS, 5);
        ItemStack sharper = combine(helper, player, sharp, sharp);
        helper.assertValueEqual(level(helper, sharper, Enchantments.SHARPNESS), 6, "two books at the limit");
        helper.assertValueEqual(level(helper, combine(helper, player, sharper, sharper), Enchantments.SHARPNESS), 6, "never two past the limit");

        ItemStack sword = combine(helper, player, new ItemStack(Items.IRON_SWORD), sharper);
        helper.assertValueEqual(level(helper, sword, Enchantments.SHARPNESS), 6, "the book on a sword");
        ItemStack looting = book(helper, Enchantments.LOOTING, 3);
        ItemStack both = combine(helper, player, sword, looting);
        helper.assertValueEqual(level(helper, both, Enchantments.SHARPNESS), 6, "stays when something else is added");
        helper.assertValueEqual(level(helper, both, Enchantments.LOOTING), 3, "the other enchantment");
        ItemStack moreLooting = combine(helper, player, looting, looting);
        helper.assertValueEqual(level(helper, moreLooting, Enchantments.LOOTING), 4, "two Looting books at the limit");
        helper.assertTrue(combine(helper, player, sword, moreLooting).isEmpty(), "Only one past its limit; nothing is made, so nothing is lost");
        helper.assertValueEqual(level(helper, combine(helper, player, sword, sharp), Enchantments.SHARPNESS), 6, "a lesser book doesn't lower it");

        ItemStack normal = new ItemStack(Items.IRON_SWORD);
        normal.enchant(holder(helper, Enchantments.SHARPNESS), 5);
        helper.assertValueEqual(level(helper, combine(helper, player, normal, sharp), Enchantments.SHARPNESS), 5, "only two books go past the limit");
        ItemStack mending = book(helper, Enchantments.MENDING, 1);
        helper.assertValueEqual(level(helper, combine(helper, player, mending, mending), Enchantments.MENDING), 1, "one level is all there is");
        finish(helper, player);
    }

    @GameTest
    public void beastsAndTemperingAreNotUsedUp(GameTestHelper helper) {
        tiers(helper, 0, 1, 0, 0);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack plain = new ItemStack(Items.NETHERITE_SWORD);
        plain.setDamageValue(1000);
        ItemStack tempered = smith(helper, player, BookwildItems.RUNESILVER_INGOT, plain, Items.NETHERITE_INGOT);
        ItemStack wild = plain.copy();
        BeastItems.put(wild, new BoundBeast(WOLF, 3));
        for (Block block : List.of(Blocks.ANVIL, Blocks.GRINDSTONE)) {
            helper.assertTrue(put(helper, player, block, plain, wild).isEmpty(), "Would lose the beast");
            helper.assertTrue(put(helper, player, block, plain, tempered).isEmpty(), "Would lose the tempering");
            helper.assertValueEqual(BeastItems.level(put(helper, player, block, wild, plain), WOLF.id()), 3, "beast in the kept sword");
            helper.assertTrue(Tempering.isTempered(put(helper, player, block, tempered, plain)), "The kept sword stays tempered");
        }
        RecipeManager recipes = helper.getLevel().getServer().getRecipeManager();
        helper.assertTrue(recipes.getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(2, 1, List.of(plain, plain)), helper.getLevel()).isPresent(),
                "The crafting grid joins plain swords");
        helper.assertFalse(recipes.getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(2, 1, List.of(tempered, plain)), helper.getLevel()).isPresent(),
                "The crafting grid would lose the tempering");
        finish(helper, player);
    }

    // Smithing table

    @GameTest
    public void smithingTable(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = ExtendedFixtures.with(Items.NETHERITE_SWORD, WOLF, 3);
        sword.enchant(holder(helper, Enchantments.SHARPNESS), 4);
        sword.setDamageValue(100);
        tiers(helper, 0, 0, 0, 0);
        helper.assertTrue(smith(helper, player, BookwildItems.RUNESILVER_INGOT, sword, Items.NETHERITE_INGOT).isEmpty(), "Needs tier 1");
        ItemStack runesilver = new ItemStack(BookwildItems.RUNESILVER_INGOT);
        ItemStack netherite = new ItemStack(Items.NETHERITE_INGOT);
        helper.assertTrue(Tempering.refusal(runesilver, sword, netherite) != null, "The screen says what is missing");
        helper.assertTrue(Tempering.refusal(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE), new ItemStack(Items.DIAMOND_SWORD), netherite) == null,
                "but not about other recipes");

        tiers(helper, 0, 1, 0, 0);
        helper.assertTrue(Tempering.refusal(runesilver, sword, netherite) == null, "Nothing is missing at tier 1");
        int usualPlaces = BeastItems.capacity(sword);
        ItemStack tempered = smith(helper, player, BookwildItems.RUNESILVER_INGOT, sword, Items.NETHERITE_INGOT);
        helper.assertValueEqual(tempered.getMaxDamage(), Math.round(sword.getMaxDamage() * 1.25F), "durability");
        helper.assertValueEqual(tempered.getDamageValue(), 100, "wear");
        helper.assertValueEqual(attribute(tempered, EquipmentSlot.MAINHAND, true) - attribute(sword, EquipmentSlot.MAINHAND, true), 1.0, "attack damage");
        helper.assertValueEqual(level(helper, tempered, Enchantments.SHARPNESS), 4, "enchantment");
        helper.assertValueEqual(BeastItems.level(tempered, WOLF.id()), 3, "beast");
        helper.assertValueEqual(BeastItems.capacity(tempered), usualPlaces, "places at tier 1");
        player.containerMenu.clicked(3, 0, ContainerInput.PICKUP, player);
        for (int slot = 0; slot < 3; slot++) {
            helper.assertFalse(player.containerMenu.getSlot(slot).hasItem(), "One of each is used up, slot " + slot);
        }
        AbstractContainerMenu again = open(helper, player, Blocks.SMITHING_TABLE);
        again.getSlot(0).set(new ItemStack(BookwildItems.RUNESILVER_INGOT));
        again.getSlot(1).set(tempered.copy());
        again.getSlot(2).set(new ItemStack(Items.NETHERITE_INGOT));
        helper.assertFalse(again.getSlot(3).hasItem(), "Only once");
        again.getSlot(1).set(new ItemStack(Items.DIAMOND_SWORD));
        helper.assertFalse(again.getSlot(3).hasItem(), "Not diamond");

        ItemStack boots = new ItemStack(Items.NETHERITE_BOOTS);
        ItemStack temperedBoots = smith(helper, player, BookwildItems.RUNESILVER_INGOT, boots, Items.NETHERITE_INGOT);
        helper.assertValueEqual(attribute(temperedBoots, EquipmentSlot.FEET, false) - attribute(boots, EquipmentSlot.FEET, false), 1.0, "toughness");
        // The bonuses of several pieces add up, and stay when another piece comes off.
        ItemStack helmet = new ItemStack(Items.NETHERITE_HELMET);
        player.setItemSlot(EquipmentSlot.FEET, boots.copy());
        player.setItemSlot(EquipmentSlot.HEAD, helmet.copy());
        Fixtures.tick(player, 1);
        double untempered = player.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        player.setItemSlot(EquipmentSlot.FEET, temperedBoots.copy());
        player.setItemSlot(EquipmentSlot.HEAD, smith(helper, player, BookwildItems.RUNESILVER_INGOT, helmet, Items.NETHERITE_INGOT));
        Fixtures.tick(player, 1);
        helper.assertValueEqual(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS), untempered + 2, "toughness of two tempered pieces");
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        Fixtures.tick(player, 1);
        helper.assertValueEqual(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS), attribute(temperedBoots, EquipmentSlot.FEET, false),
                "toughness of the piece that is left");

        tiers(helper, 0, 2, 0, 0);
        helper.assertValueEqual(BeastItems.capacity(tempered), usualPlaces + 2, "places in a tempered sword at tier 2");
        helper.assertValueEqual(BeastItems.capacity(temperedBoots), BeastItems.capacity(boots) + 1, "places in tempered boots at tier 2");
        helper.assertValueEqual(BeastItems.capacity(sword), usualPlaces, "other swords stay as they are");
        finish(helper, player);
    }

    // Enchanting table

    @GameTest
    public void enchantingTable(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.giveExperienceLevels(1000);
        EnchantingTableBlock.BOOKSHELF_OFFSETS.forEach(offset -> helper.setBlock(TABLE.offset(offset), Blocks.BOOKSHELF));
        tiers(helper, 0, 0, 0, 0);
        helper.assertValueEqual(highestLevel(helper, player), 2, "highest level from a weak table");
        tiers(helper, 0, 0, 1, 0);
        helper.assertTrue(highestLevel(helper, player) > 2, "Tier 1 gives full levels");
        try {
            ExtendedConfig.get().weakEnchantingTables = false;
            tiers(helper, 0, 0, 0, 0);
            helper.assertTrue(highestLevel(helper, player) > 2, "The config turns weak tables off");
            strike(helper, player, HammersModule.OLD_CINDER, Blocks.ENCHANTING_TABLE);
            assertTiers(helper, 0, 0, 2, 0);
        } finally {
            ExtendedConfig.get().weakEnchantingTables = true;
        }

        tiers(helper, 0, 0, 2, 0);
        AbstractContainerMenu menu = openTable(helper, player);
        menu.getSlot(1).set(new ItemStack(Items.LAPIS_LAZULI, 3));
        menu.getSlot(0).set(new ItemStack(Items.DIAMOND_SWORD));
        EnchantingOffers offers = Fixtures.sent(player, EnchantingOffers.class).getLast();
        RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        EnchantingOffers.STREAM_CODEC.encode(wire, offers);
        helper.assertValueEqual(EnchantingOffers.STREAM_CODEC.decode(wire), offers, "offers after the network");
        menu.clickMenuButton(player, 2);
        Set<EnchantmentInstance> got = new HashSet<>();
        EnchantmentHelper.getEnchantmentsForCrafting(menu.getSlot(0).getItem()).entrySet()
                .forEach(entry -> got.add(new EnchantmentInstance(entry.getKey(), entry.getIntValue())));
        helper.assertValueEqual(got, new HashSet<>(offers.offers().get(2)), "what the sword got, against what was shown");
        finish(helper, player);
    }

    /** A table that enchants, as with {@code beastMaps} off. */
    private static EnchantmentMenu openTable(GameTestHelper helper, ServerPlayer player) {
        SpellbeastsConfig.get().beastMaps = false;
        try {
            return (EnchantmentMenu) open(helper, player, Blocks.ENCHANTING_TABLE);
        } finally {
            SpellbeastsConfig.get().beastMaps = true;
        }
    }

    /** Enchants twelve swords with the best offer and returns the highest level seen. */
    private static int highestLevel(GameTestHelper helper, ServerPlayer player) {
        int highest = 0;
        for (int i = 0; i < 12; i++) {
            EnchantmentMenu menu = openTable(helper, player);
            menu.getSlot(1).set(new ItemStack(Items.LAPIS_LAZULI, 3));
            menu.getSlot(0).set(new ItemStack(Items.DIAMOND_SWORD));
            int hint = menu.levelClue[2];
            helper.assertTrue(menu.clickMenuButton(player, 2), "Enchanting must work");
            int best = EnchantmentHelper.getEnchantmentsForCrafting(menu.getSlot(0).getItem()).entrySet().stream()
                    .mapToInt(entry -> entry.getIntValue()).max().orElse(0);
            helper.assertTrue(hint <= best, "The hint promised level " + hint + ", the sword got " + best);
            highest = Math.max(highest, best);
        }
        return highest;
    }

    // Grindstone

    @GameTest
    public void grindstoneMovesEnchantments(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(holder(helper, Enchantments.SHARPNESS), 6);
        sword.enchant(holder(helper, Enchantments.LOOTING), 3);
        sword.enchant(holder(helper, Enchantments.VANISHING_CURSE), 1);
        tiers(helper, 0, 0, 0, 0);
        helper.assertFalse(open(helper, player, Blocks.GRINDSTONE).getSlot(1).mayPlace(new ItemStack(Items.BOOK)), "Vanilla takes no plain book");

        tiers(helper, 0, 0, 0, 1);
        AbstractContainerMenu menu = open(helper, player, Blocks.GRINDSTONE);
        helper.assertTrue(menu.getSlot(1).mayPlace(new ItemStack(Items.BOOK)), "Tier 1 takes books");
        helper.assertFalse(menu.getSlot(1).mayPlace(new ItemStack(ExtendedItems.CHAINED_BOOK)), "but no chained ones");
        menu.getSlot(0).set(sword.copy());
        menu.getSlot(1).set(new ItemStack(Items.BOOK, 3));
        helper.assertValueEqual(level(helper, menu.getSlot(2).getItem(), Enchantments.LOOTING), 3, "first in the alphabet");
        menu.clickMenuButton(player, 0);
        helper.assertValueEqual(level(helper, menu.getSlot(2).getItem(), Enchantments.SHARPNESS), 6, "the next one, with its extra level");
        // A shift-click with a full inventory changes nothing.
        for (int slot = 0; slot < 36; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
        }
        menu.clicked(2, 0, ContainerInput.QUICK_MOVE, player);
        helper.assertValueEqual(menu.getSlot(1).getItem().getCount(), 3, "books after a click with no room");
        helper.assertValueEqual(level(helper, menu.getSlot(0).getItem(), Enchantments.SHARPNESS), 6, "sword after a click with no room");
        player.getInventory().clearContent();
        // With room it moves one enchantment, not all of them.
        menu.clicked(2, 0, ContainerInput.QUICK_MOVE, player);
        helper.assertValueEqual(player.getInventory().countItem(Items.ENCHANTED_BOOK), 1, "books in the inventory");
        helper.assertValueEqual(menu.getSlot(1).getItem().getCount(), 2, "books left");
        ItemStack rest = menu.getSlot(0).getItem();
        helper.assertValueEqual(level(helper, rest, Enchantments.SHARPNESS), 0, "Sharpness left on the sword");
        helper.assertValueEqual(level(helper, rest, Enchantments.LOOTING), 3, "Looting left on the sword");
        helper.assertValueEqual(level(helper, rest, Enchantments.VANISHING_CURSE), 1, "the curse stays");
        // The book may also lie above the item, and throwing out the whole result throws one.
        put(helper, player, Blocks.GRINDSTONE, new ItemStack(Items.BOOK, 2), sword);
        player.containerMenu.clicked(2, 1, ContainerInput.THROW, player);
        helper.assertValueEqual(Fixtures.count(helper, Items.ENCHANTED_BOOK), 1, "books thrown out");
        helper.assertValueEqual(player.containerMenu.getSlot(0).getItem().getCount(), 1, "books left above the sword");
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, helper.getBounds()).isEmpty(), "Moving pays no experience");
        // A number key takes one too, into its own slot.
        player.getInventory().clearContent();
        put(helper, player, Blocks.GRINDSTONE, sword, new ItemStack(Items.BOOK, 2));
        player.containerMenu.clicked(2, 4, ContainerInput.SWAP, player);
        helper.assertTrue(player.getInventory().getItem(4).is(Items.ENCHANTED_BOOK), "The book is in slot 4");
        helper.assertValueEqual(player.containerMenu.getSlot(1).getItem().getCount(), 1, "books left after a number key");
        // Closing the screen gives everything back.
        player.getInventory().clearContent();
        player.closeContainer();
        helper.assertValueEqual(player.getInventory().countItem(Items.BOOK), 1, "books given back");
        helper.assertValueEqual(player.getInventory().countItem(Items.IRON_SWORD), 1, "swords given back");
        finish(helper, player);
    }

    /** Books keep what earlier work on an anvil adds to their price, and a book that comes out empty is like new. */
    @GameTest
    public void grindstoneMovesFromBookToBook(GameTestHelper helper) {
        tiers(helper, 0, 0, 0, 1);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack worked = book(helper, Enchantments.SHARPNESS, 5);
        worked.set(DataComponents.REPAIR_COST, 7);
        ItemStack moved = put(helper, player, Blocks.GRINDSTONE, worked, new ItemStack(Items.BOOK));
        helper.assertValueEqual(level(helper, moved, Enchantments.SHARPNESS), 5, "level in the new book");
        helper.assertValueEqual(moved.getOrDefault(DataComponents.REPAIR_COST, 0), 7, "earlier work on the new book");
        player.containerMenu.clicked(2, 0, ContainerInput.PICKUP, player);
        ItemStack emptied = player.containerMenu.getSlot(0).getItem();
        helper.assertTrue(ItemStack.isSameItemSameComponents(emptied, new ItemStack(Items.BOOK)), "The old book stacks with new ones");
        // From gear the book starts new, as the enchantment does.
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(holder(helper, Enchantments.SHARPNESS), 5);
        sword.set(DataComponents.REPAIR_COST, 7);
        helper.assertValueEqual(put(helper, player, Blocks.GRINDSTONE, sword, new ItemStack(Items.BOOK)).getOrDefault(DataComponents.REPAIR_COST, 0), 0,
                "earlier work on a book from a sword");
        finish(helper, player);
    }

    /** Two players at one grindstone each have their own slots, so neither can take what the other put in. */
    @GameTest
    public void twoPlayersShareAGrindstone(GameTestHelper helper) {
        tiers(helper, 0, 0, 0, 1);
        ServerPlayer first = Fixtures.player(helper, MIDDLE);
        ServerPlayer second = Fixtures.player(helper, MIDDLE);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(holder(helper, Enchantments.SHARPNESS), 5);
        put(helper, first, Blocks.GRINDSTONE, sword, new ItemStack(Items.BOOK));
        second.openMenu(helper.getBlockState(TABLE).getMenuProvider(helper.getLevel(), helper.absolutePos(TABLE)));
        helper.assertFalse(second.containerMenu.getSlot(2).hasItem(), "Nothing to take for the second player");
        first.containerMenu.clicked(2, 0, ContainerInput.QUICK_MOVE, first);
        first.closeContainer();
        second.closeContainer();
        helper.assertValueEqual(first.getInventory().countItem(Items.ENCHANTED_BOOK), 1, "books of the first player");
        helper.assertValueEqual(first.getInventory().countItem(Items.IRON_SWORD), 1, "swords of the first player");
        helper.assertTrue(second.getInventory().isEmpty(), "The second player gets nothing");
        Fixtures.leave(second);
        finish(helper, first);
    }

    /** Needs its tier for a few ticks. It starts late, when the tests that need other tiers are over. */
    @GameTest(maxTicks = 100)
    public void grindstoneOffersTheNextOne(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(holder(helper, Enchantments.SHARPNESS), 5);
        sword.enchant(holder(helper, Enchantments.LOOTING), 3);
        helper.runAfterDelay(40, () -> {
            tiers(helper, 0, 0, 0, 1);
            put(helper, player, Blocks.GRINDSTONE, sword, new ItemStack(Items.BOOK, 2));
            player.containerMenu.clicked(2, 0, ContainerInput.QUICK_MOVE, player);
            helper.assertFalse(player.containerMenu.getSlot(2).hasItem(), "The result rests for a tick");
        });
        helper.runAfterDelay(43, () -> {
            helper.assertValueEqual(level(helper, player.containerMenu.getSlot(2).getItem(), Enchantments.SHARPNESS), 5, "the next result");
            // Closing the screen before the next result comes must neither lose nor double anything.
            player.closeContainer();
            player.getInventory().clearContent();
            put(helper, player, Blocks.GRINDSTONE, sword, new ItemStack(Items.BOOK, 2));
            player.containerMenu.clicked(2, 0, ContainerInput.QUICK_MOVE, player);
            player.closeContainer();
        });
        helper.runAfterDelay(46, () -> {
            helper.assertValueEqual(player.getInventory().countItem(Items.ENCHANTED_BOOK), 1, "enchanted books after closing early");
            helper.assertValueEqual(player.getInventory().countItem(Items.BOOK), 1, "books after closing early");
            helper.assertValueEqual(player.getInventory().countItem(Items.IRON_SWORD), 1, "swords after closing early");
            finish(helper, player);
        });
    }

    @GameTest
    public void grindstoneMovesBeasts(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = ExtendedFixtures.with(Items.NETHERITE_SWORD, WOLF, 4);
        BeastItems.put(sword, new BoundBeast(ExtendedTestMod.testBeast.id(), 7, true));
        tiers(helper, 0, 0, 0, 1);
        helper.assertTrue(put(helper, player, Blocks.GRINDSTONE, sword, new ItemStack(ExtendedItems.CHAINED_BOOK)).isEmpty(), "Needs tier 2");
        tiers(helper, 0, 0, 0, 2);
        ItemStack book = put(helper, player, Blocks.GRINDSTONE, sword, new ItemStack(ExtendedItems.CHAINED_BOOK, 2));
        helper.assertTrue(book.is(ExtendedItems.BEAST_BOOK), "A beast book comes out");
        helper.assertValueEqual(BeastItems.level(book, WOLF.id()), 4, "level of the beast in it");
        player.containerMenu.clickMenuButton(player, 0);
        helper.assertValueEqual(BeastItems.level(player.containerMenu.getSlot(2).getItem(), WOLF.id()), 4, "the Elder is never offered");
        player.containerMenu.clicked(2, 0, ContainerInput.PICKUP, player);
        ItemStack rest = player.containerMenu.getSlot(0).getItem();
        helper.assertValueEqual(BeastItems.level(rest, WOLF.id()), 0, "level of the moved beast in the sword");
        helper.assertValueEqual(BeastItems.level(rest, ExtendedTestMod.testBeast.id()), 7, "level of the Elder in the sword");
        helper.assertValueEqual(player.containerMenu.getSlot(1).getItem().getCount(), 1, "chained books left");
        helper.assertTrue(put(helper, player, Blocks.GRINDSTONE, ExtendedFixtures.with(Items.NETHERITE_SWORD, ExtendedTestMod.testCurse, 2),
                new ItemStack(ExtendedItems.CHAINED_BOOK)).isEmpty(), "A curse doesn't let go");        finish(helper, player);
    }

    // Vanilla

    @GameTest
    public void vanillaRecipesStay(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        for (int tier = 0; tier <= TieredBlock.MAX_TIER; tier++) {
            tiers(helper, tier, tier, tier, tier);
            helper.assertTrue(smith(helper, player, Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, new ItemStack(Items.DIAMOND_SWORD), Items.NETHERITE_INGOT)
                    .is(Items.NETHERITE_SWORD), "netherite upgrade");
            helper.assertTrue(smith(helper, player, Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE, new ItemStack(Items.IRON_BOOTS), Items.EMERALD)
                    .has(DataComponents.TRIM), "armour trim");
            ItemStack worn = new ItemStack(Items.IRON_SWORD);
            worn.setDamageValue(200);
            worn.enchant(holder(helper, Enchantments.SHARPNESS), 2);
            ItemStack ground = put(helper, player, Blocks.GRINDSTONE, worn, ItemStack.EMPTY);
            helper.assertTrue(ground.is(Items.IRON_SWORD) && !ground.isEnchanted(), "a grindstone takes enchantments off");
            ItemStack merged = put(helper, player, Blocks.GRINDSTONE, worn, worn);
            helper.assertTrue(merged.getDamageValue() < 200 && !merged.isEnchanted(), "a grindstone repairs");
            ItemStack repaired = combine(helper, player, worn, new ItemStack(Items.IRON_INGOT, 2));
            helper.assertTrue(repaired.getDamageValue() < 200 && level(helper, repaired, Enchantments.SHARPNESS) == 2, "an anvil repairs");
            helper.assertValueEqual(level(helper, combine(helper, player, worn, worn), Enchantments.SHARPNESS), 3, "an anvil joins levels");
        }
        // Taking off enchantments still uses up the input and pays experience.
        ItemStack enchanted = new ItemStack(Items.IRON_SWORD);
        enchanted.enchant(holder(helper, Enchantments.SHARPNESS), 5);
        put(helper, player, Blocks.GRINDSTONE, enchanted, ItemStack.EMPTY);
        player.containerMenu.clicked(2, 0, ContainerInput.PICKUP, player);
        helper.assertFalse(player.containerMenu.getSlot(0).hasItem(), "Vanilla uses up the input");
        helper.assertFalse(helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, helper.getBounds().inflate(1)).isEmpty(), "Vanilla pays experience");
        finish(helper, player);
    }

    // Helpers

    private static void tiers(GameTestHelper helper, int anvil, int smithing, int enchanting, int grindstone) {
        BlockTiers.set(helper.getLevel().getServer(), TieredBlock.ANVIL, anvil);
        BlockTiers.set(helper.getLevel().getServer(), TieredBlock.SMITHING_TABLE, smithing);
        BlockTiers.set(helper.getLevel().getServer(), TieredBlock.ENCHANTING_TABLE, enchanting);
        BlockTiers.set(helper.getLevel().getServer(), TieredBlock.GRINDSTONE, grindstone);
    }

    private static void assertTiers(GameTestHelper helper, int anvil, int smithing, int enchanting, int grindstone) {
        helper.assertValueEqual(List.of(TieredBlock.ANVIL.tier(), TieredBlock.SMITHING_TABLE.tier(), TieredBlock.ENCHANTING_TABLE.tier(),
                TieredBlock.GRINDSTONE.tier()), List.of(anvil, smithing, enchanting, grindstone), "tiers");
    }

    /** Uses a new hammer on a new block, the way a click does. Returns whether the hammer was used up. */
    private static boolean strike(GameTestHelper helper, ServerPlayer player, Item hammer, Block block) {
        player.closeContainer();
        helper.setBlock(TABLE, block);
        ItemStack stack = Fixtures.hold(player, hammer);
        BlockPos pos = helper.absolutePos(TABLE);
        player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        return player.getMainHandItem().isEmpty();
    }

    /** Opens the screen of a new block. */
    private static AbstractContainerMenu open(GameTestHelper helper, ServerPlayer player, Block block) {
        helper.setBlock(TABLE, block);
        player.openMenu(helper.getBlockState(TABLE).getMenuProvider(helper.getLevel(), helper.absolutePos(TABLE)));
        return player.containerMenu;
    }

    /** Puts copies into the two inputs of an anvil or a grindstone and returns a copy of the result. */
    private static ItemStack put(GameTestHelper helper, ServerPlayer player, Block block, ItemStack first, ItemStack second) {
        AbstractContainerMenu menu = open(helper, player, block);
        menu.getSlot(0).set(first.copy());
        menu.getSlot(1).set(second.copy());
        return menu.getSlot(2).getItem().copy();
    }

    private static ItemStack combine(GameTestHelper helper, ServerPlayer player, ItemStack first, ItemStack second) {
        return put(helper, player, Blocks.ANVIL, first, second);
    }

    /** The same for a smithing table, which also has to accept each item in its slot. */
    private static ItemStack smith(GameTestHelper helper, ServerPlayer player, Item template, ItemStack gear, Item addition) {
        AbstractContainerMenu menu = open(helper, player, Blocks.SMITHING_TABLE);
        List<ItemStack> inputs = List.of(new ItemStack(template), gear.copy(), new ItemStack(addition));
        for (int slot = 0; slot < inputs.size(); slot++) {
            helper.assertTrue(menu.getSlot(slot).mayPlace(inputs.get(slot)), inputs.get(slot) + " doesn't go into slot " + slot);
            menu.getSlot(slot).set(inputs.get(slot));
        }
        return menu.getSlot(3).getItem().copy();
    }

    private static double attribute(ItemStack stack, EquipmentSlot slot, boolean damage) {
        return stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
                .compute(damage ? Attributes.ATTACK_DAMAGE : Attributes.ARMOR_TOUGHNESS, 0, slot);
    }

    private static ItemStack book(GameTestHelper helper, ResourceKey<Enchantment> enchantment, int level) {
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        book.enchant(holder(helper, enchantment), level);
        return book;
    }

    private static int level(GameTestHelper helper, ItemStack stack, ResourceKey<Enchantment> enchantment) {
        return EnchantmentHelper.getEnchantmentsForCrafting(stack).getLevel(holder(helper, enchantment));
    }

    private static Holder<Enchantment> holder(GameTestHelper helper, ResourceKey<Enchantment> enchantment) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment);
    }

    private static void finish(GameTestHelper helper, ServerPlayer player) {
        tiers(helper, 0, 0, 0, 0);
        player.closeContainer();
        Fixtures.leave(player);
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1)).forEach(ItemEntity::discard);
        helper.succeed();
    }
}
