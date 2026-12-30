package dev.spellbeasts.beast;

import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.gluttonhound.GluttonHoundModule;
import dev.spellbeasts.beast.gonecat.GoneCatModule;
import dev.spellbeasts.hammer.BlockTiers;
import dev.spellbeasts.hammer.TieredBlock;
import dev.spellbeasts.item.BeastBook;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.ExtendedItems;
import dev.spellbeasts.test.ExtendedFixtures;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

/** Getting rid of curses, as {@code docs/POWERS.md} describes it. */
public final class CurseRemovalTests {
    private static final int FOR_EVER = 10000;

    /** Each of the three, in a worn out sword, in armour, and in a book. */
    @GameTest(maxTicks = 300)
    public void tenSecondsOfFireLiftAnyCurse(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer sword = holder(helper, ExtendedFixtures.with(Items.IRON_SWORD, GoneCatModule.TYPE, 4));
        ItemStack stack = sword.getMainHandItem();
        // An Anvilback keeps it from breaking, and then no power in it works.
        BeastItems.put(stack, new BoundBeast(AnvilbackModule.TYPE, 1));
        stack.setDamageValue(stack.getMaxDamage());
        ServerPlayer armour = Fixtures.player(helper, Fixtures.MIDDLE);
        armour.setItemSlot(EquipmentSlot.CHEST, ExtendedFixtures.with(Items.IRON_CHESTPLATE, ClingerModule.TYPE, 4));
        ServerPlayer book = holder(helper, BeastBook.of(new BoundBeast(GluttonHoundModule.TYPE, 4)));
        List<ServerPlayer> players = List.of(sword, armour, book);
        players.forEach(player -> player.setRemainingFireTicks(FOR_EVER));
        helper.onEachTick(() -> players.forEach(player -> player.setHealth(20)));
        helper.runAfterDelay(195, () -> helper.assertValueEqual(wild(helper).size(), 0, "curses that let go too soon"));
        helper.runAfterDelay(225, () -> {
            helper.assertValueEqual(BeastItems.beasts(stack), List.of(new BoundBeast(AnvilbackModule.TYPE, 1)), "beasts in the sword");
            ItemStack chest = armour.getItemBySlot(EquipmentSlot.CHEST);
            helper.assertTrue(chest.is(Items.IRON_CHESTPLATE) && !BeastItems.hasBeasts(chest), "The chestplate should be free");
            helper.assertTrue(book.getMainHandItem().is(Items.BOOK), "The book should be an ordinary one");
            helper.assertTrue(players.stream().noneMatch(Entity::isOnFire), "The fire should be out");
            List<BeastEntity> wild = wild(helper);
            helper.assertValueEqual(wild.size(), 3, "wild curses");
            helper.assertTrue(wild.stream().allMatch(beast -> beast.beastLevel() == 4), "They should be of level IV");
            wild.forEach(Entity::discard);
            players.forEach(Fixtures::leave);
            helper.succeed();
        });
    }

