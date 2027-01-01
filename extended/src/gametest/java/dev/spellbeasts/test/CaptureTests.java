package dev.spellbeasts.test;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.ExtendedBeast;
import dev.spellbeasts.beast.LostBeasts;
import dev.spellbeasts.beast.ThrownChainedBook;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.item.BeastBook;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.Essence;
import dev.spellbeasts.item.ExtendedItems;
import dev.spellbeasts.power.PowerDamage;
import dev.spellbeasts.rune.Runes;
import dev.spellbeasts.item.BeastTrophies;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** Who gets a beast when it dies. */
public final class CaptureTests {
    private static final BeastType<?> WOLF = EmberwolfModule.TYPE;

    @GameTest
    public void hotKillBinds(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = ExtendedFixtures.hold(player, Items.IRON_SWORD, true);
        Fixtures.kill(player, Fixtures.beast(helper, WOLF, 3, MIDDLE.add(1, 0, 0)));
        helper.assertValueEqual(BeastItems.level(sword, WOLF.id()), 3, "level in the sword");
        helper.assertValueEqual(Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE), 0, "essence");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void coldKillLeavesEssence(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = Fixtures.hold(player, Items.IRON_SWORD);
        Fixtures.kill(player, Fixtures.beast(helper, WOLF, 3, MIDDLE.add(1, 0, 0)));
        helper.assertFalse(BeastItems.hasBeasts(sword), "A cold sword must not take a beast");
        int essence = Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE);
        helper.assertTrue(essence >= 4 && essence <= 6, "Expected 4 to 6 essence at level III, got " + essence);
        Fixtures.leave(player);
        helper.succeed();
    }

    /** What the base mod gives for a win comes on top. */
    @GameTest
    public void aWinAlsoRaisesAnEnchantmentAndGivesATrophy(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = Fixtures.hold(player, Items.IRON_SWORD);
        Runes.apply(sword);
        Fixtures.kill(player, Fixtures.beast(helper, WOLF, 3, MIDDLE.add(1, 0, 0)));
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
        BeastEntity beast = Fixtures.beast(helper, WOLF, 3, new Vec3(6.5, 5, 6.5));
        Fixtures.kill(player, beast);
        List<ItemEntity> loot = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1));
        helper.assertTrue(loot.stream().anyMatch(item -> item.getItem().is(ExtendedItems.BEAST_ESSENCE)), "There should be essence");
        // Before it runs into the test next door.
        helper.setBlock(6, 1, 6, Blocks.STONE);
        for (ItemEntity item : loot) {
            helper.assertTrue(item.position().distanceTo(player.position()) < 0.01, "Loot lies at " + helper.relativeVec(item.position()));
            helper.assertFalse(item.hasPickUpDelay(), "The killer should have it at once");
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Where the killer stands in the Nether is no place for loot in the Overworld. */
    @GameTest
    public void lootDoesNotFollowAKillerIntoAnotherWorld(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Fixtures.hold(player, Items.IRON_SWORD);
        helper.setBlock(6, 1, 6, Blocks.LAVA);
        BeastEntity beast = Fixtures.beast(helper, WOLF, 3, new Vec3(6.5, 5, 6.5));
        beast.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
        beast.damageCooldownTime = 0;
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        player.teleport(new TeleportTransition(nether, new Vec3(0, 100, 0), Vec3.ZERO, 0, 0, TeleportTransition.DO_NOTHING));
        // Not fire, which this wolf doesn't feel.
        beast.hurtServer(helper.getLevel(), helper.getLevel().damageSources().cactus(), 10000);
        // Before it runs into the test next door.
        helper.setBlock(6, 1, 6, Blocks.STONE);
        helper.assertTrue(Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE) > 0, "The essence should be where the beast died");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void burningToDeathAfterAColdHitLeavesEssence(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Fixtures.hold(player, Items.IRON_SWORD);
        BeastEntity untouched = Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, MIDDLE.add(1, 0, 0));
        untouched.hurtServer(helper.getLevel(), player.damageSources().onFire(), 10000);
        helper.assertValueEqual(Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE), 0, "essence when no player had a hand in it");

        burnAfterAHit(helper, player, Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, MIDDLE.add(1, 0, 0)));
        int essence = Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE);
        helper.assertTrue(essence >= 4 && essence <= 6, "Expected 4 to 6 essence at level III, got " + essence);

        BeastEntity escaped = Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, MIDDLE.add(1, 0, 0));
        ExtendedBeast.of(escaped).escapeFrom(player.getUUID(), new BoundBeast(ExtendedTestMod.testBeast, 3), List.of());
        burnAfterAHit(helper, player, escaped);
        escaped.remove(Entity.RemovalReason.KILLED);
        helper.assertValueEqual(Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE), essence, "essence after one that goes back to its player");
        helper.assertValueEqual(books(player), 1, "books");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** A cold blow, and then the fire kills it. */
    private static void burnAfterAHit(GameTestHelper helper, ServerPlayer player, BeastEntity beast) {
        beast.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
        helper.assertTrue(beast.getLastHurtByPlayerMemoryTime() > 14 * 20, "It should remember longer than any fire lasts");
        beast.damageCooldownTime = 0;
        beast.hurtServer(helper.getLevel(), player.damageSources().onFire(), 10000);
    }

    @GameTest
    public void chainedBookCatchesOnlyWeakBeasts(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity beast = Fixtures.beast(helper, WOLF, 4, MIDDLE.add(2, 0, 0));
        throwBook(helper, player, beast);
        helper.assertTrue(beast.isAlive(), "A healthy beast must not be caught");
        helper.assertValueEqual(Fixtures.count(helper, ExtendedItems.CHAINED_BOOK), 1, "books on the ground");
        beast.setHealth(beast.getMaxHealth() / 4);
        throwBook(helper, player, beast);
        throwBook(helper, player, beast);
        helper.assertTrue(beast.isRemoved(), "Caught");
        helper.assertValueEqual(player.getInventory().countItem(ExtendedItems.BEAST_BOOK), 1, "beast books");
        ItemStack book = player.getInventory().getItem(player.getInventory().findSlotMatchingItem(BeastBook.of(new BoundBeast(WOLF, 4))));
        helper.assertValueEqual(BeastItems.level(book, WOLF.id()), 4, "level in the book");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void chainedBookLeavesAPulledOutBeastAlone(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity beast = Fixtures.beast(helper, WOLF, 4, MIDDLE.add(2, 0, 0));
        ExtendedBeast.of(beast).pullOut(new BoundBeast(WOLF, 4), 1);
        beast.setHealth(1);
        throwBook(helper, player, beast);
        helper.assertTrue(beast.isAlive(), "Its real place is an item, so a book would make two of it");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void burningBeastGoesIntoTheItemWhereverItIsNow(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = ExtendedFixtures.hold(player, Items.IRON_SWORD, true);
        BeastEntity beast = Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, MIDDLE.add(1, 0, 0));
        beast.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
        // What a click in the inventory does: the item is a new stack, and the old one is empty.
        player.getInventory().setItem(20, sword.split(1));
        Fixtures.hold(player, Items.STONE_SWORD);
        beast.damageCooldownTime = 0;
        beast.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
        beast.hurtServer(helper.getLevel(), player.damageSources().onFire(), 10000);
        helper.assertValueEqual(BeastItems.level(player.getInventory().getItem(20), ExtendedTestMod.testBeast.id()), 3, "level in the sword");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void burningBeastGoesIntoATridentThatWasPickedUp(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity beast = Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, MIDDLE.add(1, 0, 0));
        ThrownTrident trident = hitWithHotTrident(helper, player, beast);
        trident.discard();
        player.getInventory().setItem(20, trident.getWeaponItem().copy());
        beast.hurtServer(helper.getLevel(), player.damageSources().onFire(), 10000);
        helper.assertValueEqual(BeastItems.level(player.getInventory().getItem(20), ExtendedTestMod.testBeast.id()), 3, "level in the trident");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void latePowerGivesTheBeastToTheTridentThatIsStillOut(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity beast = Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, MIDDLE.add(1, 0, 0));
        ThrownTrident trident = hitWithHotTrident(helper, player, beast);
        // Hot too, but it hasn't touched the beast.
        ItemStack sword = ExtendedFixtures.hold(player, Items.IRON_SWORD, true);
        beast.hurtServer(helper.getLevel(), PowerDamage.source(player, player), 10000);
        helper.assertFalse(BeastItems.hasBeasts(sword), "The sword had no part in it");
        helper.assertValueEqual(BeastItems.level(trident.getWeaponItem(), ExtendedTestMod.testBeast.id()), 3, "level in the trident");
        trident.discard();
        Fixtures.leave(player);
        helper.succeed();
    }

    private static ThrownTrident hitWithHotTrident(GameTestHelper helper, ServerPlayer player, BeastEntity beast) {
        ItemStack item = new ItemStack(Items.TRIDENT);
        BeastItems.heat(item, helper.getLevel());
        ThrownTrident trident = new ThrownTrident(helper.getLevel(), player, item);
        beast.hurtServer(helper.getLevel(), player.damageSources().trident(trident, player), 1);
        return trident;
    }

    @GameTest
    public void fullItemSaysSoAtTheFirstHit(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastItems.put(ExtendedFixtures.hold(player, Items.IRON_SWORD, true), new BoundBeast(WOLF, 2));
        BeastEntity beast = Fixtures.beast(helper, ExtendedTestMod.testBeast, 3, MIDDLE.add(1, 0, 0));
        beast.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
        helper.assertTrue(beast.isAlive(), "Only a small hit");
        helper.assertValueEqual(Fixtures.messages(player), List.of(Component.translatable("spellbeasts.bind.full",
                player.getMainHandItem().getHoverName())), "messages");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void bookStaysShutInPeaceful(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack book = BeastBook.of(new BoundBeast(WOLF, 5));
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        player.setShiftKeyDown(true);
        Difficulty before = helper.getLevel().getDifficulty();
        // Back again within the same tick, so that the other tests don't notice.
        helper.getLevel().getServer().setDifficulty(Difficulty.PEACEFUL, true);
        book.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.getLevel().getServer().setDifficulty(before, true);
        helper.assertValueEqual(BeastItems.level(player.getMainHandItem(), WOLF.id()), 5, "level in the book");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void craftingGridNeverRepairsBeastsAway(GameTestHelper helper) {
        ItemStack worn = new ItemStack(Items.IRON_SWORD);
        worn.setDamageValue(100);
        ItemStack withBeast = worn.copy();
        BeastItems.put(withBeast, new BoundBeast(WOLF, 5));
        helper.assertTrue(canCraft(helper, worn, worn.copy()), "Two plain swords repair each other");
        helper.assertFalse(canCraft(helper, worn, withBeast), "The second one holds a beast");
        helper.assertFalse(canCraft(helper, withBeast, worn), "The first one holds a beast");
        helper.succeed();
    }

    @GameTest
    public void furnacesNeitherMeltNorBurnBeasts(GameTestHelper helper) {
        ItemStack coal = new ItemStack(Items.COAL);
        ItemStack ore = new ItemStack(Items.RAW_IRON);
        // What works without a beast mustn't work with one.
        helper.assertTrue(smelts(helper, new ItemStack(Items.IRON_SWORD), coal.copy()), "A plain sword melts");
        helper.assertFalse(smelts(helper, ExtendedFixtures.with(Items.IRON_SWORD, WOLF, 3), coal.copy()), "This one holds a beast");
        helper.assertTrue(smelts(helper, ore.copy(), new ItemStack(Items.BOW)), "A plain bow burns");
        helper.assertFalse(smelts(helper, ore.copy(), ExtendedFixtures.with(Items.BOW, WOLF, 3)), "This one holds a beast");
        helper.succeed();
    }

    /** Whether a furnace uses up both, given time. */
    private static boolean smelts(GameTestHelper helper, ItemStack ingredient, ItemStack fuel) {
        BlockPos pos = Fixtures.middleBlock();
        helper.setBlock(pos, Blocks.FURNACE);
        FurnaceBlockEntity furnace = helper.getBlockEntity(pos, FurnaceBlockEntity.class);
        furnace.setItem(0, ingredient);
        furnace.setItem(1, fuel);
        // Longer than an item takes, all in one tick.
        for (int i = 0; i < 210; i++) {
            AbstractFurnaceBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(pos), helper.getBlockState(pos), furnace);
        }
        boolean used = furnace.getItem(0).isEmpty() && furnace.getItem(1).isEmpty();
        furnace.clearContent();
        helper.setBlock(pos, Blocks.AIR);
        return used;
    }

    /** A fishing rod becomes a carrot on a stick, which can't hold a beast. Dyeing keeps the item and what is in it. */
    @GameTest
    public void craftingNeverUsesUpBeasts(GameTestHelper helper) {
        ItemStack rod = new ItemStack(Items.FISHING_ROD);
        helper.assertTrue(canCraftOnStick(helper, rod), "A plain fishing rod takes a carrot");
        BeastItems.put(rod, new BoundBeast(WOLF, 5));
        helper.assertFalse(canCraftOnStick(helper, rod), "The fishing rod holds a beast");
        ItemStack cap = new ItemStack(Items.LEATHER_HELMET);
        BeastItems.put(cap, new BoundBeast(WOLF, 5));
        helper.assertTrue(canCraft(helper, cap, new ItemStack(Items.DYE.red())), "Dyeing doesn't cost the beast");
        helper.succeed();
    }

    private static boolean canCraftOnStick(GameTestHelper helper, ItemStack rod) {
        CraftingInput grid = CraftingInput.of(2, 2, List.of(rod, ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(Items.CARROT)));
        return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, grid, helper.getLevel()).isPresent();
    }

    private static boolean canCraft(GameTestHelper helper, ItemStack first, ItemStack second) {
        return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(2, 1, List.of(first, second)),
                helper.getLevel()).isPresent();
    }

    @GameTest
    public void chainedBookSaysWhyItFails(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        BeastEntity beast = Fixtures.beast(helper, WOLF, 4, MIDDLE.add(2, 0, 0));
        throwBook(helper, player, beast);
        ExtendedBeast.of(beast).release(new BoundBeast(WOLF.id(), 4, true));
        beast.setHealth(1);
        throwBook(helper, player, beast);
        helper.assertTrue(beast.isAlive(), "An Elder can't be caught");
        helper.assertValueEqual(Fixtures.messages(player), List.<Component>of(
                Component.translatable("spellbeasts.chained_book.too_strong"),
                Component.translatable("spellbeasts.chained_book.no_hold")), "messages");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Lets a thrown book reach the beast at once. */
    static void throwBook(GameTestHelper helper, ServerPlayer player, BeastEntity beast) {
        ThrownChainedBook book = new ThrownChainedBook(helper.getLevel(), player, new ItemStack(ExtendedItems.CHAINED_BOOK));
        book.snapTo(beast.getX(), beast.getY(0.5), beast.getZ() - 1.5);
        helper.getLevel().addFreshEntity(book);
        book.shoot(0, 0, 1, 3, 0);
        book.tick();
    }

    @GameTest
    public void capacityAndMerging(GameTestHelper helper) {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        helper.assertValueEqual(BeastItems.capacity(sword), 1, "iron");
        helper.assertValueEqual(BeastItems.capacity(new ItemStack(Items.COPPER_SWORD)), 1, "copper");
        helper.assertValueEqual(BeastItems.capacity(new ItemStack(Items.DIAMOND_PICKAXE)), 2, "diamond");
        helper.assertValueEqual(BeastItems.capacity(new ItemStack(Items.NETHERITE_AXE)), 3, "netherite");
        helper.assertValueEqual(BeastItems.capacity(new ItemStack(Items.STICK)), 0, "stick");
        helper.assertValueEqual(BeastItems.bind(sword, new BoundBeast(WOLF, 2)), BeastItems.BindResult.ADDED, "first");
        helper.assertValueEqual(BeastItems.bind(sword, new BoundBeast(ExtendedTestMod.testBeast, 5)), BeastItems.BindResult.FULL, "second kind");
        helper.assertValueEqual(BeastItems.bind(sword, new BoundBeast(WOLF, 1)), BeastItems.BindResult.WEAKER, "weaker");
        helper.assertValueEqual(BeastItems.bind(sword, new BoundBeast(WOLF, 2)), BeastItems.BindResult.MERGED, "equal");
        helper.assertValueEqual(BeastItems.level(sword, WOLF.id()), 3, "merged level");
        helper.assertValueEqual(BeastItems.bind(sword, new BoundBeast(WOLF, 5)), BeastItems.BindResult.REPLACED, "stronger");
        helper.assertValueEqual(BeastItems.bind(sword, new BoundBeast(WOLF, 5)), BeastItems.BindResult.WEAKER, "nothing past V");
        helper.succeed();
    }

    @GameTest
    public void arrowCreditsTheBow(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack bow = ExtendedFixtures.hold(player, Items.BOW, true);
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), bow.copy());
        // The player has something else in hand by the time the arrow lands.
        player.getInventory().setItem(20, bow);
        ExtendedFixtures.hold(player, Items.IRON_SWORD, true);
        BeastEntity beast = Fixtures.beast(helper, WOLF, 2, MIDDLE.add(1, 0, 0));
        beast.hurtServer(helper.getLevel(), player.damageSources().arrow(arrow, player), 10000);
        helper.assertValueEqual(BeastItems.level(player.getInventory().getItem(20), WOLF.id()), 2, "level in the bow");
        helper.assertFalse(BeastItems.hasBeasts(player.getMainHandItem()), "The sword didn't kill it");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void bareHandsNeedFireAndAChestplate(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        Fixtures.kill(player, Fixtures.beast(helper, WOLF, 1, MIDDLE.add(1, 0, 0)));
        helper.assertFalse(BeastItems.hasBeasts(chest), "Not on fire, so this was a cold kill");
        // The trophy of the first win.
        player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        player.igniteForSeconds(5);
        Fixtures.kill(player, Fixtures.beast(helper, WOLF, 1, MIDDLE.add(1, 0, 0)));
        helper.assertTrue(BeastItems.hasBeasts(chest), "The chestplate should hold the beast");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void deathBreaksOutTheStrongest(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.getInventory().setItem(3, ExtendedFixtures.with(Items.IRON_SWORD, ExtendedTestMod.testBeast, 2));
        player.getInventory().setItem(4, ExtendedFixtures.with(Items.IRON_AXE, WOLF, 4));
        player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().genericKill(), 10000);
        BeastEntity escaped = helper.getLevel().getEntitiesOfClass(BeastEntity.class, helper.getBounds()).getFirst();
        helper.assertValueEqual(escaped.beastLevel(), 4, "level of the escaped beast");
        helper.assertTrue(escaped.beastType() == WOLF && escaped.isPersistenceRequired(), "The strongest one escapes and stays");
        List<ItemEntity> axes = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(), item -> item.getItem().is(Items.IRON_AXE));
        helper.assertTrue(axes.size() == 1 && !BeastItems.hasBeasts(axes.getFirst().getItem()), "It must no longer be in the axe as well");
        // Something other than a player destroys it, so the owner is owed a book. The owner is dead and gets it later.
        escaped.kill(helper.getLevel());
        escaped.remove(Entity.RemovalReason.KILLED);
        ServerPlayer back = helper.getLevel().getServer().getPlayerList().respawn(player, false,
                Entity.RemovalReason.KILLED);
        helper.assertValueEqual(books(back), 1, "books after respawning");
        Fixtures.leave(back);
        helper.succeed();
    }

    @GameTest
    public void brokenItemLetsItsBeastsOutOneByOne(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack sword = ExtendedFixtures.with(Items.NETHERITE_SWORD, ExtendedTestMod.testBeast, 2);
        BeastItems.put(sword, new BoundBeast(WOLF, 4));
        sword.setDamageValue(sword.getMaxDamage() - 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        ExtendedTestMod.TestPower.savesDurability = false;
        sword.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        ExtendedTestMod.TestPower.savesDurability = true;
        helper.assertTrue(player.getMainHandItem().isEmpty(), "The sword should have broken");
        BeastEntity first = onlyBeast(helper);
        helper.assertTrue(first.beastType() == WOLF && first.beastLevel() == 4, "The strongest one comes first");

        ExtendedFixtures.hold(player, Items.IRON_AXE, true);
        Fixtures.kill(player, first);
        helper.assertValueEqual(BeastItems.level(player.getMainHandItem(), WOLF.id()), 4, "level after winning it back");
        BeastEntity second = onlyBeast(helper);
        helper.assertTrue(second.beastType() == ExtendedTestMod.testBeast && second.beastLevel() == 2, "Then the other one");
        second.setHealth(1);
        throwBook(helper, player, second);
        helper.assertValueEqual(books(player), 1, "books after catching it");
        helper.assertTrue(beasts(helper).isEmpty(), "That was all");
        Fixtures.leave(player);
        helper.succeed();
    }

    private static List<BeastEntity> beasts(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(BeastEntity.class, helper.getBounds(), BeastEntity::isAlive);
    }

    private static BeastEntity onlyBeast(GameTestHelper helper) {
        helper.assertValueEqual(beasts(helper).size(), 1, "beasts at once");
        return beasts(helper).getFirst();
    }

    @GameTest
    public void nothingBreaksOutWithKeepInventory(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.getInventory().setItem(3, ExtendedFixtures.with(Items.IRON_SWORD, WOLF, 4));
        var rules = helper.getLevel().getGameRules();
        // Back again within the same tick, so that the other tests don't notice.
        rules.set(GameRules.KEEP_INVENTORY, true, helper.getLevel().getServer());
        player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().genericKill(), 10000);
        rules.set(GameRules.KEEP_INVENTORY, false, helper.getLevel().getServer());
        helper.assertTrue(player.isDeadOrDying(), "The player should have died");
        helper.assertValueEqual(BeastItems.level(player.getInventory().getItem(3), WOLF.id()), 4, "level in the sword");
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(BeastEntity.class, helper.getBounds()).isEmpty(), "It must stay in");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void essenceRaisesTheBeastInAnItem(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Slot slot = player.inventoryMenu.getSlot(InventoryMenu.USE_ROW_SLOT_START);
        slot.set(ExtendedFixtures.with(Items.IRON_SWORD, WOLF, 2));
        helper.assertFalse(feed(Essence.of(WOLF, 7), slot, player), "Level III costs 8");
        helper.assertFalse(feed(Essence.of(ExtendedTestMod.testBeast, 64), slot, player), "Essence of another beast");
        ItemStack essence = Essence.of(WOLF, 10);
        helper.assertTrue(feed(essence, slot, player), "Now it is enough");
        helper.assertValueEqual(BeastItems.level(slot.getItem(), WOLF.id()), 3, "level");
        helper.assertValueEqual(essence.getCount(), 2, "essence left");
        slot.set(ExtendedFixtures.with(Items.IRON_SWORD, WOLF, 5));
        helper.assertFalse(feed(Essence.of(WOLF, 64), slot, player), "V is the end");
        BeastItems.put(slot.getItem(), new BoundBeast(WOLF.id(), 4, true));
        helper.assertFalse(feed(Essence.of(WOLF, 64), slot, player), "An Elder eats nothing");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Clicks on the slot with the essence. */
    private static boolean feed(ItemStack essence, Slot slot, ServerPlayer player) {
        return essence.overrideStackedOnOther(slot, ClickAction.PRIMARY, player);
    }

    @GameTest
    public void lostBeastWaitsForItsOwner(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        LostBeasts.giveBack(helper.getLevel().getServer(), player.getUUID(), new BoundBeast(WOLF, 3));
        helper.assertValueEqual(books(player), 1, "books, at once");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void unknownBeastSurvivesSaving(GameTestHelper helper) {
        var ops = RegistryOps.create(JsonOps.INSTANCE, helper.getLevel().registryAccess());
        var json = JsonParser.parseString("{\"id\":\"minecraft:iron_sword\",\"components\":{\"spellbeasts:beasts\":"
                + "[{\"type\":\"missing:beast\",\"level\":4},{\"type\":\"spellbeasts:emberwolf\",\"level\":2}]}}");
        ItemStack sword = ItemStack.CODEC.parse(ops, json).getOrThrow();
        ItemStack again = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, sword).getOrThrow()).getOrThrow();
        helper.assertTrue(ItemStack.isSameItemSameComponents(sword, again), "Saving and loading changed the sword");
        helper.assertValueEqual(BeastItems.beasts(again).getFirst().level(), 4, "level of the unknown beast");
        helper.succeed();
    }

    private static int books(ServerPlayer player) {
        return player.getInventory().countItem(ExtendedItems.BEAST_BOOK);
    }
}
