package dev.spellbeasts.test;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.anvilback.AnvilbackPower;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What the Anvilback does in items. */
public final class AnvilbackPowerTests {

    // Durability

    @GameTest
    public void itemsNeverBreak(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        for (Item item : new Item[] {Items.IRON_PICKAXE, Items.IRON_SWORD, Items.IRON_CHESTPLATE, Items.SHIELD, Items.ELYTRA, Items.BOW, Items.TRIDENT}) {
            ItemStack stack = ExtendedFixtures.with(item, AnvilbackModule.TYPE, 1);
            for (int i = 0; i < 100; i++) {
                stack.hurtAndBreak(1000, player, EquipmentSlot.MAINHAND);
            }
            helper.assertValueEqual(stack.getMaxDamage() - stack.getDamageValue(), 1, "durability left in " + item);
            // The way some mods wear out their own items.
            stack.setDamageValue(stack.getMaxDamage());
            helper.assertFalse(stack.isBroken(), item + " broke when its damage was set");
        }
        ItemStack plain = new ItemStack(Items.IRON_PICKAXE);
        plain.hurtAndBreak(1000, player, EquipmentSlot.MAINHAND);
        helper.assertTrue(plain.isEmpty(), "Without the beast it should break");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void mostUsesAreFree(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack stack = ExtendedFixtures.with(Items.DIAMOND_PICKAXE, AnvilbackModule.TYPE, 3);
        int uses = 1500;
        for (int i = 0; i < uses; i++) {
            stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        }
        // 30 % of them cost something. The limits are over 8 standard deviations away.
        helper.assertValueInBetween(300, stack.getDamageValue(), 600, "durability lost in " + uses + " uses");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 80)
    public void wornOutItemsDoNothingUntilRepaired(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack pickaxe = wornOut(Items.IRON_PICKAXE);
        helper.assertValueEqual(pickaxe.getDestroySpeed(Blocks.STONE.defaultBlockState()), 1F, "mining speed");
        helper.assertFalse(pickaxe.isCorrectToolForDrops(Blocks.STONE.defaultBlockState()), "It should harvest nothing");
        ItemStack shield = wornOut(Items.SHIELD);
        player.setItemInHand(InteractionHand.OFF_HAND, shield);
        helper.assertTrue(shield.use(helper.getLevel(), player, InteractionHand.OFF_HAND) == InteractionResult.PASS, "The shield should stay down");
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, MIDDLE.add(2, 0, 0));
        player.setItemInHand(InteractionHand.MAIN_HAND, wornOut(Items.IRON_SWORD));
        golem.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 10);
        helper.assertValueEqual(golem.getHealth(), golem.getMaxHealth(), "health of the golem");
        // The game only works out armour for creatures that tick, which this player doesn't. A husk has 2 of its own.
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, MIDDLE.add(-2, 0, 0));
        ItemStack chest = wornOut(Items.IRON_CHESTPLATE);
        husk.setItemSlot(EquipmentSlot.CHEST, chest);
        helper.runAfterDelay(3, () -> {
            helper.assertValueEqual(husk.getArmorValue(), 2, "armour, worn out");
            chest.setDamageValue(chest.getDamageValue() - 1);
            pickaxe.setDamageValue(0);
            helper.assertTrue(pickaxe.isCorrectToolForDrops(Blocks.STONE.defaultBlockState()), "Repaired, it should work again");
        });
        helper.runAfterDelay(6, () -> {
            helper.assertValueEqual(husk.getArmorValue(), 8, "armour, repaired");
            chest.setDamageValue(chest.getMaxDamage());
        });
        helper.runAfterDelay(9, () -> {
            helper.assertValueEqual(husk.getArmorValue(), 2, "armour, worn out while worn");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void wornOutItemsHaveNoEnchantments(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, MIDDLE.add(2, 0, 0));
        ItemStack chest = ExtendedFixtures.with(Items.IRON_CHESTPLATE, AnvilbackModule.TYPE, 3);
        enchant(helper, chest, Enchantments.PROTECTION, 4);
        husk.setItemSlot(EquipmentSlot.CHEST, chest);
        DamageSource magic = husk.damageSources().magic();
        helper.assertValueEqual(EnchantmentHelper.getDamageProtection(helper.getLevel(), husk, magic), 4F, "protection");
        chest.setDamageValue(chest.getMaxDamage());
        helper.assertValueEqual(EnchantmentHelper.getDamageProtection(helper.getLevel(), husk, magic), 0F, "protection, worn out");
        // Mending still sees it.
        enchant(helper, chest, Enchantments.MENDING, 1);
        helper.assertTrue(EnchantmentHelper.modifyDurabilityToRepairFromXp(helper.getLevel(), chest, 5) > 5, "Mending should work");
        // Silk Touch brings nothing from a block that needs no tool.
        ItemStack pickaxe = wornOut(Items.IRON_PICKAXE);
        enchant(helper, pickaxe, Enchantments.SILK_TOUCH, 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
        helper.setBlock(5, 2, 5, Blocks.GLASS);
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(5, 2, 5)));
        helper.assertBlockPresent(Blocks.AIR, 5, 2, 5);
        helper.assertValueEqual(Fixtures.count(helper, Items.GLASS), 0, "glass");
        Fixtures.leave(player);
        helper.succeed();
    }

    private static void enchant(GameTestHelper helper, ItemStack stack, ResourceKey<Enchantment> key, int level) {
        stack.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key), level);
    }

    @GameTest
    public void aShieldThatWearsOutGoesDown(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack shield = ExtendedFixtures.with(Items.SHIELD, AnvilbackModule.TYPE, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, shield);
        player.startUsingItem(InteractionHand.MAIN_HAND);
        while (!AnvilbackPower.isWornOut(shield)) {
            shield.hurtAndBreak(1000, player, EquipmentSlot.MAINHAND);
        }
        helper.assertFalse(player.isUsingItem(), "It should be down");
        Fixtures.leave(player);
        helper.succeed();
    }

    // Weapons, shield and armour

    @GameTest
    public void weaponsIgnorePartOfTheArmour(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        // The beast adds 4 at level VII, so its blow of 10 is compared with a plain one of 14.
        float stopped = 14 - damageToArmoured(helper, player, new ItemStack(Items.IRON_SWORD), 14);
        float stoppedLess = 14 - damageToArmoured(helper, player, ExtendedFixtures.with(Items.IRON_SWORD, AnvilbackModule.TYPE, 7), 10);
        helper.assertTrue(stopped > 3, "The husk's armour should matter, but stopped " + stopped);
        helper.assertTrue(Math.abs(stoppedLess - stopped * 0.6F) < 0.01F, "Expected 60 % of " + stopped + ", got " + stoppedLess);
        // A pickaxe is no weapon.
        float withPickaxe = 14 - damageToArmoured(helper, player, ExtendedFixtures.with(Items.IRON_PICKAXE, AnvilbackModule.TYPE, 7), 14);
        helper.assertTrue(Math.abs(withPickaxe - stopped) < 0.01F, "A pickaxe shouldn't do more");
        Fixtures.leave(player);
        helper.succeed();
    }

    private static float damageToArmoured(GameTestHelper helper, ServerPlayer player, ItemStack weapon, float damage) {
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, MIDDLE.add(1, 0, 0));
        husk.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        husk.getAttribute(Attributes.ARMOR).setBaseValue(20);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        husk.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), damage);
        float lost = husk.getMaxHealth() - husk.getHealth();
        husk.discard();
        return lost;
    }

    @GameTest
    public void axesCantShutTheShield(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack shield = ExtendedFixtures.with(Items.SHIELD, AnvilbackModule.TYPE, 1);
        shield.get(DataComponents.BLOCKS_ATTACKS).disable(helper.getLevel(), player, 5, shield);
        helper.assertFalse(player.getCooldowns().isOnCooldown(shield), "This shield stays up");
        ItemStack plain = new ItemStack(Items.SHIELD);
        plain.get(DataComponents.BLOCKS_ATTACKS).disable(helper.getLevel(), player, 5, plain);
        helper.assertTrue(player.getCooldowns().isOnCooldown(plain), "A plain one doesn't");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 120)
    public void armourProtectsMoreWhileStandingStill(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemSlot(EquipmentSlot.CHEST, ExtendedFixtures.with(Items.LEATHER_CHESTPLATE, AnvilbackModule.TYPE, 7));
        player.setLastClientInput(new Input(true, false, false, false, false, false, false));
        helper.runAfterDelay(25, () -> {
            assertMagicDoes(helper, player, 8.4F, "while walking");
            player.setLastClientInput(Input.EMPTY);
            assertMagicDoes(helper, player, 8.4F, "just after stopping");
        });
        helper.runAfterDelay(50, () -> {
            // Knocked away, but not walking.
            player.setPos(player.position().add(0.5, 0, 0));
            assertMagicDoes(helper, player, 6.8F, "standing still");
            player.fallDistance = 5;
            assertMagicDoes(helper, player, 8.4F, "falling");
            player.fallDistance = 0;
            ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
            chest.setDamageValue(chest.getMaxDamage());
            assertMagicDoes(helper, player, 10, "in worn out armour");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** On wings, because they add no armour of their own. How much an explosion hurts depends on the difficulty, so both are measured. */
    @GameTest(maxTicks = 40)
    public void aShellOnTheChestStopsExplosions(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
        float plain = lostToExplosion(helper, player);
        helper.assertTrue(plain > 0, "An explosion should hurt");
        ItemStack wings = ExtendedFixtures.with(Items.ELYTRA, AnvilbackModule.TYPE, 3);
        player.setItemSlot(EquipmentSlot.CHEST, wings);
        float shell = lostToExplosion(helper, player);
        // What it takes off any blow to somebody who hasn't stood still for long, and then its share of an explosion.
        float kept = 0.935F * 0.8F;
        helper.assertTrue(Math.abs(shell - plain * kept) < 0.01F, "Expected 74.8 % of " + plain + ", got " + shell);
        enchant(helper, wings, Enchantments.BLAST_PROTECTION, 4);
        float both = lostToExplosion(helper, player);
        helper.assertTrue(Math.abs(both - plain * kept * 0.68F) < 0.01F, "Blast Protection IV should take off 32 % more, but left " + both);
        helper.runAfterDelay(15, () -> {
            // Only then does the game look at the enchantments of what is worn.
            Fixtures.tick(player, 1);
            double held = player.getAttributeValue(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE);
            // The enchantment gives 0.6 of it.
            helper.assertTrue(Math.abs(held - 0.8) < 0.001, "Part of the push that is held: " + held);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    private static float lostToExplosion(GameTestHelper helper, ServerPlayer player) {
        player.damageCooldownTime = 0;
        player.setHealth(player.getMaxHealth());
        player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().explosion(null), 10);
        return player.getMaxHealth() - player.getHealth();
    }

    /** Magic, because armour doesn't stop it. */
    private static void assertMagicDoes(GameTestHelper helper, ServerPlayer player, float expected, String when) {
        player.damageCooldownTime = 0;
        player.setHealth(player.getMaxHealth());
        player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 10);
        float lost = player.getMaxHealth() - player.getHealth();
        helper.assertTrue(Math.abs(lost - expected) < 0.01F, "Damage " + when + ": expected " + expected + ", got " + lost);
    }

    // Wide Bore

    @GameTest(maxTicks = 40)
    public void wideBoreMinesTheSquareItFaces(GameTestHelper helper) {
        wall(helper);
        helper.setBlock(3, 3, 5, Blocks.OBSIDIAN);
        helper.setBlock(5, 3, 5, Blocks.CHEST);
        helper.setBlock(5, 4, 5, Blocks.DIRT);
        // As hard as stone, but nobody could get it back.
        helper.setBlock(4, 4, 5, Blocks.BUDDING_AMETHYST);
        ServerPlayer player = miner(helper, "quarrymole");
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(4, 3, 5)));
        helper.runAfterDelay(4, () -> {
            for (BlockPos gone : new BlockPos[] {new BlockPos(4, 3, 5), new BlockPos(3, 2, 5), new BlockPos(4, 2, 5),
                    new BlockPos(5, 2, 5), new BlockPos(3, 4, 5)}) {
                // Not "is air": the amethyst may already have grown a bud there.
                helper.assertBlockNotPresent(Blocks.STONE, gone);
            }
            helper.assertBlockPresent(Blocks.OBSIDIAN, 3, 3, 5);
            helper.assertBlockPresent(Blocks.CHEST, 5, 3, 5);
            helper.assertBlockPresent(Blocks.DIRT, 5, 4, 5);
            helper.assertBlockPresent(Blocks.BUDDING_AMETHYST, 4, 4, 5);
            // The wall behind and the ring around it.
            helper.assertBlockPresent(Blocks.STONE, 4, 3, 6);
            helper.assertBlockPresent(Blocks.STONE, 4, 5, 5);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void wideBoreNeedsBothAndLeavesOresToMotherlode(GameTestHelper helper) {
        wall(helper);
        ServerPlayer player = miner(helper, null);
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(2, 3, 5)));
        helper.assertBlockPresent(Blocks.STONE, 2, 4, 5);
        helper.setBlock(5, 3, 5, Blocks.IRON_ORE);
        BeastItems.put(player.getMainHandItem(), new BoundBeast(Spellbeasts.id("quarrymole"), 3, false));
        BeastItems.put(player.getMainHandItem(), new BoundBeast(Spellbeasts.id("goldwing"), 3, false));
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(5, 3, 5)));
        helper.runAfterDelay(4, () -> {
            helper.assertBlockPresent(Blocks.STONE, 5, 2, 5);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Two layers of stone. */
    private static void wall(GameTestHelper helper) {
        Fixtures.floor(helper);
        for (int x = 1; x < 7; x++) {
            for (int y = 2; y < 6; y++) {
                helper.setBlock(x, y, 5, Blocks.STONE);
                helper.setBlock(x, y, 6, Blocks.STONE);
            }
        }
    }

    /** In front of the wall and looking at it, with an Anvilback and this other beast in an iron pickaxe. */
    private static ServerPlayer miner(GameTestHelper helper, String other) {
        ServerPlayer player = Fixtures.player(helper, new Vec3(4.5, 2, 3));
        ItemStack pickaxe = ExtendedFixtures.with(Items.IRON_PICKAXE, AnvilbackModule.TYPE, 3);
        if (other != null) {
            BeastItems.put(pickaxe, new BoundBeast(Spellbeasts.id(other), 3, false));
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
        return player;
    }

    private static ItemStack wornOut(Item item) {
        ItemStack stack = ExtendedFixtures.with(item, AnvilbackModule.TYPE, 3);
        stack.setDamageValue(stack.getMaxDamage());
        return stack;
    }
}