    /** Nine seconds, a break and nine more don't count, whether the fire goes out or the item is put away. */
    @GameTest(maxTicks = 500)
    public void itMustBeInARow(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer quenched = holder(helper, ExtendedFixtures.with(Items.IRON_SWORD, GoneCatModule.TYPE, 1));
        ServerPlayer switched = holder(helper, ExtendedFixtures.with(Items.IRON_SWORD, GoneCatModule.TYPE, 1));
        List<ServerPlayer> players = List.of(quenched, switched);
        ItemStack sword = switched.getMainHandItem();
        players.forEach(player -> player.setRemainingFireTicks(FOR_EVER));
        helper.onEachTick(() -> players.forEach(player -> player.setHealth(20)));
        helper.runAfterDelay(180, () -> {
            quenched.clearFire();
            switched.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD));
        });
        helper.runAfterDelay(195, () -> {
            quenched.setRemainingFireTicks(FOR_EVER);
            switched.setItemInHand(InteractionHand.MAIN_HAND, sword);
        });
        helper.runAfterDelay(385, () -> players.forEach(player ->
                helper.assertTrue(BeastItems.hasBeasts(player.getMainHandItem()), "The break should have started it over")));
        helper.runAfterDelay(425, () -> {
            players.forEach(player -> helper.assertFalse(BeastItems.hasBeasts(player.getMainHandItem()), "The sword should be free"));
            wild(helper).forEach(Entity::discard);
            players.forEach(Fixtures::leave);
            helper.succeed();
        });
    }

    /** All within one tick, so that no other test notices the difficulty. */
    @GameTest
    public void inPeacefulItStays(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = holder(helper, ExtendedFixtures.with(Items.IRON_SWORD, GoneCatModule.TYPE, 1));
        MinecraftServer server = helper.getLevel().getServer();
        Difficulty before = helper.getLevel().getDifficulty();
        server.setDifficulty(Difficulty.PEACEFUL, true);
        CurseRemoval.free(player, EquipmentSlot.MAINHAND);
        server.setDifficulty(before, true);
        helper.assertTrue(BeastItems.hasBeasts(player.getMainHandItem()), "It should still be in the sword");
        helper.assertValueEqual(wild(helper).size(), 0, "wild curses");
        helper.assertValueEqual(Fixtures.messages(player).size(), 1, "messages");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** The item in the hand first, then the others, and never one from a book into another book. */
    @GameTest
    public void anOperatorCanLiftThem(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        player.getInventory().setItem(0, BeastBook.of(new BoundBeast(GluttonHoundModule.TYPE, 1)));
        player.getInventory().setItem(1, ExtendedFixtures.with(Items.IRON_SWORD, ClingerModule.TYPE, 2));
        player.getInventory().setItem(4, ExtendedFixtures.with(Items.IRON_AXE, GoneCatModule.TYPE, 3));
        player.getInventory().setSelectedSlot(4);
        Fixtures.run(player, "spellbeasts unbind");
        helper.assertFalse(BeastItems.hasBeasts(player.getInventory().getItem(4)), "The axe in the hand should be free");
        helper.assertTrue(BeastItems.hasBeasts(player.getInventory().getItem(1)), "The sword should have to wait");
        Fixtures.run(player, "spellbeasts unbind");
        helper.assertFalse(BeastItems.hasBeasts(player.getInventory().getItem(1)), "The sword should be free");
        Fixtures.run(player, "spellbeasts unbind");
        helper.assertTrue(BeastItems.hasBeasts(player.getInventory().getItem(0)), "The first book should be as it was");
        helper.assertValueEqual(player.getInventory().countItem(ExtendedItems.BEAST_BOOK), 3, "books");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Not even the best grindstone is a way around the fire. Tiers count for the whole world, so all this is one tick. */
    @GameTest
    public void noGrindstoneLiftsIt(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        MinecraftServer server = helper.getLevel().getServer();
        BoundBeast clinger = new BoundBeast(ClingerModule.TYPE, 3);
        ItemStack sword = ExtendedFixtures.with(Items.IRON_SWORD, EmberwolfModule.TYPE, 2);
        BeastItems.put(sword, clinger);
        sword.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 1);
        BlockTiers.set(server, TieredBlock.GRINDSTONE, TieredBlock.MAX_TIER);
        // Only the Emberwolf goes into the book.
        AbstractContainerMenu menu = grindstone(helper, player, sword, new ItemStack(ExtendedItems.CHAINED_BOOK, 3));
        menu.clicked(2, 0, ContainerInput.PICKUP, player);
        helper.assertValueEqual(BeastItems.beasts(menu.getCarried()), List.of(new BoundBeast(EmberwolfModule.TYPE, 2)), "beasts in the book");
        menu.setCarried(ItemStack.EMPTY);
        ItemStack rest = menu.getSlot(0).getItem().copy();
        helper.assertValueEqual(BeastItems.beasts(rest), List.of(clinger), "beasts left in the sword");
        // With the Clinger alone there is nothing to take, however the player clicks.
        for (ItemStack cursed : List.of(rest, BeastBook.of(clinger))) {
            menu = grindstone(helper, player, cursed, new ItemStack(ExtendedItems.CHAINED_BOOK, 3));
            helper.assertFalse(menu.getSlot(2).hasItem(), "The Clinger must not be offered");
            menu.clickMenuButton(player, 0);
            menu.clicked(2, 0, ContainerInput.PICKUP, player);
            menu.clicked(2, 0, ContainerInput.QUICK_MOVE, player);
            helper.assertTrue(menu.getCarried().isEmpty(), "Nothing should be on the cursor");
            helper.assertValueEqual(BeastItems.beasts(menu.getSlot(0).getItem()), List.of(clinger), "beasts in the input");
            helper.assertValueEqual(menu.getSlot(1).getItem().getCount(), 3, "chained books");
        }
        // Grinding the enchantment off, as in vanilla, leaves the Clinger where it is.
        ItemStack ground = grindstone(helper, player, rest, ItemStack.EMPTY).getSlot(2).getItem();
        helper.assertFalse(ground.isEnchanted(), "The enchantment should be gone");
        helper.assertValueEqual(BeastItems.beasts(ground), List.of(clinger), "beasts in the ground sword");
        BlockTiers.set(server, TieredBlock.GRINDSTONE, 0);
        player.containerMenu = player.inventoryMenu;
        Fixtures.leave(player);
        helper.succeed();
    }

    /** A new grindstone menu with these in its two inputs. */
    private static AbstractContainerMenu grindstone(GameTestHelper helper, ServerPlayer player, ItemStack first, ItemStack second) {
        player.containerMenu = new GrindstoneMenu(1, player.getInventory(),
                ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(Fixtures.middleBlock())));
        player.containerMenu.getSlot(0).set(first.copy());
        player.containerMenu.getSlot(1).set(second.copy());
        return player.containerMenu;
    }

    private static ServerPlayer holder(GameTestHelper helper, ItemStack stack) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return player;
    }

    private static List<BeastEntity> wild(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(BeastEntity.class, helper.getBounds().inflate(4), BeastEntity::isAlive);
    }
}
