package dev.spellbeasts.test;

import dev.spellbeasts.beast.ExtendedBeast;
import dev.spellbeasts.beast.goldwing.Goldwing;
import dev.spellbeasts.beast.goldwing.GoldwingModule;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.beast.quarrymole.QuarrymoleModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.power.PowerEvents;
import java.util.List;
import java.util.function.IntSupplier;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What the Goldwing does in items, with its numbers and limits. */
public final class GoldwingPowerTests {
    private static final float[] LUCK = {1, 2, 2.5F, 3, 4, 5, 6};

    @GameTest
    public void lootingAndFortuneByLevel(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        for (int level = 1; level <= 7; level++) {
            ItemStack sword = hold(player, Items.IRON_SWORD, level);
            assertLuck(helper, level, () -> PowerEvents.lootingFor(0, player.damageSources().playerAttack(player)), "Looting");
            Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), ExtendedFixtures.with(Items.BOW, GoldwingModule.TYPE, level));
            assertLuck(helper, level, () -> PowerEvents.lootingFor(0, player.damageSources().arrow(arrow, player)), "Looting of a bow");
            ItemStack pickaxe = hold(player, Items.IRON_PICKAXE, level);
            assertLuck(helper, level, () -> enchantment(player, pickaxe, Blocks.COAL_ORE, Enchantments.FORTUNE), "Fortune");
            helper.assertValueEqual(enchantment(player, sword, Blocks.COAL_ORE, Enchantments.FORTUNE), 0, "Fortune of a sword");
        }
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Asks many times, because a half is a chance. For 1000 rolls of 50 % the limits are 6 standard deviations away. */
    private static void assertLuck(GameTestHelper helper, int level, IntSupplier ask, String what) {
        float mean = (float) IntStream.range(0, 1000).map(i -> ask.getAsInt()).average().orElseThrow();
        helper.assertTrue(Math.abs(mean - LUCK[level - 1]) < 0.1F, what + " at " + level + " should be " + LUCK[level - 1] + ", got " + mean);
    }

    @GameTest(maxTicks = 60)
    public void dropsOfAShotFlyToThePlayer(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1, 2, 1));
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(6, 2, 6));
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), ExtendedFixtures.with(Items.BOW, GoldwingModule.TYPE, 3));
        golem.hurtServer(helper.getLevel(), player.damageSources().arrow(arrow, player), 1000);
        ItemEntity iron = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1),
                item -> item.getItem().is(Items.IRON_INGOT)).getFirst();
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(iron.distanceTo(player) < 1.8, "The iron is still " + iron.distanceTo(player) + " away");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void shieldRipsTheItemAwayOnce(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack shield = ExtendedFixtures.with(Items.SHIELD, GoldwingModule.TYPE, 7);
        Mob husk = armed(helper);
        PowerEvents.onGuard(player, shield, husk);
        helper.assertTrue(husk.getMainHandItem().isEmpty(), "At level VII it should always work");
        helper.assertValueEqual(Fixtures.count(helper, Items.GOLDEN_SWORD), 1, "swords");
        husk.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
        PowerEvents.onGuard(player, shield, husk);
        helper.assertFalse(husk.getMainHandItem().isEmpty(), "It was robbed twice");
        // What never drops isn't really there.
        Mob actor = armed(helper);
        actor.setDropChance(EquipmentSlot.MAINHAND, 0);
        PowerEvents.onGuard(player, shield, actor);
        helper.assertFalse(actor.getMainHandItem().isEmpty(), "It took something that never drops");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void shieldRipsAsOftenAsItSays(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack shield = ExtendedFixtures.with(Items.SHIELD, GoldwingModule.TYPE, 3);
        int robbed = 0;
        for (int i = 0; i < 400; i++) {
            Mob husk = EntityTypes.HUSK.create(helper.getLevel(), EntitySpawnReason.COMMAND);
            husk.snapTo(player.position());
            husk.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
            PowerEvents.onGuard(player, shield, husk);
            robbed += husk.getMainHandItem().isEmpty() ? 1 : 0;
        }
        // 35 % of 400 is 140. This is 5 standard deviations to each side.
        helper.assertTrue(robbed > 92 && robbed < 188, "Robbed " + robbed + " of 400, not about 140");
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(4)).forEach(ItemEntity::discard);
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 80)
    public void armourDrawsItemsInUnlessYouSneak(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1, 2, 1));
        player.setItemSlot(EquipmentSlot.CHEST, ExtendedFixtures.with(Items.IRON_CHESTPLATE, GoldwingModule.TYPE, 7));
        player.setShiftKeyDown(true);
        ItemEntity near = item(helper, Items.BONE, new Vec3(5, 2, 1));
        ItemEntity far = item(helper, Items.STRING, new Vec3(7.8, 2, 7.8));
        Vec3 before = far.position();
        helper.runAfterDelay(22, () -> {
            helper.assertTrue(near.distanceTo(player) > 3.8, "It drifts although the player sneaks");
            player.setShiftKeyDown(false);
        });
        helper.runAfterDelay(70, () -> {
            helper.assertTrue(near.distanceTo(player) < 2, "It is still " + near.distanceTo(player) + " away");
            helper.assertTrue(far.position().distanceTo(before) < 0.3, "It moves although it is too far away");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Drops of the dead and gifts wait half a minute for whom they belong to. */
    @GameTest(maxTicks = 130)
    public void armourLeavesOtherPlayersThingsAlone(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1, 2, 1));
        player.setItemSlot(EquipmentSlot.CHEST, ExtendedFixtures.with(Items.IRON_CHESTPLATE, GoldwingModule.TYPE, 7));
        ServerPlayer other = Fixtures.player(helper, new Vec3(5, 2, 1));
        ItemEntity gift = item(helper, Items.BONE, new Vec3(1, 2, 5));
        gift.setThrower(other);
        other.getInventory().setItem(3, new ItemStack(Items.STRING));
        other.hurtServer(helper.getLevel(), other.damageSources().genericKill(), 1000);
        ItemEntity lost = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(),
                one -> one.getItem().is(Items.STRING)).getFirst();
        // It flies out of a player in any direction, sometimes too far for this test.
        lost.snapTo(helper.absoluteVec(new Vec3(5, 2, 1)));
        lost.setDeltaMovement(Vec3.ZERO);
        // Only after 40 ticks could anyone pick it up at all.
        helper.runAfterDelay(75, () -> {
            helper.assertTrue(gift.distanceTo(player) > 3.8, "The gift drifts away");
            helper.assertTrue(lost.distanceTo(player) > 3.8, "The things of a dead player drift away");
            setAge(gift, 600);
            setAge(lost, 600);
        });
        helper.runAfterDelay(125, () -> {
            helper.assertTrue(gift.distanceTo(player) < 2, "After 30 s the gift is for everyone");
            helper.assertTrue(lost.distanceTo(player) < 2, "After 30 s the lost things are for everyone");
            Fixtures.leave(other);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 50)
    public void armourPullsOnlyWhatYouHaveRoomFor(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1, 2, 1));
        player.setItemSlot(EquipmentSlot.CHEST, ExtendedFixtures.with(Items.IRON_CHESTPLATE, GoldwingModule.TYPE, 7));
        for (int slot = 0; slot < 36; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.DIRT, slot == 0 ? 63 : 64));
        }
        ItemEntity bone = item(helper, Items.BONE, new Vec3(5, 2, 1));
        ItemEntity dirt = item(helper, Items.DIRT, new Vec3(1, 2, 5));
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(bone.distanceTo(player) > 3.8, "There is no room for the bone, but it drifts");
            helper.assertTrue(dirt.distanceTo(player) < 2, "One more dirt fits, but it doesn't come");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // Motherlode

    @GameTest(maxTicks = 40)
    public void motherlodeMinesExactly32(GameTestHelper helper) {
        ServerPlayer player = motherlode(helper);
        // 60 blocks, a third of them in the other stone.
        for (BlockPos pos : BlockPos.betweenClosed(1, 2, 1, 5, 4, 4)) {
            helper.setBlock(pos, pos.getY() == 3 ? Blocks.DEEPSLATE_COAL_ORE : Blocks.COAL_ORE);
        }
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(1, 4, 1)));
        helper.assertValueEqual(ores(helper), 55, "ores left after the first tick: one by hand and four more");
        helper.runAfterDelay(20, () -> {
            helper.assertValueEqual(ores(helper), 28, "ores left");
            helper.assertValueEqual(player.getMainHandItem().getDamageValue(), 32, "durability lost");
            // Fortune VI gives 4 on average. Without it there would be exactly 32.
            int coal = Fixtures.count(helper, Items.COAL);
            helper.assertTrue(coal > 60, "The vein gave only " + coal + " coal, so it was mined without fortune");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void motherlodeStopsAtOtherOresAndRules(GameTestHelper helper) {
        ServerPlayer player = motherlode(helper);
        for (int x = 1; x <= 6; x++) {
            helper.setBlock(x, 2, 2, x < 4 ? Blocks.COAL_ORE : Blocks.IRON_ORE);
        }
        GameRules rules = helper.getLevel().getGameRules();
        rules.set(GameRules.MOB_GRIEFING, false, helper.getLevel().getServer());
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(1, 2, 2)));
        rules.set(GameRules.MOB_GRIEFING, true, helper.getLevel().getServer());
        helper.assertBlockPresent(Blocks.COAL_ORE, 2, 2, 2);
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(2, 2, 2)));
        helper.runAfterDelay(5, () -> {
            helper.assertBlockPresent(Blocks.AIR, 3, 2, 2);
            helper.assertBlockPresent(Blocks.IRON_ORE, 4, 2, 2);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // Light Fingers

    @GameTest
    public void lightFingersGivesEachBlockTheBetterOne(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        ItemStack pickaxe = hold(player, Items.IRON_PICKAXE, 7);
        BeastItems.put(pickaxe, new BoundBeast(HushmothModule.TYPE, 1));
        for (Block block : List.of(Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_COAL_ORE, Blocks.NETHER_QUARTZ_ORE, Blocks.WHEAT, Blocks.NETHER_WART, Blocks.MELON)) {
            helper.assertValueEqual(enchantment(player, pickaxe, block, Enchantments.FORTUNE), 6, "Fortune on " + block);
            helper.assertValueEqual(enchantment(player, pickaxe, block, Enchantments.SILK_TOUCH), 0, "Silk Touch on " + block);
        }
        for (Block block : List.of(Blocks.STONE, Blocks.GLASS, Blocks.GRASS_BLOCK)) {
            helper.assertValueEqual(enchantment(player, pickaxe, block, Enchantments.SILK_TOUCH), 1, "Silk Touch on " + block);
        }
        // And what really falls out.
        BlockPos pos = new BlockPos(2, 2, 2);
        for (Block block : List.of(Blocks.COAL_ORE, Blocks.STONE)) {
            helper.setBlock(pos, block);
            player.gameMode.destroyBlock(helper.absolutePos(pos));
        }
        helper.assertTrue(Fixtures.count(helper, Items.COAL) > 0, "The ore gave no coal");
        helper.assertValueEqual(Fixtures.count(helper, Items.COAL_ORE), 0, "ore blocks");
        helper.assertValueEqual(Fixtures.count(helper, Items.STONE), 1, "whole stones");
        Fixtures.leave(player);
        helper.succeed();
    }

    // Helping from a book

    /** Not at the same time as most other tests, because it would bring their drops as well. */
    @GameTest(maxTicks = 200, environment = "spellbeasts_test:alone")
    public void helperRobsAndFetches(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(1, 2, 1));
        Mob husk = armed(helper);
        ItemEntity bone = item(helper, Items.BONE, new Vec3(6, 2, 1.5));
        Goldwing bird = GoldwingModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        bird.snapTo(helper.absoluteVec(new Vec3(1.5, 3, 1.5)));
        ExtendedBeast.of(bird).startHelping(player, 3, 400);
        helper.getLevel().addFreshEntity(bird);
        helper.succeedWhen(() -> {
            helper.assertTrue(husk.getMainHandItem().isEmpty(), "The husk still has its sword");
            helper.assertValueEqual(husk.getHealth(), husk.getMaxHealth(), "health of the husk");
            helper.assertTrue(bone.distanceTo(player) < 2, "The bone isn't here yet");
            bird.discard();
            Fixtures.leave(player);
        });
    }

    /** At level III the bird saves 30 % of the arrows, tipped and glowing ones too, but only in a bow without Infinity. */
    @GameTest
    public void someShotsCostNoArrow(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        for (Item arrows : List.of(Items.ARROW, Items.SPECTRAL_ARROW)) {
            int used = arrowsUsed(player, ExtendedFixtures.with(Items.BOW, GoldwingModule.TYPE, 3), arrows);
            // 140 on average, and seven times the usual scatter, so this doesn't fail by chance.
            helper.assertTrue(Math.abs(used - 140) < 45, used + " of 200 were used up");
        }
        helper.assertValueEqual(arrowsUsed(player, new ItemStack(Items.BOW), Items.ARROW), 200, "arrows used up by a plain bow");
        ItemStack endless = ExtendedFixtures.with(Items.BOW, GoldwingModule.TYPE, 3);
        endless.enchant(player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.INFINITY), 1);
        helper.assertValueEqual(arrowsUsed(player, endless, Items.ARROW), 0, "arrows used up with Infinity");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Shoots 200 times at full draw, always with two arrows in the other hand, and returns how many were used up. */
    private static int arrowsUsed(ServerPlayer player, ItemStack bow, Item arrows) {
        player.setItemInHand(InteractionHand.MAIN_HAND, bow);
        int used = 0;
        for (int i = 0; i < 200; i++) {
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(arrows, 2));
            bow.releaseUsing(player.level(), player, bow.getUseDuration(player) - 20);
            used += 2 - player.getOffhandItem().getCount();
        }
        player.level().getEntitiesOfClass(AbstractArrow.class, player.getBoundingBox().inflate(8), arrow -> arrow.getOwner() == player)
                .forEach(AbstractArrow::discard);
        return used;
    }

    // Helpers

    private static ItemStack hold(ServerPlayer player, Item item, int level) {
        ItemStack stack = ExtendedFixtures.with(item, GoldwingModule.TYPE, level);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return stack;
    }

    /** A player with a netherite pickaxe that holds both beasts of the pair, the real Quarrymole too. */
    private static ServerPlayer motherlode(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(6.5, 2, 6.5));
        BeastItems.put(hold(player, Items.NETHERITE_PICKAXE, 7), new BoundBeast(QuarrymoleModule.TYPE, 1));
        return player;
    }

    private static int ores(GameTestHelper helper) {
        int ores = 0;
        for (BlockPos pos : BlockPos.betweenClosed(1, 2, 1, 5, 4, 4)) {
            ores += helper.getBlockState(pos).isAir() ? 0 : 1;
        }
        return ores;
    }

    /** The level of an enchantment that the drops of this block are worked out with. */
    private static int enchantment(ServerPlayer player, ItemStack tool, Block block, ResourceKey<Enchantment> key) {
        ItemStack used = PowerEvents.toolForDrops(player, tool, block.defaultBlockState());
        return EnchantmentHelper.getItemEnchantmentLevel(player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key), used);
    }

    /** A husk that can't move, with a golden sword. */
    private static Mob armed(GameTestHelper helper) {
        Mob husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new BlockPos(5, 2, 5));
        husk.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
        husk.setDropChance(EquipmentSlot.MAINHAND, 0.085F);
        return husk;
    }

    /** Items keep their age to themselves, except when they are saved. */
    private static void setAge(ItemEntity item, int ticks) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, item.registryAccess());
        item.saveWithoutId(output);
        CompoundTag data = output.buildResult();
        data.putShort("Age", (short) ticks);
        item.load(TagValueInput.create(ProblemReporter.DISCARDING, item.registryAccess(), data));
    }

    private static ItemEntity item(GameTestHelper helper, Item item, Vec3 at) {
        Vec3 pos = helper.absoluteVec(at);
        ItemEntity entity = new ItemEntity(helper.getLevel(), pos.x, pos.y, pos.z, new ItemStack(item), 0, 0, 0);
        helper.getLevel().addFreshEntity(entity);
        return entity;
    }
}
